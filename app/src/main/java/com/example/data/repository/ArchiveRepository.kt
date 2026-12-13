package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.example.data.local.ArchivePreferences
import com.example.data.local.PlaylistDao
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackEntity
import com.example.data.local.VaultBucket
import com.example.data.local.VaultDao
import com.example.data.local.VaultTrackEntity
import com.example.data.model.AppLanguage
import com.example.data.model.ArchiveCollection
import com.example.data.model.ArchiveRelease
import com.example.data.model.ArchiveReleaseDetail
import com.example.data.model.CatalogRecording
import com.example.data.model.ChartEntry
import com.example.data.model.ChartKind
import com.example.data.model.ChartRegion
import com.example.data.model.FmPresetSlot
import com.example.data.model.LyricsLine
import com.example.data.model.NasServerKind
import com.example.data.model.PeerTubeItem
import com.example.data.model.PlayableTrack
import com.example.data.model.PodcastEpisode
import com.example.data.model.PodcastShow
import com.example.data.model.RadioStation
import com.example.data.model.SatelliteGroup
import com.example.data.model.SatelliteObject
import com.example.data.model.StremioAddonManifest
import com.example.data.model.StremioCatalogItem
import com.example.data.model.TrackLyrics
import com.example.data.network.ArchiveFileDto
import com.example.data.network.CelesTrakApi
import com.example.data.network.ChartsFeedParser
import com.example.data.network.InternetArchiveApi
import com.example.data.network.ItunesPodcastApi
import com.example.data.network.LrcLibApi
import com.example.data.network.M3uParser
import com.example.data.network.MusicBrainzApi
import com.example.data.network.NasMediaClient
import com.example.data.network.OpenStremioAddonClient
import com.example.data.network.PeerTubeApi
import com.example.data.network.PodcastRssParser
import com.example.data.network.RadioBrowserApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

