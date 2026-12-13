package com.example.ui.effect

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Immutable
import com.example.data.model.PlayableTrack
import com.example.data.network.EntertainmentHubEngine
import com.example.data.network.EpubChapter
import com.example.data.network.IptvFeedPreset
import com.example.data.network.NetworkModule
import com.example.data.network.ReadableItem
import com.example.data.network.TvShowCategory
import com.example.data.network.TvShowItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

enum class TvDeckMode { LIVE_TV, TV_SHOWS }

@Immutable
data class EntertainmentHubModel(
    val tvDeckMode: TvDeckMode = TvDeckMode.TV_SHOWS,
    val selectedIptv: IptvFeedPreset = EntertainmentHubEngine.IPTV_ORG_PRESETS.first(),
    val iptvChannels: List<PlayableTrack> = emptyList(),
    val iptvLoading: Boolean = false,
    val iptvError: String? = null,
    val selectedTvShowCategory: TvShowCategory = EntertainmentHubEngine.TV_SHOW_CATEGORIES.first(),
    val tvShowQuery: String = "",
    val tvShows: List<TvShowItem> = emptyList(),
    val tvShowsLoading: Boolean = false,
    val tvShowsError: String? = null,
    val resolvingTvShowId: String? = null,
    val readableSource: String = "GUTEN",
    val readableQuery: String = "",
    val readables: List<ReadableItem> = emptyList(),
    val readablesLoading: Boolean = false,
    val readablesError: String? = null,
    val readerLoading: Boolean = false,
    val readerError: String? = null,
    val readerTitle: String? = null,
    val readerChapters: List<EpubChapter> = emptyList(),
    val readerChapterIdx: Int = 0,
    val readerFontSize: Int = 16,
    val pdfUri: Uri? = null,
    val pdfTitle: String? = null,
    val pdfPageIdx: Int = 0,
    val pdfPageCount: Int = 0,
    val pdfBitmap: Bitmap? = null,
)

sealed interface EntertainmentHubMsg {
    data class SelectTvDeckMode(val mode: TvDeckMode) : EntertainmentHubMsg
    data class LoadIptv(val preset: IptvFeedPreset) : EntertainmentHubMsg
    data object EnsureIptvLoaded : EntertainmentHubMsg
    data class SelectTvShowCategory(val category: TvShowCategory) : EntertainmentHubMsg
    data class UpdateTvShowQuery(val query: String) : EntertainmentHubMsg
    data object SearchTvShows : EntertainmentHubMsg
    data object EnsureTvShowsLoaded : EntertainmentHubMsg
    data class ResolveAndPlayTvShow(val show: TvShowItem, val onResolved: (PlayableTrack) -> Unit) : EntertainmentHubMsg
    data class SelectReadableSource(val source: String, val langCode: String) : EntertainmentHubMsg
    data class UpdateReadableQuery(val query: String) : EntertainmentHubMsg
    data class SearchReadables(val langCode: String) : EntertainmentHubMsg
    data class EnsureReadablesLoaded(val langCode: String) : EntertainmentHubMsg
    data class OpenReadableItem(val item: ReadableItem) : EntertainmentHubMsg
    data class OpenPdfUri(val uri: Uri) : EntertainmentHubMsg
    data class RenderPdfPage(val pageIndex: Int) : EntertainmentHubMsg
    data class OpenEpubUri(val uri: Uri) : EntertainmentHubMsg
    data object CycleFontSize : EntertainmentHubMsg
    data class SelectReaderChapter(val index: Int) : EntertainmentHubMsg
    data object CloseReader : EntertainmentHubMsg
}

/**
 * Isolated Effect UI store for Live TV, On-Demand TV Stream Shows, Books (PDF/EPUB/Gutenberg/Wiki),
 * and Arcade state. Survives tab switches with 0ms re-open via EffectQueryCache and keeps
 * recompositions strictly scoped to the Entertainment Hub subtree.
 */
