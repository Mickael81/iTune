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

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.ui.artist.theme.SFProDisplay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal enum class WrapSceneKind {
    PERSPECTIVE_CORRIDOR_CRIMSON,
    PERSPECTIVE_CORRIDOR_COBALT,
    OPTICAL_ARCS_CHARCOAL,
    THREE_D_PUCKS_CREAM,
    STRIPED_COLUMNS_CHARCOAL,
    SCULPTED_RIBBON_PEAK,
    CONCENTRIC_TOWERS_CHARCOAL,
    CHECKER_WARP_CREAM,
    RAINBOW_WAVE_VIOLET,
    STARBURST_EMERALD,
    SOLAR_MARIGOLD_ARCH,
    POSTER_STAGE_DARK,
}

internal data class WrapSceneTheme(
    val kind: WrapSceneKind,
    val baseBg: Color,
    val primaryInk: Color,
    val secondaryInk: Color,
    val accent: Color,
    val altAccent: Color,
    val isLightBg: Boolean,
)

internal fun sceneThemeFor(slide: com.darkxvenom.itune.data.wrap.WrapSlideId): WrapSceneTheme {
    val cream = Color(0xFFF3F0EA)
    val charcoal = Color(0xFF1D1D1F)
    val inkDark = Color(0xFF131315)
    val inkLight = Color(0xFFFAF8F5)

    return when (slide) {
        com.darkxvenom.itune.data.wrap.WrapSlideId.INTRO_GATE -> WrapSceneTheme(
            WrapSceneKind.PERSPECTIVE_CORRIDOR_CRIMSON,
            Color(0xFF2B000D), inkLight, inkLight.copy(alpha = 0.78f), Color(0xFFFF2B38), Color(0xFFFF7A00), isLightBg = false,
        )
        com.darkxvenom.itune.data.wrap.WrapSlideId.SOUND_PULSE_INTRO -> WrapSceneTheme(
            WrapSceneKind.PERSPECTIVE_CORRIDOR_COBALT,
            Color(0xFF0A122A), inkLight, inkLight.copy(alpha = 0.78f), Color(0xFF8B84FF), Color(0xFF00D2FF), isLightBg = false,
        )
        com.darkxvenom.itune.data.wrap.WrapSlideId.TOTAL_MINUTES -> WrapSceneTheme(
            WrapSceneKind.OPTICAL_ARCS_CHARCOAL,
            charcoal, inkLight, inkLight.copy(alpha = 0.76f), Color(0xFF8C86FF), Color(0xFFF3F0EA), isLightBg = false,
        )
        com.darkxvenom.itune.data.wrap.WrapSlideId.PLAYS_AND_PACE -> WrapSceneTheme(
            WrapSceneKind.THREE_D_PUCKS_CREAM,
            cream, inkDark, inkDark.copy(alpha = 0.70f), Color(0xFFFF3B24), Color(0xFF18181A), isLightBg = true,
        )
        com.darkxvenom.itune.data.wrap.WrapSlideId.PEAK_MONTH_TEASER -> WrapSceneTheme(
            WrapSceneKind.STRIPED_COLUMNS_CHARCOAL,
            charcoal, inkLight, inkLight.copy(alpha = 0.74f), Color(0xFFA7EA33), Color(0xFFF3F0EA), isLightBg = false,
        )
        com.darkxvenom.itune.data.wrap.WrapSlideId.PEAK_MONTH_REVEAL -> WrapSceneTheme(
            WrapSceneKind.SCULPTED_RIBBON_PEAK,
            Color(0xFF0E0E11), inkLight, inkLight.copy(alpha = 0.78f), Color(0xFFFF4060), Color(0xFFFFB800), isLightBg = false,
        )
        com.darkxvenom.itune.data.wrap.WrapSlideId.PEAK_DAY_MARATHON -> WrapSceneTheme(
            WrapSceneKind.CONCENTRIC_TOWERS_CHARCOAL,
            charcoal, inkLight, inkLight.copy(alpha = 0.75f), Color(0xFFF4D03F), Color(0xFF1ED760), isLightBg = false,
        )
        com.darkxvenom.itune.data.wrap.WrapSlideId.CIRCADIAN_HOUR -> WrapSceneTheme(
            WrapSceneKind.CHECKER_WARP_CREAM,
            cream, inkDark, inkDark.copy(alpha = 0.72f), Color(0xFFFF3B24), Color(0xFF18181A), isLightBg = true,
        )
        com.darkxvenom.itune.data.wrap.WrapSlideId.WEEKLY_RHYTHM -> WrapSceneTheme(
            WrapSceneKind.STRIPED_COLUMNS_CHARCOAL,
            charcoal, inkLight, inkLight.copy(alpha = 0.76f), Color(0xFFA7EA33), Color(0xFF8C86FF), isLightBg = false,
        )
        com.darkxvenom.itune.data.wrap.WrapSlideId.MONTH_BY_MONTH -> WrapSceneTheme(
            WrapSceneKind.SCULPTED_RIBBON_PEAK,
            Color(0xFF0E0E11), inkLight, inkLight.copy(alpha = 0.78f), Color(0xFF00D68F), Color(0xFF29B6F6), isLightBg = false,
        )
        com.darkxvenom.itune.data.wrap.WrapSlideId.TOP_SONG_TEASER -> WrapSceneTheme(
            WrapSceneKind.PERSPECTIVE_CORRIDOR_CRIMSON,
            Color(0xFF28050E), inkLight, inkLight.copy(alpha = 0.78f), Color(0xFFFF3B30), Color(0xFFFFB800), isLightBg = false,
        )
        com.darkxvenom.itune.data.wrap.WrapSlideId.TOP_SONG_REVEAL -> WrapSceneTheme(
            WrapSceneKind.STARBURST_EMERALD,
            Color(0xFF18B852), inkDark, inkDark.copy(alpha = 0.75f), Color(0xFFFFE600), Color(0xFF131315), isLightBg = true,
        )
        com.darkxvenom.itune.data.wrap.WrapSlideId.TOP_5_SONGS -> WrapSceneTheme(
            WrapSceneKind.STRIPED_COLUMNS_CHARCOAL,
            charcoal, inkLight, inkLight.copy(alpha = 0.75f), Color(0xFFA7EA33), Color(0xFFF3F0EA), isLightBg = false,
        )
        com.darkxvenom.itune.data.wrap.WrapSlideId.DEEP_CUTS_LADDER -> WrapSceneTheme(
            WrapSceneKind.RAINBOW_WAVE_VIOLET,
            Color(0xFF39127A), inkLight, inkLight.copy(alpha = 0.78f), Color(0xFF1ED760), Color(0xFFFF9F0A), isLightBg = false,
        )
        com.darkxvenom.itune.data.wrap.WrapSlideId.TOP_ARTIST_TEASER -> WrapSceneTheme(
            WrapSceneKind.OPTICAL_ARCS_CHARCOAL,
            charcoal, inkLight, inkLight.copy(alpha = 0.76f), Color(0xFFFFD60A), Color(0xFFF3F0EA), isLightBg = false,
        )
        com.darkxvenom.itune.data.wrap.WrapSlideId.TOP_ARTIST_REVEAL -> WrapSceneTheme(
            WrapSceneKind.STARBURST_EMERALD,
            Color(0xFF19C358), inkDark, inkDark.copy(alpha = 0.75f), Color(0xFFFF66B2), Color(0xFFFFEB3B), isLightBg = true,
        )
        com.darkxvenom.itune.data.wrap.WrapSlideId.TOP_5_ARTISTS -> WrapSceneTheme(
            WrapSceneKind.THREE_D_PUCKS_CREAM,
            cream, inkDark, inkDark.copy(alpha = 0.70f), Color(0xFFFF3B24), Color(0xFF18181A), isLightBg = true,
        )
        com.darkxvenom.itune.data.wrap.WrapSlideId.TOP_ALBUM_REVEAL -> WrapSceneTheme(
            WrapSceneKind.CHECKER_WARP_CREAM,
            cream, inkDark, inkDark.copy(alpha = 0.70f), Color(0xFFFF3B24), Color(0xFF18181A), isLightBg = true,
        )
        com.darkxvenom.itune.data.wrap.WrapSlideId.TOP_5_ALBUMS -> WrapSceneTheme(
            WrapSceneKind.CONCENTRIC_TOWERS_CHARCOAL,
            charcoal, inkLight, inkLight.copy(alpha = 0.76f), Color(0xFF8C86FF), Color(0xFFF4D03F), isLightBg = false,
        )
        com.darkxvenom.itune.data.wrap.WrapSlideId.BREADTH_DISCOVERY -> WrapSceneTheme(
            WrapSceneKind.THREE_D_PUCKS_CREAM,
            cream, inkDark, inkDark.copy(alpha = 0.70f), Color(0xFFFF3B24), Color(0xFF18181A), isLightBg = true,
        )
        com.darkxvenom.itune.data.wrap.WrapSlideId.LISTENING_AURA -> WrapSceneTheme(
            WrapSceneKind.SCULPTED_RIBBON_PEAK,
            Color(0xFF0E0E11), inkLight, inkLight.copy(alpha = 0.78f), Color(0xFFAA66FF), Color(0xFFFF4D8D), isLightBg = false,
        )
        com.darkxvenom.itune.data.wrap.WrapSlideId.MEMBERSHIP_PASS -> WrapSceneTheme(
            WrapSceneKind.SOLAR_MARIGOLD_ARCH,
            Color(0xFFE0B100), inkDark, inkDark.copy(alpha = 0.75f), Color(0xFF161618), Color(0xFFFF3B24), isLightBg = true,
        )
        com.darkxvenom.itune.data.wrap.WrapSlideId.FINAL_POSTER -> WrapSceneTheme(
            WrapSceneKind.POSTER_STAGE_DARK,
            Color(0xFF121214), inkLight, inkLight.copy(alpha = 0.74f), Color(0xFF1ED760), Color(0xFFFC3C44), isLightBg = false,
        )
    }
}

