# med34 desktop media architecture

**Status:** Architecture proposal, based on the current repository. This document does not claim that a Windows desktop app already exists.

## 1. Verified current implementation

The repository is currently a single Android application module (**:app**). It has no Kotlin Multiplatform commonMain, no Compose Desktop application, and no Windows packaging task.

Playback is already isolated from most UI code, which gives us a useful starting seam:

- **ArchiveViewModel** owns an **ArchivePlayerController** and exposes its playback state as StateFlow.
- **ArchivePlayerController** owns queue orchestration, shuffle/repeat, seeking, timers, subtitles, and the playback-state model.
- The same controller directly creates and controls a shared Media3 ExoPlayer.
- **ArchivePlaybackService** uses that same ExoPlayer to create the Android MediaSession.
- Video output is attached through Android SurfaceView.
- **AudioDspEngine** attaches Android audio effects using the Media3 audio-session ID.

The controller is therefore an application-facing facade, but it is not yet a platform-neutral player abstraction. Media3 types, Android context, video surfaces, and Android audio-session behavior remain inside the Android implementation.

## 2. Target architecture

Keep the existing Android app working while extracting a small, platform-neutral media contract. Do not move the whole app to Kotlin Multiplatform in one risky step.

~~~text
med34/
├── app/                         # Existing Android app; keep its package ID
├── media-core/                  # Future KMP module: common playback contracts
│   └── src/
│       ├── commonMain/
│       ├── androidMain/
│       └── jvmMain/
├── desktopApp/                  # Future Compose Desktop Windows application
└── gradle/
~~~

The common contract should describe media and playback behavior, not Android or desktop UI objects.

~~~kotlin
data class MediaRequest(
    val id: String,
    val uri: String,
    val mimeType: String? = null,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val artworkUri: String? = null,
    val requestHeaders: Map<String, String> = emptyMap(),
)

data class EngineSnapshot(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val error: String? = null,
)

data class EngineCapabilities(
    val liveHls: Boolean,
    val vodHls: Boolean,
    val externalSubtitles: Boolean,
    val videoOutput: Boolean,
    val playbackSpeed: Boolean,
    val pitchControl: Boolean,
    val skipSilence: Boolean,
    val platformAudioEffects: Boolean,
)

interface PlaybackEngine {
    val snapshot: kotlinx.coroutines.flow.StateFlow<EngineSnapshot>
    val capabilities: EngineCapabilities

    fun prepare(media: MediaRequest, autoPlay: Boolean = true)
    fun play()
    fun pause()
    fun stop()
    fun seekTo(positionMs: Long)
    fun setPlaybackSpeed(speed: Float, pitch: Float)
    fun setVolume(volume: Float)
    fun release()
}
~~~

The final API should be adjusted during implementation and tested with the existing controller. The interface deliberately does not expose Android Context, ExoPlayer, Player.Listener, SurfaceView, or an Android audio-session ID.

## 3. Ownership boundaries

| Layer | Owns |
|---|---|
| Shared playback contract | Media request, playback snapshot, capabilities, engine controls |
| App-level playback coordinator | Queue, shuffle, repeat, sleep timer, A–B loop, history, sync, user-facing errors |
| Android engine adapter | Media3/ExoPlayer, Android video surface, MediaSession bridge, Android audio focus and audio-session integration |
| Desktop engine adapter | JVM media backend, desktop video component, desktop audio output and native packaging |
| Shared subtitle/domain logic | Subtitle parsing and cue timing where code is genuinely platform-neutral |
| Platform UI | Android Compose/TalkBack/TV controls and future desktop Compose/accessibility/keyboard controls |

Important constraint: **ArchivePlaybackService** must continue to control the exact same Android player instance used by the app. The MediaSession bridge should be Android-specific; the common interface must not force a second ExoPlayer instance or leak Media3 into shared code.

Android-only DSP should remain in the Android source set until a separate desktop DSP implementation is proven. Desktop parity must be capability-driven rather than simulated.

## 4. Backend strategy

### Android

Keep Media3/ExoPlayer as the Android backend. Preserve the current HLS configuration, user agent, redirect behavior, fast-start buffering, audio focus, media notification/session, Android TV controls, and TalkBack behavior.

### Windows desktop

Do a small backend proof-of-concept before choosing a dependency. Evaluate a VLC-backed JVM adapter (including VLCJ/native-runtime deployment) against maintained Kotlin/JVM or Compose Multiplatform media options. Pick one only after it passes the HLS, redirect, codec, subtitle, and packaging tests below.

Do not assume Media3 is a desktop JVM engine, and do not bundle a large native runtime until its license, architecture support, update model, and installer size have been checked.

## 5. Migration sequence

1. **Characterize the current player.** Add tests around queue transitions, repeat/shuffle, seeking, sleep timer, track-end behavior, and error state before changing the implementation.
2. **Extract the contract.** Create **media-core** and move only pure Kotlin media descriptors, snapshots, capabilities, and shared playback interfaces into commonMain.
3. **Wrap Android Media3.** Move ExoPlayer calls behind **Media3PlaybackEngine**. Keep the MediaSession bridge and SurfaceView attachment in Android-specific code. Verify that app and service share one player.
4. **Keep orchestration stable.** Make **ArchivePlayerController** depend on the engine contract without changing the existing Compose/ViewModel API. Keep queue, history, subtitle state, DSP, and JamSync behavior intact.
5. **Build a desktop shell.** Add a separate **desktopApp** entry point and reuse only the modules that compile on JVM. Do not move Android-specific screens or services into common code merely to force reuse.
6. **Prove the desktop backend.** Start with audio playback and direct HTTP streams, then VOD HLS, live HLS, video, and external subtitles. Add a Windows installer only after the backend and UI pass tests.
7. **Add desktop CI separately.** A future workflow should build and test desktopApp and publish a real Windows installer under a distinct desktop release namespace. Keep it separate from both Android APK workflows.

## 6. Desktop-player acceptance tests

A Windows backend is not ready for release until it passes:

- MP3/AAC and at least one lossless format supported by the selected backend.
- Direct HTTP streams, redirects, request headers/user agent, and long-running live HLS.
- VOD HLS seek, pause/resume, buffering recovery, and track-end behavior.
- Video aspect modes and stable audio/video synchronization.
- External SRT and ASS subtitles, timing offsets, and Persian RTL/ZWNJ rendering.
- Playback speed and pitch behavior, with unsupported controls reported as unavailable.
- Repeat, shuffle, queue changes, sleep timer, and clean shutdown/restart.
- Keyboard navigation, screen-reader/accessibility review, and high-contrast behavior.
- Clean install and uninstall on supported 64-bit Windows versions, with native dependencies included and documented.

## 7. Release naming: do not confuse runner with target

| Release tag | What it contains |
|---|---|
| vX.Y.Z | Official Android unsigned APK release |
| vX.Y.Z-windows | Android unsigned APK built on a Windows runner; prerelease channel, not a Windows desktop app |
| Future desktop-vX.Y.Z-windows | Reserved for an actual Windows desktop installer once desktopApp exists |

The current Windows runner workflow does not produce .exe or .msi. A real Windows executable requires the separate desktop application and packaging work described above.
