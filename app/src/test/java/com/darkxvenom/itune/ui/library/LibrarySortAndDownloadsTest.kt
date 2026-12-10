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

package com.darkxvenom.itune.ui.library

import com.darkxvenom.itune.backend.AudioDownloader
import com.darkxvenom.itune.data.library.DownloadedPlaylistRecord
import com.darkxvenom.itune.data.library.DownloadedPlaylistStore
import com.darkxvenom.itune.data.library.SavedSongMetadata
import com.darkxvenom.itune.data.model.Song
import com.darkxvenom.itune.data.repository.DownloadedAudioRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarySortAndDownloadsTest {

    @Test
    fun sortLibrarySongs_defaultPreservesExactYoutubeOrder() {
        val songs = listOf(
            SavedSongMetadata(id = "v1", title = "Zebra", artists = "Beta", addedAtMs = 100L),
            SavedSongMetadata(id = "v2", title = "Alpha", artists = "Gamma", addedAtMs = 300L),
            SavedSongMetadata(id = "v3", title = "Middle", artists = "Alpha", addedAtMs = 200L),
        )

        val defaultSorted = sortLibrarySongs(songs, LibrarySongSort.DEFAULT)
        assertEquals(listOf("v1", "v2", "v3"), defaultSorted.map { it.id })

        val recentSorted = sortLibrarySongs(songs, LibrarySongSort.RECENT)
        assertEquals(listOf("v2", "v3", "v1"), recentSorted.map { it.id })

        val titleSorted = sortLibrarySongs(songs, LibrarySongSort.TITLE_ASC)
        assertEquals(listOf("v2", "v3", "v1"), titleSorted.map { it.id })

        val artistSorted = sortLibrarySongs(songs, LibrarySongSort.ARTIST_ASC)
        assertEquals(listOf("v3", "v1", "v2"), artistSorted.map { it.id })
    }

    @Test
    fun matchesDownloadedFileName_matchesStandardDownloaderFilenames() {
        assertTrue(
            AudioDownloader.matchesDownloadedFileName(
                title = "Sahiba",
                artists = "Aditya Rikhari",
                fileName = "Sahiba - Aditya Rikhari [256kbps].m4a",
            ),
        )
        assertFalse(
            AudioDownloader.matchesDownloadedFileName(
                title = "Sahiba",
                artists = "Aditya Rikhari",
                fileName = "Jhol - Maanu [256kbps].m4a",
            ),
        )
    }

    @Test
    fun findMatchingEntry_matchesRecordedAndNormalizedPlaylistSongs() {
        val songA = Song(
            videoId = "d1",
            title = "Jhol",
            artist = "Maanu",
            thumbnailUrl = null,
            localUri = "content://downloads/1",
        )
        val songB = Song(
            videoId = "d2",
            title = "Sahiba (Official Audio)",
            artist = "Aditya Rikhari, Ankita",
            thumbnailUrl = null,
            localUri = "content://downloads/2",
        )
        val entries = listOf(
            DownloadedAudioRepository.DownloadedAudioEntry(songA, "Jhol - Maanu [256kbps].m4a"),
            DownloadedAudioRepository.DownloadedAudioEntry(songB, "Sahiba (Official Audio) - Aditya Rikhari [256kbps].webm"),
        )

        val matchedNormalized = DownloadedAudioRepository.findMatchingEntry(
            entries = entries,
            title = "Sahiba",
            artists = "Aditya Rikhari",
        )
        assertEquals("d2", matchedNormalized?.song?.videoId)

        val matchedRecorded = DownloadedAudioRepository.findMatchingEntry(
            entries = entries,
            title = "Different Display Title",
            artists = "Unknown",
            recordedFileName = "Jhol - Maanu [256kbps].m4a",
        )
        assertEquals("d1", matchedRecorded?.song?.videoId)
    }

    @Test
    fun downloadedPlaylistStore_buildsOnlyExplicitPlaylistSongsAndNormalizesIds() {
        assertEquals("PL123", DownloadedPlaylistStore.normalizeId("VLPL123"))
        assertEquals("PL123", DownloadedPlaylistStore.normalizeId("yt_PL123"))

        val entry1 = DownloadedAudioRepository.DownloadedAudioEntry(
            Song(videoId = "d1", title = "Track One", artist = "Artist A", thumbnailUrl = null, localUri = "content://dl/1", localFileSizeBytes = 1000L),
            "Track One - Artist A [256kbps].m4a",
        )
        val entry2 = DownloadedAudioRepository.DownloadedAudioEntry(
            Song(videoId = "d2", title = "Track Two", artist = "Artist B", thumbnailUrl = null, localUri = "content://dl/2", localFileSizeBytes = 2000L),
            "Track Two - Artist B [256kbps].m4a",
        )
        val searchOnlyEntry = DownloadedAudioRepository.DownloadedAudioEntry(
            Song(videoId = "d3", title = "Search Only Track", artist = "Artist C", thumbnailUrl = null, localUri = "content://dl/3", localFileSizeBytes = 3000L),
            "Search Only Track - Artist C [256kbps].m4a",
        )
        val entries = listOf(entry1, entry2, searchOnlyEntry)

        val records = listOf(
            DownloadedPlaylistRecord(
                id = "VLPL_ROAD",
                name = "Road Trip",
                subtitle = "YouTube Music",
                songs = listOf(
                    SavedSongMetadata(id = "v1", title = "Track One", artists = "Artist A"),
                ),
                isWholePlaylistDownloaded = false,
                updatedAtMs = 100L,
            ),
            DownloadedPlaylistRecord(
                id = "yt_PL_WORKOUT",
                name = "Workout",
                subtitle = "YouTube Music",
                songs = listOf(
                    SavedSongMetadata(id = "v2", title = "Track Two", artists = "Artist B"),
                ),
                isWholePlaylistDownloaded = true,
                updatedAtMs = 200L,
            ),
            DownloadedPlaylistRecord(
                id = "VLPL_EMPTY_ON_DISK",
                name = "Deleted Playlist",
                subtitle = "YouTube Music",
                songs = listOf(
                    SavedSongMetadata(id = "v_missing", title = "Deleted Song", artists = "Ghost"),
                ),
                isWholePlaylistDownloaded = true,
                updatedAtMs = 300L,
            ),
        )

        val built = DownloadedPlaylistStore.buildItemsFromRecords(records, entries)
        assertEquals(listOf("yt_PL_WORKOUT", "VLPL_ROAD"), built.map { it.id })
        assertEquals(listOf("Track Two"), built[0].songs.map { it.title })
        assertEquals(listOf("Track One"), built[1].songs.map { it.title })
        // Search-downloaded track never appears inside unrelated playlists
        assertFalse(built.flatMap { it.songs }.any { it.title == "Search Only Track" })
    }
}
