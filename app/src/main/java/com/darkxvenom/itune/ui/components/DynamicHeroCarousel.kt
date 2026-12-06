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

package com.darkxvenom.itune.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.data.library.SettingsUiState
import com.darkxvenom.itune.data.model.HomeHeroCard
import com.darkxvenom.itune.data.model.HomeItemKind
import com.darkxvenom.itune.ui.artist.haptics.Haptic
import com.darkxvenom.itune.ui.artist.haptics.rememberHaptics
import com.darkxvenom.itune.ui.player.flagship.FlagshipBlurCache
import com.darkxvenom.itune.ui.settings.audiolab.pressBounce
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val DynamicMediaTravel = 0.16f
private const val DynamicTextTravel = 0.36f
private const val DynamicWipeFeather = 0.55f
private const val DynamicWipeTrail = 0.25f
private const val DynamicWipeSettled = 0.001f
private const val DynamicWipeHidden = 0.999f
private const val DynamicWipeCurveReach = 0.6f
private const val DynamicWipeFlat = 0.04f
private val DynamicSlideEasing = CubicBezierEasing(0.32f, 0f, 0.15f, 1f)
private const val DynamicSlideMillis = 1100
private const val DynamicAdvanceMillis = 5500L

private val FeatherEase = FloatArray(10) { i ->
    val t = i / 9f
    t * t * (3f - 2f * t)
}

@Composable
fun rememberDynamicHeroHeight(): Dp {
    val screenH = LocalConfiguration.current.screenHeightDp.dp
    return (screenH * 0.58f).coerceIn(390.dp, 530.dp)
}

