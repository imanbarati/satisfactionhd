package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.model.EqPreset
import com.example.data.model.PlayableTrack
import com.example.data.model.RepeatMode as PlayerRepeatMode
import com.example.data.model.SleepTimerState
import com.example.data.model.TrackLyrics
import com.example.data.model.VisualizerMode
import com.example.player.DspState
import com.example.player.PlaybackState
import com.example.ui.AsyncState
import com.example.ui.components.AnimatedSpectrumBars
import com.example.ui.components.ArchiveArtwork
import com.example.ui.components.MetadataPill
import com.example.ui.components.MorphingPlayPauseButton
import com.example.ui.components.ReelToReelTapeDeckCanvas
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioSpectrumWaveCanvas
import com.example.ui.components.formatBytes
import com.example.ui.components.formatDurationMs

private enum class PlayerStudioPage(val label: String) { DECK("Player"), LYRICS("Lyrics"), DSP("EQ & FX"), QUEUE("Queue") }

@Composable
fun MiniPlayerBar(
    playbackState: PlaybackState,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = playbackState.currentTrack ?: return
    val progress = if (playbackState.durationMs > 0L) (playbackState.positionMs.toFloat() / playbackState.durationMs).coerceIn(0f, 1f) else 0f

    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).clip(RoundedCornerShape(18.dp))
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .clickable(onClick = onExpand)
            .semantics { contentDescription = "Mini player, now playing ${track.title} by ${track.artist}. Double tap to open full player." }
            .testTag("mini_player_bar"),
        color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 6.dp, shape = RoundedCornerShape(18.dp)
    ) {
        Column {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                ArchiveArtwork(track.coverArtUrl, null, cornerRadius = 10.dp, modifier = Modifier.size(46.dp))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AnimatedSpectrumBars(playbackState.isPlaying, barCount = 3, modifier = Modifier.size(12.dp))
                        Text(track.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(
                        text = when {
                            playbackState.isBuffering -> stringResource(R.string.player_buffering)
                            track.isLiveStream -> "LIVE · ${track.artist} · ${track.format}"
                            else -> "${track.artist} · ${track.format}"
                        },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onTogglePlayPause, modifier = Modifier.minimumInteractiveComponentSize().testTag("mini_player_play_pause")) {
                    if (playbackState.isBuffering) CircularProgressIndicator(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    else Icon(if (playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, stringResource(if (playbackState.isPlaying) R.string.player_pause_desc else R.string.player_play_desc), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                }
                IconButton(onClick = onSkipNext, modifier = Modifier.minimumInteractiveComponentSize().testTag("mini_player_next")) {
                    Icon(Icons.Filled.SkipNext, stringResource(R.string.player_next_desc), modifier = Modifier.size(24.dp))
                }
            }
            if (playbackState.isBuffering) LinearProgressIndicator(color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().height(3.dp))
            else LinearProgressIndicator(progress = { if (track.isLiveStream) 1f else progress }, color = if (track.isLiveStream) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().height(3.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FullNowPlayingOverlay(
    playbackState: PlaybackState,
    dspState: DspState,
    lyricsState: AsyncState<TrackLyrics?>,
    visualizerMode: VisualizerMode,
    isBookmarked: Boolean,
    isOfflineCached: Boolean,
    downloadProgress: Float?,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBackward5s: () -> Unit,
    onSeekForward5s: () -> Unit,
    onSeekBackward15s: () -> Unit,
    onSeekForward15s: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleBookmark: (PlayableTrack) -> Unit,
    onDownloadOffline: (PlayableTrack) -> Unit,
    onOpenPlaylistPicker: (PlayableTrack) -> Unit,
    onToggleVisualizerMode: () -> Unit,
    onAttachVideoSurface: (SurfaceView?) -> Unit,
    onToggleVideoMode: () -> Unit,
    onCycleVideoAspect: () -> Unit,
    onImportSubtitleFile: (Uri?) -> Unit,
    onTogglePersianSubNormalizer: () -> Unit,
    onShiftSubtitleDelay: (Long) -> Unit,
    onCycleSubtitleScale: () -> Unit,
    onClearSubtitles: () -> Unit,
    onExportNormalizedAss: () -> String?,
    onSelectQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onSetDspEnabled: (Boolean) -> Unit,
    onApplyEqPreset: (EqPreset) -> Unit,
    onSetEqBandGain: (Int, Float) -> Unit,
    onSetBassBoost: (Float) -> Unit,
    onSetLoudnessGain: (Float) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetPitch: (Float) -> Unit,
    onSetSkipSilence: (Boolean) -> Unit,
    onSetLoopA: () -> Unit,
    onSetLoopB: () -> Unit,
    onClearAbLoop: () -> Unit,
    onSetSleepMinutes: (Int) -> Unit,
    onSetSleepEndOfTrack: () -> Unit,
    onCancelSleepTimer: () -> Unit,
    onRetryLyrics: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onCollapse)
    val track = playbackState.currentTrack ?: return
    val context = LocalContext.current
    val subtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), onImportSubtitleFile)

    var activePage by remember { mutableStateOf(PlayerStudioPage.DECK) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var sliderDragFraction by remember { mutableFloatStateOf(0f) }

    val durationMs = playbackState.durationMs.coerceAtLeast(1L)
    val sliderValue = if (isDraggingSlider) sliderDragFraction else (playbackState.positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
    val showVideoDeck = (playbackState.hasVideoOutput || track.supportsVideoSurface) && playbackState.videoModePreferred

    val auraPulse by rememberInfiniteTransition(label = "aura").animateFloat(0.85f, 1.15f, infiniteRepeatable(tween(3600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")
    val artworkScale by animateFloatAsState(if (playbackState.isPlaying) 1.0f else 0.92f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow), label = "art_scale")
    val amberGlow = MaterialTheme.colorScheme.primary.copy(alpha = if (playbackState.isPlaying) 0.25f else 0.12f)
    val tealGlow = MaterialTheme.colorScheme.secondary.copy(alpha = if (playbackState.isPlaying) 0.16f else 0.08f)

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().drawBehind {
                drawRect(Brush.radialGradient(listOf(amberGlow, Color.Transparent), Offset(size.width * 0.22f, size.height * 0.22f), size.width * 0.85f * auraPulse))
                drawRect(Brush.radialGradient(listOf(tealGlow, Color.Transparent), Offset(size.width * 0.84f, size.height * 0.64f), size.width * 0.72f * (2f - auraPulse)))
            }.statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Header
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCollapse, modifier = Modifier.minimumInteractiveComponentSize().testTag("player_collapse_button")) {
                    Icon(Icons.Filled.KeyboardArrowDown, stringResource(R.string.player_collapse_desc), modifier = Modifier.size(30.dp))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.player_now_playing), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = when {
                            showVideoDeck -> "PotPlayer Video · ${playbackState.videoAspectMode.label}"
                            track.isLiveStream -> stringResource(R.string.player_source_radio)
                            track.isOfflineCached -> stringResource(R.string.player_source_offline)
                            track.isLocal -> stringResource(R.string.player_source_local)
                            else -> stringResource(R.string.player_source_archive)
                        },
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    if (track.supportsVideoSurface || playbackState.hasVideoOutput) {
                        IconButton(onClick = onToggleVideoMode, modifier = Modifier.minimumInteractiveComponentSize().testTag("player_toggle_video")) {
                            Icon(if (showVideoDeck) Icons.Filled.MusicNote else Icons.Filled.Movie, "Switch Video/Audio view")
                        }
                    }
                    IconButton(onClick = { onOpenPlaylistPicker(track) }, modifier = Modifier.minimumInteractiveComponentSize().testTag("player_add_playlist_button")) {
                        Icon(Icons.AutoMirrored.Filled.PlaylistAdd, stringResource(R.string.track_add_playlist_desc))
                    }
                }
            }

            // Studio Page Switcher
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                PlayerStudioPage.entries.forEachIndexed { idx, page ->
                    SegmentedButton(
                        selected = activePage == page, onClick = { activePage = page },
                        shape = SegmentedButtonDefaults.itemShape(idx, PlayerStudioPage.entries.size),
                        modifier = Modifier.testTag("player_tab_${page.name.lowercase()}")
                    ) { Text(page.label, style = MaterialTheme.typography.labelLarge, maxLines = 1) }
                }
            }

            AnimatedContent(
                targetState = activePage,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                modifier = Modifier.weight(1f).widthIn(max = 580.dp).fillMaxWidth(), label = "studio_pages"
            ) { page ->
                when (page) {
                    PlayerStudioPage.LYRICS -> SyncedLyricsPanel(lyricsState, playbackState.positionMs, onSeekTo, onRetryLyrics)
                    PlayerStudioPage.DSP -> DspStudioPanel(
                        dspState, playbackState, onSetDspEnabled, onApplyEqPreset, onSetEqBandGain, onSetBassBoost,
                        onSetLoudnessGain, onSetSpeed, onSetPitch, onSetSkipSilence, onSetLoopA, onSetLoopB, onClearAbLoop,
                        onSetSleepMinutes, onSetSleepEndOfTrack, onCancelSleepTimer
                    )
                    PlayerStudioPage.QUEUE -> QueueManagementPanel(playbackState, { onSelectQueueIndex(it); activePage = PlayerStudioPage.DECK }, onMoveQueueItem, onRemoveFromQueue)
                    PlayerStudioPage.DECK -> Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (showVideoDeck) {
                            // PotPlayer Hardware Video Surface + Synchronized Persian/English SoftSub Overlay
                            val targetRatio = playbackState.videoAspectMode.aspectRatio ?: playbackState.videoAspectRatio
                            Box(
                                modifier = Modifier.fillMaxWidth().aspectRatio(targetRatio.coerceIn(0.8f, 2.4f))
                                    .clip(RoundedCornerShape(18.dp)).background(Color.Black)
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                                    .testTag("potplayer_video_surface")
                            ) {
                                DisposableEffect(Unit) { onDispose { onAttachVideoSurface(null) } }
                                AndroidView(
                                    factory = { ctx -> SurfaceView(ctx).also { onAttachVideoSurface(it) } },
                                    update = { view -> onAttachVideoSurface(view) },
                                    modifier = Modifier.fillMaxSize()
                                )
                                playbackState.activeSubtitleText?.let { subText ->
                                    Box(
                                        modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 10.dp, vertical = 10.dp)
                                            .clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.78f))
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = subText,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = (16f * playbackState.subtitleScale).sp,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.testTag("softsub_active_caption")
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            // PotPlayer Quick HUD Strip (Aspect, Speed, ±5s, SoftSub, Persian RTL Normalizer, Export .ASS)
                            FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                AssistChip(onClick = onCycleVideoAspect, label = { Text(playbackState.videoAspectMode.label) }, leadingIcon = { Icon(Icons.Filled.AspectRatio, null, modifier = Modifier.size(16.dp)) })
                                AssistChip(onClick = { onSetSpeed(when { playbackState.playbackSpeed < 1f -> 1f; playbackState.playbackSpeed < 1.5f -> 1.5f; playbackState.playbackSpeed < 2f -> 2f; else -> 0.5f }) }, label = { Text("${playbackState.playbackSpeed}x") })
                                AssistChip(onClick = onSeekBackward5s, label = { Text("-5s") })
                                AssistChip(onClick = onSeekForward5s, label = { Text("+5s") })
                                AssistChip(onClick = { subtitlePicker.launch(arrayOf("*/*")) }, label = { Text(playbackState.subtitleLabel?.take(12) ?: "Load .SRT/.ASS") }, leadingIcon = { Icon(Icons.Filled.Subtitles, null, modifier = Modifier.size(16.dp)) })
                                FilterChip(selected = playbackState.subtitlePersianNormalize, onClick = onTogglePersianSubNormalizer, label = { Text("FA RTL/ZWNJ") })
                                if (playbackState.subtitleCues.isNotEmpty()) {
                                    AssistChip(onClick = { onShiftSubtitleDelay(-250L) }, label = { Text("Sub -250ms") })
                                    AssistChip(onClick = { onShiftSubtitleDelay(250L) }, label = { Text("Sub +250ms") })
                                    AssistChip(onClick = onCycleSubtitleScale, label = { Text("Size ${(playbackState.subtitleScale * 100).toInt()}%") })
                                    AssistChip(
                                        onClick = {
                                            onExportNormalizedAss()?.let { assText ->
                                                val share = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_SUBJECT, "${track.title} (AradFD-SemiBold SoftSub .ass)")
                                                    putExtra(Intent.EXTRA_TEXT, assText)
                                                }
                                                runCatching { context.startActivity(Intent.createChooser(share, "Export Normalized Persian .ASS")) }
                                            }
                                        },
                                        label = { Text("Export .ASS") },
                                        leadingIcon = { Icon(Icons.Filled.Share, null, modifier = Modifier.size(15.dp)) }
                                    )
                                    AssistChip(onClick = onClearSubtitles, label = { Text("Clear Sub") })
                                }
                            }
                        } else {
                            // Spring-scaled Vinyl Artwork + Interactive Studio Visualizer
                            Box(
                                modifier = Modifier.fillMaxWidth(0.68f).aspectRatio(1f).scale(artworkScale)
                                    .clip(RoundedCornerShape(24.dp)).border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
                            ) { ArchiveArtwork(track.coverArtUrl, stringResource(R.string.cover_art_desc), cornerRadius = 24.dp, modifier = Modifier.fillMaxSize()) }
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                onClick = onToggleVisualizerMode, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                modifier = Modifier.fillMaxWidth().height(74.dp).border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                                    .semantics { contentDescription = "Audio visualizer: ${visualizerMode.label}. Double tap to switch." }.testTag("studio_visualizer_toggle")
                            ) {
                                AnimatedContent(visualizerMode, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "viz") { mode ->
                                    if (mode == VisualizerMode.SPECTRUM_WAVE) StudioSpectrumWaveCanvas(isPlaying = playbackState.isPlaying, modifier = Modifier.fillMaxSize().padding(12.dp, 8.dp))
                                    else ReelToReelTapeDeckCanvas(isPlaying = playbackState.isPlaying, modifier = Modifier.fillMaxSize().padding(10.dp, 6.dp))
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        // Title + Bookmark/Offline Actions
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.title, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text("${track.artist} — ${track.album}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (!track.isLocal && !track.isLiveStream) {
                                if (downloadProgress != null) CircularProgressIndicator(progress = { downloadProgress }, strokeWidth = 3.dp, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(10.dp).size(24.dp))
                                else IconButton(onClick = { if (!isOfflineCached) onDownloadOffline(track) }, modifier = Modifier.minimumInteractiveComponentSize().testTag("player_download_offline_button")) {
                                    Icon(if (isOfflineCached) Icons.Filled.DownloadDone else Icons.Filled.DownloadForOffline, stringResource(R.string.track_download_offline_desc), tint = if (isOfflineCached) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onToggleBookmark(track) }, modifier = Modifier.minimumInteractiveComponentSize().testTag("player_bookmark_button")) {
                                    Icon(if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, stringResource(if (isBookmarked) R.string.release_remove_bookmark_desc else R.string.release_bookmark_desc), tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            MetadataPill(track.format, containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
                            track.bitrate?.let { MetadataPill(it) }
                            formatBytes(track.fileSizeBytes)?.let { MetadataPill(it) }
                            if (dspState.isEnabled) MetadataPill("EQ: ${dspState.selectedPreset.label.uppercase()}", containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer)
                            if (playbackState.playbackSpeed != 1.0f) MetadataPill("${playbackState.playbackSpeed}x")
                            if (playbackState.subtitleCues.isNotEmpty()) MetadataPill("SOFTSUB ${playbackState.subtitleCues.size} · ${playbackState.subtitleDelayMs}ms")
                            when (val st = playbackState.sleepTimer) {
                                is SleepTimerState.Countdown -> MetadataPill("SLEEP ${formatDurationMs(st.remainingSeconds * 1000L)}", containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer)
                                is SleepTimerState.EndOfTrack -> MetadataPill("SLEEP EOT", containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer)
                                SleepTimerState.Off -> Unit
                            }
                        }

                        playbackState.errorMessage?.let { err ->
                            Spacer(Modifier.height(8.dp))
                            StudioCard(containerColor = MaterialTheme.colorScheme.tertiaryContainer, padding = 10.dp) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.weight(1f))
                                    IconButton(onClick = onDismissError) { Icon(Icons.Filled.Close, "Dismiss error") }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        if (!track.isLiveStream) {
                            Slider(
                                value = sliderValue,
                                onValueChange = { isDraggingSlider = true; sliderDragFraction = it },
                                onValueChangeFinished = { onSeekTo((sliderDragFraction * durationMs).toLong()); isDraggingSlider = false },
                                colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary, activeTrackColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Track progress slider" }.testTag("player_seek_slider")
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(formatDurationMs(if (isDraggingSlider) (sliderDragFraction * durationMs).toLong() else playbackState.positionMs), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(if (playbackState.isBuffering) stringResource(R.string.player_buffering) else formatDurationMs(playbackState.durationMs), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            MetadataPill("● LIVE STREAM ACTIVE", containerColor = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer)
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onSkipPrevious, modifier = Modifier.minimumInteractiveComponentSize().testTag("player_previous_button")) {
                                Icon(Icons.Filled.SkipPrevious, stringResource(R.string.player_previous_desc), modifier = Modifier.size(32.dp))
                            }
                            if (!track.isLiveStream) {
                                IconButton(onClick = onSeekBackward15s, modifier = Modifier.minimumInteractiveComponentSize().testTag("player_rewind_15_button")) {
                                    Icon(Icons.Filled.Replay10, stringResource(R.string.player_rewind_15_desc), modifier = Modifier.size(28.dp))
                                }
                            }
                            MorphingPlayPauseButton(playbackState.isPlaying, playbackState.isBuffering, onTogglePlayPause)
                            if (!track.isLiveStream) {
                                IconButton(onClick = onSeekForward15s, modifier = Modifier.minimumInteractiveComponentSize().testTag("player_forward_15_button")) {
                                    Icon(Icons.Filled.Forward10, stringResource(R.string.player_forward_15_desc), modifier = Modifier.size(28.dp))
                                }
                            }
                            IconButton(onClick = onSkipNext, modifier = Modifier.minimumInteractiveComponentSize().testTag("player_next_button")) {
                                Icon(Icons.Filled.SkipNext, stringResource(R.string.player_next_desc), modifier = Modifier.size(32.dp))
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 18.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onToggleShuffle, modifier = Modifier.minimumInteractiveComponentSize().testTag("player_shuffle_button")) {
                                Icon(Icons.Filled.Shuffle, stringResource(R.string.player_shuffle_desc), tint = if (playbackState.shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(if (showVideoDeck) "PotPlayer Video · SoftSub" else "Visualizer: ${visualizerMode.label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            IconButton(onClick = onCycleRepeat, modifier = Modifier.minimumInteractiveComponentSize().testTag("player_repeat_button")) {
                                Icon(if (playbackState.repeatMode == PlayerRepeatMode.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat, stringResource(R.string.player_repeat_desc), tint = if (playbackState.repeatMode != PlayerRepeatMode.OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
