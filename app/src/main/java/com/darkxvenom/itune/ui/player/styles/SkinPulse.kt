// shared frame clock and live audio spectrum pulse for declarative module players, visualizers, and shaders

package com.darkxvenom.itune.ui.player.styles

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import com.darkxvenom.itune.audio.AudioEngineManager
import com.darkxvenom.itune.backend.MusicPlayerState
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal const val SpectrumBandsCount = 16

internal class BarLevels {
    val shown = FloatArray(SpectrumBandsCount)

    fun update(raw: FloatArray) {
        val srcLen = raw.size
        if (srcLen == 0) {
            clear()
            return
        }
        for (i in 0 until SpectrumBandsCount) {
            val from = i * srcLen / SpectrumBandsCount
            val to = ((i + 1) * srcLen / SpectrumBandsCount).coerceAtLeast(from + 1).coerceAtMost(srcLen)
            var sum = 0f
            for (j in from until to) sum += raw[j]
            val target = (sum / (to - from)).coerceIn(0f, 1f)
            shown[i] = shown[i] * 0.62f + target * 0.38f
        }
    }

    fun synthesize(t: Float) {
        for (i in 0 until SpectrumBandsCount) {
            val phase = t * (2.6f + i * 0.25f) + i * 0.7f
            val wave = 0.28f + 0.24f * sin(phase) + 0.14f * cos(phase * 1.7f)
            shown[i] = wave.coerceIn(0.04f, 0.9f)
        }
    }

    fun clear() {
        for (i in shown.indices) shown[i] = shown[i] * 0.85f
    }
}

@Stable
internal class SkinPulse {
    var time by mutableFloatStateOf(0f)
        internal set
    var wall by mutableFloatStateOf(0f)
        internal set
    var bass by mutableFloatStateOf(0f)
        internal set
    var mid by mutableFloatStateOf(0f)
        internal set
    var treble by mutableFloatStateOf(0f)
        internal set
    var level by mutableFloatStateOf(0f)
        internal set
    var frame by mutableLongStateOf(0L)
        internal set

    internal val bars = BarLevels()
    val bands: FloatArray get() = bars.shown

    internal fun settle() {
        bars.clear()
        bass = 0f
        mid = 0f
        treble = 0f
        level = 0f
        frame++
    }
}

@Composable
internal fun rememberSkinPulse(needed: Boolean, preview: Boolean, always: Boolean = false): SkinPulse {
    val pulse = remember { SkinPulse() }
    val playing = MusicPlayerState.isPlaying
    val showing = rememberStyleShowing()
    val obscured = LocalAppContentObscured.current

    LaunchedEffect(needed, preview, playing, always, obscured) {
        if (!needed || preview || obscured) {
            pulse.settle()
            return@LaunchedEffect
        }
        snapshotFlow { showing() }.distinctUntilChanged().collectLatest { shown ->
            if (!shown) {
                pulse.settle()
                return@collectLatest
            }
            var last = 0L
            while (true) {
                val now = withFrameNanos { it }
                val dt = if (last == 0L) 0f else ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                last = now
                pulse.wall += dt
                if (playing || always) {
                    if (playing) pulse.time += dt
                    val rawLevels = AudioEngineManager.primaryStageLevels()
                    val hasRealEnergy = playing && rawLevels.any { it > 0.002f }
                    if (hasRealEnergy) {
                        pulse.bars.update(rawLevels)
                    } else if (playing) {
                        pulse.bars.synthesize(pulse.time)
                    } else {
                        pulse.bars.clear()
                    }
                    val b = pulse.bars.shown
                    pulse.bass = ((b[0] + b[1] + b[2] + b[3]) * 0.25f).coerceIn(0f, 1f)
                    pulse.mid = ((b[4] + b[5] + b[6] + b[7] + b[8] + b[9]) / 6f).coerceIn(0f, 1f)
                    pulse.treble = ((b[10] + b[11] + b[12] + b[13] + b[14] + b[15]) / 6f).coerceIn(0f, 1f)
                    pulse.level = ((pulse.bass + pulse.mid + pulse.treble) / 3f).coerceIn(0f, 1f)
                    pulse.frame++
                }
            }
        }
    }
    return pulse
}
