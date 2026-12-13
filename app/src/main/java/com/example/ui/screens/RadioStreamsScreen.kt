package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AdBlockStatus
import com.example.data.model.FmPresetSlot
import com.example.data.model.PeerTubeItem
import com.example.data.model.PodcastShow
import com.example.data.model.RadioStation
import com.example.ui.ArchiveUiState
import com.example.ui.ArchiveViewModel
import com.example.ui.AsyncState
import com.example.ui.StreamSourceTab
import com.example.ui.components.AnimatedSpectrumBars
import com.example.ui.components.ArchiveArtwork
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErrorStatePanel
import com.example.ui.components.LoadingPanel
import com.example.ui.components.MetadataPill
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioSearchBar
import com.example.ui.components.TrackListRow
import com.example.ui.components.formatCompactCount
import com.example.ui.components.formatDurationSeconds

private val RADIO_TAGS = listOf(
    null to "Top Voted", "fm" to "FM Broadcast", "news" to "News & Talk", "sports" to "Sports",
    "jazz" to "Jazz", "classical" to "Classical", "ambient" to "Ambient", "lofi" to "Lo-Fi",
    "electronic" to "Electronic", "persian" to "Farsi / Iran", "chinese" to "Mandarin / CN", "shortwave" to "Shortwave / AM"
)
private val PEERTUBE_TAGS = listOf("live concert", "tv show", "documentary", "lofi beats", "synthwave", "tech talk", "sci-fi", "acoustic")
private const val YTDLNIS_PKG = "com.deniscerri.ytdl"
private const val YTDLNIS_URL = "https://github.com/deniscerri/ytdlnis"

