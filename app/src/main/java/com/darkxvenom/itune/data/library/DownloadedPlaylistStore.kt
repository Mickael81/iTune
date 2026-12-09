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
import com.darkxvenom.itune.data.model.Song
import com.darkxvenom.itune.data.repository.DownloadedAudioRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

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
 * Tracks downloaded playlist metadata and track-to-filename associations so
 * Cache & Downloads -> Downloads -> Playlists can show playlists containing
 * downloaded tracks (and whole downloaded playlists) offline.
 */
internal object DownloadedPlaylistStore {
    private const val PREFS_NAME = "itune_downloaded_playlists"
    private const val KEY_PLAYLISTS = "downloaded_playlists_json"
    private const val KEY_TRACK_FILES = "downloaded_track_files_json"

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

    fun hasRecord(context: Context, playlistId: String): Boolean {
        ensureInit(context)
        val norm = normalizeId(playlistId)
        return _playlists.value.any { normalizeId(it.id) == norm }
    }

    fun cachePlaylistMetadata(
        context: Context,
        id: String,
        name: String,
        subtitle: String = "",
        thumbnailUrl: String? = null,
        songs: List<Song>,
        markWholeDownloaded: Boolean = false,
    ) {
        if (id.isBlank() || name.isBlank()) return
        ensureInit(context)
        val norm = normalizeId(id)
        val metaSongs = songs.distinctBy { it.videoId }.map { SavedSongMetadata.fromSong(it) }
        synchronized(this) {
            val current = _playlists.value
            val existing = current.firstOrNull { normalizeId(it.id) == norm }
            val mergedSongs = if (metaSongs.isNotEmpty()) metaSongs else existing?.songs.orEmpty()
            val updated = DownloadedPlaylistRecord(
                id = existing?.id ?: id,
                name = name.ifBlank { existing?.name ?: "Playlist" },
                subtitle = subtitle.ifBlank { existing?.subtitle.orEmpty() },
                thumbnailUrl = thumbnailUrl?.takeIf { it.isNotBlank() } ?: existing?.thumbnailUrl,
                songs = mergedSongs,
                isWholePlaylistDownloaded = (existing?.isWholePlaylistDownloaded == true) || markWholeDownloaded,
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
        cachePlaylistMetadata(
            context = context,
            id = id,
            name = name,
            subtitle = subtitle,
            thumbnailUrl = thumbnailUrl,
            songs = songs,
            markWholeDownloaded = true,
        )
    }

    fun buildDownloadedPlaylists(
        context: Context,
        entries: List<DownloadedAudioRepository.DownloadedAudioEntry>,
        userPlaylists: List<UserPlaylist>,
        savedPlaylists: List<SavedCollectionEntry>,
    ): List<DownloadedPlaylistItem> {
        ensureInit(context)
        val trackedByNorm = _playlists.value.associateBy { normalizeId(it.id) }
        val savedByNorm = savedPlaylists.associateBy { normalizeId(it.browseId) }
        val seenNormIds = HashSet<String>()
        val results = mutableListOf<DownloadedPlaylistItem>()

        fun addCandidate(
            id: String,
            name: String,
            subtitle: String,
            fallbackThumb: String?,
            songsMeta: List<SavedSongMetadata>,
            isWholeDownloaded: Boolean,
        ) {
            val norm = normalizeId(id)
            if (!seenNormIds.add(norm)) return

            val matchedSongs = mutableListOf<Song>()
            val seenMatched = HashSet<String>()
            songsMeta.forEach { meta ->
                val match = DownloadedAudioRepository.findMatchingEntry(
                    entries = entries,
                    title = meta.title,
                    artists = meta.artists,
                    recordedFileName = trackFileNames[meta.id],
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

            if (matchedSongs.isEmpty() && !isWholeDownloaded) return

            val artUrls = buildList {
                matchedSongs.mapNotNull { it.thumbnailUrl?.takeIf(String::isNotBlank) }.distinct().take(4).forEach(::add)
                if (isEmpty()) {
                    songsMeta.mapNotNull { it.thumbnailUrl.takeIf(String::isNotBlank) }.distinct().take(4).forEach(::add)
                }
                if (isEmpty() && !fallbackThumb.isNullOrBlank()) {
                    add(fallbackThumb)
                }
            }
            val totalBytes = matchedSongs.sumOf { it.localFileSizeBytes ?: 0L }
            results += DownloadedPlaylistItem(
                id = id,
                name = name,
                subtitle = subtitle,
                artworkUrls = artUrls,
                songs = matchedSongs,
                totalBytes = totalBytes,
                totalPlaylistTracks = songsMeta.size,
                isWholePlaylistDownloaded = isWholeDownloaded,
            )
        }

        // 1. User playlists (YouTube Music owned, Spotify, Local)
        userPlaylists.forEach { pl ->
            val norm = normalizeId(pl.id)
            val tracked = trackedByNorm[norm] ?: pl.ytPlaylistId?.let { trackedByNorm[normalizeId(it)] }
            val subtitle = when {
                pl.isSpotifyAccount -> "Spotify Playlist"
                pl.isGoogleAccount -> "YouTube Music"
                else -> "Local Playlist"
            }
            val songs = pl.songs.ifEmpty { tracked?.songs.orEmpty() }
            addCandidate(
                id = pl.id,
                name = pl.name,
                subtitle = subtitle,
                fallbackThumb = pl.leadArtwork ?: tracked?.thumbnailUrl,
                songsMeta = songs,
                isWholeDownloaded = tracked?.isWholePlaylistDownloaded == true,
            )
        }

        // 2. Tracked downloaded/cached playlists (saved playlists or any online playlist downloaded)
        _playlists.value.forEach { rec ->
            val norm = normalizeId(rec.id)
            val saved = savedByNorm[norm]
            addCandidate(
                id = rec.id,
                name = rec.name.ifBlank { saved?.title ?: "Playlist" },
                subtitle = rec.subtitle.ifBlank { saved?.subtitle ?: "Playlist" },
                fallbackThumb = rec.thumbnailUrl ?: saved?.thumbnailUrl,
                songsMeta = rec.songs,
                isWholeDownloaded = rec.isWholePlaylistDownloaded,
            )
        }

        return results
    }

    private fun normalizeId(id: String): String = id.removePrefix("VL")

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
