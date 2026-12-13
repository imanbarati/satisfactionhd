package com.example.data.network

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.compose.runtime.Immutable
import com.example.data.model.PlayableTrack
import com.example.ui.effect.EffectQueryCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.zip.ZipInputStream

@Immutable
data class IptvFeedPreset(val id: String, val label: String, val m3uUrl: String)

@Immutable
data class TvShowCategory(val id: String, val label: String, val queryFilter: String)

@Immutable
data class TvShowItem(
    val identifier: String,
    val title: String,
    val creator: String,
    val year: String?,
    val downloads: Long,
    val description: String,
    val categoryLabel: String,
) {
    val posterUrl: String get() = "https://archive.org/services/img/$identifier"
}

@Immutable
data class ReadableItem(
    val id: String,
    val title: String,
    val author: String,
    val source: String,
    val summary: String,
    val openUrl: String?,
    val epubOrTextUrl: String?,
)

@Immutable
data class EpubChapter(val title: String, val body: String)

@Immutable
data class GamePortEntry(
    val id: String,
    val title: String,
    val originPlatform: String,
    val engineType: String,
    val description: String,
    val officialUrl: String,
)

object EntertainmentHubEngine {
    // Official legal public playlists from https://github.com/iptv-org/iptv
    val IPTV_ORG_PRESETS = listOf(
        IptvFeedPreset("music", "Music TV", "https://iptv-org.github.io/iptv/categories/music.m3u"),
        IptvFeedPreset("news", "World News", "https://iptv-org.github.io/iptv/categories/news.m3u"),
        IptvFeedPreset("movies", "Free Movies", "https://iptv-org.github.io/iptv/categories/movies.m3u"),
        IptvFeedPreset("doc", "Documentary", "https://iptv-org.github.io/iptv/categories/documentary.m3u"),
        IptvFeedPreset("science", "Science", "https://iptv-org.github.io/iptv/categories/science.m3u"),
        IptvFeedPreset("sports", "Sports", "https://iptv-org.github.io/iptv/categories/sports.m3u"),
        IptvFeedPreset("anim", "Animation", "https://iptv-org.github.io/iptv/categories/animation.m3u"),
        IptvFeedPreset("edu", "Education", "https://iptv-org.github.io/iptv/categories/education.m3u"),
        IptvFeedPreset("fa", "Farsi / Iran", "https://iptv-org.github.io/iptv/languages/fas.m3u"),
        IptvFeedPreset("zh", "Mandarin / 中文", "https://iptv-org.github.io/iptv/languages/zho.m3u"),
        IptvFeedPreset("us", "USA TV", "https://iptv-org.github.io/iptv/countries/us.m3u"),
        IptvFeedPreset("jp", "Japan TV", "https://iptv-org.github.io/iptv/countries/jp.m3u"),
    )

    // On-Demand Public-Domain & Open-License TV Stream Shows, Cartoons, Documentaries & Classic Movies (Direct MP4 via Internet Archive)
    val TV_SHOW_CATEGORIES = listOf(
        TvShowCategory("classic_tv", "Classic TV Shows", "(collection:classic_tv OR collection:television)"),
        TvShowCategory("animation", "Cartoons & Anime", "collection:animationandcartoons"),
        TvShowCategory("films", "Feature Films", "collection:feature_films"),
        TvShowCategory("documentary", "Documentaries", "(collection:documentary OR subject:documentary)"),
        TvShowCategory("scifi", "Sci-Fi & Mystery", "(collection:SciFi_Horror OR collection:film_noir)"),
        TvShowCategory("concerts", "Music & Concerts", "(collection:music_videos OR subject:\"live concert\")"),
    )