@Composable
fun RadioStreamsScreen(
    uiState: ArchiveUiState,
    adBlockStatus: AdBlockStatus,
    fmPresets: List<FmPresetSlot>,
    subscribedPodcasts: List<PodcastShow>,
    bookmarkedIds: Set<String>,
    offlineIds: Set<String>,
    currentTrackId: String?,
    isPlaying: Boolean,
    viewModel: ArchiveViewModel,
    bottomContentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val focus = LocalFocusManager.current
    val context = LocalContext.current
    val m3uPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), viewModel::importM3uFromLocalFile)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 14.dp, bottom = bottomContentPadding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "streams_hdr") {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                MetadataPill(stringResource(R.string.radio_header_eyebrow), containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.radio_header_title), style = MaterialTheme.typography.headlineMedium)
                Text(stringResource(R.string.radio_header_subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // 6-Source Selector: FM Tuner | Podcasts | Sat & Starlink | NAS, TV & DNS | PeerTube | M3U & Web
        item(key = "source_tabs") {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(StreamSourceTab.entries, key = { it.name }) { tab ->
                    val (label, icon) = when (tab) {
                        StreamSourceTab.RADIO -> stringResource(R.string.source_tab_radio) to Icons.Filled.Radio
                        StreamSourceTab.PODCASTS -> stringResource(R.string.source_tab_podcasts) to Icons.Filled.Podcasts
                        StreamSourceTab.SATELLITE -> stringResource(R.string.source_tab_satellite) to Icons.Filled.SatelliteAlt
                        StreamSourceTab.NAS_TV -> "NAS, TV & DNS" to Icons.Filled.Lan
                        StreamSourceTab.PEERTUBE -> stringResource(R.string.source_tab_peertube) to Icons.Filled.SmartDisplay
                        StreamSourceTab.M3U_WEB -> stringResource(R.string.source_tab_m3u) to Icons.Filled.Link
                    }
                    FilterChip(
                        selected = uiState.selectedStreamTab == tab,
                        onClick = { viewModel.selectStreamTab(tab) },
                        label = { Text(label) },
                        leadingIcon = { Icon(icon, null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("stream_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        when (uiState.selectedStreamTab) {
            StreamSourceTab.RADIO -> {
                item(key = "fm_deck") {
                    FmTunerDeck(
                        tunedFrequencyMhz = uiState.fmFrequencyMhz, tunedStationName = uiState.fmTunedStationName,
                        tunedStationSubtitle = uiState.fmTunedStationSubtitle, isPlaying = isPlaying, isScanning = uiState.isFmScanning,
                        hardwareStatus = uiState.radioHardwareStatus, presets = fmPresets,
                        onStepFrequency = viewModel::stepFmFrequency, onSetFrequency = viewModel::setFmFrequency,
                        onSeekPrevStation = viewModel::seekPrevFmStation, onSeekNextStation = viewModel::seekNextFmStation,
                        onAutoScan = viewModel::autoScanFmBand, onTogglePlayPause = viewModel::togglePlayPause,
                        onToggleSpeakerOutput = viewModel::toggleRadioSpeakerOutput, onQuickSleepTimer = { viewModel.setSleepTimerMinutes(30) },
                        onLaunchSamsungFm = viewModel::launchSamsungFmChip, onSelectPreset = viewModel::selectFmPreset,
                        onPinCurrentToSlot = viewModel::pinCurrentToFmSlot, onClearPresetSlot = viewModel::clearFmPresetSlot,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                item(key = "radio_search") {
                    StudioSearchBar(
                        value = uiState.radioSearchQuery, onValueChange = viewModel::updateRadioSearchQuery,
                        placeholder = stringResource(R.string.radio_search_placeholder),
                        onSearch = { focus.clearFocus(); viewModel.loadRadioStations() },
                        onClear = viewModel::loadRadioStations, testTag = "radio_search_input",
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                item(key = "radio_tags") {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(RADIO_TAGS, key = { it.second }) { (tag, label) ->
                            FilterChip(selected = uiState.selectedRadioTag == tag, onClick = { viewModel.selectRadioTag(tag) }, label = { Text(label) })
                        }
                    }
                }
                when (val s = uiState.radioStationsState) {
                    AsyncState.Idle, AsyncState.Loading -> item(key = "r_load") { LoadingPanel("Tuning global FM & broadcast stations…") }
                    is AsyncState.Error -> item(key = "r_err") { ErrorStatePanel(s.message, viewModel::loadRadioStations, Modifier.padding(horizontal = 16.dp)) }
                    is AsyncState.Success -> {
                        if (s.data.isEmpty()) item(key = "r_empty") { EmptyStatePanel(Icons.Filled.Radio, "No stations matched", "Try another country, FM frequency, or tag.") }
                        else itemsIndexed(s.data, key = { _, st -> st.stationUuid }) { idx, st ->
                            RadioStationRow(st, currentTrackId == "radio:${st.stationUuid}", isPlaying, { viewModel.tuneRadioStationOnDial(s.data, idx) }, Modifier.padding(horizontal = 16.dp))
                        }
                    }
                }
            }

            StreamSourceTab.PODCASTS -> podcastsTabItems(
                podcastQuery = uiState.podcastSearchQuery, customRssInput = uiState.customRssInput,
                podcastsState = uiState.podcastsState, subscribedPodcasts = subscribedPodcasts,
                selectedPodcast = uiState.selectedPodcast, episodesState = uiState.podcastEpisodesState,
                bookmarkedIds = bookmarkedIds, offlineIds = offlineIds, downloadingProgress = uiState.downloadingTrackProgress,
                currentTrackId = currentTrackId, isPlaying = isPlaying, focusManager = focus,
                onPodcastQueryChange = viewModel::updatePodcastQuery, onSearchPodcasts = viewModel::searchPodcasts,
                onCustomRssChange = viewModel::updateCustomRssInput, onLoadCustomRss = viewModel::loadCustomPodcastRss,
                onOpenPodcast = viewModel::openPodcast, onClosePodcast = viewModel::closePodcast,
                onToggleSubscribe = viewModel::togglePodcastSubscription, onPlayTracks = viewModel::playTracks,
                onPlayNext = viewModel::playNextInQueue, onAddToQueue = viewModel::addToQueue,
                onAddToPlaylist = viewModel::openPlaylistPicker, onDownloadOffline = viewModel::downloadTrackOffline,
                onToggleBookmark = viewModel::toggleBookmark
            )

            StreamSourceTab.SATELLITE -> satelliteHubItems(
                selectedGroup = uiState.selectedSatelliteGroup, satelliteFilterQuery = uiState.satelliteFilterQuery,
                satellitesState = uiState.satellitesState, hardwareStatus = uiState.radioHardwareStatus,
                currentTrackId = currentTrackId, isPlaying = isPlaying, context = context,
                onSelectGroup = viewModel::selectSatelliteGroup, onFilterQueryChange = viewModel::updateSatelliteFilter,
                onRetrySatellites = viewModel::loadSatellites, onPlaySatAudio = viewModel::playTracks
            )

            StreamSourceTab.NAS_TV -> {
                item(key = "nas_pad") {
                    Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {}
                }
                mediaSuiteTabContent(
                    adBlockStatus = adBlockStatus, nasUrlInput = uiState.nasUrlInput, nasKind = uiState.nasKind,
                    nasUserInput = uiState.nasUserInput, nasPassInput = uiState.nasPassInput,
                    isScanningNas = uiState.isScanningNas, discoveredNasHosts = uiState.discoveredNasHosts,
                    nasTracksState = uiState.nasTracksState, stremioUrlInput = uiState.stremioUrlInput,
                    stremioManifest = uiState.stremioManifest, stremioItemsState = uiState.stremioItemsState,
                    resolvingStremioId = uiState.resolvingStremioId, bookmarkedIds = bookmarkedIds,
                    currentTrackId = currentTrackId, isPlaying = isPlaying,
                    onSetAdBlockEnabled = viewModel::setAdBlockEnabled, onSetDnsProvider = viewModel::setDnsProvider,
                    onAddBlockedDomain = viewModel::addBlockedDomain, onRemoveBlockedDomain = viewModel::removeBlockedDomain,
                    onNasUrlChange = viewModel::updateNasUrl, onSelectNasKind = viewModel::selectNasKind,
                    onNasUserChange = viewModel::updateNasUser, onNasPassChange = viewModel::updateNasPass,
                    onScanLanNas = viewModel::scanLanNasServers, onConnectNas = viewModel::connectHomeNas,
                    onOpenLocalVideo = viewModel::openLocalVideoAndPlay, onImportSoftSub = viewModel::importSubtitleFile,
                    onStremioUrlChange = viewModel::updateStremioUrl, onLoadStremioAddon = viewModel::loadStremioAddon,
                    onPlayStremioItem = viewModel::playStremioItem, onPlayTracks = viewModel::playTracks,
                    onPlayNext = viewModel::playNextInQueue, onAddToQueue = viewModel::addToQueue,
                    onAddToPlaylist = viewModel::openPlaylistPicker, onToggleBookmark = viewModel::toggleBookmark
                )
            }

            StreamSourceTab.PEERTUBE -> {
                item(key = "pt_search") {
                    StudioSearchBar(
                        value = uiState.peerTubeQuery, onValueChange = viewModel::updatePeerTubeQuery,
                        placeholder = stringResource(R.string.peertube_search_placeholder),
                        onSearch = { focus.clearFocus(); viewModel.searchPeerTube() },
                        onClear = { viewModel.searchPeerTube("") }, testTag = "peertube_search_input",
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                item(key = "pt_tags") {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PEERTUBE_TAGS, key = { it }) { tag ->
                            FilterChip(selected = uiState.peerTubeQuery.equals(tag, true), onClick = { viewModel.searchPeerTube(tag) }, label = { Text(tag) })
                        }
                    }
                }
                when (val pt = uiState.peerTubeState) {
                    AsyncState.Idle, AsyncState.Loading -> item(key = "pt_load") { LoadingPanel("Searching PeerTube Sepia Search…") }
                    is AsyncState.Error -> item(key = "pt_err") { ErrorStatePanel(pt.message, { viewModel.searchPeerTube() }, Modifier.padding(horizontal = 16.dp)) }
                    is AsyncState.Success -> {
                        if (pt.data.isEmpty()) item(key = "pt_empty") { EmptyStatePanel(Icons.Filled.SmartDisplay, "No PeerTube videos found", "Try live concert, tv show, documentary, synthwave, or lofi.") }
                        else items(pt.data, key = { "${it.host}:${it.uuid}" }) { item ->
                            PeerTubeCard(
                                item = item,
                                isResolving = uiState.resolvingPeerTubeId == item.uuid,
                                isBookmarked = bookmarkedIds.contains("peertube:${item.host}:${item.uuid}"),
                                onPlay = { viewModel.playPeerTubeItem(item) },
                                onToggleSave = { viewModel.savePeerTubeItem(item) },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }

            StreamSourceTab.M3U_WEB -> {
                item(key = "direct_url") {
                    StudioCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text(stringResource(R.string.radio_direct_url_label), style = MaterialTheme.typography.titleMedium)
                        Text("Paste any HTTP/HLS audio/video stream or shared X/Xitter/web media URL.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = uiState.directStreamUrlInput, onValueChange = viewModel::updateDirectStreamUrl, placeholder = { Text("https://… (.mp3, .flac, .mp4, .m3u8)") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().testTag("direct_url_input"))
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { focus.clearFocus(); viewModel.playDirectStreamUrl() }, modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("play_direct_url_button")) {
                                Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Stream Now")
                            }
                            OutlinedButton(
                                onClick = {
                                    val url = uiState.directStreamUrlInput.trim()
                                    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, url.ifBlank { YTDLNIS_URL }) }
                                    val ytdl = Intent(send).setPackage(YTDLNIS_PKG)
                                    runCatching { context.startActivity(ytdl) }.onFailure { runCatching { context.startActivity(Intent.createChooser(send, "Send to YTDLnis")) } }
                                },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("send_to_ytdlnis_button")
                            ) { Icon(Icons.Filled.Share, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("YTDLnis") }
                        }
                    }
                }
                item(key = "m3u_card") {
                    StudioCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text("M3U / M3U8 Playlist Importer", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = uiState.m3uUrlInput, onValueChange = viewModel::updateM3uUrlInput, placeholder = { Text("https://example.org/radio.m3u8") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().testTag("m3u_url_input"))
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { focus.clearFocus(); viewModel.importM3uFromUrl() }, enabled = !uiState.isLoadingM3u, modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("load_m3u_url_button")) {
                                Text(if (uiState.isLoadingM3u) "Loading…" else "Load M3U URL")
                            }
                            FilledTonalButton(onClick = { m3uPicker.launch(arrayOf("audio/x-mpegurl", "application/vnd.apple.mpegurl", "text/plain", "*/*")) }, modifier = Modifier.minimumInteractiveComponentSize().testTag("pick_local_m3u_button")) {
                                Icon(Icons.Filled.FolderOpen, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Local .m3u")
                            }
                        }
                    }
                }
                if (uiState.m3uTracks.isNotEmpty()) {
                    item(key = "m3u_hdr") {
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Imported M3U (${uiState.m3uTracks.size})", style = MaterialTheme.typography.titleMedium)
                            OutlinedButton(onClick = { viewModel.playTracks(uiState.m3uTracks, 0) }) { Icon(Icons.AutoMirrored.Filled.QueueMusic, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Play All") }
                        }
                    }
                    items(uiState.m3uTracks, key = { it.id }) { t ->
                        TrackListRow(
                            track = t, indexNumber = null, isCurrent = currentTrackId == t.id, isPlaying = isPlaying,
                            isBookmarked = bookmarkedIds.contains(t.id), onPlay = { viewModel.playTracks(uiState.m3uTracks, uiState.m3uTracks.indexOf(t)) },
                            onToggleBookmark = { viewModel.toggleBookmark(t) }, onPlayNext = { viewModel.playNextInQueue(t) },
                            onAddToQueue = { viewModel.addToQueue(t) }, onAddToPlaylist = { viewModel.openPlaylistPicker(t) },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
                item(key = "ytdlnis_card") {
                    StudioCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Download, null, tint = MaterialTheme.colorScheme.secondary)
                            Text("YTDLnis Companion Bridge", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("Share any URL directly to YTDLnis (com.deniscerri.ytdl), then tap Scan Folder in Vault to index downloaded tracks.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(YTDLNIS_URL))) } }, modifier = Modifier.testTag("open_ytdlnis_github")) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("YTDLnis GitHub")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RadioStationRow(station: RadioStation, isCurrent: Boolean, isPlaying: Boolean, onPlay: () -> Unit, modifier: Modifier = Modifier) {
    StudioCard(
        modifier = modifier.clickable(onClick = onPlay).semantics { contentDescription = "Radio station ${station.name}, ${station.country ?: "Global"}, ${station.codec}" }.testTag("radio_${station.stationUuid}"),
        containerColor = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
        borderColor = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
        padding = 12.dp
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ArchiveArtwork(station.favicon, null, cornerRadius = 10.dp, modifier = Modifier.size(48.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(station.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                Text(station.country ?: "Global Open Radio", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetadataPill(station.codec.uppercase())
                    if (station.bitrate > 0) MetadataPill("${station.bitrate} kbps")
                    station.tags.firstOrNull()?.let { MetadataPill(it) }
                }
            }
            if (isCurrent) AnimatedSpectrumBars(isPlaying, barCount = 3, modifier = Modifier.size(18.dp))
            else Icon(Icons.Filled.Public, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PeerTubeCard(
    item: PeerTubeItem,
    isResolving: Boolean,
    isBookmarked: Boolean,
    onPlay: () -> Unit,
    onToggleSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StudioCard(
        modifier = modifier.clickable(enabled = !isResolving, onClick = onPlay).semantics { contentDescription = "PeerTube ${item.title} by ${item.channelName} on ${item.host}" }.testTag("pt_${item.uuid}"),
        padding = 12.dp
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ArchiveArtwork(item.thumbnailUrl, null, cornerRadius = 10.dp, modifier = Modifier.size(60.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${item.channelName} · ${item.host}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetadataPill("PEERTUBE", containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
                    if (item.durationSeconds > 0L) MetadataPill(formatDurationSeconds(item.durationSeconds.toDouble()))
                    MetadataPill("${formatCompactCount(item.views)} views")
                }
            }
            IconButton(
                onClick = onToggleSave,
                enabled = !isResolving,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                    contentDescription = if (isBookmarked) "Remove ${item.title} from Vault" else "Save ${item.title} to Vault",
                    tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isResolving) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
            else Icon(Icons.Filled.PlayArrow, "Play ${item.title}", tint = MaterialTheme.colorScheme.primary)
        }
    }
}