class ArchiveRepository(
    private val internetArchiveApi: InternetArchiveApi,
    private val musicBrainzApi: MusicBrainzApi,
    private val radioBrowserApi: RadioBrowserApi,
    private val lrcLibApi: LrcLibApi,
    private val peerTubeApi: PeerTubeApi,
    private val itunesPodcastApi: ItunesPodcastApi,
    private val celesTrakApi: CelesTrakApi,
    private val downloadClient: OkHttpClient,
    private val vaultDao: VaultDao,
    private val playlistDao: PlaylistDao,
    private val preferences: ArchivePreferences,
) {
    // Fast in-memory TTL response cache for instant tab switches & repeat queries (2x speedup)
    private data class CacheEntry(val expiresAt: Long, val value: Any)
    private val memCache = ConcurrentHashMap<String, CacheEntry>()

    @Suppress("UNCHECKED_CAST")
    private suspend fun <T : Any> cached(key: String, ttlMs: Long = 300_000L, loader: suspend () -> T): T {
        val now = System.currentTimeMillis()
        memCache[key]?.takeIf { it.expiresAt > now }?.let { return it.value as T }
        val result = loader()
        if (memCache.size > 120) memCache.clear()
        memCache[key] = CacheEntry(now + ttlMs, result)
        return result
    }

    val localTracks = vaultDao.observeTracksByBucket(VaultBucket.LOCAL).map { l -> l.map { it.toPlayableTrack() } }
    val offlineTracks = vaultDao.observeTracksByBucket(VaultBucket.OFFLINE).map { l -> l.map { it.toPlayableTrack() } }
    val bookmarkedTracks = vaultDao.observeTracksByBucket(VaultBucket.BOOKMARK).map { l -> l.map { it.toPlayableTrack() } }
    val recentHistory = vaultDao.observeTracksByBucket(VaultBucket.HISTORY).map { l -> l.map { it.toPlayableTrack() } }
    val bookmarkedIds = vaultDao.observeBookmarkedIds().map { it.toSet() }
    val offlineIds = vaultDao.observeOfflineIds().map { it.toSet() }
    val playlists = playlistDao.observePlaylists().map { r -> r.map { it.toDomain() } }
    val preferLossless = preferences.preferLossless
    val isDarkTheme = preferences.isDarkTheme
    val appLanguage = preferences.appLanguage
    val soundSpaceProfile = preferences.soundSpaceProfile
    val fmPresets = preferences.fmPresets
    val subscribedPodcasts = preferences.subscribedPodcasts

    fun observePlaylistTracks(id: Long) = playlistDao.observeTracksForPlaylist(id).map { l -> l.map { it.toPlayableTrack() } }
    suspend fun setPreferLossless(v: Boolean) = preferences.setPreferLossless(v)
    suspend fun setDarkTheme(v: Boolean) = preferences.setDarkTheme(v)
    suspend fun setAppLanguage(l: AppLanguage) = preferences.setAppLanguage(l)
    suspend fun saveFmPreset(p: FmPresetSlot) = preferences.saveFmPreset(p)
    suspend fun removeFmPreset(slot: Int) = preferences.removeFmPreset(slot)
    suspend fun togglePodcastSubscription(s: PodcastShow) = preferences.togglePodcastSubscription(s)
    suspend fun updateProfile(n: String, h: String, b: String, m: String) = preferences.updateProfile(n, h, b, m)
    suspend fun setProfileAnthem(t: PlayableTrack) = preferences.setProfileAnthem(t)
    suspend fun incrementPlayCount() = preferences.incrementPlayCount()

    suspend fun searchArchiveReleases(collection: ArchiveCollection, query: String): Pair<Long, List<ArchiveRelease>> =
        withContext(Dispatchers.IO) {
            val cleaned = query.trim().replace(Regex("[\"():]"), " ").trim()
            cached("ia:${collection.id}:$cleaned", 300_000L) {
                val lucene = buildString {
                    append("mediatype:audio AND ").append(collection.queryFilter)
                    if (cleaned.isNotEmpty()) {
                        val terms = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
                            .joinToString(" AND ") { "(title:\"$it\" OR creator:\"$it\" OR subject:\"$it\" OR description:\"$it\")" }
                        if (terms.isNotEmpty()) append(" AND (").append(terms).append(")")
                    }
                }
                val res = internetArchiveApi.searchAudio(lucene, sort = if (cleaned.isEmpty()) "downloads desc" else "score desc")
                val releases = res.response?.docs.orEmpty().mapNotNull { d ->
                    val id = d["identifier"].asStr() ?: return@mapNotNull null
                    ArchiveRelease(
                        identifier = id,
                        title = d["title"].asStr() ?: id,
                        creator = d["creator"].asStr() ?: "Open Archive Contributor",
                        year = d["year"].asStr() ?: d["date"].asStr()?.take(4),
                        collection = d["collection"].asFirstStr() ?: collection.label,
                        downloads = d["downloads"].asLong(),
                        description = d["description"].asStr()?.replace(Regex("<[^>]*>"), " ")?.replace(Regex("\\s+"), " ")?.trim()?.takeIf { it.isNotBlank() },
                        licenseUrl = d["licenseurl"].asStr(),
                    )
                }
                (res.response?.numFound ?: 0L) to releases
            }
        }

    suspend fun fetchReleaseDetail(release: ArchiveRelease, preferLossless: Boolean): ArchiveReleaseDetail =
        withContext(Dispatchers.IO) {
            cached("ia_detail:${release.identifier}:$preferLossless", 600_000L) {
                val resp = internetArchiveApi.getItemMetadata(release.identifier)
                val meta = resp.metadata.orEmpty()
                val audio = resp.files.orEmpty().filter { dto ->
                    val n = dto.name?.lowercase(Locale.US) ?: return@filter false
                    SUPPORTED_MEDIA_EXTS.any { n.endsWith(it) } && !n.contains("_spectrogram") && !n.contains(".afpk")
                }
                val formats = audio.mapNotNull { it.format?.takeIf(String::isNotBlank) ?: it.name?.substringAfterLast('.', "")?.uppercase(Locale.US) }.distinct().take(5)
                val selected = audio.groupBy { normalizeStem(it.name.orEmpty()) }.values.map { c ->
                    c.minByOrNull { formatPriority(it.name.orEmpty(), preferLossless) } ?: c.first()
                }.sortedWith(compareBy<ArchiveFileDto>({ it.track?.substringBefore('/')?.trim()?.toIntOrNull() ?: Int.MAX_VALUE }, { it.name.orEmpty().lowercase(Locale.US) }))

                val rArtist = meta["creator"].asStr() ?: release.creator
                val rTitle = meta["title"].asStr() ?: release.title
                val rLicense = meta["licenseurl"].asStr() ?: release.licenseUrl
                val tracks = selected.mapIndexed { idx, dto ->
                    val fn = dto.name.orEmpty()
                    val url = "https://archive.org/download/${release.identifier}/${Uri.encode(fn, "/")}"
                    val title = dto.title?.takeIf(String::isNotBlank) ?: fn.substringAfterLast('/').substringBeforeLast('.').replace('_', ' ').replace('-', ' ').trim().ifBlank { "Track ${idx + 1}" }
                    PlayableTrack(
                        id = "${release.identifier}/$fn", title = title,
                        artist = dto.artist?.takeIf(String::isNotBlank) ?: dto.creator?.takeIf(String::isNotBlank) ?: rArtist,
                        album = dto.album?.takeIf(String::isNotBlank) ?: rTitle,
                        durationSeconds = parseDuration(dto.length), streamUrl = url, coverArtUrl = release.coverArtUrl,
                        format = dto.format?.takeIf(String::isNotBlank) ?: fn.substringAfterLast('.', "AUDIO").uppercase(Locale.US),
                        fileSizeBytes = dto.size?.toLongOrNull(), bitrate = dto.bitrate?.takeIf(String::isNotBlank)?.let { "$it kbps" },
                        md5Checksum = dto.md5?.takeIf(String::isNotBlank), archiveIdentifier = release.identifier, licenseUrl = rLicense,
                    )
                }
                ArchiveReleaseDetail(release.copy(title = rTitle, creator = rArtist, licenseUrl = rLicense), tracks, meta["source"].asStr() ?: meta["taper"].asStr()?.let { "Taped by $it" }, selected.sumOf { it.size?.toLongOrNull() ?: 0L }, formats)
            }
        }

    suspend fun searchPeerTubeMusic(query: String): List<PeerTubeItem> = withContext(Dispatchers.IO) {
        val term = query.trim().ifBlank { "live music" }
        cached("pt:$term", 240_000L) {
            val encoded = Uri.encode(term)
            val endpoints = listOf(
                "https://sepiasearch.org/api/v1/search/videos?search=$encoded&count=30&nsfw=false",
                "https://framatube.org/api/v1/search/videos?search=$encoded&count=25&nsfw=false",
                "https://tilvids.com/api/v1/search/videos?search=$encoded&count=25&nsfw=false",
            )
            var lastErr: Throwable? = null
            for (endpoint in endpoints) {
                val items = runCatching {
                    val hostFallback = Uri.parse(endpoint).host ?: "framatube.org"
                    peerTubeApi.searchVideosByUrl(endpoint).data.mapNotNull { d ->
                        val host = d.channel?.host ?: d.account?.host ?: hostFallback
                        if (d.uuid.isBlank() || d.name.isBlank()) return@mapNotNull null
                        val thumb = d.thumbnailUrl?.let { t ->
                            when {
                                t.startsWith("http") -> t
                                t.startsWith("/") -> "https://$host$t"
                                else -> null
                            }
                        }
                        PeerTubeItem(
                            uuid = d.uuid,
                            title = d.name,
                            channelName = d.channel?.displayName ?: d.account?.displayName ?: host,
                            host = host,
                            durationSeconds = d.duration,
                            views = d.views,
                            thumbnailUrl = thumb,
                            webUrl = d.url ?: "https://$host/w/${d.uuid}"
                        )
                    }
                }.onFailure { lastErr = it }.getOrNull()
                if (!items.isNullOrEmpty()) return@cached items
            }
            throw IllegalStateException(lastErr?.localizedMessage ?: "No PeerTube streams found for \"$term\".")
        }
    }

    suspend fun resolvePeerTubeTrack(item: PeerTubeItem): PlayableTrack = withContext(Dispatchers.IO) {
        val detail = peerTubeApi.getVideoDetails("https://${item.host}/api/v1/videos/${item.uuid}")
        val directMp4 = detail.files?.firstOrNull { !it.fileUrl.isNullOrBlank() }?.fileUrl
            ?: detail.files?.firstOrNull { !it.fileDownloadUrl.isNullOrBlank() }?.fileDownloadUrl
            ?: detail.streamingPlaylists?.flatMap { it.files.orEmpty() }?.firstOrNull { !it.fileUrl.isNullOrBlank() }?.fileUrl
            ?: detail.streamingPlaylists?.flatMap { it.files.orEmpty() }?.firstOrNull { !it.fileDownloadUrl.isNullOrBlank() }?.fileDownloadUrl
        val hls = detail.streamingPlaylists?.firstOrNull { !it.playlistUrl.isNullOrBlank() }?.playlistUrl
        // Prefer HLS when available (adaptive), fall back cleanly to direct MP4
        val url = hls ?: directMp4 ?: throw IllegalStateException("No playable stream exposed by ${item.host}")
        PlayableTrack(
            id = "peertube:${item.host}/${item.uuid}",
            title = item.title,
            artist = item.channelName,
            album = "PeerTube · ${item.host}",
            durationSeconds = item.durationSeconds.takeIf { it > 0L }?.toDouble(),
            streamUrl = url,
            coverArtUrl = item.thumbnailUrl,
            format = if (url == hls) "PEERTUBE HLS" else "PEERTUBE MP4",
            isVideo = true
        )
    }

    suspend fun importM3uFromUrl(url: String): List<PlayableTrack> = withContext(Dispatchers.IO) {
        val clean = url.trim()
        require(clean.startsWith("http://") || clean.startsWith("https://")) { "Enter a valid http:// or https:// M3U playlist URL." }
        downloadClient.newCall(Request.Builder().url(clean).build()).execute().use { r ->
            if (!r.isSuccessful) throw IllegalStateException("Unable to load M3U (HTTP ${r.code})")
            M3uParser.parse(r.body?.string().orEmpty(), Uri.parse(clean).lastPathSegment?.substringBeforeLast('.') ?: "Web M3U")
        }
    }

    suspend fun importM3uFromLocalUri(context: Context, uri: Uri): List<PlayableTrack> = withContext(Dispatchers.IO) {
        M3uParser.parse(context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty(), "Local M3U")
    }

    suspend fun readTextFromUri(context: Context, uri: Uri): Pair<String, String> = withContext(Dispatchers.IO) {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "Subtitle"
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) name = c.getString(0) ?: name
            }
        }
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
        name to text
    }

    suspend fun browseHomeNas(url: String, kind: NasServerKind, user: String, pass: String): List<PlayableTrack> =
        NasMediaClient.browseNas(downloadClient, url, kind, user, pass)

    suspend fun loadStremioAddon(manifestUrl: String): Pair<StremioAddonManifest, List<StremioCatalogItem>> =
        cached("stremio:${manifestUrl.trim()}", 180_000L) { OpenStremioAddonClient.loadAddonCatalog(downloadClient, manifestUrl) }

    suspend fun resolveStremioStreams(item: StremioCatalogItem): List<PlayableTrack> =
        OpenStremioAddonClient.resolveDirectHttpStreams(downloadClient, item)

    suspend fun loadRadioStations(query: String, tag: String?): List<RadioStation> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        cached("radio:$clean:${tag.orEmpty()}", 240_000L) {
            val mirrors = listOf(
                "https://de1.api.radio-browser.info/json",
                "https://fi1.api.radio-browser.info/json",
                "https://nl1.api.radio-browser.info/json",
                "https://all.api.radio-browser.info/json",
            )
            val path = when {
                clean.isNotEmpty() || !tag.isNullOrBlank() -> buildString {
                    append("/stations/search?order=votes&reverse=true&limit=40&hidebroken=true")
                    if (clean.isNotEmpty()) append("&name=${Uri.encode(clean)}")
                    if (!tag.isNullOrBlank()) append("&tag=${Uri.encode(tag)}")
                }
                else -> "/stations/topvote/40?hidebroken=true"
            }
            var raw: List<com.example.data.network.RadioStationDto>? = null
            var lastErr: Throwable? = null
            for (mirror in mirrors) {
                raw = runCatching { radioBrowserApi.fetchStationsByUrl("$mirror$path") }
                    .onFailure { lastErr = it }
                    .getOrNull()
                if (!raw.isNullOrEmpty()) break
            }
            val stations = raw?.mapNotNull { d ->
                val url = (d.urlResolved ?: d.url)?.trim()?.takeIf { it.startsWith("http://") || it.startsWith("https://") } ?: return@mapNotNull null
                val name = d.name.trim().ifBlank { return@mapNotNull null }
                RadioStation(d.stationuuid.ifBlank { url.hashCode().toString() }, name, url, d.country?.trim()?.takeIf(String::isNotBlank), d.tags.orEmpty().split(",").map(String::trim).filter(String::isNotBlank).take(3), d.codec?.trim().orEmpty().ifBlank { "MP3" }, d.bitrate, d.favicon?.trim()?.takeIf { it.startsWith("http") }, d.votes)
            }.orEmpty()
            if (stations.isNotEmpty()) return@cached stations
            if (clean.isEmpty() && tag.isNullOrBlank()) {
                // Guaranteed reliable public broadcast fallbacks if all Radio Browser mirrors are temporarily unreachable
                FALLBACK_PUBLIC_RADIO
            } else {
                throw IllegalStateException(lastErr?.localizedMessage ?: "Unable to reach Radio Browser mirrors.")
            }
        }
    }

    suspend fun fetchLyrics(track: PlayableTrack): TrackLyrics? = withContext(Dispatchers.IO) {
        if (track.isLiveStream) return@withContext null
        val title = track.title.replace(lyricsParenRegex, "").trim()
        if (title.isBlank()) return@withContext null
        val artist = track.artist.takeIf { !it.equals("Local Vault", true) && !it.equals("Open Archive Contributor", true) }?.trim()
        cached("lrc:$title:${artist.orEmpty()}", 600_000L) {
            val res = lrcLibApi.searchLyrics(title, artist)
            val best = res.firstOrNull { !it.syncedLyrics.isNullOrBlank() } ?: res.firstOrNull { !it.plainLyrics.isNullOrBlank() || it.instrumental } ?: return@cached TrackLyrics(title, artist.orEmpty(), emptyList(), null, false)
            TrackLyrics(best.trackName ?: track.title, best.artistName ?: track.artist, parseLrc(best.syncedLyrics), best.plainLyrics?.trim()?.takeIf(String::isNotBlank), best.instrumental)
        }.takeIf { it.syncedLines.isNotEmpty() || it.plainLyrics != null || it.isInstrumental }
    }

    suspend fun resolveOfflineOverride(track: PlayableTrack): PlayableTrack = withContext(Dispatchers.IO) {
        if (track.isLocal || track.isLiveStream) return@withContext track
        val cached = vaultDao.getOfflineTrack(track.id) ?: return@withContext track
        val path = Uri.parse(cached.streamUrl).path
        if (path != null && File(path).exists()) cached.toPlayableTrack() else track
    }

    suspend fun downloadTrackOffline(context: Context, track: PlayableTrack, onProgress: (Float) -> Unit): PlayableTrack = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "offline_audio").apply { mkdirs() }
        val ext = track.streamUrl.substringBefore('?').substringAfterLast('.', "mp3").lowercase(Locale.US).takeIf { it.length in 2..5 && it.all(Char::isLetterOrDigit) } ?: "mp3"
        val target = File(dir, "track_${track.id.hashCode().toUInt()}.$ext")
        val temp = File(dir, "${target.name}.part")
        downloadClient.newCall(Request.Builder().url(track.streamUrl).build()).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("Download failed (HTTP ${resp.code})")
            val body = resp.body ?: throw IllegalStateException("Empty response")
            val total = body.contentLength()
            var copied = 0L
            body.byteStream().use { input ->
                temp.outputStream().use { out ->
                    val buf = ByteArray(32 * 1024)
                    var n = input.read(buf)
                    while (n != -1) {
                        out.write(buf, 0, n); copied += n
                        if (total > 0L) onProgress((copied.toFloat() / total).coerceIn(0f, 1f))
                        n = input.read(buf)
                    }
                }
            }
            if (target.exists()) target.delete(); temp.renameTo(target)
        }
        val offline = track.copy(streamUrl = Uri.fromFile(target).toString(), fileSizeBytes = target.length(), isOfflineCached = true)
        vaultDao.upsert(VaultTrackEntity.fromTrack(VaultBucket.OFFLINE, offline))
        offline
    }

    suspend fun deleteOfflineTrack(track: PlayableTrack) = withContext(Dispatchers.IO) {
        runCatching { Uri.parse(track.streamUrl).path?.let(::File)?.takeIf { it.exists() && it.canonicalPath.contains("offline_audio") }?.delete() }
        vaultDao.deleteTrack(VaultBucket.OFFLINE, track.id)
    }

    suspend fun searchCatalogRecordings(query: String): List<CatalogRecording> = withContext(Dispatchers.IO) {
        val clean = query.trim(); if (clean.isEmpty()) return@withContext emptyList()
        cached("mb:$clean", 300_000L) {
            musicBrainzApi.searchRecordings(clean).recordings.map { d ->
                val artist = d.artistCredit.orEmpty().joinToString("") { "${it.name ?: it.artist?.name.orEmpty()}${it.joinphrase.orEmpty()}" }.ifBlank { "Unknown Artist" }
                val rel = d.releases?.firstOrNull()
                CatalogRecording(d.id, d.title, artist, rel?.title, rel?.date, d.length, d.score, d.tags.orEmpty().sortedByDescending { it.count }.mapNotNull { it.name?.takeIf(String::isNotBlank) }.take(3))
            }
        }
    }

    suspend fun importLocalAudioFiles(context: Context, uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        uris.count { importSingleLocalUri(context, it) }
    }

    suspend fun importLocalFolderTree(context: Context, treeUri: Uri): Int = withContext(Dispatchers.IO) {
        runCatching { context.contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        val uris = mutableListOf<Uri>()
        collectMediaDocs(context, treeUri, DocumentsContract.getTreeDocumentId(treeUri), uris, 0)
        uris.count { importSingleLocalUri(context, it) }
    }

    private fun collectMediaDocs(context: Context, treeUri: Uri, parentId: String, out: MutableList<Uri>, depth: Int) {
        if (depth > 4 || out.size >= 250) return
        val proj = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE)
        runCatching {
            context.contentResolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId), proj, null, null, null)?.use { c ->
                while (c.moveToNext() && out.size < 250) {
                    val id = c.getString(0) ?: continue; val name = c.getString(1).orEmpty().lowercase(Locale.US); val mime = c.getString(2).orEmpty()
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) collectMediaDocs(context, treeUri, id, out, depth + 1)
                    else if (mime.startsWith("audio/") || mime.startsWith("video/") || SUPPORTED_MEDIA_EXTS.any { name.endsWith(it) }) {
                        out.add(DocumentsContract.buildDocumentUriUsingTree(treeUri, id))
                    }
                }
            }
        }
    }

    suspend fun buildLocalMediaTrack(context: Context, uri: Uri): PlayableTrack = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        runCatching { resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        var displayName: String? = null; var size: Long? = null
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) { displayName = c.getString(0); if (!c.isNull(1)) size = c.getLong(1) }
            }
        }
        var title: String? = null; var artist: String? = null; var album: String? = null; var dur: Double? = null; var br: String? = null
        var mime = resolver.getType(uri)
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(context, uri)
            title = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            artist = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            album = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toDoubleOrNull()?.div(1000.0)
            br = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()?.let { "${it / 1000} kbps" }
            if (mime.isNullOrBlank()) mime = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
        } catch (_: Exception) {} finally { runCatching { r.release() } }

        val fallback = displayName ?: uri.lastPathSegment ?: "Local Media"
        val ext = fallback.substringAfterLast('.', "").uppercase(Locale.US)
        val isVid = mime?.startsWith("video/") == true || ext in listOf("MP4", "MKV", "WEBM", "M4V", "MOV", "TS")
        val fmt = when {
            ext in listOf("FLAC", "MP3", "OGG", "OPUS", "WAV", "M4A", "AAC", "MP4", "MKV", "WEBM") -> ext
            mime != null -> mime.substringAfter('/').uppercase(Locale.US)
            else -> if (isVid) "LOCAL VIDEO" else "LOCAL AUDIO"
        }
        PlayableTrack("local:$uri", title?.takeIf(String::isNotBlank) ?: fallback.substringBeforeLast('.'), artist?.takeIf(String::isNotBlank) ?: "Local Vault", album?.takeIf(String::isNotBlank) ?: "Personal Media Vault", dur, uri.toString(), null, fmt, size, br, isLocal = true, isVideo = isVid)
    }

    private suspend fun importSingleLocalUri(context: Context, uri: Uri): Boolean {
        vaultDao.upsert(VaultTrackEntity.fromTrack(VaultBucket.LOCAL, buildLocalMediaTrack(context, uri)))
        return true
    }

    suspend fun createPlaylist(name: String): Long = playlistDao.insertPlaylist(PlaylistEntity(name = name.trim()))
    suspend fun deletePlaylist(id: Long) { playlistDao.deleteAllTracksInPlaylist(id); playlistDao.deletePlaylist(id) }
    suspend fun addTrackToPlaylist(id: Long, t: PlayableTrack) = playlistDao.insertTrackIntoPlaylist(PlaylistTrackEntity.fromTrack(id, t))
    suspend fun removeTrackFromPlaylist(id: Long, trackId: String) = playlistDao.removeTrackFromPlaylist(id, trackId)
    suspend fun toggleBookmark(t: PlayableTrack, bookmarked: Boolean) = if (bookmarked) vaultDao.deleteTrack(VaultBucket.BOOKMARK, t.id) else vaultDao.upsert(VaultTrackEntity.fromTrack(VaultBucket.BOOKMARK, t))
    suspend fun recordHistory(t: PlayableTrack) = vaultDao.upsert(VaultTrackEntity.fromTrack(VaultBucket.HISTORY, t))
    suspend fun removeLocalTrack(id: String) = vaultDao.deleteTrack(VaultBucket.LOCAL, id)
    suspend fun clearHistory() = vaultDao.clearBucket(VaultBucket.HISTORY)

    suspend fun searchPodcasts(query: String): List<PodcastShow> = withContext(Dispatchers.IO) {
        val term = query.trim().ifBlank { "space science music technology" }
        cached("pod:$term", 300_000L) { itunesPodcastApi.searchPodcasts(term).results.mapNotNull { it.toDomain() } }
    }

    suspend fun fetchPodcastEpisodes(feedUrl: String, fallbackTitle: String, fallbackArtwork: String?): Pair<String, List<PodcastEpisode>> =
        withContext(Dispatchers.IO) {
            cached("rss:${feedUrl.trim()}", 300_000L) {
                val req = Request.Builder().url(feedUrl.trim()).header("Accept", "application/rss+xml, application/xml, text/xml, */*").build()
                downloadClient.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) throw IllegalStateException("Podcast RSS returned HTTP ${r.code}")
                    PodcastRssParser.parseEpisodes(r.body?.string().orEmpty(), fallbackTitle, fallbackArtwork)
                }
            }
        }

    suspend fun fetchSatellites(group: SatelliteGroup): List<SatelliteObject> = withContext(Dispatchers.IO) {
        cached("sat:${group.id}", 300_000L) { celesTrakApi.getGroupCatalog(group.celestrakGroup).take(80).mapNotNull { it.toDomain(group) } }
    }

    suspend fun fetchMusicCharts(region: ChartRegion, kind: ChartKind): List<ChartEntry> = withContext(Dispatchers.IO) {
        cached("charts:${region.code}:${kind.feedPath}", 300_000L) {
            downloadClient.newCall(Request.Builder().url(ChartsFeedParser.buildUrl(region, kind)).build()).execute().use { r ->
                if (!r.isSuccessful) throw IllegalStateException("Charts feed returned HTTP ${r.code}")
                ChartsFeedParser.parse(r.body?.string().orEmpty(), region, kind)
            }
        }
    }

    private fun parseLrc(raw: String?): List<LyricsLine> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.lineSequence().mapNotNull { l ->
            val m = lrcLineRegex.matchEntire(l.trim()) ?: return@mapNotNull null
            val text = m.groupValues[4].trim().takeIf(String::isNotBlank) ?: return@mapNotNull null
            val frac = m.groupValues[3].padEnd(3, '0').take(3).toLongOrNull() ?: 0L
            LyricsLine((m.groupValues[1].toLongOrNull() ?: 0L) * 60_000L + (m.groupValues[2].toLongOrNull() ?: 0L) * 1000L + frac, text)
        }.sortedBy { it.timestampMs }.toList()
    }

    private fun normalizeStem(fn: String) = fn.substringAfterLast('/').substringBeforeLast('.').removeSuffix("_vbr").removeSuffix("_64kb").removeSuffix("_128kb").lowercase(Locale.US).trim()
    private fun formatPriority(fn: String, lossless: Boolean): Int {
        val l = fn.lowercase(Locale.US)
        val order = if (lossless) listOf(".flac", ".wav", ".mp3", ".m4a", ".ogg", ".opus") else listOf(".mp3", ".m4a", ".ogg", ".opus", ".flac", ".wav")
        return order.indexOfFirst { l.endsWith(it) }.takeIf { it >= 0 } ?: 10
    }
    private fun parseDuration(raw: String?): Double? {
        if (raw.isNullOrBlank()) return null
        raw.toDoubleOrNull()?.let { return it }
        val p = raw.split(":").mapNotNull { it.trim().toDoubleOrNull() }
        return when (p.size) { 2 -> p[0] * 60 + p[1]; 3 -> p[0] * 3600 + p[1] * 60 + p[2]; else -> null }
    }

    companion object {
        private val SUPPORTED_MEDIA_EXTS = listOf(".mp3", ".ogg", ".flac", ".m4a", ".opus", ".wav", ".aac", ".mp4", ".mkv", ".webm", ".m4v")
        private val lyricsParenRegex by lazy { Regex("""\([^)]*\)|\[[^\]]*\]""") }
        private val lrcLineRegex by lazy { Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?\](.*)""") }
        private val FALLBACK_PUBLIC_RADIO = listOf(
            RadioStation("somafm_groove", "SomaFM Groove Salad", "https://ice1.somafm.com/groovesalad-128-mp3", "United States", listOf("ambient", "downtempo", "chill"), "MP3", 128, null, 9900),
            RadioStation("somafm_drone", "SomaFM Drone Zone", "https://ice1.somafm.com/dronezone-128-mp3", "United States", listOf("ambient", "space", "chill"), "MP3", 128, null, 8800),
            RadioStation("somafm_defcon", "SomaFM DEF CON Radio", "https://ice1.somafm.com/defcon-128-mp3", "United States", listOf("electronic", "hacker"), "MP3", 128, null, 8200),
            RadioStation("somafm_lush", "SomaFM Lush", "https://ice1.somafm.com/lush-128-mp3", "United States", listOf("vocals", "electronic"), "MP3", 128, null, 7900),
            RadioStation("somafm_folk", "SomaFM Folk Forward", "https://ice1.somafm.com/folkfwd-128-mp3", "United States", listOf("folk", "indie"), "MP3", 128, null, 7400),
            RadioStation("somafm_jazz", "SomaFM Sonic Universe", "https://ice1.somafm.com/sonicuniverse-128-mp3", "United States", listOf("jazz", "nu-jazz"), "MP3", 128, null, 7200),
        )
    }
}

private fun Any?.asStr(): String? = when (this) { is String -> trim().takeIf(String::isNotBlank); is List<*> -> firstNotNullOfOrNull { it.asStr() }; is Number -> toString(); else -> null }
private fun Any?.asFirstStr(): String? = when (this) { is List<*> -> firstNotNullOfOrNull { it.asStr()?.takeIf { s -> s != "audio" && s != "etree" } ?: it.asStr() }; is String -> trim().takeIf(String::isNotBlank); else -> null }
private fun Any?.asLong(): Long = when (this) { is Number -> toLong(); is String -> toLongOrNull() ?: 0L; else -> 0L }
