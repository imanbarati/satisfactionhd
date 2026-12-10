package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.AppLanguage
import com.example.data.model.FmPresetSlot
import com.example.data.model.PlayableTrack
import com.example.data.model.PodcastShow
import com.example.data.model.SoundSpaceProfile
import com.example.data.model.UserPlaylist
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

object VaultBucket {
    const val LOCAL = "LOCAL"; const val BOOKMARK = "BOOKMARK"; const val HISTORY = "HISTORY"; const val OFFLINE = "OFFLINE"
}

@Entity(tableName = "vault_tracks")
data class VaultTrackEntity(
    @PrimaryKey val compositeKey: String, val bucket: String, val trackId: String, val title: String,
    val artist: String, val album: String, val durationSeconds: Double?, val streamUrl: String,
    val coverArtUrl: String?, val format: String, val fileSizeBytes: Long?, val bitrate: String?,
    val md5Checksum: String?, val archiveIdentifier: String?, val licenseUrl: String?,
    val isLocal: Boolean, val isLiveStream: Boolean = false, val isOfflineCached: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis(),
) {
    fun toPlayableTrack() = PlayableTrack(trackId, title, artist, album, durationSeconds, streamUrl, coverArtUrl, format, fileSizeBytes, bitrate, md5Checksum, archiveIdentifier, licenseUrl, isLocal, isLiveStream, isOfflineCached)
    companion object {
        fun fromTrack(bucket: String, t: PlayableTrack) = VaultTrackEntity("$bucket::${t.id}", bucket, t.id, t.title, t.artist, t.album, t.durationSeconds, t.streamUrl, t.coverArtUrl, t.format, t.fileSizeBytes, t.bitrate, t.md5Checksum, t.archiveIdentifier, t.licenseUrl, t.isLocal, t.isLiveStream, t.isOfflineCached || bucket == VaultBucket.OFFLINE)
    }
}

@Entity(tableName = "playlists")
data class PlaylistEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0L, val name: String, val createdAtMillis: Long = System.currentTimeMillis())

@Entity(tableName = "playlist_tracks")
data class PlaylistTrackEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0L, val playlistId: Long, val trackId: String, val title: String,
    val artist: String, val album: String, val durationSeconds: Double?, val streamUrl: String,
    val coverArtUrl: String?, val format: String, val fileSizeBytes: Long?, val bitrate: String?,
    val md5Checksum: String?, val archiveIdentifier: String?, val licenseUrl: String?,
    val isLocal: Boolean, val isLiveStream: Boolean = false, val isOfflineCached: Boolean = false,
    val addedAtMillis: Long = System.currentTimeMillis(),
) {
    fun toPlayableTrack() = PlayableTrack(trackId, title, artist, album, durationSeconds, streamUrl, coverArtUrl, format, fileSizeBytes, bitrate, md5Checksum, archiveIdentifier, licenseUrl, isLocal, isLiveStream, isOfflineCached)
    companion object {
        fun fromTrack(playlistId: Long, t: PlayableTrack) = PlaylistTrackEntity(0L, playlistId, t.id, t.title, t.artist, t.album, t.durationSeconds, t.streamUrl, t.coverArtUrl, t.format, t.fileSizeBytes, t.bitrate, t.md5Checksum, t.archiveIdentifier, t.licenseUrl, t.isLocal, t.isLiveStream, t.isOfflineCached)
    }
}

data class PlaylistSummaryRow(val id: Long, val name: String, val createdAtMillis: Long, val trackCount: Int) {
    fun toDomain() = UserPlaylist(id, name, trackCount, createdAtMillis)
}

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_tracks WHERE bucket = :bucket ORDER BY updatedAtMillis DESC") fun observeTracksByBucket(bucket: String): Flow<List<VaultTrackEntity>>
    @Query("SELECT trackId FROM vault_tracks WHERE bucket = 'BOOKMARK'") fun observeBookmarkedIds(): Flow<List<String>>
    @Query("SELECT trackId FROM vault_tracks WHERE bucket = 'OFFLINE'") fun observeOfflineIds(): Flow<List<String>>
    @Query("SELECT * FROM vault_tracks WHERE bucket = 'OFFLINE' AND trackId = :trackId LIMIT 1") suspend fun getOfflineTrack(trackId: String): VaultTrackEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(entity: VaultTrackEntity)
    @Query("DELETE FROM vault_tracks WHERE bucket = :bucket AND trackId = :trackId") suspend fun deleteTrack(bucket: String, trackId: String)
    @Query("DELETE FROM vault_tracks WHERE bucket = :bucket") suspend fun clearBucket(bucket: String)
}

