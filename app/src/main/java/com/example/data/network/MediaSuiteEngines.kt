package com.example.data.network

import android.content.Context
import android.net.Uri
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Base64
import com.example.data.model.AdBlockStatus
import com.example.data.model.DnsProvider
import com.example.data.model.NasDiscoveredHost
import com.example.data.model.NasServerKind
import com.example.data.model.PlayableTrack
import com.example.data.model.StremioAddonManifest
import com.example.data.model.StremioCatalogItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

// ---------------- 1. uBlock-Style Ad/Tracker Filter & Encrypted DoH DNS Engine ----------------

object AdBlockDnsEngine {
    private val defaultBlockedHosts = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "adservice.google.com",
        "pagead2.googlesyndication.com", "google-analytics.com", "googletagmanager.com", "analytics.google.com",
        "connect.facebook.net", "pixel.facebook.com", "ads.twitter.com", "analytics.twitter.com",
        "adnxs.com", "adsrvr.org", "criteo.com", "outbrain.com", "taboola.com", "pubmatic.com",
        "rubiconproject.com", "openx.net", "smartadserver.com", "scorecardresearch.com", "quantserve.com",
        "amazon-adsystem.com", "moatads.com", "exoclick.com", "popads.net", "popcash.net", "propellerads.com",
        "adsterra.com", "mgid.com", "revcontent.com", "zedo.com", "tapad.com", "branch.io", "appsflyer.com",
        "adjust.com", "mixpanel.com", "segment.io", "hotjar.com", "clarity.ms", "telemetry.mozilla.org",
    )

    private val _status = MutableStateFlow(AdBlockStatus())
    val status: StateFlow<AdBlockStatus> = _status.asStateFlow()

    private val dohCache = ConcurrentHashMap<String, Pair<Long, List<InetAddress>>>()
    @Volatile private var dohBackoffUntilMs: Long = 0L
    private val dohClient: OkHttpClient by lazy {
        OkHttpClient.Builder().connectTimeout(2, TimeUnit.SECONDS).readTimeout(2, TimeUnit.SECONDS).build()
    }

    fun setEnabled(enabled: Boolean) { _status.update { it.copy(enabled = enabled) } }
    fun setProvider(provider: DnsProvider) { dohCache.clear(); dohBackoffUntilMs = 0L; _status.update { it.copy(provider = provider) } }

    fun addCustomRule(domain: String) {
        val clean = domain.trim().lowercase(Locale.US).removePrefix("https://").removePrefix("http://").substringBefore('/').removePrefix("*.")
        if (clean.isBlank() || !clean.contains('.')) return
        _status.update { s -> s.copy(customBlockedDomains = (s.customBlockedDomains + clean).distinct()) }
    }

    fun removeCustomRule(domain: String) {
        _status.update { s -> s.copy(customBlockedDomains = s.customBlockedDomains.filterNot { it == domain }) }
    }

    fun isHostBlocked(host: String): Boolean {
        val current = _status.value
        if (!current.enabled) return false
        val h = host.lowercase(Locale.US).trimEnd('.')
        return defaultBlockedHosts.any { h == it || h.endsWith(".$it") } ||
            current.customBlockedDomains.any { h == it || h.endsWith(".$it") }
    }

    private fun recordBlock(host: String) {
        _status.update { it.copy(blockedCount = it.blockedCount + 1, lastBlockedHost = host) }
    }

    val dns: Dns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            if (isHostBlocked(hostname)) {
                recordBlock(hostname)
                throw UnknownHostException("Blocked by med34 uBlock Shield: $hostname")
            }
            val provider = _status.value.provider
            val dohUrl = provider.dohUrl
            val now = System.currentTimeMillis()
            if (dohUrl == null || isLocalOrIp(hostname) || now < dohBackoffUntilMs) {
                return Dns.SYSTEM.lookup(hostname)
            }

            dohCache[hostname]?.takeIf { now - it.first < 300_000L }?.let { return it.second }

            val resolved = runCatching {
                val req = Request.Builder()
                    .url("$dohUrl?name=${Uri.encode(hostname)}&type=A")
                    .header("Accept", "application/dns-json")
                    .build()
                dohClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val answers = JSONObject(resp.body?.string().orEmpty()).optJSONArray("Answer") ?: return@use null
                    val ips = buildList {
                        for (i in 0 until answers.length()) {
                            val a = answers.optJSONObject(i) ?: continue
                            if (a.optInt("type") == 1) {
                                val data = a.optString("data")
                                if (data == "0.0.0.0") {
                                    recordBlock(hostname)
                                    throw UnknownHostException("Blocked by ${provider.label}: $hostname")
                                }
                                runCatching { InetAddress.getByName(data) }.getOrNull()?.let(::add)
                            }
                        }
                    }
                    ips.takeIf { it.isNotEmpty() }
                }
            }.getOrElse { ex ->
                if (ex is UnknownHostException && ex.message?.contains("Blocked") == true) throw ex
                dohBackoffUntilMs = now + 60_000L
                null
            }

            return if (resolved != null) {
                dohCache[hostname] = now to resolved
                resolved
            } else {
                Dns.SYSTEM.lookup(hostname)
            }
        }
    }

    val adBlockInterceptor: Interceptor = Interceptor { chain ->
        val req = chain.request()
        val host = req.url.host
        if (isHostBlocked(host)) {
            recordBlock(host)
            return@Interceptor Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(451)
                .message("Blocked by EchoPulse uBlock DNS Shield")
                .body("Blocked tracker/ad host: $host".toResponseBody("text/plain".toMediaType()))
                .build()
        }
        chain.proceed(req)
    }

    private fun isLocalOrIp(host: String): Boolean {
        val h = host.lowercase(Locale.US)
        return h == "localhost" || h.endsWith(".local") || h.endsWith(".lan") ||
            h.all { it.isDigit() || it == '.' || it == ':' }
    }
}

