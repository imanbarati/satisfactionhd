package com.example.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.SurfaceView
import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.example.data.model.EqPreset
import com.example.data.model.PlayableTrack
import com.example.data.model.RepeatMode
import com.example.data.model.SleepTimerState
import com.example.data.model.SubtitleCue
import com.example.data.model.VideoAspectMode
import com.example.data.network.NetworkModule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Immutable
data class PlaybackState(
    val currentTrack: PlayableTrack? = null,
    val queue: List<PlayableTrack> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val playbackPitch: Float = 1.0f,
    val skipSilenceEnabled: Boolean = false,
    val loopStartMs: Long? = null,
    val loopEndMs: Long? = null,
    val sleepTimer: SleepTimerState = SleepTimerState.Off,
    // PotPlayer Video & SoftSub state
    val hasVideoOutput: Boolean = false,
    val videoAspectRatio: Float = 16f / 9f,
    val videoAspectMode: VideoAspectMode = VideoAspectMode.FIT,
    val videoModePreferred: Boolean = true,
    val subtitleCues: List<SubtitleCue> = emptyList(),
    val subtitleLabel: String? = null,
    val subtitleDelayMs: Long = 0L,
    val subtitlePersianNormalize: Boolean = true,
    val subtitleScale: Float = 1.0f,
    val errorMessage: String? = null,
) {
    val activeSubtitleText: String?
        get() = if (subtitleCues.isEmpty()) null else SubtitleEngine.activeCueAt(subtitleCues, positionMs, subtitleDelayMs)?.text
}

@Immutable
data class ActiveTrackSummary(
    val trackId: String? = null,
    val isPlaying: Boolean = false,
    val hasActiveTrack: Boolean = false,
)

