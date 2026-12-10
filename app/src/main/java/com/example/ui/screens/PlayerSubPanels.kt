package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.EqPreset
import com.example.data.model.SleepTimerState
import com.example.data.model.TrackLyrics
import com.example.player.DspState
import com.example.player.PlaybackState
import com.example.ui.AsyncState
import com.example.ui.components.AnimatedSpectrumBars
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MetadataPill
import com.example.ui.components.formatDurationMs
import java.util.Locale

private val SPEED_PRESETS = listOf(0.75f, 1.0f, 1.15f, 1.25f, 1.5f, 2.0f)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DspStudioPanel(
    dspState: DspState,
    playbackState: PlaybackState,
    onSetDspEnabled: (Boolean) -> Unit,
    onApplyPreset: (EqPreset) -> Unit,
    onSetBandGain: (Int, Float) -> Unit,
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
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Master Equalizer Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Equalizer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Multi-Band Equalizer",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (dspState.isHardwareAttached) {
                                    "Hardware AudioFX active"
                                } else {
                                    "Ready · attaches when audio plays"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    Switch(
                        checked = dspState.isEnabled,
                        onCheckedChange = onSetDspEnabled,
                        modifier = Modifier.testTag("dsp_master_switch")
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(EqPreset.entries, key = { it.name }) { preset ->
                        val selected = dspState.selectedPreset == preset && dspState.isEnabled
                        FilterChip(
                            selected = selected,
                            onClick = { onApplyPreset(preset) },
                            label = { Text(preset.label, style = MaterialTheme.typography.labelLarge) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("eq_preset_${preset.name.lowercase()}")
                        )
                    }
                }

                dspState.bands.forEach { band ->
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = band.centerFreqLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = String.format(Locale.US, "%+.1f dB", band.gainDb),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = band.gainDb,
                            onValueChange = { onSetBandGain(band.index, it) },
                            valueRange = dspState.minDb..dspState.maxDb,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.semantics {
                                contentDescription = "Equalizer ${band.centerFreqLabel} band"
                            }
                        )
                    }
                }

                // Bass Boost & Archival Tape Preamp Loudness
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Bass Boost", style = MaterialTheme.typography.labelMedium)
                    Text(
                        "${(dspState.bassBoostStrength * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Slider(
                    value = dspState.bassBoostStrength,
                    onValueChange = onSetBassBoost,
                    valueRange = 0f..1f,
                    modifier = Modifier.semantics { contentDescription = "Bass boost strength" }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Archival Preamp Gain", style = MaterialTheme.typography.labelMedium)
                    Text(
                        String.format(Locale.US, "+%.1f dB", dspState.loudnessGainDb),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Slider(
                    value = dspState.loudnessGainDb,
                    onValueChange = onSetLoudnessGain,
                    valueRange = 0f..9f,
                    modifier = Modifier.semantics { contentDescription = "Preamp loudness gain" }
                )
            }
        }

        // Speed, Pitch & Skip Silence Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Playback Speed & Pitch", style = MaterialTheme.typography.titleMedium)
                    MetadataPill(
                        text = String.format(Locale.US, "%.2fx · P %.2fx", playbackState.playbackSpeed, playbackState.playbackPitch),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SPEED_PRESETS.forEach { preset ->
                        val active = kotlin.math.abs(playbackState.playbackSpeed - preset) < 0.02f
                        FilterChip(
                            selected = active,
                            onClick = { onSetSpeed(preset) },
                            label = { Text("${preset}x", style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.testTag("speed_preset_${preset}")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Pitch Tuning", style = MaterialTheme.typography.labelMedium)
                    Text(
                        String.format(Locale.US, "%.2fx", playbackState.playbackPitch),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = playbackState.playbackPitch,
                    onValueChange = onSetPitch,
                    valueRange = 0.85f..1.15f,
                    modifier = Modifier.semantics { contentDescription = "Playback pitch tuning" }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Skip Silence", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Trims long silent gaps between tracks & speeches",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = playbackState.skipSilenceEnabled,
                        onCheckedChange = onSetSkipSilence,
                        modifier = Modifier.testTag("skip_silence_switch")
                    )
                }
            }
        }

        // A-B Loop Repeater Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Repeat,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Text(stringResource(R.string.player_ab_loop), style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.weight(1f))
                    val loopLabel = when {
                        playbackState.loopStartMs != null && playbackState.loopEndMs != null ->
                            "${formatDurationMs(playbackState.loopStartMs)} → ${formatDurationMs(playbackState.loopEndMs)}"
                        playbackState.loopStartMs != null ->
                            "A: ${formatDurationMs(playbackState.loopStartMs)}"
                        else -> "OFF"
                    }
                    MetadataPill(text = loopLabel)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onSetLoopA,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("ab_loop_set_a")
                    ) {
                        Text("Set A")
                    }
                    FilledTonalButton(
                        onClick = onSetLoopB,
                        enabled = playbackState.loopStartMs != null,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("ab_loop_set_b")
                    ) {
                        Text("Set B")
                    }
                    TextButton(
                        onClick = onClearAbLoop,
                        enabled = playbackState.loopStartMs != null || playbackState.loopEndMs != null,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ab_loop_clear")
                    ) {
                        Text("Clear")
                    }
                }
            }
        }

        // Sleep Timer Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(stringResource(R.string.player_sleep_timer), style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.weight(1f))
                    val timerText = when (val st = playbackState.sleepTimer) {
                        is SleepTimerState.Off -> "OFF"
                        is SleepTimerState.EndOfTrack -> "END OF TRACK"
                        is SleepTimerState.Countdown -> formatDurationMs(st.remainingSeconds * 1000L)
                    }
                    MetadataPill(
                        text = timerText,
                        containerColor = if (playbackState.sleepTimer !is SleepTimerState.Off) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(10, 15, 30, 60).forEach { mins ->
                        FilterChip(
                            selected = false,
                            onClick = { onSetSleepMinutes(mins) },
                            label = { Text("${mins}m") },
                            modifier = Modifier.testTag("sleep_timer_${mins}m")
                        )
                    }
                    FilterChip(
                        selected = playbackState.sleepTimer is SleepTimerState.EndOfTrack,
                        onClick = onSetSleepEndOfTrack,
                        label = { Text("End of Track") },
                        modifier = Modifier.testTag("sleep_timer_eot")
                    )
                    if (playbackState.sleepTimer !is SleepTimerState.Off) {
                        FilterChip(
                            selected = false,
                            onClick = onCancelSleepTimer,
                            label = { Text("Cancel") },
                            modifier = Modifier.testTag("sleep_timer_cancel")
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SyncedLyricsPanel(
    lyricsState: AsyncState<TrackLyrics?>,
    positionMs: Long,
    onSeekTo: (Long) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (lyricsState) {
        is AsyncState.Idle, is AsyncState.Loading -> {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .padding(vertical = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                Text(
                    text = "Looking up synced lyrics on LRCLIB…",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        is AsyncState.Error -> {
            EmptyStatePanel(
                icon = Icons.Filled.Lyrics,
                title = "Lyrics lookup failed",
                subtitle = lyricsState.message,
                actionLabel = stringResource(R.string.retry_action),
                onAction = onRetry,
                modifier = modifier
            )
        }

        is AsyncState.Success -> {
            val lyrics = lyricsState.data
            if (lyrics == null) {
                EmptyStatePanel(
                    icon = Icons.Filled.MusicNote,
                    title = "No lyrics found for this recording",
                    subtitle = "Live concert tapes, rare 78rpm discs, and live radio streams often do not have synced lyrics.",
                    actionLabel = stringResource(R.string.retry_action),
                    onAction = onRetry,
                    modifier = modifier
                )
            } else if (lyrics.isInstrumental && lyrics.syncedLines.isEmpty() && lyrics.plainLyrics.isNullOrBlank()) {
                EmptyStatePanel(
                    icon = Icons.Filled.MusicNote,
                    title = "Instrumental Recording",
                    subtitle = "LRCLIB marks \"${lyrics.trackTitle}\" as an instrumental track.",
                    modifier = modifier
                )
            } else if (lyrics.syncedLines.isNotEmpty()) {
                val activeIndex = lyrics.syncedLines.indexOfLast { it.timestampMs <= positionMs + 300L }
                val listState = rememberLazyListState()

                LaunchedEffect(activeIndex) {
                    if (activeIndex >= 0) {
                        listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(lyrics.syncedLines) { index, line ->
                        val isActive = index == activeIndex
                        val color by animateColorAsState(
                            targetValue = if (isActive) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = if (index < activeIndex) 0.45f else 0.72f)
                            },
                            label = "lyric_color"
                        )
                        val scale by animateFloatAsState(
                            targetValue = if (isActive) 1.04f else 0.98f,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "lyric_scale"
                        )

                        Text(
                            text = line.text,
                            style = if (isActive) {
                                MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                            } else {
                                MaterialTheme.typography.titleLarge
                            },
                            color = color,
                            modifier = Modifier
                                .fillMaxWidth()
                                .scale(scale)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSeekTo(line.timestampMs) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .semantics {
                                    contentDescription = "Jump to ${formatDurationMs(line.timestampMs)}: ${line.text}"
                                }
                        )
                    }
                }
            } else {
                Column(
                    modifier = modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 12.dp)
                ) {
                    MetadataPill(text = "PLAIN LYRICS · LRCLIB")
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = lyrics.plainLyrics.orEmpty(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }
    }
}

@Composable
fun QueueManagementPanel(
    playbackState: PlaybackState,
    onSelectQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Text(
            text = "${stringResource(R.string.player_queue_header)} (${playbackState.queue.size})",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(vertical = 8.dp)
        )
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(playbackState.queue, key = { idx, item -> "${idx}_${item.id}" }) { index, item ->
                val active = index == playbackState.currentIndex
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectQueueIndex(index) }
                        .testTag("queue_item_$index"),
                    color = if (active) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (active) {
                            AnimatedSpectrumBars(
                                isPlaying = playbackState.isPlaying,
                                barCount = 3,
                                modifier = Modifier.size(width = 18.dp, height = 16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Text(
                                text = String.format(Locale.US, "%02d", index + 1),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(26.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.artist} · ${item.format}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = { onMoveQueueItem(index, (index - 1).coerceAtLeast(0)) },
                            enabled = index > 0,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ArrowUpward,
                                contentDescription = "Move ${item.title} up in queue",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { onMoveQueueItem(index, (index + 1).coerceAtMost(playbackState.queue.lastIndex)) },
                            enabled = index < playbackState.queue.lastIndex,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ArrowDownward,
                                contentDescription = "Move ${item.title} down in queue",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { onRemoveFromQueue(index) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Remove ${item.title} from queue",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
