package com.example.sync

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.example.data.model.PlayableTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList

enum class SyncRole {
    IDLE,
    HOST,
    GUEST,
}

data class NearbySyncHost(
    val serviceName: String,
    val hostAddress: String,
    val port: Int,
)

data class SyncFrame(
    val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val streamUrl: String,
    val coverArtUrl: String?,
    val format: String,
    val isLiveStream: Boolean,
    val isPlaying: Boolean,
    val positionMs: Long,
    val playbackSpeed: Float,
    val sentEpochMs: Long,
)

data class MultiPhoneSyncState(
    val role: SyncRole = SyncRole.IDLE,
    val hostAddressDisplay: String = "",
    val hostPort: Int = 0,
    val connectedGuestsCount: Int = 0,
    val connectedHostLabel: String = "",
    val nearbyHosts: List<NearbySyncHost> = emptyList(),
    val isDiscovering: Boolean = false,
    val lastSyncStatus: String = "Ready to sync over Wi-Fi or mobile hotspot",
)

class MultiPhoneSyncEngine(
    context: Context,
    private val onGuestFrameReceived: (SyncFrame) -> Unit,
) {
    private val appContext = context.applicationContext
    private val nsdManager = appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(MultiPhoneSyncState())
    val state: StateFlow<MultiPhoneSyncState> = _state.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private val clientWriters = CopyOnWriteArrayList<BufferedWriter>()
    private var hostAcceptJob: Job? = null
    private var guestSocket: Socket? = null
    private var guestReadJob: Job? = null

    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    @Volatile
    private var latestHostFrameJson: String? = null

    fun startHost(roomName: String = "EchoPulse-Room") {
        stopSync()
        hostAcceptJob = scope.launch {
            try {
                val server = ServerSocket(0)
                serverSocket = server
                val port = server.localPort
                val localIp = findLocalIpv4Address() ?: "127.0.0.1"

                _state.update {
                    it.copy(
                        role = SyncRole.HOST,
                        hostAddressDisplay = "$localIp:$port",
                        hostPort = port,
                        connectedGuestsCount = 0,
                        lastSyncStatus = "Hosting JamSync on $localIp:$port"
                    )
                }

                registerNsdService(roomName, port)

                while (isActive && !server.isClosed) {
                    val client = server.accept()
                    val writer = BufferedWriter(OutputStreamWriter(client.getOutputStream()))
                    clientWriters.add(writer)
                    _state.update {
                        it.copy(
                            connectedGuestsCount = clientWriters.size,
                            lastSyncStatus = "${clientWriters.size} phone(s) synced to your playback"
                        )
                    }

                    // Immediately send current playback frame to the newly joined phone
                    latestHostFrameJson?.let { json ->
                        runCatching {
                            writer.write(json)
                            writer.newLine()
                            writer.flush()
                        }
                    }

                    // Monitor client disconnect
                    launch {
                        runCatching {
                            val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                            while (reader.readLine() != null) {
                                // Keep alive
                            }
                        }
                        clientWriters.remove(writer)
                        runCatching { client.close() }
                        _state.update {
                            it.copy(connectedGuestsCount = clientWriters.size)
                        }
                    }
                }
            } catch (e: Exception) {
                if (isActive) {
                    _state.update {
                        it.copy(
                            role = SyncRole.IDLE,
                            lastSyncStatus = "Host stopped: ${e.localizedMessage ?: "Socket closed"}"
                        )
                    }
                }
            }
        }
    }

    fun broadcastHostFrame(
        track: PlayableTrack?,
        isPlaying: Boolean,
        positionMs: Long,
        playbackSpeed: Float,
    ) {
        if (_state.value.role != SyncRole.HOST || track == null) return
        // Only network-reachable streams can be synced directly across phones
        if (!track.streamUrl.startsWith("http://") && !track.streamUrl.startsWith("https://")) return

        val json = JSONObject().apply {
            put("trackId", track.id)
            put("title", track.title)
            put("artist", track.artist)
            put("album", track.album)
            put("streamUrl", track.streamUrl)
            put("coverArtUrl", track.coverArtUrl ?: "")
            put("format", track.format)
            put("isLiveStream", track.isLiveStream)
            put("isPlaying", isPlaying)
            put("positionMs", positionMs)
            put("playbackSpeed", playbackSpeed.toDouble())
            put("sentEpochMs", System.currentTimeMillis())
        }.toString()

        latestHostFrameJson = json

        scope.launch {
            val deadWriters = mutableListOf<BufferedWriter>()
            clientWriters.forEach { writer ->
                try {
                    writer.write(json)
                    writer.newLine()
                    writer.flush()
                } catch (_: Exception) {
                    deadWriters.add(writer)
                }
            }
            if (deadWriters.isNotEmpty()) {
                clientWriters.removeAll(deadWriters.toSet())
                _state.update { it.copy(connectedGuestsCount = clientWriters.size) }
            }
        }
    }

    fun joinHost(hostIp: String, port: Int, label: String = "$hostIp:$port") {
        stopSync()
        _state.update {
            it.copy(
                role = SyncRole.GUEST,
                connectedHostLabel = label,
                lastSyncStatus = "Connecting to $hostIp:$port…"
            )
        }

        guestReadJob = scope.launch {
            try {
                val socket = Socket(hostIp.trim(), port)
                guestSocket = socket
                _state.update {
                    it.copy(lastSyncStatus = "Synced with host $label")
                }

                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                while (isActive && !socket.isClosed) {
                    val line = reader.readLine() ?: break
                    val frame = parseSyncFrame(line)
                    if (frame != null) {
                        onGuestFrameReceived(frame)
                    }
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        role = SyncRole.IDLE,
                        connectedHostLabel = "",
                        lastSyncStatus = "Connection failed: ${e.localizedMessage ?: "Host unreachable"}"
                    )
                }
            }
        }
    }

    fun startDiscovery() {
        val manager = nsdManager ?: return
        stopDiscovery()
        _state.update { it.copy(isDiscovering = true, nearbyHosts = emptyList()) }

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) = Unit
            override fun onDiscoveryStopped(serviceType: String) {
                _state.update { it.copy(isDiscovering = false) }
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                _state.update { it.copy(isDiscovering = false) }
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (serviceInfo.serviceType.contains("_echopulse")) {
                    @Suppress("DEPRECATION")
                    runCatching {
                        manager.resolveService(
                            serviceInfo,
                            object : NsdManager.ResolveListener {
                                override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit
                                override fun onServiceResolved(resolved: NsdServiceInfo) {
                                    @Suppress("DEPRECATION")
                                    val hostIp = resolved.host?.hostAddress ?: return
                                    val port = resolved.port
                                    if (port <= 0) return
                                    if (_state.value.role == SyncRole.HOST && port == _state.value.hostPort) return
                                    val entry = NearbySyncHost(
                                        serviceName = resolved.serviceName,
                                        hostAddress = hostIp,
                                        port = port,
                                    )
                                    _state.update { current ->
                                        val filtered = current.nearbyHosts.filterNot {
                                            it.hostAddress == hostIp && it.port == port
                                        }
                                        current.copy(nearbyHosts = filtered + entry)
                                    }
                                }
                            }
                        )
                    }
                }
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                _state.update { current ->
                    current.copy(
                        nearbyHosts = current.nearbyHosts.filterNot {
                            it.serviceName == serviceInfo.serviceName
                        }
                    )
                }
            }
        }

        discoveryListener = listener
        runCatching {
            manager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    fun stopDiscovery() {
        val manager = nsdManager ?: return
        discoveryListener?.let { listener ->
            runCatching { manager.stopServiceDiscovery(listener) }
        }
        discoveryListener = null
        _state.update { it.copy(isDiscovering = false) }
    }

    fun stopSync() {
        unregisterNsdService()
        hostAcceptJob?.cancel()
        hostAcceptJob = null
        guestReadJob?.cancel()
        guestReadJob = null

        clientWriters.forEach { runCatching { it.close() } }
        clientWriters.clear()
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { guestSocket?.close() }
        guestSocket = null
        latestHostFrameJson = null

        _state.update {
            it.copy(
                role = SyncRole.IDLE,
                hostAddressDisplay = "",
                hostPort = 0,
                connectedGuestsCount = 0,
                connectedHostLabel = "",
                lastSyncStatus = "Sync stopped",
            )
        }
    }

    private fun registerNsdService(roomName: String, port: Int) {
        val manager = nsdManager ?: return
        unregisterNsdService()

        val info = NsdServiceInfo().apply {
            serviceName = roomName.take(24)
            serviceType = SERVICE_TYPE
            setPort(port)
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) = Unit
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
        }
        registrationListener = listener
        runCatching {
            manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    private fun unregisterNsdService() {
        val manager = nsdManager ?: return
        registrationListener?.let { listener ->
            runCatching { manager.unregisterService(listener) }
        }
        registrationListener = null
    }

    private fun parseSyncFrame(rawJson: String): SyncFrame? = runCatching {
        val obj = JSONObject(rawJson)
        SyncFrame(
            trackId = obj.getString("trackId"),
            title = obj.getString("title"),
            artist = obj.getString("artist"),
            album = obj.optString("album", "JamSync"),
            streamUrl = obj.getString("streamUrl"),
            coverArtUrl = obj.optString("coverArtUrl").takeIf { it.isNotBlank() },
            format = obj.optString("format", "STREAM"),
            isLiveStream = obj.optBoolean("isLiveStream", false),
            isPlaying = obj.optBoolean("isPlaying", false),
            positionMs = obj.optLong("positionMs", 0L),
            playbackSpeed = obj.optDouble("playbackSpeed", 1.0).toFloat(),
            sentEpochMs = obj.optLong("sentEpochMs", System.currentTimeMillis()),
        )
    }.getOrNull()

    private fun findLocalIpv4Address(): String? = runCatching {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
        while (interfaces.hasMoreElements()) {
            val iface = interfaces.nextElement()
            if (!iface.isUp || iface.isLoopback) continue
            val addresses = iface.inetAddresses
            while (addresses.hasMoreElements()) {
                val addr = addresses.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress) {
                    return addr.hostAddress
                }
            }
        }
        null
    }.getOrNull()

    fun release() {
        stopDiscovery()
        stopSync()
        scope.cancel()
    }

    companion object {
        private const val SERVICE_TYPE = "_echopulse._tcp."
    }
}
