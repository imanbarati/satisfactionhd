package com.example.ui

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Podcasts
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AppLanguage
import com.example.ui.screens.ArchiveExplorerScreen
import com.example.ui.screens.FullNowPlayingOverlay
import com.example.ui.screens.MiniPlayerBar
import com.example.ui.screens.PersonalVaultScreen
import com.example.ui.screens.PlaylistPickerDialog
import com.example.ui.screens.RadioStreamsScreen
import com.example.ui.screens.ReleaseDetailScreen
import com.example.ui.screens.SoundSpaceProfileScreen
import com.example.ui.screens.SyncAndCatalogScreen
import com.example.player.DspState
import com.example.player.PlaybackState
import com.example.ui.theme.ArchiveSoundTheme
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

@Composable
fun ArchiveSoundApp(viewModel: ArchiveViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val trackSummary by viewModel.activeTrackSummary.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val adBlockStatus by viewModel.adBlockStatus.collectAsStateWithLifecycle()
    val localTracks by viewModel.localTracks.collectAsStateWithLifecycle()
    val offlineTracks by viewModel.offlineTracks.collectAsStateWithLifecycle()
    val bookmarkedTracks by viewModel.bookmarkedTracks.collectAsStateWithLifecycle()
    val recentHistory by viewModel.recentHistory.collectAsStateWithLifecycle()
    val bookmarkedIds by viewModel.bookmarkedIds.collectAsStateWithLifecycle()
    val offlineIds by viewModel.offlineIds.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val selectedPlaylistTracks by viewModel.selectedPlaylistTracks.collectAsStateWithLifecycle()
    val preferLossless by viewModel.preferLossless.collectAsStateWithLifecycle()
    val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
    val soundSpaceProfile by viewModel.soundSpaceProfile.collectAsStateWithLifecycle()
    val fmPresets by viewModel.fmPresets.collectAsStateWithLifecycle()
    val subscribedPodcasts by viewModel.subscribedPodcasts.collectAsStateWithLifecycle()

    val baseContext = LocalContext.current
    val activityResultRegistryOwner = LocalActivityResultRegistryOwner.current
    val onBackPressedDispatcherOwner = LocalOnBackPressedDispatcherOwner.current

    val localizedConfig = remember(baseContext, appLanguage) {
        val locale = Locale(appLanguage.code)
        Configuration(baseContext.resources.configuration).apply { setLocale(locale); setLayoutDirection(locale) }
    }
    val wrappedLocalizedContext = remember(baseContext, localizedConfig) {
        LocalizedActivityContextWrapper(baseContext, baseContext.createConfigurationContext(localizedConfig))
    }
    val snackbarHostState = remember { SnackbarHostState() }
    var askedNotificationPermission by remember { mutableStateOf(false) }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    LaunchedEffect(trackSummary.trackId) {
        if (trackSummary.hasActiveTrack && !askedNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askedNotificationPermission = true
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LaunchedEffect(uiState.statusBannerMessage) {
        uiState.statusBannerMessage?.let { snackbarHostState.showSnackbar(it); viewModel.clearStatusBanner() }
    }

    BackHandler(enabled = !uiState.isPlayerExpanded && uiState.selectedDestination == AppDestination.RADIO && uiState.selectedStreamTab == StreamSourceTab.PODCASTS && uiState.selectedPodcast != null) {
        viewModel.closePodcast()
    }
    BackHandler(enabled = !uiState.isPlayerExpanded && uiState.selectedRelease == null && uiState.selectedPlaylist == null && uiState.selectedPodcast == null && uiState.selectedDestination != AppDestination.ARCHIVE) {
        viewModel.selectDestination(AppDestination.ARCHIVE)
    }

    val top8Tracks = remember(bookmarkedTracks, recentHistory) { (bookmarkedTracks + recentHistory).distinctBy { it.id }.take(8) }
    val provided = buildList {
        add(LocalContext provides wrappedLocalizedContext)
        add(LocalConfiguration provides localizedConfig)
        add(LocalLayoutDirection provides if (appLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)
        activityResultRegistryOwner?.let { add(LocalActivityResultRegistryOwner provides it) }
        onBackPressedDispatcherOwner?.let { add(LocalOnBackPressedDispatcherOwner provides it) }
    }.toTypedArray()

    CompositionLocalProvider(*provided) {
        ArchiveSoundTheme(darkTheme = isDarkTheme) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 700.dp
                val hasActive = trackSummary.hasActiveTrack

                Box(modifier = Modifier.fillMaxSize()) {
                    if (uiState.accessibilityAnnouncement.isNotEmpty()) {
                        Box(modifier = Modifier.size(1.dp).semantics { liveRegion = LiveRegionMode.Polite; contentDescription = uiState.accessibilityAnnouncement })
                    }

                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!useRail) {
                                Column {
                                    AnimatedVisibility(hasActive && !uiState.isPlayerExpanded, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                                        MiniPlayerHost(viewModel.playbackState, { viewModel.setPlayerExpanded(true) }, viewModel::togglePlayPause, viewModel::skipNext)
                                    }
                                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                                        AppDestination.entries.forEach { d ->
                                            val sel = uiState.selectedDestination == d; val lbl = destinationLabel(d)
                                            NavigationBarItem(
                                                selected = sel,
                                                onClick = { viewModel.closeReleaseDetail(); viewModel.selectDestination(d) },
                                                icon = { Icon(destinationIcon(d, sel), lbl) },
                                                label = { Text(lbl, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                                colors = NavigationBarItemDefaults.colors(selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer, selectedTextColor = MaterialTheme.colorScheme.primary, indicatorColor = MaterialTheme.colorScheme.primaryContainer),
                                                modifier = Modifier.testTag("nav_${d.name.lowercase()}")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(modifier = Modifier.fillMaxSize().padding(top = innerPadding.calculateTopPadding())) {
                            if (useRail) {
                                NavigationRail(containerColor = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxHeight().statusBarsPadding().navigationBarsPadding()) {
                                    AppDestination.entries.forEach { d ->
                                        val sel = uiState.selectedDestination == d; val lbl = destinationLabel(d)
                                        NavigationRailItem(
                                            selected = sel, onClick = { viewModel.closeReleaseDetail(); viewModel.selectDestination(d) },
                                            icon = { Icon(destinationIcon(d, sel), lbl) }, label = { Text(lbl, style = MaterialTheme.typography.labelMedium, maxLines = 1) },
                                            colors = NavigationRailItemDefaults.colors(selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer, selectedTextColor = MaterialTheme.colorScheme.primary, indicatorColor = MaterialTheme.colorScheme.primaryContainer),
                                            modifier = Modifier.testTag("rail_${d.name.lowercase()}")
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                val bottomPad = PaddingValues(bottom = innerPadding.calculateBottomPadding() + if (useRail && hasActive) 88.dp else 0.dp)
                                val selectedRelease = uiState.selectedRelease

                                if (selectedRelease != null && uiState.selectedDestination == AppDestination.ARCHIVE) {
                                    ReleaseDetailScreen(
                                        selectedRelease, uiState.releaseDetailState, trackSummary.trackId, trackSummary.isPlaying,
                                        bookmarkedIds, offlineIds, uiState.downloadingTrackProgress, preferLossless,
                                        viewModel::closeReleaseDetail, { viewModel.openRelease(selectedRelease) }, viewModel::togglePreferLossless,
                                        viewModel::playTracks, viewModel::playNextInQueue, viewModel::addToQueue, viewModel::openPlaylistPicker,
                                        viewModel::downloadTrackOffline, viewModel::toggleBookmark, bottomPad
                                    )
                                } else {
                                    AnimatedContent(uiState.selectedDestination, transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(110)) }, label = "dest") { dest ->
                                        when (dest) {
                                            AppDestination.ARCHIVE -> ArchiveExplorerScreen(
                                                uiState.selectedExploreTab, uiState.selectedCollection, uiState.archiveSearchQuery, uiState.totalArchiveFound,
                                                uiState.archiveReleasesState, uiState.selectedChartRegion, uiState.selectedChartKind, uiState.chartsState,
                                                viewModel.hubStore, appLanguage, bookmarkedIds, trackSummary.trackId, trackSummary.isPlaying, preferLossless, isDarkTheme,
                                                viewModel::selectExploreTab, viewModel::selectChartRegion, viewModel::selectChartKind, viewModel::loadCharts,
                                                viewModel::playTracks, { viewModel.setPlayerExpanded(true) }, viewModel::toggleBookmark,
                                                viewModel::findChartEntryInPeerTube, viewModel::findChartEntryInArchive,
                                                viewModel::updateArchiveSearchQuery, viewModel::submitArchiveSearch, viewModel::clearArchiveSearch,
                                                viewModel::selectCollection, viewModel::openRelease, viewModel::togglePreferLossless, viewModel::toggleTheme,
                                                { viewModel.setShowLanguageDialog(true) }, viewModel::loadArchiveReleases, bottomPad
                                            )
                                            AppDestination.RADIO -> RadioStreamsScreen(
                                                uiState = uiState, adBlockStatus = adBlockStatus, fmPresets = fmPresets, subscribedPodcasts = subscribedPodcasts,
                                                bookmarkedIds = bookmarkedIds, offlineIds = offlineIds, currentTrackId = trackSummary.trackId,
                                                isPlaying = trackSummary.isPlaying, viewModel = viewModel, bottomContentPadding = bottomPad
                                            )
                                            AppDestination.SYNC -> SyncAndCatalogScreen(
                                                syncState, uiState.catalogSearchQuery, uiState.catalogState,
                                                viewModel::startHostSync, viewModel::stopMultiPhoneSync, viewModel::scanNearbySyncHosts,
                                                viewModel::joinHostSync, viewModel::joinDiscoveredHost, viewModel::updateCatalogQuery,
                                                viewModel::searchCatalog, viewModel::crossReferenceInArchive, bottomPad
                                            )
                                            AppDestination.VAULT -> PersonalVaultScreen(
                                                uiState.selectedVaultTab, localTracks, playlists, uiState.selectedPlaylist, selectedPlaylistTracks,
                                                offlineTracks, bookmarkedTracks, recentHistory, bookmarkedIds, offlineIds, uiState.downloadingTrackProgress,
                                                uiState.isScanningFolder, trackSummary.trackId, trackSummary.isPlaying,
                                                viewModel::selectVaultTab, viewModel::importLocalAudio, viewModel::importLocalFolder, viewModel::createPlaylist,
                                                viewModel::deletePlaylist, viewModel::openPlaylist, viewModel::closePlaylist, viewModel::removeTrackFromSelectedPlaylist,
                                                viewModel::playTracks, viewModel::playNextInQueue, viewModel::addToQueue, viewModel::openPlaylistPicker,
                                                viewModel::downloadTrackOffline, viewModel::deleteOfflineTrack, viewModel::toggleBookmark,
                                                viewModel::removeLocalTrack, viewModel::clearHistory, bottomPad
                                            )
                                            AppDestination.PROFILE -> SoundSpaceProfileScreen(
                                                soundSpaceProfile, appLanguage, top8Tracks, bookmarkedTracks.size, offlineTracks.size, localTracks.size,
                                                playlists.size, bookmarkedIds, trackSummary.trackId, trackSummary.isPlaying, hasActive,
                                                viewModel::updateSoundSpaceProfile, viewModel::playProfileAnthem, viewModel::setCurrentTrackAsAnthem,
                                                viewModel::buildShareableProfileText, viewModel::importFriendProfileCard, viewModel::setAppLanguage,
                                                viewModel::playTracks, viewModel::playNextInQueue, viewModel::addToQueue, viewModel::openPlaylistPicker,
                                                viewModel::toggleBookmark, bottomPad
                                            )
                                        }
                                    }
                                }

                                if (useRail && hasActive && !uiState.isPlayerExpanded) {
                                    MiniPlayerHost(viewModel.playbackState, { viewModel.setPlayerExpanded(true) }, viewModel::togglePlayPause, viewModel::skipNext, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
                                }
                            }
                        }
                    }

                    if (uiState.showLanguageDialog) {
                        LanguagePickerDialog(appLanguage, viewModel::setAppLanguage) { viewModel.setShowLanguageDialog(false) }
                    }
                    uiState.playlistPickerTrack?.let { t ->
                        PlaylistPickerDialog(t, playlists, viewModel::dismissPlaylistPicker, { viewModel.addTrackToPlaylist(it, t) }, viewModel::createPlaylist)
                    }
                    AnimatedVisibility(uiState.isPlayerExpanded && hasActive, enter = slideInVertically { it / 2 } + fadeIn(), exit = slideOutVertically { it / 2 } + fadeOut()) {
                        FullNowPlayingHost(
                            playbackStateFlow = viewModel.playbackState,
                            dspStateFlow = viewModel.dspState,
                            uiState = uiState,
                            bookmarkedIds = bookmarkedIds,
                            offlineIds = offlineIds,
                            viewModel = viewModel,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniPlayerHost(
    playbackStateFlow: StateFlow<PlaybackState>,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val playbackState by playbackStateFlow.collectAsStateWithLifecycle()
    MiniPlayerBar(playbackState, onExpand, onTogglePlayPause, onSkipNext, modifier)
}

@Composable
private fun FullNowPlayingHost(
    playbackStateFlow: StateFlow<PlaybackState>,
    dspStateFlow: StateFlow<DspState>,
    uiState: ArchiveUiState,
    bookmarkedIds: Set<String>,
    offlineIds: Set<String>,
    viewModel: ArchiveViewModel,
) {
    val playbackState by playbackStateFlow.collectAsStateWithLifecycle()
    val dspState by dspStateFlow.collectAsStateWithLifecycle()
    playbackState.currentTrack?.let { active ->
        FullNowPlayingOverlay(
            playbackState, dspState, uiState.lyricsState, uiState.visualizerMode,
            bookmarkedIds.contains(active.id), offlineIds.contains(active.id) || active.isOfflineCached,
            uiState.downloadingTrackProgress[active.id], { viewModel.setPlayerExpanded(false) },
            viewModel::togglePlayPause, viewModel::seekTo, viewModel::seekBackward5s, viewModel::seekForward5s,
            viewModel::seekBackward15s, viewModel::seekForward15s, viewModel::skipNext, viewModel::skipPrevious,
            viewModel::toggleShuffle, viewModel::cycleRepeatMode, viewModel::toggleBookmark, viewModel::downloadTrackOffline,
            viewModel::openPlaylistPicker, viewModel::toggleVisualizerMode, viewModel::attachVideoSurface,
            viewModel::toggleVideoModePreferred, viewModel::cycleVideoAspectMode, viewModel::importSubtitleFile,
            viewModel::togglePersianSubtitleNormalizer, viewModel::shiftSubtitleDelay, viewModel::cycleSubtitleScale,
            viewModel::clearSubtitles, viewModel::exportNormalizedAssText, viewModel::selectQueueIndex,
            viewModel::moveQueueItem, viewModel::removeFromQueue, viewModel::setDspEnabled, viewModel::applyEqPreset,
            viewModel::setEqBandGain, viewModel::setBassBoost, viewModel::setLoudnessGain, viewModel::setPlaybackSpeed,
            viewModel::setPlaybackPitch, viewModel::setSkipSilence, viewModel::setLoopPointA, viewModel::setLoopPointB,
            viewModel::clearAbLoop, viewModel::setSleepTimerMinutes, viewModel::setSleepTimerEndOfTrack,
            viewModel::cancelSleepTimer, viewModel::retryLyrics, viewModel::dismissPlayerError
        )
    }
}

@Composable
private fun LanguagePickerDialog(currentLanguage: AppLanguage, onSelect: (AppLanguage) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.language_picker_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLanguage.entries.forEach { lang ->
                    val sel = lang == currentLanguage
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onSelect(lang) }.testTag("dialog_lang_${lang.code}")
                    ) {
                        Row(modifier = Modifier.fillMaxWidth().padding(14.dp, 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(lang.nativeLabel, style = MaterialTheme.typography.titleSmall)
                            if (sel) Icon(Icons.Filled.Check, "Selected", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun destinationLabel(d: AppDestination): String = when (d) {
    AppDestination.ARCHIVE -> stringResource(R.string.nav_archive)
    AppDestination.RADIO -> stringResource(R.string.nav_radio)
    AppDestination.SYNC -> stringResource(R.string.nav_catalog)
    AppDestination.VAULT -> stringResource(R.string.nav_vault)
    AppDestination.PROFILE -> stringResource(R.string.nav_profile)
}

private fun destinationIcon(d: AppDestination, sel: Boolean) = when (d) {
    AppDestination.ARCHIVE -> if (sel) Icons.Filled.Album else Icons.Outlined.Album
    AppDestination.RADIO -> if (sel) Icons.Filled.Radio else Icons.Outlined.Radio
    AppDestination.SYNC -> if (sel) Icons.Filled.Podcasts else Icons.Outlined.Podcasts
    AppDestination.VAULT -> if (sel) Icons.Filled.Folder else Icons.Outlined.Folder
    AppDestination.PROFILE -> if (sel) Icons.Filled.Person else Icons.Outlined.Person
}

private class LocalizedActivityContextWrapper(base: Context, private val localizedContext: Context) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedContext.resources
    override fun getAssets(): AssetManager = localizedContext.assets
    override fun getTheme(): Resources.Theme = super.getTheme()
}
