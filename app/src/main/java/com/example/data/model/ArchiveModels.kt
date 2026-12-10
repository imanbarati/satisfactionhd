package com.example.data.model

import androidx.compose.runtime.Immutable
import java.util.Locale

enum class AppLanguage(val code: String, val nativeLabel: String, val isRtl: Boolean) {
    ENGLISH("en", "English", false),
    MANDARIN("zh", "中文 (普通话)", false),
    FARSI("fa", "فارسی (Farsi)", true);
    companion object { fun fromCode(code: String?): AppLanguage = entries.firstOrNull { it.code == code } ?: ENGLISH }
}

enum class ArchiveCollection(val id: String, val label: String, val queryFilter: String, val subtitle: String) {
    ALL("all", "All Open Music", "(collection:etree OR collection:netlabels OR collection:audio_music OR collection:78rpm)", "Verified open-access audio collections"),
    LIVE_CONCERTS("etree", "Live Concerts", "collection:etree", "Audience & soundboard live concert tapes"),
    NETLABELS("netlabels", "Netlabels", "collection:netlabels", "Creative Commons electronic, indie & jazz"),
    VINTAGE_78("78rpm", "78rpm Vault", "collection:78rpm", "Digitized historic shellac disc masters"),
    CLASSICAL("classical", "Classical", "(collection:audio_music OR collection:opensource_audio) AND (subject:classical OR subject:orchestra OR subject:piano)", "Public-domain symphonies & chamber works"),
    AMBIENT("ambient", "Ambient & Synth", "(collection:netlabels OR collection:audio_music) AND (subject:ambient OR subject:electronic OR subject:experimental)", "Electronic, modular & soundscape releases"),
}

@Immutable
data class ArchiveRelease(
    val identifier: String,
    val title: String,
    val creator: String,
    val year: String?,
    val collection: String,
    val downloads: Long,
    val description: String?,
    val licenseUrl: String?,
) {
    val coverArtUrl: String get() = "https://archive.org/services/img/$identifier"
}

@Immutable
data class PlayableTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationSeconds: Double?,
    val streamUrl: String,
    val coverArtUrl: String?,
    val format: String,
    val fileSizeBytes: Long? = null,
    val bitrate: String? = null,
    val md5Checksum: String? = null,
    val archiveIdentifier: String? = null,
    val licenseUrl: String? = null,
    val isLocal: Boolean = false,
    val isLiveStream: Boolean = false,
    val isOfflineCached: Boolean = false,
    val isVideo: Boolean = false,
) {
    val supportsVideoSurface: Boolean
        get() = isVideo ||
            format.contains("VIDEO", true) || format.contains("MP4", true) ||
            format.contains("MKV", true) || format.contains("WEBM", true) ||
            format.contains("PEERTUBE", true) || format.contains("STREMIO", true) ||
            format.contains("HLS", true) ||
            VIDEO_EXTS.any { streamUrl.substringBefore('?').lowercase(Locale.US).endsWith(it) }

    companion object {
        private val VIDEO_EXTS = listOf(".mp4", ".mkv", ".webm", ".m4v", ".mov", ".ts", ".m3u8")
    }
}

@Immutable
data class ArchiveReleaseDetail(
    val release: ArchiveRelease,
    val tracks: List<PlayableTrack>,
    val sourceInfo: String?,
    val totalSizeBytes: Long,
    val availableFormats: List<String>,
)

@Immutable
data class CatalogRecording(
    val mbid: String,
    val title: String,
    val artist: String,
    val releaseTitle: String?,
    val releaseDate: String?,
    val durationMs: Long?,
    val score: Int,
    val tags: List<String>,
)

@Immutable
data class RadioStation(
    val stationUuid: String,
    val name: String,
    val streamUrl: String,
    val country: String?,
    val tags: List<String>,
    val codec: String,
    val bitrate: Int,
    val favicon: String?,
    val votes: Int,
) {
    fun toPlayableTrack(): PlayableTrack = PlayableTrack(
        id = "radio:$stationUuid",
        title = name,
        artist = country?.takeIf { it.isNotBlank() } ?: "Global Open Radio",
        album = tags.take(2).joinToString(" · ").ifBlank { "Live Broadcast" },
        durationSeconds = null,
        streamUrl = streamUrl,
        coverArtUrl = favicon?.takeIf { it.startsWith("http") },
        format = codec.ifBlank { "STREAM" }.uppercase(),
        bitrate = if (bitrate > 0) "$bitrate kbps" else null,
        isLiveStream = true,
    )
}

@Immutable
data class PeerTubeItem(
    val uuid: String,
    val title: String,
    val channelName: String,
    val host: String,
    val durationSeconds: Long,
    val views: Long,
    val thumbnailUrl: String?,
    val webUrl: String,
)

