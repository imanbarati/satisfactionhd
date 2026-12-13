package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppLanguage
import com.example.data.model.PlayableTrack
import com.example.data.network.EntertainmentHubEngine
import com.example.ui.components.ArchiveArtwork
import com.example.ui.components.LoadingPanel
import com.example.ui.components.MetadataPill
import com.example.ui.components.StudioSearchBar
import com.example.ui.components.formatCompactCount
import com.example.ui.effect.EffectPanel
import com.example.ui.effect.EffectSectionHeader
import com.example.ui.effect.EntertainmentHubModel
import com.example.ui.effect.EntertainmentHubMsg
import com.example.ui.effect.TvDeckMode
import java.util.Locale

enum class SuperAppSection(val label: String) {
    IPTV_ORG("TV & Shows"),
    READABLES("Books & PDF"),
    ARCADE("Games & Ports"),
}

private val READABLE_SOURCES = listOf(
    "GUTEN" to "Gutenberg Books",
    "WIKI" to "Open-Pedia",
    "IA_TEXTS" to "Archive Books",
    "OPENALEX" to "Open Science",
)

/**
 * True LazyListScope implementation driven by the Effect UI EntertainmentHubStore:
 * - TV Shows & Movies (direct MP4) + Live TV (IPTV-Org HLS)
 * - Full-Text Books (Gutenberg, Open-Pedia, Internet Archive Texts, OpenAlex, Local PDF & EPUB) with lazy TTS
 * - Built-In Playable Arcade Suite (Echo Simon, Pulse 2048, Neon Tic-Tac-Toe AI) + FOSS Game Ports
 */
