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

package com.darkxvenom.itune.data.wrap

import android.content.Context
import android.util.Log
import com.darkxvenom.itune.data.timetravel.AlbumMetadataSanitizer
import com.darkxvenom.itune.data.timetravel.ListeningPersonality
import com.darkxvenom.itune.data.timetravel.TopAlbumStat
import com.darkxvenom.itune.data.timetravel.TopPlaylistStat
import com.darkxvenom.itune.data.timetravel.TopSongStat
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Persists generated yearly iTune Wrap snapshots directly inside phone storage
 * (`files/wraps/wrap_<year>.json`) so Wrap loads instantly offline and retains
 * every monthly, daily, artist, album, and aura milestone locally.
 */
object WrapStorage {

    private const val TAG = "WrapStorage"
    private const val PREFS_NAME = "itune_wrap_prefs"
    private const val KEY_AUTO_SHOWN_YEARS = "auto_shown_years"
    private const val KEY_SELECTED_THEME = "selected_theme"
    private const val DIR_NAME = "wraps"

    private fun wrapFile(context: Context, year: Int): File {
        val dir = File(context.applicationContext.filesDir, DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "wrap_$year.json")
    }

    fun saveWrap(context: Context, wrap: YearWrapData) {
        try {
            val file = wrapFile(context, wrap.year)
            val tmp = File(file.parentFile, "${file.name}.tmp")
            val json = encodeWrap(wrap).toString()
            tmp.writeText(json, Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(json, Charsets.UTF_8)
                tmp.delete()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save ${wrap.year} Wrap to phone storage", e)
        }
    }

    fun loadWrap(context: Context, year: Int): YearWrapData? {
        return try {
            val file = wrapFile(context, year)
            if (!file.exists() || file.length() == 0L) return null
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            decodeWrap(obj)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load $year Wrap from phone storage", e)
            null
        }
    }

    fun listStoredYears(context: Context): List<Int> {
        val dir = File(context.applicationContext.filesDir, DIR_NAME)
        if (!dir.exists()) return emptyList()
        return dir.listFiles()
            ?.mapNotNull { file ->
                Regex("^wrap_(\\d{4})\\.json$").matchEntire(file.name)?.groupValues?.getOrNull(1)?.toIntOrNull()
            }
            ?.sortedDescending()
            .orEmpty()
    }

    fun hasAutoShownYear(context: Context, year: Int): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val set = prefs.getStringSet(KEY_AUTO_SHOWN_YEARS, emptySet()).orEmpty()
        return set.contains(year.toString())
    }