@Immutable
data class LyricsLine(val timestampMs: Long, val text: String)

@Immutable
data class TrackLyrics(
    val trackTitle: String,
    val artistName: String,
    val syncedLines: List<LyricsLine>,
    val plainLyrics: String?,
    val isInstrumental: Boolean = false,
)

@Immutable
data class UserPlaylist(val id: Long, val name: String, val trackCount: Int, val createdAtMillis: Long)

@Immutable
data class SoundSpaceProfile(
    val displayName: String = "EchoPulse Listener",
    val handle: String = "@echopulse_fan",
    val bio: String = "Spinning lossless open archives, NAS media, PeerTube streams, and late-night vinyl sessions.",
    val moodVibe: String = "Hi-Fi Night Drive",
    val anthemTitle: String = "",
    val anthemArtist: String = "",
    val anthemStreamUrl: String = "",
    val anthemCoverUrl: String = "",
    val totalPlaysCount: Int = 0,
)

enum class RepeatMode { OFF, ALL, ONE }

enum class EqPreset(val label: String, val bandGainsDb: List<Float>) {
    FLAT("Reference Flat", listOf(0f, 0f, 0f, 0f, 0f)),
    BASS_STUDIO("Bass Studio", listOf(6f, 3.5f, 0f, 1.5f, 2f)),
    VOCAL_CLARITY("Vocal Clarity", listOf(-2f, 0f, 4.5f, 3.5f, 1f)),
    ACOUSTIC_HALL("Acoustic Hall", listOf(2.5f, 1f, 0.5f, 2.5f, 4f)),
    LATE_NIGHT("Late Night", listOf(3f, 1.5f, -1f, 1f, 2.5f)),
    ELECTRONIC_PUNCH("Electronic Punch", listOf(5.5f, 2.5f, -1.5f, 3f, 5f)),
}

@Immutable
sealed interface SleepTimerState {
    data object Off : SleepTimerState
    data class Countdown(val remainingSeconds: Long) : SleepTimerState
    data object EndOfTrack : SleepTimerState
}

enum class VisualizerMode(val label: String) {
    SPECTRUM_WAVE("Spectrum Wave"),
    TAPE_REELS("Reel-to-Reel Deck"),
}

@Immutable
data class FmPresetSlot(
    val slot: Int,
    val frequencyMhz: Float,
    val stationName: String,
    val streamUrl: String,
    val country: String = "",
    val codec: String = "FM",
    val faviconUrl: String? = null,
) {
    fun toPlayableTrack(): PlayableTrack = PlayableTrack(
        id = "fm_preset:$slot:${streamUrl.hashCode()}",
        title = "${String.format(Locale.US, "%.1f", frequencyMhz)} FM · $stationName",
        artist = country.ifBlank { "FM Broadcast Preset #$slot" },
        album = "EchoPulse FM Tuner",
        durationSeconds = null,
        streamUrl = streamUrl,
        coverArtUrl = faviconUrl,
        format = codec.ifBlank { "FM" }.uppercase(),
        isLiveStream = true,
    )
}

@Immutable
data class PodcastShow(
    val id: String,
    val title: String,
    val author: String,
    val artworkUrl: String?,
    val feedUrl: String,
    val genre: String,
    val trackCount: Int,
)

@Immutable
data class PodcastEpisode(
    val id: String,
    val podcastTitle: String,
    val title: String,
    val description: String,
    val pubDate: String,
    val durationSeconds: Double?,
    val audioUrl: String,
    val artworkUrl: String?,
) {
    fun toPlayableTrack(): PlayableTrack = PlayableTrack(
        id = "podcast:$id",
        title = title,
        artist = podcastTitle,
        album = pubDate.ifBlank { "Podcast Episode" },
        durationSeconds = durationSeconds,
        streamUrl = audioUrl,
        coverArtUrl = artworkUrl,
        format = "PODCAST",
    )
}

enum class SatelliteGroup(val id: String, val celestrakGroup: String, val label: String, val subtitle: String) {
    STARLINK("starlink", "starlink", "Starlink", "SpaceX LEO broadband shell (~550 km)"),
    SMALLSAT("smallsat", "cubesat", "SmallSats", "CubeSats & open university nanosatellites"),
    STATIONS("stations", "stations", "Space Stations", "ISS (ZARYA), Tiangong & crewed orbiters"),
    AMATEUR("amateur", "amateur", "Ham Sats", "Amateur radio FM/SSB voice & APRS relays"),
    WEATHER("weather", "weather", "Weather Sats", "NOAA & Earth observation VHF/L-band sats"),
}

@Immutable
data class SatelliteObject(
    val noradId: Int,
    val name: String,
    val objectId: String,
    val epoch: String,
    val inclinationDeg: Double,
    val meanMotionRevPerDay: Double,
    val eccentricity: Double,
    val altitudeKm: Int,
    val orbitalPeriodMinutes: Double,
    val group: SatelliteGroup,
)

