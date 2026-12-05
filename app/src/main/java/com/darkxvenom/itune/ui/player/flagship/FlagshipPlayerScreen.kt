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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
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
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.ui.player.SFProDisplay
import com.darkxvenom.itune.ui.player.styles.makeStyleTimeString
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private const val EdgeCoverFraction = 0.63f
private const val FrostedEdgeFadeFraction = 0.13f
private const val CoverSideFadeFraction = 0.20f
private const val BackdropSolidAt = 0.18f

private fun smoothstep(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun lerpF(start: Float, stop: Float, t: Float): Float = start + (stop - start) * t

/**
 * Full-fidelity Flagship Player orchestrating:
 * - Full-lifecycle SheetPillGlass -> SheetBackdrop morph (0..1 sheetProgress)
 * - Exact Layer Stack: SheetBackdrop + CoverReflection(steady=true) + CoverVeil + CoverBox(Blurred + Crisp 13% quintic fade) -> 40dp Progressive CoverFrost + Glare-aware ControlsShade
 * - Exact Flagship widgets: TransportIcons (Three / 10s / Queue), Rubber-Band SeekBar (no center pill, no thumb), SongInfoRow (Heart + Chevron -> Staggered Menu), BottomBar (Volume + OutputPill + PagesPill) / CardDeck
 * - Exact Segmented Pill-Morphing Lyrics & Queue screens sharing a 60.dp flying artwork header & MorphingSongInfo
 */
@Composable
fun FlagshipPlayerScreen(
    track: MusicTrack,
    sheetProgress: Float,
    miniPlayerRectPx: Rect?,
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

    val sp = sheetProgress.coerceIn(0f, 1f)
    val isPlaying = MusicPlayerState.isPlaying
    val isLoading = MusicPlayerState.isLoading
    val playbackState = MusicPlayerState.playbackState
    val positionMs = MusicPlayerState.positionMs
    val durationMs = MusicPlayerState.durationMs
    val shuffleEnabled = MusicPlayerState.shuffleEnabled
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

    val edgeToEdge = settingsState.flagshipCoverStyle != SettingsStore.FLAGSHIP_COVER_SQUARED
    val backdropMode = settingsState.flagshipBackdrop
    val transportMode = settingsState.flagshipTransportLayout
    val barMode = settingsState.flagshipBarStyle

    val pageProgress by animateFloatAsState(
        targetValue = if (isPageOpen) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.90f, stiffness = 210f),
        label = "flagshipPageProgress",
    )

    var expandMenuVisible by remember { mutableStateOf(false) }
    var expandAnchorX by remember { mutableFloatStateOf(0f) }
    var expandAnchorY by remember { mutableFloatStateOf(0f) }

    var lyricsImmersive by remember { mutableStateOf(false) }
    if (!isLyricsOpen) lyricsImmersive = false

    val activeClock = rememberFlagshipAmbientClock(
        running = sp > 0.02f && backdropMode == SettingsStore.FLAGSHIP_BACKDROP_AMBIENT,
    )
    val glassState = rememberFlagshipGlassState()

    val heartBurstScale = remember { Animatable(0f) }
    val heartBurstAlpha = remember { Animatable(0f) }
    var heartBurstOffset by remember { mutableStateOf(Offset.Zero) }

    var titleSourceRect by remember { mutableStateOf(Rect.Zero) }
    var lyricsPillBounds by remember { mutableStateOf(Rect.Zero) }
    var queuePillBounds by remember { mutableStateOf(Rect.Zero) }
    var controlsHeightPx by remember { mutableIntStateOf(0) }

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

        // Outer expanding shell bounds
        val sheetLeft = lerpF(miniLeftPx, 0f, sp)
        val sheetTop = lerpF(miniTopPx, 0f, sp)
        val sheetWidth = lerpF(miniWidthPx, fullWidthPx, sp)
        val sheetHeight = lerpF(miniHeightActualPx, fullHeightPx, sp)
        val sheetCornerDp = lerp(FlagshipMiniCornerRadius, 0.dp, smoothstep((sp / 0.85f).coerceIn(0f, 1f)))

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

        val openCoverLeft = lerpF(miniArtX, playerArtLeft, smoothstep(sp))
        val openCoverTop = lerpF(miniArtY, playerArtTop, smoothstep(sp))
        val openCoverW = lerpF(miniArtSizePx, playerArtW, smoothstep(sp))
        val openCoverH = lerpF(miniArtSizePx, playerArtH, smoothstep(sp))

        val pageEased = smoothstep(pageProgress)
        val artLeft = lerpF(openCoverLeft, headerArtX, pageEased) - sheetLeft
        val artTop = lerpF(openCoverTop, headerArtY, pageEased) - sheetTop
        val artW = lerpF(openCoverW, headerArtSizePx, pageEased)
        val artH = lerpF(openCoverH, headerArtSizePx, pageEased)

        val artCornerDp = when {
            sp < 0.99f -> lerp(
                FlagshipMiniArtRadius,
                if (edgeToEdge) 0.dp else 14.dp,
                smoothstep((sp / 0.85f).coerceIn(0f, 1f)),
            )
            else -> lerp(if (edgeToEdge) 0.dp else 14.dp, 12.dp, pageEased)
        }

        val edgeWeight = if (edgeToEdge) smoothstep(sp) * (1f - pageEased) else 0f
        val midFlightMorph = if (edgeToEdge) {
            val spFlight = sin((sp * PI).toFloat()).coerceIn(0f, 1f) * (1f - pageEased)
            val pgFlight = sin((pageEased * PI).toFloat()).coerceIn(0f, 1f) * sp
            maxOf(spFlight, pgFlight)
        } else {
            0f
        }
        val sideFadeFraction = CoverSideFadeFraction * midFlightMorph
        val bottomFadeFraction = FrostedEdgeFadeFraction * edgeWeight

        val backdropAlpha = smoothstep((sp / BackdropSolidAt).coerceIn(0f, 1f))
        val miniChromeAlpha = (1f - sp / 0.08f).coerceIn(0f, 1f)
        val frostAlpha = smoothstep(((sp - 0.16f) / 0.42f).coerceIn(0f, 1f)) * (1f - pageEased * 0.92f)

        Box(
            modifier = Modifier
                .offset { IntOffset(sheetLeft.roundToInt(), sheetTop.roundToInt()) }
                .requiredSize(
                    width = with(density) { sheetWidth.toDp() },
                    height = with(density) { sheetHeight.toDp() },
                )
                .clip(RoundedCornerShape(sheetCornerDp)),
        ) {
            // ── Layer 1: Mini pill glass shell during sp <= 0.18f handover ──
            if (miniChromeAlpha > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = miniChromeAlpha }
                        .flagshipFrostedChromeGlass(
                            shape = RoundedCornerShape(sheetCornerDp),
                            tintColor = Color(0xFF131313),
                            tintAlpha = 0.78f,
                            outlineAlpha = 0.05f,
                            outlineWidthPx = 2f,
                            grainAlpha = 0.45f,
                        ),
                )
            }

            // ── Layer 2: Captured Optical Stack (Backdrop + Reflection + Veil + CoverBox) ──
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = backdropAlpha }
                    .flagshipGlassBackdropCapture(glassState),
            ) {
                FlagshipSheetBackdrop(
                    backdropMode = backdropMode,
                    url = artUrl,
                    colors = ambient,
                    time = activeClock,
                    modifier = Modifier.fillMaxSize(),
                )

                if (edgeToEdge && edgeWeight > 0.005f && !artUrl.isNullOrBlank()) {
                    FlagshipCoverReflection(
                        url = artUrl,
                        coverHeight = { playerArtH },
                        magnify = { 1f },
                        alpha = { edgeWeight },
                        steady = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset { IntOffset(0, playerArtH.roundToInt()) }
                            .height(with(density) { (fullHeightPx - playerArtH).coerceAtLeast(1f).toDp() }),
                    )
                    FlagshipCoverVeil(
                        colors = ambient,
                        alpha = { edgeWeight },
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset { IntOffset(0, playerArtH.roundToInt()) }
                            .height(with(density) { (fullHeightPx - playerArtH).coerceAtLeast(1f).toDp() }),
                    )
                }

                // CoverBox (Blurred backing behind Crisp artwork with 13% quintic DST_OUT fade + side feather)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .offset { IntOffset(artLeft.roundToInt(), artTop.roundToInt()) }
                        .requiredSize(
                            width = with(density) { artW.coerceAtLeast(1f).toDp() },
                            height = with(density) { artH.coerceAtLeast(1f).toDp() },
                        )
                        .clip(RoundedCornerShape(artCornerDp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .pointerInput(track.id, isPageOpen, sp) {
                            detectTapGestures(
                                onTap = {
                                    if (isPageOpen) {
                                        MusicPlayerState.lyricsOpen = false
                                        MusicPlayerState.queueOpen = false
                                    }
                                },
                                onDoubleTap = { tapOffset ->
                                    if (sp > 0.85f && !isPageOpen) {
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
                    if (!artUrl.isNullOrBlank()) {
                        if (edgeToEdge && edgeWeight > 0.01f) {
                            FlagshipBlurredCoverPicture(
                                url = artUrl,
                                alpha = { edgeWeight },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(artUrl)
                                .size(CoilSize(1024, 1024))
                                .crossfade(true)
                                .build(),
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (bottomFadeFraction > 0.002f || sideFadeFraction > 0.002f) {
                                        Modifier.flagshipCoverMorphFade(
                                            bottomShare = { bottomFadeFraction },
                                            sideShare = { sideFadeFraction },
                                        )
                                    } else {
                                        Modifier
                                    },
                                ),
                        )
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
            }

            // ── Layer 3: Progressive 40dp CoverFrost & Glare-Aware ControlsShade ──
            if (edgeToEdge && frostAlpha > 0.004f) {
                FlagshipCoverFrost(
                    glassState = glassState,
                    url = artUrl,
                    colors = ambient,
                    alpha = { frostAlpha },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (edgeToEdge && sp > 0.45f) {
                FlagshipControlsShade(
                    progressProvider = { sp },
                    maxHeight = fullHeightDp,
                    fadeProvider = { 1f - pageEased },
                    glareProvider = ambient::glare,
                )
            }

            // ── Layer 4: Mini Chrome Crossfade (0..0.50 sheetProgress) ──
            if (sp < 0.50f) {
                val miniContentAlpha = (1f - sp / 0.50f).coerceIn(0f, 1f)
                val infoLeft = (miniArtX + miniArtSizePx + with(density) { 12.dp.toPx() }) - sheetLeft
                val trailingMargin = with(density) { 12.dp.toPx() }
                val rowWidthPx = (miniWidthPx - (miniArtSizePx + with(density) { 20.dp.toPx() })).coerceAtLeast(40f)
                val topInSheet = miniTopPx - sheetTop
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .offset { IntOffset(infoLeft.roundToInt(), topInSheet.roundToInt()) }
                        .size(
                            width = with(density) { (rowWidthPx - trailingMargin).coerceAtLeast(40f).toDp() },
                            height = with(density) { miniHeightActualPx.toDp() },
                        )
                        .graphicsLayer { alpha = miniContentAlpha },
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

            // ── Layer 5: Morphing Pill Pages (Lyrics or Queue growing out of PagesPill half) ──
            val contentBottomInsetDp = with(density) {
                controlsHeightPx.toDp().coerceAtLeast(160.dp)
            }
            val currentLyricPreview = remember(MusicPlayerState.lyrics.size, positionMs) {
                MusicPlayerState.lyrics.lastOrNull { it.timeMs <= positionMs }?.text
            }
            val nextQueueTrack = remember(MusicPlayerState.queue.size, MusicPlayerState.queueIndex) {
                MusicPlayerState.queue.getOrNull(MusicPlayerState.queueIndex + 1)
            }

            if (pageProgress > 0.002f && sp > 0.35f) {
                val activeSourceRect = if (activePageKind == 2) queuePillBounds else lyricsPillBounds
                FlagshipPillMorphSurface(
                    sourceRect = activeSourceRect,
                    containerWidthPx = fullWidthPx,
                    containerHeightPx = fullHeightPx,
                    progress = pageProgress,
                    tintColor = ambient.seam(),
                    modifier = Modifier.fillMaxSize(),
                ) { _ ->
                    if (activePageKind == 2) {
                        FlagshipQueueScreen(
                            currentTrack = track,
                            isPlaying = isPlaying,
                            isFavorite = isFavorite,
                            contentBottomInset = contentBottomInsetDp,
                            onClose = {
                                MusicPlayerState.lyricsOpen = false
                                MusicPlayerState.queueOpen = false
                            },
                            onToggleFavorite = { MusicPlayerState.toggleFavorite(track) },
                            onOpenMenu = { expandMenuVisible = true },
                        )
                    } else {
                        FlagshipLyricsScreen(
                            track = track,
                            isPlaying = isPlaying,
                            isFavorite = isFavorite,
                            contentBottomInset = contentBottomInsetDp,
                            softLightOnBackdrop = backdropMode != SettingsStore.FLAGSHIP_BACKDROP_BLACK,
                            onClose = {
                                MusicPlayerState.lyricsOpen = false
                                MusicPlayerState.queueOpen = false
                            },
                            onToggleFavorite = { MusicPlayerState.toggleFavorite(track) },
                            onOpenMenu = { expandMenuVisible = true },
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
            // Fades in cleanly for expanded sheet; hides smoothly if Lyrics Immersive mode kicks in
            val baseChromeAlpha = ((sp - 0.35f) / 0.55f).coerceIn(0f, 1f)
            val immersiveAlpha by animateFloatAsState(
                targetValue = if (lyricsImmersive && isLyricsOpen) 0f else 1f,
                animationSpec = tween(260),
                label = "flagshipChromeImmersive",
            )
            val chromeAlpha = baseChromeAlpha * immersiveAlpha
            val playerOnlyAlpha = (1f - pageEased * 2.2f).coerceIn(0f, 1f)
            val controlsYShift = -FlagshipControlsDrawShift * (1f - pageEased * 0.45f)

            if (chromeAlpha > 0.005f) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .onSizeChanged { controlsHeightPx = it.height }
                        .padding(bottom = navBottomDp + 16.dp)
                        .graphicsLayer { alpha = chromeAlpha },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset(y = controlsYShift),
                    ) {
                        Spacer(Modifier.height(16.dp))
                        Box(
                            modifier = Modifier.graphicsLayer { alpha = playerOnlyAlpha },
                        ) {
                            FlagshipSongInfoRow(
                                track = track,
                                isFavorite = isFavorite,
                                menuExpanded = expandMenuVisible,
                                onToggleFavorite = { MusicPlayerState.toggleFavorite(track) },
                                onToggleMenu = { ax, ay ->
                                    expandAnchorX = ax
                                    expandAnchorY = ay
                                    expandMenuVisible = !expandMenuVisible
                                },
                                onTitlePositioned = { titleSourceRect = it },
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        FlagshipProgressSlider(
                            positionMs = positionMs,
                            durationMs = durationMs,
                            onSeek = { MusicPlayerState.seekTo(it) },
                        )
                    }

                    Spacer(Modifier.height(22.dp))

                    FlagshipTransportRow(
                        layoutMode = transportMode,
                        isPlaying = isPlaying,
                        isLoading = isLoading,
                        playbackState = playbackState,
                        repeatMode = repeatMode,
                        queueOpen = isQueueOpen,
                        onPlayPause = { MusicPlayerState.togglePlayPause() },
                        onPrevious = { MusicPlayerState.skipPrevious(forcePrevious = false) },
                        onNext = { MusicPlayerState.skipNext() },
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

                    Spacer(Modifier.height(18.dp))

                    if (barMode == SettingsStore.FLAGSHIP_BAR_STACK && !isPageOpen) {
                        FlagshipCardDeck(
                            currentLyricText = currentLyricPreview,
                            nextTrack = nextQueueTrack,
                            audioOutputState = audioOutputState,
                            onToggleLyrics = {
                                MusicPlayerState.queueOpen = false
                                MusicPlayerState.lyricsOpen = true
                            },
                            onToggleQueue = {
                                MusicPlayerState.lyricsOpen = false
                                MusicPlayerState.queueOpen = true
                            },
                            onOpenOutputPopup = onOpenOutputPopup,
                            onLyricsCardBounds = { lyricsPillBounds = it },
                            onQueueCardBounds = { queuePillBounds = it },
                        )
                    } else {
                        FlagshipBottomBar(
                            audioOutputState = audioOutputState,
                            lyricsOpen = isLyricsOpen,
                            queueOpen = isQueueOpen,
                            pageProgress = pageProgress,
                            onOpenOutputPopup = onOpenOutputPopup,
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
                        )
                    }
                }
            }

            // ── Layer 7: Top Bending Pull-Down Handle ──
            if (sp > 0.72f) {
                FlagshipPlayerHandle(
                    sheetProgress = sp,
                    statusTop = statusTopDp,
                    enabled = sp > 0.78f,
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

            // ── Layer 8: Staggered Blurred Expand Menu Overlay (chevron action sheet) ──
            FlagshipExpandMenuOverlay(
                visible = expandMenuVisible,
                isFavorite = isFavorite,
                shuffleEnabled = shuffleEnabled,
                repeatMode = repeatMode,
                onDismiss = { expandMenuVisible = false },
                onToggleFavorite = { MusicPlayerState.toggleFavorite(track) },
                onToggleShuffle = { MusicPlayerState.toggleShuffle() },
                onToggleRepeat = { MusicPlayerState.toggleRepeat() },
                onOpenLyrics = {
                    MusicPlayerState.queueOpen = false
                    MusicPlayerState.lyricsOpen = true
                },
                onOpenQueue = {
                    MusicPlayerState.lyricsOpen = false
                    MusicPlayerState.queueOpen = true
                },
                onOpenMoreOptions = {
                    val ax = if (expandAnchorX > 0f) expandAnchorX else fullWidthPx * 0.85f
                    val ay = if (expandAnchorY > 0f) expandAnchorY else fullHeightPx * 0.65f
                    onOpenMoreMenu(ax, ay)
                },
            )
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
                Spacer(Modifier.height(14.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .height(20.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.flagship_output_phone),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(Color.White),
                            modifier = Modifier.size(11.dp),
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .height(20.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .padding(horizontal = 12.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.flagship_lyrics),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(Color.White),
                            modifier = Modifier.size(11.dp),
                        )
                        Image(
                            painter = painterResource(R.drawable.flagship_queue),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(Color.White),
                            modifier = Modifier.size(11.dp),
                        )
                    }
                }
            }
        }
    }
}
