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

package com.darkxvenom.itune.ui.player.flagship

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size as CoilSize
import com.darkxvenom.itune.R
import com.darkxvenom.itune.audio.AudioOutputManager
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.backend.highQualityThumbnail
import com.darkxvenom.itune.data.artist.CanvasSource
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.ui.artist.canvas.CanvasArtworkPlayer
import com.darkxvenom.itune.ui.artist.canvas.CanvasContentMode
import com.darkxvenom.itune.ui.player.CanvasKineticLyricsOverlay
import com.darkxvenom.itune.ui.player.SFProDisplay
import com.darkxvenom.itune.ui.player.rememberTrackCanvasArtwork
import com.darkxvenom.itune.ui.player.styles.makeStyleTimeString
import com.darkxvenom.itune.ui.player.toggleCanvasControlsOnTap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private const val EdgeCoverFraction = 0.63f
private const val FrostedEdgeFadeFraction = 0.22f
private const val CoverSideFadeFraction = 0.20f
private const val BackdropSolidAt = 0.18f

private fun smoothstep(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun lerpF(start: Float, stop: Float, t: Float): Float = start + (stop - start) * t

private class MutableCornerShape : Shape {
    var cornerPx = 0f

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val c = cornerPx.coerceAtLeast(0f)
        return if (c <= 0.5f) {
            Outline.Rectangle(Rect(0f, 0f, size.width, size.height))
        } else {
            Outline.Rounded(RoundRect(0f, 0f, size.width, size.height, CornerRadius(c, c)))
        }
    }
}

/**
 * Full-fidelity Flagship Player orchestrating:
 * - Zero-recomposition SheetPillGlass -> SheetBackdrop morph (0..1 sheetProgress)
 * - Exact Layer Stack: SheetBackdrop + CoverReflection(steady=true) + CoverVeil + CoverBox(Blurred + Crisp 22% quintic fade + SongCarousel swipe) -> 40dp Progressive CoverFrost + Glare-aware ControlsShade
 * - Exact Flagship widgets: TransportIcons (Three / 10s / Queue), Rubber-Band SeekBar, SongInfoRow, VolumeRow / CardDeck
 * - Exact Segmented Pill-Morphing Lyrics & Queue screens sharing a 60.dp flying artwork header & MorphingSongInfo
 */