/**
 * Draws each Wrap chapter's custom 3D geometric / optical canvas art backdrop.
 */
@Composable
internal fun WrapSceneBackdrop(
    theme: WrapSceneTheme,
    modifier: Modifier = Modifier,
) {
    val inf = rememberInfiniteTransition(label = "wrapSceneMotion")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(14_000, easing = LinearEasing), RepeatMode.Restart),
        label = "wrapScenePhase",
    )

    Box(modifier = modifier.fillMaxSize().background(theme.baseBg)) {
        when (theme.kind) {
            WrapSceneKind.PERSPECTIVE_CORRIDOR_CRIMSON -> CorridorCanvas(
                colors = listOf(Color(0xFF090003), Color(0xFF8C0028), Color(0xFFFF1736), Color(0xFFFF5E2B)),
                phase = phase,
            )
            WrapSceneKind.PERSPECTIVE_CORRIDOR_COBALT -> CorridorCanvas(
                colors = listOf(Color(0xFF040714), Color(0xFF28208C), Color(0xFF6B63FF), Color(0xFF00D4FF)),
                phase = phase,
            )
            WrapSceneKind.OPTICAL_ARCS_CHARCOAL -> OpticalArcsCanvas(theme.accent, theme.altAccent, phase)
            WrapSceneKind.THREE_D_PUCKS_CREAM -> Pucks3DCanvas(theme.accent, theme.altAccent, phase)
            WrapSceneKind.STRIPED_COLUMNS_CHARCOAL -> StripedColumnsCanvas(theme.accent, theme.altAccent, phase)
            WrapSceneKind.SCULPTED_RIBBON_PEAK -> SculptedSilkRibbonCanvas(theme.accent, theme.altAccent, phase)
            WrapSceneKind.CONCENTRIC_TOWERS_CHARCOAL -> ConcentricTowersCanvas(theme.accent, theme.altAccent, phase)
            WrapSceneKind.CHECKER_WARP_CREAM -> CheckerWarpCanvas(theme.accent, theme.altAccent, phase)
            WrapSceneKind.RAINBOW_WAVE_VIOLET -> RainbowRibbonWaveCanvas(theme.baseBg, theme.accent, theme.altAccent, phase)
            WrapSceneKind.STARBURST_EMERALD -> EmeraldEditorialCanvas(theme.baseBg, theme.accent, theme.altAccent, phase)
            WrapSceneKind.SOLAR_MARIGOLD_ARCH -> MarigoldPosterCanvas(theme.baseBg, theme.accent, theme.altAccent, phase)
            WrapSceneKind.POSTER_STAGE_DARK -> PosterStageCanvas(phase)
        }
    }
}

