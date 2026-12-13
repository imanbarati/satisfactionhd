package com.example.ui

import android.app.Application
import android.net.Uri
import android.view.SurfaceView
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ArchivePreferences
import com.example.data.local.VaultDatabase
import com.example.data.model.AdBlockStatus
import com.example.data.model.AppLanguage
import com.example.data.model.ArchiveCollection
import com.example.data.model.ArchiveRelease
import com.example.data.model.ArchiveReleaseDetail
import com.example.data.model.CatalogRecording
import com.example.data.model.ChartEntry
import com.example.data.model.ChartKind
import com.example.data.model.ChartRegion
import com.example.data.model.DnsProvider
import com.example.data.model.EqPreset
import com.example.data.model.FmPresetSlot
import com.example.data.model.NasDiscoveredHost
import com.example.data.model.NasServerKind
import com.example.data.model.PeerTubeItem
import com.example.data.model.PlayableTrack
import com.example.data.model.PodcastEpisode
import com.example.data.model.PodcastShow
import com.example.data.model.RadioHardwareStatus
import com.example.data.model.RadioStation
import com.example.data.model.SatelliteGroup
import com.example.data.model.SatelliteObject
import com.example.data.model.SoundSpaceProfile
import com.example.data.model.StremioAddonManifest
import com.example.data.model.StremioCatalogItem
import com.example.data.model.TrackLyrics
import com.example.data.model.UserPlaylist
import com.example.data.model.VisualizerMode
import com.example.data.network.AdBlockDnsEngine
import com.example.data.network.NasMediaClient
import com.example.data.network.NetworkModule
import com.example.data.repository.ArchiveRepository
import com.example.player.ActiveTrackSummary
import com.example.player.ArchivePlayerController
import com.example.player.DspState
import com.example.player.HardwareRadioBridge
import com.example.player.PlaybackState
import com.example.sync.MultiPhoneSyncEngine
import com.example.sync.MultiPhoneSyncState
import com.example.sync.SyncFrame
import com.example.sync.SyncRole
import com.example.ui.effect.EntertainmentHubStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

enum class AppDestination { ARCHIVE, RADIO, SYNC, VAULT, PROFILE }
enum class ExploreTab { ARCHIVE, CHARTS, TV, BOOKS, ARCADE }
enum class StreamSourceTab { RADIO, PODCASTS, SATELLITE, NAS_TV, PEERTUBE, M3U_WEB }
enum class VaultTab { LOCAL, PLAYLISTS, OFFLINE, SAVED, RECENT }

@Immutable
sealed interface AsyncState<out T> {
    data object Idle : AsyncState<Nothing>
    data object Loading : AsyncState<Nothing>
    data class Success<T>(val data: T) : AsyncState<T>
    data class Error(val message: String) : AsyncState<Nothing>
}

@Immutable
data class ArchiveUiState(
    val selectedDestination: AppDestination = AppDestination.ARCHIVE,
    val selectedExploreTab: ExploreTab = ExploreTab.ARCHIVE,
    val selectedCollection: ArchiveCollection = ArchiveCollection.ALL,
    val archiveSearchQuery: String = "",
    val totalArchiveFound: Long = 0L,
    val archiveReleasesState: AsyncState<List<ArchiveRelease>> = AsyncState.Loading,
    val selectedRelease: ArchiveRelease? = null,
    val releaseDetailState: AsyncState<ArchiveReleaseDetail> = AsyncState.Idle,
    // Billboards & Charts
    val selectedChartRegion: ChartRegion = ChartRegion.US,
    val selectedChartKind: ChartKind = ChartKind.TOP_SONGS,
    val chartsState: AsyncState<List<ChartEntry>> = AsyncState.Idle,
    // Streams Hub (FM, Podcasts, Sat/Starlink, NAS/TV/uBlock/Stremio, PeerTube, M3U)
    val selectedStreamTab: StreamSourceTab = StreamSourceTab.RADIO,
    val fmFrequencyMhz: Float = 91.5f,
    val fmTunedStationName: String = "",
    val fmTunedStationSubtitle: String = "",
    val isFmScanning: Boolean = false,
    val radioHardwareStatus: RadioHardwareStatus = RadioHardwareStatus(),
    val radioSearchQuery: String = "",
    val selectedRadioTag: String? = null,
    val directStreamUrlInput: String = "",
    val radioStationsState: AsyncState<List<RadioStation>> = AsyncState.Idle,
    // Podcasts
    val podcastSearchQuery: String = "",
    val customRssInput: String = "",
    val podcastsState: AsyncState<List<PodcastShow>> = AsyncState.Idle,
    val selectedPodcast: PodcastShow? = null,
    val podcastEpisodesState: AsyncState<List<PodcastEpisode>> = AsyncState.Idle,
    // Satellites & Starlink
    val selectedSatelliteGroup: SatelliteGroup = SatelliteGroup.STARLINK,
    val satelliteFilterQuery: String = "",
    val satellitesState: AsyncState<List<SatelliteObject>> = AsyncState.Idle,
    // Home NAS, Smart TV & Open Stremio
    val nasUrlInput: String = "http://192.168.1.100:8096",
    val nasKind: NasServerKind = NasServerKind.AUTO,
    val nasUserInput: String = "",
    val nasPassInput: String = "",
    val isScanningNas: Boolean = false,
    val discoveredNasHosts: List<NasDiscoveredHost> = emptyList(),
    val nasTracksState: AsyncState<List<PlayableTrack>> = AsyncState.Idle,
    val stremioUrlInput: String = "",
    val stremioManifest: StremioAddonManifest? = null,
    val stremioItemsState: AsyncState<List<StremioCatalogItem>> = AsyncState.Idle,
    val resolvingStremioId: String? = null,
    // PeerTube & M3U
    val peerTubeQuery: String = "",
    val peerTubeState: AsyncState<List<PeerTubeItem>> = AsyncState.Idle,
    val resolvingPeerTubeId: String? = null,
    val m3uUrlInput: String = "",
    val m3uTracks: List<PlayableTrack> = emptyList(),
    val isLoadingM3u: Boolean = false,
    // Catalog & Vault
    val catalogSearchQuery: String = "",
    val catalogState: AsyncState<List<CatalogRecording>> = AsyncState.Idle,
    val selectedVaultTab: VaultTab = VaultTab.LOCAL,
    val selectedPlaylist: UserPlaylist? = null,
    val playlistPickerTrack: PlayableTrack? = null,
    // Player & Studio
    val isPlayerExpanded: Boolean = false,
    val visualizerMode: VisualizerMode = VisualizerMode.SPECTRUM_WAVE,
    val lyricsState: AsyncState<TrackLyrics?> = AsyncState.Idle,
    val downloadingTrackProgress: Map<String, Float> = emptyMap(),
    val isScanningFolder: Boolean = false,
    val showLanguageDialog: Boolean = false,
    val statusBannerMessage: String? = null,
    val accessibilityAnnouncement: String = "",
)

