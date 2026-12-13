package com.example.data.network

import com.example.data.model.ChartEntry
import com.example.data.model.ChartKind
import com.example.data.model.ChartRegion
import com.example.data.model.PlayableTrack
import com.example.data.model.PodcastEpisode
import com.example.data.model.PodcastShow
import com.example.data.model.SatelliteAudioFeed
import com.example.data.model.SatelliteGroup
import com.example.data.model.SatelliteObject
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Url
import java.io.StringReader
import kotlin.math.PI
import kotlin.math.cbrt
import kotlin.math.roundToInt

// ---------------- Internet Archive ----------------
@JsonClass(generateAdapter = true) data class ArchiveSearchResponse(val response: ArchiveSearchBody?)
@JsonClass(generateAdapter = true) data class ArchiveSearchBody(val numFound: Long = 0L, val docs: List<Map<String, Any?>> = emptyList())
@JsonClass(generateAdapter = true) data class ArchiveMetadataResponse(val server: String? = null, val dir: String? = null, val metadata: Map<String, Any?>? = null, val files: List<ArchiveFileDto>? = null)
@JsonClass(generateAdapter = true) data class ArchiveFileDto(
    val name: String? = null, val source: String? = null, val format: String? = null, val title: String? = null,
    val artist: String? = null, val creator: String? = null, val album: String? = null, val track: String? = null,
    val length: String? = null, val size: String? = null, val bitrate: String? = null, val md5: String? = null,
)

interface InternetArchiveApi {
    @GET("advancedsearch.php")
    suspend fun searchAudio(
        @Query("q") query: String,
        @Query("fl[]") fields: List<String> = listOf("identifier", "title", "creator", "year", "date", "collection", "downloads", "description", "licenseurl"),
        @Query("sort[]") sort: String = "downloads desc",
        @Query("rows") rows: Int = 30,
        @Query("page") page: Int = 1,
        @Query("output") output: String = "json",
    ): ArchiveSearchResponse

    @GET("metadata/{identifier}")
    suspend fun getItemMetadata(@Path("identifier") identifier: String): ArchiveMetadataResponse
}

// ---------------- MusicBrainz ----------------
@JsonClass(generateAdapter = true) data class MusicBrainzRecordingResponse(val count: Int = 0, val recordings: List<MusicBrainzRecordingDto> = emptyList())
@JsonClass(generateAdapter = true) data class MusicBrainzRecordingDto(
    val id: String, val title: String, val score: Int = 0, val length: Long? = null,
    @Json(name = "artist-credit") val artistCredit: List<MusicBrainzArtistCreditDto>? = null,
    val releases: List<MusicBrainzReleaseDto>? = null, val tags: List<MusicBrainzTagDto>? = null,
)
@JsonClass(generateAdapter = true) data class MusicBrainzArtistCreditDto(val name: String? = null, val joinphrase: String? = null, val artist: MusicBrainzArtistDto? = null)
@JsonClass(generateAdapter = true) data class MusicBrainzArtistDto(val name: String? = null)
@JsonClass(generateAdapter = true) data class MusicBrainzReleaseDto(val title: String? = null, val date: String? = null)
@JsonClass(generateAdapter = true) data class MusicBrainzTagDto(val name: String? = null, val count: Int = 0)

interface MusicBrainzApi {
    @GET("recording")
    suspend fun searchRecordings(@Query("query") query: String, @Query("fmt") format: String = "json", @Query("limit") limit: Int = 25): MusicBrainzRecordingResponse
}

// ---------------- Radio Browser & LRCLIB ----------------
@JsonClass(generateAdapter = true) data class RadioStationDto(
    val stationuuid: String = "", val name: String = "", @Json(name = "url_resolved") val urlResolved: String? = null,
    val url: String? = null, val country: String? = null, val tags: String? = null, val codec: String? = null,
    val bitrate: Int = 0, val favicon: String? = null, val votes: Int = 0,
)

