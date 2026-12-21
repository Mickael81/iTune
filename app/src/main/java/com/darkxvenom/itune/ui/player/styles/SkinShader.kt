// renders a module's AGSL shader block using native Android 13+ RuntimeShader with audio/playback/setting uniforms

package com.darkxvenom.itune.ui.player.styles

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.toArgb
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.modules.skin.ActiveSkin
import com.darkxvenom.itune.modules.skin.SkinBlock
import com.darkxvenom.itune.modules.skin.SkinProgram
import com.darkxvenom.itune.modules.skin.SkinShaderSource
import com.darkxvenom.itune.ui.components.asAgslPaintShader
import com.darkxvenom.itune.ui.components.setAgslColorUniform
import com.darkxvenom.itune.ui.components.setAgslUniform

@Composable
internal fun SkinShaderSurface(
    source: SkinShaderSource,
    context: SkinContext,
    modifier: Modifier,
    fallback: @Composable () -> Unit,
) {
    val program = ActiveSkin.shader(context.skin.moduleId, source.file)
    if (program == null || !program.isNative || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        fallback()
        return
    }
    ShaderFill(program, source, context, modifier)
}

@Composable
internal fun SkinShaderBlock(block: SkinBlock.Shader, context: SkinContext, modifier: Modifier) {
    val shape = RoundedCornerShape(block.corner)
    val sized = modifier
        .then(block.width?.let { Modifier.width(it) } ?: Modifier.fillMaxWidth())
        .height(block.height)
        .clip(shape)
    SkinShaderSurface(block.program, context, sized) {
        val fill = block.fallback?.let(context::color) ?: Color.White.copy(alpha = 0.08f)
        Box(sized.background(fill))
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun ShaderFill(
    program: SkinProgram,
    source: SkinShaderSource,
    context: SkinContext,
    modifier: Modifier,
) {
    val shader = program.shader
    val brush = remember(shader) { ShaderBrush(shader.asAgslPaintShader()) }
    val declared = program.declared
    Spacer(
        modifier = modifier.drawBehind {
            val pulse = context.pulse
            if (declared.any { it in DynamicUniforms }) pulse.frame
            if ("size" in declared) shader.setAgslUniform("size", size.width, size.height)
            if ("time" in declared) shader.setAgslUniform("time", pulse.time)
            if ("density" in declared) shader.setAgslUniform("density", density)
            if ("level" in declared) shader.setAgslUniform("level", pulse.level)
            if ("bass" in declared) shader.setAgslUniform("bass", pulse.bass)
            if ("mid" in declared) shader.setAgslUniform("mid", pulse.mid)
            if ("treble" in declared) shader.setAgslUniform("treble", pulse.treble)
            if ("playing" in declared) shader.setAgslUniform("playing", if (MusicPlayerState.isPlaying) 1f else 0f)
            if ("progress" in declared) {
                shader.setAgslUniform("progress", (context.position.positionMs().toFloat() / context.duration.coerceAtLeast(1L)).coerceIn(0f, 1f))
            }
            if ("position" in declared) shader.setAgslUniform("position", context.position.positionMs() / 1000f)
            if ("duration" in declared) shader.setAgslUniform("duration", context.duration / 1000f)
            if ("played" in declared) shader.setAgslColorUniform("played", context.tones.played.toArgb())
            if ("remaining" in declared) shader.setAgslColorUniform("remaining", context.tones.remaining.toArgb())
            if ("cover" in declared) shader.setAgslColorUniform("cover", context.coverColor.toArgb())
            if ("accent" in declared) shader.setAgslColorUniform("accent", context.accent.toArgb())
            if ("line" in declared) shader.setAgslUniform("line", context.lyricClock.line().toFloat())
            if ("lineCount" in declared) shader.setAgslUniform("lineCount", context.lyricClock.lines.size.toFloat())
            if ("lineProgress" in declared) shader.setAgslUniform("lineProgress", context.lyricClock.lineProgress())
            if ("wordProgress" in declared) shader.setAgslUniform("wordProgress", context.lyricClock.wordProgress())
            if ("singing" in declared) shader.setAgslUniform("singing", if (context.lyricClock.singing()) 1f else 0f)
            source.uniforms.forEach { (k, v) -> if (k in declared) shader.setAgslUniform(k, v) }
            drawRect(brush)
        },
    )
}

private val DynamicUniforms = setOf("time", "level", "bass", "mid", "treble", "progress", "line", "lineProgress", "wordProgress", "position")
