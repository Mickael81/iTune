// a styled block's animation pipeline: loops, clock-driven keyframes, state transitions, one-shot event triggers, and entrance effects

package com.darkxvenom.itune.ui.player.styles

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.modules.skin.EnterKind
import com.darkxvenom.itune.modules.skin.MotionKind
import com.darkxvenom.itune.modules.skin.PoseProp
import com.darkxvenom.itune.modules.skin.SkinBlock
import com.darkxvenom.itune.modules.skin.SkinClock
import com.darkxvenom.itune.modules.skin.SkinEnter
import com.darkxvenom.itune.modules.skin.SkinEvent
import com.darkxvenom.itune.modules.skin.SkinFlag
import com.darkxvenom.itune.modules.skin.SkinMotion
import com.darkxvenom.itune.modules.skin.SkinRepeat
import com.darkxvenom.itune.modules.skin.SkinTimeline
import com.darkxvenom.itune.modules.skin.SkinTrigger
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Stable
internal class SkinLive {
    var playing by mutableStateOf(false)
    var liked by mutableStateOf(false)
    var shuffle by mutableStateOf(false)
    var repeat by mutableStateOf(false)
    var repeatOne by mutableStateOf(false)
    var singing by mutableStateOf(false)
}

@Composable
internal fun rememberSkinLive(flags: Set<SkinFlag>, preview: Boolean, clock: LyricClock): SkinLive {
    val live = remember { SkinLive() }
    val track = MusicPlayerState.currentTrack
    live.playing = MusicPlayerState.isPlaying
    live.shuffle = MusicPlayerState.shuffleEnabled
    live.repeat = MusicPlayerState.repeatMode != Player.REPEAT_MODE_OFF
    live.repeatOne = MusicPlayerState.repeatMode == Player.REPEAT_MODE_ONE
    live.liked = track?.let { MusicPlayerState.isFavorite(it.id) || it.liked } == true

    if (SkinFlag.Singing in flags && !preview) {
        LaunchedEffect(clock) {
            snapshotFlow { clock.singing() }.distinctUntilChanged().collect { live.singing = it }
        }
    }
    return live
}

@Stable
internal class SkinEvents {
    val flow = MutableSharedFlow<SkinEvent>(extraBufferCapacity = 16)
}

@Composable
internal fun rememberSkinEvents(events: Set<SkinEvent>, pulse: SkinPulse, preview: Boolean, clock: LyricClock): SkinEvents? {
    if (events.isEmpty() || preview) return null
    val hub = remember { SkinEvents() }
    val showing = rememberStyleShowing()
    LaunchedEffect(events, clock) {
        coroutineScope {
            if (SkinEvent.Line in events) launch {
                snapshotFlow { clock.line() }.distinctUntilChanged().drop(1).collect { line ->
                    if (line in clock.lines.indices) hub.flow.tryEmit(SkinEvent.Line)
                }
            }
            if (SkinEvent.Open in events) launch {
                snapshotFlow { showing() }.distinctUntilChanged().collect { if (it) hub.flow.tryEmit(SkinEvent.Open) }
            }
            if (SkinEvent.Song in events) launch {
                snapshotFlow { MusicPlayerState.currentTrack?.id }.distinctUntilChanged().drop(1).collect { hub.flow.tryEmit(SkinEvent.Song) }
            }
            if (SkinEvent.Queue in events) launch {
                snapshotFlow { MusicPlayerState.queue.size to MusicPlayerState.queueIndex }.distinctUntilChanged().drop(1).collect {
                    hub.flow.tryEmit(SkinEvent.Queue)
                }
            }
            if (SkinEvent.Play in events || SkinEvent.Pause in events) launch {
                snapshotFlow { MusicPlayerState.isPlaying }.distinctUntilChanged().drop(1).collect {
                    hub.flow.tryEmit(if (it) SkinEvent.Play else SkinEvent.Pause)
                }
            }
            if (SkinEvent.Like in events || SkinEvent.Unlike in events) launch {
                var last: Pair<String?, Boolean>? = null
                snapshotFlow {
                    val t = MusicPlayerState.currentTrack
                    t?.id to (t?.let { MusicPlayerState.isFavorite(it.id) || it.liked } == true)
                }.distinctUntilChanged().collect { now ->
                    val before = last
                    last = now
                    if (before != null && before.first == now.first && before.second != now.second) {
                        hub.flow.tryEmit(if (now.second) SkinEvent.Like else SkinEvent.Unlike)
                    }
                }
            }
            if (SkinEvent.Beat in events) launch {
                var armed = true
                var lastAt = 0L
                snapshotFlow { pulse.bass }.collect { bass ->
                    val now = System.nanoTime()
                    if (armed && bass > 0.62f && now - lastAt > 180_000_000L) {
                        hub.flow.tryEmit(SkinEvent.Beat)
                        armed = false
                        lastAt = now
                    } else if (bass < 0.42f) {
                        armed = true
                    }
                }
            }
        }
    }
    return hub
}

