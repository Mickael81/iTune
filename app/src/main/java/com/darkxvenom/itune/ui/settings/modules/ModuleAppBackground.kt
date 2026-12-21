// Renders a look module's wallpaper behind screens or inside individual declarative pages.

package com.darkxvenom.itune.ui.settings.modules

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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.modules.skin.ActiveAppBackground
import com.darkxvenom.itune.modules.skin.ActiveSkin
import com.darkxvenom.itune.modules.skin.GradientKind
import com.darkxvenom.itune.modules.skin.ModuleSkin
import com.darkxvenom.itune.modules.skin.PageBackground
import com.darkxvenom.itune.modules.skin.SkinAppBackground
import com.darkxvenom.itune.modules.skin.SkinColor
import com.darkxvenom.itune.modules.skin.SkinProgram
import com.darkxvenom.itune.modules.skin.parseHexColor
import com.darkxvenom.itune.ui.artist.components.LocalReduceDynamicBlur
import com.darkxvenom.itune.ui.components.asAgslPaintShader
import com.darkxvenom.itune.ui.components.setAgslColorUniform
import com.darkxvenom.itune.ui.components.setAgslUniform
import com.darkxvenom.itune.ui.player.styles.brush
import com.darkxvenom.itune.ui.player.styles.movingPictureRequest
import com.darkxvenom.itune.ui.player.styles.rememberStyleTones
import com.darkxvenom.itune.ui.theme.LookTheme

@Composable
fun ModuleAppBackgroundHost(
    currentScreen: String,
    active: ActiveAppBackground? = ActiveSkin.appBackground,
) {
    val bg = active ?: return
    val spec = bg.background
    if (spec.screens.isNotEmpty() && spec.screens.none { it.equals(currentScreen, ignoreCase = true) }) {
        return
    }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = spec.opacity.coerceIn(0f, 1f) }) {
        PageBackgroundLayer(
            background = spec.background,
            values = bg.values,
            skin = bg.skin,
            coverUrl = MusicPlayerState.currentTrack?.thumbnailUrl,
            dimOverride = spec.dim,
        )
        spec.layers.forEach { layer ->
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = layer.opacity.coerceIn(0f, 1f) }) {
                PageBackgroundLayer(
                    background = layer.background,
                    values = bg.values,
                    skin = bg.skin,
                    coverUrl = MusicPlayerState.currentTrack?.thumbnailUrl,
                    dimOverride = 0f,
                )
            }
        }
    }
}

@Composable
internal fun PageBackgroundLayer(
    background: PageBackground?,
    values: Map<String, String>,
    skin: ModuleSkin,
    coverUrl: String?,
    modifier: Modifier = Modifier.fillMaxSize(),
    dimOverride: Float? = null,
) {
    if (background == null) return
    val android = LocalContext.current
    val noBlur = LocalReduceDynamicBlur.current || LookTheme.noBlur
    val tones = rememberStyleTones(coverUrl, dynamicColoring = true)

    fun resolveColor(c: SkinColor): Color = when (c) {
        is SkinColor.Fixed -> c.color
        SkinColor.Ink -> LookTheme.ink ?: tones.ink
        SkinColor.InkSoft -> LookTheme.muted ?: tones.inkSoft
        SkinColor.Played -> tones.played
        SkinColor.Remaining -> tones.remaining
        SkinColor.Chip -> tones.chip
        SkinColor.Cover -> tones.chip
        SkinColor.Accent -> LookTheme.accent ?: tones.played
        is SkinColor.Setting -> parseHexColor(values[c.key]) ?: resolveColor(c.fallback)
    }

    when (background) {
        is PageBackground.Fill -> {
            val cols = background.colors.map(::resolveColor)
            val brush = if (cols.size <= 1) SolidColor(cols.firstOrNull() ?: Color.Black) else background.gradient.brush(cols)
            Box(modifier.background(brush))
        }
        is PageBackground.Picture -> {
            val resolved = remember(skin, background.image) { skin.resolve(background.image) }
            val model = remember(android, resolved) { movingPictureRequest(android, resolved) }
            val blurMod = if (!noBlur && background.blur > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur(background.blur.dp)
            } else Modifier
            AsyncImage(
                model = model,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = modifier.then(blurMod),
            )
            val dim = dimOverride ?: background.dim
            if (dim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim.coerceIn(0f, 1f))))
        }
        is PageBackground.SubjectCover, is PageBackground.PlayingCover -> {
            val blurDp = (background as? PageBackground.SubjectCover)?.blur ?: (background as? PageBackground.PlayingCover)?.blur ?: 36f
            val dim = dimOverride ?: (background as? PageBackground.SubjectCover)?.dim ?: (background as? PageBackground.PlayingCover)?.dim ?: 0.45f
            val cover = coverUrl ?: MusicPlayerState.currentTrack?.thumbnailUrl
            val blurMod = if (!noBlur && blurDp > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(blurDp.dp) else Modifier
            if (cover != null) {
                AsyncImage(
                    model = cover,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = modifier.then(blurMod),
                )
            } else {
                Box(modifier.background(Brush.verticalGradient(listOf(tones.chip, Color(0xFF0A0A0D)))))
            }
            if (dim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim.coerceIn(0f, 1f))))
        }
        is PageBackground.Ambient -> {
            val dim = dimOverride ?: background.dim
            Box(modifier.background(Brush.verticalGradient(listOf(tones.chip, tones.played.copy(alpha = 0.5f), Color.Black))))
            if (dim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim.coerceIn(0f, 1f))))
        }
        is PageBackground.SubjectPalette -> {
            Box(modifier.background(Brush.verticalGradient(listOf(tones.played.copy(alpha = background.wash.coerceIn(0f, 1f)), Color(0xFF0B0B0E)))))
        }
        is PageBackground.Shader -> {
            val program: SkinProgram? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ActiveSkin.shader(skin.moduleId, background.program.file)?.takeIf { it.isNative }
            } else null
            if (program != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val shader = program.shader
                val brush = remember(shader) { androidx.compose.ui.graphics.ShaderBrush(shader.asAgslPaintShader()) }
                val declared = program.declared
                Box(
                    modifier.drawBehind {
                        if ("size" in declared) shader.setAgslUniform("size", size.width, size.height)
                        if ("density" in declared) shader.setAgslUniform("density", density)
                        if ("accent" in declared) shader.setAgslColorUniform("accent", (LookTheme.accent ?: tones.played).toArgb())
                        background.program.uniforms.forEach { (k, v) -> if (k in declared) shader.setAgslUniform(k, v) }
                        drawRect(brush)
                    },
                )
            } else {
                val cols = background.fallback.map(::resolveColor)
                val brush = if (cols.size <= 1) SolidColor(cols.firstOrNull() ?: Color(0xFF0B0B0D)) else Brush.verticalGradient(cols)
                Box(modifier.background(brush))
            }
        }
    }
    if (dimOverride != null && dimOverride > 0f && background !is PageBackground.Picture && background !is PageBackground.SubjectCover && background !is PageBackground.PlayingCover && background !is PageBackground.Ambient) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dimOverride.coerceIn(0f, 1f))))
    }
}