// ---------------- 2. Home-Made NAS Client (WebDAV, HTTP Auto-Index, Jellyfin, Subsonic + LAN NSD) ----------------

object NasMediaClient {
    private val MEDIA_EXTS = setOf("mp3", "flac", "ogg", "opus", "wav", "m4a", "aac", "mp4", "mkv", "webm", "m4v", "mov", "ts", "m3u8")
    private val VIDEO_EXTS = setOf("mp4", "mkv", "webm", "m4v", "mov", "ts", "m3u8")
    private val hrefRegex = Regex("""href\s*=\s*["']([^"'#?]+)["']""", RegexOption.IGNORE_CASE)
    private val davHrefRegex = Regex("""<[^:>]*:?href[^>]*>([^<]+)</[^:>]*:?href>""", RegexOption.IGNORE_CASE)

    fun discoverLanNasServers(context: Context, onFound: (NasDiscoveredHost) -> Unit): () -> Unit {
        val nsd = runCatching { context.getSystemService(Context.NSD_SERVICE) as? NsdManager }.getOrNull() ?: return {}
        val serviceTypes = listOf("_http._tcp.", "_webdav._tcp.", "_jellyfin._tcp.", "_smb._tcp.")
        val listeners = mutableListOf<NsdManager.DiscoveryListener>()
        serviceTypes.forEach { type ->
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String?) {}
                override fun onDiscoveryStopped(serviceType: String?) {}
                override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) { runCatching { nsd.stopServiceDiscovery(this) } }
                override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) { runCatching { nsd.stopServiceDiscovery(this) } }
                override fun onServiceLost(serviceInfo: NsdServiceInfo?) {}
                override fun onServiceFound(serviceInfo: NsdServiceInfo?) {
                    val info = serviceInfo ?: return
                    @Suppress("DEPRECATION")
                    runCatching {
                        nsd.resolveService(info, object : NsdManager.ResolveListener {
                            override fun onResolveFailed(si: NsdServiceInfo?, errorCode: Int) {}
                            override fun onServiceResolved(resolved: NsdServiceInfo?) {
                                val host = resolved?.host?.hostAddress ?: return
                                val port = resolved.port.takeIf { it > 0 } ?: 80
                                val name = resolved.serviceName.ifBlank { host }
                                onFound(NasDiscoveredHost(name, host, port, type.trim('.'), "http://$host:$port/"))
                            }
                        })
                    }
                }
            }
            if (runCatching { nsd.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, listener) }.isSuccess) {
                listeners.add(listener)
            }
        }
        return { listeners.forEach { l -> runCatching { nsd.stopServiceDiscovery(l) } } }
    }

    suspend fun browseNas(
        client: OkHttpClient,
        rawUrl: String,
        kind: NasServerKind,
        username: String = "",
        passwordOrToken: String = "",
    ): List<PlayableTrack> = withContext(Dispatchers.IO) {
        val base = rawUrl.trim().let { if (it.startsWith("http://") || it.startsWith("https://")) it else "http://$it" }.trimEnd('/')
        when (kind) {
            NasServerKind.JELLYFIN -> fetchJellyfin(client, base, passwordOrToken)
            NasServerKind.SUBSONIC -> fetchSubsonic(client, base, username, passwordOrToken)
            NasServerKind.WEBDAV -> fetchWebDavOrHttp(client, "$base/", username, passwordOrToken, tryPropfind = true)
            NasServerKind.AUTO -> {
                val davOrHttp = runCatching { fetchWebDavOrHttp(client, "$base/", username, passwordOrToken, tryPropfind = true) }.getOrDefault(emptyList())
                if (davOrHttp.isNotEmpty()) davOrHttp
                else if (passwordOrToken.isNotBlank() && username.isBlank()) fetchJellyfin(client, base, passwordOrToken)
                else if (username.isNotBlank() && passwordOrToken.isNotBlank()) fetchSubsonic(client, base, username, passwordOrToken)
                else emptyList()
            }
        }
    }

    private fun fetchWebDavOrHttp(client: OkHttpClient, dirUrl: String, user: String, pass: String, tryPropfind: Boolean): List<PlayableTrack> {
        val authHeader = if (user.isNotBlank() || pass.isNotBlank()) {
            "Basic " + Base64.encodeToString("$user:$pass".toByteArray(), Base64.NO_WRAP)
        } else null
        val hostLabel = runCatching { Uri.parse(dirUrl).host }.getOrNull() ?: "Home NAS"

        if (tryPropfind) {
            val propReq = Request.Builder().url(dirUrl)
                .method("PROPFIND", """<?xml version="1.0"?><d:propfind xmlns:d="DAV:"><d:prop><d:displayname/></d:prop></d:propfind>""".toRequestBody("application/xml".toMediaType()))
                .header("Depth", "1")
                .apply { authHeader?.let { header("Authorization", it) } }
                .build()
            runCatching {
                client.newCall(propReq).execute().use { resp ->
                    if (resp.isSuccessful || resp.code == 207) {
                        val xml = resp.body?.string().orEmpty()
                        val tracks = extractTracksFromLinks(davHrefRegex.findAll(xml).map { it.groupValues[1] }.toList(), dirUrl, hostLabel, "NAS WEBDAV")
                        if (tracks.isNotEmpty()) return tracks
                    }
                }
            }
        }

        val getReq = Request.Builder().url(dirUrl).apply { authHeader?.let { header("Authorization", it) } }.build()
        return client.newCall(getReq).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("NAS returned HTTP ${resp.code}")
            val body = resp.body?.string().orEmpty()
            if (body.trimStart().startsWith("#EXTM3U", true)) return@use M3uParser.parse(body, hostLabel)
            extractTracksFromLinks(hrefRegex.findAll(body).map { it.groupValues[1] }.toList(), dirUrl, hostLabel, "HOME NAS")
        }
    }

    private fun extractTracksFromLinks(links: List<String>, baseUrl: String, hostLabel: String, albumLabel: String): List<PlayableTrack> {
        val baseUri = Uri.parse(baseUrl)
        val origin = "${baseUri.scheme}://${baseUri.encodedAuthority}"
        val dirBase = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return links.distinct().mapNotNull { raw ->
            val decoded = Uri.decode(raw).trim()
            val ext = decoded.substringAfterLast('.', "").lowercase(Locale.US)
            if (ext !in MEDIA_EXTS) return@mapNotNull null
            val fullUrl = when {
                raw.startsWith("http://") || raw.startsWith("https://") -> raw
                raw.startsWith("/") -> "$origin$raw"
                else -> "$dirBase$raw"
            }
            val title = decoded.substringAfterLast('/').substringBeforeLast('.').replace('_', ' ').trim().ifBlank { "NAS Media" }
            PlayableTrack(
                id = "nas:${fullUrl.hashCode()}",
                title = title,
                artist = hostLabel,
                album = albumLabel,
                durationSeconds = null,
                streamUrl = fullUrl,
                coverArtUrl = null,
                format = ext.uppercase(Locale.US),
                isVideo = ext in VIDEO_EXTS,
            )
        }
    }

    private fun fetchJellyfin(client: OkHttpClient, base: String, apiKey: String): List<PlayableTrack> {
        val url = "$base/Items?Recursive=true&IncludeItemTypes=Audio,Movie,Episode,MusicVideo&Limit=60&api_key=${Uri.encode(apiKey)}"
        val req = Request.Builder().url(url).header("X-Emby-Token", apiKey).build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("Jellyfin returned HTTP ${resp.code}")
            val items = JSONObject(resp.body?.string().orEmpty()).optJSONArray("Items") ?: return@use emptyList()
            buildList {
                for (i in 0 until items.length()) {
                    val obj = items.optJSONObject(i) ?: continue
                    val id = obj.optString("Id").takeIf { it.isNotBlank() } ?: continue
                    val type = obj.optString("Type", "Audio")
                    val isVid = type != "Audio"
                    val stream = if (isVid) "$base/Videos/$id/stream?static=true&api_key=${Uri.encode(apiKey)}"
                    else "$base/Audio/$id/universal?api_key=${Uri.encode(apiKey)}"
                    add(
                        PlayableTrack(
                            id = "jellyfin:$id",
                            title = obj.optString("Name", "NAS Item"),
                            artist = obj.optJSONArray("Artists")?.optString(0)?.takeIf { it.isNotBlank() } ?: "Jellyfin NAS",
                            album = obj.optString("Album", type),
                            durationSeconds = obj.optLong("RunTimeTicks", 0L).takeIf { it > 0L }?.div(10_000_000.0),
                            streamUrl = stream,
                            coverArtUrl = "$base/Items/$id/Images/Primary?maxWidth=400",
                            format = if (isVid) "NAS VIDEO" else "JELLYFIN",
                            isVideo = isVid,
                        )
                    )
                }
            }
        }
    }

    private fun fetchSubsonic(client: OkHttpClient, base: String, user: String, pass: String): List<PlayableTrack> {
        val auth = "u=${Uri.encode(user)}&p=${Uri.encode(pass)}&v=1.16.1&c=EchoPulse&f=json"
        val req = Request.Builder().url("$base/rest/getRandomSongs?$auth&size=50").build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("Subsonic returned HTTP ${resp.code}")
            val songs = JSONObject(resp.body?.string().orEmpty()).optJSONObject("subsonic-response")
                ?.optJSONObject("randomSongs")?.optJSONArray("song") ?: return@use emptyList()
            buildList {
                for (i in 0 until songs.length()) {
                    val s = songs.optJSONObject(i) ?: continue
                    val id = s.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val isVid = s.optBoolean("isVideo", false)
                    add(
                        PlayableTrack(
                            id = "subsonic:$id",
                            title = s.optString("title", "NAS Track"),
                            artist = s.optString("artist", "Subsonic NAS"),
                            album = s.optString("album", "Home NAS"),
                            durationSeconds = s.optDouble("duration").takeIf { !it.isNaN() && it > 0 },
                            streamUrl = "$base/rest/stream?$auth&id=${Uri.encode(id)}",
                            coverArtUrl = s.optString("coverArt").takeIf { it.isNotBlank() }?.let { "$base/rest/getCoverArt?$auth&id=$it" },
                            format = s.optString("suffix", "NAS").uppercase(Locale.US),
                            isVideo = isVid,
                        )
                    )
                }
            }
        }
    }
}