class ArchiveViewModel(application: Application) : AndroidViewModel(application) {
    private val database = VaultDatabase.getInstance(application)
    private val repository = ArchiveRepository(
        NetworkModule.internetArchiveApi, NetworkModule.musicBrainzApi, NetworkModule.radioBrowserApi,
        NetworkModule.lrcLibApi, NetworkModule.peerTubeApi, NetworkModule.itunesPodcastApi,
        NetworkModule.celesTrakApi, NetworkModule.downloadClient,
        database.vaultDao(), database.playlistDao(), ArchivePreferences(application),
    )
    private val hardwareRadioBridge = HardwareRadioBridge(application)
    private val playerController = ArchivePlayerController(application) { track ->
        viewModelScope.launch {
            repository.recordHistory(track)
            repository.incrementPlayCount()
            announce("Now playing ${track.title} by ${track.artist}")
            loadLyricsForTrack(track)
            broadcastCurrentHostState()
        }
    }
    private val syncEngine = MultiPhoneSyncEngine(application) { frame -> viewModelScope.launch { applyGuestSyncFrame(frame) } }

    private val _uiState = MutableStateFlow(ArchiveUiState())
    val uiState: StateFlow<ArchiveUiState> = _uiState.asStateFlow()
    val playbackState: StateFlow<PlaybackState> = playerController.state
    val activeTrackSummary: StateFlow<ActiveTrackSummary> = playerController.state
        .map { ActiveTrackSummary(it.currentTrack?.id, it.isPlaying, it.currentTrack != null) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ActiveTrackSummary())
    val hubStore: EntertainmentHubStore = EntertainmentHubStore(application, viewModelScope)
    val dspState: StateFlow<DspState> = playerController.dspState
    val syncState: StateFlow<MultiPhoneSyncState> = syncEngine.state
    val adBlockStatus: StateFlow<AdBlockStatus> = AdBlockDnsEngine.status

