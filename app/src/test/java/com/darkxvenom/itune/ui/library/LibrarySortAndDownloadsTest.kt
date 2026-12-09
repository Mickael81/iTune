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
import com.darkxvenom.itune.data.library.SavedSongMetadata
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
}
