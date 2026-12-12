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
import androidx.compose.foundation.border
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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

            // Open, front-and-center SuperApp Pillars: Live TV, Books & PDF, Arcade & Ports + Music & Charts
            item(key = "explore_mode_switcher") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SuperAppPillarTile(
                            title = "Live TV",
                            subtitle = "IPTV-Org",
                            icon = Icons.Filled.LiveTv,
                            selected = selectedExploreTab == ExploreTab.TV,
                            onClick = { onSelectExploreTab(ExploreTab.TV) },
                            testTag = "explore_tab_tv",
                            modifier = Modifier.weight(1f)
                        )
                        SuperAppPillarTile(
                            title = "Books",
                            subtitle = "PDF · EPUB",
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            selected = selectedExploreTab == ExploreTab.BOOKS,
                            onClick = { onSelectExploreTab(ExploreTab.BOOKS) },
                            testTag = "explore_tab_books",
                            modifier = Modifier.weight(1f)
                        )
                        SuperAppPillarTile(
                            title = "Arcade",
                            subtitle = "Games · Ports",
                            icon = Icons.Filled.SportsEsports,
                            selected = selectedExploreTab == ExploreTab.ARCADE,
                            onClick = { onSelectExploreTab(ExploreTab.ARCADE) },
                            testTag = "explore_tab_arcade",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SuperAppWideTabChip(
                            label = stringResource(R.string.explore_tab_archive),
                            icon = Icons.Filled.Album,
                            selected = selectedExploreTab == ExploreTab.ARCHIVE,
                            onClick = { onSelectExploreTab(ExploreTab.ARCHIVE) },
                            testTag = "explore_tab_archive",
                            modifier = Modifier.weight(1f)
                        )
                        SuperAppWideTabChip(
                            label = stringResource(R.string.explore_tab_charts),
                            icon = Icons.Filled.EmojiEvents,
                            selected = selectedExploreTab == ExploreTab.CHARTS,
                            onClick = { onSelectExploreTab(ExploreTab.CHARTS) },
                            testTag = "explore_tab_charts",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            when (selectedExploreTab) {
                ExploreTab.CHARTS -> billboardsAndChartsItems(
                    selectedRegion = selectedChartRegion, selectedKind = selectedChartKind, chartsState = chartsState,
                    currentTrackId = currentTrackId, isPlaying = isPlaying, onSelectRegion = onSelectChartRegion,
                    onSelectKind = onSelectChartKind, onRetry = onRetryCharts, onPlayTracks = onPlayTracks,
                    onFindInPeerTube = onFindChartInPeerTube, onFindInArchive = onFindChartInArchive
                )

                ExploreTab.TV -> superAppHubContent(
                    activeSection = SuperAppSection.IPTV_ORG,
                    appLanguage = appLanguage, currentTrackId = currentTrackId, isPlaying = isPlaying,
                    bookmarkedIds = bookmarkedIds, onPlayTracks = onPlayTracks, onExpandPlayer = onExpandPlayer,
                    onToggleBookmark = onToggleBookmark
                )

                ExploreTab.BOOKS -> superAppHubContent(
                    activeSection = SuperAppSection.READABLES,
                    appLanguage = appLanguage, currentTrackId = currentTrackId, isPlaying = isPlaying,
                    bookmarkedIds = bookmarkedIds, onPlayTracks = onPlayTracks, onExpandPlayer = onExpandPlayer,
                    onToggleBookmark = onToggleBookmark
                )

                ExploreTab.ARCADE -> superAppHubContent(
                    activeSection = SuperAppSection.ARCADE,
                    appLanguage = appLanguage, currentTrackId = currentTrackId, isPlaying = isPlaying,
                    bookmarkedIds = bookmarkedIds, onPlayTracks = onPlayTracks, onExpandPlayer = onExpandPlayer,
                    onToggleBookmark = onToggleBookmark
                )

                ExploreTab.ARCHIVE -> {
                    item(key = "archive_search") {
                        StudioSearchBar(
                            value = searchQuery, onValueChange = onSearchQueryChange,
                            placeholder = stringResource(R.string.search_archive_placeholder),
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
    Box(modifier = modifier.fillMaxWidth().height(128.dp).clip(RoundedCornerShape(20.dp))) {
        Image(painterResource(R.drawable.img_archive_hero_1796898441487), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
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

@Composable
private fun SuperAppPillarTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val container = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
    val content = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = container,
        contentColor = content,
        tonalElevation = if (selected) 4.dp else 1.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .border(width = if (selected) 1.5.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(16.dp))
            .semantics(mergeDescendants = true) {
                role = Role.Tab
                this.selected = selected
                contentDescription = "$title, $subtitle"
            }
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) content.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SuperAppWideTabChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val container = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
    val content = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
    val borderColor = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = container,
        contentColor = content,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .border(width = if (selected) 1.5.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(14.dp))
            .semantics(mergeDescendants = true) {
                role = Role.Tab
                this.selected = selected
                contentDescription = label
            }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

