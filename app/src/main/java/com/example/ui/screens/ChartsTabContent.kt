package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ChartEntry
import com.example.data.model.ChartKind
import com.example.data.model.ChartRegion
import com.example.data.model.PlayableTrack
import com.example.ui.AsyncState
import com.example.ui.components.AnimatedSpectrumBars
import com.example.ui.components.ArchiveArtwork
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErrorStatePanel
import com.example.ui.components.MetadataPill

fun LazyListScope.billboardsAndChartsItems(
    selectedRegion: ChartRegion,
    selectedKind: ChartKind,
    chartsState: AsyncState<List<ChartEntry>>,
    currentTrackId: String?,
    isPlaying: Boolean,
    onSelectRegion: (ChartRegion) -> Unit,
    onSelectKind: (ChartKind) -> Unit,
    onRetry: () -> Unit,
    onPlayTracks: (List<PlayableTrack>, Int) -> Unit,
    onFindInPeerTube: (ChartEntry) -> Unit,
    onFindInArchive: (ChartEntry) -> Unit,
) {
    // Songs vs Albums Switcher
    item(key = "charts_kind_toggle") {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            ChartKind.entries.forEachIndexed { idx, kind ->
                SegmentedButton(
                    selected = selectedKind == kind,
                    onClick = { onSelectKind(kind) },
                    shape = SegmentedButtonDefaults.itemShape(idx, ChartKind.entries.size),
                    modifier = Modifier.testTag("chart_kind_${kind.feedPath}")
                ) {
                    Text(kind.label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
            }
        }
    }

    // Global & Billboard Country Regions
    item(key = "charts_region_chips") {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(ChartRegion.entries, key = { it.code }) { region ->
                val selected = region == selectedRegion
                FilterChip(
                    selected = selected,
                    onClick = { onSelectRegion(region) },
                    label = { Text(region.label, style = MaterialTheme.typography.labelLarge) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("chart_region_${region.code}")
                )
            }
        }
    }

    when (chartsState) {
        is AsyncState.Idle, is AsyncState.Loading -> {
            item(key = "charts_loading") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 44.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = stringResource(R.string.charts_loading),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        is AsyncState.Error -> {
            item(key = "charts_error") {
                ErrorStatePanel(message = chartsState.message, onRetry = onRetry)
            }
        }

        is AsyncState.Success -> {
            val entries = chartsState.data
            if (entries.isEmpty()) {
                item(key = "charts_empty") {
                    EmptyStatePanel(
                        icon = Icons.Filled.EmojiEvents,
                        title = stringResource(R.string.charts_empty_title),
                        subtitle = stringResource(R.string.charts_empty_subtitle)
                    )
                }
            } else {
                val playablePairs = entries.mapNotNull { entry ->
                    entry.toPlayableTrack()?.let { entry.id to it }
                }
                val playableList = playablePairs.map { it.second }
                val idToPlayIndex = playablePairs.mapIndexed { idx, pair -> pair.first to idx }.toMap()

                // Header + Play Top 50 Action
                item(key = "charts_play_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${selectedRegion.label} · ${selectedKind.label}",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Tap to play preview or jump straight to PeerTube / Open Archive",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (playableList.isNotEmpty()) {
                            FilledTonalButton(
                                onClick = { onPlayTracks(playableList, 0) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("play_all_charts_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Play Chart")
                            }
                        }
                    }
                }

                // Top 3 Billboard Podium Carousel
                val podium = entries.take(3)
                item(key = "charts_podium_row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(podium, key = { "podium_${it.id}_${it.rank}" }) { entry ->
                            val playIdx = idToPlayIndex[entry.id]
                            ChartPodiumCard(
                                entry = entry,
                                isCurrent = currentTrackId == "chart:${entry.region.code}:${entry.kind.feedPath}:${entry.id}",
                                isPlaying = isPlaying,
                                onClick = {
                                    if (playIdx != null) onPlayTracks(playableList, playIdx)
                                    else onFindInPeerTube(entry)
                                }
                            )
                        }
                    }
                }

                // Full Ranked Leaderboard (#1–#50)
                items(entries, key = { "chart_row_${it.rank}_${it.id}" }) { entry ->
                    val playIdx = idToPlayIndex[entry.id]
                    val trackId = "chart:${entry.region.code}:${entry.kind.feedPath}:${entry.id}"
                    val isCurrent = currentTrackId == trackId
                    ChartRankRow(
                        entry = entry,
                        isCurrent = isCurrent,
                        isPlaying = isPlaying && isCurrent,
                        onPlayOrOpen = {
                            if (playIdx != null) onPlayTracks(playableList, playIdx)
                            else onFindInPeerTube(entry)
                        },
                        onFindInPeerTube = { onFindInPeerTube(entry) },
                        onFindInArchive = { onFindInArchive(entry) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartPodiumCard(
    entry: ChartEntry,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
) {
    val badgeColor = when (entry.rank) {
        1 -> Color(0xFFE8A838)
        2 -> Color(0xFFA8B5C4)
        else -> Color(0xFFCD7F4B)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .width(164.dp)
            .clip(RoundedCornerShape(18.dp))
            .border(
                width = 1.5.dp,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else badgeColor.copy(alpha = 0.65f),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "Billboard Number ${entry.rank}, ${entry.title} by ${entry.artist}"
            }
            .testTag("chart_podium_${entry.rank}")
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(badgeColor.copy(alpha = 0.18f), Color.Transparent)
                    )
                )
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box {
                ArchiveArtwork(
                    url = entry.artworkUrl,
                    contentDescription = null,
                    cornerRadius = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeColor,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                ) {
                    Text(
                        text = "#${entry.rank}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF0E1014),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xCC0E1014))
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        AnimatedSpectrumBars(
                            isPlaying = isPlaying,
                            barCount = 4,
                            modifier = Modifier.size(width = 18.dp, height = 14.dp)
                        )
                    }
                }
            }
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = entry.artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ChartRankRow(
    entry: ChartEntry,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onPlayOrOpen: () -> Unit,
    onFindInPeerTube: () -> Unit,
    onFindInArchive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spoken = "Rank ${entry.rank}, ${entry.title} by ${entry.artist}, ${entry.genre}" +
        if (entry.previewAudioUrl != null) ", playable preview" else ", tap to search PeerTube"

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isCurrent) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .border(
                width = 1.dp,
                color = if (isCurrent) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                },
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onPlayOrOpen)
            .semantics {
                contentDescription = spoken
                customActions = listOf(
                    CustomAccessibilityAction("Search on PeerTube") { onFindInPeerTube(); true },
                    CustomAccessibilityAction("Search in Open Archive") { onFindInArchive(); true }
                )
            }
            .testTag("chart_row_${entry.rank}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.width(34.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isCurrent) {
                    AnimatedSpectrumBars(
                        isPlaying = isPlaying,
                        barCount = 3,
                        modifier = Modifier.size(width = 18.dp, height = 16.dp)
                    )
                } else {
                    Text(
                        text = "#${entry.rank}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (entry.rank <= 3) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            ArchiveArtwork(
                url = entry.artworkUrl,
                contentDescription = null,
                cornerRadius = 10.dp,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = entry.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetadataPill(text = entry.genre.take(14))
                    if (entry.previewAudioUrl != null) {
                        MetadataPill(
                            text = "PREVIEW",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
            IconButton(
                onClick = onFindInPeerTube,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Filled.SmartDisplay,
                    contentDescription = "Search ${entry.title} on PeerTube",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onFindInArchive,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Search ${entry.title} in Open Archive",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
