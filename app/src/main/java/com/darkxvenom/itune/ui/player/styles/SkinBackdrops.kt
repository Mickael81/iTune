// Player backdrop, moving picture / live layers, cover blur, and AGSL shader backgrounds.

package com.darkxvenom.itune.ui.player.styles

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.darkxvenom.itune.modules.skin.CoverMedia
import com.darkxvenom.itune.modules.skin.SkinBackdropStyle
import com.darkxvenom.itune.modules.skin.SkinBackground
import com.darkxvenom.itune.modules.skin.SkinLayer
import com.darkxvenom.itune.ui.artist.canvas.CanvasContentMode
import com.darkxvenom.itune.ui.artist.components.LocalReduceDynamicBlur
import com.darkxvenom.itune.ui.artist.components.backdrop.backdrops.layerBackdrop
import com.darkxvenom.itune.ui.theme.LookTheme

@Composable
internal fun SkinBackdrop(context: SkinContext) {
    val captured = context.backdrop?.let { Modifier.layerBackdrop(it) } ?: Modifier
    Box(Modifier.fillMaxSize().then(captured)) {
        SkinBackgroundFill(context.layout.background, context, dim = context.layout.dim)
        context.layout.layers.forEach { layer ->
            SkinLayerView(layer, context)
        }
    }
}

@Composable
private fun SkinLayerView(layer: SkinLayer, context: SkinContext) {
    Box(
        Modifier
            .fillMaxSize()
            .skinLayerMotion(layer.motion, layer.opacity, context.pulse),
    ) {
        SkinBackgroundFill(layer.background, context, dim = 0f)
    }
}

@Composable
internal fun SkinBackgroundFill(
    background: SkinBackground,
    context: SkinContext,
    dim: Float,
    modifier: Modifier = Modifier.fillMaxSize(),
) {
    val android = LocalContext.current
    val noBlur = LocalReduceDynamicBlur.current || LookTheme.noBlur
    when (background) {
        is SkinBackground.Tones -> {
            Box(modifier.background(Brush.verticalGradient(listOf(context.coverColor, context.accent.copy(alpha = 0.55f), Color(0xFF0A0A0D)))))
        }
        is SkinBackground.Player -> {
            val top = context.coverColor
            val mid = context.accent.copy(alpha = 0.72f)
            val base = when (background.style) {
                SkinBackdropStyle.APPLE_MUSIC, SkinBackdropStyle.AMBIENT -> Brush.verticalGradient(listOf(top, mid, Color(0xFF0A0A0D)))
                SkinBackdropStyle.DARK_GRADIENT -> Brush.verticalGradient(listOf(top.copy(alpha = 0.42f), Color(0xFF0D0D10), Color.Black))
                SkinBackdropStyle.SOLID -> SolidColor(Color(0xFF0B0B0D))
            }
            Box(modifier.background(base))
        }
        is SkinBackground.Fill -> {
            val colors = background.colors.map(context::color)
            val brush = when {
                colors.isEmpty() -> SolidColor(Color.Black)
                colors.size == 1 -> SolidColor(colors[0])
                else -> Brush.verticalGradient(colors)
            }
            Box(modifier.background(brush))
        }
        is SkinBackground.Picture -> {
            val resolved = remember(context.skin, background.image) { context.skin.resolve(background.image) }
            val model = remember(android, resolved) { movingPictureRequest(android, resolved) }
            val blurMod = if (background.blur > 0f && !noBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur(background.blur.dp)
            } else Modifier
            AsyncImage(
                model = model,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = modifier.then(blurMod),
            )
            if (background.edgeBlur) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawBehind {
                            drawRect(
                                Brush.radialGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.48f)),
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    radius = size.maxDimension * 0.75f,
                                ),
                            )
                        },
                )
            }
        }
        is SkinBackground.CoverBlur -> {
            val cover = context.artwork
            val blurMod = if (!noBlur && background.blur > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur(background.blur.dp)
            } else Modifier
            if (cover != null) {
                AsyncImage(
                    model = cover,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = modifier.then(blurMod),
                )
            } else {
                Box(modifier.background(Brush.verticalGradient(listOf(context.coverColor, Color(0xFF0A0A0D)))))
            }
            if (background.dim > 0f) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = background.dim.coerceIn(0f, 1f))))
            }
        }
        is SkinBackground.Shader -> {
            SkinShaderSurface(background.program, context, modifier) {
                SkinBackgroundFill(background.fallback, context, dim = 0f, modifier = modifier)
            }
        }
        is SkinBackground.Live -> {
            val media = background.media
            val firstLoop = media.firstOrNull { it is CoverMedia.Loop } as? CoverMedia.Loop
            val wantsAnimated = media.any { it is CoverMedia.Animated || it is CoverMedia.Video || it is CoverMedia.Auto }
            when {
                wantsAnimated && !context.preview -> {
                    SkinBackgroundFill(background.fallback, context, dim = 0f, modifier = modifier)
                    TrackCanvasOverlay(
                        isPlaying = true,
                        previewMode = false,
                        contentMode = CanvasContentMode.CROP,
                        modifier = modifier,
                    )
                }
                firstLoop != null -> {
                    val loopRes = remember(context.skin, firstLoop.path) { context.skin.resolve(firstLoop.path) }
                    AsyncImage(
                        model = movingPictureRequest(android, loopRes),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = modifier,
                    )
                }
                else -> SkinBackgroundFill(background.fallback, context, dim = 0f, modifier = modifier)
            }
        }
    }
    if (dim > 0f) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim.coerceIn(0f, 1f))))
    }
}
