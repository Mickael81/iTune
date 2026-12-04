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

package com.darkxvenom.itune.ui.wrap

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationEndReason
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darkxvenom.itune.R
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.data.model.toMusicTrack
import com.darkxvenom.itune.data.wrap.WrapRepository
import com.darkxvenom.itune.data.wrap.WrapSlideId
import com.darkxvenom.itune.data.wrap.YearWrapData
import com.darkxvenom.itune.ui.artist.theme.SFProDisplay
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val WRAP_SLIDE_DURATION_MS = 6_200

@Composable
fun WrapExperienceDialog(
    data: YearWrapData,
    displayName: String,
    initialSlide: WrapSlideId = WrapSlideId.INTRO_GATE,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val selectedTheme by WrapRepository.selectedTheme.collectAsStateWithLifecycle()

    val pages = remember(data) {
        WrapSlideId.ordered.filter { slide ->
            when (slide) {
                WrapSlideId.TOP_ALBUM_REVEAL, WrapSlideId.TOP_5_ALBUMS -> data.topAlbums.isNotEmpty()
                else -> true
            }
        }
    }

    val startIdx = pages.indexOf(initialSlide).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = startIdx, pageCount = { pages.size })
    val current by remember { derivedStateOf { pagerState.settledPage.coerceIn(0, pages.lastIndex) } }
    val currentSlide = pages[current]
    val sceneTheme = sceneThemeFor(currentSlide)

    var isAutoPlayPaused by remember { mutableStateOf(false) }
    var isHoldingTouch by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }

    val progress = remember { Animatable(0f) }

    // Background Soundtrack: auto-play user's #1 most played song in background
    val anthemStat = remember(data) { data.topSongs.firstOrNull() }
    var wrapStartedTrackId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(anthemStat?.songId) {
        val top = anthemStat ?: return@LaunchedEffect
        val curId = MusicPlayerState.currentTrack?.id
        if (curId != top.songId) {
            wrapStartedTrackId = top.songId
            MusicPlayerState.play(
                track = top.toSong().toMusicTrack(),
                expandPlayer = false,
                autoPlay = !isAutoPlayPaused,
            )
        } else if (!MusicPlayerState.isPlaying && !isAutoPlayPaused) {
            wrapStartedTrackId = top.songId
            MusicPlayerState.togglePlayPause()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val startedId = wrapStartedTrackId
            if (startedId != null && MusicPlayerState.currentTrack?.id == startedId && MusicPlayerState.isPlaying) {
                MusicPlayerState.pause()
            }
        }
    }

    fun toggleWrapPause() {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        val nextPaused = !isAutoPlayPaused
        isAutoPlayPaused = nextPaused
        if (nextPaused) {
            if (MusicPlayerState.isPlaying) MusicPlayerState.pause()
        } else {
            val top = anthemStat
            if (top != null && MusicPlayerState.currentTrack == null) {
                wrapStartedTrackId = top.songId
                MusicPlayerState.play(top.toSong().toMusicTrack(), expandPlayer = false, autoPlay = true)
            } else if (!MusicPlayerState.isPlaying && MusicPlayerState.currentTrack != null) {
                MusicPlayerState.togglePlayPause()
            }
        }
    }

    fun advanceSlide() {
        if (current < pages.lastIndex) {
            scope.launch {
                pagerState.animateScrollToPage(
                    page = current + 1,
                    animationSpec = tween(durationMillis = 540, easing = FastOutSlowInEasing),
                )
            }
        }
    }

    fun rewindSlide() {
        if (current > 0) {
            scope.launch {
                pagerState.animateScrollToPage(
                    page = current - 1,
                    animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
                )
            }
        }
    }

    val effectivePaused = isAutoPlayPaused || isHoldingTouch || showShareSheet || currentSlide == WrapSlideId.FINAL_POSTER

    LaunchedEffect(current) {
        progress.snapTo(if (currentSlide == WrapSlideId.FINAL_POSTER) 1f else 0f)
    }

    LaunchedEffect(current, effectivePaused) {
        if (currentSlide == WrapSlideId.FINAL_POSTER) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        if (effectivePaused) {
            progress.stop()
            return@LaunchedEffect
        }
        val remainingFraction = (1f - progress.value).coerceIn(0f, 1f)
        val remainingMs = (remainingFraction * WRAP_SLIDE_DURATION_MS).toInt().coerceAtLeast(120)
        val result = progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = remainingMs, easing = LinearEasing),
        )
        if (result.endReason == AnimationEndReason.Finished && !effectivePaused) {
            advanceSlide()
        }
    }

    val targetChromeInk = if (sceneTheme.isLightBg) Color(0xFF131315) else Color.White
    val chromeInk by animateColorAsState(targetChromeInk, tween(360), label = "wrapChromeInk")
    val stageBg by animateColorAsState(sceneTheme.baseBg, tween(450), label = "wrapStageBg")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(stageBg)
                .pointerInput(current, pages.size) {
                    detectTapGestures(
                        onPress = {
                            isHoldingTouch = true
                            tryAwaitRelease()
                            isHoldingTouch = false
                        },
                        onTap = { offset ->
                            if (offset.x < size.width * 0.30f) {
                                rewindSlide()
                            } else if (current < pages.lastIndex) {
                                advanceSlide()
                            }
                        },
                    )
                },
        ) {
            // 3D Perspective Cube/Hinge HorizontalPager across all 23 Editorial Slides
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = true,
            ) { pageIdx ->
                val slideId = pages[pageIdx]
                val slideTheme = sceneThemeFor(slideId)
                val pageOffset = (pagerState.currentPage - pageIdx) + pagerState.currentPageOffsetFraction
                val absOffset = abs(pageOffset).coerceIn(0f, 1f)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            transformOrigin = if (pageOffset < 0f) {
                                TransformOrigin(1f, 0.5f)
                            } else {
                                TransformOrigin(0f, 0.5f)
                            }
                            rotationY = pageOffset * -28f
                            cameraDistance = 14f * density
                            val s = 1f - 0.08f * absOffset
                            scaleX = s
                            scaleY = s
                            alpha = 1f - 0.40f * absOffset
                        },
                ) {
                    WrapSceneBackdrop(theme = slideTheme)

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(top = 62.dp, bottom = 14.dp),
                    ) {
                        WrapSlideBody(
                            slide = slideId,
                            data = data,
                            displayName = displayName,
                            isActive = pageIdx == current,
                            selectedTheme = selectedTheme,
                            onSelectTheme = { WrapRepository.setThemePreset(context, it) },
                            onPlaySong = { song ->
                                wrapStartedTrackId = song.songId
                                isAutoPlayPaused = false
                                MusicPlayerState.play(song.toSong().toMusicTrack(), expandPlayer = false)
                            },
                            onSharePoster = { showShareSheet = true },
                            onReplayFromStart = {
                                scope.launch {
                                    isAutoPlayPaused = false
                                    pagerState.animateScrollToPage(0, animationSpec = tween(550))
                                }
                            },
                        )
                    }
                }
            }

            // Minimal Editorial Top Overlay: Top Slider Lines + Bare Clean App Icon + Top-Right Play/Pause & Close
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    pages.indices.forEach { index ->
                        val segProgress = when {
                            index < current -> 1f
                            index == current -> progress.value
                            else -> 0f
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(2.6.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(chromeInk.copy(alpha = 0.22f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(segProgress.coerceIn(0f, 1f))
                                    .background(chromeInk),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(R.drawable.ic_itune_waves),
                            contentDescription = "iTune",
                            colorFilter = ColorFilter.tint(chromeInk),
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${data.year} Wrap",
                            color = chromeInk,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = SFProDisplay,
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = ::toggleWrapPause,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                imageVector = if (isAutoPlayPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = if (isAutoPlayPaused) "Play" else "Pause",
                                tint = chromeInk,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(2.dp))
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = chromeInk,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showShareSheet) {
        WrapShareSheet(
            data = data,
            displayName = displayName,
            initialTheme = selectedTheme,
            focusSlide = currentSlide,
            onDismiss = { showShareSheet = false },
        )
    }
}