interface RadioBrowserApi {
    @GET("stations/topvote/{limit}")
    suspend fun getTopStations(@Path("limit") limit: Int = 35, @Query("hidebroken") hideBroken: Boolean = true): List<RadioStationDto>

    @GET("stations/search")
    suspend fun searchStations(
        @Query("name") name: String? = null, @Query("tag") tag: String? = null,
        @Query("order") order: String = "votes", @Query("reverse") reverse: Boolean = true,
        @Query("limit") limit: Int = 35, @Query("hidebroken") hideBroken: Boolean = true,
    ): List<RadioStationDto>

    @GET
    suspend fun fetchStationsByUrl(@Url fullUrl: String): List<RadioStationDto>
}

@JsonClass(generateAdapter = true) data class LrcLibSearchItemDto(
    val id: Long = 0L, val trackName: String? = null, val artistName: String? = null, val albumName: String? = null,
    val duration: Double? = null, val instrumental: Boolean = false, val plainLyrics: String? = null, val syncedLyrics: String? = null,
)

interface LrcLibApi {
    @GET("search")
    suspend fun searchLyrics(@Query("track_name") trackName: String, @Query("artist_name") artistName: String? = null): List<LrcLibSearchItemDto>
}

// ---------------- PeerTube & M3U Parser ----------------
@JsonClass(generateAdapter = true) data class PeerTubeSearchResponse(val total: Int = 0, val data: List<PeerTubeVideoDto> = emptyList())
@JsonClass(generateAdapter = true) data class PeerTubeVideoDto(
    val uuid: String = "", val name: String = "", val duration: Long = 0L, val views: Long = 0L,
    val thumbnailUrl: String? = null, val url: String? = null, val channel: PeerTubeChannelDto? = null, val account: PeerTubeAccountDto? = null,
)
@JsonClass(generateAdapter = true) data class PeerTubeChannelDto(val displayName: String? = null, val host: String? = null)
@JsonClass(generateAdapter = true) data class PeerTubeAccountDto(val displayName: String? = null, val host: String? = null)
@JsonClass(generateAdapter = true) data class PeerTubeVideoDetailDto(
    val uuid: String = "", val name: String = "", val duration: Long = 0L,
    val streamingPlaylists: List<PeerTubeStreamingPlaylistDto>? = null, val files: List<PeerTubeFileDto>? = null,
)
@JsonClass(generateAdapter = true) data class PeerTubeStreamingPlaylistDto(val playlistUrl: String? = null, val files: List<PeerTubeFileDto>? = null)
@JsonClass(generateAdapter = true) data class PeerTubeFileDto(val fileUrl: String? = null, val fileDownloadUrl: String? = null, val size: Long? = null)

interface PeerTubeApi {
    @GET("api/v1/search/videos")
    suspend fun searchVideos(
        @Query("search") query: String,
        @Query("categoryOneOf") category: Int? = null,
        @Query("count") count: Int = 30,
        @Query("nsfw") nsfw: String = "false",
    ): PeerTubeSearchResponse

    @GET
    suspend fun searchVideosByUrl(@Url fullSearchUrl: String): PeerTubeSearchResponse

    @GET
    suspend fun getVideoDetails(@Url fullDetailUrl: String): PeerTubeVideoDetailDto
}

