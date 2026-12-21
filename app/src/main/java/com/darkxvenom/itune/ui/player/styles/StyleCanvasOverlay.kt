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

package com.darkxvenom.itune.ui.player.styles

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.data.artist.CanvasArtwork
import com.darkxvenom.itune.data.canvas.CanvasRepository
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.ui.artist.canvas.CanvasArtworkPlayer
import com.darkxvenom.itune.ui.artist.canvas.CanvasContentMode

/**
 * Shared animated cover art (Canvas) overlay usable inside any player style.
 * Honors [SettingsStore.KEY_ANIMATED_ARTWORK] and [SettingsStore.KEY_CANVAS_IN_ALL_PLAYERS].
 */
@Composable
fun TrackCanvasOverlay(
    isPlaying: Boolean,
    previewMode: Boolean = false,
    contentMode: CanvasContentMode = CanvasContentMode.CROP,
    modifier: Modifier = Modifier,
) {
    val settings by SettingsStore.state.collectAsStateWithLifecycle()
    val track = MusicPlayerState.currentTrack
    if (previewMode || !settings.animatedArtwork || !settings.canvasInAllPlayers || track == null) return

    var canvas by remember(track.id) { mutableStateOf<CanvasArtwork?>(CanvasRepository.cached(track)) }
    LaunchedEffect(track.id, settings.animatedArtwork, settings.canvasInAllPlayers) {
        canvas = CanvasRepository.canvasFor(track) ?: canvas
    }
    val resolved = canvas ?: return
    CanvasArtworkPlayer(
        canvas = resolved,
        isPlaying = isPlaying,
        contentMode = contentMode,
        modifier = modifier,
    )
}