@Immutable
data class SatelliteAudioFeed(
    val id: String,
    val title: String,
    val subtitle: String,
    val streamUrl: String,
    val category: String,
    val frequencyMhz: String?,
) {
    fun toPlayableTrack(): PlayableTrack = PlayableTrack(
        id = "sat_audio:$id",
        title = title,
        artist = subtitle,
        album = frequencyMhz?.let { "$category · $it" } ?: category,
        durationSeconds = null,
        streamUrl = streamUrl,
        coverArtUrl = null,
        format = "SAT AUDIO",
        isLiveStream = true,
    )
}

@Immutable
data class RadioHardwareStatus(
    val wiredHeadsetConnected: Boolean = false,
    val bluetoothConnected: Boolean = false,
    val speakerOutputForced: Boolean = false,
    val activeAudioOutputLabel: String = "Phone Speaker",
    val networkTransportLabel: String = "Online",
    val isSatelliteTransport: Boolean = false,
    val hasSamsungFmApp: Boolean = false,
)

enum class ChartRegion(val code: String, val label: String) {
    US("us", "US Billboard"), GB("gb", "UK Official"), CN("cn", "China 中文"),
    KR("kr", "K-Pop KR"), JP("jp", "Japan JP"), DE("de", "Germany"),
    FR("fr", "France"), BR("br", "Brazil"), TR("tr", "Middle East / TR"),
}

enum class ChartKind(val feedPath: String, val label: String) {
    TOP_SONGS("topsongs", "Hot 50 Songs"),
    TOP_ALBUMS("topalbums", "Top 50 Albums"),
}

@Immutable
data class ChartEntry(
    val rank: Int,
    val id: String,
    val title: String,
    val artist: String,
    val genre: String,
    val releaseDate: String,
    val artworkUrl: String?,
    val previewAudioUrl: String?,
    val region: ChartRegion,
    val kind: ChartKind,
) {
    fun toPlayableTrack(): PlayableTrack? {
        val url = previewAudioUrl?.takeIf { it.startsWith("http") } ?: return null
        return PlayableTrack(
            id = "chart:${region.code}:${kind.feedPath}:$id",
            title = "#$rank · $title",
            artist = artist,
            album = "${region.label} · ${kind.label}",
            durationSeconds = 30.0,
            streamUrl = url,
            coverArtUrl = artworkUrl,
            format = "CHART",
        )
    }
}

// ---------------- Universal Media Suite Models (uBlock DNS, Home NAS, Open Stremio, PotPlayer/SoftSub) ----------------

enum class DnsProvider(val label: String, val dohUrl: String?) {
    ADGUARD_DOH("AdGuard AdBlock DoH", "https://dns.adguard-dns.com/resolve"),
    MULLVAD_DOH("Mullvad AdBlock DoH", "https://adblock.dns.mullvad.net/dns-query"),
    QUAD9_DOH("Quad9 Security DoH", "https://dns.quad9.net:5053/dns-query"),
    CLOUDFLARE_DOH("Cloudflare 1.1.1.1 DoH", "https://cloudflare-dns.com/dns-query"),
    SYSTEM("System DNS", null),
}

@Immutable
data class AdBlockStatus(
    val enabled: Boolean = true,
    val provider: DnsProvider = DnsProvider.ADGUARD_DOH,
    val blockedCount: Int = 0,
    val customBlockedDomains: List<String> = emptyList(),
    val lastBlockedHost: String? = null,
)

enum class NasServerKind(val label: String) {
    AUTO("Auto / HTTP & WebDAV"),
    WEBDAV("WebDAV Share"),
    JELLYFIN("Jellyfin / Emby"),
    SUBSONIC("Subsonic / Navidrome"),
}

@Immutable
data class NasDiscoveredHost(
    val name: String,
    val host: String,
    val port: Int,
    val serviceType: String,
    val baseUrl: String,
)

@Immutable
data class StremioAddonManifest(
    val id: String,
    val name: String,
    val description: String,
    val baseUrl: String,
    val catalogType: String,
    val catalogId: String,
)

@Immutable
data class StremioCatalogItem(
    val id: String,
    val type: String,
    val name: String,
    val posterUrl: String?,
    val description: String?,
    val addonBaseUrl: String,
)

enum class VideoAspectMode(val label: String, val aspectRatio: Float?) {
    FIT("Fit", null),
    RATIO_16_9("16:9", 16f / 9f),
    RATIO_4_3("4:3", 4f / 3f),
    CINEMA_21_9("21:9", 21f / 9f),
    FILL("Fill", 1.77f),
}

@Immutable
data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val isSign: Boolean = false,
)