class EntertainmentHubStore(
    private val appContext: Context,
    scope: CoroutineScope,
) : EffectStore<EntertainmentHubModel, EntertainmentHubMsg>(EntertainmentHubModel(), scope) {

    private var iptvJob: Job? = null
    private var tvShowsJob: Job? = null
    private var readablesJob: Job? = null
    private var readerJob: Job? = null

    override fun onMessage(msg: EntertainmentHubMsg) {
        when (msg) {
            is EntertainmentHubMsg.SelectTvDeckMode -> {
                updateModel { it.copy(tvDeckMode = msg.mode) }
                if (msg.mode == TvDeckMode.TV_SHOWS) {
                    val cur = model.value
                    if (cur.tvShows.isEmpty() && !cur.tvShowsLoading) {
                        searchTvShows(cur.selectedTvShowCategory, cur.tvShowQuery)
                    }
                } else {
                    val cur = model.value
                    if (cur.iptvChannels.isEmpty() && !cur.iptvLoading) {
                        loadIptv(cur.selectedIptv)
                    }
                }
            }
            is EntertainmentHubMsg.EnsureIptvLoaded -> {
                val cur = model.value
                if (cur.iptvChannels.isEmpty() && !cur.iptvLoading) loadIptv(cur.selectedIptv)
            }
            is EntertainmentHubMsg.LoadIptv -> loadIptv(msg.preset)
            is EntertainmentHubMsg.SelectTvShowCategory -> {
                updateModel { it.copy(selectedTvShowCategory = msg.category) }
                searchTvShows(msg.category, model.value.tvShowQuery)
            }
            is EntertainmentHubMsg.UpdateTvShowQuery -> updateModel { it.copy(tvShowQuery = msg.query) }
            is EntertainmentHubMsg.SearchTvShows -> {
                val cur = model.value
                searchTvShows(cur.selectedTvShowCategory, cur.tvShowQuery)
            }
            is EntertainmentHubMsg.EnsureTvShowsLoaded -> {
                val cur = model.value
                if (cur.tvShows.isEmpty() && !cur.tvShowsLoading) {
                    searchTvShows(cur.selectedTvShowCategory, cur.tvShowQuery)
                }
            }
            is EntertainmentHubMsg.ResolveAndPlayTvShow -> {
                updateModel { it.copy(resolvingTvShowId = msg.show.identifier, tvShowsError = null) }
                runEffect {
                    runCatching {
                        EntertainmentHubEngine.resolveOpenTvShowStream(NetworkModule.downloadClient, msg.show)
                    }.onSuccess { track ->
                        updateModel { it.copy(resolvingTvShowId = null) }
                        msg.onResolved(track)
                    }.onFailure { err ->
                        updateModel {
                            it.copy(
                                resolvingTvShowId = null,
                                tvShowsError = err.localizedMessage ?: "Unable to resolve TV stream for ${msg.show.title}"
                            )
                        }
                    }
                }
            }
            is EntertainmentHubMsg.SelectReadableSource -> {
                updateModel { it.copy(readableSource = msg.source) }
                searchReadables(msg.source, model.value.readableQuery, msg.langCode)
            }
            is EntertainmentHubMsg.UpdateReadableQuery -> updateModel { it.copy(readableQuery = msg.query) }
            is EntertainmentHubMsg.SearchReadables -> {
                val cur = model.value
                searchReadables(cur.readableSource, cur.readableQuery, msg.langCode)
            }
            is EntertainmentHubMsg.EnsureReadablesLoaded -> {
                val cur = model.value
                if (cur.readables.isEmpty() && !cur.readablesLoading) {
                    searchReadables(cur.readableSource, cur.readableQuery, msg.langCode)
                }
            }
            is EntertainmentHubMsg.OpenReadableItem -> {
                readerJob?.cancel()
                updateModel { it.copy(readerLoading = true, readerError = null) }
                readerJob = scope.launch {
                    runCatching { EntertainmentHubEngine.fetchReadableChapters(NetworkModule.downloadClient, msg.item) }
                        .onSuccess { (t, chapters) ->
                            updateModel {
                                it.copy(
                                    readerLoading = false,
                                    readerError = null,
                                    readerTitle = t,
                                    readerChapters = chapters,
                                    readerChapterIdx = 0
                                )
                            }
                        }
                        .onFailure { err ->
                            updateModel {
                                it.copy(
                                    readerLoading = false,
                                    readerError = err.localizedMessage ?: "Unable to load full text for ${msg.item.title}"
                                )
                            }
                        }
                }
            }
            is EntertainmentHubMsg.OpenPdfUri -> {
                updateModel { it.copy(pdfUri = msg.uri, pdfPageIdx = 0, readerError = null) }
                runEffect {
                    runCatching { EntertainmentHubEngine.renderPdfPage(appContext, msg.uri, 0) }
                        .onSuccess { (name, count, bmp) ->
                            updateModel { it.copy(pdfTitle = name, pdfPageCount = count, pdfBitmap = bmp) }
                        }
                        .onFailure { err ->
                            updateModel { it.copy(readerError = err.localizedMessage ?: "Could not open PDF file") }
                        }
                }
            }
            is EntertainmentHubMsg.RenderPdfPage -> {
                val cur = model.value
                val uri = cur.pdfUri ?: return
                val clamped = msg.pageIndex.coerceIn(0, (cur.pdfPageCount - 1).coerceAtLeast(0))
                updateModel { it.copy(pdfPageIdx = clamped) }
                runEffect {
                    runCatching { EntertainmentHubEngine.renderPdfPage(appContext, uri, clamped) }
                        .onSuccess { (_, _, bmp) -> updateModel { it.copy(pdfBitmap = bmp) } }
                }
            }
            is EntertainmentHubMsg.OpenEpubUri -> {
                readerJob?.cancel()
                updateModel { it.copy(readerLoading = true, readerError = null) }
                readerJob = scope.launch {
                    runCatching { EntertainmentHubEngine.loadLocalEpub(appContext, msg.uri) }
                        .onSuccess { (name, chaps) ->
                            updateModel {
                                it.copy(
                                    readerLoading = false,
                                    readerTitle = name,
                                    readerChapters = chaps,
                                    readerChapterIdx = 0,
                                    readerError = if (chaps.isEmpty()) "No readable XHTML chapters found in this EPUB." else null
                                )
                            }
                        }
                        .onFailure { err ->
                            updateModel { it.copy(readerLoading = false, readerError = err.localizedMessage ?: "Could not open EPUB file") }
                        }
                }
            }
            is EntertainmentHubMsg.CycleFontSize -> updateModel {
                it.copy(readerFontSize = if (it.readerFontSize >= 22) 14 else it.readerFontSize + 2)
            }
            is EntertainmentHubMsg.SelectReaderChapter -> updateModel {
                it.copy(readerChapterIdx = msg.index.coerceIn(0, (it.readerChapters.size - 1).coerceAtLeast(0)))
            }
            is EntertainmentHubMsg.CloseReader -> updateModel {
                it.copy(readerChapters = emptyList(), readerTitle = null, readerChapterIdx = 0, readerError = null)
            }
        }
    }

    private fun loadIptv(preset: IptvFeedPreset) {
        iptvJob?.cancel()
        updateModel { it.copy(selectedIptv = preset, iptvLoading = true, iptvError = null) }
        iptvJob = scope.launch {
            runCatching { EntertainmentHubEngine.loadIptvOrgPlaylist(NetworkModule.downloadClient, preset) }
                .onSuccess { list -> updateModel { it.copy(iptvChannels = list, iptvLoading = false) } }
                .onFailure { err -> updateModel { it.copy(iptvError = err.localizedMessage ?: "Unable to load IPTV-Org feed", iptvLoading = false) } }
        }
    }

    private fun searchTvShows(category: TvShowCategory, query: String) {
        tvShowsJob?.cancel()
        updateModel { it.copy(tvShowsLoading = true, tvShowsError = null) }
        tvShowsJob = scope.launch {
            runCatching { EntertainmentHubEngine.searchOpenTvShows(NetworkModule.downloadClient, category, query) }
                .onSuccess { list -> updateModel { it.copy(tvShows = list, tvShowsLoading = false) } }
                .onFailure { err -> updateModel { it.copy(tvShowsError = err.localizedMessage ?: "Unable to load TV shows", tvShowsLoading = false) } }
        }
    }

    private fun searchReadables(source: String, query: String, langCode: String) {
        readablesJob?.cancel()
        updateModel { it.copy(readablesLoading = true, readablesError = null) }
        readablesJob = scope.launch {
            runCatching { EntertainmentHubEngine.searchReadables(NetworkModule.downloadClient, source, query, langCode) }
                .onSuccess { list -> updateModel { it.copy(readables = list, readablesLoading = false) } }
                .onFailure { err -> updateModel { it.copy(readablesError = err.localizedMessage ?: "Search failed", readablesLoading = false) } }
        }
    }
}