object M3uParser {
    private val logoRegex = Regex("""tvg-logo="([^"]+)"""")
    private val groupRegex = Regex("""group-title="([^"]+)"""")

    fun parse(rawContent: String, sourceLabel: String = "M3U Playlist"): List<PlayableTrack> {
        val result = mutableListOf<PlayableTrack>()
        var title: String? = null; var duration: Double? = null; var logo: String? = null; var group: String? = null
        for (line in rawContent.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }) {
            if (line.startsWith("#EXTINF", ignoreCase = true)) {
                val after = line.substringAfter(":", "")
                duration = after.substringBefore(",").trim().split(" ").firstOrNull()?.toDoubleOrNull()?.takeIf { it > 0.0 }
                title = after.substringAfter(",", "").trim().takeIf { it.isNotBlank() }
                logo = logoRegex.find(line)?.groupValues?.getOrNull(1)
                group = groupRegex.find(line)?.groupValues?.getOrNull(1)
            } else if (!line.startsWith("#") && (line.startsWith("http://") || line.startsWith("https://"))) {
                val rawTitle = title ?: line.substringAfterLast('/').substringBefore('?').ifBlank { "Stream ${result.size + 1}" }
                val parts = rawTitle.split(" - ", limit = 2)
                val ext = line.substringBefore('?').substringAfterLast('.', "STREAM").uppercase().take(6)
                result.add(
                    PlayableTrack(
                        id = "m3u:${line.hashCode()}",
                        title = if (parts.size == 2) parts[1].trim() else rawTitle,
                        artist = if (parts.size == 2) parts[0].trim() else (group ?: sourceLabel),
                        album = group ?: sourceLabel,
                        durationSeconds = duration,
                        streamUrl = line,
                        coverArtUrl = logo?.takeIf { it.startsWith("http") },
                        format = if (ext == "M3U8") "HLS" else ext,
                        isLiveStream = duration == null || ext == "M3U8",
                        isVideo = ext in listOf("MP4", "MKV", "WEBM", "M3U8", "TS"),
                    )
                )
                title = null; duration = null; logo = null; group = null
            }
        }
        return result
    }
}

// ---------------- Podcasts (iTunes + RSS 2.0) & Satellites (CelesTrak GP) & Global Charts ----------------
data class ItunesPodcastSearchResponse(@Json(name = "resultCount") val resultCount: Int = 0, @Json(name = "results") val results: List<ItunesPodcastDto> = emptyList())
data class ItunesPodcastDto(
    @Json(name = "collectionId") val collectionId: Long? = null, @Json(name = "collectionName") val collectionName: String? = null,
    @Json(name = "artistName") val artistName: String? = null, @Json(name = "artworkUrl600") val artworkUrl600: String? = null,
    @Json(name = "artworkUrl100") val artworkUrl100: String? = null, @Json(name = "feedUrl") val feedUrl: String? = null,
    @Json(name = "primaryGenreName") val primaryGenreName: String? = null, @Json(name = "trackCount") val trackCount: Int? = null,
) {
    fun toDomain(): PodcastShow? {
        val feed = feedUrl?.takeIf { it.startsWith("http://") || it.startsWith("https://") } ?: return null
        val name = collectionName?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return PodcastShow((collectionId ?: feed.hashCode().toLong()).toString(), name, artistName?.trim()?.ifBlank { "Independent Podcast" } ?: "Independent Podcast", artworkUrl600 ?: artworkUrl100, feed, primaryGenreName?.trim()?.ifBlank { "Podcast" } ?: "Podcast", trackCount ?: 0)
    }
}

interface ItunesPodcastApi {
    @GET("search")
    suspend fun searchPodcasts(@Query("term") term: String, @Query("media") media: String = "podcast", @Query("entity") entity: String = "podcast", @Query("limit") limit: Int = 25): ItunesPodcastSearchResponse
}

object PodcastRssParser {
    private val htmlTagRegex = Regex("<[^>]*>")
    private val multiSpaceRegex = Regex("\\s+")