@Dao
interface PlaylistDao {
    @Query("SELECT p.id, p.name, p.createdAtMillis, COUNT(pt.rowId) AS trackCount FROM playlists p LEFT JOIN playlist_tracks pt ON p.id = pt.playlistId GROUP BY p.id ORDER BY p.createdAtMillis DESC")
    fun observePlaylists(): Flow<List<PlaylistSummaryRow>>
    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY addedAtMillis ASC") fun observeTracksForPlaylist(playlistId: Long): Flow<List<PlaylistTrackEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertPlaylist(playlist: PlaylistEntity): Long
    @Query("DELETE FROM playlists WHERE id = :playlistId") suspend fun deletePlaylist(playlistId: Long)
    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId") suspend fun deleteAllTracksInPlaylist(playlistId: Long)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertTrackIntoPlaylist(entity: PlaylistTrackEntity)
    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId") suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String)
}

@Database(entities = [VaultTrackEntity::class, PlaylistEntity::class, PlaylistTrackEntity::class], version = 2, exportSchema = false)
abstract class VaultDatabase : RoomDatabase() {
    abstract fun vaultDao(): VaultDao
    abstract fun playlistDao(): PlaylistDao
    companion object {
        @Volatile private var INSTANCE: VaultDatabase? = null
        fun getInstance(context: Context): VaultDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(context.applicationContext, VaultDatabase::class.java, "archive_sound_vault.db")
                .fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
        }
    }
}

private val Context.archivePrefs: DataStore<Preferences> by preferencesDataStore(name = "archive_sound_prefs")

class ArchivePreferences(private val context: Context) {
    private val kLossless = booleanPreferencesKey("prefer_lossless")
    private val kDark = booleanPreferencesKey("dark_theme")
    private val kLang = stringPreferencesKey("language_code")
    private val kName = stringPreferencesKey("profile_name")
    private val kHandle = stringPreferencesKey("profile_handle")
    private val kBio = stringPreferencesKey("profile_bio")
    private val kMood = stringPreferencesKey("profile_mood")
    private val kAnthemTitle = stringPreferencesKey("profile_anthem_title")
    private val kAnthemArtist = stringPreferencesKey("profile_anthem_artist")
    private val kAnthemUrl = stringPreferencesKey("profile_anthem_url")
    private val kAnthemCover = stringPreferencesKey("profile_anthem_cover")
    private val kPlays = intPreferencesKey("profile_total_plays")
    private val kFmPresets = stringPreferencesKey("fm_presets_json")
    private val kPodcasts = stringPreferencesKey("subscribed_podcasts_json")

    val preferLossless: Flow<Boolean> = context.archivePrefs.data.map { it[kLossless] ?: false }
    val isDarkTheme: Flow<Boolean> = context.archivePrefs.data.map { it[kDark] ?: true }
    val appLanguage: Flow<AppLanguage> = context.archivePrefs.data.map { AppLanguage.fromCode(it[kLang]) }
    val soundSpaceProfile: Flow<SoundSpaceProfile> = context.archivePrefs.data.map { p ->
        SoundSpaceProfile(
            displayName = p[kName] ?: "EchoPulse Listener", handle = p[kHandle] ?: "@echopulse_fan",
            bio = p[kBio] ?: "Spinning lossless open archives, NAS media, PeerTube streams, and late-night vinyl sessions.",
            moodVibe = p[kMood] ?: "Hi-Fi Night Drive", anthemTitle = p[kAnthemTitle] ?: "",
            anthemArtist = p[kAnthemArtist] ?: "", anthemStreamUrl = p[kAnthemUrl] ?: "",
            anthemCoverUrl = p[kAnthemCover] ?: "", totalPlaysCount = p[kPlays] ?: 0,
        )
    }