@Stable
internal class TriggerRun(val trigger: SkinTrigger) {
    val elapsed = Animatable(0f)
    val totalMs: Float = trigger.timeline.delayMs + trigger.timeline.durationMs * (if (trigger.timeline.repeat == SkinRepeat.PingPong) 2f else 1f)

    suspend fun play() {
        elapsed.snapTo(0f)
        elapsed.animateTo(totalMs, tween(totalMs.toInt().coerceAtLeast(1), easing = LinearEasing))
    }
}

@Stable
internal class BlockMotion(
    val enter: () -> Float,
    val weights: List<Animatable<Float, AnimationVector1D>>,
    val runs: List<TriggerRun>,
) {
    val pose = PoseSum()
}

@Stable
internal class PoseSum {
    var x = 0f
    var y = 0f
    var scaleX = 1f
    var scaleY = 1f
    var rotate = 0f
    var rotateX = 0f
    var rotateY = 0f
    var opacity = 1f
    var blur = 0f

    fun reset(baseX: Float, baseY: Float, baseScale: Float, baseRotate: Float, baseOpacity: Float, baseBlur: Float) {
        x = baseX
        y = baseY
        scaleX = baseScale
        scaleY = baseScale
        rotate = baseRotate
        rotateX = 0f
        rotateY = 0f
        opacity = baseOpacity
        blur = baseBlur
    }

    fun applyProp(prop: PoseProp, value: Float) {
        when (prop) {
            PoseProp.X -> x += value
            PoseProp.Y -> y += value
            PoseProp.Scale -> { scaleX *= value; scaleY *= value }
            PoseProp.ScaleX -> scaleX *= value
            PoseProp.ScaleY -> scaleY *= value
            PoseProp.Rotate -> rotate += value
            PoseProp.RotateX -> rotateX += value
            PoseProp.RotateY -> rotateY += value
            PoseProp.Opacity -> opacity *= value
            PoseProp.Blur -> blur += value
        }
    }

    fun applyBlend(prop: PoseProp, value: Float, weight: Float) {
        if (weight <= 0.0001f) return
        val delta = value - prop.neutral
        applyProp(prop, prop.neutral + delta * weight)
    }

    fun applyTimeline(timeline: SkinTimeline, t: Float) {
        val eased = timeline.easing.transform(t.coerceIn(0f, 1f))
        timeline.frames.tracks.forEach { track ->
            applyProp(track.prop, track.valueAt(eased, timeline.easing))
        }
    }
}

@Composable
internal fun rememberBlockMotion(block: SkinBlock.Styled, context: SkinContext): BlockMotion {
    val enter = rememberEnterProgress(block.enter, context.preview)
    val current by rememberUpdatedState(context)
    val weights = remember(block.states) { block.states.map { Animatable(if (context.holds(it.condition)) 1f else 0f) } }
    val runs = remember(block.triggers) { block.triggers.map(::TriggerRun) }

    if (weights.isNotEmpty()) {
        LaunchedEffect(block.states, block.transition, context.preview) {
            val t = block.transition
            block.states.forEachIndexed { i, state ->
                launch {
                    snapshotFlow { current.holds(state.condition) }.distinctUntilChanged().collect { active ->
                        val target = if (active) 1f else 0f
                        when {
                            context.preview || t == null || t.durationMs == 0 -> weights[i].snapTo(target)
                            t.spring -> weights[i].animateTo(target, spring(dampingRatio = 0.8f, stiffness = 260f))
                            else -> weights[i].animateTo(target, tween(t.durationMs, easing = t.easing))
                        }
                    }
                }
            }
        }
    }
    val eventsHub = context.events
    if (runs.isNotEmpty() && eventsHub != null && !context.preview) {
        LaunchedEffect(eventsHub, runs) {
            eventsHub.flow.collect { ev ->
                runs.filter { it.trigger.event == ev }.forEach { run ->
                    launch { run.play() }
                }
            }
        }
    }
    return remember(enter, weights, runs) { BlockMotion(enter, weights, runs) }
}

@Composable
internal fun rememberEnterProgress(enter: SkinEnter?, preview: Boolean): () -> Float {
    if (enter == null || preview) return remember { { 1f } }
    val progress = remember(enter) { Animatable(0f) }
    val songKey = if (enter.eachSong) MusicPlayerState.currentTrack?.id else null
    LaunchedEffect(enter, songKey) {
        progress.snapTo(0f)
        if (enter.delayMs > 0) delay(enter.delayMs.toLong())
        progress.animateTo(1f, tween(enter.durationMs, easing = FastOutSlowInEasing))
    }
    return remember(progress) { { progress.value } }
}

