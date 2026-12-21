// module player animations: keyframes, audio/progress clocks, conditional states, and event triggers

package com.darkxvenom.itune.modules.skin

import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Immutable

enum class PoseProp(val neutral: Float) {
    X(0f), Y(0f), Scale(1f), ScaleX(1f), ScaleY(1f), Rotate(0f), RotateX(0f), RotateY(0f), Opacity(1f), Blur(0f);

    val multiplies: Boolean get() = this == Scale || this == ScaleX || this == ScaleY || this == Opacity
}

@Immutable
class SkinTrack(val prop: PoseProp, val at: FloatArray, val values: FloatArray, val easings: List<Easing?>) {
    fun valueAt(t: Float, fallback: Easing): Float {
        if (t <= at[0]) return values[0]
        val last = at.size - 1
        if (t >= at[last]) return values[last]
        var i = 0
        while (i < last - 1 && t >= at[i + 1]) i++
        val span = (at[i + 1] - at[i]).coerceAtLeast(0.0001f)
        val local = (easings[i] ?: fallback).transform(((t - at[i]) / span).coerceIn(0f, 1f))
        return values[i] + (values[i + 1] - values[i]) * local
    }
}

@Immutable
class SkinKeyframes(val tracks: List<SkinTrack>)

enum class SkinRepeat { Once, Loop, PingPong }

enum class SkinClock { Time, Progress, Level, Bass, Mid, Treble, Line, Word }

@Immutable
data class SkinTimeline(
    val frames: SkinKeyframes,
    val durationMs: Int,
    val delayMs: Int,
    val repeat: SkinRepeat,
    val clock: SkinClock,
    val easing: Easing,
    val always: Boolean,
) {
    fun position(elapsedMs: Float): Float {
        val run = elapsedMs - delayMs
        if (run <= 0f) return 0f
        val cycles = run / durationMs.coerceAtLeast(1)
        return when (repeat) {
            SkinRepeat.Once -> cycles.coerceAtMost(1f)
            SkinRepeat.Loop -> cycles - cycles.toInt()
            SkinRepeat.PingPong -> (cycles % 2f).let { if (it > 1f) 2f - it else it }
        }
    }
}

@Immutable
data class SkinState(val condition: SkinCondition, val values: Map<PoseProp, Float>)

@Immutable
data class SkinTransition(val durationMs: Int, val easing: Easing, val spring: Boolean)

enum class SkinEvent { Song, Play, Pause, Like, Unlike, Open, Beat, Line, Queue }

@Immutable
data class SkinTrigger(val event: SkinEvent, val timeline: SkinTimeline)

enum class SkinFlag(val key: String) {
    Playing("@playing"), Paused("@paused"), Liked("@liked"), Shuffle("@shuffle"), Repeat("@repeat"), Lyrics("@lyrics"), Landscape("@landscape"),
    Singing("@singing"),
    HasNext("@hasNext"),
    HasPrev("@hasPrev"),
    RepeatOne("@repeatOne"),
    Lossless("@lossless"),
    About("@about");

    companion object {
        fun of(key: String): SkinFlag? {
            val clean = key.trim()
            return entries.firstOrNull { it.key.equals(clean, ignoreCase = true) } ?: when (clean.lowercase()) {
                "@next" -> HasNext
                "@prev", "@previous" -> HasPrev
                else -> null
            }
        }
    }
}