private fun smoothstep(from: Float, to: Float, x: Float): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Full-bleed edge-to-edge Dynamic Hero carousel that embeds artwork into the screen with blurred
 * top & bottom bands melting into the OLED background, parallax scroll fade, and curved feathered swipe transitions.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DynamicHeroCarousel(
    cards: List<HomeHeroCard>,
    isLoading: Boolean,
    settings: SettingsUiState,
    backgroundColor: Color,
    heroScrollProgressProvider: () -> Float,
    modifier: Modifier = Modifier,
    onCardClick: (HomeHeroCard) -> Unit,
    onCardMenuClick: (HomeHeroCard, Offset) -> Unit = { _, _ -> },
) {
    val heroHeight = rememberDynamicHeroHeight()
    val tuckPx = with(LocalDensity.current) { 8.dp.roundToPx() }
    val elementBlur = settings.elementBlurEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val edgeBlur = settings.liquidGlassChrome && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val scrollLayer = rememberGraphicsLayer()

    Box(
        modifier = modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, (placeable.height - tuckPx).coerceAtLeast(0)) {
                    placeable.place(0, 0)
                }
            }
            .fillMaxWidth()
            .height(heroHeight)
            .graphicsLayer {
                val p = heroScrollProgressProvider().coerceIn(0f, 1f)
                translationY = p * size.height * 0.18f
                val zoom = 1f + p * 0.20f
                scaleX = zoom
                scaleY = zoom
                transformOrigin = TransformOrigin(0.5f, 0.35f)
                alpha = 1f - smoothstep(0.20f, 0.85f, p)
                compositingStrategy = if (p > 0f && p < 0.85f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
            }
            .drawWithContent {
                drawContent()
                val p = heroScrollProgressProvider().coerceIn(0f, 1f)
                if (p > 0.005f && p < 0.85f) {
                    drawRect(Color.Black.copy(alpha = 0.24f * p))
                    val clear = 0.10f + 0.45f * smoothstep(0f, 0.80f, p)
                    val top = size.height * (1f - clear)
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.Black,
                            1f to Color.Transparent,
                            startY = top,
                            endY = size.height,
                        ),
                        topLeft = Offset(0f, top),
                        size = Size(size.width, size.height - top),
                        blendMode = BlendMode.DstIn,
                    )
                }
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (elementBlur) {
                        Modifier.drawWithContent {
                            val p = heroScrollProgressProvider().coerceIn(0f, 1f)
                            if (p > 0.06f && p < 0.85f) {
                                scrollLayer.record { this@drawWithContent.drawContent() }
                                drawLayer(scrollLayer)
                            } else {
                                drawContent()
                            }
                        }
                    } else {
                        Modifier
                    },
                ),
        ) {
            if (cards.isEmpty() && isLoading) {
                DynamicHeroSkeleton(backgroundColor = backgroundColor)
            } else if (cards.isEmpty()) {
                DynamicHeroEmpty(backgroundColor = backgroundColor)
            } else {
                DynamicHeroPager(
                    cards = cards,
                    settings = settings,
                    edgeBlur = edgeBlur,
                    elementBlur = elementBlur,
                    backgroundColor = backgroundColor,
                    heroScrollProgressProvider = heroScrollProgressProvider,
                    onCardClick = onCardClick,
                    onCardMenuClick = onCardMenuClick,
                )
            }
        }

        if (elementBlur) {
            Spacer(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val p = heroScrollProgressProvider().coerceIn(0f, 1f)
                        val active = p > 0.08f && p < 0.85f
                        alpha = if (active) smoothstep(0.08f, 0.55f, p) else 0f
                        val r = if (active) smoothstep(0.08f, 0.55f, p) * 26f else 0f
                        renderEffect = if (r > 0.5f) FlagshipBlurCache.get(r, TileMode.Clamp) else null
                    }
                    .drawWithContent {
                        val p = heroScrollProgressProvider().coerceIn(0f, 1f)
                        if (p > 0.08f && p < 0.85f) {
                            drawLayer(scrollLayer)
                        }
                    },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DynamicHeroPager(
    cards: List<HomeHeroCard>,
    settings: SettingsUiState,
    edgeBlur: Boolean,
    elementBlur: Boolean,
    backgroundColor: Color,
    heroScrollProgressProvider: () -> Float,
    onCardClick: (HomeHeroCard) -> Unit,
    onCardMenuClick: (HomeHeroCard, Offset) -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val fontFamily = LocalAppFontFamily.current
    val isSingleItem = cards.size == 1
    val pagerState = rememberPagerState(
        initialPage = if (isSingleItem) 0 else (Int.MAX_VALUE / 2) - ((Int.MAX_VALUE / 2) % cards.size),
        pageCount = { if (isSingleItem) 1 else Int.MAX_VALUE },
    )
    val dragging by pagerState.interactionSource.collectIsDraggedAsState()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    if (!isSingleItem) {
        LaunchedEffect(pagerState, cards.size, dragging, settings.animationsEnabled, settings.animationSpeed, lifecycle) {
            if (dragging || !settings.animationsEnabled) return@LaunchedEffect
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    delay(DynamicAdvanceMillis)
                    if (heroScrollProgressProvider() > 0.08f || MusicPlayerState.expanded) continue
                    val slideMs = (DynamicSlideMillis / settings.animationSpeed.coerceIn(0.5f, 2f)).roundToInt().coerceIn(360, 1800)
                    pagerState.animateScrollToPage(
                        pagerState.currentPage + 1,
                        animationSpec = tween(slideMs, easing = DynamicSlideEasing),
                    )
                }
            }
        }
    }

    var userSwipe by remember { mutableStateOf(false) }
    LaunchedEffect(dragging) { if (dragging) userSwipe = true }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.isScrollInProgress }.collect { if (!it) userSwipe = false }
    }
    val wipeCurve by animateFloatAsState(if (userSwipe) 1f else 0f, tween(260), label = "dynWipeCurve")

    val currentTrack = MusicPlayerState.currentTrack
    val isPlaying = MusicPlayerState.isPlaying

    Box(Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !isSingleItem,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val card = cards[page.mod(cards.size)]
            val pageOffset = { (page - pagerState.currentPage) - pagerState.currentPageOffsetFraction }
            var cardCenter by remember { mutableStateOf(Offset.Zero) }
            val mediaLayer = rememberGraphicsLayer()

            val isCardPlaying = isPlaying && currentTrack != null &&
                (currentTrack.id == card.item.videoId || currentTrack.id == card.item.id ||
                    currentTrack.title.equals(card.title, ignoreCase = true))

            DynamicPageWipe(
                pageOffset = pageOffset,
                curve = { wipeCurve },
                edgeBlur = elementBlur,
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coords ->
                        if (coords.isAttached) {
                            val pos = coords.positionInWindow()
                            cardCenter = Offset(pos.x + coords.size.width / 2f, pos.y + coords.size.height / 2f)
                        }
                    }
                    .combinedClickable(
                        onClick = {
                            haptics.play(Haptic.Tap)
                            onCardClick(card)
                        },
                        onLongClick = {
                            haptics.play(Haptic.Select)
                            onCardMenuClick(card, cardCenter)
                        },
                    ),
            ) {
                // 1) Artwork with parallax drift + recorded into mediaLayer for blurred embed bands
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = -pageOffset() * size.width * DynamicMediaTravel
                        }
                        .then(
                            if (edgeBlur) {
                                Modifier.drawWithContent {
                                    mediaLayer.record { this@drawWithContent.drawContent() }
                                    drawLayer(mediaLayer)
                                }
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    if (!card.imageUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(card.imageUrl)
                                .crossfade(300)
                                .build(),
                            contentDescription = card.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Brush.verticalGradient(listOf(Color(0xFF3E3059), Color(0xFF1C1C22)))),
                        )
                    }
                }

                // 2) Top & Bottom Blurred Embed Bands blending cover seamlessly into status bar & Home OLED black
                if (edgeBlur) {
                    val blurStrength = (settings.blurStrengthPx * if (settings.blurHighQuality) 1.0f else 0.72f).coerceIn(10f, 52f)
                    DynamicEdgeBlurBand(
                        mediaLayer = mediaLayer,
                        atTop = true,
                        heightFraction = 0.45f,
                        blurRadius = blurStrength * 0.85f,
                    )
                    DynamicEdgeBlurBand(
                        mediaLayer = mediaLayer,
                        atTop = false,
                        heightFraction = 0.50f,
                        blurRadius = blurStrength,
                    )
                }

                // 3) Smooth embedded vertical fade scrim leaving center artwork crisp and melting edges into black
                DynamicHeroScrims(backgroundColor = backgroundColor)

                // 4) Foreground Metadata & Play/Open Pill with text parallax drift
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .graphicsLayer {
                            translationX = -pageOffset() * size.width * DynamicTextTravel
                        }
                        .padding(start = 20.dp, end = 20.dp, bottom = 52.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(card.accentColor ?: Color(0xFFFA2D48)),
                        )
                        Text(
                            text = if (isCardPlaying) "NOW PLAYING" else card.category.uppercase(),
                            fontFamily = fontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = card.title,
                        fontFamily = fontFamily,
                        fontSize = 27.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 31.sp,
                        letterSpacing = (-0.5).sp,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (card.subtitle.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = card.subtitle,
                            fontFamily = fontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.74f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val isOpenKind = card.item.kind != HomeItemKind.SONG && card.queue.isEmpty()
                        DynamicHeroActionPill(
                            isPlaying = isCardPlaying,
                            isOpenAction = isOpenKind,
                            onClick = {
                                haptics.play(Haptic.Tap)
                                onCardClick(card)
                            },
                        )

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(35.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .border(0.6.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                .clickable {
                                    haptics.play(Haptic.Tap)
                                    onCardMenuClick(card, cardCenter)
                                },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = "Options",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Minimal dot pagination bottom-right
        if (cards.size > 1) {
            val activeIdx = pagerState.currentPage.mod(cards.size)
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 62.dp),
            ) {
                cards.forEachIndexed { i, _ ->
                    val active = i == activeIdx
                    Box(
                        modifier = Modifier
                            .size(width = if (active) 16.dp else 5.dp, height = 5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (active) 0.88f else 0.32f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun BoxScope.DynamicEdgeBlurBand(
    mediaLayer: GraphicsLayer,
    atTop: Boolean,
    heightFraction: Float,
    blurRadius: Float,
) {
    val mask = remember(atTop) {
        if (atTop) {
            Brush.verticalGradient(0f to Color.Black, 0.35f to Color.Black.copy(alpha = 0.85f), 1f to Color.Transparent)
        } else {
            Brush.verticalGradient(0f to Color.Transparent, 0.55f to Color.Black.copy(alpha = 0.85f), 1f to Color.Black)
        }
    }
    Box(
        modifier = Modifier
            .align(if (atTop) Alignment.TopCenter else Alignment.BottomCenter)
            .fillMaxWidth()
            .fillMaxHeight(heightFraction)
            .clipToBounds()
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                drawRect(brush = mask, blendMode = BlendMode.DstIn)
            },
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurRadius > 0.5f) {
                        FlagshipBlurCache.get(blurRadius, TileMode.Clamp)
                    } else {
                        null
                    }
                }
                .drawWithContent {
                    val dy = if (atTop) 0f else size.height - mediaLayer.size.height.toFloat()
                    translate(top = dy) { drawLayer(mediaLayer) }
                },
        )
    }
}

@Composable
private fun BoxScope.DynamicHeroScrims(backgroundColor: Color) {
    Box(
        modifier = Modifier
            .matchParentSize()
            .drawWithCache {
                val dim = 0.28f
                fun shade(g: Float): Color = backgroundColor.copy(alpha = 1f - (1f - dim) * (1f - g))
                val topEnd = 0.44f
                val bottomStart = 0.52f
                val bottomEnd = 0.99f
                val scrim = Brush.verticalGradient(
                    0f to shade(0.84f),
                    0.46f * topEnd to shade(0.54f),
                    topEnd to shade(0f),
                    bottomStart to shade(0f),
                    bottomStart + 0.45f * (bottomEnd - bottomStart) to shade(0.60f),
                    bottomEnd to backgroundColor,
                    1f to backgroundColor,
                    startY = 0f,
                    endY = size.height,
                )
                onDrawBehind { drawRect(scrim) }
            },
    )
}

@Composable
private fun DynamicHeroActionPill(
    isPlaying: Boolean,
    isOpenAction: Boolean,
    onClick: () -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    val interaction = remember { MutableInteractionSource() }
    val label = when {
        isPlaying -> "Pause"
        isOpenAction -> "Open"
        else -> "Play"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .pressBounce(interaction, 0.94f)
            .height(35.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.78f))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(start = 15.dp, end = 18.dp),
    ) {
        AnimatedContent(
            targetState = when {
                isPlaying -> 1
                isOpenAction -> 2
                else -> 0
            },
            transitionSpec = {
                (scaleIn(initialScale = 0.7f, animationSpec = spring(dampingRatio = 0.65f, stiffness = 550f)) + fadeIn(tween(130))) togetherWith
                    (scaleOut(targetScale = 0.7f, animationSpec = tween(100)) + fadeOut(tween(90)))
            },
            label = "dynPillIcon",
        ) { mode ->
            Icon(
                imageVector = when (mode) {
                    1 -> Icons.Rounded.Pause
                    2 -> Icons.Rounded.OpenInNew
                    else -> Icons.Rounded.PlayArrow
                },
                contentDescription = null,
                tint = Color(0xFF1A1A1D),
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.5.sp,
            color = Color(0xFF1A1A1D),
        )
    }
}

private class DynamicWipeEdge {
    var incoming = false
    var centerX = 0f
    var centerY = 0f
    var inner = 0f
    var outer = 0f

    fun update(d: Float, size: Size, curve: Float): Boolean {
        val a = abs(d)
        if (a < DynamicWipeSettled || a >= DynamicWipeHidden) return false
        val w = size.width
        val feather = w * DynamicWipeFeather
        val progress = if (d > 0f) 1f - d else -d
        val off = w * DynamicWipeCurveReach / curve.coerceIn(DynamicWipeFlat, 1f)
        centerX = w + off
        centerY = size.height / 2f
        val from = off - feather
        val to = hypot(centerX, centerY)
        val r = from + (to - from) * progress
        incoming = d > 0f
        if (incoming) {
            inner = r
            outer = r + feather
        } else {
            inner = r - feather * DynamicWipeTrail
            outer = inner + feather
        }
        return if (incoming) inner < to else outer > off
    }
}

private fun featherStops(start: Float, inside: Color, outside: Color): Array<Pair<Float, Color>> {
    val s = start.coerceIn(0f, 0.999f)
    return Array(FeatherEase.size) { i ->
        val t = i / (FeatherEase.size - 1f)
        (s + (1f - s) * t) to lerp(inside, outside, FeatherEase[i])
    }
}

@Composable
private fun DynamicPageWipe(
    pageOffset: () -> Float,
    curve: () -> Float,
    edgeBlur: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val pageLayer = rememberGraphicsLayer()
    val sourceEdge = remember { DynamicWipeEdge() }

    Box(
        modifier = modifier
            .graphicsLayer {
                val d = pageOffset()
                translationX = -d * size.width
                alpha = if (abs(d) >= DynamicWipeHidden) 0f else 1f
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .drawWithContent {
                    if (sourceEdge.update(pageOffset(), size, curve())) {
                        pageLayer.record { this@drawWithContent.drawContent() }
                    } else {
                        drawContent()
                    }
                },
            content = content,
        )

        val copyEdge = remember { DynamicWipeEdge() }
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val d = pageOffset()
                    val a = abs(d)
                    compositingStrategy = if (a in DynamicWipeSettled..DynamicWipeHidden) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                    renderEffect = if (edgeBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && a in DynamicWipeSettled..DynamicWipeHidden) {
                        val r = a * 28f
                        if (r > 0.5f) FlagshipBlurCache.get(r, TileMode.Clamp) else null
                    } else {
                        null
                    }
                }
                .drawWithContent {
                    if (!copyEdge.update(pageOffset(), size, curve())) return@drawWithContent
                    val w = size.width
                    val h = size.height
                    val halfH = h / 2f
                    fun fullyInside(radius: Float): Float =
                        if (radius > halfH) min(w, copyEdge.centerX - sqrt(radius * radius - halfH * halfH)) else w
                    val left: Float
                    val right: Float
                    val maskLeft: Float
                    val maskRight: Float
                    if (copyEdge.incoming) {
                        left = (copyEdge.centerX - copyEdge.outer).coerceAtLeast(0f)
                        right = w
                        maskLeft = left
                        maskRight = fullyInside(copyEdge.inner)
                    } else {
                        left = 0f
                        right = fullyInside(copyEdge.inner)
                        maskLeft = (copyEdge.centerX - copyEdge.outer).coerceAtLeast(0f)
                        maskRight = right
                    }
                    if (right <= left) return@drawWithContent
                    clipRect(left, 0f, right, h) { drawLayer(pageLayer) }
                    if (maskRight > maskLeft) {
                        val center = Offset(copyEdge.centerX, copyEdge.centerY)
                        val stops = if (copyEdge.incoming) {
                            featherStops(copyEdge.inner / copyEdge.outer, inside = Color.Transparent, outside = Color.Black)
                        } else {
                            featherStops(copyEdge.inner / copyEdge.outer, inside = Color.Black, outside = Color.Transparent)
                        }
                        drawRect(
                            brush = Brush.radialGradient(*stops, center = center, radius = copyEdge.outer),
                            topLeft = Offset(maskLeft, 0f),
                            size = Size(maskRight - maskLeft, h),
                            blendMode = BlendMode.DstOut,
                        )
                    }
                },
        )
    }
}

@Composable
private fun DynamicHeroSkeleton(backgroundColor: Color) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.08f), backgroundColor.copy(alpha = 0.9f), backgroundColor),
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 20.dp, end = 20.dp, bottom = 52.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(width = 86.dp, height = 14.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)))
            Box(Modifier.size(width = 230.dp, height = 26.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.18f)))
            Box(Modifier.size(width = 92.dp, height = 35.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.24f)))
        }
    }
}

@Composable
private fun DynamicHeroEmpty(backgroundColor: Color) {
    val fontFamily = LocalAppFontFamily.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.06f), backgroundColor),
                ),
            ),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 20.dp, end = 20.dp, bottom = 52.dp),
        ) {
            Text(
                text = "DISCOVER MUSIC",
                fontFamily = fontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = Color.White.copy(alpha = 0.65f),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Tap any song to spark your feed",
                fontFamily = fontFamily,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }
    }
}