class ArchivePlayerController(
    context: Context,
    private val onTrackStarted: (PlayableTrack) -> Unit,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var positionJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var rawSubtitleText: String? = null

    private val dspEngine = AudioDspEngine()
    val dspState: StateFlow<DspState> = dspEngine.state

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val exoPlayer: ExoPlayer = getSharedExoPlayer(appContext)

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) startPositionUpdates() else stopPositionUpdates()
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                val ratio = (videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
                _state.update { it.copy(hasVideoOutput = true, videoAspectRatio = ratio.coerceIn(0.5f, 3.0f)) }
            }
        }

        @OptIn(UnstableApi::class)
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId > 0) dspEngine.attachToAudioSession(audioSessionId)
        }

        @OptIn(UnstableApi::class)
        override fun onPlaybackStateChanged(playbackState: Int) {
            val dur = exoPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L }
                ?: _state.value.currentTrack?.durationSeconds?.times(1000.0)?.toLong() ?: 0L
            if (playbackState == Player.STATE_READY) {
                val sid = exoPlayer.audioSessionId
                if (sid != C.AUDIO_SESSION_ID_UNSET && sid > 0) dspEngine.attachToAudioSession(sid)
            }
            _state.update {
                it.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    durationMs = dur,
                    positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                    errorMessage = if (playbackState == Player.STATE_READY) null else it.errorMessage,
                )
            }
            if (playbackState == Player.STATE_ENDED) handleTrackEnded()
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update { it.copy(isPlaying = false, isBuffering = false, errorMessage = "Playback error: ${error.localizedMessage ?: "Unable to stream media"}") }
        }
    }

    init { exoPlayer.addListener(listener) }

    // PotPlayer Video Surface & SoftSub controls
    fun attachVideoSurface(surfaceView: SurfaceView?) { exoPlayer.setVideoSurfaceView(surfaceView) }
    fun toggleVideoModePreferred() = _state.update { it.copy(videoModePreferred = !it.videoModePreferred) }
    fun cycleVideoAspectMode() = _state.update { s ->
        val entries = VideoAspectMode.entries
        s.copy(videoAspectMode = entries[(entries.indexOf(s.videoAspectMode) + 1) % entries.size])
    }

    fun loadSubtitleText(rawText: String, label: String) {
        rawSubtitleText = rawText
        val cues = SubtitleEngine.parse(rawText, _state.value.subtitlePersianNormalize)
        _state.update { it.copy(subtitleCues = cues, subtitleLabel = label, subtitleDelayMs = 0L) }
    }

    fun togglePersianSubtitleNormalizer() {
        val next = !_state.value.subtitlePersianNormalize
        val reparsed = rawSubtitleText?.let { SubtitleEngine.parse(it, next) } ?: _state.value.subtitleCues
        _state.update { it.copy(subtitlePersianNormalize = next, subtitleCues = reparsed) }
    }

    fun shiftSubtitleDelay(deltaMs: Long) = _state.update { it.copy(subtitleDelayMs = (it.subtitleDelayMs + deltaMs).coerceIn(-30_000L, 30_000L)) }
    fun cycleSubtitleScale() = _state.update { s -> s.copy(subtitleScale = when { s.subtitleScale < 1.15f -> 1.25f; s.subtitleScale < 1.4f -> 1.5f; else -> 0.9f }) }
    fun clearSubtitles() { rawSubtitleText = null; _state.update { it.copy(subtitleCues = emptyList(), subtitleLabel = null, subtitleDelayMs = 0L) } }
    fun exportNormalizedAssText(): String? = _state.value.subtitleCues.takeIf { it.isNotEmpty() }?.let { SubtitleEngine.exportNormalizedAss(it, _state.value.currentTrack?.title ?: "med34") }

    fun playQueue(tracks: List<PlayableTrack>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safe = startIndex.coerceIn(0, tracks.lastIndex)
        _state.update { it.copy(queue = tracks, currentIndex = safe, loopStartMs = null, loopEndMs = null, errorMessage = null) }
        loadAndPlayIndex(safe)
    }

    fun playNext(track: PlayableTrack) {
        val c = _state.value
        if (c.queue.isEmpty() || c.currentIndex < 0) { playQueue(listOf(track), 0); return }
        val updated = c.queue.toMutableList().apply { add((c.currentIndex + 1).coerceAtMost(size), track) }
        _state.update { it.copy(queue = updated) }
    }

    fun addToQueue(track: PlayableTrack) {
        val c = _state.value
        if (c.queue.isEmpty() || c.currentIndex < 0) playQueue(listOf(track), 0) else _state.update { it.copy(queue = it.queue + track) }
    }

    fun removeFromQueue(index: Int) {
        val c = _state.value
        if (index !in c.queue.indices) return
        if (c.queue.size == 1) {
            exoPlayer.stop()
            _state.update { it.copy(queue = emptyList(), currentTrack = null, currentIndex = -1, isPlaying = false, positionMs = 0L, durationMs = 0L, hasVideoOutput = false) }
            return
        }
        val updated = c.queue.toMutableList().apply { removeAt(index) }
        when {
            index < c.currentIndex -> _state.update { it.copy(queue = updated, currentIndex = c.currentIndex - 1) }
            index == c.currentIndex -> { val n = index.coerceAtMost(updated.lastIndex); _state.update { it.copy(queue = updated, currentIndex = n) }; loadAndPlayIndex(n) }
            else -> _state.update { it.copy(queue = updated) }
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val c = _state.value
        if (fromIndex !in c.queue.indices || toIndex !in c.queue.indices || fromIndex == toIndex) return
        val updated = c.queue.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
        val newIdx = when {
            c.currentIndex == fromIndex -> toIndex
            fromIndex < c.currentIndex && toIndex >= c.currentIndex -> c.currentIndex - 1
            fromIndex > c.currentIndex && toIndex <= c.currentIndex -> c.currentIndex + 1
            else -> c.currentIndex
        }
        _state.update { it.copy(queue = updated, currentIndex = newIdx) }
    }

    fun selectQueueIndex(index: Int) { if (index in _state.value.queue.indices) loadAndPlayIndex(index) }

    fun togglePlayPause() {
        if (_state.value.currentTrack == null) return
        if (exoPlayer.isPlaying) exoPlayer.pause() else {
            ensureBackgroundSessionService()
            exoPlayer.volume = 1f
            if (exoPlayer.playbackState == Player.STATE_ENDED) exoPlayer.seekTo(0L)
            if (exoPlayer.playbackState == Player.STATE_IDLE) loadAndPlayIndex(_state.value.currentIndex) else exoPlayer.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        exoPlayer.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun seekByDelta(deltaMs: Long) {
        val dur = _state.value.durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
        seekTo((exoPlayer.currentPosition.coerceAtLeast(0L) + deltaMs).coerceIn(0L, dur))
    }

    fun skipNext() {
        val c = _state.value
        if (c.queue.isEmpty()) return
        val next = if (c.shuffleEnabled && c.queue.size > 1) c.queue.indices.filter { it != c.currentIndex }.random()
        else if (c.currentIndex + 1 < c.queue.size) c.currentIndex + 1
        else if (c.repeatMode == RepeatMode.ALL) 0 else return
        loadAndPlayIndex(next)
    }

    fun skipPrevious() {
        val c = _state.value
        if (c.queue.isEmpty()) return
        if (exoPlayer.currentPosition > 3500L) { seekTo(0L); return }
        loadAndPlayIndex((c.currentIndex - 1).coerceAtLeast(0))
    }

    fun toggleShuffle() = _state.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    fun cycleRepeatMode() = _state.update { s ->
        s.copy(repeatMode = when (s.repeatMode) { RepeatMode.OFF -> RepeatMode.ALL; RepeatMode.ALL -> RepeatMode.ONE; RepeatMode.ONE -> RepeatMode.OFF })
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 3.0f)
        exoPlayer.playbackParameters = PlaybackParameters(clamped, _state.value.playbackPitch)
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    fun setPlaybackPitch(pitch: Float) {
        val clamped = pitch.coerceIn(0.85f, 1.15f)
        exoPlayer.playbackParameters = PlaybackParameters(_state.value.playbackSpeed, clamped)
        _state.update { it.copy(playbackPitch = clamped) }
    }

    @OptIn(UnstableApi::class)
    fun setSkipSilence(enabled: Boolean) { exoPlayer.skipSilenceEnabled = enabled; _state.update { it.copy(skipSilenceEnabled = enabled) } }

    fun setLoopPointA() {
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        _state.update { s -> s.copy(loopStartMs = pos, loopEndMs = s.loopEndMs?.takeIf { it > pos + 500L }) }
    }

    fun setLoopPointB() {
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val start = _state.value.loopStartMs ?: 0L
        if (pos > start + 500L) { _state.update { it.copy(loopStartMs = start, loopEndMs = pos) }; exoPlayer.seekTo(start) }
    }

    fun clearAbLoop() = _state.update { it.copy(loopStartMs = null, loopEndMs = null) }

    fun setSleepTimerMinutes(minutes: Int) {
        sleepTimerJob?.cancel(); exoPlayer.volume = 1f
        if (minutes <= 0) { _state.update { it.copy(sleepTimer = SleepTimerState.Off) }; return }
        var remaining = minutes * 60L
        _state.update { it.copy(sleepTimer = SleepTimerState.Countdown(remaining)) }
        sleepTimerJob = scope.launch {
            while (remaining > 0L && isActive) {
                delay(1000L); remaining--
                if (remaining in 1L..8L) exoPlayer.volume = (remaining / 8f).coerceIn(0.05f, 1f)
                _state.update { it.copy(sleepTimer = SleepTimerState.Countdown(remaining)) }
            }
            if (isActive) { exoPlayer.pause(); exoPlayer.volume = 1f; _state.update { it.copy(sleepTimer = SleepTimerState.Off) } }
        }
    }

    fun setSleepTimerEndOfTrack() { sleepTimerJob?.cancel(); exoPlayer.volume = 1f; _state.update { it.copy(sleepTimer = SleepTimerState.EndOfTrack) } }
    fun cancelSleepTimer() { sleepTimerJob?.cancel(); exoPlayer.volume = 1f; _state.update { it.copy(sleepTimer = SleepTimerState.Off) } }

    fun setDspEnabled(enabled: Boolean) = dspEngine.setEnabled(enabled)
    fun applyEqPreset(preset: EqPreset) = dspEngine.applyPreset(preset)
    fun setEqBandGain(index: Int, gainDb: Float) = dspEngine.setBandGain(index, gainDb)
    fun setBassBoost(strength: Float) = dspEngine.setBassBoost(strength)
    fun setLoudnessGain(gainDb: Float) = dspEngine.setLoudnessGain(gainDb)
    fun dismissError() = _state.update { it.copy(errorMessage = null) }

    private fun handleTrackEnded() {
        val c = _state.value
        if (c.sleepTimer is SleepTimerState.EndOfTrack) { _state.update { it.copy(isPlaying = false, sleepTimer = SleepTimerState.Off) }; return }
        when {
            c.repeatMode == RepeatMode.ONE -> { exoPlayer.seekTo(0L); exoPlayer.play() }
            c.shuffleEnabled && c.queue.size > 1 -> skipNext()
            c.currentIndex + 1 < c.queue.size -> loadAndPlayIndex(c.currentIndex + 1)
            c.repeatMode == RepeatMode.ALL && c.queue.isNotEmpty() -> loadAndPlayIndex(0)
            else -> _state.update { it.copy(isPlaying = false) }
        }
    }

    private fun loadAndPlayIndex(index: Int) {
        val track = _state.value.queue.getOrNull(index) ?: return
        ensureBackgroundSessionService()
        _state.update {
            it.copy(
                currentTrack = track, currentIndex = index, positionMs = 0L,
                durationMs = track.durationSeconds?.times(1000.0)?.toLong() ?: 0L,
                isBuffering = true, loopStartMs = null, loopEndMs = null,
                hasVideoOutput = track.supportsVideoSurface, errorMessage = null,
            )
        }
        val meta = MediaMetadata.Builder().setTitle(track.title).setArtist(track.artist).setAlbumTitle(track.album).apply {
            track.coverArtUrl?.takeIf { it.startsWith("http") }?.let { setArtworkUri(Uri.parse(it)) }
        }.build()
        exoPlayer.volume = 1f
        exoPlayer.stop()
        exoPlayer.setMediaItem(MediaItem.Builder().setMediaId(track.id).setUri(track.streamUrl).setMediaMetadata(meta).build())
        exoPlayer.playbackParameters = PlaybackParameters(_state.value.playbackSpeed, _state.value.playbackPitch)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
        onTrackStarted(track)
    }

    private fun ensureBackgroundSessionService() {
        runCatching { appContext.startService(Intent(appContext, ArchivePlaybackService::class.java)) }
    }

    private fun startPositionUpdates() {
        positionJob?.cancel()
        positionJob = scope.launch {
            while (isActive) {
                val snap = _state.value
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: snap.durationMs
                val a = snap.loopStartMs; val b = snap.loopEndMs
                if (a != null && b != null && pos >= b) exoPlayer.seekTo(a)
                if (pos != snap.positionMs || dur != snap.durationMs) {
                    _state.update { it.copy(positionMs = pos, durationMs = dur) }
                }
                val needsHighFreq = snap.subtitleCues.isNotEmpty() || (a != null && b != null)
                delay(if (needsHighFreq) 250L else 850L)
            }
        }
    }

    private fun stopPositionUpdates() { positionJob?.cancel(); positionJob = null }

    fun release() {
        stopPositionUpdates(); sleepTimerJob?.cancel(); exoPlayer.removeListener(listener); dspEngine.release()
    }

    companion object {
        @Volatile private var sharedPlayer: ExoPlayer? = null

        @OptIn(UnstableApi::class)
        fun getSharedExoPlayer(context: Context): ExoPlayer = sharedPlayer ?: synchronized(this) {
            sharedPlayer ?: run {
                val httpFactory = DefaultHttpDataSource.Factory()
                    .setUserAgent(NetworkModule.USER_AGENT)
                    .setAllowCrossProtocolRedirects(true)
                    .setConnectTimeoutMs(10_000)
                    .setReadTimeoutMs(20_000)
                // Fast-start LoadControl: starts audio/video playback ~2x faster
                val loadControl = DefaultLoadControl.Builder()
                    .setBufferDurationsMs(12_000, 35_000, 600, 1_200)
                    .setPrioritizeTimeOverSizeThresholds(true)
                    .build()
                ExoPlayer.Builder(context.applicationContext)
                    .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(context.applicationContext, httpFactory)))
                    .setLoadControl(loadControl)
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
                    .setHandleAudioBecomingNoisy(true)
                    .build()
            }.also { sharedPlayer = it }
        }
    }
}
