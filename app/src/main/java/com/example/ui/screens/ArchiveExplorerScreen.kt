package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.ArchiveCollection
import com.example.data.model.ArchiveRelease
import com.example.data.model.ChartEntry
import com.example.data.model.ChartKind
import com.example.data.model.ChartRegion
import com.example.data.model.PlayableTrack
import com.example.ui.AsyncState
import com.example.ui.ExploreTab
import com.example.ui.components.ArchiveArtwork
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErrorStatePanel
import com.example.ui.components.LoadingPanel
import com.example.ui.components.MetadataPill
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioSearchBar
import com.example.ui.components.formatCompactCount

@Composable
fun ArchiveExplorerScreen(
    selectedExploreTab: ExploreTab,
    selectedCollection: ArchiveCollection,
    searchQuery: String,
    totalFound: Long,
    releasesState: AsyncState<List<ArchiveRelease>>,
    selectedChartRegion: ChartRegion,
    selectedChartKind: ChartKind,
    chartsState: AsyncState<List<ChartEntry>>,
    appLanguage: AppLanguage,
    bookmarkedIds: Set<String>,
    currentTrackId: String?,
    isPlaying: Boolean,
    preferLossless: Boolean,
    isDarkTheme: Boolean,
    onSelectExploreTab: (ExploreTab) -> Unit,
    onSelectChartRegion: (ChartRegion) -> Unit,
    onSelectChartKind: (ChartKind) -> Unit,
    onRetryCharts: () -> Unit,
    onPlayTracks: (List<PlayableTrack>, Int) -> Unit,
    onExpandPlayer: () -> Unit,
    onToggleBookmark: (PlayableTrack) -> Unit,
    onFindChartInPeerTube: (ChartEntry) -> Unit,
    onFindChartInArchive: (ChartEntry) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onClearSearch: () -> Unit,
    onSelectCollection: (ArchiveCollection) -> Unit,
    onOpenRelease: (ArchiveRelease) -> Unit,
    onToggleLossless: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onRetry: () -> Unit,
    bottomContentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val focus = LocalFocusManager.current
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 12.dp, bottom = bottomContentPadding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "hero_banner") {
                ArchiveHeroCard(totalFound, preferLossless, isDarkTheme, onToggleLossless, onToggleTheme, onOpenLanguagePicker, Modifier.padding(horizontal = 16.dp))
            }

            item(key = "explore_mode_switcher") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    ExploreTab.entries.forEachIndexed { idx, tab ->
                        val label = when (tab) {
                            ExploreTab.ARCHIVE -> stringResource(R.string.explore_tab_archive)
                            ExploreTab.CHARTS -> stringResource(R.string.explore_tab_charts)
                            ExploreTab.SUPERAPP -> "TV · Books · Arcade"
                        }
                        SegmentedButton(
                            selected = selectedExploreTab == tab,
                            onClick = { onSelectExploreTab(tab) },
                            shape = SegmentedButtonDefaults.itemShape(idx, ExploreTab.entries.size),
                            modifier = Modifier.testTag("explore_tab_${tab.name.lowercase()}")
                        ) { Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                }
            }

            when (selectedExploreTab) {
                ExploreTab.CHARTS -> chartsTabItems(
                    selectedRegion = selectedChartRegion, selectedKind = selectedChartKind, chartsState = chartsState,
                    currentTrackId = currentTrackId, isPlaying = isPlaying, onSelectRegion = onSelectChartRegion,
                    onSelectKind = onSelectChartKind, onRetry = onRetryCharts, onPlayTracks = onPlayTracks,
                    onFindInPeerTube = onFindChartInPeerTube, onFindInArchive = onFindChartInArchive
                )

                ExploreTab.SUPERAPP -> superAppHubContent(
                    appLanguage = appLanguage, currentTrackId = currentTrackId, isPlaying = isPlaying,
                    bookmarkedIds = bookmarkedIds, onPlayTracks = onPlayTracks, onExpandPlayer = onExpandPlayer,
                    onToggleBookmark = onToggleBookmark
                )

                ExploreTab.ARCHIVE -> {
                    item(key = "archive_search") {
                        StudioSearchBar(
                            value = searchQuery, onValueChange = onSearchQueryChange,
                            placeholder = stringResource(R.string.archive_search_hint),
                            onSearch = { focus.clearFocus(); onSubmitSearch() },
                            onClear = onClearSearch, testTag = "archive_search_input",
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                    item(key = "collection_chips") {
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ArchiveCollection.entries, key = { it.id }) { col ->
                                FilterChip(selected = selectedCollection == col, onClick = { onSelectCollection(col) }, label = { Text(col.label) }, modifier = Modifier.testTag("chip_${col.id}"))
                            }
                        }
                    }
                    when (releasesState) {
                        AsyncState.Idle, AsyncState.Loading -> item(key = "ia_load") { LoadingPanel("Loading Internet Archive open music…") }
                        is AsyncState.Error -> item(key = "ia_err") { ErrorStatePanel(releasesState.message, onRetry, Modifier.padding(horizontal = 16.dp)) }
                        is AsyncState.Success -> {
                            val list = releasesState.data
                            if (list.isEmpty()) item(key = "ia_empty") { EmptyStatePanel(Icons.Filled.Album, "No open releases found", "Try another artist, concert, or collection.") }
                            else if (isWide) {
                                items(list.chunked(2), key = { it.first().identifier }) { row ->
                                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        row.forEach { rel -> ReleaseCard(rel, { onOpenRelease(rel) }, Modifier.weight(1f)) }
                                        if (row.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            } else {
                                items(list, key = { it.identifier }) { rel ->
                                    ReleaseCard(rel, { onOpenRelease(rel) }, Modifier.padding(horizontal = 16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchiveHeroCard(
    totalFound: Long, preferLossless: Boolean, isDarkTheme: Boolean,
    onToggleLossless: () -> Unit, onToggleTheme: () -> Unit, onOpenLanguagePicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxWidth().height(152.dp).clip(RoundedCornerShape(20.dp))) {
        Image(painterResource(R.drawable.img_hero_archive_1796898524087), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Black.copy(alpha = 0.85f)))))
        Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                MetadataPill(if (totalFound > 0) "${formatCompactCount(totalFound)} OPEN RELEASES" else "ECHOPULSE SUPERAPP", containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    HeroIconBtn(Icons.Filled.Language, "Switch language", onOpenLanguagePicker, "hero_language_btn")
                    HeroIconBtn(if (preferLossless) Icons.Filled.HighQuality else Icons.Filled.Speed, "Toggle lossless FLAC", onToggleLossless, "hero_lossless_btn")
                    HeroIconBtn(if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode, "Toggle theme", onToggleTheme, "hero_theme_btn")
                }
            }
            Column {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Text("Music · FM · Podcasts · Sat/Starlink · NAS · TV · IPTV-Org · Books · Arcade", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun HeroIconBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit, tag: String) {
    Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.48f)) {
        IconButton(onClick = onClick, modifier = Modifier.minimumInteractiveComponentSize().size(40.dp).testTag(tag)) {
            Icon(icon, desc, tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun ReleaseCard(release: ArchiveRelease, onClick: () -> Unit, modifier: Modifier = Modifier) {
    StudioCard(modifier = modifier.clickable(onClick = onClick).testTag("release_${release.identifier}"), padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ArchiveArtwork(release.coverArtUrl, release.title, cornerRadius = 12.dp, modifier = Modifier.size(64.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(release.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(release.creator, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    release.year?.let { MetadataPill(it) }
                    MetadataPill(release.collection.take(14))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Download, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(2.dp))
                        Text(formatCompactCount(release.downloads), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
