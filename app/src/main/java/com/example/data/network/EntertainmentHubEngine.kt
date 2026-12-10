package com.example.data.network

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.compose.runtime.Immutable
import com.example.data.model.PlayableTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.zip.ZipInputStream

@Immutable
data class IptvFeedPreset(val id: String, val label: String, val m3uUrl: String)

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

    suspend fun loadIptvOrgPlaylist(client: OkHttpClient, preset: IptvFeedPreset): List<PlayableTrack> =
        withContext(Dispatchers.IO) {
            client.newCall(Request.Builder().url(preset.m3uUrl).build()).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("IPTV-Org feed HTTP ${resp.code}")
                M3uParser.parse(resp.body?.string().orEmpty(), "IPTV-Org · ${preset.label}")
                    .take(80)
                    .map { it.copy(isVideo = true, isLiveStream = true) }
            }
        }

    // Open-Pedia (Wikipedia Open API in EN / ZH / FA), Gutendex Free Books, OpenAlex Open-Access Science, Internet Archive Texts
    suspend fun searchReadables(client: OkHttpClient, source: String, query: String, langCode: String): List<ReadableItem> =
        withContext(Dispatchers.IO) {
            val q = query.trim().ifBlank {
                when (source) {
                    "WIKI" -> "Music"
                    "OPENALEX" -> "acoustics audio accessibility"
                    "IA_TEXTS" -> "classic literature"
                    else -> "science"
                }
            }
            when (source) {
                "WIKI" -> searchOpenPedia(client, q, langCode)
                "OPENALEX" -> searchOpenAlexPapers(client, q)
                "IA_TEXTS" -> searchInternetArchiveTexts(client, q)
                else -> searchGutendexBooks(client, q)
            }
        }

    private fun searchOpenPedia(client: OkHttpClient, query: String, langCode: String): List<ReadableItem> {
        val wikiLang = when (langCode) { "fa" -> "fa"; "zh" -> "zh"; else -> "en" }
        val url = "https://$wikiLang.wikipedia.org/w/api.php?action=query&list=search&srsearch=${Uri.encode(query)}&format=json&srlimit=15"
        return client.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (!r.isSuccessful) throw IllegalStateException("Open-Pedia HTTP ${r.code}")
            val arr = JSONObject(r.body?.string().orEmpty()).optJSONObject("query")?.optJSONArray("search") ?: return@use emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = o.optString("title").takeIf(String::isNotBlank) ?: continue
                    val snippet = o.optString("snippet").replace(Regex("<[^>]*>"), "").replace("&quot;", "\"").replace("&amp;", "&").trim()
                    val pageUrl = "https://$wikiLang.wikipedia.org/wiki/${Uri.encode(title.replace(' ', '_'))}"
                    val summaryApi = "https://$wikiLang.wikipedia.org/api/rest_v1/page/summary/${Uri.encode(title.replace(' ', '_'))}"
                    add(ReadableItem("wiki:$wikiLang:$title", title, "Open-Pedia ($wikiLang)", "OPEN-PEDIA", snippet, pageUrl, summaryApi))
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
                for (i in 0 until minOf(arr.length(), 20)) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = o.optString("title").takeIf(String::isNotBlank) ?: continue
                    val author = o.optJSONArray("authors")?.optJSONObject(0)?.optString("name").orEmpty().ifBlank { "Public Domain Author" }
                    val formats = o.optJSONObject("formats")
                    val txt = formats?.optString("text/plain; charset=utf-8")?.takeIf { it.startsWith("http") }
                        ?: formats?.optString("text/plain; charset=us-ascii")?.takeIf { it.startsWith("http") }
                    val html = formats?.optString("text/html")?.takeIf { it.startsWith("http") }
                    val epub = formats?.optString("application/epub+zip")?.takeIf { it.startsWith("http") }
                    val subjects = o.optJSONArray("subjects")?.let { s -> (0 until minOf(s.length(), 2)).map { s.optString(it) }.joinToString(" · ") }.orEmpty()
                    add(ReadableItem("guten:${o.optInt("id")}", title, author, "GUTENBERG", subjects.ifBlank { "Free public-domain book" }, html ?: epub, txt))
                }
            }
        }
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
                    val oaUrl = o.optJSONObject("open_access")?.optString("oa_url")?.takeIf { it.startsWith("http") }
                        ?: o.optString("doi").takeIf { it.startsWith("http") }
                    add(ReadableItem("oa:${o.optString("id")}", title, "$author ($year)", "OPEN-ACCESS PAPER", "Verified legal open-access research publication", oaUrl, null))
                }
            }
        }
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
                    val title = d.optString("title").ifBlank { id }
                    val creator = d.optString("creator").ifBlank { "Internet Archive" }
                    val desc = d.optString("description").replace(Regex("<[^>]*>"), " ").take(180).ifBlank { "Open Archive book / readable text" }
                    add(ReadableItem("ia_txt:$id", title, creator, "ARCHIVE TEXTS", desc, "https://archive.org/details/$id", null))
                }
            }
        }
    }

    suspend fun fetchReadableFullText(client: OkHttpClient, item: ReadableItem): Pair<String, String> = withContext(Dispatchers.IO) {
        val url = item.epubOrTextUrl ?: return@withContext (item.title to "${item.title}\nBy ${item.author}\n\n${item.summary}\n\nOpen in browser: ${item.openUrl.orEmpty()}")
        client.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (!r.isSuccessful) throw IllegalStateException("Reader fetch HTTP ${r.code}")
            val raw = r.body?.string().orEmpty()
            if (item.source == "OPEN-PEDIA") {
                val obj = JSONObject(raw)
                val extract = obj.optString("extract").ifBlank { item.summary }
                item.title to extract
            } else {
                item.title to raw.take(35_000)
            }
        }
    }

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
                        val clean = html.replace(styleRx, "")
                            .replace(Regex("</(p|div|h[1-6]|br|li)>", RegexOption.IGNORE_CASE), "\n")
                            .replace(tagRx, "")
                            .replace("&nbsp;", " ").replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'")
                            .replace(Regex("\n{3,}"), "\n\n").trim()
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
