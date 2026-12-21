// Renders audio-reactive bars, mirror, wave, dots, or radial ring visualizers.

package com.darkxvenom.itune.ui.player.styles

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.darkxvenom.itune.modules.skin.SkinBlock
import com.darkxvenom.itune.modules.skin.VisualizerStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

@Composable
internal fun SkinVisualizer(block: SkinBlock.Visualizer, context: SkinContext, modifier: Modifier) {
    val color = context.color(block.color)
    val levels = remember(block.count) { FloatArray(block.count) }
    val wavePath = remember { Path() }
    Canvas(modifier.fillMaxWidth().height(block.height)) {
        val bands = context.pulse.bands
        if (block.count <= 1) {
            levels[0] = bands.average().toFloat()
        } else {
            for (i in levels.indices) {
                val at = i.toFloat() / (block.count - 1) * (bands.size - 1)
                val low = at.toInt()
                val high = (low + 1).coerceAtMost(bands.lastIndex)
                levels[i] = bands[low] + (bands[high] - bands[low]) * (at - low)
            }
        }
        val fill = block.fill.coerceIn(0.25f, 0.9f)
        when (block.style) {
            VisualizerStyle.Bars -> drawBars(levels, color, fill, block.round)
            VisualizerStyle.Mirror -> drawMirror(levels, color, fill, block.round)
            VisualizerStyle.Wave -> drawWave(levels, wavePath, color)
            VisualizerStyle.Dots -> drawDots(levels, color, fill)
            VisualizerStyle.Ring -> drawRing(levels, color, fill, block.round)
        }
    }
}

private fun DrawScope.drawBars(levels: FloatArray, color: Color, fill: Float, round: Boolean) {
    val slot = size.width / levels.size
    val width = slot * fill
    val corner = if (round) CornerRadius(width / 2f) else CornerRadius.Zero
    for (i in levels.indices) {
        val bar = max(width, levels[i] * size.height)
        drawRoundRect(color, Offset(i * slot + (slot - width) / 2f, size.height - bar), Size(width, bar), corner)
    }
}

private fun DrawScope.drawMirror(levels: FloatArray, color: Color, fill: Float, round: Boolean) {
    val slot = size.width / levels.size
    val width = slot * fill
    val corner = if (round) CornerRadius(width / 2f) else CornerRadius.Zero
    for (i in levels.indices) {
        val bar = max(width, levels[i] * size.height)
        drawRoundRect(color, Offset(i * slot + (slot - width) / 2f, (size.height - bar) / 2f), Size(width, bar), corner)
    }
}

private fun DrawScope.drawWave(levels: FloatArray, path: Path, color: Color) {
    if (levels.size < 2) return
    val base = size.height * 0.85f
    val step = size.width / (levels.size - 1)
    path.reset()
    path.moveTo(0f, base - levels[0] * base)
    for (i in 1 until levels.size) {
        val x0 = (i - 1) * step
        val y0 = base - levels[i - 1] * base
        val x1 = i * step
        val y1 = base - levels[i] * base
        val mid = (x0 + x1) / 2f
        path.cubicTo(mid, y0, mid, y1, x1, y1)
    }
    drawPath(path, color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
    path.lineTo(size.width, size.height)
    path.lineTo(0f, size.height)
    path.close()
    drawPath(path, color.copy(alpha = color.alpha * 0.18f))
}

private fun DrawScope.drawDots(levels: FloatArray, color: Color, fill: Float) {
    val slot = size.width / levels.size
    val radius = min(slot * fill, size.height) / 2f
    for (i in levels.indices) {
        val y = size.height - radius - levels[i] * (size.height - radius * 2f)
        drawCircle(color, radius, Offset(i * slot + slot / 2f, y))
    }
}

private fun DrawScope.drawRing(levels: FloatArray, color: Color, fill: Float, round: Boolean) {
    val outer = min(size.width, size.height) / 2f
    val inner = outer * 0.62f
    val reach = outer - inner
    val center = Offset(size.width / 2f, size.height / 2f)
    val gap = (2 * PI * inner / levels.size).toFloat()
    val stroke = (gap * fill).coerceIn(1.dp.toPx(), 12.dp.toPx())
    val cap = if (round) StrokeCap.Round else StrokeCap.Butt
    for (i in levels.indices) {
        val angle = (i.toFloat() / levels.size * 2 * PI - PI / 2).toFloat()
        val direction = Offset(cos(angle), sin(angle))
        val length = (levels[i] * reach).coerceAtLeast(stroke)
        drawLine(color, center + direction * inner, center + direction * (inner + length), stroke, cap)
    }
}