/** 3D Perspective Nested Rectangular Fan Corridor (matches Image 13). */
@Composable
private fun CorridorCanvas(colors: List<Color>, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(colors.first())
        val steps = 15
        val cx = w * (0.5f + 0.08f * sin(phase))
        val cy = h * (0.48f + 0.05f * cos(phase))

        for (i in steps downTo 1) {
            val t = i.toFloat() / steps.toFloat()
            val rw = w * (0.28f + 1.05f * t)
            val rh = h * (0.26f + 1.02f * t)
            val rot = (i * 4.2f) + 6f * sin(phase + i * 0.15f)
            val c = when {
                t > 0.72f -> colors[3]
                t > 0.45f -> colors[2]
                t > 0.22f -> colors[1]
                else -> colors[0]
            }
            val shade = c.copy(alpha = (0.38f + 0.62f * (1f - t * 0.4f)))
            rotate(degrees = rot, pivot = Offset(cx, cy)) {
                drawRect(
                    brush = Brush.linearGradient(
                        listOf(shade, shade.copy(alpha = 0.25f), colors[0].copy(alpha = 0.85f)),
                        start = Offset(cx - rw / 2f, cy - rh / 2f),
                        end = Offset(cx + rw / 2f, cy + rh / 2f),
                    ),
                    topLeft = Offset(cx - rw / 2f, cy - rh / 2f),
                    size = Size(rw, rh),
                )
            }
        }
    }
}

