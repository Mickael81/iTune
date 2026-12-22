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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.darkxvenom.itune.R
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.highQualityThumbnail
import com.darkxvenom.itune.data.artist.CanvasArtwork
import com.darkxvenom.itune.data.canvas.CanvasRepository
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.data.sources.ProviderSwitchManager
import com.darkxvenom.itune.ui.artist.canvas.CanvasArtworkPlayer
import com.darkxvenom.itune.ui.artist.canvas.CanvasContentMode
import com.darkxvenom.itune.ui.artist.haptics.Haptic
import com.darkxvenom.itune.ui.artist.haptics.rememberHaptics
import com.darkxvenom.itune.ui.artist.theme.rememberArtworkPalette
import com.darkxvenom.itune.ui.player.SFProDisplay
import com.darkxvenom.itune.ui.player.studio.SeekBarStyle
import com.darkxvenom.itune.ui.player.studio.SeekBarTrack
import kotlinx.coroutines.delay

/**
 * Full-bleed Video Mode player with Canvas video playback, fit/fill toggle,
 * auto-hiding controls, double-tap seek (±10s), ambient lighting, and live lyrics side pane.
 */
@Composable
fun VideoPlayerStyle(
    actions: StyleActions,
    modifier: Modifier = Modifier,
    previewMode: Boolean = false,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val settings by SettingsStore.state.collectAsStateWithLifecycle()
    val track = MusicPlayerState.currentTrack
    val artUrl = track?.thumbnailUrl?.highQualityThumbnail() ?: track?.thumbnailUrl
    val palette = rememberArtworkPalette(artUrl, dark = true, fallbackAccent = Color(0xFF2E3A4D))
    val playing = MusicPlayerState.isPlaying
    val livePosition = rememberLivePosition(animated = !previewMode, active = !previewMode)
    val durationMs = rememberDurationMs()
    val lyrics = MusicPlayerState.lyrics

    var controlsVisible by remember { mutableStateOf(true) }
    var lastTapMs by remember { mutableLongStateOf(0L) }
    var lyricsPaneOpen by remember { mutableStateOf(false) }
    var canvas by remember(track?.id) { mutableStateOf<CanvasArtwork?>(track?.let { CanvasRepository.cached(it) }) }

    LaunchedEffect(track?.id, settings.animatedArtwork, settings.canvasInAllPlayers) {
        if (!settings.animatedArtwork || !settings.canvasInAllPlayers || track == null) {
            canvas = null
            return@LaunchedEffect
        }
        canvas = CanvasRepository.canvasFor(track) ?: canvas
    }

    LaunchedEffect(controlsVisible, lastTapMs, playing, lyricsPaneOpen, previewMode) {
        if (previewMode || !controlsVisible || !playing || lyricsPaneOpen) return@LaunchedEffect
        delay(3500L)
        controlsVisible = false
    }

    val controlsAlpha by animateFloatAsState(
        targetValue = if (previewMode || controlsVisible || lyricsPaneOpen) 1f else 0f,
        animationSpec = tween(240),
        label = "videoControlsAlpha",
    )

    val statusTop = if (previewMode) 12.dp else WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = if (previewMode) 12.dp else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .then(
                if (previewMode) Modifier else Modifier.pointerInput(durationMs) {
                    detectTapGestures(
                        onTap = {
                            controlsVisible = !controlsVisible
                            lastTapMs = System.currentTimeMillis()
                        },
                        onDoubleTap = { offset ->
                            val isRight = offset.x > size.width / 2f
                            val delta = if (isRight) 10_000L else -10_000L
                            val target = (MusicPlayerState.positionMs + delta).coerceIn(0L, durationMs)
                            MusicPlayerState.seekTo(target)
                            haptics.play(Haptic.Tick)
                            controlsVisible = true
                            lastTapMs = System.currentTimeMillis()
                        },
                    )
                },
            ),
    ) {
        val landscape = maxWidth > maxHeight

        // Ambient glow behind letterboxed video
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(
                            palette.accent.copy(alpha = 0.45f),
                            palette.accent.copy(alpha = 0.14f),
                            Color.Black,
                        ),
                    ),
                ),
        )

        // Full artwork backdrop + live Canvas video player
        if (!artUrl.isNullOrBlank()) {
            AsyncImage(
                model = artUrl,
                contentDescription = null,
                contentScale = if (settings.videoModeWholeVideo) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        val activeCanvas = canvas
        if (activeCanvas != null && settings.animatedArtwork && settings.canvasInAllPlayers && !previewMode) {
            CanvasArtworkPlayer(
                canvas = activeCanvas,
                isPlaying = playing,
                contentMode = if (settings.videoModeWholeVideo) CanvasContentMode.FIT_PORTRAIT else CanvasContentMode.CROP,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Top & bottom contrast scrims
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.56f * controlsAlpha),
                        0.32f to Color.Transparent,
                        0.64f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.86f * controlsAlpha),
                    ),
                ),
        )

        // Video chrome overlay
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = statusTop + 10.dp, bottom = navBottom + 14.dp, start = 18.dp, end = 18.dp)
                .graphicsLayer { alpha = controlsAlpha },
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.44f))
                        .clickable(enabled = !previewMode) {
                            haptics.play(Haptic.SheetClose)
                            MusicPlayerState.expanded = false
                        },
                ) {
                    Icon(Icons.Rounded.ExpandMore, contentDescription = stringResource(R.string.close), tint = Color.White, modifier = Modifier.size(22.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.44f))
                            .clickable(enabled = !previewMode) {
                                haptics.play(Haptic.ToggleOn)
                                SettingsStore.setBoolean(context, SettingsStore.KEY_VIDEO_MODE_WHOLE_VIDEO, !settings.videoModeWholeVideo)
                            },
                    ) {
                        Icon(Icons.Rounded.AspectRatio, contentDescription = stringResource(R.string.vid_fit_fill_cd), tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.44f))
                            .clickable(enabled = !previewMode) {
                                haptics.play(Haptic.Tap)
                                track?.let { ProviderSwitchManager.openForceSheet(it) }
                            },
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = stringResource(R.string.more_switch_provider), tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (lyricsPaneOpen) Color.White else Color.Black.copy(alpha = 0.44f))
                            .clickable(enabled = !previewMode) {
                                haptics.play(Haptic.Tap)
                                lyricsPaneOpen = !lyricsPaneOpen
                            },
                    ) {
                        Icon(
                            Icons.Rounded.Lyrics,
                            contentDescription = stringResource(R.string.lyrics),
                            tint = if (lyricsPaneOpen) Color.Black else Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.44f))
                            .clickable(enabled = !previewMode) {
                                haptics.play(Haptic.Tap)
                                actions.onOtherMenu()
                            },
                    ) {
                        Icon(Icons.Rounded.MoreHoriz, contentDescription = stringResource(R.string.more), tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Bottom metadata + seekbar + transport
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = track?.title?.ifBlank { stringResource(R.string.player_no_title) } ?: stringResource(R.string.player_not_playing),
                            color = Color.White,
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (landscape) 20.sp else 22.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = track?.artists.orEmpty().ifBlank { stringResource(R.string.vid_video_mode_sub) },
                            color = Color.White.copy(alpha = 0.72f),
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!previewMode && activeCanvas != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.16f))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.vid_canvas_badge),
                                color = Color.White,
                                fontFamily = SFProDisplay,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                val frac = (livePosition.positionMs().toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                SeekBarTrack(
                    style = SeekBarStyle.fromPref(settings.flagshipSeekBarStyle),
                    fractionProvider = { frac },
                    activeColor = Color.White,
                    inactiveColor = Color.White.copy(alpha = 0.28f),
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
                    Text(
                        text = makeStyleTimeString(livePosition.positionMs()),
                        color = Color.White.copy(alpha = 0.72f),
                        fontFamily = SFProDisplay,
                        fontSize = 11.sp,
                    )
                    Text(
                        text = makeStyleTimeString(durationMs),
                        color = Color.White.copy(alpha = 0.72f),
                        fontFamily = SFProDisplay,
                        fontSize = 11.sp,
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !previewMode) {
                                haptics.play(Haptic.SkipPrevious)
                                MusicPlayerState.skipPrevious()
                            },
                    ) {
                        Icon(Icons.Rounded.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.20f))
                            .clickable(enabled = !previewMode) {
                                haptics.play(if (playing) Haptic.Pause else Haptic.Play)
                                MusicPlayerState.togglePlayPause()
                            },
                    ) {
                        Icon(
                            if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            null,
                            tint = Color.White,
                            modifier = Modifier.size(38.dp),
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !previewMode) {
                                haptics.play(Haptic.SkipNext)
                                MusicPlayerState.skipNext()
                            },
                    ) {
                        Icon(Icons.Rounded.SkipNext, null, tint = Color.White, modifier = Modifier.size(34.dp))
                    }
                }
            }
        }

        // Slide-in live lyrics pane
        AnimatedVisibility(
            visible = lyricsPaneOpen && !previewMode,
            enter = fadeIn(tween(180)) + slideInHorizontally(tween(240)) { it / 2 },
            exit = fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { it / 2 },
            modifier = Modifier.align(Alignment.CenterEnd),
        ) {
            val listState = rememberLazyListState()
            val posMs = livePosition.positionMs()
            val activeIndex = remember(lyrics, posMs / 250L) {
                lyrics.indexOfLast { it.timeMs <= posMs }.coerceAtLeast(0)
            }
            LaunchedEffect(activeIndex) {
                if (lyrics.isNotEmpty()) {
                    runCatching { listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0)) }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(if (landscape) maxWidth * 0.42f else maxWidth * 0.84f)
                    .background(Color.Black.copy(alpha = 0.82f))
                    .padding(top = statusTop + 14.dp, bottom = navBottom + 18.dp, start = 18.dp, end = 18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.lyrics),
                        color = Color.White,
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                    )
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.vid_close_lyrics_cd),
                        tint = Color.White,
                        modifier = Modifier
                            .size(22.dp)
                            .clickable { lyricsPaneOpen = false },
                    )
                }
                Spacer(Modifier.height(14.dp))
                if (lyrics.isEmpty()) {
                    Text(
                        text = stringResource(R.string.vid_no_lyrics),
                        color = Color.White.copy(alpha = 0.56f),
                        fontFamily = SFProDisplay,
                        fontSize = 14.sp,
                    )
                } else {
                    LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        itemsIndexed(lyrics) { idx, line ->
                            val isActive = idx == activeIndex
                            Text(
                                text = line.text,
                                color = if (isActive) Color.White else Color.White.copy(alpha = 0.42f),
                                fontFamily = SFProDisplay,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                fontSize = if (isActive) 20.sp else 17.sp,
                                modifier = Modifier.clickable {
                                    MusicPlayerState.seekTo(line.timeMs)
                                    haptics.play(Haptic.Tick)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