internal fun Modifier.skinMotion(
    block: SkinBlock.Styled,
    motion: BlockMotion,
    context: SkinContext,
    editor: ModuleEditorState?,
): Modifier {
    return this.graphicsLayer {
        val p = motion.pose
        p.reset(
            baseX = block.x.toPx(),
            baseY = block.y.toPx(),
            baseScale = block.scale,
            baseRotate = block.rotate,
            baseOpacity = block.opacity,
            baseBlur = block.blur,
        )
        transformOrigin = TransformOrigin(block.originX, block.originY)

        if (!context.preview) {
            block.motions.forEach { m -> applyPresetMotion(p, m, context.pulse, density) }
            block.timelines.forEach { tl ->
                val rawT = when (tl.clock) {
                    SkinClock.Time -> tl.position((if (tl.always) context.pulse.wall else context.pulse.time) * 1000f)
                    SkinClock.Progress -> (context.position.positionMs().toFloat() / context.duration.coerceAtLeast(1L)).coerceIn(0f, 1f)
                    SkinClock.Level -> context.pulse.level
                    SkinClock.Bass -> context.pulse.bass
                    SkinClock.Mid -> context.pulse.mid
                    SkinClock.Treble -> context.pulse.treble
                    SkinClock.Line -> context.lyricClock.lineProgress()
                    SkinClock.Word -> context.lyricClock.wordProgress()
                }
                p.applyTimeline(tl, rawT)
            }
            motion.runs.forEach { run ->
                if (run.elapsed.isRunning || (run.elapsed.value >= 0.01f && run.elapsed.value < run.totalMs.toFloat())) {
                    p.applyTimeline(run.trigger.timeline, run.trigger.timeline.position(run.elapsed.value))
                }
            }
        }
        block.states.forEachIndexed { idx, state ->
            val w = motion.weights.getOrNull(idx)?.value ?: 0f
            state.values.forEach { (prop, value) -> p.applyBlend(prop, value, w) }
        }
        val ent = block.enter
        if (ent != null) {
            val e = motion.enter()
            if (e < 1f) {
                when (ent.kind) {
                    EnterKind.Fade -> p.opacity *= e
                    EnterKind.Rise -> { p.opacity *= e; p.y += (1f - e) * 28.dp.toPx() }
                    EnterKind.Drop -> { p.opacity *= e; p.y -= (1f - e) * 28.dp.toPx() }
                    EnterKind.Zoom -> { p.opacity *= e; val s = 0.72f + 0.28f * e; p.scaleX *= s; p.scaleY *= s }
                    EnterKind.SlideStart -> { p.opacity *= e; p.x -= (1f - e) * 36.dp.toPx() }
                    EnterKind.SlideEnd -> { p.opacity *= e; p.x += (1f - e) * 36.dp.toPx() }
                    EnterKind.Keyframes -> ent.frames?.tracks?.forEach { tr -> p.applyProp(tr.prop, tr.valueAt(e, LinearEasing)) }
                }
            }
        }
        translationX = p.x
        translationY = p.y
        scaleX = p.scaleX
        scaleY = p.scaleY
        rotationZ = p.rotate
        rotationX = p.rotateX
        rotationY = p.rotateY
        alpha = p.opacity.coerceIn(0f, 1f)
        if (p.blur > 0.5f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val bPx = p.blur.dp.toPx()
            renderEffect = android.graphics.RenderEffect.createBlurEffect(bPx, bPx, android.graphics.Shader.TileMode.CLAMP).asComposeRenderEffect()
        }
    }
}

internal fun Modifier.skinLayerMotion(motion: SkinMotion?, opacity: Float, pulse: SkinPulse): Modifier =
    graphicsLayer {
        alpha = opacity.coerceIn(0f, 1f)
        if (motion != null) {
            val p = PoseSum().apply { reset(0f, 0f, 1f, 0f, opacity, 0f) }
            applyPresetMotion(p, motion, pulse, density)
            translationX = p.x
            translationY = p.y
            scaleX = p.scaleX
            scaleY = p.scaleY
            rotationZ = p.rotate
        }
    }

private fun applyPresetMotion(p: PoseSum, m: SkinMotion, pulse: SkinPulse, density: Float) {
    val t = pulse.time * m.speed
    val a = m.amount
    when (m.kind) {
        MotionKind.Float -> p.y += sin(t * 1.4f) * 8f * density * a
        MotionKind.Sway -> p.rotate += sin(t * 1.2f) * 4f * a
        MotionKind.Breathe -> {
            val s = 1f + sin(t * 1.6f) * 0.045f * a
            p.scaleX *= s; p.scaleY *= s
        }
        MotionKind.Pulse -> {
            val s = 1f + pulse.level * 0.14f * a
            p.scaleX *= s; p.scaleY *= s
        }
        MotionKind.Spin -> p.rotate += (t * 45f * a) % 360f
        MotionKind.Beat -> {
            val s = 1f + pulse.bass * 0.18f * a
            p.scaleX *= s; p.scaleY *= s
        }
        MotionKind.Drift -> {
            p.x += sin(t * 0.6f) * 14f * density * a
            p.y += cos(t * 0.45f) * 10f * density * a
            val s = 1.06f
            p.scaleX *= s; p.scaleY *= s
        }
        MotionKind.Zoom -> {
            val s = 1.08f + sin(t * 0.5f) * 0.08f * a
            p.scaleX *= s; p.scaleY *= s
        }
        MotionKind.Shake -> {
            val k = pulse.bass * 5f * density * a
            p.x += sin(t * 28f) * k
            p.y += cos(t * 23f) * k
        }
    }
}