    // Legal Open-Source Android Game Ports, Cross-Platform Engines & Indie/FOSS Game Stores
    val FOSS_GAME_PORTS = listOf(
        GamePortEntry("openmw", "OpenMW (Morrowind Engine)", "PC → Android", "FOSS Port", "Open-source engine reimplementation letting you run your legally owned Morrowind PC data on Android.", "https://github.com/Sisah2/openmw-android"),
        GamePortEntry("devilutionx", "DevilutionX (Diablo 1)", "PC / PS1 → Android", "FOSS Port", "Native Android & TV port engine for Diablo 1 & Hellfire (bring your own game data).", "https://github.com/diasurgical/devilutionX"),
        GamePortEntry("openttd", "OpenTTD", "PC → Android", "FOSS Game", "Full open-source transport tycoon simulation with touch & TV support.", "https://www.openttd.org/"),
        GamePortEntry("mindustry", "Mindustry", "PC / Mobile", "FOSS Game", "Open-source factory-building tower defense with cross-platform LAN multiplayer.", "https://github.com/Anuken/Mindustry"),
        GamePortEntry("spd", "Shattered Pixel Dungeon", "PC / Android", "FOSS Game", "Acclaimed open-source turn-based roguelike RPG.", "https://github.com/00-Evan/shattered-pixel-dungeon"),
        GamePortEntry("stk", "SuperTuxKart", "PC → Android", "FOSS Port", "3D open-source arcade kart racer with controller & Smart TV Box support.", "https://supertuxkart.net/"),
        GamePortEntry("scummvm", "ScummVM", "PC Classic → Android", "FOSS Engine", "Runs classic point-and-click PC adventures & freeware titles natively.", "https://www.scummvm.org/"),
        GamePortEntry("winlator", "Winlator (PC Wine/Box64)", "Windows PC → Android", "FOSS Container", "Open-source Wine + Box86/Box64 container for running your legal DRM-free PC games on Android.", "https://github.com/brunodev85/winlator"),
        GamePortEntry("ppsspp", "PPSSPP", "PSP → Android", "FOSS Emulator", "High-speed open-source PSP engine for legal backups & homebrew games.", "https://www.ppsspp.org/"),
        GamePortEntry("dolphin", "Dolphin Emulator", "GC / Wii → Android", "FOSS Emulator", "Open-source engine for legal homebrew & personal console backups.", "https://dolphin-emu.org/"),
        GamePortEntry("retroarch", "RetroArch", "Multi-Arcade → Android", "FOSS Frontend", "Unified open-source arcade & libretro core frontend with TV D-Pad UI.", "https://www.retroarch.com/"),
        GamePortEntry("fdroid_games", "F-Droid FOSS Games Store", "Android FOSS Store", "Open Store", "100% free, ad-free, open-source Android games catalog.", "https://f-droid.org/en/categories/games/"),
        GamePortEntry("itchio", "Itch.io Indie Store", "PC / Android Store", "Indie Store", "DRM-free indie PC & Android game ports marketplace.", "https://itch.io/games/platform-android"),
    )

    private val htmlStripRegex by lazy { Regex("<[^>]*>") }
    private val multiBlankLineRegex by lazy { Regex("\n{3,}") }
    private val whitespaceCollapseRegex by lazy { Regex("\\s+") }