// ---------------- 3. Open Stremio Add-On Protocol Client (Legal / Open / Self-Hosted Manifests) ----------------

object OpenStremioAddonClient {
    suspend fun loadAddonCatalog(client: OkHttpClient, manifestUrlInput: String): Pair<StremioAddonManifest, List<StremioCatalogItem>> =
        withContext(Dispatchers.IO) {
            val cleaned = manifestUrlInput.trim()
            val manifestUrl = if (cleaned.endsWith("manifest.json", true)) cleaned else "${cleaned.trimEnd('/')}/manifest.json"
            val baseUrl = manifestUrl.substringBeforeLast("/manifest.json")

            val manifestJson = client.newCall(Request.Builder().url(manifestUrl).build()).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Stremio add-on returned HTTP ${resp.code}")
                JSONObject(resp.body?.string().orEmpty())
            }
            val catalogs = manifestJson.optJSONArray("catalogs")
            val firstCat = catalogs?.optJSONObject(0)
            val catType = firstCat?.optString("type")?.takeIf { it.isNotBlank() } ?: "movie"
            val catId = firstCat?.optString("id")?.takeIf { it.isNotBlank() } ?: "top"
            val manifest = StremioAddonManifest(
                id = manifestJson.optString("id", baseUrl),
                name = manifestJson.optString("name", "Open Stremio Add-On"),
                description = manifestJson.optString("description", "Stremio compatible media catalog"),
                baseUrl = baseUrl,
                catalogType = catType,
                catalogId = catId,
            )