    private fun <T> Flow<T>.uiFlow(initial: T) = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initial)
    val localTracks = repository.localTracks.uiFlow(emptyList())
    val offlineTracks = repository.offlineTracks.uiFlow(emptyList())
    val bookmarkedTracks = repository.bookmarkedTracks.uiFlow(emptyList())
    val recentHistory = repository.recentHistory.uiFlow(emptyList())
    val bookmarkedIds = repository.bookmarkedIds.uiFlow(emptySet())
    val offlineIds = repository.offlineIds.uiFlow(emptySet())
    val playlists = repository.playlists.uiFlow(emptyList())
    val preferLossless = repository.preferLossless.uiFlow(false)
    val isDarkTheme = repository.isDarkTheme.uiFlow(true)
    val appLanguage = repository.appLanguage.uiFlow(AppLanguage.ENGLISH)
    val soundSpaceProfile = repository.soundSpaceProfile.uiFlow(SoundSpaceProfile())
    val fmPresets = repository.fmPresets.uiFlow(emptyList())
    val subscribedPodcasts = repository.subscribedPodcasts.uiFlow(emptyList())

    private val _selectedPlaylistTracks = MutableStateFlow<List<PlayableTrack>>(emptyList())
    val selectedPlaylistTracks: StateFlow<List<PlayableTrack>> = _selectedPlaylistTracks.asStateFlow()

    private val jobs = mutableMapOf<String, Job>()
    private var stopNasDiscovery: (() -> Unit)? = null

    init {
        NetworkModule.init(application)
        loadArchiveReleases()
        refreshRadioHardwareStatus()
    }

    private fun launchKeyed(key: String, block: suspend CoroutineScope.() -> Unit) {
        jobs[key]?.cancel()
        jobs[key] = viewModelScope.launch { block() }
    }

    private fun <T> runAsync(
        key: String,
        setState: ArchiveUiState.(AsyncState<T>) -> ArchiveUiState,
        fallbackError: String,
        onSuccessAnnounce: ((T) -> String)? = null,
        loader: suspend () -> T,
    ) {
        _uiState.update { it.setState(AsyncState.Loading) }
        launchKeyed(key) {
            try {
                val data = loader()
                _uiState.update { it.setState(AsyncState.Success(data)) }
                onSuccessAnnounce?.invoke(data)?.let(::announce)
            } catch (e: Exception) {
                _uiState.update { it.setState(AsyncState.Error(e.localizedMessage ?: fallbackError)) }
            }
        }
    }

    private fun announce(text: String) = _uiState.update { it.copy(accessibilityAnnouncement = text) }
    private fun banner(msg: String, speak: Boolean = false) {
        _uiState.update { it.copy(statusBannerMessage = msg) }
        if (speak) announce(msg)
    }

    fun refreshRadioHardwareStatus() = _uiState.update { it.copy(radioHardwareStatus = hardwareRadioBridge.queryStatus()) }

    fun selectDestination(dest: AppDestination) {
        _uiState.update { it.copy(selectedDestination = dest) }
        if (dest == AppDestination.RADIO) {
            refreshRadioHardwareStatus()
            if (_uiState.value.radioStationsState is AsyncState.Idle) loadRadioStations()
        }
    }

    fun selectStreamTab(tab: StreamSourceTab) {
        _uiState.update { it.copy(selectedStreamTab = tab) }
        when (tab) {
            StreamSourceTab.RADIO -> { refreshRadioHardwareStatus(); if (_uiState.value.radioStationsState is AsyncState.Idle) loadRadioStations() }
            StreamSourceTab.PODCASTS -> if (_uiState.value.podcastsState is AsyncState.Idle) searchPodcasts()
            StreamSourceTab.SATELLITE -> { refreshRadioHardwareStatus(); if (_uiState.value.satellitesState is AsyncState.Idle) loadSatellites() }
            StreamSourceTab.PEERTUBE -> if (_uiState.value.peerTubeState is AsyncState.Idle) searchPeerTube()
            StreamSourceTab.NAS_TV, StreamSourceTab.M3U_WEB -> Unit
        }
    }

    fun selectExploreTab(tab: ExploreTab) {
        _uiState.update { it.copy(selectedExploreTab = tab) }
        val spoken = when (tab) {
            ExploreTab.ARCHIVE -> "Open Music Archive"
            ExploreTab.CHARTS -> "Billboards and Charts"
            ExploreTab.TV -> "One Channel Live TV and IPTV-Org"
            ExploreTab.BOOKS -> "Books, PDF, EPUB, and Open-Pedia"
            ExploreTab.ARCADE -> "Arcade and Game Ports"
        }
        announce(spoken)
        if (tab == ExploreTab.CHARTS && _uiState.value.chartsState is AsyncState.Idle) loadCharts()
    }

    // Billboards & Global Charts
    fun selectChartRegion(region: ChartRegion) { _uiState.update { it.copy(selectedChartRegion = region) }; loadCharts() }
    fun selectChartKind(kind: ChartKind) { _uiState.update { it.copy(selectedChartKind = kind) }; loadCharts() }
    fun loadCharts() {
        val r = _uiState.value.selectedChartRegion; val k = _uiState.value.selectedChartKind
        runAsync("charts", { copy(chartsState = it) }, "Unable to load global charts.", { "Loaded ${it.size} ${r.label} ${k.label}" }) {
            repository.fetchMusicCharts(r, k)
        }
    }

    fun findChartEntryInPeerTube(entry: ChartEntry) {
        val q = "${entry.artist} ${entry.title}".trim()
        _uiState.update { it.copy(selectedDestination = AppDestination.RADIO, selectedStreamTab = StreamSourceTab.PEERTUBE, peerTubeQuery = q) }
        searchPeerTube(q)
    }

    fun findChartEntryInArchive(entry: ChartEntry) {
        val q = "${entry.artist} ${entry.title}".trim()
        _uiState.update { it.copy(selectedDestination = AppDestination.ARCHIVE, selectedExploreTab = ExploreTab.ARCHIVE, selectedCollection = ArchiveCollection.ALL, archiveSearchQuery = q) }
        loadArchiveReleases()
    }

    fun selectVaultTab(tab: VaultTab) = _uiState.update { it.copy(selectedVaultTab = tab, selectedPlaylist = null) }
    fun setShowLanguageDialog(show: Boolean) = _uiState.update { it.copy(showLanguageDialog = show) }
    fun setAppLanguage(lang: AppLanguage) = viewModelScope.launch {
        repository.setAppLanguage(lang)
        _uiState.update { it.copy(showLanguageDialog = false, statusBannerMessage = "Language set to ${lang.nativeLabel}") }
        announce("Language changed to ${lang.nativeLabel}")
    }

    fun handleSharedText(sharedText: String?) {
        if (sharedText.isNullOrBlank()) return
        val url = Regex("""https?://\S+""").find(sharedText)?.value ?: sharedText.trim()
        _uiState.update { it.copy(selectedDestination = AppDestination.RADIO, selectedStreamTab = StreamSourceTab.M3U_WEB, directStreamUrlInput = url, statusBannerMessage = "Loaded shared link into Streams.") }
    }

    // Archive Explorer
    fun updateArchiveSearchQuery(q: String) = _uiState.update { it.copy(archiveSearchQuery = q) }
    fun selectCollection(c: ArchiveCollection) { _uiState.update { it.copy(selectedCollection = c) }; loadArchiveReleases() }
    fun submitArchiveSearch() = loadArchiveReleases()
    fun clearArchiveSearch() { _uiState.update { it.copy(archiveSearchQuery = "") }; loadArchiveReleases() }

    fun loadArchiveReleases() {
        val col = _uiState.value.selectedCollection; val q = _uiState.value.archiveSearchQuery
        _uiState.update { it.copy(archiveReleasesState = AsyncState.Loading) }
        launchKeyed("archive") {
            try {
                val (total, releases) = repository.searchArchiveReleases(col, q)
                _uiState.update { it.copy(totalArchiveFound = total, archiveReleasesState = AsyncState.Success(releases)) }
                announce("Loaded ${releases.size} open archive releases")
            } catch (e: Exception) {
                _uiState.update { it.copy(archiveReleasesState = AsyncState.Error(e.localizedMessage ?: "Unable to connect to Internet Archive.")) }
            }
        }
    }

    fun openRelease(release: ArchiveRelease) {
        _uiState.update { it.copy(selectedRelease = release) }
        runAsync("detail", { copy(releaseDetailState = it) }, "Failed to read archive metadata.", { "Opened ${it.release.title} with ${it.tracks.size} tracks" }) {
            repository.fetchReleaseDetail(release, preferLossless.value)
        }
    }

    fun closeReleaseDetail() { jobs["detail"]?.cancel(); _uiState.update { it.copy(selectedRelease = null, releaseDetailState = AsyncState.Idle) } }

    // Home NAS, Smart TV, uBlock DNS/DoH & Open Stremio
    fun setAdBlockEnabled(enabled: Boolean) { AdBlockDnsEngine.setEnabled(enabled); banner(if (enabled) "uBlock DNS Shield enabled." else "uBlock DNS Shield paused.", true) }
    fun setDnsProvider(provider: DnsProvider) { AdBlockDnsEngine.setProvider(provider); banner("DNS switched to ${provider.label}", true) }
    fun addBlockedDomain(domain: String) { AdBlockDnsEngine.addCustomRule(domain); banner("Added uBlock rule for $domain") }
    fun removeBlockedDomain(domain: String) = AdBlockDnsEngine.removeCustomRule(domain)

    fun updateNasUrl(v: String) = _uiState.update { it.copy(nasUrlInput = v) }
    fun selectNasKind(k: NasServerKind) = _uiState.update { it.copy(nasKind = k) }
    fun updateNasUser(v: String) = _uiState.update { it.copy(nasUserInput = v) }
    fun updateNasPass(v: String) = _uiState.update { it.copy(nasPassInput = v) }

    fun scanLanNasServers() {
        stopNasDiscovery?.invoke()
        _uiState.update { it.copy(isScanningNas = true, discoveredNasHosts = emptyList()) }
        announce("Scanning home Wi-Fi for NAS servers")
        stopNasDiscovery = NasMediaClient.discoverLanNasServers(getApplication()) { found ->
            _uiState.update { s -> s.copy(discoveredNasHosts = (s.discoveredNasHosts.filterNot { it.baseUrl == found.baseUrl } + found)) }
        }
        launchKeyed("nas_scan") {
            delay(8000L)
            stopNasDiscovery?.invoke(); stopNasDiscovery = null
            _uiState.update { it.copy(isScanningNas = false) }
        }
    }

    fun connectHomeNas(overrideUrl: String? = null) {
        val url = (overrideUrl ?: _uiState.value.nasUrlInput).trim()
        if (overrideUrl != null) _uiState.update { it.copy(nasUrlInput = url) }
        if (url.isBlank()) { banner("Enter a NAS IP or URL (e.g. http://192.168.1.50:8096)"); return }
        val s = _uiState.value
        runAsync("nas", { copy(nasTracksState = it) }, "Unable to connect to Home NAS.", { "Loaded ${it.size} files from Home NAS" }) {
            repository.browseHomeNas(url, s.nasKind, s.nasUserInput, s.nasPassInput)
        }
    }

    fun updateStremioUrl(v: String) = _uiState.update { it.copy(stremioUrlInput = v) }

    fun loadStremioAddon(overrideUrl: String? = null) {
        val url = (overrideUrl ?: _uiState.value.stremioUrlInput).trim()
        if (overrideUrl != null) _uiState.update { it.copy(stremioUrlInput = url) }
        if (!url.startsWith("http://") && !url.startsWith("https://")) { banner("Enter a valid open Stremio add-on manifest.json URL."); return }
        _uiState.update { it.copy(stremioItemsState = AsyncState.Loading) }
        launchKeyed("stremio") {
            try {
                val (manifest, items) = repository.loadStremioAddon(url)
                _uiState.update { it.copy(stremioManifest = manifest, stremioItemsState = AsyncState.Success(items)) }
                announce("Loaded ${items.size} items from ${manifest.name}")
            } catch (e: Exception) {
                _uiState.update { it.copy(stremioItemsState = AsyncState.Error(e.localizedMessage ?: "Failed to load Stremio add-on.")) }
            }
        }
    }

    fun playStremioItem(item: StremioCatalogItem) = viewModelScope.launch {
        _uiState.update { it.copy(resolvingStremioId = item.id) }
        try {
            val streams = repository.resolveStremioStreams(item)
            if (streams.isEmpty()) banner("No direct HTTP/HLS stream exposed for ${item.name}.")
            else { playTracks(streams, 0); _uiState.update { it.copy(isPlayerExpanded = true) } }
        } catch (e: Exception) { banner(e.localizedMessage ?: "Could not resolve Stremio stream.") }
        finally { _uiState.update { it.copy(resolvingStremioId = null) } }
    }

    fun openLocalVideoAndPlay(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val track = repository.buildLocalMediaTrack(getApplication(), uri).copy(isVideo = true)
            playTracks(listOf(track), 0)
            _uiState.update { it.copy(isPlayerExpanded = true) }
        }
    }

    // PotPlayer Video & Persian SoftSub Controls
    fun attachVideoSurface(surfaceView: SurfaceView?) = playerController.attachVideoSurface(surfaceView)
    fun toggleVideoModePreferred() = playerController.toggleVideoModePreferred()
    fun cycleVideoAspectMode() { playerController.cycleVideoAspectMode(); announce("Video aspect ${playbackState.value.videoAspectMode.label}") }
    fun importSubtitleFile(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            runCatching { repository.readTextFromUri(getApplication(), uri) }.onSuccess { (name, text) ->
                playerController.loadSubtitleText(text, name)
                banner("Loaded SoftSub: $name (${playbackState.value.subtitleCues.size} cues)", true)
            }.onFailure { banner("Could not read subtitle file.") }
        }
    }
    fun togglePersianSubtitleNormalizer() { playerController.togglePersianSubtitleNormalizer(); banner("Persian RTL & ZWNJ SoftSub normalizer toggled.", true) }
    fun shiftSubtitleDelay(deltaMs: Long) { playerController.shiftSubtitleDelay(deltaMs); announce("Subtitle sync ${playbackState.value.subtitleDelayMs} ms") }
    fun cycleSubtitleScale() = playerController.cycleSubtitleScale()
    fun clearSubtitles() = playerController.clearSubtitles()
    fun exportNormalizedAssText(): String? = playerController.exportNormalizedAssText()

    // PeerTube & M3U
    fun updatePeerTubeQuery(q: String) = _uiState.update { it.copy(peerTubeQuery = q) }
    fun searchPeerTube(overrideQuery: String? = null) {
        val q = (overrideQuery ?: _uiState.value.peerTubeQuery).trim()
        if (overrideQuery != null) _uiState.update { it.copy(peerTubeQuery = q) }
        runAsync("pt", { copy(peerTubeState = it) }, "Unable to query PeerTube.", { "Found ${it.size} PeerTube tracks" }) { repository.searchPeerTubeMusic(q) }
    }

    fun playPeerTubeItem(item: PeerTubeItem) = viewModelScope.launch {
        _uiState.update { it.copy(resolvingPeerTubeId = item.uuid) }
        try { playTracks(listOf(repository.resolvePeerTubeTrack(item)), 0); _uiState.update { it.copy(isPlayerExpanded = true) } }
        catch (e: Exception) { banner(e.localizedMessage ?: "Could not resolve PeerTube stream.") }
        finally { _uiState.update { it.copy(resolvingPeerTubeId = null) } }
    }

    fun savePeerTubeItem(item: PeerTubeItem) = viewModelScope.launch {
        _uiState.update { it.copy(resolvingPeerTubeId = item.uuid) }
        try {
            val track = repository.resolvePeerTubeTrack(item)
            toggleBookmark(track)
        } catch (e: Exception) {
            banner(e.localizedMessage ?: "Could not save PeerTube video.")
        } finally {
            _uiState.update { it.copy(resolvingPeerTubeId = null) }
        }
    }

    fun updateM3uUrlInput(url: String) = _uiState.update { it.copy(m3uUrlInput = url) }
    fun importM3uFromUrl() {
        val url = _uiState.value.m3uUrlInput.trim(); if (url.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingM3u = true) }
            runCatching { repository.importM3uFromUrl(url) }.onSuccess { tracks ->
                _uiState.update { it.copy(m3uTracks = tracks, isLoadingM3u = false, statusBannerMessage = "Loaded ${tracks.size} streams from M3U.") }
                announce("Loaded ${tracks.size} tracks from M3U")
            }.onFailure { e -> _uiState.update { it.copy(isLoadingM3u = false, statusBannerMessage = e.localizedMessage ?: "Failed to parse M3U URL.") } }
        }
    }

    fun importM3uFromLocalFile(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingM3u = true) }
            runCatching { repository.importM3uFromLocalUri(getApplication(), uri) }.onSuccess { tracks ->
                _uiState.update { it.copy(m3uTracks = tracks, isLoadingM3u = false, statusBannerMessage = "Imported ${tracks.size} streams from local M3U.") }
                announce("Imported ${tracks.size} streams from local M3U")
            }.onFailure { _uiState.update { it.copy(isLoadingM3u = false, statusBannerMessage = "Could not read local M3U file.") } }
        }
    }

    // FM Tuner & Radio Browser (Samsung Radio Compatible)
    fun updateRadioSearchQuery(q: String) = _uiState.update { it.copy(radioSearchQuery = q) }
    fun updateDirectStreamUrl(url: String) = _uiState.update { it.copy(directStreamUrlInput = url) }
    fun selectRadioTag(tag: String?) { _uiState.update { it.copy(selectedRadioTag = tag) }; loadRadioStations() }
    fun loadRadioStations() {
        val q = _uiState.value.radioSearchQuery; val tag = _uiState.value.selectedRadioTag
        runAsync("radio", { copy(radioStationsState = it) }, "Unable to reach Radio Browser.", { "Found ${it.size} live radio stations" }) { repository.loadRadioStations(q, tag) }
    }

    fun playDirectStreamUrl() {
        val raw = _uiState.value.directStreamUrlInput.trim()
        if (!raw.startsWith("http://") && !raw.startsWith("https://")) { banner("Enter a valid http:// or https:// stream URL."); return }
        if (raw.endsWith(".m3u", true)) { _uiState.update { it.copy(m3uUrlInput = raw) }; importM3uFromUrl(); return }
        val host = runCatching { Uri.parse(raw).host }.getOrNull() ?: "Direct Stream"
        val ext = raw.substringBefore('?').substringAfterLast('.', "STREAM").uppercase().take(6)
        playTracks(listOf(PlayableTrack("stream:${raw.hashCode()}", raw.substringAfterLast('/').substringBefore('?').ifBlank { host }, host, "Direct Network Stream", null, raw, null, ext, isLiveStream = true, isVideo = ext in listOf("MP4", "MKV", "WEBM", "M3U8", "TS"))), 0)
        _uiState.update { it.copy(isPlayerExpanded = true) }
    }

    fun setFmFrequency(f: Float) = _uiState.update { it.copy(fmFrequencyMhz = (round(f * 10f) / 10f).coerceIn(87.5f, 108.0f)) }
    fun stepFmFrequency(delta: Float) { setFmFrequency(_uiState.value.fmFrequencyMhz + delta); announce("FM dial ${String.format(Locale.US, "%.1f", _uiState.value.fmFrequencyMhz)} MHz") }
    fun seekNextFmStation() = seekFmStation(1)
    fun seekPrevFmStation() = seekFmStation(-1)
    private fun seekFmStation(dir: Int) {
        val list = (_uiState.value.radioStationsState as? AsyncState.Success)?.data.orEmpty()
        if (list.isEmpty()) { autoScanFmBand(); return }
        val idx = list.indexOfFirst { "radio:${it.stationUuid}" == playbackState.value.currentTrack?.id }
        tuneRadioStationOnDial(list, if (idx < 0) 0 else (idx + dir + list.size) % list.size)
    }

    fun autoScanFmBand() = viewModelScope.launch {
        _uiState.update { it.copy(isFmScanning = true) }; announce("Auto-scanning FM and live radio bands")
        runCatching { repository.loadRadioStations(_uiState.value.radioSearchQuery, _uiState.value.selectedRadioTag ?: "fm") }.onSuccess { stations ->
            _uiState.update { it.copy(isFmScanning = false, radioStationsState = AsyncState.Success(stations)) }
            if (stations.isNotEmpty()) tuneRadioStationOnDial(stations, 0)
        }.onFailure { e -> _uiState.update { it.copy(isFmScanning = false, statusBannerMessage = e.localizedMessage ?: "Auto-scan failed.") } }
    }

    fun tuneRadioStationOnDial(stations: List<RadioStation>, index: Int) {
        val st = stations.getOrNull(index) ?: return
        val freq = (round((Regex("""\b(8[7-9]|9\d|10[0-8])\.\d\b""").find(st.name)?.value?.toFloatOrNull() ?: (87.9f + ((st.stationUuid.hashCode().and(0x7fffffff) % 196) * 0.1f))) * 10f) / 10f).coerceIn(87.5f, 108.0f)
        val sub = listOfNotNull(st.country?.takeIf(String::isNotBlank), if (st.bitrate > 0) "${st.codec.uppercase()} · ${st.bitrate} kbps" else st.codec.uppercase()).joinToString(" · ")
        _uiState.update { it.copy(fmFrequencyMhz = freq, fmTunedStationName = st.name, fmTunedStationSubtitle = sub) }
        playTracks(stations.map { it.toPlayableTrack() }, index)
        announce("Tuned to ${String.format(Locale.US, "%.1f", freq)} FM, ${st.name}")
    }

    fun pinCurrentToFmSlot(slot: Int) {
        val cur = playbackState.value.currentTrack ?: run { banner("Play a radio station first to save to P$slot."); return }
        val p = FmPresetSlot(slot, _uiState.value.fmFrequencyMhz, _uiState.value.fmTunedStationName.ifBlank { cur.title }, cur.streamUrl, cur.artist, cur.format, cur.coverArtUrl)
        viewModelScope.launch { repository.saveFmPreset(p); banner("Saved ${p.stationName} to FM Preset P$slot", true) }
    }

    fun selectFmPreset(p: FmPresetSlot) {
        _uiState.update { it.copy(fmFrequencyMhz = p.frequencyMhz, fmTunedStationName = p.stationName, fmTunedStationSubtitle = "${p.country} · ${p.codec}") }
        playTracks(listOf(p.toPlayableTrack()), 0); announce("Preset ${p.slot}, ${p.stationName}")
    }

    fun clearFmPresetSlot(slot: Int) = viewModelScope.launch { repository.removeFmPreset(slot); banner("Cleared FM Preset P$slot") }
    fun toggleRadioSpeakerOutput() { val u = hardwareRadioBridge.toggleSpeakerOutput(); _uiState.update { it.copy(radioHardwareStatus = u, statusBannerMessage = "Audio routed to: ${u.activeAudioOutputLabel}") }; announce("Audio output set to ${u.activeAudioOutputLabel}") }
    fun launchSamsungFmChip() { if (!hardwareRadioBridge.launchSamsungFmChipApp()) banner("Hardware Samsung FM app not installed; using med34 live tuner.") }

    // Podcasts & Satellites
    fun updatePodcastQuery(q: String) = _uiState.update { it.copy(podcastSearchQuery = q) }
    fun updateCustomRssInput(u: String) = _uiState.update { it.copy(customRssInput = u) }
    fun searchPodcasts(overrideQuery: String? = null) {
        val q = (overrideQuery ?: _uiState.value.podcastSearchQuery).trim()
        if (overrideQuery != null) _uiState.update { it.copy(podcastSearchQuery = q) }
        _uiState.update { it.copy(selectedPodcast = null) }
        runAsync("pod", { copy(podcastsState = it) }, "Unable to search podcasts.", { "Found ${it.size} podcasts" }) { repository.searchPodcasts(q) }
    }

    fun openPodcast(show: PodcastShow) {
        _uiState.update { it.copy(selectedPodcast = show, podcastEpisodesState = AsyncState.Loading) }
        launchKeyed("pod_ep") {
            try {
                val (title, eps) = repository.fetchPodcastEpisodes(show.feedUrl, show.title, show.artworkUrl)
                val updated = show.copy(title = title.ifBlank { show.title })
                _uiState.update { it.copy(selectedPodcast = updated, podcastEpisodesState = AsyncState.Success(eps)) }
                announce("Loaded ${eps.size} episodes of ${updated.title}")
            } catch (e: Exception) { _uiState.update { it.copy(podcastEpisodesState = AsyncState.Error(e.localizedMessage ?: "Failed to parse RSS feed.")) } }
        }
    }

    fun loadCustomPodcastRss() {
        val url = _uiState.value.customRssInput.trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) { banner("Enter a valid http:// or https:// RSS feed URL."); return }
        openPodcast(PodcastShow("rss_${url.hashCode()}", url.substringAfter("://").substringBefore('/'), "Custom RSS Feed", null, url, "RSS", 0))
    }

    fun closePodcast() { jobs["pod_ep"]?.cancel(); _uiState.update { it.copy(selectedPodcast = null, podcastEpisodesState = AsyncState.Idle) } }
    fun togglePodcastSubscription(show: PodcastShow) = viewModelScope.launch { repository.togglePodcastSubscription(show); announce("Updated subscription for ${show.title}") }

    fun selectSatelliteGroup(g: SatelliteGroup) { _uiState.update { it.copy(selectedSatelliteGroup = g) }; loadSatellites() }
    fun updateSatelliteFilter(q: String) = _uiState.update { it.copy(satelliteFilterQuery = q) }
    fun loadSatellites() {
        val g = _uiState.value.selectedSatelliteGroup
        runAsync("sat", { copy(satellitesState = it) }, "Unable to fetch CelesTrak orbital catalog.", { "Tracked ${it.size} ${g.label} satellites" }) { repository.fetchSatellites(g) }
    }

    // JamSync Multi-Phone Wi-Fi Sync
    fun startHostSync() {
        syncEngine.startHost("med34-${soundSpaceProfile.value.displayName.replace(" ", "-").take(16)}")
        launchKeyed("heartbeat") { while (isActive && syncState.value.role == SyncRole.HOST) { broadcastCurrentHostState(); delay(2500L) } }
        announce("Started multi-phone JamSync host room")
    }

    fun joinHostSync(addressInput: String) {
        val ip = addressInput.substringBefore(':').trim(); val port = addressInput.substringAfter(':', "").trim().toIntOrNull()
        if (ip.isBlank() || port == null || port !in 1..65535) { banner("Enter Host IP:Port (e.g. 192.168.1.25:48321)"); return }
        jobs["heartbeat"]?.cancel(); syncEngine.joinHost(ip, port); announce("Joining sync host $ip")
    }

    fun joinDiscoveredHost(ip: String, port: Int, name: String) { jobs["heartbeat"]?.cancel(); syncEngine.joinHost(ip, port, name); announce("Connected to $name") }
    fun scanNearbySyncHosts() { syncEngine.startDiscovery(); announce("Scanning Wi-Fi for nearby med34 phones") }
    fun stopMultiPhoneSync() { jobs["heartbeat"]?.cancel(); syncEngine.stopSync(); announce("Stopped multi-phone sync") }

    private fun broadcastCurrentHostState() {
        if (syncState.value.role != SyncRole.HOST) return
        val pb = playbackState.value
        syncEngine.broadcastHostFrame(pb.currentTrack, pb.isPlaying, pb.positionMs, pb.playbackSpeed)
    }

    private fun applyGuestSyncFrame(frame: SyncFrame) {
        val pb = playbackState.value
        val targetPos = if (frame.isPlaying && !frame.isLiveStream) frame.positionMs + (System.currentTimeMillis() - frame.sentEpochMs).coerceIn(0L, 4000L) else frame.positionMs
        if (pb.currentTrack?.streamUrl != frame.streamUrl) {
            playerController.playQueue(listOf(PlayableTrack(frame.trackId, frame.title, frame.artist, frame.album, null, frame.streamUrl, frame.coverArtUrl, frame.format, isLiveStream = frame.isLiveStream)), 0)
            if (!frame.isLiveStream && targetPos > 0L) playerController.seekTo(targetPos)
            if (!frame.isPlaying) playerController.togglePlayPause()
        } else {
            if (!frame.isLiveStream && abs(pb.positionMs - targetPos) > 650L) playerController.seekTo(targetPos)
            if (pb.isPlaying != frame.isPlaying) playerController.togglePlayPause()
        }
        if (abs(pb.playbackSpeed - frame.playbackSpeed) > 0.02f) playerController.setPlaybackSpeed(frame.playbackSpeed)
    }

    // SoundSpace Profile
    fun updateSoundSpaceProfile(n: String, h: String, b: String, m: String) = viewModelScope.launch { repository.updateProfile(n, h, b, m); banner("Updated SoundSpace profile!") }
    fun setCurrentTrackAsAnthem() {
        val cur = playbackState.value.currentTrack ?: run { banner("Play a track first to set it as your Profile Anthem."); return }
        viewModelScope.launch { repository.setProfileAnthem(cur); banner("Set \"${cur.title}\" as your SoundSpace Anthem!", true) }
    }

    fun playProfileAnthem() {
        val p = soundSpaceProfile.value; if (p.anthemStreamUrl.isBlank()) return
        playTracks(listOf(PlayableTrack("anthem:${p.anthemStreamUrl.hashCode()}", p.anthemTitle.ifBlank { "Profile Anthem" }, p.anthemArtist.ifBlank { p.displayName }, "${p.displayName}'s SoundSpace", null, p.anthemStreamUrl, p.anthemCoverUrl.takeIf(String::isNotBlank), "ANTHEM")), 0)
    }

    fun buildShareableProfileText(): String {
        val p = soundSpaceProfile.value
        val top8 = (bookmarkedTracks.value + recentHistory.value).distinctBy { it.id }.take(8)
        val json = JSONObject().put("app", "med34 SoundSpace").put("name", p.displayName).put("handle", p.handle).put("mood", p.moodVibe).put("bio", p.bio).put("anthemTitle", p.anthemTitle).put("anthemArtist", p.anthemArtist).put("anthemUrl", p.anthemStreamUrl).toString()
        return buildString {
            appendLine("${p.displayName} (${p.handle}) — med34 SoundSpace")
            appendLine("Vibe: ${p.moodVibe} | ${p.bio}")
            if (p.anthemTitle.isNotBlank()) appendLine("Profile Anthem: ${p.anthemTitle} — ${p.anthemArtist}")
            top8.forEachIndexed { idx, t -> appendLine("  ${idx + 1}. ${t.title} — ${t.artist}") }
            appendLine("\nECHOPULSE_PROFILE_JSON:$json")
        }
    }

    fun importFriendProfileCard(raw: String) {
        val s = raw.indexOf('{'); val e = raw.lastIndexOf('}')
        if (s < 0 || e <= s) { banner("Paste a valid med34 SoundSpace profile card."); return }
        runCatching {
            val o = JSONObject(raw.substring(s, e + 1))
            val name = o.optString("name", "Friend"); val url = o.optString("anthemUrl", "")
            if (url.startsWith("http://") || url.startsWith("https://")) {
                val track = PlayableTrack("friend_anthem:${url.hashCode()}", o.optString("anthemTitle").ifBlank { "$name's Anthem" }, o.optString("anthemArtist", name), "$name's SoundSpace", null, url, null, "SOUNDSPACE")
                playTracks(listOf(track), 0); banner("Playing $name's Anthem: ${track.title}")
            } else banner("Imported $name's SoundSpace profile card!")
        }.onFailure { banner("Could not read that profile card.") }
    }

    // MusicBrainz Catalog, Local Vault, Playlists, Offline, Bookmarks, Lyrics & Player Controls
    fun updateCatalogQuery(q: String) = _uiState.update { it.copy(catalogSearchQuery = q) }
    fun searchCatalog(overrideQuery: String? = null) {
        val q = (overrideQuery ?: _uiState.value.catalogSearchQuery).trim()
        if (overrideQuery != null) _uiState.update { it.copy(catalogSearchQuery = q) }
        if (q.isEmpty()) return
        runAsync("mb", { copy(catalogState = it) }, "Unable to query MusicBrainz catalog.", { "Found ${it.size} MusicBrainz recordings" }) { repository.searchCatalogRecordings(q) }
    }

    fun crossReferenceInArchive(rec: CatalogRecording) {
        _uiState.update { it.copy(selectedDestination = AppDestination.ARCHIVE, selectedExploreTab = ExploreTab.ARCHIVE, selectedCollection = ArchiveCollection.ALL, archiveSearchQuery = "${rec.artist} ${rec.title}".trim(), selectedRelease = null, releaseDetailState = AsyncState.Idle) }
        loadArchiveReleases()
    }

    fun importLocalAudio(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val c = repository.importLocalAudioFiles(getApplication(), uris)
            if (c > 0) { _uiState.update { it.copy(selectedVaultTab = VaultTab.LOCAL) }; banner("Added $c local media file(s) to Vault.", true) }
        }
    }

    fun importLocalFolder(treeUri: Uri?) {
        if (treeUri == null) return
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningFolder = true) }
            val c = repository.importLocalFolderTree(getApplication(), treeUri)
            _uiState.update { it.copy(isScanningFolder = false, selectedVaultTab = VaultTab.LOCAL) }
            banner(if (c > 0) "Scanned folder and imported $c media files." else "No supported media files found.", true)
        }
    }

    fun removeLocalTrack(id: String) = viewModelScope.launch { repository.removeLocalTrack(id) }

    fun downloadTrackOffline(track: PlayableTrack) {
        if (track.isLocal || track.isLiveStream || _uiState.value.downloadingTrackProgress.containsKey(track.id)) return
        viewModelScope.launch {
            _uiState.update { it.copy(downloadingTrackProgress = it.downloadingTrackProgress + (track.id to 0.01f)) }
            runCatching {
                repository.downloadTrackOffline(getApplication(), track) { p -> _uiState.update { s -> s.copy(downloadingTrackProgress = s.downloadingTrackProgress + (track.id to p)) } }
            }.onSuccess {
                _uiState.update { s -> s.copy(downloadingTrackProgress = s.downloadingTrackProgress - track.id) }
                banner("Saved \"${track.title}\" for offline playback.", true)
            }.onFailure { e ->
                _uiState.update { s -> s.copy(downloadingTrackProgress = s.downloadingTrackProgress - track.id, statusBannerMessage = e.localizedMessage ?: "Offline download failed.") }
            }
        }
    }

    fun deleteOfflineTrack(t: PlayableTrack) = viewModelScope.launch { repository.deleteOfflineTrack(t); banner("Removed offline cache for ${t.title}.") }
    fun createPlaylist(name: String) { val c = name.trim(); if (c.isNotEmpty()) viewModelScope.launch { repository.createPlaylist(c); banner("Created playlist \"$c\".", true) } }
    fun deletePlaylist(p: UserPlaylist) = viewModelScope.launch { repository.deletePlaylist(p.id); if (_uiState.value.selectedPlaylist?.id == p.id) _uiState.update { it.copy(selectedPlaylist = null) }; banner("Deleted playlist \"${p.name}\".") }
    fun openPlaylist(p: UserPlaylist) { _uiState.update { it.copy(selectedPlaylist = p) }; launchKeyed("pl") { repository.observePlaylistTracks(p.id).collect { _selectedPlaylistTracks.value = it } } }
    fun closePlaylist() { jobs["pl"]?.cancel(); _uiState.update { it.copy(selectedPlaylist = null) } }
    fun openPlaylistPicker(t: PlayableTrack) = _uiState.update { it.copy(playlistPickerTrack = t) }
    fun dismissPlaylistPicker() = _uiState.update { it.copy(playlistPickerTrack = null) }
    fun addTrackToPlaylist(p: UserPlaylist, t: PlayableTrack) = viewModelScope.launch { repository.addTrackToPlaylist(p.id, t); _uiState.update { it.copy(playlistPickerTrack = null) }; banner("Added \"${t.title}\" to ${p.name}.", true) }
    fun removeTrackFromSelectedPlaylist(trackId: String) { _uiState.value.selectedPlaylist?.id?.let { id -> viewModelScope.launch { repository.removeTrackFromPlaylist(id, trackId) } } }
    fun toggleBookmark(t: PlayableTrack) { val saved = bookmarkedIds.value.contains(t.id); viewModelScope.launch { repository.toggleBookmark(t, saved); announce(if (saved) "Removed ${t.title} from bookmarks" else "Bookmarked ${t.title}") } }
    fun clearHistory() = viewModelScope.launch { repository.clearHistory() }
    fun togglePreferLossless() { val next = !preferLossless.value; viewModelScope.launch { repository.setPreferLossless(next); _uiState.value.selectedRelease?.let(::openRelease); announce(if (next) "Lossless FLAC preferred" else "Fast stream preferred") } }
    fun toggleTheme() = viewModelScope.launch { repository.setDarkTheme(!isDarkTheme.value) }
    fun toggleVisualizerMode() = _uiState.update { it.copy(visualizerMode = if (it.visualizerMode == VisualizerMode.SPECTRUM_WAVE) VisualizerMode.TAPE_REELS else VisualizerMode.SPECTRUM_WAVE) }
    fun clearStatusBanner() = _uiState.update { it.copy(statusBannerMessage = null) }

    private fun loadLyricsForTrack(track: PlayableTrack) {
        if (track.isLiveStream) { _uiState.update { it.copy(lyricsState = AsyncState.Success(null)) }; return }
        _uiState.update { it.copy(lyricsState = AsyncState.Loading) }
        launchKeyed("lrc") {
            _uiState.update { it.copy(lyricsState = AsyncState.Success(runCatching { repository.fetchLyrics(track) }.getOrNull())) }
        }
    }

    fun retryLyrics() = playbackState.value.currentTrack?.let(::loadLyricsForTrack)
    fun playTracks(tracks: List<PlayableTrack>, startIndex: Int = 0) = viewModelScope.launch { playerController.playQueue(tracks.map { repository.resolveOfflineOverride(it) }, startIndex) }
    fun playNextInQueue(t: PlayableTrack) = viewModelScope.launch { playerController.playNext(repository.resolveOfflineOverride(t)); banner("Playing \"${t.title}\" next.") }
    fun addToQueue(t: PlayableTrack) = viewModelScope.launch { playerController.addToQueue(repository.resolveOfflineOverride(t)); banner("Added \"${t.title}\" to queue.") }
    fun removeFromQueue(i: Int) = playerController.removeFromQueue(i)
    fun moveQueueItem(f: Int, t: Int) = playerController.moveQueueItem(f, t)
    fun selectQueueIndex(i: Int) = playerController.selectQueueIndex(i)
    fun togglePlayPause() { playerController.togglePlayPause(); broadcastCurrentHostState() }
    fun seekTo(ms: Long) { playerController.seekTo(ms); broadcastCurrentHostState() }
    fun seekBackward5s() { playerController.seekByDelta(-5_000L); broadcastCurrentHostState() }
    fun seekForward5s() { playerController.seekByDelta(5_000L); broadcastCurrentHostState() }
    fun seekBackward15s() { playerController.seekByDelta(-15_000L); broadcastCurrentHostState(); announce("Rewound 15 seconds") }
    fun seekForward15s() { playerController.seekByDelta(15_000L); broadcastCurrentHostState(); announce("Skipped forward 15 seconds") }
    fun skipNext() = playerController.skipNext()
    fun skipPrevious() = playerController.skipPrevious()
    fun toggleShuffle() = playerController.toggleShuffle()
    fun cycleRepeatMode() = playerController.cycleRepeatMode()
    fun setPlaybackSpeed(s: Float) { playerController.setPlaybackSpeed(s); broadcastCurrentHostState() }
    fun setPlaybackPitch(p: Float) = playerController.setPlaybackPitch(p)
    fun setSkipSilence(e: Boolean) = playerController.setSkipSilence(e)
    fun setLoopPointA() { playerController.setLoopPointA(); announce("Loop point A set") }
    fun setLoopPointB() { playerController.setLoopPointB(); announce("Loop point B active") }
    fun clearAbLoop() { playerController.clearAbLoop(); announce("A to B loop cleared") }
    fun setSleepTimerMinutes(m: Int) { playerController.setSleepTimerMinutes(m); announce(if (m > 0) "Sleep timer set for $m minutes" else "Sleep timer off") }
    fun setSleepTimerEndOfTrack() { playerController.setSleepTimerEndOfTrack(); announce("Sleep timer at end of track") }
    fun cancelSleepTimer() { playerController.cancelSleepTimer(); announce("Sleep timer cancelled") }
    fun setDspEnabled(e: Boolean) = playerController.setDspEnabled(e)
    fun applyEqPreset(p: EqPreset) { playerController.applyEqPreset(p); announce("EQ preset ${p.label}") }
    fun setEqBandGain(i: Int, g: Float) = playerController.setEqBandGain(i, g)
    fun setBassBoost(s: Float) = playerController.setBassBoost(s)
    fun setLoudnessGain(g: Float) = playerController.setLoudnessGain(g)
    fun dismissPlayerError() = playerController.dismissError()
    fun setPlayerExpanded(expanded: Boolean) = _uiState.update { it.copy(isPlayerExpanded = expanded) }

    override fun onCleared() {
        super.onCleared()
        stopNasDiscovery?.invoke()
        jobs.values.forEach { it.cancel() }
        syncEngine.release()
        playerController.release()
    }
}