@Composable
fun FlagshipPlayerScreen(
    track: MusicTrack,
    sheetProgress: Float,
    sheetProgressProvider: () -> Float = { sheetProgress },
    miniPlayerRectPx: Rect?,
    anyPopupOpen: Boolean = false,
    onCollapse: () -> Unit,
    onOpenMoreMenu: (anchorX: Float, anchorY: Float) -> Unit,
    onOpenOutputPopup: (anchorX: Float, anchorY: Float) -> Unit,
    onOpenEnginePopup: (anchorX: Float, anchorY: Float) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    val audioOutputState by AudioOutputManager.state.collectAsStateWithLifecycle()

    val spOver02 by remember { derivedStateOf { sheetProgressProvider() > 0.02f } }
    val spOver12 by remember { derivedStateOf { sheetProgressProvider() > 0.12f } }
    val spOver20 by remember { derivedStateOf { sheetProgressProvider() > 0.20f } }
    val spOver35 by remember { derivedStateOf { sheetProgressProvider() > 0.35f } }
    val spOver45 by remember { derivedStateOf { sheetProgressProvider() > 0.45f } }
    val spBelow50 by remember { derivedStateOf { sheetProgressProvider() < 0.50f } }
    val spOver72 by remember { derivedStateOf { sheetProgressProvider() > 0.72f } }
    val spOver78 by remember { derivedStateOf { sheetProgressProvider() > 0.78f } }
    val spOver85 by remember { derivedStateOf { sheetProgressProvider() > 0.85f } }
    val spSettled by remember { derivedStateOf { sheetProgressProvider() > 0.92f } }

    val isPlaying = MusicPlayerState.isPlaying
    val isLoading = MusicPlayerState.isLoading
    val playbackState = MusicPlayerState.playbackState
    val positionMs = MusicPlayerState.positionMs
    val durationMs = MusicPlayerState.durationMs
    val shuffleEnabled = MusicPlayerState.shuffleEnabled
    val endlessEnabled = MusicPlayerState.endlessQueueEnabled
    val repeatMode = MusicPlayerState.repeatMode
    val isFavorite = MusicPlayerState.isFavorite(track.id)

    val isLyricsOpen = MusicPlayerState.lyricsOpen
    val isQueueOpen = MusicPlayerState.queueOpen
    val isPageOpen = isLyricsOpen || isQueueOpen
    var activePageKind by remember { mutableIntStateOf(0) } // 1 = Lyrics, 2 = Queue
    if (isLyricsOpen) activePageKind = 1
    else if (isQueueOpen) activePageKind = 2

    val artUrl = track.thumbnailUrl?.highQualityThumbnail() ?: track.thumbnailUrl
    val ambient = rememberFlagshipAmbientColors()
    FollowArtworkAmbient(ambient, artUrl)
    val carousel = rememberFlagshipSongCarousel()

    val edgeToEdge = settingsState.flagshipCoverStyle != SettingsStore.FLAGSHIP_COVER_SQUARED
    val backdropMode = settingsState.flagshipBackdrop
    val transportMode = settingsState.flagshipTransportLayout
    val barMode = settingsState.flagshipBarStyle

    val pageProgress by animateFloatAsState(
        targetValue = if (isPageOpen) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.90f, stiffness = 210f),
        label = "flagshipPageProgress",
    )

    var lyricsImmersive by remember { mutableStateOf(false) }
    var queueImmersive by remember { mutableStateOf(false) }
    if (!isLyricsOpen) lyricsImmersive = false
    if (!isQueueOpen) queueImmersive = false

    // ── Canvas Video State & One-Tap Control Minimize ──
    val canvas = rememberTrackCanvasArtwork(
        track = track,
        animatedArtworkEnabled = settingsState.animatedArtwork,
        canvasOverCellular = settingsState.canvasOverCellular,
        prioritizeSpotifyCanvas = settingsState.prioritizeSpotifyCanvas,
        spotifyToken = settingsState.spotifySpdcToken,
    )
    var canvasAspect by remember(canvas?.url) { mutableFloatStateOf(0f) }
    var canvasRendered by remember(canvas?.url) { mutableStateOf(false) }
    val canvasCover = remember(canvas?.url) { mutableFloatStateOf(0f) }
    var liveCanvasFrame by remember(canvas?.url) { mutableStateOf<ImageBitmap?>(null) }
    var controlsMinimized by remember(track.id) { mutableStateOf(false) }

    val isSpotifyCanvas = canvas?.source == CanvasSource.SPOTIFY
    val isPortraitCanvas = !isSpotifyCanvas && canvas != null && canvasAspect > 0f && canvasAspect < 0.92f
    val hasRenderedCanvas = canvas != null && canvasRendered
    val canvasPresentation = hasRenderedCanvas && !isPageOpen && spOver85
    val canMinimizePlayer = !isPageOpen && spOver85 && !anyPopupOpen

    // Extract live colorful ambient grid from Canvas video frames continuously
    LaunchedEffect(liveCanvasFrame, hasRenderedCanvas) {
        val frame = liveCanvasFrame
        if (!hasRenderedCanvas || frame == null) return@LaunchedEffect
        val tones = extractLiveVideoTones(frame) ?: return@LaunchedEffect
        ambient.live(tones)
    }

    LaunchedEffect(hasRenderedCanvas) {
        if (!hasRenderedCanvas) ambient.endLive()
    }

    // Auto-minimize after 5s of Canvas playback when idle; always restore full controls on page switch/collapse
    LaunchedEffect(
        canvasPresentation,
        controlsMinimized,
        settingsState.spotifyCanvasAutoHide,
        isPlaying,
        isPageOpen,
        anyPopupOpen,
    ) {
        if (!canvasPresentation || controlsMinimized ||
            !settingsState.spotifyCanvasAutoHide || !isPlaying ||
            isPageOpen || anyPopupOpen
        ) return@LaunchedEffect
        delay(5_000L)
        controlsMinimized = true
    }

    LaunchedEffect(isPageOpen, !spOver85) {
        if (isPageOpen || !spOver85) {
            controlsMinimized = false
        }
    }

    LaunchedEffect(track.id, canvasPresentation, settingsState.showSyncedLyricsOverCanvas) {
        if (canvasPresentation && settingsState.showSyncedLyricsOverCanvas &&
            MusicPlayerState.lyrics.isEmpty() && !MusicPlayerState.lyricsLoading
        ) {
            MusicPlayerState.refreshLyrics()
        }
    }

    val canvasMinimizeProgress by animateFloatAsState(
        targetValue = if (canMinimizePlayer && controlsMinimized) 1f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "flagshipControlsMinimize",
    )
    val showCanvasKineticLyrics = settingsState.showSyncedLyricsOverCanvas &&
        canvasPresentation &&
        controlsMinimized &&
        !isPageOpen &&
        !anyPopupOpen
    val canvasKineticLyricsAlpha by animateFloatAsState(
        targetValue = if (showCanvasKineticLyrics) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (showCanvasKineticLyrics) 220 else 100,
            easing = FastOutSlowInEasing,
        ),
        label = "flagshipCanvasKineticLyrics",
    )
    val canvasDimAlpha by animateFloatAsState(
        targetValue = if (canvasPresentation && isSpotifyCanvas && !controlsMinimized) 0.44f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "flagshipCanvasDim",
    )

    val activeClock = rememberFlagshipAmbientClock(
        running = spOver02 && (backdropMode == SettingsStore.FLAGSHIP_BACKDROP_AMBIENT || (ambient.isLive && isPageOpen)),
    )
    val glassState = rememberFlagshipGlassState()

    val heartBurstScale = remember { Animatable(0f) }
    val heartBurstAlpha = remember { Animatable(0f) }
    var heartBurstOffset by remember { mutableStateOf(Offset.Zero) }

    var titleSourceRect by remember { mutableStateOf(Rect.Zero) }
    var cardDeckBounds by remember { mutableStateOf(Rect.Zero) }
    var lyricsPillBounds by remember { mutableStateOf(Rect.Zero) }
    var queuePillBounds by remember { mutableStateOf(Rect.Zero) }
    var chevronBounds by remember { mutableStateOf(Rect.Zero) }
    var controlsHeightPx by remember { mutableIntStateOf(0) }
    var lowerDeckHeightPx by remember { mutableFloatStateOf(0f) }
    val deck = rememberFlagshipDeckState()
    val useCardDeck = barMode != SettingsStore.FLAGSHIP_BAR_VOLUME

    val sheetClipShape = remember { MutableCornerShape() }
    val artClipShape = remember { MutableCornerShape() }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val fullWidthDp = maxWidth
        val fullHeightDp = maxHeight
        val fullWidthPx = with(density) { fullWidthDp.toPx() }
        val fullHeightPx = with(density) { fullHeightDp.toPx() }
        val statusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val statusTopPx = with(density) { statusTopDp.toPx() }

        // Mini player start geometry (matching FlagshipMiniPlayerBar)
        val miniMarginPx = with(density) { FlagshipMiniHorizontalMargin.toPx() }
        val miniHeightPx = with(density) { FlagshipMiniHeight.toPx() }
        val miniDefaultLeftPx = miniMarginPx
        val miniDefaultWidthPx = (fullWidthPx - miniMarginPx * 2f).coerceAtLeast(1f)
        val miniDefaultTopPx = fullHeightPx - with(density) { (navBottomDp + 76.dp).toPx() } - miniHeightPx

        val miniLeftPx = miniPlayerRectPx?.left ?: miniDefaultLeftPx
        val miniTopPx = miniPlayerRectPx?.top ?: miniDefaultTopPx
        val miniWidthPx = miniPlayerRectPx?.width?.takeIf { it > 1f } ?: miniDefaultWidthPx
        val miniHeightActualPx = miniPlayerRectPx?.height?.takeIf { it > 1f } ?: miniHeightPx

        // Artwork 3-way endpoint geometry: Mini (48.dp) -> Player (EdgeToEdge or Squared) -> Header (60.dp)
        val miniArtSizePx = with(density) { FlagshipMiniArtSize.toPx() }
        val miniArtX = miniLeftPx + with(density) { FlagshipMiniArtInset.toPx() }
        val miniArtY = miniTopPx + (miniHeightActualPx - miniArtSizePx) * 0.5f

        val playerArtLeft = if (edgeToEdge) 0f else with(density) { 32.dp.toPx() }
        val playerArtTop = if (edgeToEdge) 0f else statusTopPx + with(density) { 68.dp.toPx() }
        val playerArtW = if (edgeToEdge) fullWidthPx else (fullWidthPx - with(density) { 64.dp.toPx() }).coerceAtLeast(120f)
        val playerArtH = if (edgeToEdge) fullHeightPx * EdgeCoverFraction else playerArtW

        val headerArtSizePx = with(density) { FlagshipHeaderArtSize.toPx() }
        val headerArtX = with(density) { FlagshipHeaderArtX.toPx() }
        val headerArtY = statusTopPx + with(density) { FlagshipHeaderArtTopFromStatus.toPx() }

        val pageEased = smoothstep(pageProgress)
        val edgeWeight: () -> Float = {
            if (edgeToEdge) smoothstep(sheetProgressProvider().coerceIn(0f, 1f)) * (1f - pageEased) else 0f
        }
        val midFlightMorph: () -> Float = {
            if (edgeToEdge) {
                val sp = sheetProgressProvider().coerceIn(0f, 1f)
                val spFlight = sin((sp * PI).toFloat()).coerceIn(0f, 1f) * (1f - pageEased)
                val pgFlight = sin((pageEased * PI).toFloat()).coerceIn(0f, 1f) * sp
                maxOf(spFlight, pgFlight)
            } else 0f
        }
        val sideFadeFraction: () -> Float = { CoverSideFadeFraction * midFlightMorph() }
        val bottomFadeFraction: () -> Float = { FrostedEdgeFadeFraction * edgeWeight() }

        Box(
            modifier = Modifier
                .layout { measurable, constraints ->
                    val sp = sheetProgressProvider().coerceIn(0f, 1f)
                    val w = lerpF(miniWidthPx, fullWidthPx, sp).roundToInt().coerceAtLeast(1)
                    val h = lerpF(miniHeightActualPx, fullHeightPx, sp).roundToInt().coerceAtLeast(1)
                    val x = lerpF(miniLeftPx, 0f, sp).roundToInt()
                    val y = lerpF(miniTopPx, 0f, sp).roundToInt()
                    val placeable = measurable.measure(Constraints.fixed(w, h))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.place(x, y)
                    }
                }
                .graphicsLayer {
                    val sp = sheetProgressProvider().coerceIn(0f, 1f)
                    val cornerPx = lerp(FlagshipMiniCornerRadius, 0.dp, smoothstep((sp / 0.85f).coerceIn(0f, 1f))).toPx()
                    sheetClipShape.cornerPx = cornerPx
                    shape = sheetClipShape
                    clip = cornerPx > 0.5f
                }
                .toggleCanvasControlsOnTap(
                    enabled = canMinimizePlayer,
                    onToggle = { controlsMinimized = !controlsMinimized },
                ),
        ) {
            // ── Layer 1: Mini pill glass shell during sp <= 0.14f handover ──
            if (spBelow50) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val sp = sheetProgressProvider().coerceIn(0f, 1f)
                            alpha = (1f - sp / 0.14f).coerceIn(0f, 1f)
                        }
                        .flagshipFrostedChromeGlass(
                            shape = RoundedCornerShape(FlagshipMiniCornerRadius),
                            tintColor = Color(0xFF131313),
                            tintAlpha = 0.78f,
                            outlineAlpha = 0.05f,
                            outlineWidthPx = 2f,
                            grainAlpha = 0.45f,
                        ),
                )
            }

            // ── Layer 2: Captured Optical Stack (Backdrop + Reflection + Veil + CoverBox w/ Carousel Swipe) ──
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val sp = sheetProgressProvider().coerceIn(0f, 1f)
                        alpha = smoothstep((sp / BackdropSolidAt).coerceIn(0f, 1f))
                    }
                    .flagshipGlassBackdropCapture(glassState),
            ) {
                FlagshipSheetBackdrop(
                    backdropMode = backdropMode,
                    url = artUrl,
                    colors = ambient,
                    time = activeClock,
                    modifier = Modifier.fillMaxSize(),
                )

                // When backdrop isn't already Ambient (e.g. Gradient), crossfade live video-driven colorful ambient blur on Lyrics & Queue
                if (ambient.isLive && backdropMode != SettingsStore.FLAGSHIP_BACKDROP_AMBIENT &&
                    backdropMode != SettingsStore.FLAGSHIP_BACKDROP_BLACK && pageEased > 0.002f
                ) {
                    FlagshipAmbientBackdrop(
                        colors = ambient,
                        time = activeClock,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = pageEased },
                    )
                }

                if (edgeToEdge && spOver02 && !artUrl.isNullOrBlank()) {
                    FlagshipCoverReflection(
                        url = artUrl,
                        coverHeight = { playerArtH },
                        magnify = { 1f },
                        alpha = edgeWeight,
                        steady = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset { IntOffset(0, playerArtH.roundToInt()) }
                            .height(with(density) { (fullHeightPx - playerArtH).coerceAtLeast(1f).toDp() }),
                    )
                    FlagshipCoverVeil(
                        colors = ambient,
                        alpha = edgeWeight,
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset { IntOffset(0, playerArtH.roundToInt()) }
                            .height(with(density) { (fullHeightPx - playerArtH).coerceAtLeast(1f).toDp() }),
                    )
                }

                // CoverBox (Carousel swipe left/right + Blurred backing + Crisp artwork + Heart burst + 1-tap minimize)
                val coverSwipeGap = if (edgeToEdge) 0.dp else 12.dp
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .layout { measurable, _ ->
                            val sp = sheetProgressProvider().coerceIn(0f, 1f)
                            val sLeft = lerpF(miniLeftPx, 0f, sp)
                            val sTop = lerpF(miniTopPx, 0f, sp)
                            val openL = lerpF(miniArtX, playerArtLeft, smoothstep(sp))
                            val openT = lerpF(miniArtY, playerArtTop, smoothstep(sp))
                            val openW = lerpF(miniArtSizePx, playerArtW, smoothstep(sp))
                            val openH = lerpF(miniArtSizePx, playerArtH, smoothstep(sp))
                            val aL = lerpF(openL, headerArtX, pageEased) - sLeft
                            val aT = lerpF(openT, headerArtY, pageEased) - sTop
                            val aW = lerpF(openW, headerArtSizePx, pageEased).roundToInt().coerceAtLeast(1)
                            val aH = lerpF(openH, headerArtSizePx, pageEased).roundToInt().coerceAtLeast(1)
                            val placeable = measurable.measure(Constraints.fixed(aW, aH))
                            layout(aW, aH) {
                                placeable.place(aL.roundToInt(), aT.roundToInt())
                            }
                        }
                        .graphicsLayer {
                            val sp = sheetProgressProvider().coerceIn(0f, 1f)
                            val cornerDp = if (sp < 0.99f) {
                                lerp(
                                    FlagshipMiniArtRadius,
                                    if (edgeToEdge) 0.dp else 14.dp,
                                    smoothstep((sp / 0.85f).coerceIn(0f, 1f)),
                                )
                            } else {
                                lerp(if (edgeToEdge) 0.dp else 14.dp, 12.dp, pageEased)
                            }
                            artClipShape.cornerPx = cornerDp.toPx()
                            shape = artClipShape
                            clip = true
                        }
                        .background(Color.White.copy(alpha = 0.06f))
                        .flagshipCoverSwipe(
                            carousel = carousel,
                            enabled = { !isPageOpen && spOver85 && !anyPopupOpen },
                            cardGap = coverSwipeGap,
                            hasPrevious = { MusicPlayerState.hasPreviousTrack() },
                            hasNext = { MusicPlayerState.hasNextTrack() },
                            onSkipNext = { MusicPlayerState.skipNext() },
                            onSkipPrevious = { MusicPlayerState.skipPrevious(forcePrevious = true) },
                        )
                        .pointerInput(track.id, isPageOpen, anyPopupOpen) {
                            detectTapGestures(
                                onTap = {
                                    if (isPageOpen) {
                                        MusicPlayerState.lyricsOpen = false
                                        MusicPlayerState.queueOpen = false
                                    } else if (sheetProgressProvider() > 0.85f && !anyPopupOpen) {
                                        controlsMinimized = !controlsMinimized
                                    }
                                },
                                onDoubleTap = { tapOffset ->
                                    if (sheetProgressProvider() > 0.85f && !isPageOpen) {
                                        heartBurstOffset = tapOffset
                                        if (!isFavorite) MusicPlayerState.toggleFavorite(track)
                                        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                        scope.launch {
                                            heartBurstScale.snapTo(0.4f)
                                            heartBurstAlpha.snapTo(1f)
                                            launch { heartBurstScale.animateTo(1.35f, spring(0.55f, 380f)) }
                                            heartBurstAlpha.animateTo(0f, tween(520))
                                        }
                                    }
                                },
                            )
                        },
                ) {
                    if (!artUrl.isNullOrBlank() || carousel.slots.isNotEmpty()) {
                        if (edgeToEdge && spOver02) {
                            FlagshipCarouselPictures(
                                carousel = carousel,
                                fallbackUrl = artUrl,
                                parallax = 0.3f,
                                modifier = Modifier.fillMaxSize(),
                            ) { slotUrl, picModifier ->
                                FlagshipBlurredCoverPicture(
                                    url = slotUrl,
                                    alpha = edgeWeight,
                                    modifier = picModifier,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .flagshipCoverMorphFade(
                                    bottomShare = bottomFadeFraction,
                                    sideShare = sideFadeFraction,
                                ),
                        ) {
                            FlagshipCarouselPictures(
                                carousel = carousel,
                                fallbackUrl = artUrl,
                                parallax = if (edgeToEdge) 0.3f else 0f,
                                cardShape = if (edgeToEdge) null else artClipShape,
                                cardGap = coverSwipeGap,
                                modifier = Modifier.fillMaxSize(),
                            ) { slotUrl, picModifier ->
                                if (!slotUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(slotUrl)
                                            .size(CoilSize(1024, 1024))
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = track.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = picModifier,
                                    )
                                } else {
                                    Box(contentAlignment = Alignment.Center, modifier = picModifier) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_itune_waves),
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.52f),
                                            modifier = Modifier.size(56.dp),
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_itune_waves),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.52f),
                            modifier = Modifier.size(56.dp),
                        )
                    }

                    if (heartBurstAlpha.value > 0.01f) {
                        Icon(
                            painter = painterResource(R.drawable.flagship_heart),
                            contentDescription = null,
                            tint = Color(0xFFFF375F).copy(alpha = heartBurstAlpha.value),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset {
                                    val halfPx = 38.dp.toPx()
                                    IntOffset(
                                        (heartBurstOffset.x - halfPx).roundToInt(),
                                        (heartBurstOffset.y - halfPx).roundToInt(),
                                    )
                                }
                                .size(76.dp)
                                .graphicsLayer {
                                    scaleX = heartBurstScale.value
                                    scaleY = heartBurstScale.value
                                },
                        )
                    }
                }

                // Live Canvas Video Player (keeps playing smoothly behind Lyrics & Queue so captured frames drive colorful ambient blur)
                if (canvas != null && spOver12) {
                    val sheetBoundsInt = IntSize(
                        fullWidthPx.roundToInt().coerceAtLeast(1),
                        fullHeightPx.roundToInt().coerceAtLeast(1),
                    )
                    val fullCanvasLayout = isSpotifyCanvas || isPortraitCanvas
                    val clipBottomPx = remember(isPortraitCanvas, sheetBoundsInt, canvasAspect) {
                        if (isPortraitCanvas && canvasAspect > 0f) {
                            val viewAspect = sheetBoundsInt.width.toFloat() / sheetBoundsInt.height.toFloat()
                            if (canvasAspect >= viewAspect) sheetBoundsInt.width / canvasAspect
                            else sheetBoundsInt.height.toFloat()
                        } else null
                    }
                    CanvasArtworkPlayer(
                        canvas = canvas,
                        isPlaying = isPlaying,
                        contentMode = when {
                            isSpotifyCanvas -> CanvasContentMode.CROP
                            isPortraitCanvas -> CanvasContentMode.FIT_PORTRAIT
                            else -> CanvasContentMode.CROP
                        },
                        alignPortraitTop = isPortraitCanvas,
                        onAspectRatioChanged = { canvasAspect = it },
                        portraitRevealBounds = sheetBoundsInt,
                        presentationAlpha = {
                            ((sheetProgressProvider().coerceIn(0f, 1f) - 0.15f) / 0.85f).coerceIn(0f, 1f) *
                                (1f - pageEased) *
                                (1f - (abs(carousel.playingOffset) * 2f).coerceIn(0f, 1f))
                        },
                        pausedForTransition = !spSettled || (anyPopupOpen && !isSpotifyCanvas && !isPageOpen),
                        resumeDelayMs = if (isSpotifyCanvas) 1_000L else 0L,
                        onRenderedChanged = { canvasRendered = it },
                        onCoverChanged = { canvasCover.floatValue = it },
                        frameCapturePx = 32,
                        refreshFrameEveryMs = if (hasRenderedCanvas && isPlaying && spOver85) 320L else null,
                        onFrameCaptured = { liveCanvasFrame = it },
                        bottomFade = when {
                            isSpotifyCanvas -> 0f
                            isPortraitCanvas -> 0.24f
                            edgeToEdge -> 0.34f
                            else -> 0f
                        },
                        bottomFadeEndPx = clipBottomPx ?: if (!fullCanvasLayout && edgeToEdge) playerArtH else null,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .then(
                                when {
                                    fullCanvasLayout -> Modifier.fillMaxSize()
                                    edgeToEdge -> Modifier
                                        .fillMaxWidth()
                                        .height(with(density) { playerArtH.coerceAtLeast(1f).toDp() })
                                    else -> Modifier
                                        .offset { IntOffset(playerArtLeft.roundToInt(), playerArtTop.roundToInt()) }
                                        .requiredSize(
                                            width = with(density) { playerArtW.coerceAtLeast(1f).toDp() },
                                            height = with(density) { playerArtH.coerceAtLeast(1f).toDp() },
                                        )
                                        .clip(RoundedCornerShape(14.dp))
                                },
                            ),
                    )
                }
            }

            // Full-screen Canvas dim & progressive lower legibility gradient
            if (hasRenderedCanvas && spOver20 && pageEased < 0.99f) {
                val canvasFadeProvider: () -> Float = {
                    val sp = sheetProgressProvider().coerceIn(0f, 1f)
                    ((sp - 0.2f) / 0.8f).coerceIn(0f, 1f) * (1f - pageEased) * canvasCover.floatValue
                }
                if (canvasDimAlpha > 0.002f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = canvasDimAlpha * canvasFadeProvider() }
                            .background(Color.Black),
                    )
                }
                if (isSpotifyCanvas || isPortraitCanvas) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .fillMaxHeight(lerpF(0.56f, 0.36f, canvasMinimizeProgress))
                            .graphicsLayer { alpha = canvasFadeProvider() }
                            .background(
                                Brush.verticalGradient(
                                    0.00f to Color.Transparent,
                                    0.28f to Color.Black.copy(alpha = lerpF(0.42f, 0.36f, canvasMinimizeProgress)),
                                    1.00f to Color.Black.copy(alpha = lerpF(0.68f, 0.72f, canvasMinimizeProgress)),
                                ),
                            ),
                    )
                }
            }

            // ── Layer 3: Progressive 40dp CoverFrost & Glare-Aware ControlsShade ──
            if (edgeToEdge && spOver20) {
                val fullCanvasSuppressFrost = if (hasRenderedCanvas && (isSpotifyCanvas || isPortraitCanvas)) {
                    (1f - canvasCover.floatValue * 0.85f).coerceIn(0f, 1f)
                } else 1f
                FlagshipCoverFrost(
                    glassState = glassState,
                    url = artUrl,
                    colors = ambient,
                    alpha = {
                        val sp = sheetProgressProvider().coerceIn(0f, 1f)
                        val fa = smoothstep(((sp - 0.16f) / 0.42f).coerceIn(0f, 1f)) * (1f - pageEased)
                        fa * fullCanvasSuppressFrost * (1f - canvasMinimizeProgress * 0.65f)
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (edgeToEdge && spOver45 && !(hasRenderedCanvas && (isSpotifyCanvas || isPortraitCanvas))) {
                FlagshipControlsShade(
                    progressProvider = { sheetProgressProvider().coerceIn(0f, 1f) },
                    maxHeight = fullHeightDp,
                    fadeProvider = { (1f - pageEased) * (1f - canvasMinimizeProgress * 0.5f) },
                    glareProvider = ambient::glare,
                )
            }

            // Kinetic Synced Lyrics Over Minimized Canvas (shown above minimized bottom controls)
            if (settingsState.showSyncedLyricsOverCanvas && showCanvasKineticLyrics && spOver20) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = statusTopDp + 24.dp,
                            bottom = navBottomDp + 220.dp,
                        ),
                ) {
                    CanvasKineticLyricsOverlay(
                        lyrics = MusicPlayerState.lyrics,
                        positionMs = positionMs,
                        lyricsOffsetMs = MusicPlayerState.lyricsOffsetMs,
                        durationMs = durationMs.coerceAtLeast(1L),
                        isPlaying = isPlaying,
                        visible = showCanvasKineticLyrics,
                        overlayAlpha = canvasKineticLyricsAlpha *
                            ((canvasMinimizeProgress - 0.35f) / 0.65f).coerceIn(0f, 1f) *
                            (1f - pageEased),
                        translatedLyrics = null,
                    )
                }
            }

            // ── Layer 4: Mini Chrome Crossfade (0..0.50 sheetProgress) ──
            if (spBelow50) {
                val trailingMargin = with(density) { 12.dp.toPx() }
                val rowWidthPx = (miniWidthPx - (miniArtSizePx + with(density) { 20.dp.toPx() })).coerceAtLeast(40f)
                val infoLeftBase = miniArtX + miniArtSizePx + with(density) { 12.dp.toPx() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .layout { measurable, _ ->
                            val sp = sheetProgressProvider().coerceIn(0f, 1f)
                            val sLeft = lerpF(miniLeftPx, 0f, sp)
                            val sTop = lerpF(miniTopPx, 0f, sp)
                            val w = (rowWidthPx - trailingMargin).roundToInt().coerceAtLeast(40)
                            val h = miniHeightActualPx.roundToInt().coerceAtLeast(1)
                            val placeable = measurable.measure(Constraints.fixed(w, h))
                            layout(w, h) {
                                placeable.place((infoLeftBase - sLeft).roundToInt(), (miniTopPx - sTop).roundToInt())
                            }
                        }
                        .graphicsLayer {
                            val sp = sheetProgressProvider().coerceIn(0f, 1f)
                            alpha = (1f - sp / 0.50f).coerceIn(0f, 1f)
                        },
                ) {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .flagshipTrailingFade(0.14f),
                    ) {
                        Text(
                            text = track.title.ifBlank { "No Title" },
                            color = Color.White,
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                        )
                        if (track.artists.isNotBlank()) {
                            Text(
                                text = track.artists,
                                color = Color.White.copy(alpha = 0.66f),
                                fontFamily = SFProDisplay,
                                fontWeight = FontWeight.Normal,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Clip,
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(36.dp)) {
                            FlagshipPlayGlyph(
                                playing = isPlaying,
                                color = Color.White,
                                height = 18.dp,
                                small = true,
                            )
                        }
                        val dummySkip = remember { FlagshipSkipCycleState() }
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(36.dp)) {
                            FlagshipSkipGlyph(
                                cycle = dummySkip,
                                backwards = false,
                                color = Color.White,
                                width = 24.dp,
                                small = true,
                            )
                        }
                    }
                }
            }

            // ── Layer 5: Expanding Card / Morphing Pill Pages (Lyrics & Queue) ──
            val contentBottomInsetDp = with(density) {
                controlsHeightPx.toDp().coerceAtLeast(150.dp)
            }
            val nextQueueTrack = remember(MusicPlayerState.queue.size, MusicPlayerState.queueIndex) {
                MusicPlayerState.queue.getOrNull(MusicPlayerState.queueIndex + 1)
            }
            val activeSourceRect = when {
                useCardDeck -> cardDeckBounds
                activePageKind == 2 -> queuePillBounds
                else -> lyricsPillBounds
            }

            if (useCardDeck && pageProgress > 0.002f && spOver35) {
                FlagshipExpandingCardSurface(
                    sourceRect = activeSourceRect,
                    progress = pageEased,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (pageProgress > 0.002f && spOver35) {
                FlagshipPillMorphSurface(
                    sourceRect = activeSourceRect,
                    containerWidthPx = fullWidthPx,
                    containerHeightPx = fullHeightPx,
                    progress = pageProgress,
                    tintColor = ambient.seam(),
                    isCardMode = useCardDeck,
                    modifier = Modifier.fillMaxSize(),
                ) { _ ->
                    if (activePageKind == 2) {
                        FlagshipQueueScreen(
                            currentTrack = track,
                            isPlaying = isPlaying,
                            isFavorite = isFavorite,
                            contentBottomInset = contentBottomInsetDp,
                            isActivePage = isQueueOpen,
                            onClose = {
                                MusicPlayerState.lyricsOpen = false
                                MusicPlayerState.queueOpen = false
                            },
                            onToggleFavorite = { MusicPlayerState.toggleFavorite(track) },
                            onImmersiveChange = { queueImmersive = it },
                        )
                    } else {
                        FlagshipLyricsScreen(
                            track = track,
                            isPlaying = isPlaying,
                            contentBottomInset = contentBottomInsetDp,
                            softLightOnBackdrop = backdropMode != SettingsStore.FLAGSHIP_BACKDROP_BLACK || hasRenderedCanvas,
                            isActivePage = isLyricsOpen,
                            onClose = {
                                MusicPlayerState.lyricsOpen = false
                                MusicPlayerState.queueOpen = false
                            },
                            onImmersiveChange = { lyricsImmersive = it },
                        )
                    }
                }

                // Cover flown into Top-Left (36.dp, statusTop + 28.dp) on open Lyrics/Queue needs
                // MorphingSongInfo flying next to it; Queue clears extra 48.dp on right for Header Heart
                FlagshipMorphingSongInfo(
                    title = track.title,
                    artist = track.artists,
                    sourceTitleRect = titleSourceRect,
                    statusTopPx = statusTopPx,
                    pageProgress = pageEased,
                    endRoom = if (activePageKind == 2) 48.dp else 0.dp,
                )
            }

            // ── Layer 6: Shared Bottom Player Controls Chrome ──
            // Prev | Play/Pause | Next sits centered vertically between SeekBar & Volume Bar;
            // controls + floating page buttons slide/fade smoothly during immersive scrolling on Lyrics & Queue.
            val pageImmersive = (activePageKind == 1 && isLyricsOpen && lyricsImmersive) ||
                (activePageKind == 2 && isQueueOpen && queueImmersive)
            val controlsHidden by animateFloatAsState(
                targetValue = if (pageImmersive) 1f else 0f,
                animationSpec = tween(durationMillis = 420, easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)),
                label = "flagshipChromeImmersive",
            )
            val playerOnlyAlpha = (1f - pageEased * 2.2f).coerceIn(0f, 1f)
            val pageButtonsAlpha = ((pageEased - 0.15f) / 0.70f).coerceIn(0f, 1f)
            val effectiveCanvasMin = canvasMinimizeProgress * (1f - pageEased)
            val canvasDeckFade = (1f - effectiveCanvasMin * 1.45f).coerceIn(0f, 1f)
            val canvasSlideDownPx = (
                if (lowerDeckHeightPx > 1f) lowerDeckHeightPx else with(density) { 120.dp.toPx() }
                ) * effectiveCanvasMin

            if (spOver35) {
                if (pageEased > 0.004f) {
                    val dockH = contentBottomInsetDp + 56.dp
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(dockH)
                            .graphicsLayer {
                                val sp = sheetProgressProvider().coerceIn(0f, 1f)
                                val base = ((sp - 0.35f) / 0.55f).coerceIn(0f, 1f)
                                alpha = pageEased * base * (1f - controlsHidden)
                                translationY = controlsHidden * with(density) { 48.dp.toPx() }
                            }
                            .background(
                                Brush.verticalGradient(
                                    0.00f to Color.Transparent,
                                    0.22f to ambient.seam().copy(alpha = 0.56f),
                                    0.55f to ambient.seam().copy(alpha = 0.78f),
                                    1.00f to Color.Black.copy(alpha = 0.48f),
                                ),
                            ),
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .graphicsLayer {
                            val sp = sheetProgressProvider().coerceIn(0f, 1f)
                            val base = ((sp - 0.35f) / 0.55f).coerceIn(0f, 1f)
                            alpha = base * (1f - controlsHidden)
                            translationY = controlsHidden * with(density) { 48.dp.toPx() } + canvasSlideDownPx
                            letTouchesThroughWhenHidden()
                        },
                ) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier.graphicsLayer {
                                alpha = playerOnlyAlpha
                                letTouchesThroughWhenHidden()
                            },
                        ) {
                            FlagshipSongInfoRow(
                                track = track,
                                isFavorite = isFavorite,
                                menuExpanded = false,
                                onToggleFavorite = { MusicPlayerState.toggleFavorite(track) },
                                onToggleMenu = { ax, ay -> onOpenMoreMenu(ax, ay) },
                                onTitlePositioned = { titleSourceRect = it },
                            )
                        }

                        // Measured from SeekBar downward so Lyrics/Queue viewport & floating buttons sit cleanly above SeekBar
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onSizeChanged { controlsHeightPx = it.height },
                        ) {
                            Spacer(Modifier.height(6.dp))
                            FlagshipProgressSlider(
                                positionMs = positionMs,
                                durationMs = durationMs,
                                onSeek = { MusicPlayerState.seekTo(it) },
                            )

                            val showVolume = !settingsState.hideVolumeBar
                            Spacer(Modifier.height(if (showVolume) 26.dp else 30.dp))

                            FlagshipTransportRow(
                                layoutMode = transportMode,
                                isPlaying = isPlaying,
                                isLoading = isLoading,
                                playbackState = playbackState,
                                repeatMode = repeatMode,
                                queueOpen = isQueueOpen,
                                onPlayPause = { MusicPlayerState.togglePlayPause() },
                                onPrevious = {
                                    carousel.skipWithGlide(forward = false, hasTrack = MusicPlayerState.hasPreviousTrack()) {
                                        MusicPlayerState.skipPrevious(forcePrevious = false)
                                    }
                                },
                                onNext = {
                                    carousel.skipWithGlide(forward = true, hasTrack = MusicPlayerState.hasNextTrack()) {
                                        MusicPlayerState.skipNext()
                                    }
                                },
                                onSeekByMs = { delta ->
                                    MusicPlayerState.seekTo((positionMs + delta).coerceIn(0L, durationMs.coerceAtLeast(1L)))
                                },
                                onToggleQueue = {
                                    if (isQueueOpen) {
                                        MusicPlayerState.queueOpen = false
                                    } else {
                                        MusicPlayerState.lyricsOpen = false
                                        MusicPlayerState.queueOpen = true
                                    }
                                },
                                onToggleRepeat = { MusicPlayerState.toggleRepeat() },
                            )

                            // Lower deck (Volume slider + Bottom Card Deck / Pill Bar): slides down & fades cleanly in minimized Canvas mode
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onSizeChanged { lowerDeckHeightPx = it.height.toFloat() }
                                    .graphicsLayer {
                                        alpha = canvasDeckFade
                                        letTouchesThroughWhenHidden()
                                    },
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Spacer(Modifier.height(if (showVolume) 20.dp else 30.dp))

                                    if (!useCardDeck) {
                                        FlagshipBottomBar(
                                            lyricsOpen = isLyricsOpen,
                                            queueOpen = isQueueOpen,
                                            pageProgress = pageProgress,
                                            hideVolumeBar = settingsState.hideVolumeBar,
                                            onToggleLyrics = {
                                                if (isLyricsOpen) {
                                                    MusicPlayerState.lyricsOpen = false
                                                } else {
                                                    MusicPlayerState.queueOpen = false
                                                    MusicPlayerState.lyricsOpen = true
                                                }
                                            },
                                            onToggleQueue = {
                                                if (isQueueOpen) {
                                                    MusicPlayerState.queueOpen = false
                                                } else {
                                                    MusicPlayerState.lyricsOpen = false
                                                    MusicPlayerState.queueOpen = true
                                                }
                                            },
                                            onLyricsPillBounds = { lyricsPillBounds = it },
                                            onQueuePillBounds = { queuePillBounds = it },
                                            modifier = Modifier.padding(bottom = navBottomDp + 16.dp),
                                        )
                                    } else {
                                        if (showVolume) {
                                            FlagshipVolumeRow(
                                                modifier = Modifier.padding(horizontal = FlagshipHorizontalPadding),
                                            )
                                            Spacer(Modifier.height(16.dp))
                                        }
                                        FlagshipPlayerCardDeck(
                                            deck = deck,
                                            lyricsLines = MusicPlayerState.lyrics.toList(),
                                            positionProvider = { MusicPlayerState.positionMs },
                                            nextTrack = nextQueueTrack,
                                            lyricsProgress = if (activePageKind == 1) pageEased else 0f,
                                            queueProgress = if (activePageKind == 2) pageEased else 0f,
                                            onOpenLyrics = {
                                                if (isLyricsOpen) {
                                                    MusicPlayerState.lyricsOpen = false
                                                } else {
                                                    MusicPlayerState.queueOpen = false
                                                    MusicPlayerState.lyricsOpen = true
                                                }
                                            },
                                            onOpenQueue = {
                                                if (isQueueOpen) {
                                                    MusicPlayerState.queueOpen = false
                                                } else {
                                                    MusicPlayerState.lyricsOpen = false
                                                    MusicPlayerState.queueOpen = true
                                                }
                                            },
                                            onCardRect = { cardDeckBounds = it },
                                            modifier = Modifier.padding(
                                                start = 26.dp,
                                                end = 26.dp,
                                                bottom = (navBottomDp + if (showVolume) 10.dp else 18.dp).coerceAtLeast(14.dp),
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Stacked floating circular buttons anchored directly above SeekBar on Lyrics & Queue
                    if (pageButtonsAlpha > 0.005f) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(
                                    end = FlagshipHorizontalPadding,
                                    bottom = contentBottomInsetDp + 10.dp,
                                )
                                .graphicsLayer {
                                    alpha = pageButtonsAlpha
                                    letTouchesThroughWhenHidden()
                                },
                        ) {
                            FlagshipPressScaleButton(
                                iconRes = R.drawable.flagship_expand_less,
                                tint = Color.White,
                                containerColor = Color.White.copy(alpha = 0.14f),
                                contentDescription = "Track actions",
                                modifier = Modifier.onGloballyPositioned { chevronBounds = it.boundsInWindow() },
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    onOpenMoreMenu(chevronBounds.center.x, chevronBounds.top)
                                },
                            )
                            if (activePageKind == 2) {
                                FlagshipPressScaleButton(
                                    iconRes = R.drawable.flagship_shuffle,
                                    tint = if (shuffleEnabled) Color.Black else Color.White,
                                    containerColor = if (shuffleEnabled) Color.White else Color.White.copy(alpha = 0.14f),
                                    contentDescription = "Shuffle",
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        MusicPlayerState.toggleShuffle()
                                    },
                                )
                                FlagshipPressScaleButton(
                                    iconRes = R.drawable.flagship_all_inclusive,
                                    tint = if (endlessEnabled) Color.Black else Color.White,
                                    containerColor = if (endlessEnabled) Color.White else Color.White.copy(alpha = 0.14f),
                                    contentDescription = "Autoplay",
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        MusicPlayerState.toggleEndlessQueue()
                                    },
                                )
                            } else {
                                FlagshipPressScaleButton(
                                    iconRes = if (isFavorite) R.drawable.flagship_heart else R.drawable.flagship_heart_outline,
                                    tint = if (isFavorite) Color(0xFFFF375F) else Color.White,
                                    containerColor = Color.White.copy(alpha = 0.14f),
                                    contentDescription = if (isFavorite) "Remove favorite" else "Favorite",
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                        MusicPlayerState.toggleFavorite(track)
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // ── Layer 7: Top Bending Pull-Down Handle ──
            if (spOver72) {
                FlagshipPlayerHandle(
                    isSettledExpanded = spSettled,
                    statusTop = statusTopDp,
                    enabled = spOver78,
                    isDarkPageOpen = isPageOpen,
                    onCollapse = {
                        if (isPageOpen) {
                            MusicPlayerState.lyricsOpen = false
                            MusicPlayerState.queueOpen = false
                        } else {
                            onCollapse()
                        }
                    },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
        }
    }
}

/**
 * Live card preview rendered inside the hold-anywhere Player Style Selector Carousel.
 */
@Composable
fun FlagshipSelectorPreviewCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val track = MusicPlayerState.currentTrack
    val artUrl = track?.thumbnailUrl?.highQualityThumbnail() ?: track?.thumbnailUrl
    val ambient = rememberFlagshipAmbientColors()
    FollowArtworkAmbient(ambient, artUrl)
    val clock = rememberFlagshipAmbientClock(running = true)
    val isPlaying = MusicPlayerState.isPlaying
    val dur = MusicPlayerState.durationMs.coerceAtLeast(1L)
    val pos = MusicPlayerState.positionMs
    val frac = (pos.toFloat() / dur).coerceIn(0f, 1f)
    val glassState = rememberFlagshipGlassState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF101015)),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val cardHeight = maxHeight
            val coverH = cardHeight * EdgeCoverFraction
            val coverHPx = with(LocalDensity.current) { coverH.toPx() }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .flagshipGlassBackdropCapture(glassState),
            ) {
                FlagshipAmbientBackdrop(
                    colors = ambient,
                    time = clock,
                    modifier = Modifier.fillMaxSize(),
                )
                if (!artUrl.isNullOrBlank()) {
                    FlagshipCoverReflection(
                        url = artUrl,
                        coverHeight = { coverHPx },
                        magnify = { 1f },
                        alpha = { 1f },
                        steady = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(cardHeight - coverH)
                            .align(Alignment.BottomCenter),
                    )
                    FlagshipCoverVeil(
                        colors = ambient,
                        alpha = { 1f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(cardHeight - coverH)
                            .align(Alignment.BottomCenter),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(coverH),
                    ) {
                        FlagshipBlurredCoverPicture(
                            url = artUrl,
                            alpha = { 1f },
                            modifier = Modifier.fillMaxSize(),
                        )
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(artUrl)
                                .size(CoilSize(600, 600))
                                .crossfade(true)
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .flagshipCoverMorphFade(bottomShare = { FrostedEdgeFadeFraction }),
                        )
                    }
                }
            }

            FlagshipCoverFrost(
                glassState = glassState,
                url = artUrl,
                colors = ambient,
                alpha = { 1f },
                modifier = Modifier.fillMaxSize(),
            )
            FlagshipControlsShade(
                progressProvider = { 1f },
                maxHeight = maxHeight,
                fadeProvider = { 1f },
                glareProvider = ambient::glare,
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = track?.title?.ifBlank { "No Title" } ?: "Not Playing",
                            color = Color.White,
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = track?.artists.orEmpty(),
                            color = Color.White.copy(alpha = 0.72f),
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.Normal,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f)),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.flagship_heart_outline),
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f)),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.flagship_expand_less),
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(5.dp)) {
                    val cr = androidx.compose.ui.geometry.CornerRadius(3f, 3f)
                    drawRoundRect(Color.White.copy(alpha = 0.24f), cornerRadius = cr)
                    drawRoundRect(
                        Color.White.copy(alpha = 0.85f),
                        size = androidx.compose.ui.geometry.Size(size.width * frac, size.height),
                        cornerRadius = cr,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = makeStyleTimeString(pos),
                        color = Color.White.copy(alpha = 0.65f),
                        fontFamily = SFProDisplay,
                        fontSize = 10.sp,
                    )
                    Text(
                        text = "-${makeStyleTimeString((dur - pos).coerceAtLeast(0L))}",
                        color = Color.White.copy(alpha = 0.65f),
                        fontFamily = SFProDisplay,
                        fontSize = 10.sp,
                    )
                }
                Spacer(Modifier.height(14.dp))
                val skipCycle = remember { FlagshipSkipCycleState() }
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    FlagshipSkipGlyph(cycle = skipCycle, backwards = true, color = Color.White, width = 32.dp)
                    FlagshipPlayGlyph(playing = isPlaying, color = Color.White, height = 30.dp)
                    FlagshipSkipGlyph(cycle = skipCycle, backwards = false, color = Color.White, width = 32.dp)
                }
                Spacer(Modifier.height(16.dp))
                val previewLyric = MusicPlayerState.lyrics.lastOrNull { it.timeMs <= pos }?.text
                    ?: MusicPlayerState.lyrics.firstOrNull()?.text
                    ?: "Lyrics"
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth(0.94f)
                            .height(34.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.015f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(14.dp)),
                    )
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .height(34.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.04f))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp),
                    ) {
                        Text(
                            text = previewLyric,
                            color = Color.White.copy(alpha = 0.90f),
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
