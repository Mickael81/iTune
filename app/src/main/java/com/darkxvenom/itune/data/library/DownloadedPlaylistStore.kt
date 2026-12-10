/*
 * Copyright (C) 2026 DxV Studio ~~ Dark
 *
 * Originally created by DxV Studio ~~ Dark.
 * Credits: DxV Studio, AirBeats, and Dark.
 *
 * This file is part of iTune and is licensed under the GNU General Public License v3.0 (GPL-3.0).
 * Any copying, modification, or redistribution of this code must strictly comply with the
 * terms of the project LICENSE file and retain full author credit.
 */

package com.darkxvenom.itune.data.library

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.data.model.Song
import com.darkxvenom.itune.data.repository.DownloadedAudioRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

@Immutable
data class TrackPlaylistSource(
    val id: String,
    val name: String,
    val subtitle: String = "",
    val thumbnailUrl: String? = null,
)

@Immutable
data class DownloadedPlaylistRecord(
    val id: String,
    val name: String,
    val subtitle: String = "",
    val thumbnailUrl: String? = null,
    val songs: List<SavedSongMetadata> = emptyList(),
    val isWholePlaylistDownloaded: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Immutable
data class PlaybackPlaylistOrigin(
    val id: String,
    val name: String,
    val subtitle: String,
    val thumbnailUrl: String? = null,
    val trackIds: Set<String> = emptySet(),
    val trackTitles: Set<String> = emptySet(),
) {
    fun containsTrack(track: MusicTrack): Boolean =
        track.id in trackIds ||
            (track.title.isNotBlank() && track.title.lowercase() in trackTitles)
}

@Immutable
data class DownloadedPlaylistItem(
    val id: String,
    val name: String,
    val subtitle: String,
    val artworkUrls: List<String>,
    val songs: List<Song>,
    val totalBytes: Long,
    val totalPlaylistTracks: Int,
    val isWholePlaylistDownloaded: Boolean,
)

/**
 * Tracks ONLY playlists where the user explicitly downloaded individual songs from that
 * playlist or downloaded the whole playlist. Never guesses or scans unrelated library playlists.
 */
internal object DownloadedPlaylistStore {
    private const val PREFS_NAME = "itune_downloaded_playlists_v2"
    private const val KEY_PLAYLISTS = "downloaded_playlists_v2_json"
    private const val KEY_TRACK_FILES = "downloaded_track_files_v2_json"

    @Volatile
    private var prefs: SharedPreferences? = null

    private val _playlists = MutableStateFlow<List<DownloadedPlaylistRecord>>(emptyList())
    val playlists: StateFlow<List<DownloadedPlaylistRecord>> = _playlists.asStateFlow()

    private val trackFileNames = ConcurrentHashMap<String, String>()

    fun ensureInit(context: Context) {
        if (prefs != null) return
        synchronized(this) {
            if (prefs != null) return
            val p = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs = p
            _playlists.value = decodePlaylists(p.getString(KEY_PLAYLISTS, null))
            decodeTrackFiles(p.getString(KEY_TRACK_FILES, null)).forEach { (k, v) ->
                trackFileNames[k] = v
            }
        }
    }

    fun recordTrackFileName(context: Context, trackId: String, fileName: String) {
        if (trackId.isBlank() || fileName.isBlank()) return
        ensureInit(context)
        synchronized(this) {
            trackFileNames[trackId] = fileName
            persistTrackFilesLocked()
        }
    }

    fun recordPlaylistTrackDownload(
        context: Context,
        playlistId: String,
        playlistName: String,
        subtitle: String = "",
        thumbnailUrl: String? = null,
        track: MusicTrack,
    ) {
        if (playlistId.isBlank() || playlistName.isBlank()) return
        ensureInit(context)
        val norm = normalizeId(playlistId)
        val trackMeta = SavedSongMetadata.fromTrack(track)
        synchronized(this) {
            val current = _playlists.value
            val existing = current.firstOrNull { normalizeId(it.id) == norm }
            val mergedSongs = LinkedHashMap<String, SavedSongMetadata>().apply {
                existing?.songs?.forEach { put(it.id, it) }
                put(trackMeta.id, trackMeta)
            }.values.toList()
            val updated = DownloadedPlaylistRecord(
                id = existing?.id ?: playlistId,
                name = playlistName.ifBlank { existing?.name ?: "Playlist" },
                subtitle = subtitle.ifBlank { existing?.subtitle.orEmpty() },
                thumbnailUrl = thumbnailUrl?.takeIf { it.isNotBlank() } ?: existing?.thumbnailUrl ?: track.thumbnailUrl,
                songs = mergedSongs,
                isWholePlaylistDownloaded = existing?.isWholePlaylistDownloaded == true,
                updatedAtMs = System.currentTimeMillis(),
            )
            val next = listOf(updated) + current.filterNot { normalizeId(it.id) == norm }
            _playlists.value = next
            persistPlaylistsLocked(next)
        }
    }

    fun recordWholePlaylistDownload(
        context: Context,
        id: String,
        name: String,
        subtitle: String = "",
        thumbnailUrl: String? = null,
        songs: List<Song>,
    ) {
        if (id.isBlank() || name.isBlank() || songs.isEmpty()) return
        ensureInit(context)
        val norm = normalizeId(id)
        val metaSongs = songs.distinctBy { it.videoId }.map { SavedSongMetadata.fromSong(it) }
        synchronized(this) {
            val current = _playlists.value
            val existing = current.firstOrNull { normalizeId(it.id) == norm }
            val mergedSongs = LinkedHashMap<String, SavedSongMetadata>().apply {
                metaSongs.forEach { put(it.id, it) }
                existing?.songs?.forEach { if (it.id !in this) put(it.id, it) }
            }.values.toList()
            val updated = DownloadedPlaylistRecord(
                id = existing?.id ?: id,
                name = name.ifBlank { existing?.name ?: "Playlist" },
                subtitle = subtitle.ifBlank { existing?.subtitle.orEmpty() },
                thumbnailUrl = thumbnailUrl?.takeIf { it.isNotBlank() } ?: existing?.thumbnailUrl,
                songs = mergedSongs,
                isWholePlaylistDownloaded = true,
                updatedAtMs = System.currentTimeMillis(),
            )
            val next = listOf(updated) + current.filterNot { normalizeId(it.id) == norm }
            _playlists.value = next
            persistPlaylistsLocked(next)
        }
    }

    fun buildDownloadedPlaylists(
        context: Context,
        entries: List<DownloadedAudioRepository.DownloadedAudioEntry>,
    ): List<DownloadedPlaylistItem> {
        ensureInit(context)
        return buildItemsFromRecords(
            records = _playlists.value,
            entries = entries,
            recordedFileNames = trackFileNames,
        )
    }

    internal fun buildItemsFromRecords(
        records: List<DownloadedPlaylistRecord>,
        entries: List<DownloadedAudioRepository.DownloadedAudioEntry>,
        recordedFileNames: Map<String, String> = emptyMap(),
    ): List<DownloadedPlaylistItem> {
        if (records.isEmpty() || entries.isEmpty()) return emptyList()
        val seenNormIds = HashSet<String>()
        val results = mutableListOf<Pair<Long, DownloadedPlaylistItem>>()

        records.sortedByDescending { it.updatedAtMs }.forEach { rec ->
            val norm = normalizeId(rec.id)
            if (norm.isBlank() || !seenNormIds.add(norm)) return@forEach

            val matchedSongs = mutableListOf<Song>()
            val seenMatched = HashSet<String>()
            rec.songs.forEach { meta ->
                val match = DownloadedAudioRepository.findMatchingEntry(
                    entries = entries,
                    title = meta.title,
                    artists = meta.artists,
                    recordedFileName = recordedFileNames[meta.id],
                ) ?: return@forEach
                val dedupeKey = match.song.localUri ?: meta.id
                if (!seenMatched.add(dedupeKey)) return@forEach
                val baseSong = meta.toSong()
                matchedSongs += baseSong.copy(
                    thumbnailUrl = match.song.thumbnailUrl ?: baseSong.thumbnailUrl,
                    localUri = match.song.localUri,
                    downloadFormat = match.song.downloadFormat,
                    localDateAddedSeconds = match.song.localDateAddedSeconds,
                    localFileSizeBytes = match.song.localFileSizeBytes,
                )
            }

            if (matchedSongs.isEmpty()) return@forEach

            val artUrls = buildList {
                matchedSongs.mapNotNull { it.thumbnailUrl?.takeIf(String::isNotBlank) }.distinct().take(4).forEach(::add)
                if (isEmpty() && !rec.thumbnailUrl.isNullOrBlank()) {
                    add(rec.thumbnailUrl)
                }
            }
            val totalBytes = matchedSongs.sumOf { it.localFileSizeBytes ?: 0L }
            results += rec.updatedAtMs to DownloadedPlaylistItem(
                id = rec.id,
                name = rec.name,
                subtitle = rec.subtitle,
                artworkUrls = artUrls,
                songs = matchedSongs,
                totalBytes = totalBytes,
                totalPlaylistTracks = rec.songs.size,
                isWholePlaylistDownloaded = rec.isWholePlaylistDownloaded,
            )
        }

        return results
            .sortedByDescending { it.first }
            .map { it.second }
    }

    internal fun normalizeId(id: String): String =
        id.trim()
            .removePrefix("yt_")
            .removePrefix("VL")

    private fun persistPlaylistsLocked(items: List<DownloadedPlaylistRecord>) {
        val arr = JSONArray()
        items.forEach { rec ->
            val songsArr = JSONArray()
            rec.songs.forEach { s ->
                songsArr.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("title", s.title)
                        put("artists", s.artists)
                        put("artistId", s.artistId ?: JSONObject.NULL)
                        put("album", s.album ?: JSONObject.NULL)
                        put("albumId", s.albumId ?: JSONObject.NULL)
                        put("thumbnailUrl", s.thumbnailUrl)
                        put("durationSec", s.durationSec)
                        put("isVideo", s.isVideo)
                        put("addedAtMs", s.addedAtMs)
                        put("isExplicit", s.isExplicit)
                    },
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", rec.id)
                    put("name", rec.name)
                    put("subtitle", rec.subtitle)
                    put("thumbnailUrl", rec.thumbnailUrl ?: JSONObject.NULL)
                    put("isWholePlaylistDownloaded", rec.isWholePlaylistDownloaded)
                    put("updatedAtMs", rec.updatedAtMs)
                    put("songs", songsArr)
                },
            )
        }
        prefs?.edit()?.putString(KEY_PLAYLISTS, arr.toString())?.apply()
    }

    private fun decodePlaylists(raw: String?): List<DownloadedPlaylistRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val name = o.optString("name").takeIf { it.isNotBlank() } ?: continue
                    val songsArr = o.optJSONArray("songs")
                    val songs = buildList {
                        if (songsArr != null) {
                            for (j in 0 until songsArr.length()) {
                                val so = songsArr.optJSONObject(j) ?: continue
                                val sid = so.optString("id").takeIf { it.isNotBlank() } ?: continue
                                add(
                                    SavedSongMetadata(
                                        id = sid,
                                        title = so.optString("title"),
                                        artists = so.optString("artists"),
                                        artistId = so.optString("artistId").ifBlank { null },
                                        album = so.optString("album").ifBlank { null },
                                        albumId = so.optString("albumId").ifBlank { null },
                                        thumbnailUrl = so.optString("thumbnailUrl"),
                                        durationSec = so.optLong("durationSec", 0L),
                                        isVideo = so.optBoolean("isVideo", false),
                                        addedAtMs = so.optLong("addedAtMs", 0L),
                                        isExplicit = so.optBoolean("isExplicit", false),
                                    ),
                                )
                            }
                        }
                    }
                    add(
                        DownloadedPlaylistRecord(
                            id = id,
                            name = name,
                            subtitle = o.optString("subtitle"),
                            thumbnailUrl = o.optString("thumbnailUrl").ifBlank { null },
                            songs = songs,
                            isWholePlaylistDownloaded = o.optBoolean("isWholePlaylistDownloaded", false),
                            updatedAtMs = o.optLong("updatedAtMs", 0L),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun persistTrackFilesLocked() {
        val obj = JSONObject()
        trackFileNames.forEach { (k, v) -> obj.put(k, v) }
        prefs?.edit()?.putString(KEY_TRACK_FILES, obj.toString())?.apply()
    }

    private fun decodeTrackFiles(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optString(k)
                    if (k.isNotBlank() && v.isNotBlank()) put(k, v)
                }
            }
        }.getOrDefault(emptyMap())
    }
}
