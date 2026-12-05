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

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.CompositingStrategy as LayerCompositing
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darkxvenom.itune.R
import com.darkxvenom.itune.backend.LyricsLine
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.backend.lyrics.LyricsTranslationHelper
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.ui.player.AirBeatsWordTimestamp
import com.darkxvenom.itune.ui.player.SFProDisplay
import com.darkxvenom.itune.ui.player.styles.AppleKaraokeSweepText
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private val HeaderArtSize = 60.dp
private val HeaderHorizontalMargin = 32.dp
private val HeaderTopFromStatusBar = 26.dp

private const val LyricsTopFade = 0.09f
private const val LyricsBottomFadeStart = 0.80f
private const val InterludeGapMs = 5_000L
private const val RecenterIdleMs = 3_200L

private val DepthBlurRadii = floatArrayOf(0f, 3.2f, 7.5f, 11.5f)
private val SoftLightWhiteBoost = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0f, 0f, 0f, 0f, 255f,
            0f, 0f, 0f, 0f, 255f,
            0f, 0f, 0f, 0f, 255f,
            0f, 0f, 0f, 1.45f, 0f,
        ),
    ),
)

private sealed interface FlagshipLyricRow {
    val key: String

    data class Line(
        val index: Int,
        val entry: LyricsLine,
        val endMs: Long,
    ) : FlagshipLyricRow {
        override val key: String = "line_$index"
    }

    data class Interlude(
        val afterIndex: Int,
        val startMs: Long,
        val endMs: Long,
    ) : FlagshipLyricRow {
        override val key: String = "gap_$afterIndex"
    }
}

private fun findFlagshipActiveLyricIndex(lines: List<LyricsLine>, positionMs: Long): Int {
    if (lines.isEmpty()) return -1
    var lo = 0
    var hi = lines.lastIndex
    var best = -1
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        if (lines[mid].timeMs <= positionMs) {
            best = mid
            lo = mid + 1
        } else {
            hi = mid - 1
        }
    }
    return best
}

private fun buildFlagshipWordTimings(entry: LyricsLine, endMs: Long): List<AirBeatsWordTimestamp> {
    if (entry.words.isNotEmpty()) {
        return entry.words.map { w ->
            AirBeatsWordTimestamp(
                text = w.text,
                startTime = w.startMs / 1000.0,
                endTime = (w.endMs.coerceAtLeast(w.startMs + 80L)) / 1000.0,
            )
        }
    }
    val rawWords = entry.text.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (rawWords.isEmpty()) return emptyList()
    val startMs = entry.timeMs.coerceAtLeast(0L)
    val duration = (endMs - startMs).coerceIn(600L, 6500L)
    val totalChars = rawWords.sumOf { it.length }.coerceAtLeast(1)
    var cursorMs = startMs.toDouble()
    return rawWords.mapIndexed { idx, word ->
        val slice = duration.toDouble() * word.length / totalChars
        val wStart = cursorMs / 1000.0
        val wEnd = (cursorMs + slice.coerceAtLeast(90.0)) / 1000.0
        cursorMs += slice
        val suffix = if (idx < rawWords.lastIndex) "$word " else word
        AirBeatsWordTimestamp(text = suffix, startTime = wStart, endTime = wEnd)
    }
}

private fun buildFlagshipLyricRows(lines: List<LyricsLine>): List<FlagshipLyricRow> {
    if (lines.isEmpty()) return emptyList()
    val rows = ArrayList<FlagshipLyricRow>(lines.size + 6)
    if (lines.first().timeMs > InterludeGapMs) {
        rows += FlagshipLyricRow.Interlude(-1, 0L, lines.first().timeMs)
    }
    lines.forEachIndexed { idx, line ->
        val nextStart = lines.getOrNull(idx + 1)?.timeMs ?: (line.timeMs + 6_000L)
        rows += FlagshipLyricRow.Line(idx, line, nextStart)
        if (idx + 1 < lines.size) {
            val gap = lines[idx + 1].timeMs - line.timeMs
            if (gap >= InterludeGapMs && line.text.isNotBlank()) {
                rows += FlagshipLyricRow.Interlude(idx, line.timeMs + 1_800L, lines[idx + 1].timeMs)
            }
        }
    }
    return rows
}

