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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.darkxvenom.itune.audio.StreamTraceStore
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.highQualityThumbnail
import com.darkxvenom.itune.data.artist.CanvasArtwork
import com.darkxvenom.itune.data.canvas.CanvasRepository
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.data.modules.ModuleStoreRepository
import com.darkxvenom.itune.data.sources.ProviderSwitchManager
import com.darkxvenom.itune.ui.artist.canvas.CanvasArtworkPlayer
import com.darkxvenom.itune.ui.artist.canvas.CanvasContentMode
import com.darkxvenom.itune.ui.artist.haptics.Haptic
import com.darkxvenom.itune.ui.artist.haptics.rememberHaptics
import com.darkxvenom.itune.ui.artist.theme.rememberArtworkPalette
import com.darkxvenom.itune.ui.player.SFProDisplay
import com.darkxvenom.itune.ui.player.studio.SeekBarStyle
import com.darkxvenom.itune.ui.player.studio.SeekBarTrack

/**
 * Dynamic layout player driven by the active installed look module manifest.
 * Supports cover canvas, ambient artwork tinting, custom shapes, frosted panels,
 * live lyrics strip, quality badge, provider switcher, and module menu actions.
 */
@Composable
fun ModulePlayerStyle(
    actions: StyleActions,
    modifier: Modifier = Modifier,
    previewMode: Boolean = false,
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { ModuleStoreRepository.ensureInit(context) }

    val haptics = rememberHaptics()
    val settings by SettingsStore.state.collectAsStateWithLifecycle()
    val skin by ModuleStoreRepository.activeSkin.collectAsState()
    val effectiveSkin = skin ?: ModuleStoreRepository.defaultBuiltInSkin
    val traces by StreamTraceStore.traces.collectAsState()

    val track = MusicPlayerState.currentTrack
    val artUrl = track?.thumbnailUrl?.highQualityThumbnail() ?: track?.thumbnailUrl
    val palette = rememberArtworkPalette(artUrl, dark = true, fallbackAccent = Color(effectiveSkin.accentColorHex))
    val playing = MusicPlayerState.isPlaying
    val livePosition = rememberLivePosition(animated = !previewMode, active = !previewMode)
    val durationMs = rememberDurationMs()
    val lyrics = MusicPlayerState.lyrics

    var canvas by remember(track?.id) { mutableStateOf<CanvasArtwork?>(track?.let { CanvasRepository.cached(it) }) }
    LaunchedEffect(track?.id, settings.animatedArtwork, settings.canvasInAllPlayers, effectiveSkin.useCanvasArtwork) {
        if (!settings.animatedArtwork || !settings.canvasInAllPlayers || !effectiveSkin.useCanvasArtwork || track == null) {
            canvas = null
            return@LaunchedEffect
        }
        canvas = CanvasRepository.canvasFor(track) ?: canvas
    }

    val accent = if (settings.playerDynamicColoring && effectiveSkin.useCoverAmbient) {
        palette.accent
    } else {
        Color(effectiveSkin.accentColorHex)
    }
    val bg = Color(effectiveSkin.backgroundColorHex)
    val surface = Color(effectiveSkin.surfaceColorHex)
    val ink = Color(effectiveSkin.textColorHex)
    val inkSoft = Color(effectiveSkin.secondaryTextHex)

    val coverShape = when (effectiveSkin.coverShape.lowercase()) {
        "circle", "vinyl" -> CircleShape
        "square" -> RectangleShape
        "edge" -> RoundedCornerShape(0.dp)
        else -> RoundedCornerShape(effectiveSkin.coverCornerDp.dp)
    }
    val isEdge = effectiveSkin.coverShape.equals("edge", ignoreCase = true)

    val statusTop = if (previewMode) 12.dp else WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = if (previewMode) 12.dp else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(bg),
    ) {
        if (effectiveSkin.useCoverAmbient) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                accent.copy(alpha = 0.56f),
                                surface.copy(alpha = 0.88f),
                                bg,
                            ),
                        ),
                    ),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = if (isEdge) 0.dp else statusTop + 10.dp,
                    bottom = navBottom + 18.dp,
                    start = if (isEdge) 0.dp else 22.dp,
                    end = if (isEdge) 0.dp else 22.dp,
                ),
            horizontalAlignment = if (effectiveSkin.centerAlignInfo) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = if (isEdge) statusTop + 10.dp else 0.dp,
                        start = if (isEdge) 20.dp else 0.dp,
                        end = if (isEdge) 20.dp else 0.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (effectiveSkin.frostedControls) Color.White.copy(alpha = 0.14f) else surface)
                        .clickable(enabled = !previewMode) {
                            haptics.play(Haptic.SheetClose)
                            MusicPlayerState.expanded = false
                        },
                ) {
                    Icon(Icons.Rounded.ExpandMore, contentDescription = "Close", tint = ink, modifier = Modifier.size(22.dp))
                }

                Text(
                    text = effectiveSkin.name,
                    color = inkSoft,
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    maxLines = 1,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (effectiveSkin.frostedControls) Color.White.copy(alpha = 0.14f) else surface)
                            .clickable(enabled = !previewMode) {
                                haptics.play(Haptic.Tap)
                                actions.onCustomize()
                            },
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Customize", tint = ink, modifier = Modifier.size(18.dp))
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (effectiveSkin.frostedControls) Color.White.copy(alpha = 0.14f) else surface)
                            .clickable(enabled = !previewMode) {
                                haptics.play(Haptic.Tap)
                                actions.onOtherMenu()
                            },
                    ) {
                        Icon(Icons.Rounded.MoreHoriz, contentDescription = "More", tint = ink, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Spacer(Modifier.height(if (isEdge) 12.dp else 20.dp))

            // Cover artwork + Canvas slot
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isEdge) Modifier.weight(1f) else Modifier.aspectRatio(1f))
                    .clip(coverShape)
                    .background(surface),
                contentAlignment = Alignment.Center,
            ) {
                if (!artUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = artUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                val activeCanvas = canvas
                if (activeCanvas != null && settings.animatedArtwork && settings.canvasInAllPlayers && effectiveSkin.useCanvasArtwork && !previewMode) {
                    CanvasArtworkPlayer(
                        canvas = activeCanvas,
                        isPlaying = playing,
                        contentMode = CanvasContentMode.CROP,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            if (!isEdge) Spacer(Modifier.weight(1f))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (isEdge) 22.dp else 0.dp)
                    .padding(top = if (isEdge) 16.dp else 0.dp),
                horizontalAlignment = if (effectiveSkin.centerAlignInfo) Alignment.CenterHorizontally else Alignment.Start,
            ) {
                if (effectiveSkin.showQualityBadge) {
                    val trace = track?.let { traces[it.id] }
                    val label = trace?.quality?.takeIf { it.isNotBlank() } ?: "Audio"
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(accent.copy(alpha = 0.22f))
                            .border(0.6.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(50))
                            .clickable(enabled = !previewMode && track != null) {
                                haptics.play(Haptic.Tap)
                                track?.let { ProviderSwitchManager.openForceSheet(it) }
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(Icons.Rounded.SwapHoriz, null, tint = ink, modifier = Modifier.size(12.dp))
                            Text(label, color = ink, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                Text(
                    text = track?.title?.ifBlank { "No Track" } ?: "Not Playing",
                    color = ink,
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = 23.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = if (effectiveSkin.centerAlignInfo) TextAlign.Center else TextAlign.Start,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = track?.artists.orEmpty(),
                    color = inkSoft,
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = if (effectiveSkin.centerAlignInfo) TextAlign.Center else TextAlign.Start,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (effectiveSkin.showLyricsStrip) {
                    val posMs = livePosition.positionMs()
                    val activeLine = remember(lyrics, posMs / 350L) {
                        lyrics.lastOrNull { it.timeMs <= posMs }?.text
                    }
                    if (!activeLine.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (effectiveSkin.frostedControls) Color.White.copy(alpha = 0.10f) else surface)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = activeLine,
                                color = ink.copy(alpha = 0.90f),
                                fontFamily = SFProDisplay,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = if (effectiveSkin.centerAlignInfo) TextAlign.Center else TextAlign.Start,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                val frac = (livePosition.positionMs().toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                SeekBarTrack(
                    style = SeekBarStyle.fromPref(settings.flagshipSeekBarStyle),
                    fractionProvider = { frac },
                    activeColor = if (effectiveSkin.useCoverAmbient) Color.White else accent,
                    inactiveColor = ink.copy(alpha = 0.24f),
                    animateWave = playing && !previewMode,
                    clockRunning = playing && !previewMode,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(makeStyleTimeString(livePosition.positionMs()), color = inkSoft, fontFamily = SFProDisplay, fontSize = 11.sp)
                    Text(makeStyleTimeString(durationMs), color = inkSoft, fontFamily = SFProDisplay, fontSize = 11.sp)
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (effectiveSkin.frostedControls) Color.White.copy(alpha = 0.10f) else surface)
                        .padding(vertical = 8.dp, horizontal = 14.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !previewMode) {
                                haptics.play(Haptic.SkipPrevious)
                                MusicPlayerState.skipPrevious()
                            },
                    ) {
                        Icon(Icons.Rounded.SkipPrevious, null, tint = ink, modifier = Modifier.size(30.dp))
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(accent)
                            .clickable(enabled = !previewMode) {
                                haptics.play(if (playing) Haptic.Pause else Haptic.Play)
                                MusicPlayerState.togglePlayPause()
                            },
                    ) {
                        Icon(
                            if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            null,
                            tint = Color.White,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !previewMode) {
                                haptics.play(Haptic.SkipNext)
                                MusicPlayerState.skipNext()
                            },
                    ) {
                        Icon(Icons.Rounded.SkipNext, null, tint = ink, modifier = Modifier.size(30.dp))
                    }
                }
            }
        }
    }
}
