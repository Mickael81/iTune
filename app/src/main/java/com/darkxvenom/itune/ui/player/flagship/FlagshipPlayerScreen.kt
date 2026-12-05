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

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.view.HapticFeedbackConstants
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size as CoilSize
import com.darkxvenom.itune.R
import com.darkxvenom.itune.audio.AudioEngineManager
import com.darkxvenom.itune.audio.AudioOutputManager
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.backend.highQualityThumbnail
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.ui.player.SFProDisplay
import com.darkxvenom.itune.ui.player.styles.makeStyleTimeString
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val EdgeCoverFraction = 0.63f
private val HeaderArtSize = 60.dp
private val HeaderArtX = 32.dp
private val HeaderArtTopFromStatus = 26.dp

private fun smoothstep(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun lerpF(start: Float, stop: Float, t: Float): Float = start + (stop - start) * t

/**
 * Self-contained Flagship Player experience with:
 * - Dedicated Mini Player <-> Fullscreen smooth 1:1 cover/pill morphing transition
 * - Ambient dynamic cover-grid AGSL shader backdrop, blurred mirror reflection, seam veil, & glare-adaptive controls shade
 * - Own Flagship Lyrics Screen (soft-light lines + depth blur + karaoke word sweep)
 * - Own Flagship Queue Screen (drag reorder + History / Now Playing / Up Next)
 * - Own iTune XML vector drawables (`R.drawable.play`, `pause`, `skip_next`, `skip_previous`, `lyrics`, `queue_music`, `repeat*`, `shuffle*`)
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
    val isLyricsOpen = MusicPlayerState.lyricsOpen
    val isQueueOpen = MusicPlayerState.queueOpen
    val isPageOpen = isLyricsOpen || isQueueOpen
    val isFavorite = MusicPlayerState.isFavorite(track.id)

    val artUrl = track.thumbnailUrl?.highQualityThumbnail() ?: track.thumbnailUrl
    val ambient = rememberFlagshipAmbientColors()
    FollowArtworkAmbient(ambient, artUrl)

    val edgeToEdge = settingsState.flagshipCoverStyle != SettingsStore.FLAGSHIP_COVER_SQUARED
    val backdropMode = settingsState.flagshipBackdrop

    val pageProgress by animateFloatAsState(
        targetValue = if (isPageOpen) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.90f, stiffness = 210f),
        label = "flagshipPageProgress",
    )

    val activeClock = rememberFlagshipAmbientClock(
        running = sp > 0.02f && backdropMode == SettingsStore.FLAGSHIP_BACKDROP_AMBIENT,
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val fullWidthDp = maxWidth
        val fullHeightDp = maxHeight
        val fullWidthPx = with(density) { fullWidthDp.toPx() }
        val fullHeightPx = with(density) { fullHeightDp.toPx() }
        val statusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val statusTopPx = with(density) { statusTopDp.toPx() }

        // Mini player start geometry (aligned symmetrically with FlagshipMiniPlayerBar)
        val miniMarginPx = with(density) { FlagshipMiniHorizontalMargin.toPx() }
        val miniHeightPx = with(density) { FlagshipMiniHeight.toPx() }
        val miniDefaultLeftPx = miniMarginPx
        val miniDefaultWidthPx = (fullWidthPx - miniMarginPx * 2f).coerceAtLeast(1f)
        val miniDefaultTopPx = fullHeightPx - navBottomDp.let { with(density) { (it + 76.dp).toPx() } } - miniHeightPx

        val miniLeftPx = miniPlayerRectPx?.left ?: miniDefaultLeftPx
        val miniTopPx = miniPlayerRectPx?.top ?: miniDefaultTopPx
        val miniWidthPx = miniPlayerRectPx?.width?.coerceAtLeast(1f) ?: miniDefaultWidthPx
        val miniHeightActualPx = miniPlayerRectPx?.height?.coerceAtLeast(1f) ?: miniHeightPx

        val miniArtOffsetPx = with(density) { 8.dp.toPx() }
        val miniArtSizePx = with(density) { FlagshipMiniArtSize.toPx() }
        val miniArtX = miniLeftPx + miniArtOffsetPx
        val miniArtY = miniTopPx + (miniHeightActualPx - miniArtSizePx) * 0.5f

        // Fullscreen cover geometry
        val fullCoverH = if (edgeToEdge) {
            fullHeightPx * EdgeCoverFraction
        } else {
            val topLimit = statusTopPx + with(density) { 42.dp.toPx() }
            val maxSide = (fullHeightPx * 0.56f - topLimit).coerceAtLeast(180f)
            minOf(fullWidthPx - with(density) { 48.dp.toPx() }, maxSide).coerceAtLeast(180f)
        }
        val fullCoverW = if (edgeToEdge) fullWidthPx else fullCoverH
        val fullCoverX = (fullWidthPx - fullCoverW) * 0.5f
        val fullCoverY = if (edgeToEdge) 0f else statusTopPx + with(density) { 44.dp.toPx() }

        // Lyrics/Queue top-left header thumbnail target geometry
        val hdrArtSizePx = with(density) { HeaderArtSize.toPx() }
        val hdrArtX = with(density) { HeaderArtX.toPx() }
        val hdrArtY = statusTopPx + with(density) { HeaderArtTopFromStatus.toPx() }

        // Horizontal cover swipe state for skip next/prev
        val swipeOffsetX = remember { Animatable(0f) }
        var heartBurstCount by remember { mutableStateOf(0) }
        var heartBurstOffset by remember { mutableStateOf(Offset.Zero) }
        val heartBurstAlpha = remember { Animatable(0f) }
        val heartBurstScale = remember { Animatable(0.5f) }

        LaunchedEffect(heartBurstCount) {
            if (heartBurstCount > 0) {
                heartBurstAlpha.snapTo(1f)
                heartBurstScale.snapTo(0.55f)
                launch { heartBurstScale.animateTo(1.45f, spring(dampingRatio = 0.55f, stiffness = 280f)) }
                launch { heartBurstAlpha.animateTo(0f, tween(650, delayMillis = 120)) }
            }
        }

        // Expanding / collapsing outer sheet container (from mini capsule -> fullscreen)
        val containerLeftPx = lerpF(miniLeftPx, 0f, sp)
        val containerTopPx = lerpF(miniTopPx, 0f, sp)
        val containerWidthPx = lerpF(miniWidthPx, fullWidthPx, sp)
        val containerHeightPx = lerpF(miniHeightActualPx, fullHeightPx, sp)
        val containerRadiusDp = with(density) { lerpF(FlagshipMiniCornerRadius.toPx(), 0f, smoothstep(sp)).toDp() }
        val containerShape = RoundedCornerShape(containerRadiusDp.coerceAtLeast(0.dp))

        // Dim background behind rising sheet
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = (0.48f * sp).coerceIn(0f, 0.48f))),
        )

        Box(
            modifier = Modifier
                .offset { IntOffset(containerLeftPx.roundToInt(), containerTopPx.roundToInt()) }
                .size(
                    width = with(density) { containerWidthPx.toDp() },
                    height = with(density) { containerHeightPx.toDp() },
                )
                .clip(containerShape)
                .background(Color(0xF0131318)),
        ) {
            // Unshifted full-screen coordinate canvas inside the clipping sheet container
            Box(
                modifier = Modifier
                    .offset { IntOffset(-containerLeftPx.roundToInt(), -containerTopPx.roundToInt()) }
                    .requiredSize(fullWidthDp, fullHeightDp),
            ) {
                val backdropReveal = ((sp - 0.08f) / 0.36f).coerceIn(0f, 1f)

                // ── 1. Flagship Dedicated Backdrop Layer ──
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = backdropReveal },
                ) {
                    when (backdropMode) {
                        SettingsStore.FLAGSHIP_BACKDROP_BLACK -> {
                            Spacer(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black),
                            )
                        }
                        SettingsStore.FLAGSHIP_BACKDROP_GRADIENT -> {
                            FlagshipCoverGradientBackdrop(
                                url = artUrl,
                                fallbackColors = ambient,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        else -> {
                            FlagshipAmbientBackdrop(
                                colors = ambient,
                                time = activeClock,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    // Subtle darkening when Lyrics or Queue page opens for crisp typography contrast
                    if (pageProgress > 0.005f) {
                        Spacer(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.24f * pageProgress)),
                        )
                    }
                }

                // ── 2. Cover Pause Magnify & Saturation ──
                val coverMagnify by animateFloatAsState(
                    targetValue = if (isPlaying) 1.045f else 0.985f,
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 120f),
                    label = "coverMagnify",
                )
                val coverSaturation by animateFloatAsState(
                    targetValue = if (isPlaying) 1f else 0.80f,
                    animationSpec = tween(380, easing = FastOutSlowInEasing),
                    label = "coverSaturation",
                )

                // ── 3. Edge-to-Edge Blurred Mirror Reflection & Seam Veil ──
                val showReflection = edgeToEdge && backdropMode != SettingsStore.FLAGSHIP_BACKDROP_BLACK
                val reflectionAlpha = (((sp - 0.45f) / 0.4f).coerceIn(0f, 1f) * (1f - pageProgress)).coerceIn(0f, 1f)
                if (showReflection && !artUrl.isNullOrBlank() && reflectionAlpha > 0.005f) {
                    val seamTopPx = fullCoverY + fullCoverH - 2f
                    val reflectionHeightPx = (fullHeightPx - seamTopPx).coerceAtLeast(1f)
                    Box(
                        modifier = Modifier
                            .offset { IntOffset((fullCoverX + swipeOffsetX.value).roundToInt(), seamTopPx.roundToInt()) }
                            .size(
                                width = with(density) { fullCoverW.toDp() },
                                height = with(density) { reflectionHeightPx.toDp() },
                            ),
                    ) {
                        FlagshipCoverReflection(
                            url = artUrl,
                            coverHeight = { fullCoverH },
                            magnify = { coverMagnify },
                            alpha = { reflectionAlpha },
                            modifier = Modifier.fillMaxSize(),
                        )
                        FlagshipCoverVeil(
                            colors = ambient,
                            alpha = { reflectionAlpha },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                // ── 4. Morphing Cover Artwork (Mini Pill <-> Expanded Cover <-> Lyrics/Queue Header Thumb) ──
                val growT = smoothstep(sp)
                val travelT = 1f - (1f - sp) * (1f - sp)
                val artExpandedW = lerpF(miniArtSizePx, fullCoverW, growT)
                val artExpandedH = lerpF(miniArtSizePx, fullCoverH, growT)
                val artExpandedX = lerpF(miniArtX + miniArtSizePx * 0.5f, fullCoverX + fullCoverW * 0.5f, travelT) - artExpandedW * 0.5f
                val artExpandedY = lerpF(miniArtY + miniArtSizePx * 0.5f, fullCoverY + fullCoverH * 0.5f, travelT) - artExpandedH * 0.5f

                val curArtX = lerpF(artExpandedX, hdrArtX, pageProgress) + swipeOffsetX.value * (1f - pageProgress)
                val curArtY = lerpF(artExpandedY, hdrArtY, pageProgress)
                val curArtW = lerpF(artExpandedW, hdrArtSizePx, pageProgress)
                val curArtH = lerpF(artExpandedH, hdrArtSizePx, pageProgress)

                val targetCornerDp = if (edgeToEdge) 0f else 22f
                val expandedCorner = lerpF(FlagshipMiniArtRadius.value, targetCornerDp, growT)
                val curCornerDp = lerpF(expandedCorner, 12f, pageProgress).coerceAtLeast(0f)

                val artSatMatrix = remember { ColorMatrix() }
                val edgeFeatherStrength = (sp * (1f - pageProgress) * if (edgeToEdge) 1f else 0f).coerceIn(0f, 1f)

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .offset { IntOffset(curArtX.roundToInt(), curArtY.roundToInt()) }
                        .size(
                            width = with(density) { curArtW.toDp() },
                            height = with(density) { curArtH.toDp() },
                        )
                        .graphicsLayer {
                            val zoom = lerpF(1f, coverMagnify, sp * (1f - pageProgress))
                            scaleX = zoom
                            scaleY = zoom
                            compositingStrategy = if (edgeFeatherStrength > 0.02f) {
                                CompositingStrategy.Offscreen
                            } else {
                                CompositingStrategy.Auto
                            }
                            if (coverSaturation < 0.995f && sp > 0.25f) {
                                artSatMatrix.setToSaturation(coverSaturation)
                                colorFilter = ColorFilter.colorMatrix(artSatMatrix)
                            }
                        }
                        .clip(RoundedCornerShape(curCornerDp.dp))
                        .background(Color(0xFF1E1E24))
                        .drawWithContent {
                            drawContent()
                            if (edgeFeatherStrength > 0.02f) {
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0f to Color.Black,
                                        (0.68f - 0.12f * edgeFeatherStrength) to Color.Black,
                                        1f to Color.Black.copy(alpha = 1f - 0.85f * edgeFeatherStrength),
                                    ),
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                        }
                        .then(
                            if (sp > 0.92f && !isPageOpen) {
                                Modifier
                                    .pointerInput(track.id) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            var dragX = 0f
                                            val sloppy = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                                                change.consume()
                                                dragX = over
                                            } ?: return@awaitEachGesture
                                            scope.launch { swipeOffsetX.snapTo(dragX * 0.8f) }
                                            horizontalDrag(sloppy.id) { ch ->
                                                dragX += ch.positionChange().x
                                                ch.consume()
                                                scope.launch { swipeOffsetX.snapTo(dragX * 0.85f) }
                                            }
                                            val threshold = size.width * 0.22f
                                            scope.launch {
                                                when {
                                                    dragX < -threshold && MusicPlayerState.hasNextTrack() -> {
                                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                                        MusicPlayerState.skipNext()
                                                    }
                                                    dragX > threshold && MusicPlayerState.hasPreviousTrack() -> {
                                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                                        MusicPlayerState.skipPrevious(forcePrevious = true)
                                                    }
                                                }
                                                swipeOffsetX.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 360f))
                                            }
                                        }
                                    }
                                    .pointerInput(track.id, isFavorite) {
                                        detectTapGestures(
                                            onDoubleTap = { tapOffset ->
                                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                                heartBurstOffset = tapOffset
                                                heartBurstCount++
                                                MusicPlayerState.toggleFavorite(track)
                                            },
                                        )
                                    }
                            } else Modifier,
                        ),
                ) {
                    if (!artUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(artUrl)
                                .size(CoilSize(1200, 1200))
                                .crossfade(true)
                                .build(),
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_itune_waves),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.55f),
                            modifier = Modifier.size(64.dp),
                        )
                    }

                    // Double-tap heart burst feedback on artwork
                    if (heartBurstAlpha.value > 0.01f) {
                        Icon(
                            painter = painterResource(R.drawable.ic_star_filled),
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

                // ── 5. Glare-Adaptive Controls Shade (ensures crisp white controls over light covers) ──
                if (edgeToEdge) {
                    FlagshipControlsShade(
                        progressProvider = { sp },
                        maxHeight = fullHeightDp,
                        fadeProvider = { 1f - pageProgress },
                        glareProvider = ambient::glare,
                    )
                }

                // ── 6. Mini Pill Crossfade Elements during early open / final minimize (sp < 0.45) ──
                if (sp < 0.48f) {
                    val miniAlpha = (1f - sp / 0.45f).coerceIn(0f, 1f)
                    val infoLeft = miniArtX + miniArtSizePx + with(density) { 12.dp.toPx() }
                    val infoWidth = (miniWidthPx - miniArtSizePx - with(density) { 120.dp.toPx() }).coerceAtLeast(40f)
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier
                            .offset { IntOffset(infoLeft.roundToInt(), miniTopPx.roundToInt()) }
                            .size(
                                width = with(density) { infoWidth.toDp() },
                                height = with(density) { miniHeightActualPx.toDp() },
                            )
                            .graphicsLayer { alpha = miniAlpha },
                    ) {
                        Column {
                            Text(
                                text = track.title,
                                color = Color.White,
                                fontFamily = SFProDisplay,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (track.artists.isNotBlank()) {
                                Text(
                                    text = track.artists,
                                    color = Color.White.copy(alpha = 0.68f),
                                    fontFamily = SFProDisplay,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                // ── 7. Top Morphing Pill Handle (when expanded) ──
                if (sp > 0.72f) {
                    val handleAlpha = ((sp - 0.72f) / 0.25f).coerceIn(0f, 1f)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = statusTopDp + 8.dp)
                            .size(width = 76.dp, height = 24.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    if (isPageOpen) {
                                        MusicPlayerState.lyricsOpen = false
                                        MusicPlayerState.queueOpen = false
                                    } else {
                                        onCollapse()
                                    }
                                },
                            )
                            .graphicsLayer { alpha = handleAlpha },
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 38.dp, height = 4.5.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.42f)),
                        )
                    }
                }

                // ── 8. Expanded Controls Height & Layout Coordinates ──
                val bottomControlsPad = navBottomDp + 10.dp
                val pageContentBottomInset = navBottomDp + 245.dp

                // ── 9. Own Flagship Lyrics Screen & Own Flagship Queue Screen ──
                if (pageProgress > 0.005f) {
                    if (isLyricsOpen) {
                        FlagshipLyricsScreen(
                            track = track,
                            softLightOnBackdrop = backdropMode == SettingsStore.FLAGSHIP_BACKDROP_AMBIENT,
                            contentBottomInset = pageContentBottomInset,
                            onClose = { MusicPlayerState.lyricsOpen = false },
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(12f)
                                .graphicsLayer {
                                    alpha = pageProgress
                                    translationY = (1f - pageProgress) * with(density) { 42.dp.toPx() }
                                },
                        )
                    } else if (isQueueOpen) {
                        FlagshipQueueScreen(
                            currentTrack = track,
                            isPlaying = isPlaying,
                            contentBottomInset = pageContentBottomInset,
                            onClose = { MusicPlayerState.queueOpen = false },
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(12f)
                                .graphicsLayer {
                                    alpha = pageProgress
                                    translationY = (1f - pageProgress) * with(density) { 42.dp.toPx() }
                                },
                        )
                    }
                }

                // ── 10. Morphing Page Header Title & Favorite (visible while Lyrics or Queue open) ──
                if (pageProgress > 0.01f && sp > 0.55f) {
                    val hdrInfoX = HeaderArtX + HeaderArtSize + 16.dp
                    val hdrInfoEndPad = HeaderArtX + 46.dp
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                top = statusTopDp + HeaderArtTopFromStatus + 10.dp,
                                start = hdrInfoX,
                                end = hdrInfoEndPad,
                            )
                            .zIndex(14f)
                            .graphicsLayer {
                                alpha = pageProgress * sp
                                translationY = (1f - pageProgress) * with(density) { 28.dp.toPx() }
                            },
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                color = Color.White,
                                fontFamily = SFProDisplay,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                maxLines = 1,
                                modifier = Modifier.basicMarquee(
                                    iterations = Int.MAX_VALUE,
                                    initialDelayMillis = 2200,
                                    velocity = 26.dp,
                                ),
                            )
                            if (track.artists.isNotBlank()) {
                                Text(
                                    text = track.artists,
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontFamily = SFProDisplay,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    modifier = Modifier.basicMarquee(
                                        iterations = Int.MAX_VALUE,
                                        initialDelayMillis = 2200,
                                        velocity = 26.dp,
                                    ),
                                )
                            }
                        }
                    }
                }

                // ── 11. Flagship Bottom Controls Dock (Song Info, Progress Slider, XML Transport, Volume & Pages Pill) ──
                val controlsReveal = ((sp - 0.35f) / 0.55f).coerceIn(0f, 1f)
                if (controlsReveal > 0.005f) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .widthIn(max = 580.dp)
                            .fillMaxWidth()
                            .padding(bottom = bottomControlsPad)
                            .zIndex(15f)
                            .graphicsLayer {
                                alpha = controlsReveal
                                translationY = (1f - controlsReveal) * with(density) { 48.dp.toPx() }
                            },
                    ) {
                        // Song Info Row (collapses smoothly as page header takes over)
                        if (pageProgress < 0.99f) {
                            FlagshipSongInfoRow(
                                track = track,
                                isFavorite = isFavorite,
                                onToggleFavorite = {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    MusicPlayerState.toggleFavorite(track)
                                },
                                onOpenMore = onOpenMoreMenu,
                                modifier = Modifier
                                    .padding(horizontal = 28.dp)
                                    .graphicsLayer {
                                        alpha = 1f - pageProgress
                                        translationY = -pageProgress * with(density) { 28.dp.toPx() }
                                    },
                            )
                            Spacer(Modifier.height(14.dp * (1f - pageProgress)))
                        }

                        // Contextual Floating Action Pills above seekbar while Lyrics / Queue page is open
                        if (pageProgress > 0.05f) {
                            FlagshipPageActionRow(
                                isLyricsOpen = isLyricsOpen,
                                isQueueOpen = isQueueOpen,
                                isFavorite = isFavorite,
                                onCollapsePage = {
                                    MusicPlayerState.lyricsOpen = false
                                    MusicPlayerState.queueOpen = false
                                },
                                onToggleFavorite = {
                                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    MusicPlayerState.toggleFavorite(track)
                                },
                                onOpenMore = onOpenMoreMenu,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 28.dp, vertical = 6.dp)
                                    .graphicsLayer { alpha = pageProgress },
                            )
                        }

                        // Elastic Seek Slider
                        FlagshipProgressSlider(
                            hideQualityTag = settingsState.hideQualityTag,
                            onOpenEnginePopup = onOpenEnginePopup,
                            modifier = Modifier.padding(horizontal = 28.dp),
                        )

                        Spacer(Modifier.height(18.dp))

                        // Own XML Transport Row (R.drawable.skip_previous, play/pause, skip_next)
                        FlagshipTransportRow(
                            compact = settingsState.flagshipTransportLayout == SettingsStore.FLAGSHIP_TRANSPORT_COMPACT,
                            queueOpen = isQueueOpen,
                            onToggleQueue = {
                                if (MusicPlayerState.queueOpen) {
                                    MusicPlayerState.queueOpen = false
                                } else {
                                    MusicPlayerState.lyricsOpen = false
                                    MusicPlayerState.queueOpen = true
                                }
                            },
                            modifier = Modifier.padding(horizontal = 24.dp),
                        )

                        Spacer(Modifier.height(18.dp))

                        // Flagship Volume Bar + Output Device Pill + Lyrics/Queue Segmented Pill
                        FlagshipBottomBar(
                            audioOutputSummary = audioOutputState.activeSummary,
                            outputIconRes = audioOutputState.capsuleIconRes,
                            isLyricsOpen = isLyricsOpen,
                            isQueueOpen = isQueueOpen,
                            onOpenOutput = onOpenOutputPopup,
                            onToggleLyrics = {
                                if (MusicPlayerState.lyricsOpen) {
                                    MusicPlayerState.lyricsOpen = false
                                } else {
                                    MusicPlayerState.queueOpen = false
                                    MusicPlayerState.lyricsOpen = true
                                }
                            },
                            onToggleQueue = {
                                if (MusicPlayerState.queueOpen) {
                                    MusicPlayerState.queueOpen = false
                                } else {
                                    MusicPlayerState.lyricsOpen = false
                                    MusicPlayerState.queueOpen = true
                                }
                            },
                            modifier = Modifier.padding(horizontal = 28.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FlagshipSongInfoRow(
    track: MusicTrack,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onOpenMore: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var moreCenterX by remember { mutableFloatStateOf(0f) }
    var moreCenterY by remember { mutableFloatStateOf(0f) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title.ifBlank { "No Title" },
                color = Color.White,
                fontFamily = SFProDisplay,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                maxLines = 1,
                modifier = Modifier.basicMarquee(
                    iterations = Int.MAX_VALUE,
                    initialDelayMillis = 2500,
                    velocity = 28.dp,
                ),
            )
            if (track.artists.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = track.artists,
                    color = Color.White.copy(alpha = 0.72f),
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.Medium,
                    fontSize = 16.sp,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(
                        iterations = Int.MAX_VALUE,
                        initialDelayMillis = 2500,
                        velocity = 28.dp,
                    ),
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        FlagshipGlassCircleButton(
            iconRes = if (isFavorite) R.drawable.ic_star_filled else R.drawable.ic_star_outline,
            tint = if (isFavorite) Color(0xFFFFD60A) else Color.White.copy(alpha = 0.9f),
            containerColor = if (isFavorite) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.14f),
            onClick = onToggleFavorite,
        )

        Spacer(Modifier.width(8.dp))

        FlagshipGlassCircleButton(
            iconRes = R.drawable.more_horiz,
            tint = Color.White.copy(alpha = 0.92f),
            containerColor = Color.White.copy(alpha = 0.14f),
            onClick = { onOpenMore(moreCenterX, moreCenterY) },
            modifier = Modifier.onGloballyPositioned { coords ->
                val b = coords.boundsInRoot()
                moreCenterX = b.center.x
                moreCenterY = b.center.y
            },
        )
    }
}

@Composable
private fun FlagshipPageActionRow(
    isLyricsOpen: Boolean,
    isQueueOpen: Boolean,
    isFavorite: Boolean,
    onCollapsePage: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenMore: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var moreX by remember { mutableFloatStateOf(0f) }
    var moreY by remember { mutableFloatStateOf(0f) }
    val shuffleOn = MusicPlayerState.shuffleEnabled
    val repeatMode = MusicPlayerState.repeatMode
    val endlessOn = MusicPlayerState.endlessQueueEnabled

    Row(
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        if (isQueueOpen) {
            FlagshipGlassCircleButton(
                iconRes = if (shuffleOn) R.drawable.shuffle_on else R.drawable.shuffle,
                tint = Color.White,
                containerColor = if (shuffleOn) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.14f),
                onClick = { MusicPlayerState.toggleShuffle() },
            )
            Spacer(Modifier.width(8.dp))
            FlagshipGlassCircleButton(
                iconRes = when (repeatMode) {
                    Player.REPEAT_MODE_ONE -> R.drawable.repeat_one_on
                    Player.REPEAT_MODE_ALL -> R.drawable.repeat_on
                    else -> R.drawable.repeat
                },
                tint = Color.White,
                containerColor = if (repeatMode != Player.REPEAT_MODE_OFF) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.14f),
                onClick = { MusicPlayerState.toggleRepeat() },
            )
            Spacer(Modifier.width(8.dp))
            FlagshipGlassCircleButton(
                iconRes = R.drawable.ic_infinite_queue,
                tint = Color.White,
                containerColor = if (endlessOn) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.14f),
                onClick = { MusicPlayerState.toggleEndlessQueue() },
            )
            Spacer(Modifier.width(8.dp))
        } else if (isLyricsOpen) {
            FlagshipGlassCircleButton(
                iconRes = if (isFavorite) R.drawable.ic_star_filled else R.drawable.ic_star_outline,
                tint = if (isFavorite) Color(0xFFFFD60A) else Color.White,
                containerColor = if (isFavorite) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.14f),
                onClick = onToggleFavorite,
            )
            Spacer(Modifier.width(8.dp))
            FlagshipGlassCircleButton(
                iconRes = R.drawable.more_horiz,
                tint = Color.White,
                containerColor = Color.White.copy(alpha = 0.14f),
                onClick = { onOpenMore(moreX, moreY) },
                modifier = Modifier.onGloballyPositioned { coords ->
                    val b = coords.boundsInRoot()
                    moreX = b.center.x
                    moreY = b.center.y
                },
            )
            Spacer(Modifier.width(8.dp))
        }

        FlagshipGlassCircleButton(
            iconRes = R.drawable.expand_more,
            tint = Color.White,
            containerColor = Color.White.copy(alpha = 0.16f),
            onClick = onCollapsePage,
        )
    }
}

@Composable
private fun FlagshipGlassCircleButton(
    @DrawableRes iconRes: Int,
    tint: Color,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 460f),
        label = "glassCircleScale",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(34.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(containerColor)
            .border(0.5.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun FlagshipProgressSlider(
    hideQualityTag: Boolean,
    onOpenEnginePopup: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val audioEngineState by AudioEngineManager.state.collectAsStateWithLifecycle()
    val duration = MusicPlayerState.durationMs.coerceAtLeast(1L)
    var isDragging by remember { mutableStateOf(false) }
    var dragFrac by remember { mutableFloatStateOf(0f) }
    var pillCenterX by remember { mutableFloatStateOf(0f) }
    var pillCenterY by remember { mutableFloatStateOf(0f) }

    val displayPos = if (isDragging) (dragFrac * duration).toLong() else MusicPlayerState.positionMs
    val progressFrac = if (isDragging) dragFrac else (MusicPlayerState.positionMs.toFloat() / duration).coerceIn(0f, 1f)

    val holdWeight by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "seekHoldWeight",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .pointerInput(duration) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        isDragging = true
                        dragFrac = (down.position.x / width).coerceIn(0f, 1f)
                        down.consume()
                        while (true) {
                            val event = awaitPointerEvent()
                            val ch = event.changes.firstOrNull { it.id == down.id }
                            if (ch == null || !ch.pressed) break
                            dragFrac = (ch.position.x / width).coerceIn(0f, 1f)
                            ch.consume()
                        }
                        MusicPlayerState.seekTo((dragFrac * duration).roundToInt().toLong())
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        isDragging = false
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackH = lerpF(5.5.dp.toPx(), 10.dp.toPx(), holdWeight)
                val cy = size.height * 0.5f
                val top = cy - trackH * 0.5f
                val radius = CornerRadius(trackH * 0.5f, trackH * 0.5f)
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.22f + 0.08f * holdWeight),
                    topLeft = Offset(0f, top),
                    size = Size(size.width, trackH),
                    cornerRadius = radius,
                )
                val fillW = (size.width * progressFrac.coerceIn(0f, 1f)).coerceAtLeast(if (progressFrac > 0f) trackH else 0f)
                if (fillW > 0f) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.88f + 0.12f * holdWeight),
                        topLeft = Offset(0f, top),
                        size = Size(fillW, trackH),
                        cornerRadius = radius,
                    )
                }
            }
        }

        Spacer(Modifier.height(2.dp))

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = makeStyleTimeString(displayPos),
                color = Color.White.copy(alpha = 0.65f),
                fontFamily = SFProDisplay,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
            )
            if (!hideQualityTag) {
                val badge = audioEngineState.pillBadge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .onGloballyPositioned { coords ->
                            val b = coords.boundsInRoot()
                            pillCenterX = b.center.x
                            pillCenterY = b.center.y
                        }
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onOpenEnginePopup(pillCenterX, pillCenterY)
                        }
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Icon(
                        painter = painterResource(badge.iconRes),
                        contentDescription = badge.text,
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = badge.text,
                        color = Color.White.copy(alpha = 0.9f),
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
            }
            val remaining = (duration - displayPos).coerceAtLeast(0L)
            Text(
                text = "-${makeStyleTimeString(remaining)}",
                color = Color.White.copy(alpha = 0.65f),
                fontFamily = SFProDisplay,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun FlagshipTransportRow(
    compact: Boolean,
    queueOpen: Boolean,
    onToggleQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val isPlaying = MusicPlayerState.isPlaying
    val ended = MusicPlayerState.playbackState == Player.STATE_ENDED
    val repeatMode = MusicPlayerState.repeatMode
    var holdingFast by remember { mutableStateOf(false) }

    val onPlayPause: () -> Unit = {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (ended) {
            MusicPlayerState.seekTo(0L)
            MusicPlayerState.togglePlayPause()
        } else {
            MusicPlayerState.togglePlayPause()
        }
    }

    Row(
        horizontalArrangement = if (compact) Arrangement.SpaceBetween else Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        if (compact) {
            FlagshipTransportButton(
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onToggleQueue()
                },
                touchSize = 44.dp,
            ) {
                Icon(
                    painter = painterResource(R.drawable.queue_music),
                    contentDescription = "Queue",
                    tint = Color.White.copy(alpha = if (queueOpen) 1f else 0.72f),
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        // Previous Button using iTune's own XML icon R.drawable.skip_previous
        FlagshipTransportButton(
            onClick = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                MusicPlayerState.skipPrevious()
            },
            touchSize = if (compact) 48.dp else 64.dp,
        ) {
            Icon(
                painter = painterResource(R.drawable.skip_previous),
                contentDescription = "Previous",
                tint = Color.White,
                modifier = if (compact) {
                    Modifier.size(width = 34.dp, height = 23.dp)
                } else {
                    Modifier.size(width = 46.dp, height = 31.dp)
                },
            )
        }

        // Play / Pause Button using iTune's own XML icons R.drawable.play / R.drawable.pause / R.drawable.replay
        val playIconRes = when {
            ended -> R.drawable.replay
            isPlaying -> R.drawable.pause
            else -> R.drawable.play
        }
        FlagshipTransportButton(
            onClick = onPlayPause,
            touchSize = if (compact) 60.dp else 72.dp,
            circleColor = if (compact) Color.White else Color.Transparent,
        ) {
            AnimatedContent(
                targetState = playIconRes,
                transitionSpec = {
                    (fadeIn(tween(150)) + scaleIn(initialScale = 0.7f, animationSpec = tween(150)))
                        .togetherWith(fadeOut(tween(110)) + scaleOut(targetScale = 0.7f, animationSpec = tween(110)))
                },
                label = "flagshipMainPlayIcon",
            ) { res ->
                Icon(
                    painter = painterResource(res),
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = if (compact) Color(0xFF101014) else Color.White,
                    modifier = Modifier.size(if (compact) 26.dp else 40.dp),
                )
            }
        }

        // Next Button using iTune's own XML icon R.drawable.skip_next (with hold for 2x fast-forward!)
        FlagshipTransportButton(
            onClick = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                MusicPlayerState.skipNext()
            },
            onHoldStart = {
                holdingFast = MusicPlayerState.startFastHold()
                if (holdingFast) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            },
            onHoldEnd = {
                if (holdingFast) {
                    MusicPlayerState.endFastHold()
                    holdingFast = false
                }
            },
            touchSize = if (compact) 48.dp else 64.dp,
        ) {
            Icon(
                painter = painterResource(R.drawable.skip_next),
                contentDescription = "Next",
                tint = Color.White,
                modifier = if (compact) {
                    Modifier.size(width = 34.dp, height = 23.dp)
                } else {
                    Modifier.size(width = 46.dp, height = 31.dp)
                },
            )
        }

        if (compact) {
            FlagshipTransportButton(
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    MusicPlayerState.toggleRepeat()
                },
                touchSize = 44.dp,
            ) {
                val repRes = when (repeatMode) {
                    Player.REPEAT_MODE_ONE -> R.drawable.repeat_one_on
                    Player.REPEAT_MODE_ALL -> R.drawable.repeat_on
                    else -> R.drawable.repeat
                }
                Icon(
                    painter = painterResource(repRes),
                    contentDescription = "Repeat",
                    tint = Color.White.copy(alpha = if (repeatMode != Player.REPEAT_MODE_OFF) 1f else 0.72f),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun FlagshipTransportButton(
    onClick: () -> Unit,
    touchSize: Dp,
    circleColor: Color = Color.Transparent,
    onHoldStart: (() -> Unit)? = null,
    onHoldEnd: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.84f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 420f),
        label = "transportScale",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(touchSize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(
                when {
                    circleColor != Color.Transparent -> circleColor
                    pressed -> Color.White.copy(alpha = 0.14f)
                    else -> Color.Transparent
                },
            )
            .then(
                if (onHoldStart != null && onHoldEnd != null) {
                    Modifier.pointerInput(onClick, onHoldStart, onHoldEnd) {
                        detectTapGestures(
                            onTap = { onClick() },
                            onLongPress = { onHoldStart() },
                            onPress = {
                                tryAwaitRelease()
                                onHoldEnd()
                            },
                        )
                    }
                } else {
                    Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick)
                },
            ),
    ) {
        content()
    }
}

@Composable
private fun FlagshipBottomBar(
    audioOutputSummary: String,
    @DrawableRes outputIconRes: Int,
    isLyricsOpen: Boolean,
    isQueueOpen: Boolean,
    onOpenOutput: (Float, Float) -> Unit,
    onToggleLyrics: () -> Unit,
    onToggleQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVol = remember(audioManager) { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var currentVolFrac by remember {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol)
    }
    var draggingVol by remember { mutableStateOf(false) }

    DisposableEffect(context, audioManager) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                if (!draggingVol) {
                    currentVolFrac = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter("android.media.VOLUME_CHANGED_ACTION"),
            ContextCompat.RECEIVER_EXPORTED,
        )
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    val animatedVol by animateFloatAsState(
        targetValue = currentVolFrac,
        animationSpec = spring(dampingRatio = 1f, stiffness = 420f),
        label = "flagshipVolLine",
    )
    val volHoldWeight by animateFloatAsState(
        targetValue = if (draggingVol) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "volHoldWeight",
    )

    var outputCenterX by remember { mutableFloatStateOf(0f) }
    var outputCenterY by remember { mutableFloatStateOf(0f) }

    Column(modifier = modifier.fillMaxWidth()) {
        // Elastic Volume Row with speaker XML icons
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                painter = painterResource(R.drawable.volume_off),
                contentDescription = "Mute",
                tint = Color.White.copy(alpha = 0.62f + 0.35f * volHoldWeight),
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(10.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(26.dp)
                    .pointerInput(audioManager, maxVol) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var travelled = 0f
                            val slop = awaitHorizontalTouchSlopOrCancellation(down.id) { ch, over ->
                                ch.consume()
                                travelled = over
                            } ?: return@awaitEachGesture
                            draggingVol = true
                            val trackW = size.width.toFloat().coerceAtLeast(1f)
                            val startFrac = currentVolFrac
                            fun updateVol(raw: Float) {
                                val next = raw.coerceIn(0f, 1f)
                                currentVolFrac = next
                                audioManager.setStreamVolume(
                                    AudioManager.STREAM_MUSIC,
                                    (next * maxVol).roundToInt().coerceIn(0, maxVol),
                                    0,
                                )
                            }
                            updateVol(startFrac + travelled / trackW)
                            horizontalDrag(slop.id) { ch ->
                                travelled += ch.positionChange().x
                                ch.consume()
                                updateVol(startFrac + travelled / trackW)
                            }
                            draggingVol = false
                        }
                    },
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val h = lerpF(6.dp.toPx(), 10.5.dp.toPx(), volHoldWeight)
                    val top = (size.height - h) * 0.5f
                    val radius = CornerRadius(h * 0.5f, h * 0.5f)
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.22f + 0.08f * volHoldWeight),
                        topLeft = Offset(0f, top),
                        size = Size(size.width, h),
                        cornerRadius = radius,
                    )
                    val shownVol = if (draggingVol) currentVolFrac else animatedVol
                    val fillW = (size.width * shownVol.coerceIn(0f, 1f)).coerceAtLeast(if (shownVol > 0f) h else 0f)
                    if (fillW > 0f) {
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(0f, top),
                            size = Size(fillW, h),
                            cornerRadius = radius,
                        )
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            Icon(
                painter = painterResource(R.drawable.volume_up),
                contentDescription = "Max Volume",
                tint = Color.White.copy(alpha = 0.62f + 0.35f * volHoldWeight),
                modifier = Modifier.size(16.dp),
            )
        }

        Spacer(Modifier.height(12.dp))

        // Output Device Pill (left) & Flagship Lyrics/Queue Segmented Pill (right)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                    .onGloballyPositioned { coords ->
                        val b = coords.boundsInRoot()
                        outputCenterX = b.center.x
                        outputCenterY = b.center.y
                    }
                    .clickable {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        onOpenOutput(outputCenterX, outputCenterY)
                    }
                    .padding(horizontal = 12.dp),
            ) {
                Icon(
                    painter = painterResource(outputIconRes),
                    contentDescription = "Audio Output",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = audioOutputSummary.ifBlank { "Speaker" },
                    color = Color.White.copy(alpha = 0.9f),
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(12.dp))

            // Flagship Segmented Pages Pill (Lyrics | Queue)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                    .padding(3.dp),
            ) {
                FlagshipPillHalfButton(
                    iconRes = R.drawable.lyrics,
                    active = isLyricsOpen,
                    contentDescription = "Lyrics",
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        onToggleLyrics()
                    },
                )
                Spacer(Modifier.width(2.dp))
                FlagshipPillHalfButton(
                    iconRes = R.drawable.queue_music,
                    active = isQueueOpen,
                    contentDescription = "Queue",
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        onToggleQueue()
                    },
                )
            }
        }
    }
}

@Composable
private fun FlagshipPillHalfButton(
    @DrawableRes iconRes: Int,
    active: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = 48.dp, height = 28.dp)
            .clip(CircleShape)
            .background(if (active) Color.White.copy(alpha = 0.24f) else Color.Transparent)
            .clickable(onClick = onClick),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = if (active) 1f else 0.78f),
            modifier = Modifier.size(16.dp),
        )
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
    val frac = (MusicPlayerState.positionMs.toFloat() / dur).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF121218)),
    ) {
        FlagshipAmbientBackdrop(
            colors = ambient,
            time = clock,
            modifier = Modifier.fillMaxSize(),
        )
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val coverH = maxHeight * EdgeCoverFraction
            val coverHPx = with(LocalDensity.current) { coverH.toPx() }
            if (!artUrl.isNullOrBlank()) {
                FlagshipCoverReflection(
                    url = artUrl,
                    coverHeight = { coverHPx },
                    magnify = { 1f },
                    alpha = { 1f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(maxHeight - coverH)
                        .align(Alignment.BottomCenter),
                )
                FlagshipCoverVeil(
                    colors = ambient,
                    alpha = { 1f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(maxHeight - coverH)
                        .align(Alignment.BottomCenter),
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
                        .fillMaxWidth()
                        .height(coverH)
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                Brush.verticalGradient(
                                    0f to Color.Black,
                                    0.64f to Color.Black,
                                    1f to Color.Transparent,
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                        },
                )
            }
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
                    .padding(horizontal = 22.dp, vertical = 22.dp),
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
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        painter = painterResource(R.drawable.ic_star_outline),
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Canvas(Modifier.fillMaxWidth().height(5.dp)) {
                    drawRoundRect(Color.White.copy(alpha = 0.25f), cornerRadius = CornerRadius(4f, 4f))
                    drawRoundRect(Color.White, size = Size(size.width * frac, size.height), cornerRadius = CornerRadius(4f, 4f))
                }
                Spacer(Modifier.height(18.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.skip_previous),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(width = 34.dp, height = 22.dp),
                    )
                    Icon(
                        painter = painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                    Icon(
                        painter = painterResource(R.drawable.skip_next),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(width = 34.dp, height = 22.dp),
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .height(22.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_output_speaker),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .height(22.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .padding(horizontal = 12.dp),
                    ) {
                        Icon(painter = painterResource(R.drawable.lyrics), contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                        Icon(painter = painterResource(R.drawable.queue_music), contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                    }
                }
            }
        }
    }
}