/**
 * Flagship Player's own dedicated Lyrics Screen with:
 * - Soft-light line blending directly onto the ambient backdrop
 * - Graduated distance depth blur on surrounding lines
 * - Word-by-word karaoke sweep in Apple animation mode + smooth glow fade in Classic mode
 * - Instrumental gap breather dots + live translations + tap-to-seek
 */
@Composable
internal fun FlagshipLyricsScreen(
    track: MusicTrack,
    softLightOnBackdrop: Boolean,
    contentBottomInset: Dp,
    onClose: () -> Unit,
    onToggleControlsVisibility: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    val translationsMap by LyricsTranslationHelper.currentSongTranslations.collectAsStateWithLifecycle()
    val translatedLines = translationsMap[track.id] ?: emptyList()

    val lines = MusicPlayerState.lyrics
    val isLoading = MusicPlayerState.lyricsLoading
    val isPlaying = MusicPlayerState.isPlaying
    val offsetMs = MusicPlayerState.lyricsOffsetMs
    val useAppleAnim = settingsState.lyricsAnimationStyle.equals(SettingsStore.LYRICS_ANIM_APPLE, ignoreCase = true)
    val isUnsynced = remember(lines) { lines.size > 1 && lines.all { it.timeMs == 0L } }

    // Frame-synced clock so karaoke sweep and gap dots animate at native refresh rate
    val clockMs = remember { mutableLongStateOf(MusicPlayerState.positionMs) }
    LaunchedEffect(track.id, isPlaying, MusicPlayerState.positionMs) {
        clockMs.longValue = MusicPlayerState.positionMs
        if (!isPlaying) return@LaunchedEffect
        var lastFrame = withFrameMillis { it }
        var basePos = MusicPlayerState.positionMs
        while (isActive) {
            withFrameMillis { now ->
                val dt = (now - lastFrame).coerceIn(0L, 120L)
                lastFrame = now
                basePos += dt
                val playerPos = MusicPlayerState.positionMs
                if (abs(playerPos - basePos) > 450L) basePos = playerPos
                clockMs.longValue = basePos
            }
        }
    }

    val effectivePos by remember(offsetMs) {
        derivedStateOf { (clockMs.longValue + offsetMs).coerceAtLeast(0L) }
    }

    val activeIndex by remember(lines, isUnsynced) {
        derivedStateOf {
            if (isUnsynced || lines.isEmpty()) -1 else findFlagshipActiveLyricIndex(lines, effectivePos)
        }
    }

    val rows = remember(lines) { buildFlagshipLyricRows(lines) }
    val rowOfLine = remember(rows, lines) {
        IntArray(lines.size).also { map ->
            rows.forEachIndexed { rowIdx, row -> if (row is FlagshipLyricRow.Line) map[row.index] = rowIdx }
        }
    }

    val activeInterlude by remember(rows, isUnsynced) {
        derivedStateOf {
            if (isUnsynced) Int.MIN_VALUE
            else rows.firstOrNull {
                it is FlagshipLyricRow.Interlude && effectivePos in it.startMs..it.endMs
            }?.let { (it as FlagshipLyricRow.Interlude).afterIndex } ?: Int.MIN_VALUE
        }
    }

    val initialRow = remember(track.id) {
        if (activeIndex in rowOfLine.indices) rowOfLine[activeIndex] else 0
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialRow)
    var followPlayback by remember { mutableStateOf(true) }
    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    val userScrolling by remember { derivedStateOf { isDragged || listState.isScrollInProgress && !followPlayback } }

    LaunchedEffect(isDragged) {
        if (isDragged) followPlayback = false
    }

    LaunchedEffect(followPlayback, isDragged, listState.isScrollInProgress) {
        if (followPlayback) return@LaunchedEffect
        snapshotFlow { isDragged || listState.isScrollInProgress }.collectLatest { busy ->
            if (!busy) {
                delay(RecenterIdleMs)
                followPlayback = true
            }
        }
    }

    LaunchedEffect(activeIndex, activeInterlude, followPlayback, rows.size) {
        if (!followPlayback || rows.isEmpty()) return@LaunchedEffect
        val targetRow = when {
            activeInterlude != Int.MIN_VALUE ->
                rows.indexOfFirst { it is FlagshipLyricRow.Interlude && it.afterIndex == activeInterlude }
            activeIndex in rowOfLine.indices -> rowOfLine[activeIndex]
            else -> -1
        }
        if (targetRow in rows.indices) {
            val viewportH = listState.layoutInfo.viewportSize.height
            val centerOffset = -(viewportH * 0.28f).roundToInt()
            listState.animateScrollToItem(index = targetRow, scrollOffset = centerOffset)
        }
    }

    val listCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val softLightEnabled = softLightOnBackdrop && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Column(modifier = modifier.fillMaxSize()) {
        // Header hit region aligned with Morphing Header Artwork + title (MorphingHeader draws over this)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = statusTop + HeaderTopFromStatusBar, start = HeaderHorizontalMargin, end = HeaderHorizontalMargin, bottom = 10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(HeaderArtSize)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onClose() },
            )
            Spacer(Modifier.weight(1f))
            // Close pill on top right for quick dismissal
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable { onClose() },
            ) {
                Icon(
                    painter = painterResource(R.drawable.close),
                    contentDescription = "Close Lyrics",
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(bottom = contentBottomInset),
        ) {
            when {
                isLoading && lines.isEmpty() -> {
                    FlagshipLoadingDots(modifier = Modifier.align(Alignment.Center))
                }
                lines.isEmpty() -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 36.dp),
                    ) {
                        Text(
                            text = "No Lyrics Available",
                            color = Color.White.copy(alpha = 0.65f),
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(14.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable { MusicPlayerState.refreshLyrics() }
                                .padding(horizontal = 18.dp, vertical = 9.dp),
                        ) {
                            Text(
                                text = "Refresh Lyrics",
                                color = Color.White,
                                fontFamily = SFProDisplay,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
                else -> {
                    val vPadding = with(density) { 42.dp }
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(top = vPadding, bottom = 140.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (softLightEnabled) {
                                    Modifier.onPlaced { listCoords[0] = it }
                                } else {
                                    Modifier
                                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                        .drawWithContent {
                                            drawContent()
                                            drawRect(
                                                Brush.verticalGradient(
                                                    0f to Color.Transparent,
                                                    LyricsTopFade to Color.Black,
                                                    LyricsBottomFadeStart to Color.Black,
                                                    1f to Color.Transparent,
                                                ),
                                                blendMode = BlendMode.DstIn,
                                            )
                                        }
                                },
                            ),
                    ) {
                        itemsIndexed(
                            items = rows,
                            key = { _, r -> r.key },
                        ) { _, row ->
                            when (row) {
                                is FlagshipLyricRow.Interlude -> {
                                    val visible = activeInterlude == row.afterIndex
                                    if (visible) {
                                        FlagshipInterludeDots(
                                            startMs = row.startMs,
                                            endMs = row.endMs,
                                            positionProvider = { effectivePos },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = HeaderHorizontalMargin, vertical = 14.dp)
                                                .softEdgeFade(softLightEnabled, listCoords),
                                        )
                                    } else {
                                        Spacer(Modifier.height(8.dp))
                                    }
                                }

                                is FlagshipLyricRow.Line -> {
                                    val idx = row.index
                                    val isCurrent = !isUnsynced && idx == activeIndex && activeInterlude == Int.MIN_VALUE
                                    val distance = if (isUnsynced || activeIndex < 0) 0 else abs(idx - activeIndex).coerceAtMost(3)
                                    val blurPx = if (followPlayback && !isDragged && !isCurrent && distance > 0) {
                                        DepthBlurRadii[distance]
                                    } else {
                                        0f
                                    }
                                    val animatedAlpha by animateFloatAsState(
                                        targetValue = when {
                                            isUnsynced -> 0.92f
                                            isCurrent -> 1f
                                            idx < activeIndex -> 0.28f
                                            else -> 0.44f
                                        },
                                        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                                        label = "lyricAlpha",
                                    )
                                    val animatedScale by animateFloatAsState(
                                        targetValue = when {
                                            isCurrent && useAppleAnim -> 1.04f
                                            isCurrent -> 1.01f
                                            else -> 0.96f
                                        },
                                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 280f),
                                        label = "lyricScale",
                                    )
                                    val blurEffect = remember(blurPx) {
                                        if (blurPx > 0.5f) FlagshipBlurCache.get(blurPx) else null
                                    }
                                    val translation = translatedLines.getOrNull(idx)?.takeIf {
                                        it.isNotBlank() && !it.equals(row.entry.text, ignoreCase = true)
                                    }

                                    FlagshipLyricLineItem(
                                        entry = row.entry,
                                        endMs = row.endMs,
                                        translation = translation,
                                        isCurrent = isCurrent,
                                        isUnsynced = isUnsynced,
                                        useAppleAnim = useAppleAnim,
                                        positionProvider = { effectivePos },
                                        softLight = softLightEnabled,
                                        listCoords = listCoords,
                                        alpha = animatedAlpha,
                                        scale = animatedScale,
                                        blurEffect = blurEffect,
                                        onClick = {
                                            if (!isUnsynced) {
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                MusicPlayerState.seekTo(row.entry.timeMs)
                                                followPlayback = true
                                            } else {
                                                onToggleControlsVisibility()
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlagshipLyricLineItem(
    entry: LyricsLine,
    endMs: Long,
    translation: String?,
    isCurrent: Boolean,
    isUnsynced: Boolean,
    useAppleAnim: Boolean,
    positionProvider: () -> Long,
    softLight: Boolean,
    listCoords: Array<LayoutCoordinates?>,
    alpha: Float,
    scale: Float,
    blurEffect: androidx.compose.ui.graphics.RenderEffect?,
    onClick: () -> Unit,
) {
    val lineStyle = TextStyle(
        fontFamily = SFProDisplay,
        fontWeight = if (isCurrent || isUnsynced) FontWeight.Bold else FontWeight.SemiBold,
        fontSize = 27.sp,
        lineHeight = 35.sp,
        letterSpacing = (-0.4).sp,
    )

    val rowCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val softLayer = if (softLight) rememberGraphicsLayer() else null
    val litLayer = if (softLight) rememberGraphicsLayer() else null

    val lineModifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = HeaderHorizontalMargin, vertical = 10.dp)
        .then(if (softLight) Modifier.onPlaced { rowCoords[0] = it } else Modifier)
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(0f, 0.5f)
            if (!softLight) {
                this.alpha = alpha
                if (blurEffect != null) renderEffect = blurEffect
            } else {
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
        }
        .then(
            if (softLight && softLayer != null && litLayer != null) {
                Modifier.drawWithContent {
                    if (size.width < 1f || size.height < 1f) return@drawWithContent
                    val mask = computeEdgeFadeMask(this, listCoords[0], rowCoords[0])
                    if (isCurrent) {
                        litLayer.alpha = 1f
                        litLayer.blendMode = BlendMode.SrcOver
                        litLayer.renderEffect = blurEffect
                        litLayer.compositingStrategy = if (mask != null) LayerCompositing.Offscreen else LayerCompositing.Auto
                        litLayer.record {
                            this@drawWithContent.drawContent()
                            if (mask != null) drawRect(brush = mask, blendMode = BlendMode.DstIn)
                        }
                        drawLayer(litLayer)
                    } else {
                        softLayer.alpha = (alpha * 1.18f).coerceIn(0f, 0.92f)
                        softLayer.blendMode = BlendMode.Softlight
                        softLayer.renderEffect = blurEffect
                        softLayer.colorFilter = SoftLightWhiteBoost
                        softLayer.compositingStrategy = if (mask != null) LayerCompositing.Offscreen else LayerCompositing.Auto
                        softLayer.record {
                            this@drawWithContent.drawContent()
                            if (mask != null) drawRect(brush = mask, blendMode = BlendMode.DstIn)
                        }
                        drawLayer(softLayer)
                    }
                }
            } else {
                Modifier
            },
        )
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .padding(vertical = 4.dp)

    Column(modifier = lineModifier) {
        if (isCurrent && !isUnsynced && useAppleAnim) {
            val words = remember(entry, endMs) { buildFlagshipWordTimings(entry, endMs) }
            val activeAmplitude = remember { { 1f } }
            val mutedBase = remember { ColorProducer { Color.White.copy(alpha = 0.42f) } }
            AppleKaraokeSweepText(
                text = entry.text,
                words = words,
                positionProvider = positionProvider,
                waveAmplitudeProvider = activeAmplitude,
                baseColor = mutedBase,
                highlightColor = Color.White,
                fontSize = 27.sp,
                lineHeight = 35.sp,
                fontFamily = SFProDisplay,
                highBloom = true,
                textAlign = TextAlign.Start,
                fontWeight = FontWeight.Bold,
            )
        } else {
            Text(
                text = entry.text,
                style = lineStyle,
                color = if (isCurrent || isUnsynced) Color.White else Color.White.copy(alpha = 0.9f),
            )
        }
        if (!translation.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = translation,
                fontFamily = SFProDisplay,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                color = Color.White.copy(alpha = if (isCurrent) 0.78f else 0.56f),
            )
        }
    }
}

private fun computeEdgeFadeMask(
    scope: DrawScope,
    listCoords: LayoutCoordinates?,
    rowCoords: LayoutCoordinates?,
): Brush? {
    val list = listCoords?.takeIf { it.isAttached } ?: return null
    val row = rowCoords?.takeIf { it.isAttached } ?: return null
    val listH = list.size.height.toFloat()
    val rowH = scope.size.height
    if (listH <= 1f || rowH <= 1f) return null
    val top = list.localPositionOf(row, Offset.Zero).y
    val bottom = list.localPositionOf(row, Offset(0f, rowH)).y
    if (!top.isFinite() || !bottom.isFinite() || bottom - top < 1f) return null
    if (top >= listH * LyricsTopFade && bottom <= listH * LyricsBottomFadeStart) return null
    val rowPerList = rowH / (bottom - top)
    val startY = -top * rowPerList
    val endY = (listH - top) * rowPerList
    if (!startY.isFinite() || !endY.isFinite() || endY - startY < 1f) return null
    return Brush.verticalGradient(
        0f to Color.Transparent,
        LyricsTopFade to Color.Black,
        LyricsBottomFadeStart to Color.Black,
        1f to Color.Transparent,
        startY = startY,
        endY = endY,
    )
}

@Composable
private fun Modifier.softEdgeFade(
    enabled: Boolean,
    listCoords: Array<LayoutCoordinates?>,
): Modifier {
    if (!enabled) return this
    val layer = rememberGraphicsLayer()
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    return this
        .onPlaced { coords[0] = it }
        .drawWithContent {
            val mask = computeEdgeFadeMask(this, listCoords[0], coords[0])
            if (mask == null) {
                drawContent()
            } else {
                layer.compositingStrategy = LayerCompositing.Offscreen
                layer.record {
                    this@drawWithContent.drawContent()
                    drawRect(brush = mask, blendMode = BlendMode.DstIn)
                }
                drawLayer(layer)
            }
        }
}

@Composable
private fun FlagshipInterludeDots(
    startMs: Long,
    endMs: Long,
    positionProvider: () -> Long,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        val span = (endMs - startMs).coerceAtLeast(1L).toFloat()
        repeat(3) { i ->
            val pos = positionProvider()
            val frac = ((pos - startMs) / span).coerceIn(0f, 1f)
            val wave = sin(frac * PI.toFloat() * 3f - i * 0.7f) * 0.5f + 0.5f
            val dotScale = 0.85f + 0.32f * wave
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .graphicsLayer {
                        scaleX = dotScale
                        scaleY = dotScale
                    }
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.42f + 0.48f * wave)),
            )
        }
    }
}

@Composable
private fun FlagshipLoadingDots(modifier: Modifier = Modifier) {
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        while (isActive) {
            pulse.animateTo(1f, tween(900))
            pulse.snapTo(0f)
        }
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        repeat(3) { i ->
            val alpha = 0.35f + 0.55f * (0.5f + 0.5f * sin(pulse.value * 2f * PI.toFloat() - i * 0.8f))
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = alpha)),
            )
        }
    }
}