    fun markAutoShownYear(context: Context, year: Int) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cur = prefs.getStringSet(KEY_AUTO_SHOWN_YEARS, emptySet()).orEmpty().toMutableSet()
        cur.add(year.toString())
        prefs.edit().putStringSet(KEY_AUTO_SHOWN_YEARS, cur).apply()
    }

    fun loadThemePreset(context: Context): WrapThemePreset {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val id = prefs.getString(KEY_SELECTED_THEME, null)
        return WrapThemePreset.entries.firstOrNull { it.id == id } ?: WrapThemePreset.CRIMSON_NOIR
    }

    fun saveThemePreset(context: Context, preset: WrapThemePreset) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SELECTED_THEME, preset.id).apply()
    }

    private fun encodeWrap(wrap: YearWrapData): JSONObject = JSONObject().apply {
        put("year", wrap.year)
        put("generatedAtMs", wrap.generatedAtMs)
        put("usesAllTimeFallback", wrap.usesAllTimeFallback)
        put("totalListeningSec", wrap.totalListeningSec)
        put("totalPlays", wrap.totalPlays)
        put("completedPlays", wrap.completedPlays)
        put("averageTrackSec", wrap.averageTrackSec)
        put("uniqueSongsCount", wrap.uniqueSongsCount)
        put("uniqueArtistsCount", wrap.uniqueArtistsCount)
        put("uniqueAlbumsCount", wrap.uniqueAlbumsCount)
        put("activeDaysCount", wrap.activeDaysCount)
        put("longestStreakDays", wrap.longestStreakDays)
        put("peakHour", wrap.peakHour)
        put("busiestDayName", wrap.busiestDayName)
        put("busiestDayMinutes", wrap.busiestDayMinutes)

        wrap.peakMonth?.let { put("peakMonth", encodeMonth(it)) }
        put("monthlyStats", JSONArray().apply {
            wrap.monthlyStats.forEach { put(encodeMonth(it)) }
        })
        wrap.peakDay?.let { day ->
            put("peakDay", JSONObject().apply {
                put("dateKey", day.dateKey)
                put("displayDate", day.displayDate)
                put("playCount", day.playCount)
                put("durationSec", day.durationSec)
                put("topSongTitle", day.topSongTitle ?: JSONObject.NULL)
                put("topSongArtist", day.topSongArtist ?: JSONObject.NULL)
                put("topSongArtwork", day.topSongArtwork ?: JSONObject.NULL)
            })
        }
        wrap.bingeRecord?.let { binge ->
            put("bingeRecord", JSONObject().apply {
                put("songId", binge.songId)
                put("songTitle", binge.songTitle)
                put("artistName", binge.artistName)
                put("artworkUrl", binge.artworkUrl ?: JSONObject.NULL)
                put("dayDisplay", binge.dayDisplay)
                put("playsInDay", binge.playsInDay)
                put("durationSecInDay", binge.durationSecInDay)
            })
        }

        put("hourlyActivity", JSONObject().apply { wrap.hourlyActivity.forEach { (k, v) -> put(k.toString(), v) } })
        put("hourlyDurationSec", JSONObject().apply { wrap.hourlyDurationSec.forEach { (k, v) -> put(k.toString(), v) } })
        put("dailyActivity", JSONObject().apply { wrap.dailyActivity.forEach { (k, v) -> put(k.toString(), v) } })
        put("dailyDurationSec", JSONObject().apply { wrap.dailyDurationSec.forEach { (k, v) -> put(k.toString(), v) } })

        put("topSongs", JSONArray().apply {
            wrap.topSongs.forEach { s ->
                put(JSONObject().apply {
                    put("rank", s.rank)
                    put("songId", s.songId)
                    put("title", s.title)
                    put("artist", s.artist)
                    put("artistId", s.artistId ?: JSONObject.NULL)
                    put("album", s.album ?: JSONObject.NULL)
                    put("albumId", s.albumId ?: JSONObject.NULL)
                    put("artworkUrl", s.artworkUrl ?: JSONObject.NULL)
                    put("playCount", s.playCount)
                    put("durationSec", s.durationSec)
                })
            }
        })
        put("topArtists", JSONArray().apply {
            wrap.topArtists.forEach { a ->
                put(JSONObject().apply {
                    put("rank", a.rank)
                    put("artistName", a.artistName)
                    put("artistId", a.artistId ?: JSONObject.NULL)
                    put("artworkUrl", a.artworkUrl ?: JSONObject.NULL)
                    put("playCount", a.playCount)
                    put("durationSec", a.durationSec)
                    put("uniqueSongCount", a.uniqueSongCount)
                    put("sharePercent", a.sharePercent)
                })
            }
        })
        put("topAlbums", JSONArray().apply {
            wrap.topAlbums.forEach { al ->
                put(JSONObject().apply {
                    put("rank", al.rank)
                    put("albumName", al.albumName)
                    put("artistName", al.artistName)
                    put("albumId", al.albumId ?: JSONObject.NULL)
                    put("artworkUrl", al.artworkUrl ?: JSONObject.NULL)
                    put("playCount", al.playCount)
                    put("durationSec", al.durationSec)
                })
            }
        })
        put("topPlaylists", JSONArray().apply {
            wrap.topPlaylists.forEach { p ->
                put(JSONObject().apply {
                    put("rank", p.rank)
                    put("playlistName", p.playlistName)
                    put("artworkUrl", p.artworkUrl ?: JSONObject.NULL)
                    put("playCount", p.playCount)
                    put("durationSec", p.durationSec)
                })
            }
        })
        put("personality", JSONObject().apply {
            put("title", wrap.personality.title)
            put("tagline", wrap.personality.tagline)
            put("description", wrap.personality.description)
            put("primaryColorHex", wrap.personality.primaryColorHex)
        })
        put("aura", JSONObject().apply {
            put("title", wrap.aura.title)
            put("subtitle", wrap.aura.subtitle)
            put("primaryHex", wrap.aura.primaryHex)
            put("secondaryHex", wrap.aura.secondaryHex)
            put("accentHex", wrap.aura.accentHex)
            put("traits", JSONArray(wrap.aura.traits))
        })
    }

    private fun encodeMonth(m: MonthlyWrapStat): JSONObject = JSONObject().apply {
        put("monthIndex", m.monthIndex)
        put("monthName", m.monthName)
        put("shortName", m.shortName)
        put("playCount", m.playCount)
        put("durationSec", m.durationSec)
        put("topSongTitle", m.topSongTitle ?: JSONObject.NULL)
        put("topSongArtist", m.topSongArtist ?: JSONObject.NULL)
        put("topSongArtwork", m.topSongArtwork ?: JSONObject.NULL)
        put("topArtistName", m.topArtistName ?: JSONObject.NULL)
        put("topArtistArtwork", m.topArtistArtwork ?: JSONObject.NULL)
    }

    private fun optNullStr(obj: JSONObject, key: String): String? =
        obj.optString(key, "").takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }

    private fun decodeMonth(obj: JSONObject): MonthlyWrapStat = MonthlyWrapStat(
        monthIndex = obj.optInt("monthIndex"),
        monthName = obj.optString("monthName"),
        shortName = obj.optString("shortName"),
        playCount = obj.optInt("playCount"),
        durationSec = obj.optLong("durationSec"),
        topSongTitle = optNullStr(obj, "topSongTitle"),
        topSongArtist = optNullStr(obj, "topSongArtist"),
        topSongArtwork = optNullStr(obj, "topSongArtwork"),
        topArtistName = optNullStr(obj, "topArtistName"),
        topArtistArtwork = optNullStr(obj, "topArtistArtwork"),
    )

    private fun decodeWrap(obj: JSONObject): YearWrapData {
        val monthly = buildList {
            val arr = obj.optJSONArray("monthlyStats")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(decodeMonth(it)) }
                }
            }
        }
        val peakMonth = obj.optJSONObject("peakMonth")?.let(::decodeMonth)
        val peakDay = obj.optJSONObject("peakDay")?.let { d ->
            PeakDayWrapStat(
                dateKey = d.optString("dateKey"),
                displayDate = d.optString("displayDate"),
                playCount = d.optInt("playCount"),
                durationSec = d.optLong("durationSec"),
                topSongTitle = optNullStr(d, "topSongTitle"),
                topSongArtist = optNullStr(d, "topSongArtist"),
                topSongArtwork = optNullStr(d, "topSongArtwork"),
            )
        }
        val binge = obj.optJSONObject("bingeRecord")?.let { b ->
            WrapBingeRecord(
                songId = b.optString("songId"),
                songTitle = b.optString("songTitle"),
                artistName = b.optString("artistName"),
                artworkUrl = optNullStr(b, "artworkUrl"),
                dayDisplay = b.optString("dayDisplay"),
                playsInDay = b.optInt("playsInDay"),
                durationSecInDay = b.optLong("durationSecInDay"),
            )
        }

        val hourlyActivity = mutableMapOf<Int, Int>().apply {
            obj.optJSONObject("hourlyActivity")?.let { jo ->
                jo.keys().forEach { k -> k.toIntOrNull()?.let { put(it, jo.optInt(k)) } }
            }
        }
        val hourlyDuration = mutableMapOf<Int, Long>().apply {
            obj.optJSONObject("hourlyDurationSec")?.let { jo ->
                jo.keys().forEach { k -> k.toIntOrNull()?.let { put(it, jo.optLong(k)) } }
            }
        }
        val dailyActivity = mutableMapOf<Int, Int>().apply {
            obj.optJSONObject("dailyActivity")?.let { jo ->
                jo.keys().forEach { k -> k.toIntOrNull()?.let { put(it, jo.optInt(k)) } }
            }
        }
        val dailyDuration = mutableMapOf<Int, Long>().apply {
            obj.optJSONObject("dailyDurationSec")?.let { jo ->
                jo.keys().forEach { k -> k.toIntOrNull()?.let { put(it, jo.optLong(k)) } }
            }
        }

        val topSongs = buildList {
            val arr = obj.optJSONArray("topSongs")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val s = arr.optJSONObject(i) ?: continue
                    val (cleanAlb, cleanAlbId) = AlbumMetadataSanitizer.sanitize(
                        optNullStr(s, "album"),
                        optNullStr(s, "albumId"),
                    )
                    add(
                        TopSongStat(
                            rank = s.optInt("rank", size + 1),
                            songId = s.optString("songId"),
                            title = s.optString("title"),
                            artist = s.optString("artist"),
                            artistId = optNullStr(s, "artistId"),
                            album = cleanAlb,
                            albumId = cleanAlbId,
                            artworkUrl = optNullStr(s, "artworkUrl"),
                            playCount = s.optInt("playCount"),
                            durationSec = s.optLong("durationSec"),
                        ),
                    )
                }
            }
        }

        val topArtists = buildList {
            val arr = obj.optJSONArray("topArtists")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val a = arr.optJSONObject(i) ?: continue
                    add(
                        WrapArtistStat(
                            rank = a.optInt("rank", size + 1),
                            artistName = a.optString("artistName"),
                            artistId = optNullStr(a, "artistId"),
                            artworkUrl = optNullStr(a, "artworkUrl"),
                            playCount = a.optInt("playCount"),
                            durationSec = a.optLong("durationSec"),
                            uniqueSongCount = a.optInt("uniqueSongCount", 1),
                            sharePercent = a.optInt("sharePercent", 0),
                        ),
                    )
                }
            }
        }

        val topAlbums = buildList {
            val arr = obj.optJSONArray("topAlbums")
            if (arr != null) {
                var r = 1
                for (i in 0 until arr.length()) {
                    val al = arr.optJSONObject(i) ?: continue
                    val (cleanName, cleanId) = AlbumMetadataSanitizer.sanitize(
                        optNullStr(al, "albumName"),
                        optNullStr(al, "albumId"),
                    )
                    if (cleanName == null) continue
                    add(
                        TopAlbumStat(
                            rank = r++,
                            albumName = cleanName,
                            artistName = al.optString("artistName"),
                            albumId = cleanId,
                            artworkUrl = optNullStr(al, "artworkUrl"),
                            playCount = al.optInt("playCount"),
                            durationSec = al.optLong("durationSec"),
                        ),
                    )
                }
            }
        }

        val topPlaylists = buildList {
            val arr = obj.optJSONArray("topPlaylists")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val p = arr.optJSONObject(i) ?: continue
                    add(
                        TopPlaylistStat(
                            rank = p.optInt("rank", size + 1),
                            playlistName = p.optString("playlistName"),
                            artworkUrl = optNullStr(p, "artworkUrl"),
                            playCount = p.optInt("playCount"),
                            durationSec = p.optLong("durationSec"),
                        ),
                    )
                }
            }
        }

        val personality = obj.optJSONObject("personality")?.let { p ->
            ListeningPersonality(
                title = p.optString("title", "The Deep Diver"),
                tagline = p.optString("tagline", "Focused & Intentional"),
                description = p.optString("description", ""),
                primaryColorHex = p.optLong("primaryColorHex", 0xFFFC3C44L),
            )
        } ?: ListeningPersonality("The Deep Diver", "Focused & Intentional", "", 0xFFFC3C44L)

        val aura = obj.optJSONObject("aura")?.let { au ->
            val traits = buildList {
                val arr = au.optJSONArray("traits")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            }
            WrapAura(
                title = au.optString("title", "Crimson Pulse"),
                subtitle = au.optString("subtitle", ""),
                primaryHex = au.optLong("primaryHex", 0xFFFC3C44L),
                secondaryHex = au.optLong("secondaryHex", 0xFF7928CAL),
                accentHex = au.optLong("accentHex", 0xFFFF9500L),
                traits = traits,
            )
        } ?: WrapAura(
            title = "Crimson Pulse",
            subtitle = "Intense & Atmospheric",
            primaryHex = 0xFFFC3C44L,
            secondaryHex = 0xFF7928CAL,
            accentHex = 0xFFFF9500L,
            traits = listOf("High Replay Loyalty"),
        )

        return YearWrapData(
            year = obj.optInt("year", WrapReleaseSchedule.ACTIVE_WRAP_YEAR),
            generatedAtMs = obj.optLong("generatedAtMs", System.currentTimeMillis()),
            usesAllTimeFallback = obj.optBoolean("usesAllTimeFallback", false),
            totalListeningSec = obj.optLong("totalListeningSec"),
            totalPlays = obj.optInt("totalPlays"),
            completedPlays = obj.optInt("completedPlays"),
            averageTrackSec = obj.optLong("averageTrackSec"),
            uniqueSongsCount = obj.optInt("uniqueSongsCount"),
            uniqueArtistsCount = obj.optInt("uniqueArtistsCount"),
            uniqueAlbumsCount = obj.optInt("uniqueAlbumsCount"),
            activeDaysCount = obj.optInt("activeDaysCount"),
            longestStreakDays = obj.optInt("longestStreakDays"),
            peakHour = obj.optInt("peakHour", 16),
            busiestDayName = obj.optString("busiestDayName", "Saturday"),
            busiestDayMinutes = obj.optLong("busiestDayMinutes"),
            peakMonth = peakMonth,
            monthlyStats = monthly,
            peakDay = peakDay,
            bingeRecord = binge,
            hourlyActivity = hourlyActivity,
            hourlyDurationSec = hourlyDuration,
            dailyActivity = dailyActivity,
            dailyDurationSec = dailyDuration,
            topSongs = topSongs,
            topArtists = topArtists,
            topAlbums = topAlbums,
            topPlaylists = topPlaylists,
            personality = personality,
            aura = aura,
        )
    }
}
