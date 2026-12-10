package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.example.data.network.EpubChapter
import com.example.data.network.IptvFeedPreset
import com.example.data.network.NetworkModule
import com.example.data.network.ReadableItem
import com.example.ui.components.LoadingPanel
import com.example.ui.components.MetadataPill
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioSearchBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private enum class SuperAppSection(val label: String) {
    IPTV_ORG("One Channel"),
    READABLES("PDF/EPUB & Wiki"),
    ARCADE("Arcade & Ports"),
}

private val READABLE_SOURCES = listOf(
    "WIKI" to "Open-Pedia",
    "GUTEN" to "Gutenberg Books",
    "OPENALEX" to "Open Science",
    "IA_TEXTS" to "Archive Texts",
)

fun LazyListScope.superAppHubContent(
    appLanguage: AppLanguage,
    currentTrackId: String?,
    isPlaying: Boolean,
    bookmarkedIds: Set<String>,
    onPlayTracks: (List<PlayableTrack>, Int) -> Unit,
    onExpandPlayer: () -> Unit,
    onToggleBookmark: (PlayableTrack) -> Unit,
) {
    item(key = "superapp_hub_root") {
        SuperAppHubCardHost(appLanguage, currentTrackId, isPlaying, bookmarkedIds, onPlayTracks, onExpandPlayer, onToggleBookmark)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SuperAppHubCardHost(
    appLanguage: AppLanguage,
    currentTrackId: String?,
    isPlaying: Boolean,
    bookmarkedIds: Set<String>,
    onPlayTracks: (List<PlayableTrack>, Int) -> Unit,
    onExpandPlayer: () -> Unit,
    onToggleBookmark: (PlayableTrack) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var section by remember { mutableStateOf(SuperAppSection.IPTV_ORG) }

    // IPTV-Org State
    var selectedIptv by remember { mutableStateOf(EntertainmentHubEngine.IPTV_ORG_PRESETS.first()) }
    var iptvChannels by remember { mutableStateOf<List<PlayableTrack>>(emptyList()) }
    var iptvLoading by remember { mutableStateOf(false) }
    var iptvError by remember { mutableStateOf<String?>(null) }

    // Readables + PDF + EPUB + TTS State
    var readableSource by remember { mutableStateOf("WIKI") }
    var readableQuery by remember { mutableStateOf("") }
    var readables by remember { mutableStateOf<List<ReadableItem>>(emptyList()) }
    var readablesLoading by remember { mutableStateOf(false) }
    var readablesError by remember { mutableStateOf<String?>(null) }

    var readerTitle by remember { mutableStateOf<String?>(null) }
    var readerChapters by remember { mutableStateOf<List<EpubChapter>>(emptyList()) }
    var readerChapterIdx by remember { mutableIntStateOf(0) }
    var readerFontSize by remember { mutableIntStateOf(16) }

    var pdfUri by remember { mutableStateOf<Uri?>(null) }
    var pdfTitle by remember { mutableStateOf<String?>(null) }
    var pdfPageIdx by remember { mutableIntStateOf(0) }
    var pdfPageCount by remember { mutableIntStateOf(0) }
    var pdfBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // TalkBack-friendly Android Text-To-Speech for EPUB & Open-Pedia Read-Aloud
    var ttsSpeaking by remember { mutableStateOf(false) }
    val tts = remember(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale(appLanguage.code)
            }
        }
        engine
    }
    DisposableEffect(tts) {
        onDispose { runCatching { tts.stop(); tts.shutdown() } }
    }

    fun speakText(text: String) {
        runCatching {
            tts.language = Locale(appLanguage.code)
            tts.speak(text.take(3800), TextToSpeech.QUEUE_FLUSH, null, "echopulse_read")
            ttsSpeaking = true
        }
    }
    fun stopSpeaking() { runCatching { tts.stop() }; ttsSpeaking = false }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pdfUri = uri; pdfPageIdx = 0
            scope.launch {
                runCatching { EntertainmentHubEngine.renderPdfPage(context, uri, 0) }.onSuccess { (name, count, bmp) ->
                    pdfTitle = name; pdfPageCount = count; pdfBitmap = bmp
                }
            }
        }
    }
    val epubPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching { EntertainmentHubEngine.loadLocalEpub(context, uri) }.onSuccess { (name, chaps) ->
                    readerTitle = name; readerChapters = chaps; readerChapterIdx = 0
                }
            }
        }
    }

    fun loadIptv(preset: IptvFeedPreset) {
        selectedIptv = preset; iptvLoading = true; iptvError = null
        scope.launch {
            runCatching { EntertainmentHubEngine.loadIptvOrgPlaylist(NetworkModule.downloadClient, preset) }
                .onSuccess { iptvChannels = it; iptvLoading = false }
                .onFailure { iptvError = it.localizedMessage ?: "Unable to load IPTV-Org feed"; iptvLoading = false }
        }
    }

    fun searchReadablesNow() {
        readablesLoading = true; readablesError = null
        scope.launch {
            runCatching { EntertainmentHubEngine.searchReadables(NetworkModule.downloadClient, readableSource, readableQuery, appLanguage.code) }
                .onSuccess { readables = it; readablesLoading = false }
                .onFailure { readablesError = it.localizedMessage ?: "Search failed"; readablesLoading = false }
        }
    }

    LaunchedEffect(section) {
        if (section == SuperAppSection.IPTV_ORG && iptvChannels.isEmpty() && !iptvLoading) loadIptv(selectedIptv)
        if (section == SuperAppSection.READABLES && readables.isEmpty() && !readablesLoading) searchReadablesNow()
    }

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // SuperApp Sub-Mode Chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SuperAppSection.entries, key = { it.name }) { s ->
                val icon = when (s) {
                    SuperAppSection.IPTV_ORG -> Icons.Filled.LiveTv
                    SuperAppSection.READABLES -> Icons.AutoMirrored.Filled.MenuBook
                    SuperAppSection.ARCADE -> Icons.Filled.SportsEsports
                }
                FilterChip(
                    selected = section == s, onClick = { section = s },
                    label = { Text(s.label) }, leadingIcon = { Icon(icon, null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("superapp_${s.name.lowercase()}")
                )
            }
        }

        when (section) {
            SuperAppSection.IPTV_ORG -> {
                StudioCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("One Channel", style = MaterialTheme.typography.titleMedium)
                            Text("One live grid for public iptv-org playlists. Music, news, Farsi, Mandarin, and country feeds open in the video deck.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/iptv-org/iptv"))) } }) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(15.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        EntertainmentHubEngine.IPTV_ORG_PRESETS.forEach { p ->
                            FilterChip(selected = selectedIptv.id == p.id, onClick = { loadIptv(p) }, label = { Text(p.label, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                }
                if (iptvLoading) LoadingPanel("Loading ${selectedIptv.label} channels from IPTV-Org…")
                iptvError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (iptvChannels.isNotEmpty()) {
                    Text("${iptvChannels.size} live channels", style = MaterialTheme.typography.labelLarge)
                }
                iptvChannels.chunked(2).forEach { rowChannels ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowChannels.forEach { ch ->
                            val idx = iptvChannels.indexOf(ch)
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 72.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onPlayTracks(iptvChannels, idx); onExpandPlayer() }
                                    .semantics { contentDescription = "Play live channel ${ch.title}" },
                                shape = RoundedCornerShape(14.dp),
                                color = if (currentTrackId == ch.id) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(ch.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(ch.artist.ifBlank { selectedIptv.label }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    TextButton(onClick = { onToggleBookmark(ch) }, contentPadding = PaddingValues(0.dp)) {
                                        Text(if (bookmarkedIds.contains(ch.id)) "Saved" else "Save")
                                    }
                                    if (isPlaying && currentTrackId == ch.id) {
                                        Text("Playing", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                        if (rowChannels.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            SuperAppSection.READABLES -> {
                // Local PDF & EPUB + UbuWeb Deck
                StudioCard {
                    Text("Open PDF / EPUB reader", style = MaterialTheme.typography.titleMedium)
                    Text("Read local PDF and EPUB files aloud with TalkBack-friendly TTS. Search stays on public-domain and open-access libraries: Wikipedia, Project Gutenberg, OpenAlex, and Internet Archive texts.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

                // Active Local PDF Viewer
                pdfBitmap?.let { bmp ->
                    StudioCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${pdfTitle ?: "PDF"} · Page ${pdfPageIdx + 1}/$pdfPageCount", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                OutlinedButton(enabled = pdfPageIdx > 0, onClick = {
                                    val next = (pdfPageIdx - 1).coerceAtLeast(0); pdfPageIdx = next
                                    pdfUri?.let { u -> scope.launch { pdfBitmap = EntertainmentHubEngine.renderPdfPage(context, u, next).third } }
                                }) { Text("Prev") }
                                OutlinedButton(enabled = pdfPageIdx + 1 < pdfPageCount, onClick = {
                                    val next = (pdfPageIdx + 1).coerceAtMost(pdfPageCount - 1); pdfPageIdx = next
                                    pdfUri?.let { u -> scope.launch { pdfBitmap = EntertainmentHubEngine.renderPdfPage(context, u, next).third } }
                                }) { Text("Next") }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Image(bitmap = bmp.asImageBitmap(), contentDescription = "PDF page ${pdfPageIdx + 1}", contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)))
                    }
                }

                // Active EPUB / Open-Pedia / Book Text Reader with TTS Read-Aloud
                if (readerChapters.isNotEmpty()) {
                    val chap = readerChapters[readerChapterIdx.coerceIn(0, readerChapters.lastIndex)]
                    StudioCard(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                        Text(readerTitle ?: chap.title, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Button(onClick = { if (ttsSpeaking) stopSpeaking() else speakText(chap.body) }, modifier = Modifier.testTag("tts_read_aloud_btn")) {
                                Icon(if (ttsSpeaking) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (ttsSpeaking) "Stop Read-Aloud" else "Read Aloud (TTS)")
                            }
                            OutlinedButton(onClick = { readerFontSize = if (readerFontSize >= 22) 14 else readerFontSize + 2 }) { Text("A+ ${readerFontSize}sp") }
                            if (readerChapters.size > 1) {
                                OutlinedButton(enabled = readerChapterIdx > 0, onClick = { readerChapterIdx--; stopSpeaking() }) { Text("Prev Ch") }
                                OutlinedButton(enabled = readerChapterIdx + 1 < readerChapters.size, onClick = { readerChapterIdx++; stopSpeaking() }) { Text("Next Ch") }
                            }
                            OutlinedButton(onClick = { stopSpeaking(); readerChapters = emptyList(); readerTitle = null }) { Text("Close") }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(chap.body.take(4500), fontSize = readerFontSize.sp, lineHeight = (readerFontSize * 1.5f).sp)
                    }
                }

                // Search Open-Pedia / Gutenberg / OpenAlex / Archive Texts
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    READABLE_SOURCES.forEach { (id, lbl) ->
                        FilterChip(selected = readableSource == id, onClick = { readableSource = id; searchReadablesNow() }, label = { Text(lbl) })
                    }
                }
                StudioSearchBar(readableQuery, { readableQuery = it }, "Search Open-Pedia, Gutenberg, Open Science, Archive Texts…", { searchReadablesNow() }, "readables_search_input")
                if (readablesLoading) LoadingPanel("Searching open knowledge libraries…")
                readablesError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

                readables.forEach { item ->
                    StudioCard(padding = 12.dp) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall)
                        Text("${item.author} · ${item.source}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (item.summary.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(item.summary, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = {
                                scope.launch {
                                    runCatching { EntertainmentHubEngine.fetchReadableFullText(NetworkModule.downloadClient, item) }
                                        .onSuccess { (t, body) -> readerTitle = t; readerChapters = listOf(EpubChapter(t, body)); readerChapterIdx = 0 }
                                }
                            }) { Text("Read / TTS") }
                            item.openUrl?.let { url ->
                                OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(4.dp)); Text("Open")
                                }
                            }
                        }
                    }
                }
            }

            SuperAppSection.ARCADE -> {
                EchoSimonAccessibleArcadeCard()
                StudioCard {
                    Text("Open-Source PC / Console Game Ports & FOSS Stores", style = MaterialTheme.typography.titleMedium)
                    Text("Legal, open-source Android game port engines & FOSS stores (bring your own legally owned PC/console data or play free open-source games).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                EntertainmentHubEngine.FOSS_GAME_PORTS.forEach { port ->
                    StudioCard(padding = 12.dp) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(port.title, style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                                    MetadataPill(port.originPlatform, containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
                                    MetadataPill(port.engineType)
                                }
                                Text(port.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(port.officialUrl))) } }) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 100% Blind-Accessible Audio-Tactile + Visual Arcade Game: Echo Simon Sound Memory!
 * Uses distinct musical DTMF tones via Android ToneGenerator + large 4-pad buttons with TalkBack labels.
 */
@Composable
private fun EchoSimonAccessibleArcadeCard() {
    val scope = rememberCoroutineScope()
    val toneGen = remember { runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 80) }.getOrNull() }
    DisposableEffect(Unit) { onDispose { runCatching { toneGen?.release() } } }

    var sequence by remember { mutableStateOf<List<Int>>(emptyList()) }
    var userIdx by remember { mutableIntStateOf(0) }
    var activePad by remember { mutableIntStateOf(-1) }
    var score by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("Tap Start Arcade to play Echo Simon (Audio + Visual)") }
    var isPlayingBack by remember { mutableStateOf(false) }

    val pads = remember {
        listOf(
            Triple("1 · Bass Amber", Color(0xFFFF9800), ToneGenerator.TONE_DTMF_1),
            Triple("2 · Synth Teal", Color(0xFF00BFA5), ToneGenerator.TONE_DTMF_4),
            Triple("3 · Pulse Coral", Color(0xFFFF5252), ToneGenerator.TONE_DTMF_7),
            Triple("4 · Orbit Violet", Color(0xFF7C4DFF), ToneGenerator.TONE_DTMF_9),
        )
    }

    fun playTone(idx: Int) { runCatching { toneGen?.startTone(pads[idx].third, 240) } }

    fun playSequence(seq: List<Int>) {
        scope.launch {
            isPlayingBack = true; status = "Listen to ${seq.size} tones…"
            delay(350L)
            seq.forEach { pad ->
                activePad = pad; playTone(pad); delay(340L); activePad = -1; delay(160L)
            }
            isPlayingBack = false; userIdx = 0; status = "Your turn! Repeat ${seq.size} tones."
        }
    }

    StudioCard(
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Echo Simon · Accessible Audio Arcade", style = MaterialTheme.typography.titleMedium)
                Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            MetadataPill("SCORE $score", containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0, 1).forEach { i ->
                val (label, col, _) = pads[i]
                Button(
                    onClick = {
                        if (isPlayingBack || sequence.isEmpty()) return@Button
                        playTone(i)
                        if (sequence[userIdx] == i) {
                            userIdx++
                            if (userIdx == sequence.size) { score++; val next = sequence + (0..3).random(); sequence = next; playSequence(next) }
                        } else { status = "Game Over! Final Score: $score. Tap Start to retry."; sequence = emptyList() }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = if (activePad == i) col else col.copy(alpha = 0.65f)),
                    modifier = Modifier.weight(1f).height(56.dp).semantics { contentDescription = label }.testTag("arcade_pad_$i")
                ) { Text(label, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(2, 3).forEach { i ->
                val (label, col, _) = pads[i]
                Button(
                    onClick = {
                        if (isPlayingBack || sequence.isEmpty()) return@Button
                        playTone(i)
                        if (sequence[userIdx] == i) {
                            userIdx++
                            if (userIdx == sequence.size) { score++; val next = sequence + (0..3).random(); sequence = next; playSequence(next) }
                        } else { status = "Game Over! Final Score: $score. Tap Start to retry."; sequence = emptyList() }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = if (activePad == i) col else col.copy(alpha = 0.65f)),
                    modifier = Modifier.weight(1f).height(56.dp).semantics { contentDescription = label }.testTag("arcade_pad_$i")
                ) { Text(label, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { score = 0; val start = listOf((0..3).random()); sequence = start; playSequence(start) },
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("arcade_start_btn")
        ) { Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Start Audio Arcade") }
    }
}
