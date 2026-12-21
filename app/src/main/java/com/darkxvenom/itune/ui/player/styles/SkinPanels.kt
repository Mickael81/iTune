// Blur panels, styled container boxes (with optional frosted glass), and SVG vector path blocks.

package com.darkxvenom.itune.ui.player.styles

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import com.darkxvenom.itune.modules.skin.SkinBlock
import com.darkxvenom.itune.ui.artist.components.LocalReduceDynamicBlur
import com.darkxvenom.itune.ui.artist.components.frostedBarGlass
import com.darkxvenom.itune.ui.theme.LookTheme

@Composable
internal fun SkinBlurBlock(block: SkinBlock.Blur, context: SkinContext, modifier: Modifier) {
    val shape = RoundedCornerShape(block.corner)
    val colors = block.colors.map(context::color)
    val noBlur = LocalReduceDynamicBlur.current || LookTheme.noBlur
    val glassBackdrop = context.backdrop
    val sized = modifier
        .then(block.width?.let { Modifier.width(it) } ?: Modifier.fillMaxWidth())
        .height(block.height)
        .clip(shape)

    if (!noBlur && glassBackdrop != null && !context.preview) {
        val tint = colors.firstOrNull() ?: Color.Black
        val tintAlpha = colors.firstOrNull()?.alpha?.coerceIn(0.25f, 0.88f) ?: 0.52f
        val blurred = sized.frostedBarGlass(
            shape = shape,
            backdropOverride = glassBackdrop,
            tintColor = tint.copy(alpha = 1f),
            tintAlpha = tintAlpha,
            blurStrengthPx = block.radius.coerceIn(6f, 60f),
            borderWidth = 0.dp,
            borderColor = Color.Transparent,
        )
        Box(blurred)
        return
    }

    val brush = when {
        colors.isEmpty() -> SolidColor(Color.Black.copy(alpha = 0.45f))
        colors.size == 1 -> SolidColor(colors[0])
        else -> Brush.verticalGradient(colors)
    }
    Box(sized.background(brush))
}

@Composable
internal fun SkinBox(block: SkinBlock.Box, context: SkinContext, modifier: Modifier) {
    val shape = RoundedCornerShape(block.corner)
    val colors = block.fill.map(context::color)
    val noBlur = LocalReduceDynamicBlur.current || LookTheme.noBlur
    val interactive = LocalStyleInteractive.current
    val runTarget = block.target?.let { rememberTargetRunner(context) }

    val cfg = block.glassConfig ?: block.glass?.let { com.darkxvenom.itune.modules.skin.SkinGlassConfig(blur = it) }
    val sized = modifier
        .then(block.width?.let { Modifier.width(it) } ?: Modifier.fillMaxWidth())
        .then(block.height?.let { Modifier.height(it) } ?: Modifier)
        .then(if (block.shadow) Modifier.shadow(12.dp, shape) else Modifier)
        .clip(shape)

    val bgMod = if (!noBlur && cfg != null && context.backdrop != null && !context.preview) {
        val tint = cfg.tint?.let(context::color) ?: colors.firstOrNull() ?: Color.Black
        val alpha = (cfg.tint?.let { tint.alpha } ?: colors.firstOrNull()?.alpha ?: 0.5f).coerceIn(0.25f, 0.88f)
        sized.frostedBarGlass(
            shape = shape,
            backdropOverride = context.backdrop,
            tintColor = tint.copy(alpha = 1f),
            tintAlpha = alpha,
            blurStrengthPx = cfg.blur.coerceIn(6f, 60f),
            borderWidth = block.stroke ?: if (cfg.outline) 0.75.dp else 0.dp,
            borderColor = if (block.stroke != null) context.color(block.strokeColor) else Color.White.copy(alpha = 0.16f),
        )
    } else {
        val brush = when {
            colors.isEmpty() -> SolidColor(Color.Transparent)
            colors.size == 1 -> SolidColor(colors[0])
            else -> block.gradient.brush(colors)
        }
        sized
            .background(brush, shape)
            .then(block.stroke?.let { Modifier.border(it, context.color(block.strokeColor), shape) } ?: Modifier)
    }

    val clickableMod = if (runTarget != null && block.target != null && !context.preview) {
        bgMod.clickable(enabled = interactive()) { runTarget(block.target) }
    } else {
        bgMod
    }

    Box(modifier = clickableMod.padding(block.padding)) {
        if (block.row) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(block.gap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RowBlocks(block.blocks, context)
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(block.gap),
                horizontalAlignment = context.layout.align.horizontal,
            ) {
                ColumnBlocks(block.blocks, context, grow = false)
            }
        }
    }
}

@Composable
internal fun SkinVector(block: SkinBlock.Vector, context: SkinContext, modifier: Modifier) {
    val parsedPath = remember(block.data) {
        runCatching {
            PathParser().parsePathString(block.data).toPath()
        }.getOrNull()
    } ?: return
    val drawPath = remember { Path() }
    val matrix = remember { Matrix() }
    val fills = block.fill.map(context::color)
    val strokeColor = block.strokeColor?.let(context::color) ?: context.tones.ink
    Canvas(
        modifier
            .then(block.width?.let { Modifier.width(it) } ?: Modifier.fillMaxWidth())
            .height(block.height),
    ) {
        val vw = block.viewWidth.coerceAtLeast(1f)
        val vh = block.viewHeight.coerceAtLeast(1f)
        val sx = size.width / vw
        val sy = size.height / vh
        drawPath.reset()
        drawPath.addPath(parsedPath)
        matrix.reset()
        matrix.scale(sx, sy)
        drawPath.transform(matrix)

        if (fills.size == 1) {
            drawPath(drawPath, color = fills[0])
        } else if (fills.size > 1) {
            drawPath(drawPath, brush = Brush.horizontalGradient(fills))
        }
        block.stroke?.let { w ->
            drawPath(
                path = drawPath,
                color = strokeColor,
                style = Stroke(width = w.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}
