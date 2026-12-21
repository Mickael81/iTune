// Theme behavior flags provided by an active skin module across the app.

package com.darkxvenom.itune.ui.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.darkxvenom.itune.modules.skin.ActiveSkin
import com.darkxvenom.itune.modules.skin.ThemeDetailLayout
import com.darkxvenom.itune.modules.skin.ThemeDropdownConfig
import com.darkxvenom.itune.modules.skin.ThemeLyricsConfig
import com.darkxvenom.itune.modules.skin.ThemeQueueConfig
import kotlin.math.floor

object LookTheme {
    val flickerPress: Boolean get() = ActiveSkin.theme?.flickerPress == true
    val flickerMotion: Boolean get() = ActiveSkin.theme?.flickerMotion == true
    val glitchMotion: Boolean get() = ActiveSkin.theme?.glitchMotion == true
    val motionFps: Int get() = ActiveSkin.theme?.theme?.motionFps ?: 12
    val hideTopBar: Boolean get() = ActiveSkin.theme?.hideTopBar == true
    val noBlur: Boolean get() = ActiveSkin.theme?.noBlur == true
    val noCoverTint: Boolean get() = ActiveSkin.theme?.noCoverTint == true
    val terminalLyrics: Boolean get() = ActiveSkin.theme?.terminalLyrics == true
    val lyricsConfig: ThemeLyricsConfig get() = ActiveSkin.theme?.theme?.lyricsConfig ?: ThemeLyricsConfig()
    val treeQueue: Boolean get() = ActiveSkin.theme?.treeQueue == true
    val queueConfig: ThemeQueueConfig get() = ActiveSkin.theme?.theme?.queueConfig ?: ThemeQueueConfig()
    val detailLayout: ThemeDetailLayout get() = ActiveSkin.theme?.detailLayout ?: ThemeDetailLayout.Default
    val outlinedDropdown: Boolean get() = ActiveSkin.theme?.outlinedDropdown == true
    val dropdownConfig: ThemeDropdownConfig get() = ActiveSkin.theme?.theme?.dropdownConfig ?: ThemeDropdownConfig()
    val outline: Dp get() = ActiveSkin.theme?.theme?.outline ?: 0.dp
    val pureOutline: Boolean get() = outline > 0.dp

    val noGrey: Boolean
        get() = ActiveSkin.theme?.let {
            it.theme.outline > 0.dp || it.color(it.theme.colors.background) != null || it.color(it.theme.colors.surface) != null
        } == true

    val background: Color? get() = ActiveSkin.theme?.let { it.color(it.theme.colors.background) }
    val surface: Color? get() = ActiveSkin.theme?.let { it.color(it.theme.colors.surface) ?: it.color(it.theme.colors.background) }
    val ink: Color? get() = ActiveSkin.theme?.let { it.color(it.theme.colors.ink) }
    val muted: Color? get() = ActiveSkin.theme?.let { it.color(it.theme.colors.muted) }
    val accent: Color? get() = ActiveSkin.theme?.let { it.color(it.theme.colors.accent) ?: it.color(it.theme.colors.ink) }
    val line: Color? get() = ActiveSkin.theme?.let { it.color(it.theme.colors.line) ?: it.color(it.theme.colors.ink) }
    val press: Color? get() = ActiveSkin.theme?.let { it.color(it.theme.colors.press) } ?: line
    val border: BorderStroke? get() = line?.takeIf { outline > 0.dp }?.let { BorderStroke(outline, it) }

    fun cardFill(color: Color): Color = if (border != null || noGrey) surface ?: background ?: color else color
    fun placeholderFill(fallback: Color): Color = if (noGrey) surface ?: background ?: Color.Black else fallback
}

fun Modifier.lookFill(color: Color, shape: Shape): Modifier {
    val width = LookTheme.outline
    val line = LookTheme.line
    if (width <= 0.dp || line == null) return background(color, shape)
    return background(LookTheme.surface ?: LookTheme.background ?: Color.Black, shape).border(width, line, shape)
}

fun stepProgress(t: Float, durationMs: Int = 320, fps: Int = LookTheme.motionFps): Float {
    val clamped = t.coerceIn(0f, 1f)
    if (clamped <= 0f) return 0f
    if (clamped >= 1f) return 1f
    val steps = ((durationMs / 1000f) * fps.coerceIn(4, 30)).toInt().coerceAtLeast(3)
    return floor(clamped * steps) / steps.toFloat()
}

private val FlickerSteps = floatArrayOf(0f, 0.92f, 0.08f, 1f, 0.22f, 0.96f, 0.45f, 1f)
private val GlitchJitterDp = floatArrayOf(-12f, 9f, -6f, 14f, -4f, 5f, -2f, 0f)
private val GlitchScaleYSteps = floatArrayOf(0.94f, 1.03f, 0.97f, 1.02f, 0.99f, 1.01f, 1f, 1f)

fun flickerOf(t: Float): Float {
    val clamped = t.coerceIn(0f, 1f)
    if (clamped <= 0f) return 0f
    if (clamped >= 1f) return 1f
    val idx = (clamped * FlickerSteps.size).toInt().coerceIn(0, FlickerSteps.lastIndex)
    return FlickerSteps[idx]
}

fun glitchJitterDp(t: Float): Float {
    val clamped = t.coerceIn(0f, 1f)
    if (clamped <= 0f || clamped >= 0.96f) return 0f
    val idx = (clamped * GlitchJitterDp.size).toInt().coerceIn(0, GlitchJitterDp.lastIndex)
    return GlitchJitterDp[idx]
}

fun glitchScaleY(t: Float): Float {
    val clamped = t.coerceIn(0f, 1f)
    if (clamped <= 0f || clamped >= 0.96f) return 1f
    val idx = (clamped * GlitchScaleYSteps.size).toInt().coerceIn(0, GlitchScaleYSteps.lastIndex)
    return GlitchScaleYSteps[idx]
}

fun GraphicsLayerScope.applyLookTransition(progress: Float) {
    val q = stepProgress(progress, durationMs = 340)
    alpha = flickerOf(q)
    if (LookTheme.glitchMotion || LookTheme.flickerMotion) {
        translationX = glitchJitterDp(q).dp.toPx()
        translationY = 0f
        scaleY = glitchScaleY(q)
    }
}

val FlickerEasing = Easing { t ->
    val q = stepProgress(t, durationMs = 340)
    flickerOf(q)
}

val GlitchScaleEasing = Easing { t ->
    val q = stepProgress(t, durationMs = 340)
    if (q >= 0.92f) 1f else (0.5f + 0.5f * flickerOf(q))
}

fun lookFade(alpha: Float): Float = if (LookTheme.flickerMotion) flickerOf(stepProgress(alpha, 260)) else alpha

val FlickerEnter: EnterTransition =
    fadeIn(tween(340, easing = FlickerEasing)) +
        scaleIn(tween(340, easing = GlitchScaleEasing), initialScale = 0.985f)

val FlickerExit: ExitTransition =
    fadeOut(tween(220, easing = FlickerEasing)) +
        scaleOut(tween(220, easing = GlitchScaleEasing), targetScale = 1.015f)
