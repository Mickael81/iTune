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
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val WRAP_SLIDE_DURATION_MS = 6_500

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

    var isAutoPlayPaused by remember { mutableStateOf(false) }
    var isHoldingTouch by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }

    val progress = remember { Animatable(0f) }

    // Background Soundtrack: automatically play user's #1 most played song in background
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
                    animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing),
                )
            }
        }
    }

    fun rewindSlide() {
        if (current > 0) {
            scope.launch {
                pagerState.animateScrollToPage(
                    page = current - 1,
                    animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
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
        if (result.endReason == androidx.compose.animation.core.AnimationEndReason.Finished && !effectivePaused) {
            advanceSlide()
        }
    }

    val targetPalette = slidePaletteFor(currentSlide)
    val animBgTop by animateColorAsState(targetPalette.bgTop, tween(650), label = "wrapBgTop")
    val animBgMid by animateColorAsState(targetPalette.bgMid, tween(650), label = "wrapBgMid")
    val animBgBot by animateColorAsState(targetPalette.bgBot, tween(650), label = "wrapBgBot")
    val animAccent by animateColorAsState(targetPalette.accent, tween(650), label = "wrapAccent")
    val animSecondary by animateColorAsState(targetPalette.secondary, tween(650), label = "wrapSec")

    val inf = rememberInfiniteTransition(label = "wrapBgOrbit")
    val orbitAngle by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(22_000, easing = LinearEasing), RepeatMode.Restart),
        label = "wrapOrbitAngle",
    )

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
                .background(Color.Black)
                .pointerInput(current, pages.size) {
                    detectTapGestures(
                        onPress = {
                            isHoldingTouch = true
                            tryAwaitRelease()
                            isHoldingTouch = false
                        },
                        onTap = { offset ->
                            if (offset.x < size.width * 0.32f) {
                                rewindSlide()
                            } else if (current < pages.lastIndex) {
                                advanceSlide()
                            }
                        },
                    )
                },
        ) {
            // Matching Dynamic Gradient + Symmetric Orbital Geometric Backdrop
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.verticalGradient(listOf(animBgTop, animBgMid, animBgBot)),
                )
                val cx = size.width / 2f
                val cy = size.height * 0.44f
                val orbR = size.minDimension * 0.48f

                // Symmetric orbiting luminous accents
                val ox1 = cx + cos(orbitAngle) * (orbR * 0.45f)
                val oy1 = cy + sin(orbitAngle) * (orbR * 0.35f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(animAccent.copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(ox1, oy1),
                        radius = orbR * 1.15f,
                    ),
                    radius = orbR * 1.15f,
                    center = Offset(ox1, oy1),
                )

                val ox2 = cx - cos(orbitAngle) * (orbR * 0.45f)
                val oy2 = cy - sin(orbitAngle) * (orbR * 0.35f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(animSecondary.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(ox2, oy2),
                        radius = orbR * 1.1f,
                    ),
                    radius = orbR * 1.1f,
                    center = Offset(ox2, oy2),
                )

                // Symmetric subtle hairline rings
                drawCircle(
                    color = Color.White.copy(alpha = 0.055f),
                    radius = size.minDimension * 0.34f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.2.dp.toPx()),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.04f),
                    radius = size.minDimension * 0.52f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                // Multi-page Story Progress Bars (22+ segments)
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
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.24f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(segProgress.coerceIn(0f, 1f))
                                    .background(Color.White),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Top Header: Animated App Icon + Title + Top-Right Play/Pause & Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(animAccent.copy(alpha = 0.24f))
                                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_itune_waves),
                                contentDescription = null,
                                colorFilter = ColorFilter.tint(Color.White),
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "iTUNE ${data.year} WRAP",
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.2.sp,
                                fontFamily = SFProDisplay,
                            )
                            val nowPlayingName = MusicPlayerState.currentTrack?.title ?: anthemStat?.title
                            if (!nowPlayingName.isNullOrBlank()) {
                                Text(
                                    text = if (isAutoPlayPaused) "Paused · $nowPlayingName" else "Playing · $nowPlayingName",
                                    color = Color.White.copy(alpha = 0.68f),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        // Top-Right Play / Pause Icon for Wrap Auto-Play & Background Track
                        IconButton(
                            onClick = ::toggleWrapPause,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f)),
                        ) {
                            Icon(
                                imageVector = if (isAutoPlayPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = if (isAutoPlayPaused) "Resume Wrap" else "Pause Wrap",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f)),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Symmetrically Animated Horizontal Pager across 22+ slides
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    userScrollEnabled = true,
                ) { pageIdx ->
                    val slideId = pages[pageIdx]
                    val pageOffset = (pagerState.currentPage - pageIdx) + pagerState.currentPageOffsetFraction
                    val absOffset = abs(pageOffset).coerceIn(0f, 1f)

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val s = 1f - 0.10f * absOffset
                                scaleX = s
                                scaleY = s
                                alpha = 1f - 0.55f * absOffset
                                rotationY = pageOffset * -10f
                                cameraDistance = 16f * density
                                translationX = pageOffset * -28f
                            },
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
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Bottom Bar: Chapter index + Share Wrap Action + Restart on Final Slide
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (current == pages.lastIndex) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable {
                                    scope.launch {
                                        pagerState.animateScrollToPage(0, animationSpec = tween(550))
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Replay Wrap", tint = Color.White, modifier = Modifier.size(21.dp))
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.12f))
                                .padding(horizontal = 12.dp, vertical = 13.dp),
                        ) {
                            Text(
                                text = "${current + 1}/${pages.size}",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(animAccent)
                            .clickable { showShareSheet = true }
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val onAccent = if (animAccent == Color.White) Color.Black else Color.White
                        Icon(
                            imageVector = Icons.Rounded.IosShare,
                            contentDescription = null,
                            tint = onAccent,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (current == pages.lastIndex) "Share ${data.year} Wrap" else "Share This Moment",
                            color = onAccent,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = onAccent.copy(alpha = 0.75f),
                            modifier = Modifier.size(18.dp),
                        )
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
