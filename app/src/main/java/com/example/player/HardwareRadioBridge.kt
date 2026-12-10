package com.example.player

import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import com.example.data.model.RadioHardwareStatus

/**
 * Monitors real Android audio routing (Wired Headset / USB-C / Bluetooth / Phone Speaker),
 * loudspeaker toggle (matching Samsung Radio's speaker toggle), Samsung stock FM chip presence,
 * and active network transport (Wi-Fi, Cellular, or Android 15+ Satellite link).
 */
class HardwareRadioBridge(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private var speakerForced = false

    fun queryStatus(): RadioHardwareStatus {
        val devices = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
        val hasWired = devices.any {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        val hasBt = devices.any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
        }

        val activeLabel = when {
            speakerForced -> "Phone Loudspeaker"
            hasWired -> "Wired Headset (Antenna Ready)"
            hasBt -> "Bluetooth Audio"
            else -> "Phone Speaker"
        }

        val (netLabel, isSat) = queryNetworkTransport()
        val hasSamsungFm = runCatching {
            appContext.packageManager.getLaunchIntentForPackage(SAMSUNG_FM_PACKAGE) != null
        }.getOrDefault(false)

        return RadioHardwareStatus(
            wiredHeadsetConnected = hasWired,
            bluetoothConnected = hasBt,
            speakerOutputForced = speakerForced,
            activeAudioOutputLabel = activeLabel,
            networkTransportLabel = netLabel,
            isSatelliteTransport = isSat,
            hasSamsungFmApp = hasSamsungFm,
        )
    }

    fun toggleSpeakerOutput(): RadioHardwareStatus {
        speakerForced = !speakerForced
        val am = audioManager
        if (am != null) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (speakerForced) {
                        val speaker = am.availableCommunicationDevices.firstOrNull {
                            it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                        }
                        if (speaker != null) {
                            am.setCommunicationDevice(speaker)
                        }
                    } else {
                        am.clearCommunicationDevice()
                    }
                } else {
                    @Suppress("DEPRECATION")
                    am.isSpeakerphoneOn = speakerForced
                }
            }
        }
        return queryStatus()
    }

    fun launchSamsungFmChipApp(): Boolean {
        val intent = appContext.packageManager
            .getLaunchIntentForPackage(SAMSUNG_FM_PACKAGE)
            ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            ?: return false
        return runCatching {
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun queryNetworkTransport(): Pair<String, Boolean> {
        val cm = connectivityManager ?: return "Online" to false
        val active = cm.activeNetwork ?: return "Offline (Local & Cached Only)" to false
        val caps = cm.getNetworkCapabilities(active) ?: return "Connected" to false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM &&
            caps.hasTransport(NetworkCapabilities.TRANSPORT_SATELLITE)
        ) {
            return "Android Satellite Link Active" to true
        }
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi / Starlink Ready" to false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet / Dishy Link" to false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular Broadcast Link" to false
            else -> "Network Connected" to false
        }
    }

    companion object {
        const val SAMSUNG_FM_PACKAGE = "com.sec.android.app.fm"
    }
}