    fun parseEpisodes(xmlContent: String, fallbackPodcastTitle: String, fallbackArtworkUrl: String?, maxEpisodes: Int = 40): Pair<String, List<PodcastEpisode>> {
        val episodes = mutableListOf<PodcastEpisode>()
        var channelTitle = fallbackPodcastTitle
        var channelImage = fallbackArtworkUrl
        runCatching {
            val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()
            parser.setInput(StringReader(xmlContent))
            var inItem = false; var inChanImg = false; var tag = ""
            var iTitle = ""; var iDesc = ""; var iDate = ""; var iUrl = ""; var iDur: Double? = null; var iImg: String? = null; var iGuid = ""
            var ev = parser.eventType
            while (ev != XmlPullParser.END_DOCUMENT && episodes.size < maxEpisodes) {
                when (ev) {
                    XmlPullParser.START_TAG -> {
                        tag = parser.name.orEmpty().lowercase()
                        when (tag) {
                            "item" -> { inItem = true; iTitle = ""; iDesc = ""; iDate = ""; iUrl = ""; iDur = null; iImg = null; iGuid = "" }
                            "image" -> if (!inItem) inChanImg = true
                            "enclosure" -> if (inItem) {
                                val u = parser.getAttributeValue(null, "url").orEmpty().trim()
                                val t = parser.getAttributeValue(null, "type").orEmpty().lowercase()
                                if (u.startsWith("http") && (t.isBlank() || t.contains("audio") || t.contains("mpeg") || u.contains(".mp3") || u.contains(".m4a"))) iUrl = u
                            }
                            "media:content" -> if (inItem && iUrl.isBlank()) {
                                val u = parser.getAttributeValue(null, "url").orEmpty().trim()
                                if (u.startsWith("http")) iUrl = u
                            }
                            "itunes:image" -> parser.getAttributeValue(null, "href")?.trim()?.takeIf { it.isNotBlank() }?.let { href ->
                                if (inItem) iImg = href else if (channelImage.isNullOrBlank()) channelImage = href
                            }
                        }
                    }
                    XmlPullParser.TEXT -> parser.text.orEmpty().trim().takeIf { it.isNotEmpty() }?.let { text ->
                        if (inItem) when (tag) {
                            "title" -> if (iTitle.isBlank()) iTitle = text
                            "description", "itunes:summary" -> if (iDesc.isBlank()) iDesc = text.replace(htmlTagRegex, " ").replace("&amp;", "&").replace("&quot;", "\"").replace("&nbsp;", " ").replace(multiSpaceRegex, " ").trim()
                            "pubdate" -> if (iDate.isBlank()) iDate = text.take(16)
                            "guid" -> if (iGuid.isBlank()) iGuid = text
                            "itunes:duration" -> if (iDur == null) iDur = parseDur(text)
                        } else if (inChanImg && tag == "url" && channelImage.isNullOrBlank()) channelImage = text
                        else if (!inChanImg && tag == "title" && channelTitle == fallbackPodcastTitle) channelTitle = text
                    }
                    XmlPullParser.END_TAG -> {
                        val end = parser.name.orEmpty().lowercase()
                        if (end == "image" && !inItem) inChanImg = false
                        else if (end == "item" && inItem) {
                            if (iUrl.isNotBlank() && iTitle.isNotBlank()) {
                                episodes.add(PodcastEpisode((iGuid.ifBlank { iUrl }).hashCode().toString(), channelTitle.ifBlank { fallbackPodcastTitle }, iTitle, iDesc.take(220), iDate, iDur, iUrl, iImg ?: channelImage))
                            }
                            inItem = false
                        }
                        tag = ""
                    }
                }
                ev = parser.next()
            }
        }
        return channelTitle to episodes
    }