/** Bold Concentric Optical Quarter-Circle Stripes + Sweeping Vector Lines on Charcoal (matches Image 1). */
@Composable
private fun OpticalArcsCanvas(accent: Color, alt: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Top sweeping thin vector ribbon curves
        for (i in 0 until 3) {
            val dy = h * (0.04f + i * 0.045f + 0.015f * sin(phase + i))
            val path = Path().apply {
                moveTo(-w * 0.1f, dy + h * 0.08f)
                cubicTo(w * 0.28f, dy - h * 0.06f, w * 0.66f, dy + h * 0.12f, w * 1.1f, dy - h * 0.03f)
            }
            drawPath(path, color = Color.White.copy(alpha = 0.45f), style = Stroke(width = 1.6.dp.toPx()))
        }

        // Bottom-right geometric quarter-circle optical stripe block
        val boxW = w * 0.62f
        val boxH = h * 0.24f
        val boxLeft = 0f
        val boxTop = h - boxH
        clipRect(left = boxLeft, top = boxTop, right = boxLeft + boxW, bottom = h) {
            val pivot = Offset(boxLeft, h)
            val maxR = boxW * 1.25f
            val bands = 14
            val bandWidth = maxR / bands
            for (b in bands downTo 1) {
                val r = b * bandWidth + (sin(phase) * 4f)
                val col = when {
                    b % 5 == 0 -> accent
                    b % 2 == 0 -> alt
                    else -> Color(0xFF141416)
                }
                drawCircle(color = col, radius = r, center = pivot)
            }
        }
    }
}