    val fmPresets: Flow<List<FmPresetSlot>> = context.archivePrefs.data.map { p ->
        parseJsonList(p[kFmPresets]) { o ->
            FmPresetSlot(o.getInt("slot"), o.getDouble("freq").toFloat(), o.getString("name"), o.getString("url"), o.optString("country", ""), o.optString("codec", "FM"), o.optString("favicon").takeIf { it.isNotBlank() })
        }.sortedBy { it.slot }
    }

    val subscribedPodcasts: Flow<List<PodcastShow>> = context.archivePrefs.data.map { p ->
        parseJsonList(p[kPodcasts]) { o ->
            PodcastShow(o.getString("id"), o.getString("title"), o.optString("author", ""), o.optString("artwork").takeIf { it.isNotBlank() }, o.getString("feedUrl"), o.optString("genre", "Podcast"), o.optInt("trackCount", 0))
        }
    }

    suspend fun setPreferLossless(v: Boolean) { context.archivePrefs.edit { it[kLossless] = v } }
    suspend fun setDarkTheme(v: Boolean) { context.archivePrefs.edit { it[kDark] = v } }
    suspend fun setAppLanguage(l: AppLanguage) { context.archivePrefs.edit { it[kLang] = l.code } }
    suspend fun incrementPlayCount() { context.archivePrefs.edit { it[kPlays] = (it[kPlays] ?: 0) + 1 } }
    suspend fun updateProfile(name: String, handle: String, bio: String, mood: String) {
        context.archivePrefs.edit {
            it[kName] = name.trim().ifBlank { "EchoPulse Listener" }
            it[kHandle] = handle.trim().ifBlank { "@echopulse_fan" }
            it[kBio] = bio.trim()
            it[kMood] = mood.trim().ifBlank { "Hi-Fi Night Drive" }
        }
    }

    suspend fun setProfileAnthem(t: PlayableTrack) {
        context.archivePrefs.edit {
            it[kAnthemTitle] = t.title; it[kAnthemArtist] = t.artist; it[kAnthemUrl] = t.streamUrl; it[kAnthemCover] = t.coverArtUrl.orEmpty()
        }
    }

    suspend fun saveFmPreset(p: FmPresetSlot) {
        context.archivePrefs.edit { prefs ->
            val next = JSONArray()
            val arr = runCatching { JSONArray(prefs[kFmPresets] ?: "[]") }.getOrDefault(JSONArray())
            for (i in 0 until arr.length()) arr.getJSONObject(i).takeIf { it.optInt("slot") != p.slot }?.let(next::put)
            next.put(JSONObject().put("slot", p.slot).put("freq", p.frequencyMhz.toDouble()).put("name", p.stationName).put("url", p.streamUrl).put("country", p.country).put("codec", p.codec).put("favicon", p.faviconUrl.orEmpty()))
            prefs[kFmPresets] = next.toString()
        }
    }

    suspend fun removeFmPreset(slot: Int) {
        context.archivePrefs.edit { prefs ->
            val next = JSONArray()
            val arr = runCatching { JSONArray(prefs[kFmPresets] ?: "[]") }.getOrDefault(JSONArray())
            for (i in 0 until arr.length()) arr.getJSONObject(i).takeIf { it.optInt("slot") != slot }?.let(next::put)
            prefs[kFmPresets] = next.toString()
        }
    }

    suspend fun togglePodcastSubscription(s: PodcastShow) {
        context.archivePrefs.edit { prefs ->
            val arr = runCatching { JSONArray(prefs[kPodcasts] ?: "[]") }.getOrDefault(JSONArray())
            val next = JSONArray(); var existed = false
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.optString("feedUrl") == s.feedUrl) existed = true else next.put(o)
            }
            if (!existed) next.put(JSONObject().put("id", s.id).put("title", s.title).put("author", s.author).put("artwork", s.artworkUrl.orEmpty()).put("feedUrl", s.feedUrl).put("genre", s.genre).put("trackCount", s.trackCount))
            prefs[kPodcasts] = next.toString()
        }
    }

    private inline fun <T> parseJsonList(raw: String?, mapper: (JSONObject) -> T): List<T> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { mapper(arr.getJSONObject(it)) }
        }.getOrDefault(emptyList())
    }
}