            val catUrl = "$baseUrl/catalog/${Uri.encode(catType)}/${Uri.encode(catId)}.json"
            val metas = client.newCall(Request.Builder().url(catUrl).build()).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Catalog endpoint returned HTTP ${resp.code}")
                JSONObject(resp.body?.string().orEmpty()).optJSONArray("metas")
            }
            val items = buildList {
                if (metas != null) for (i in 0 until minOf(metas.length(), 40)) {
                    val m = metas.optJSONObject(i) ?: continue
                    val id = m.optString("id").takeIf { it.isNotBlank() } ?: continue
                    add(
                        StremioCatalogItem(
                            id = id,
                            type = m.optString("type", catType),
                            name = m.optString("name", id),
                            posterUrl = m.optString("poster").takeIf { it.startsWith("http") },
                            description = m.optString("description").takeIf { it.isNotBlank() },
                            addonBaseUrl = baseUrl,
                        )
                    )
                }
            }
            manifest to items
        }

    suspend fun resolveDirectHttpStreams(client: OkHttpClient, item: StremioCatalogItem): List<PlayableTrack> =
        withContext(Dispatchers.IO) {
            val streamUrl = "${item.addonBaseUrl}/stream/${Uri.encode(item.type)}/${Uri.encode(item.id)}.json"
            val streams = client.newCall(Request.Builder().url(streamUrl).build()).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Stream resolver returned HTTP ${resp.code}")
                JSONObject(resp.body?.string().orEmpty()).optJSONArray("streams")
            } ?: return@withContext emptyList()

            buildList {
                for (i in 0 until streams.length()) {
                    val s = streams.optJSONObject(i) ?: continue
                    val directUrl = s.optString("url").takeIf { it.startsWith("http://") || it.startsWith("https://") } ?: continue
                    val label = s.optString("title").ifBlank { s.optString("name", "Direct Stream") }
                    add(
                        PlayableTrack(
                            id = "stremio:${item.id}:$i",
                            title = item.name,
                            artist = label.lineSequence().firstOrNull().orEmpty().ifBlank { "Stremio Add-On" },
                            album = "Stremio Open Add-On",
                            durationSeconds = null,
                            streamUrl = directUrl,
                            coverArtUrl = item.posterUrl,
                            format = "STREMIO VIDEO",
                            isVideo = true,
                        )
                    )
                }
            }
        }
}