/** Warm Paper Cream with 3D Extruded Polka-Dot Cylinder Pucks (matches Image 2). */
@Composable
private fun Pucks3DCanvas(accent: Color, dark: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val radius = w * 0.068f
        val depth = radius * 0.42f

        val pucks = listOf(
            Triple(0.14f, 0.11f, true),
            Triple(0.36f, 0.07f, true),
            Triple(0.62f, 0.12f, false),
            Triple(0.86f, 0.08f, false),
            Triple(0.24f, 0.20f, false),
            Triple(0.76f, 0.21f, true),
            Triple(0.12f, 0.79f, false),
            Triple(0.38f, 0.85f, true),
            Triple(0.64f, 0.77f, false),
            Triple(0.88f, 0.84f, true),
            Triple(0.26f, 0.93f, true),
            Triple(0.74f, 0.92f, false),
        )

        pucks.forEachIndexed { idx, (fx, fy, isAccent) ->
            val bob = sin(phase + idx * 0.7f) * 6.dp.toPx()
            val cx = w * fx
            val cy = h * fy + bob
            if (isAccent) {
                // 3D cylinder extrusion beneath red puck
                drawCircle(color = dark, radius = radius, center = Offset(cx, cy + depth))
                drawRect(
                    color = dark,
                    topLeft = Offset(cx - radius, cy),
                    size = Size(radius * 2f, depth),
                )
                drawCircle(color = accent, radius = radius, center = Offset(cx, cy))
            } else {
                // Matte flat black puck
                drawCircle(color = dark, radius = radius, center = Offset(cx, cy))
            }
        }
    }
}

/** Charcoal Canvas with Vertical Optical Striped Pillars (matches Image 3). */
@Composable
private fun StripedColumnsCanvas(accent: Color, cream: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val colCount = 13
        val barW = w / (colCount * 1.45f)
        val stride = barW * 1.45f
        val sway = sin(phase) * 14.dp.toPx()

        // Top architectural columns
        for (i in 0 until colCount) {
            val colH = h * (0.14f + (i % 3) * 0.045f)
            val color = if (i in 3..5) accent else cream
            drawRect(
                color = color,
                topLeft = Offset(i * stride + sway * 0.2f, 0f),
                size = Size(barW, colH),
            )
        }

        // Bottom staggered columns
        for (i in 0 until colCount) {
            val colH = h * (0.15f + ((i + 1) % 3) * 0.05f)
            val color = if (i >= colCount - 4) accent else cream
            drawRect(
                color = color,
                topLeft = Offset(w - (i + 1) * stride + barW * 0.3f, h - colH),
                size = Size(barW, colH),
            )
        }
    }
}

/** 3D Sculpted Pleated Silk Fan Ribbon Sweeping Across Dark Canvas (matches Image 8). */
@Composable
private fun SculptedSilkRibbonCanvas(accent: Color, secondary: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val pleats = 34
        val shift = sin(phase) * w * 0.06f

        for (i in 0 until pleats) {
            val t = i.toFloat() / (pleats - 1).toFloat()
            val topX = w * (0.28f + 0.36f * t) + shift * 0.4f
            val midX = w * (0.64f - 0.14f * sin(t * PI.toFloat())) + shift
            val botX = w * (-0.08f + 1.16f * t) - shift * 0.3f

            val path = Path().apply {
                moveTo(topX, 0f)
                cubicTo(
                    midX, h * 0.34f,
                    w * (0.15f + 0.72f * t), h * 0.68f,
                    botX, h,
                )
            }
            val blended = when {
                t < 0.33f -> lerpColor(Color(0xFF00C2FF), accent, t / 0.33f)
                t < 0.66f -> lerpColor(accent, secondary, (t - 0.33f) / 0.33f)
                else -> lerpColor(secondary, Color(0xFF1ED760), (t - 0.66f) / 0.34f)
            }
            drawPath(
                path = path,
                color = blended.copy(alpha = 0.42f + 0.32f * sin(t * PI.toFloat())),
                style = Stroke(width = (w / pleats) * 1.1f),
            )
        }

        // Crisp subtle top & bottom dark vignette so white typography reads effortlessly
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.Black.copy(alpha = 0.35f), Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.55f)),
            ),
        )
    }
}

