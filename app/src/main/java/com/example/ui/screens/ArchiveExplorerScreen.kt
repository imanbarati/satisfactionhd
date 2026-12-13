package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.example.ui.effect.EffectPillarCard
import com.example.ui.effect.EntertainmentHubStore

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
    hubStore: EntertainmentHubStore,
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
    val hubModel by hubStore.model.collectAsStateWithLifecycle()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 10.dp, bottom = bottomContentPadding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "hero_banner", contentType = "hero") {
                ArchiveHeroCard(
                    totalFound = totalFound,
                    preferLossless = preferLossless,
                    isDarkTheme = isDarkTheme,
                    onToggleLossless = onToggleLossless,
                    onToggleTheme = onToggleTheme,
                    onOpenLanguagePicker = onOpenLanguagePicker,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Prominent, Unhidden Effect UI 2x2 Main Hub Cards: TV, Books, Arcade, and Audio Archives + Billboards
            item(key = "effect_main_deck", contentType = "deck") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EffectPillarCard(
                                title = "TV & Shows",
                                subtitle = "Shows · Live IPTV",
                                badge = if (hubModel.tvShows.isNotEmpty()) "${hubModel.tvShows.size} SHOWS" else "WATCH",
                                icon = Icons.Filled.LiveTv,
                                accent = MaterialTheme.colorScheme.secondary,
                                selected = selectedExploreTab == ExploreTab.TV,
                                onClick = { onSelectExploreTab(ExploreTab.TV) },
                                testTag = "explore_tab_tv",
                                modifier = Modifier.weight(1f)
                            )
                            EffectPillarCard(
                                title = "Books & PDF",
                                subtitle = "Gutenberg · EPUB · TTS",
                                badge = "READ",
                                icon = Icons.AutoMirrored.Filled.MenuBook,
                                accent = MaterialTheme.colorScheme.primary,
                                selected = selectedExploreTab == ExploreTab.BOOKS,
                                onClick = { onSelectExploreTab(ExploreTab.BOOKS) },
                                testTag = "explore_tab_books",
                                modifier = Modifier.weight(1f)
                            )
                            EffectPillarCard(
                                title = "Games & Ports",
                                subtitle = "3 Games · FOSS",
                                badge = "PLAY",
                                icon = Icons.Filled.SportsEsports,
                                accent = MaterialTheme.colorScheme.tertiary,
                                selected = selectedExploreTab == ExploreTab.ARCADE,
                                onClick = { onSelectExploreTab(ExploreTab.ARCADE) },
                                testTag = "explore_tab_arcade",
                                modifier = Modifier.weight(1f)
                            )
                            EffectPillarCard(
                                title = "Audio Archives",
                                subtitle = "Lossless · Concerts",
                                badge = if (totalFound > 0) formatCompactCount(totalFound) else "OPEN",
                                icon = Icons.Filled.Album,
                                accent = MaterialTheme.colorScheme.primary,
                                selected = selectedExploreTab == ExploreTab.ARCHIVE,
                                onClick = { onSelectExploreTab(ExploreTab.ARCHIVE) },
                                testTag = "explore_tab_archive",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EffectPillarCard(
                                title = "TV & Shows",
                                subtitle = "Shows · Live IPTV",
                                badge = if (hubModel.tvShows.isNotEmpty()) "${hubModel.tvShows.size} SHOWS" else "WATCH",
                                icon = Icons.Filled.LiveTv,
                                accent = MaterialTheme.colorScheme.secondary,
                                selected = selectedExploreTab == ExploreTab.TV,
                                onClick = { onSelectExploreTab(ExploreTab.TV) },
                                testTag = "explore_tab_tv",
                                modifier = Modifier.weight(1f)
                            )
                            EffectPillarCard(
                                title = "Books & PDF",
                                subtitle = "Gutenberg · EPUB · TTS",
                                badge = "READ",
                                icon = Icons.AutoMirrored.Filled.MenuBook,
                                accent = MaterialTheme.colorScheme.primary,
                                selected = selectedExploreTab == ExploreTab.BOOKS,
                                onClick = { onSelectExploreTab(ExploreTab.BOOKS) },
                                testTag = "explore_tab_books",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EffectPillarCard(
                                title = "Games & Ports",
                                subtitle = "3 Games · FOSS",
                                badge = "PLAY",
                                icon = Icons.Filled.SportsEsports,
                                accent = MaterialTheme.colorScheme.tertiary,
                                selected = selectedExploreTab == ExploreTab.ARCADE,
                                onClick = { onSelectExploreTab(ExploreTab.ARCADE) },
                                testTag = "explore_tab_arcade",
                                modifier = Modifier.weight(1f)
                            )
                            EffectPillarCard(
                                title = "Audio Archives",
                                subtitle = "Lossless · Concerts",
                                badge = if (totalFound > 0) formatCompactCount(totalFound) else "OPEN",
                                icon = Icons.Filled.Album,
                                accent = MaterialTheme.colorScheme.primary,
                                selected = selectedExploreTab == ExploreTab.ARCHIVE,
                                onClick = { onSelectExploreTab(ExploreTab.ARCHIVE) },
                                testTag = "explore_tab_archive",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Billboards & Global Charts bar directly accessible alongside the 4 pillars
                    EffectWideBarTab(
                        label = stringResource(R.string.explore_tab_charts),
                        subtitle = "Top Songs & Albums · Global Regions",
                        icon = Icons.Filled.EmojiEvents,
                        selected = selectedExploreTab == ExploreTab.CHARTS,
                        onClick = { onSelectExploreTab(ExploreTab.CHARTS) },
                        testTag = "explore_tab_charts",
                    )
                }
            }

            when (selectedExploreTab) {
                ExploreTab.CHARTS -> billboardsAndChartsItems(
                    selectedRegion = selectedChartRegion,
                    selectedKind = selectedChartKind,
                    chartsState = chartsState,
                    currentTrackId = currentTrackId,
                    isPlaying = isPlaying,
                    onSelectRegion = onSelectChartRegion,
                    onSelectKind = onSelectChartKind,
                    onRetry = onRetryCharts,
                    onPlayTracks = onPlayTracks,
                    onFindInPeerTube = onFindChartInPeerTube,
                    onFindInArchive = onFindChartInArchive
                )

                ExploreTab.TV -> superAppHubContent(
                    activeSection = SuperAppSection.IPTV_ORG,
                    hubModel = hubModel,
                    onDispatch = hubStore::dispatch,
                    appLanguage = appLanguage,
                    currentTrackId = currentTrackId,
                    isPlaying = isPlaying,
                    bookmarkedIds = bookmarkedIds,
                    onPlayTracks = onPlayTracks,
                    onExpandPlayer = onExpandPlayer,
                    onToggleBookmark = onToggleBookmark
                )

                ExploreTab.BOOKS -> superAppHubContent(
                    activeSection = SuperAppSection.READABLES,
                    hubModel = hubModel,
                    onDispatch = hubStore::dispatch,
                    appLanguage = appLanguage,
                    currentTrackId = currentTrackId,
                    isPlaying = isPlaying,
                    bookmarkedIds = bookmarkedIds,
                    onPlayTracks = onPlayTracks,
                    onExpandPlayer = onExpandPlayer,
                    onToggleBookmark = onToggleBookmark
                )

                ExploreTab.ARCADE -> superAppHubContent(
                    activeSection = SuperAppSection.ARCADE,
                    hubModel = hubModel,
                    onDispatch = hubStore::dispatch,
                    appLanguage = appLanguage,
                    currentTrackId = currentTrackId,
                    isPlaying = isPlaying,
                    bookmarkedIds = bookmarkedIds,
                    onPlayTracks = onPlayTracks,
                    onExpandPlayer = onExpandPlayer,
                    onToggleBookmark = onToggleBookmark
                )

                ExploreTab.ARCHIVE -> {
                    item(key = "archive_search", contentType = "search") {
                        StudioSearchBar(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = stringResource(R.string.search_archive_placeholder),
                            onSearch = { focus.clearFocus(); onSubmitSearch() },
                            onClear = onClearSearch,
                            testTag = "archive_search_input",
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                    item(key = "collection_chips", contentType = "chips") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(ArchiveCollection.entries, key = { it.id }, contentType = { "chip" }) { col ->
                                FilterChip(
                                    selected = selectedCollection == col,
                                    onClick = { onSelectCollection(col) },
                                    label = { Text(col.label) },
                                    modifier = Modifier.testTag("chip_${col.id}")
                                )
                            }
                        }
                    }
                    when (releasesState) {
                        AsyncState.Idle, AsyncState.Loading -> item(key = "ia_load", contentType = "loading") {
                            LoadingPanel("Loading Internet Archive open music…")
                        }
                        is AsyncState.Error -> item(key = "ia_err", contentType = "error") {
                            ErrorStatePanel(releasesState.message, onRetry, Modifier.padding(horizontal = 16.dp))
                        }
                        is AsyncState.Success -> {
                            val list = releasesState.data
                            if (list.isEmpty()) {
                                item(key = "ia_empty", contentType = "empty") {
                                    EmptyStatePanel(Icons.Filled.Album, "No open releases found", "Try another artist, concert, or collection.")
                                }
                            } else if (isWide) {
                                items(list.chunked(2), key = { it.first().identifier }, contentType = { "release_row" }) { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        row.forEach { rel -> ReleaseCard(rel, { onOpenRelease(rel) }, Modifier.weight(1f)) }
                                        if (row.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            } else {
                                items(list, key = { it.identifier }, contentType = { "release" }) { rel ->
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
    totalFound: Long,
    preferLossless: Boolean,
    isDarkTheme: Boolean,
    onToggleLossless: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxWidth().height(104.dp).clip(RoundedCornerShape(16.dp))) {
        Image(painterResource(R.drawable.img_archive_hero_1796898441487), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.50f), Color.Black.copy(alpha = 0.88f)))))
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                MetadataPill(
                    text = if (totalFound > 0) "${formatCompactCount(totalFound)} OPEN RELEASES · EFFECT UI" else "EFFECT UI SUPERAPP",
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
                Text("TV · Books · Arcade · Audio · FM · Sat · NAS", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                HeroIconBtn(Icons.Filled.Language, "Switch language", onOpenLanguagePicker, "hero_language_btn")
                HeroIconBtn(if (preferLossless) Icons.Filled.HighQuality else Icons.Filled.Speed, "Toggle lossless FLAC", onToggleLossless, "hero_lossless_btn")
                HeroIconBtn(if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode, "Toggle theme", onToggleTheme, "hero_theme_btn")
            }
        }
    }
}

@Composable
private fun HeroIconBtn(icon: ImageVector, desc: String, onClick: () -> Unit, tag: String) {
    Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.52f)) {
        IconButton(onClick = onClick, modifier = Modifier.minimumInteractiveComponentSize().size(40.dp).testTag(tag)) {
            Icon(icon, desc, tint = Color.White, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
private fun EffectWideBarTab(
    label: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val container = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
    val border = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = container,
        contentColor = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .border(width = if (selected) 1.5.dp else 1.dp, color = border, shape = RoundedCornerShape(12.dp))
            .semantics(mergeDescendants = true) {
                role = Role.Tab
                this.selected = selected
                contentDescription = "$label, $subtitle"
            }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, null, tint = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Column {
                    Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun ReleaseCard(release: ArchiveRelease, onClick: () -> Unit, modifier: Modifier = Modifier) {
    StudioCard(modifier = modifier.clickable(onClick = onClick).testTag("release_${release.identifier}"), padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ArchiveArtwork(release.coverArtUrl, release.title, cornerRadius = 10.dp, modifier = Modifier.size(60.dp))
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
