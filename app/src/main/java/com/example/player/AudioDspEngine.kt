package com.example.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import com.example.data.model.EqPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.roundToInt

data class EqBandInfo(
    val index: Int,
    val centerFreqLabel: String,
    val gainDb: Float,
)

data class DspState(
    val isEnabled: Boolean = false,
    val isHardwareAttached: Boolean = false,
    val selectedPreset: EqPreset = EqPreset.FLAT,
    val bands: List<EqBandInfo> = DEFAULT_BANDS,
    val minDb: Float = -12f,
    val maxDb: Float = 12f,
    val bassBoostStrength: Float = 0f, // 0f..1f
    val loudnessGainDb: Float = 0f, // 0f..9f dB
) {
    companion object {
        val DEFAULT_BANDS = listOf(
            EqBandInfo(0, "60 Hz", 0f),
            EqBandInfo(1, "230 Hz", 0f),
            EqBandInfo(2, "910 Hz", 0f),
            EqBandInfo(3, "3.6 kHz", 0f),
            EqBandInfo(4, "14 kHz", 0f),
        )
    }
}

class AudioDspEngine {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var attachedSessionId: Int = 0

    private val _state = MutableStateFlow(DspState())
    val state: StateFlow<DspState> = _state.asStateFlow()

    fun attachToAudioSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == attachedSessionId) return
        releaseEffectsOnly()
        attachedSessionId = audioSessionId

        var hardwareReady = false
        runCatching {
            val eq = Equalizer(0, audioSessionId)
            val numBands = eq.numberOfBands.toInt().coerceIn(1, 10)
            val range = eq.bandLevelRange
            val minDb = (range[0] / 100f).coerceIn(-15f, -6f)
            val maxDb = (range[1] / 100f).coerceIn(6f, 15f)
            val currentState = _state.value

            val bands = (0 until numBands).map { i ->
                val hz = eq.getCenterFreq(i.toShort()) / 1000
                val label = if (hz >= 1000) {
                    val khz = hz / 1000f
                    if (khz == khz.toInt().toFloat()) "${khz.toInt()} kHz"
                    else String.format("%.1f kHz", khz)
                } else {
                    "$hz Hz"
                }
                val existingGain = currentState.bands.getOrNull(i)?.gainDb ?: 0f
                val clampedGain = existingGain.coerceIn(minDb, maxDb)
                eq.setBandLevel(i.toShort(), (clampedGain * 100f).roundToInt().toShort())
                EqBandInfo(i, label, clampedGain)
            }
            eq.enabled = currentState.isEnabled
            equalizer = eq
            hardwareReady = true

            _state.update {
                it.copy(
                    isHardwareAttached = true,
                    minDb = minDb,
                    maxDb = maxDb,
                    bands = bands,
                )
            }
        }

        runCatching {
            val bb = BassBoost(0, audioSessionId)
            bb.enabled = _state.value.isEnabled && _state.value.bassBoostStrength > 0f
            bb.setStrength((_state.value.bassBoostStrength * 1000f).roundToInt().toShort())
            bassBoost = bb
        }

        runCatching {
            val le = LoudnessEnhancer(audioSessionId)
            le.enabled = _state.value.isEnabled && _state.value.loudnessGainDb > 0f
            le.setTargetGain((_state.value.loudnessGainDb * 100f).roundToInt())
            loudnessEnhancer = le
        }

        if (!hardwareReady) {
            _state.update { it.copy(isHardwareAttached = false) }
        }
    }

    fun setEnabled(enabled: Boolean) {
        _state.update { it.copy(isEnabled = enabled) }
        runCatching { equalizer?.enabled = enabled }
        runCatching { bassBoost?.enabled = enabled && _state.value.bassBoostStrength > 0f }
        runCatching { loudnessEnhancer?.enabled = enabled && _state.value.loudnessGainDb > 0f }
    }

    fun applyPreset(preset: EqPreset) {
        val current = _state.value
        val updatedBands = current.bands.mapIndexed { idx, band ->
            val targetGain = preset.bandGainsDb.getOrElse(idx) {
                preset.bandGainsDb.lastOrNull() ?: 0f
            }.coerceIn(current.minDb, current.maxDb)
            runCatching {
                equalizer?.setBandLevel(
                    idx.toShort(),
                    (targetGain * 100f).roundToInt().toShort()
                )
            }
            band.copy(gainDb = targetGain)
        }
        val shouldEnable = preset != EqPreset.FLAT || current.isEnabled
        _state.update {
            it.copy(
                isEnabled = shouldEnable,
                selectedPreset = preset,
                bands = updatedBands,
            )
        }
        runCatching { equalizer?.enabled = shouldEnable }
    }

    fun setBandGain(bandIndex: Int, gainDb: Float) {
        val current = _state.value
        val clamped = gainDb.coerceIn(current.minDb, current.maxDb)
        runCatching {
            equalizer?.setBandLevel(
                bandIndex.toShort(),
                (clamped * 100f).roundToInt().toShort()
            )
            equalizer?.enabled = true
        }
        _state.update { state ->
            state.copy(
                isEnabled = true,
                bands = state.bands.map { band ->
                    if (band.index == bandIndex) band.copy(gainDb = clamped) else band
                }
            )
        }
    }

    fun setBassBoost(strengthFraction: Float) {
        val clamped = strengthFraction.coerceIn(0f, 1f)
        val enable = clamped > 0.01f
        _state.update { it.copy(isEnabled = it.isEnabled || enable, bassBoostStrength = clamped) }
        runCatching {
            bassBoost?.setStrength((clamped * 1000f).roundToInt().toShort())
            bassBoost?.enabled = _state.value.isEnabled && enable
        }
    }

    fun setLoudnessGain(gainDb: Float) {
        val clamped = gainDb.coerceIn(0f, 9f)
        val enable = clamped > 0.05f
        _state.update { it.copy(isEnabled = it.isEnabled || enable, loudnessGainDb = clamped) }
        runCatching {
            loudnessEnhancer?.setTargetGain((clamped * 100f).roundToInt())
            loudnessEnhancer?.enabled = _state.value.isEnabled && enable
        }
    }

    private fun releaseEffectsOnly() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        loudnessEnhancer = null
    }

    fun release() {
        releaseEffectsOnly()
        attachedSessionId = 0
    }
}