/** Vertical Concentric Ring Bubble Stems on Charcoal (matches Image 9). */
@Composable
private fun ConcentricTowersCanvas(accent: Color, secondary: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val towers = listOf(
            Triple(0.14f, 0.32f, secondary),
            Triple(0.32f, 0.50f, Color(0xFFFF4D6D)),
            Triple(0.50f, 0.72f, accent),
            Triple(0.68f, 0.55f, Color(0xFF8C86FF)),
            Triple(0.86f, 0.36f, Color(0xFFFF8A65)),
        )
        towers.forEachIndexed { idx, (fx, heightFrac, col) ->
            val cx = w * fx
            val maxY = h * heightFrac + sin(phase + idx) * 6.dp.toPx()
            val rings = 8
            for (rIdx in 1..rings) {
                val t = rIdx.toFloat() / rings
                val ry = h * 0.14f + (maxY - h * 0.14f) * t
                val rr = (10f + 22f * t).dp.toPx()
                drawCircle(
                    color = col.copy(alpha = 0.42f + 0.38f * t),
                    radius = rr,
                    center = Offset(cx, ry),
                    style = Stroke(width = 1.6.dp.toPx()),
                )
            }
        }
    }
}

/** Warm Cream with 3D Curved Perspective Checkerboard Warp (matches Image 4). */
@Composable
private fun CheckerWarpCanvas(accent: Color, dark: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.52f + sin(phase) * 8.dp.toPx()

        clipRect(0f, h * 0.08f, w, h * 0.92f) {
            val rings = 9
            val wedges = 18
            for (r in rings downTo 2) {
                val outer = (w * 0.085f) * r
                val inner = (w * 0.085f) * (r - 1)
                for (s in 0 until wedges) {
                    val alt = (r + s) % 2 == 0
                    if (alt) continue
                    val a1 = (s * (360f / wedges)) + phase * 12f
                    val col = if (r >= rings - 2) accent else dark.copy(alpha = 0.9f)
                    drawArc(
                        color = col,
                        startAngle = a1,
                        sweepAngle = 360f / wedges,
                        useCenter = false,
                        topLeft = Offset(cx - (outer + inner) / 2f, cy - (outer + inner) / 2f),
                        size = Size(outer + inner, outer + inner),
                        style = Stroke(width = outer - inner),
                    )
                }
            }
            drawCircle(color = Color(0xFFF3F0EA), radius = w * 0.16f, center = Offset(cx, cy))
        }
    }
}

/** 3D Tubular Multi-Color Flowing Ribbon Wave + Geometric Steps on Violet (matches Image 7). */
@Composable
private fun RainbowRibbonWaveCanvas(bg: Color, accent: Color, secondary: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(-w * 0.1f, h * 0.22f)
            cubicTo(
                w * 0.28f, h * (0.04f + 0.04f * sin(phase)),
                w * 0.65f, h * (0.34f - 0.04f * sin(phase)),
                w * 1.1f, h * 0.12f,
            )
        }
        val bands = listOf(Color(0xFF00DFD8), Color(0xFF1ED760), Color(0xFFFFD60A), Color(0xFFFF3B24), Color(0xFFFF4DA6))
        bands.forEachIndexed { idx, col ->
            drawPath(
                path = path,
                color = col,
                style = Stroke(width = (36 - idx * 6).dp.toPx(), cap = StrokeCap.Round),
            )
        }

        // Lower crisp geometric step accent
        val stepCount = 6
        val sw = w * 0.09f
        val sh = h * 0.025f
        for (i in 0 until stepCount) {
            drawRect(
                color = if (i % 2 == 0) accent else secondary,
                topLeft = Offset(w - (i + 1) * sw * 0.7f, h - (i + 1) * sh),
                size = Size(sw * (i + 1) * 0.7f, sh + 1f),
            )
        }
    }
}

