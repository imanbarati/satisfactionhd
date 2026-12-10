package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.FmPresetSlot
import com.example.data.model.RadioHardwareStatus
import com.example.ui.components.AnimatedSpectrumBars
import com.example.ui.components.MetadataPill
import java.util.Locale

private const val FM_MIN = 87.5f
private const val FM_MAX = 108.0f

@Composable
fun FmTunerDeck(
    tunedFrequencyMhz: Float,
    tunedStationName: String,
    tunedStationSubtitle: String,
    isPlaying: Boolean,
    isScanning: Boolean,
    hardwareStatus: RadioHardwareStatus,
    presets: List<FmPresetSlot>,
    onStepFrequency: (Float) -> Unit,
    onSetFrequency: (Float) -> Unit,
    onSeekPrevStation: () -> Unit,
    onSeekNextStation: () -> Unit,
    onAutoScan: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onToggleSpeakerOutput: () -> Unit,
    onQuickSleepTimer: () -> Unit,
    onLaunchSamsungFm: () -> Unit,
    onSelectPreset: (FmPresetSlot) -> Unit,
    onPinCurrentToSlot: (Int) -> Unit,
    onClearPresetSlot: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val freqFormatted = String.format(Locale.US, "%.1f", tunedFrequencyMhz)
    val presetMap = presets.associateBy { it.slot }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                shape = RoundedCornerShape(22.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Status Row (Samsung Radio Replacement Header + Output Routing)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MetadataPill(
                        text = stringResource(R.string.fm_tuner_badge),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                    MetadataPill(
                        text = if (hardwareStatus.wiredHeadsetConnected) "HEADSET" else "SPEAKER",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }

                AnimatedSpectrumBars(
                    isPlaying = isPlaying,
                    barCount = 5,
                    modifier = Modifier.size(width = 28.dp, height = 18.dp)
                )
            }

            // Luminous Digital Frequency + RDS Readout
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        contentDescription = "FM Tuner at $freqFormatted megahertz, $tunedStationName. $tunedStationSubtitle"
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = freqFormatted,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 44.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "MHz FM",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                Text(
                    text = tunedStationName.ifBlank { stringResource(R.string.fm_tuner_ready_title) },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tunedStationSubtitle.ifBlank { hardwareStatus.activeAudioOutputLabel },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Interactive Analog FM Frequency Dial Scale
            FmScaleDialCanvas(
                frequencyMhz = tunedFrequencyMhz,
                onFrequencyDrag = onSetFrequency,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
            )

            // Precision Samsung-Style Tuning Transport Controls (100% TalkBack friendly)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalIconButton(
                    onClick = onSeekPrevStation,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("fm_seek_prev_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipPrevious,
                        contentDescription = stringResource(R.string.fm_seek_prev_desc)
                    )
                }

                OutlinedButton(
                    onClick = { onStepFrequency(-0.1f) },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("fm_step_down_button")
                ) {
                    Text("-0.1", style = MaterialTheme.typography.labelLarge)
                }

                Button(
                    onClick = onTogglePlayPause,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("fm_power_play_button"),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause FM Radio" else "Play FM Radio",
                        modifier = Modifier.size(28.dp)
                    )
                }

                OutlinedButton(
                    onClick = { onStepFrequency(0.1f) },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("fm_step_up_button")
                ) {
                    Text("+0.1", style = MaterialTheme.typography.labelLarge)
                }

                FilledTonalIconButton(
                    onClick = onSeekNextStation,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("fm_seek_next_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = stringResource(R.string.fm_seek_next_desc)
                    )
                }
            }

            // Samsung Radio Utility Row: Auto-Scan | Speaker/Headset Toggle | Sleep Timer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onAutoScan,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("fm_auto_scan_button")
                ) {
                    Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isScanning) "Scanning…" else stringResource(R.string.fm_scan_action),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FilledTonalButton(
                    onClick = onToggleSpeakerOutput,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("fm_speaker_toggle_button")
                ) {
                    Icon(
                        imageVector = if (hardwareStatus.speakerOutputForced) {
                            Icons.AutoMirrored.Filled.VolumeUp
                        } else {
                            Icons.Filled.Headphones
                        },
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (hardwareStatus.speakerOutputForced) "Speaker" else "Headset",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onQuickSleepTimer,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("fm_sleep_timer_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bedtime,
                        contentDescription = "Set 30 minute radio sleep timer",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // 6 Quick FM Preset Slots (Samsung Radio / Car Head-Unit Style)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BookmarkAdd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.fm_presets_header),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (hardwareStatus.hasSamsungFmApp) {
                        Text(
                            text = "Open Chip FM",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onLaunchSamsungFm)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("open_samsung_fm_chip_button")
                        )
                    }
                }

                // 2 rows x 3 preset buttons
                for (rowIdx in 0..1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (colIdx in 1..3) {
                            val slot = rowIdx * 3 + colIdx
                            val preset = presetMap[slot]
                            PresetSlotChip(
                                slot = slot,
                                preset = preset,
                                onClick = {
                                    if (preset != null) {
                                        onSelectPreset(preset)
                                    } else {
                                        onPinCurrentToSlot(slot)
                                    }
                                },
                                onPinOverwrite = { onPinCurrentToSlot(slot) },
                                onClear = { onClearPresetSlot(slot) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetSlotChip(
    slot: Int,
    preset: FmPresetSlot?,
    onClick: () -> Unit,
    onPinOverwrite: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spoken = if (preset != null) {
        "Preset $slot, ${String.format(Locale.US, "%.1f", preset.frequencyMhz)} FM, ${preset.stationName}"
    } else {
        "Preset $slot empty, tap to save current broadcast"
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (preset != null) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = 1.dp,
                color = if (preset != null) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                },
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = spoken
            }
            .testTag("fm_preset_slot_$slot")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "P$slot",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                if (preset != null) {
                    Text(
                        text = "×",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onClear)
                            .padding(horizontal = 4.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(14.dp)
                            .clickable(onClick = onPinOverwrite)
                    )
                }
            }
            if (preset != null) {
                Text(
                    text = String.format(Locale.US, "%.1f", preset.frequencyMhz),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = preset.stationName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Save FM",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun FmScaleDialCanvas(
    frequencyMhz: Float,
    onFrequencyDrag: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val trackBg = MaterialTheme.colorScheme.surfaceContainerHighest

    val animatedFreq by animateFloatAsState(
        targetValue = frequencyMhz.coerceIn(FM_MIN, FM_MAX),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "fm_needle"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(trackBg)
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val fraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val rawFreq = FM_MIN + fraction * (FM_MAX - FM_MIN)
                    val stepped = (rawFreq * 10f).toInt() / 10f
                    onFrequencyDrag(stepped.coerceIn(FM_MIN, FM_MAX))
                }
            }
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val padX = 14.dp.toPx()
            val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
            val totalSteps = 41 // every 0.5 MHz from 87.5 to 108.0
            for (i in 0..totalSteps) {
                val frac = i.toFloat() / totalSteps.toFloat()
                val x = padX + frac * usableW
                val isMajor = i % 4 == 0
                val topY = if (isMajor) size.height * 0.22f else size.height * 0.42f
                val bottomY = size.height * 0.78f
                drawLine(
                    color = if (isMajor) secondaryColor.copy(alpha = 0.65f) else tickColor,
                    start = Offset(x, topY),
                    end = Offset(x, bottomY),
                    strokeWidth = if (isMajor) 2.2.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Glowing Copper Tuning Needle
            val needleFraction = ((animatedFreq - FM_MIN) / (FM_MAX - FM_MIN)).coerceIn(0f, 1f)
            val needleX = padX + needleFraction * usableW
            drawLine(
                color = primaryColor.copy(alpha = 0.25f),
                start = Offset(needleX, 4.dp.toPx()),
                end = Offset(needleX, size.height - 4.dp.toPx()),
                strokeWidth = 8.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = primaryColor,
                start = Offset(needleX, 4.dp.toPx()),
                end = Offset(needleX, size.height - 4.dp.toPx()),
                strokeWidth = 2.8.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = primaryColor,
                radius = 5.dp.toPx(),
                center = Offset(needleX, size.height * 0.5f)
            )
        }
    }
}