    private fun parseDur(raw: String): Double? {
        raw.trim().toDoubleOrNull()?.let { return it }
        val p = raw.split(":").mapNotNull { it.trim().toDoubleOrNull() }
        return when (p.size) { 3 -> p[0] * 3600 + p[1] * 60 + p[2]; 2 -> p[0] * 60 + p[1]; else -> null }
    }
}

data class CelesTrakGpDto(
    @Json(name = "OBJECT_NAME") val objectName: String? = null, @Json(name = "OBJECT_ID") val objectId: String? = null,
    @Json(name = "EPOCH") val epoch: String? = null, @Json(name = "MEAN_MOTION") val meanMotion: Double? = null,
    @Json(name = "ECCENTRICITY") val eccentricity: Double? = null, @Json(name = "INCLINATION") val inclination: Double? = null,
    @Json(name = "NORAD_CAT_ID") val noradCatId: Int? = null,
) {
    fun toDomain(group: SatelliteGroup): SatelliteObject? {
        val name = objectName?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val norad = noradCatId ?: return null
        val mm = (meanMotion ?: 15.0).coerceAtLeast(0.1)
        val n = mm * 2.0 * PI / 86400.0
        val alt = (cbrt(398600.4418 / (n * n)) - 6371.0).roundToInt().coerceAtLeast(160)
        return SatelliteObject(norad, name, objectId.orEmpty(), epoch?.take(19)?.replace("T", " ") ?: "", inclination ?: 0.0, mm, eccentricity ?: 0.0, alt, 1440.0 / mm, group)
    }
}

interface CelesTrakApi {
    @GET("NORAD/elements/gp.php")
    suspend fun getGroupCatalog(@Query("GROUP") group: String, @Query("FORMAT") format: String = "json"): List<CelesTrakGpDto>
}

val OPEN_SATELLITE_AUDIO_FEEDS = listOf(
    SatelliteAudioFeed("somafm_mission_control", "NASA Mission Control Live Mix", "SomaFM · Historic & Live Spaceflight Comms", "https://ice1.somafm.com/missioncontrol-128-mp3", "SPACE COMMS", "S-Band / 145.800 MHz"),
    SatelliteAudioFeed("somafm_deep_space_one", "Deep Space One Telemetry Ambient", "SomaFM · Orbital Deep Space Broadcast", "https://ice1.somafm.com/deepspaceone-128-mp3", "DEEP SPACE", "X-Band / Ka-Band"),
    SatelliteAudioFeed("somafm_space_station", "Space Station Soma", "SomaFM · Mid-Tempo Orbital Soundscapes", "https://ice1.somafm.com/spacestation-128-mp3", "ORBITAL RADIO", "LEO Relay"),
    SatelliteAudioFeed("somafm_sf_police_scanner", "SF 10-33 & Radio Scanner Mix", "SomaFM · Live VHF Dispatch + Ambient", "https://ice1.somafm.com/scanner-128-mp3", "VHF SCANNER", "VHF / UHF"),
)

object ChartsFeedParser {
    fun buildUrl(region: ChartRegion, kind: ChartKind, limit: Int = 50): String =
        "https://itunes.apple.com/${region.code}/rss/${kind.feedPath}/limit=$limit/json"

    fun parse(jsonRaw: String, region: ChartRegion, kind: ChartKind): List<ChartEntry> {
        val entries = JSONObject(jsonRaw).optJSONObject("feed")?.optJSONArray("entry") ?: return emptyList()
        return buildList(entries.length()) {
            for (i in 0 until entries.length()) {
                val obj = entries.optJSONObject(i) ?: continue
                val title = obj.optJSONObject("im:name")?.optString("label")?.trim().orEmpty()
                if (title.isBlank()) continue
                val artist = obj.optJSONObject("im:artist")?.optString("label")?.trim().orEmpty().ifBlank { "Various Artists" }
                val id = obj.optJSONObject("id")?.optJSONObject("attributes")?.optString("im:id")?.takeIf { it.isNotBlank() } ?: "${region.code}_$i"
                val genre = obj.optJSONObject("category")?.optJSONObject("attributes")?.optString("label")?.takeIf { it.isNotBlank() } ?: "Music"
                val releaseDate = obj.optJSONObject("im:releaseDate")?.optJSONObject("attributes")?.optString("label").orEmpty()
                val images = obj.optJSONArray("im:image")
                val artwork = images?.takeIf { it.length() > 0 }?.optJSONObject(images.length() - 1)?.optString("label")?.replace("170x170", "400x400")
                var previewUrl: String? = null
                val links = obj.optJSONArray("link")
                if (links != null) for (j in 0 until links.length()) {
                    val attrs = links.optJSONObject(j)?.optJSONObject("attributes") ?: continue
                    if (attrs.optString("type").startsWith("audio/") && attrs.optString("href").startsWith("http")) {
                        previewUrl = attrs.optString("href"); break
                    }
                }
                add(ChartEntry(size + 1, id, title, artist, genre, releaseDate, artwork, previewUrl, region, kind))
            }
        }
    }
}