/** Bold Emerald Graphic Backdrop (matches Image 14). */
@Composable
private fun EmeraldEditorialCanvas(bg: Color, accent: Color, dark: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(bg)
        // Diagonal subtle tonal wedge for architectural dimension (no blur, no circle borders)
        val wedge = Path().apply {
            moveTo(0f, h * (0.72f + 0.02f * sin(phase)))
            lineTo(w, h * 0.62f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(wedge, color = Color(0xFF16A649))
    }
}

/** Solar Marigold Graphic Arch Poster (matches Image 1 / Pass aesthetics). */
@Composable
private fun MarigoldPosterCanvas(bg: Color, dark: Color, accent: Color, phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(bg)
        val bands = 5
        for (i in 0 until bands) {
            val inset = i * 26.dp.toPx()
            drawRoundRect(
                color = if (i % 2 == 0) dark.copy(alpha = 0.14f) else accent.copy(alpha = 0.22f),
                topLeft = Offset(inset, h * 0.14f + inset + sin(phase) * 4.dp.toPx()),
                size = Size((w - inset * 2f).coerceAtLeast(10f), (h * 0.72f - inset * 2f).coerceAtLeast(10f)),
                cornerRadius = CornerRadius(32.dp.toPx(), 32.dp.toPx()),
                style = Stroke(width = 6.dp.toPx()),
            )
        }
    }
}

/** Clean Matte Charcoal Stage for Final Swipeable Poster Carousel (matches Image 15). */
@Composable
private fun PosterStageCanvas(phase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(Color(0xFF141416))
        // Bold decorative kinetic arc in top-left & bottom-right stage corners (like Image 15)
        val wave = Path().apply {
            moveTo(-w * 0.1f, h * 0.28f)
            cubicTo(w * 0.22f, h * (0.08f + 0.02f * sin(phase)), w * 0.72f, h * 0.34f, w * 1.1f, h * 0.16f)
        }
        drawPath(wave, color = Color(0xFF1ED760), style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round))
        drawPath(wave, color = Color(0xFF00C2FF), style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** Spiked Starburst Graphic Frame for Artist/Song Medallions (matches Image 14). */
@Composable
internal fun WrapStarburstBackdrop(
    outerColor: Color,
    innerColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val rOuter = size.minDimension * 0.50f
        val rInner = size.minDimension * 0.34f
        val points = 12
        val star = Path()
        for (i in 0 until points * 2) {
            val r = if (i % 2 == 0) rOuter else rInner
            val angle = (i * PI / points)
            val px = cx + (cos(angle) * r).toFloat()
            val py = cy + (sin(angle) * r).toFloat()
            if (i == 0) star.moveTo(px, py) else star.lineTo(px, py)
        }
        star.close()
        drawPath(star, color = outerColor)

        val star2 = Path()
        for (i in 0 until points * 2) {
            val r = if (i % 2 == 0) rOuter * 0.88f else rInner * 0.90f
            val angle = (i * PI / points) + (PI / points)
            val px = cx + (cos(angle) * r).toFloat()
            val py = cy + (sin(angle) * r).toFloat()
            if (i == 0) star2.moveTo(px, py) else star2.lineTo(px, py)
        }
        star2.close()
        drawPath(star2, color = innerColor)
    }
}

/** Bold Extruded 3D Block Typography (matches `78,432` in Image 1 and vertical `2026` in Image 5). */
@Composable
internal fun WrapExtrudedDisplayText(
    text: String,
    faceColor: Color,
    extrudeColor: Color,
    fontSize: TextUnit = 68.sp,
    textAlign: TextAlign = TextAlign.Center,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(
            text = text,
            color = extrudeColor,
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
            fontFamily = SFProDisplay,
            letterSpacing = (-2).sp,
            textAlign = textAlign,
            modifier = Modifier.offset(x = 4.dp, y = 4.dp),
        )
        Text(
            text = text,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
            fontFamily = SFProDisplay,
            letterSpacing = (-2).sp,
            textAlign = textAlign,
            modifier = Modifier.offset(x = 2.dp, y = 2.dp),
        )
        Text(
            text = text,
            color = faceColor,
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
            fontFamily = SFProDisplay,
            letterSpacing = (-2).sp,
            textAlign = textAlign,
        )
    }
}

private fun lerpColor(a: Color, b: Color, t: Float): Color {
    val c = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * c,
        green = a.green + (b.green - a.green) * c,
        blue = a.blue + (b.blue - a.blue) * c,
        alpha = a.alpha + (b.alpha - a.alpha) * c,
    )
}