@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.superAppHubContent(
    activeSection: SuperAppSection,
    hubModel: EntertainmentHubModel,
    onDispatch: (EntertainmentHubMsg) -> Unit,
    appLanguage: AppLanguage,
    currentTrackId: String?,
    isPlaying: Boolean,
    bookmarkedIds: Set<String>,
    onPlayTracks: (List<PlayableTrack>, Int) -> Unit,
    onExpandPlayer: () -> Unit,
    onToggleBookmark: (PlayableTrack) -> Unit,
) {
    when (activeSection) {
        SuperAppSection.IPTV_ORG -> {
            item(key = "tv_mode_header", contentType = "tv_header") {
                val context = LocalContext.current
                LaunchedEffect(hubModel.tvDeckMode) {
                    if (hubModel.tvDeckMode == TvDeckMode.TV_SHOWS) onDispatch(EntertainmentHubMsg.EnsureTvShowsLoaded)
                    else onDispatch(EntertainmentHubMsg.EnsureIptvLoaded)
                }

                EffectPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EffectSectionHeader(
                            title = if (hubModel.tvDeckMode == TvDeckMode.TV_SHOWS) "TV Stream Shows & Movies" else "Live TV · IPTV-Org",
                            subtitle = if (hubModel.tvDeckMode == TvDeckMode.TV_SHOWS)
                                "Full public-domain TV shows, cartoons, classic films & documentaries streamed directly in MP4."
                            else
                                "Global live public broadcast feeds from iptv-org across music, news, Farsi, Mandarin & world TV.",
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = {
                            val target = if (hubModel.tvDeckMode == TvDeckMode.TV_SHOWS) "https://archive.org/details/television" else "https://github.com/iptv-org/iptv"
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target))) }
                        }) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, "Open source catalog", modifier = Modifier.size(15.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = hubModel.tvDeckMode == TvDeckMode.TV_SHOWS,
                            onClick = { onDispatch(EntertainmentHubMsg.SelectTvDeckMode(TvDeckMode.TV_SHOWS)) },
                            leadingIcon = { Icon(Icons.Filled.Movie, null, modifier = Modifier.size(16.dp)) },
                            label = { Text("TV Shows & Movies", fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("tv_mode_shows")
                        )
                        FilterChip(
                            selected = hubModel.tvDeckMode == TvDeckMode.LIVE_TV,
                            onClick = { onDispatch(EntertainmentHubMsg.SelectTvDeckMode(TvDeckMode.LIVE_TV)) },
                            leadingIcon = { Icon(Icons.Filled.LiveTv, null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Live TV Channels", fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("tv_mode_live")
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    if (hubModel.tvDeckMode == TvDeckMode.TV_SHOWS) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            EntertainmentHubEngine.TV_SHOW_CATEGORIES.forEach { cat ->
                                FilterChip(
                                    selected = hubModel.selectedTvShowCategory.id == cat.id,
                                    onClick = { onDispatch(EntertainmentHubMsg.SelectTvShowCategory(cat)) },
                                    label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        StudioSearchBar(
                            value = hubModel.tvShowQuery,
                            onValueChange = { onDispatch(EntertainmentHubMsg.UpdateTvShowQuery(it)) },
                            placeholder = "Search TV shows, cartoons, sci-fi, concerts…",
                            onSearch = { onDispatch(EntertainmentHubMsg.SearchTvShows) },
                            onClear = { onDispatch(EntertainmentHubMsg.UpdateTvShowQuery("")); onDispatch(EntertainmentHubMsg.SearchTvShows) },
                            testTag = "tv_shows_search_input"
                        )
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            EntertainmentHubEngine.IPTV_ORG_PRESETS.forEach { preset ->
                                FilterChip(
                                    selected = hubModel.selectedIptv.id == preset.id,
                                    onClick = { onDispatch(EntertainmentHubMsg.LoadIptv(preset)) },
                                    label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            }

            if (hubModel.tvDeckMode == TvDeckMode.TV_SHOWS) {
                if (hubModel.tvShowsLoading) {
                    item(key = "tv_shows_loading", contentType = "loading") {
                        LoadingPanel("Loading ${hubModel.selectedTvShowCategory.label} streams…")
                    }
                }
                hubModel.tvShowsError?.let { err ->
                    item(key = "tv_shows_error", contentType = "error") {
                        EffectPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
                            Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(onClick = { onDispatch(EntertainmentHubMsg.SearchTvShows) }) {
                                Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Retry")
                            }
                        }
                    }
                }
                if (hubModel.tvShows.isNotEmpty()) {
                    item(key = "tv_shows_count", contentType = "label") {
                        Text(
                            "${hubModel.tvShows.size} streamable shows · ${hubModel.selectedTvShowCategory.label}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                    items(
                        items = hubModel.tvShows,
                        key = { "tvshow_${it.identifier}" },
                        contentType = { "tv_show_card" }
                    ) { show ->
                        val isResolving = hubModel.resolvingTvShowId == show.identifier
                        val isCurrent = currentTrackId == "tvshow:${show.identifier}"
                        EffectPanel(
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .clickable(enabled = !isResolving) {
                                    onDispatch(
                                        EntertainmentHubMsg.ResolveAndPlayTvShow(show) { track ->
                                            onPlayTracks(listOf(track), 0)
                                            onExpandPlayer()
                                        }
                                    )
                                }
                                .semantics { contentDescription = "Watch TV show ${show.title} by ${show.creator}" }
                                .testTag("tvshow_${show.identifier}"),
                            containerColor = if (isCurrent) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceContainerLow,
                            borderColor = if (isCurrent) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                ArchiveArtwork(show.posterUrl, null, cornerRadius = 10.dp, modifier = Modifier.size(64.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(show.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        listOfNotNull(show.creator, show.year).joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(show.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        MetadataPill("MP4 STREAM", containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
                                        if (show.downloads > 0L) MetadataPill("${formatCompactCount(show.downloads)} plays")
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                if (isResolving) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                                } else {
                                    FilledTonalButton(
                                        onClick = {
                                            onDispatch(
                                                EntertainmentHubMsg.ResolveAndPlayTvShow(show) { track ->
                                                    onPlayTracks(listOf(track), 0)
                                                    onExpandPlayer()
                                                }
                                            )
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, "Watch ${show.title}", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (hubModel.iptvLoading) {
                    item(key = "iptv_loading", contentType = "loading") {
                        LoadingPanel("Loading ${hubModel.selectedIptv.label} channels from IPTV-Org…")
                    }
                }

                hubModel.iptvError?.let { err ->
                    item(key = "iptv_error", contentType = "error") {
                        EffectPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
                            Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(onClick = { onDispatch(EntertainmentHubMsg.LoadIptv(hubModel.selectedIptv)) }) {
                                Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Retry Feed")
                            }
                        }
                    }
                }

                if (hubModel.iptvChannels.isNotEmpty()) {
                    item(key = "iptv_count", contentType = "label") {
                        Text(
                            "${hubModel.iptvChannels.size} live channels · ${hubModel.selectedIptv.label}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }

                    val indexedRows = hubModel.iptvChannels.withIndex().chunked(2)
                    items(
                        items = indexedRows,
                        key = { row -> row.first().value.id },
                        contentType = { "iptv_channel_row" }
                    ) { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEach { (idx, ch) ->
                                val isCurr = currentTrackId == ch.id
                                val saved = bookmarkedIds.contains(ch.id)
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 76.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(
                                            width = if (isCurr) 1.5.dp else 1.dp,
                                            color = if (isCurr) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onPlayTracks(hubModel.iptvChannels, idx); onExpandPlayer() }
                                        .semantics { contentDescription = "Play live channel ${ch.title}" },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isCurr) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(ch.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(ch.artist.ifBlank { hubModel.selectedIptv.label }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            TextButton(onClick = { onToggleBookmark(ch) }, contentPadding = PaddingValues(0.dp)) {
                                                Text(if (saved) "Saved" else "Save", style = MaterialTheme.typography.labelSmall)
                                            }
                                            if (isPlaying && isCurr) {
                                                MetadataPill("LIVE", containerColor = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.onSecondary)
                                            }
                                        }
                                    }
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        SuperAppSection.READABLES -> {
            item(key = "readables_header", contentType = "readables_header") {
                ReadablesDeckHeader(hubModel = hubModel, appLanguage = appLanguage, onDispatch = onDispatch)
            }

            if (hubModel.readerLoading) {
                item(key = "reader_loading", contentType = "loading") {
                    LoadingPanel("Fetching full book / article text for Reader & TTS…")
                }
            }

            hubModel.readerError?.let { err ->
                item(key = "reader_error", contentType = "error") {
                    Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp))
                }
            }

            if (hubModel.pdfBitmap != null || hubModel.readerChapters.isNotEmpty()) {
                item(key = "active_document_reader", contentType = "reader") {
                    ActiveDocumentReaderPanel(hubModel = hubModel, appLanguage = appLanguage, onDispatch = onDispatch)
                }
            }

            item(key = "readables_search_bar", contentType = "readables_search") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        READABLE_SOURCES.forEach { (id, lbl) ->
                            FilterChip(
                                selected = hubModel.readableSource == id,
                                onClick = { onDispatch(EntertainmentHubMsg.SelectReadableSource(id, appLanguage.code)) },
                                label = { Text(lbl) }
                            )
                        }
                    }
                    StudioSearchBar(
                        value = hubModel.readableQuery,
                        onValueChange = { onDispatch(EntertainmentHubMsg.UpdateReadableQuery(it)) },
                        placeholder = "Search Gutenberg Books, Open-Pedia, Archive Books, Science…",
                        onSearch = { onDispatch(EntertainmentHubMsg.SearchReadables(appLanguage.code)) },
                        testTag = "readables_search_input"
                    )
                }
            }

            if (hubModel.readablesLoading) {
                item(key = "readables_loading", contentType = "loading") {
                    LoadingPanel("Searching open book & knowledge libraries…")
                }
            }

            hubModel.readablesError?.let { err ->
                item(key = "readables_error", contentType = "error") {
                    EffectPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(onClick = { onDispatch(EntertainmentHubMsg.SearchReadables(appLanguage.code)) }) {
                            Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Retry Search")
                        }
                    }
                }
            }

            items(
                items = hubModel.readables,
                key = { it.id },
                contentType = { "readable_item" }
            ) { item ->
                val context = LocalContext.current
                EffectPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("${item.author} · ${item.source}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (item.summary.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(item.summary, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { onDispatch(EntertainmentHubMsg.OpenReadableItem(item)) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.MenuBook, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Read / TTS")
                        }
                        item.openUrl?.let { url ->
                            OutlinedButton(
                                onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Web")
                            }
                        }
                    }
                }
            }
        }

        SuperAppSection.ARCADE -> {
            item(key = "built_in_arcade_suite", contentType = "arcade_suite") {
                BuiltInArcadeSuite(modifier = Modifier.padding(horizontal = 16.dp))
            }
            item(key = "ports_header", contentType = "ports_header") {
                EffectPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
                    EffectSectionHeader(
                        title = "Open-Source PC / Console Ports & FOSS Stores",
                        subtitle = "Legal open-source Android game port engines & FOSS stores (bring your own legally owned game data or play free open-source games).",
                        badge = "${EntertainmentHubEngine.FOSS_GAME_PORTS.size} PORTS"
                    )
                }
            }
            itemsIndexed(
                items = EntertainmentHubEngine.FOSS_GAME_PORTS,
                key = { _, p -> p.id },
                contentType = { _, _ -> "game_port" }
            ) { _, port ->
                val context = LocalContext.current
                EffectPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(port.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                                MetadataPill(port.originPlatform, containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
                                MetadataPill(port.engineType)
                            }
                            Text(port.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(port.officialUrl))) } },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, "Open ${port.title}", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReadablesDeckHeader(
    hubModel: EntertainmentHubModel,
    appLanguage: AppLanguage,
    onDispatch: (EntertainmentHubMsg) -> Unit,
) {
    val context = LocalContext.current
    LaunchedEffect(appLanguage.code) {
        onDispatch(EntertainmentHubMsg.EnsureReadablesLoaded(appLanguage.code))
    }
    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onDispatch(EntertainmentHubMsg.OpenPdfUri(uri))
    }
    val epubPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onDispatch(EntertainmentHubMsg.OpenEpubUri(uri))
    }

    EffectPanel(modifier = Modifier.padding(horizontal = 16.dp)) {
        EffectSectionHeader(
            title = "Open Books, PDF / EPUB & Knowledge Reader",
            subtitle = "Read full Project Gutenberg & Internet Archive books, Wikipedia articles, Open Science abstracts, and local PDF/EPUB files with TTS read-aloud.",
            badge = "TTS READY"
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(onClick = { pdfPicker.launch(arrayOf("application/pdf")) }, modifier = Modifier.minimumInteractiveComponentSize().testTag("open_pdf_btn")) {
                Icon(Icons.Filled.PictureAsPdf, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Open PDF")
            }
            FilledTonalButton(onClick = { epubPicker.launch(arrayOf("application/epub+zip", "*/*")) }, modifier = Modifier.minimumInteractiveComponentSize().testTag("open_epub_btn")) {
                Icon(Icons.AutoMirrored.Filled.MenuBook, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Open EPUB")
            }
            OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://ubu.com/"))) } }) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(4.dp)); Text("UbuWeb")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveDocumentReaderPanel(
    hubModel: EntertainmentHubModel,
    appLanguage: AppLanguage,
    onDispatch: (EntertainmentHubMsg) -> Unit,
) {
    val context = LocalContext.current
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    var ttsSpeaking by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { runCatching { ttsEngine?.stop(); ttsEngine?.shutdown() } }
    }

    fun speakText(text: String) {
        val snippet = text.take(3800)
        val existing = ttsEngine
        if (existing != null) {
            runCatching {
                existing.language = Locale.forLanguageTag(appLanguage.code)
                existing.speak(snippet, TextToSpeech.QUEUE_FLUSH, null, "med34_read")
                ttsSpeaking = true
            }
        } else {
            var created: TextToSpeech? = null
            created = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    runCatching {
                        created?.language = Locale.forLanguageTag(appLanguage.code)
                        created?.speak(snippet, TextToSpeech.QUEUE_FLUSH, null, "med34_read")
                        ttsSpeaking = true
                    }
                }
            }
            ttsEngine = created
        }
    }

    fun stopSpeaking() {
        runCatching { ttsEngine?.stop() }
        ttsSpeaking = false
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        hubModel.pdfBitmap?.let { bmp ->
            EffectPanel {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${hubModel.pdfTitle ?: "PDF"} · Page ${hubModel.pdfPageIdx + 1}/${hubModel.pdfPageCount}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(enabled = hubModel.pdfPageIdx > 0, onClick = { onDispatch(EntertainmentHubMsg.RenderPdfPage(hubModel.pdfPageIdx - 1)) }) { Text("Prev") }
                        OutlinedButton(enabled = hubModel.pdfPageIdx + 1 < hubModel.pdfPageCount, onClick = { onDispatch(EntertainmentHubMsg.RenderPdfPage(hubModel.pdfPageIdx + 1)) }) { Text("Next") }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Image(bitmap = bmp.asImageBitmap(), contentDescription = "PDF page ${hubModel.pdfPageIdx + 1}", contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)))
            }
        }

        if (hubModel.readerChapters.isNotEmpty()) {
            val safeIdx = hubModel.readerChapterIdx.coerceIn(0, hubModel.readerChapters.lastIndex)
            val chap = hubModel.readerChapters[safeIdx]
            EffectPanel(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Text(
                    text = if (hubModel.readerChapters.size > 1) "${hubModel.readerTitle ?: chap.title} (${safeIdx + 1}/${hubModel.readerChapters.size})" else (hubModel.readerTitle ?: chap.title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Button(onClick = { if (ttsSpeaking) stopSpeaking() else speakText(chap.body) }, modifier = Modifier.testTag("tts_read_aloud_btn")) {
                        Icon(if (ttsSpeaking) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (ttsSpeaking) "Stop Read-Aloud" else "Read Aloud (TTS)")
                    }
                    OutlinedButton(onClick = { onDispatch(EntertainmentHubMsg.CycleFontSize) }) { Text("A+ ${hubModel.readerFontSize}sp") }
                    if (hubModel.readerChapters.size > 1) {
                        OutlinedButton(enabled = safeIdx > 0, onClick = { stopSpeaking(); onDispatch(EntertainmentHubMsg.SelectReaderChapter(safeIdx - 1)) }) { Text("Prev Ch") }
                        OutlinedButton(enabled = safeIdx + 1 < hubModel.readerChapters.size, onClick = { stopSpeaking(); onDispatch(EntertainmentHubMsg.SelectReaderChapter(safeIdx + 1)) }) { Text("Next Ch") }
                    }
                    OutlinedButton(onClick = { stopSpeaking(); onDispatch(EntertainmentHubMsg.CloseReader) }) { Text("Close") }
                }
                Spacer(Modifier.height(8.dp))
                Text(chap.body, fontSize = hubModel.readerFontSize.sp, lineHeight = (hubModel.readerFontSize * 1.5f).sp)
            }
        }
    }
}