    suspend fun loadIptvOrgPlaylist(client: OkHttpClient, preset: IptvFeedPreset): List<PlayableTrack> =
        EffectQueryCache.getOrFetch(key = "iptv:${preset.id}", ttlMs = 300_000L) {
            client.newCall(Request.Builder().url(preset.m3uUrl).build()).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("IPTV-Org feed HTTP ${resp.code}")
                M3uParser.parse(resp.body?.string().orEmpty(), "IPTV-Org · ${preset.label}")
                    .filter { it.streamUrl.startsWith("http://", true) || it.streamUrl.startsWith("https://", true) }
                    .take(100)
                    .map { it.copy(isVideo = true, isLiveStream = true) }
            }
        }

    // On-Demand TV Stream Shows & Classic Series from Internet Archive Open Video Collections
    suspend fun searchOpenTvShows(
        client: OkHttpClient,
        category: TvShowCategory,
        query: String,
    ): List<TvShowItem> {
        val cleanQuery = query.trim().replace("\"", "")
        val fullQ = if (cleanQuery.isBlank()) {
            "mediatype:movies AND ${category.queryFilter}"
        } else {
            "mediatype:movies AND ${category.queryFilter} AND (title:($cleanQuery) OR creator:($cleanQuery) OR subject:($cleanQuery) OR description:($cleanQuery))"
        }
        val cacheKey = "tv_shows:${category.id}:${cleanQuery.lowercase(Locale.US)}"
        return EffectQueryCache.getOrFetch(key = cacheKey, ttlMs = 300_000L) {
            val url = "https://archive.org/advancedsearch.php?q=${Uri.encode(fullQ)}" +
                "&fl[]=identifier&fl[]=title&fl[]=creator&fl[]=year&fl[]=downloads&fl[]=description" +
                "&sort[]=downloads+desc&rows=28&output=json"
            client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("TV Shows Archive HTTP ${resp.code}")
                val docs = JSONObject(resp.body?.string().orEmpty())
                    .optJSONObject("response")
                    ?.optJSONArray("docs") ?: return@use emptyList()
                buildList {
                    for (i in 0 until docs.length()) {
                        val d = docs.optJSONObject(i) ?: continue
                        val id = d.optString("identifier").takeIf(String::isNotBlank) ?: continue
                        val title = optFlexibleString(d, "title").ifBlank { id }
                        val creator = optFlexibleString(d, "creator").ifBlank { category.label }
                        val year = optFlexibleString(d, "year").takeIf(String::isNotBlank)
                        val desc = optFlexibleString(d, "description")
                            .replace(htmlStripRegex, " ")
                            .replace(whitespaceCollapseRegex, " ")
                            .trim()
                            .take(220)
                        add(
                            TvShowItem(
                                identifier = id,
                                title = title,
                                creator = creator,
                                year = year,
                                downloads = d.optLong("downloads", 0L),
                                description = desc.ifBlank { "Full open-access video stream on Internet Archive." },
                                categoryLabel = category.label,
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun resolveOpenTvShowStream(client: OkHttpClient, show: TvShowItem): PlayableTrack =
        withContext(Dispatchers.IO) {
            val metaUrl = "https://archive.org/metadata/${Uri.encode(show.identifier)}"
            client.newCall(Request.Builder().url(metaUrl).build()).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Video metadata HTTP ${resp.code}")
                val root = JSONObject(resp.body?.string().orEmpty())
                val files = root.optJSONArray("files") ?: throw IllegalStateException("No video files listed for ${show.title}")
                var bestName: String? = null
                var bestScore = Int.MIN_VALUE
                var bestDur: Double? = null
                var bestSize: Long? = null

                for (i in 0 until files.length()) {
                    val f = files.optJSONObject(i) ?: continue
                    val name = f.optString("name").takeIf(String::isNotBlank) ?: continue
                    val lower = name.lowercase(Locale.US)
                    val score = when {
                        lower.endsWith(".mp4") && !lower.contains("_512kb") -> 100
                        lower.endsWith(".m4v") -> 90
                        lower.endsWith(".mp4") -> 80
                        lower.endsWith(".webm") -> 75
                        lower.endsWith(".mkv") -> 65
                        lower.endsWith(".ogv") -> 40
                        else -> continue
                    }
                    if (score > bestScore) {
                        bestScore = score
                        bestName = name
                        bestDur = f.optString("length").toDoubleOrNull()
                        bestSize = f.optString("size").toLongOrNull()
                    }
                }

                val selectedFile = bestName
                    ?: throw IllegalStateException("No streamable MP4/WebM video found for ${show.title}.")
                val encodedFile = Uri.encode(selectedFile, "/")
                val streamUrl = "https://archive.org/download/${Uri.encode(show.identifier)}/$encodedFile"
                val ext = selectedFile.substringAfterLast('.', "MP4").uppercase(Locale.US)

                PlayableTrack(
                    id = "tvshow:${show.identifier}",
                    title = show.title,
                    artist = show.creator,
                    album = listOfNotNull(show.categoryLabel, show.year).joinToString(" · "),
                    durationSeconds = bestDur,
                    streamUrl = streamUrl,
                    coverArtUrl = show.posterUrl,
                    format = "$ext VIDEO",
                    fileSizeBytes = bestSize,
                    archiveIdentifier = show.identifier,
                    isLiveStream = false,
                    isVideo = true,
                )
            }
        }

    // Open-Pedia (Wikipedia Open API in EN / ZH / FA), Gutendex Free Books, OpenAlex Open-Access Science, Internet Archive Texts
    suspend fun searchReadables(client: OkHttpClient, source: String, query: String, langCode: String): List<ReadableItem> {
        val q = query.trim().ifBlank {
            when (source) {
                "WIKI" -> "Music"
                "OPENALEX" -> "acoustics audio accessibility"
                "IA_TEXTS" -> "classic literature"
                else -> "science"
            }
        }
        return EffectQueryCache.getOrFetch(key = "readables:$source:$langCode:${q.lowercase(Locale.US)}", ttlMs = 300_000L) {
            when (source) {
                "WIKI" -> searchOpenPedia(client, q, langCode)
                "OPENALEX" -> searchOpenAlexPapers(client, q)
                "IA_TEXTS" -> searchInternetArchiveTexts(client, q)
                else -> searchGutendexBooks(client, q)
            }
        }
    }

    private fun searchOpenPedia(client: OkHttpClient, query: String, langCode: String): List<ReadableItem> {
        val wikiLang = when (langCode) { "fa" -> "fa"; "zh" -> "zh"; else -> "en" }
        val url = "https://$wikiLang.wikipedia.org/w/api.php?action=query&list=search&srsearch=${Uri.encode(query)}&format=json&srlimit=18"
        return client.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (!r.isSuccessful) throw IllegalStateException("Open-Pedia HTTP ${r.code}")
            val arr = JSONObject(r.body?.string().orEmpty()).optJSONObject("query")?.optJSONArray("search") ?: return@use emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = o.optString("title").takeIf(String::isNotBlank) ?: continue
                    val snippet = decodeHtmlEntities(o.optString("snippet").replace(htmlStripRegex, "")).trim()
                    val pageUrl = "https://$wikiLang.wikipedia.org/wiki/${Uri.encode(title.replace(' ', '_'))}"
                    val fullExtractApi = "https://$wikiLang.wikipedia.org/w/api.php?action=query&prop=extracts&explaintext=1&redirects=1&titles=${Uri.encode(title)}&format=json"
                    add(ReadableItem("wiki:$wikiLang:$title", title, "Open-Pedia ($wikiLang)", "OPEN-PEDIA", snippet, pageUrl, fullExtractApi))
                }
            }
        }
    }

    private fun searchGutendexBooks(client: OkHttpClient, query: String): List<ReadableItem> {
        val url = "https://gutendex.com/books?search=${Uri.encode(query)}"
        return client.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (!r.isSuccessful) throw IllegalStateException("Gutendex HTTP ${r.code}")
            val arr = JSONObject(r.body?.string().orEmpty()).optJSONArray("results") ?: return@use emptyList()
            buildList {
                for (i in 0 until minOf(arr.length(), 22)) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = o.optString("title").takeIf(String::isNotBlank) ?: continue
                    val author = o.optJSONArray("authors")?.optJSONObject(0)?.optString("name").orEmpty().ifBlank { "Public Domain Author" }
                    val formats = o.optJSONObject("formats")
                    val txt = findBestPlainTextFormat(formats)
                    val html = formats?.optString("text/html")?.takeIf { it.startsWith("http") }
                        ?: formats?.optString("text/html; charset=utf-8")?.takeIf { it.startsWith("http") }
                    val epub = formats?.optString("application/epub+zip")?.takeIf { it.startsWith("http") }
                    val subjects = o.optJSONArray("subjects")?.let { s -> (0 until minOf(s.length(), 2)).map { s.optString(it) }.joinToString(" · ") }.orEmpty()
                    add(ReadableItem("guten:${o.optInt("id")}", title, author, "GUTENBERG", subjects.ifBlank { "Free public-domain book" }, html ?: epub, txt))
                }
            }
        }
    }

    private fun findBestPlainTextFormat(formats: JSONObject?): String? {
        if (formats == null) return null
        val preferredKeys = listOf("text/plain; charset=utf-8", "text/plain; charset=us-ascii", "text/plain")
        for (k in preferredKeys) {
            val v = formats.optString(k)
            if (v.startsWith("http") && !v.endsWith(".zip", true)) return v
        }
        val keys = formats.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (k.startsWith("text/plain", true)) {
                val v = formats.optString(k)
                if (v.startsWith("http") && !v.endsWith(".zip", true)) return v
            }
        }
        return null
    }

    private fun searchOpenAlexPapers(client: OkHttpClient, query: String): List<ReadableItem> {
        val url = "https://api.openalex.org/works?search=${Uri.encode(query)}&filter=is_oa:true&per-page=20"
        return client.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (!r.isSuccessful) throw IllegalStateException("OpenAlex HTTP ${r.code}")
            val arr = JSONObject(r.body?.string().orEmpty()).optJSONArray("results") ?: return@use emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = o.optString("display_name").takeIf(String::isNotBlank) ?: continue
                    val year = o.optInt("publication_year", 0)
                    val author = o.optJSONArray("authorships")?.optJSONObject(0)?.optJSONObject("author")?.optString("display_name").orEmpty().ifBlank { "Open-Access Researcher" }
                    val venue = o.optJSONObject("primary_location")?.optJSONObject("source")?.optString("display_name").orEmpty()
                    val oaUrl = o.optJSONObject("open_access")?.optString("oa_url")?.takeIf { it.startsWith("http") }
                        ?: o.optString("doi").takeIf { it.startsWith("http") }
                    val abstractText = reconstructOpenAlexAbstract(o.optJSONObject("abstract_inverted_index"))
                    val summary = abstractText.ifBlank {
                        listOfNotNull(venue.takeIf(String::isNotBlank), "Open-access scientific paper ($year)").joinToString(" · ")
                    }
                    add(ReadableItem("oa:${o.optString("id")}", title, "$author ($year)", "OPEN-ACCESS PAPER", summary, oaUrl, "inline_text"))
                }
            }
        }
    }

    private fun reconstructOpenAlexAbstract(invertedIndex: JSONObject?): String {
        if (invertedIndex == null || invertedIndex.length() == 0) return ""
        val positions = mutableListOf<Pair<Int, String>>()
        val keys = invertedIndex.keys()
        while (keys.hasNext()) {
            val word = keys.next()
            val arr = invertedIndex.optJSONArray(word) ?: continue
            for (i in 0 until arr.length()) {
                positions.add(arr.optInt(i) to word)
            }
        }
        return positions.sortedBy { it.first }.joinToString(" ") { it.second }.trim()
    }

    private fun searchInternetArchiveTexts(client: OkHttpClient, query: String): List<ReadableItem> {
        val q = "mediatype:texts AND (${query.replace("\"", "")})"
        val url = "https://archive.org/advancedsearch.php?q=${Uri.encode(q)}&fl[]=identifier&fl[]=title&fl[]=creator&fl[]=description&sort[]=downloads+desc&rows=20&output=json"
        return client.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (!r.isSuccessful) throw IllegalStateException("Archive Texts HTTP ${r.code}")
            val docs = JSONObject(r.body?.string().orEmpty()).optJSONObject("response")?.optJSONArray("docs") ?: return@use emptyList()
            buildList {
                for (i in 0 until docs.length()) {
                    val d = docs.optJSONObject(i) ?: continue
                    val id = d.optString("identifier").takeIf(String::isNotBlank) ?: continue
                    val title = optFlexibleString(d, "title").ifBlank { id }
                    val creator = optFlexibleString(d, "creator").ifBlank { "Internet Archive" }
                    val desc = decodeHtmlEntities(optFlexibleString(d, "description").replace(htmlStripRegex, " "))
                        .replace(whitespaceCollapseRegex, " ").trim().take(220)
                        .ifBlank { "Open Archive book / readable full text" }
                    add(ReadableItem("ia_txt:$id", title, creator, "ARCHIVE TEXTS", desc, "https://archive.org/details/$id", "ia_meta:$id"))
                }
            }
        }
    }

    suspend fun fetchReadableChapters(client: OkHttpClient, item: ReadableItem): Pair<String, List<EpubChapter>> = withContext(Dispatchers.IO) {
        val url = item.epubOrTextUrl
        if (url == null || url == "inline_text") {
            val body = buildString {
                append(item.title).append("\nBy ").append(item.author)
                if (item.summary.isNotBlank()) append("\n\n").append(item.summary)
                if (!item.openUrl.isNullOrBlank()) append("\n\nSource link: ").append(item.openUrl)
            }
            return@withContext item.title to listOf(EpubChapter(item.title, body))
        }

        if (url.startsWith("ia_meta:")) {
            val identifier = url.removePrefix("ia_meta:")
            val textBody = fetchInternetArchiveFullText(client, identifier, item)
            return@withContext item.title to splitIntoReadableChapters(item.title, textBody)
        }

        client.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (!r.isSuccessful) throw IllegalStateException("Reader fetch HTTP ${r.code}")
            val raw = r.body?.string().orEmpty()
            val fullText = if (item.source == "OPEN-PEDIA") {
                parseWikipediaFullExtract(raw).ifBlank { item.summary }
            } else {
                raw.replace("\r\n", "\n").replace(multiBlankLineRegex, "\n\n").trim()
            }
            item.title to splitIntoReadableChapters(item.title, fullText.ifBlank { item.summary })
        }
    }

    private fun parseWikipediaFullExtract(rawJson: String): String {
        val obj = JSONObject(rawJson)
        val pages = obj.optJSONObject("query")?.optJSONObject("pages")
        if (pages != null) {
            val keys = pages.keys()
            while (keys.hasNext()) {
                val page = pages.optJSONObject(keys.next()) ?: continue
                val extract = page.optString("extract").trim()
                if (extract.isNotBlank()) return extract
            }
        }
        return obj.optString("extract").trim()
    }

    private fun fetchInternetArchiveFullText(client: OkHttpClient, identifier: String, item: ReadableItem): String {
        val metaUrl = "https://archive.org/metadata/${Uri.encode(identifier)}"
        val txtName = client.newCall(Request.Builder().url(metaUrl).build()).execute().use { r ->
            if (!r.isSuccessful) return@use null
            val files = JSONObject(r.body?.string().orEmpty()).optJSONArray("files") ?: return@use null
            var best: String? = null
            var bestScore = -1
            for (i in 0 until files.length()) {
                val f = files.optJSONObject(i) ?: continue
                val name = f.optString("name").takeIf(String::isNotBlank) ?: continue
                val lower = name.lowercase(Locale.US)
                val size = f.optString("size").toLongOrNull() ?: 0L
                if (size > 8_000_000L) continue
                val score = when {
                    lower.endsWith("_djvu.txt") -> 100
                    lower.endsWith(".txt") && !lower.contains("_meta") -> 80
                    else -> continue
                }
                if (score > bestScore) { bestScore = score; best = name }
            }
            best
        }
        if (txtName != null) {
            val textUrl = "https://archive.org/download/${Uri.encode(identifier)}/${Uri.encode(txtName, "/")}"
            runCatching {
                client.newCall(Request.Builder().url(textUrl).build()).execute().use { tr ->
                    if (tr.isSuccessful) {
                        val content = tr.body?.charStream()?.buffered()?.let { reader ->
                            val buf = CharArray(72_000)
                            val read = reader.read(buf)
                            if (read > 0) String(buf, 0, read) else ""
                        }.orEmpty().trim()
                        if (content.length > 80) return content
                    }
                }
            }
        }
        return "${item.title}\nBy ${item.author}\n\n${item.summary}\n\nFull book view: ${item.openUrl.orEmpty()}"
    }

    private fun splitIntoReadableChapters(title: String, fullText: String): List<EpubChapter> {
        val clean = fullText.take(72_000).trim()
        if (clean.length <= 5000) return listOf(EpubChapter(title, clean))
        val chunks = mutableListOf<EpubChapter>()
        var cursor = 0
        var part = 1
        while (cursor < clean.length && chunks.size < 18) {
            val rawEnd = (cursor + 4500).coerceAtMost(clean.length)
            val breakAt = if (rawEnd < clean.length) {
                clean.lastIndexOf("\n\n", rawEnd).takeIf { it > cursor + 1500 }
                    ?: clean.lastIndexOf('\n', rawEnd).takeIf { it > cursor + 1500 }
                    ?: rawEnd
            } else rawEnd
            val slice = clean.substring(cursor, breakAt).trim()
            if (slice.isNotBlank()) {
                chunks.add(EpubChapter("Part $part · $title", slice))
                part++
            }
            cursor = breakAt
            while (cursor < clean.length && clean[cursor].isWhitespace()) cursor++
        }
        return chunks.ifEmpty { listOf(EpubChapter(title, clean)) }
    }

    private fun optFlexibleString(obj: JSONObject, key: String): String {
        val raw = obj.opt(key) ?: return ""
        return when (raw) {
            is JSONArray -> (0 until raw.length()).mapNotNull { raw.optString(it).takeIf(String::isNotBlank) }.joinToString(", ")
            else -> raw.toString().takeIf { it != "null" }.orEmpty()
        }
    }

    private fun decodeHtmlEntities(s: String): String = s
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")

    // Pure-Kotlin Local EPUB Reader (ZipInputStream -> XHTML chapters, zero extra dependencies!)
    suspend fun loadLocalEpub(context: Context, uri: Uri): Pair<String, List<EpubChapter>> = withContext(Dispatchers.IO) {
        val fileName = resolveName(context, uri)
        val chapters = mutableListOf<EpubChapter>()
        val tagRx = Regex("<[^>]+>")
        val styleRx = Regex("<(style|script)[^>]*>.*?</(style|script)>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null && chapters.size < 45) {
                    val n = entry.name.lowercase(Locale.US)
                    if (!entry.isDirectory && (n.endsWith(".xhtml") || n.endsWith(".html") || n.endsWith(".htm")) && !n.contains("toc") && !n.contains("nav")) {
                        val html = zip.readBytes().toString(Charsets.UTF_8)
                        val clean = decodeHtmlEntities(
                            html.replace(styleRx, "")
                                .replace(Regex("</(p|div|h[1-6]|br|li)>", RegexOption.IGNORE_CASE), "\n")
                                .replace(tagRx, "")
                        ).replace(multiBlankLineRegex, "\n\n").trim()
                        if (clean.length > 40) {
                            val title = clean.lineSequence().firstOrNull { it.isNotBlank() }?.take(48) ?: "Chapter ${chapters.size + 1}"
                            chapters.add(EpubChapter(title, clean))
                        }
                    }
                    entry = zip.nextEntry
                }
            }
        }
        fileName to chapters
    }

    // Native Android PdfRenderer page bitmap renderer (zero extra dependencies!)
    suspend fun renderPdfPage(context: Context, uri: Uri, pageIndex: Int): Triple<String, Int, Bitmap?> = withContext(Dispatchers.IO) {
        val fileName = resolveName(context, uri)
        val pfd: ParcelFileDescriptor = context.contentResolver.openFileDescriptor(uri, "r") ?: return@withContext Triple(fileName, 0, null)
        pfd.use { fd ->
            PdfRenderer(fd).use { renderer ->
                val count = renderer.pageCount
                if (count <= 0) return@withContext Triple(fileName, 0, null)
                val safeIdx = pageIndex.coerceIn(0, count - 1)
                renderer.openPage(safeIdx).use { page ->
                    val scale = (1080f / page.width.coerceAtLeast(1)).coerceIn(1f, 2.2f)
                    val bmp = Bitmap.createBitmap((page.width * scale).toInt().coerceAtLeast(1), (page.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    Triple(fileName, count, bmp)
                }
            }
        }
    }

    private fun resolveName(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) return c.getString(0) ?: "Document"
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Document"
    }
}
