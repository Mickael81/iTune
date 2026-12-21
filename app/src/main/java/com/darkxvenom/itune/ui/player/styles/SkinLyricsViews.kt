// Flowing lyrics view and per-line/per-word animated AGSL shader lyrics view.

package com.darkxvenom.itune.ui.player.styles

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawText
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.darkxvenom.itune.modules.skin.ActiveSkin
import com.darkxvenom.itune.modules.skin.PoseProp
import com.darkxvenom.itune.modules.skin.SkinAlign
import com.darkxvenom.itune.modules.skin.SkinBlock
import com.darkxvenom.itune.modules.skin.SkinLyricStyle
import com.darkxvenom.itune.modules.skin.SkinProgram
import com.darkxvenom.itune.modules.skin.SkinShaderSource
import com.darkxvenom.itune.modules.skin.SkinTimeline
import com.darkxvenom.itune.ui.artist.components.LocalReduceDynamicBlur
import com.darkxvenom.itune.ui.components.agslRenderEffect
import com.darkxvenom.itune.ui.components.asAgslPaintShader
import com.darkxvenom.itune.ui.components.setAgslColorUniform
import com.darkxvenom.itune.ui.components.setAgslUniform
import com.darkxvenom.itune.ui.player.AirBeatsLyricsEntry
import com.darkxvenom.itune.ui.theme.LookTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min

@Composable
internal fun SkinFlowLyrics(
    block: SkinBlock.Lyrics,
    lines: List<AirBeatsLyricsEntry>,
    context: SkinContext,
    onSeek: ((Long) -> Unit)?,
    modifier: Modifier,
) {
    val activeColor = block.active?.let(context::color) ?: context.color(block.color)
    val baseColor = context.color(block.color)
    FlowLyricsView(
        lines = lines,
        position = context.lyricsPosition,
        clock = context.lyricClock,
        height = block.height,
        fontSize = block.size,
        color = baseColor,
        activeColor = activeColor,
        prefix = block.prefix,
        align = block.align ?: context.layout.align,
        blur = block.blur,
        pastBlur = block.pastBlur,
        nextBlur = block.nextBlur,
        edgeFade = block.edgeFade,
        gap = block.gap,
        weight = block.weight,
        activeScale = block.activeScale,
        pastOpacity = block.pastOpacity,
        nextOpacity = block.nextOpacity,
        linesAbove = block.linesAbove,
        sweep = block.sweep,
        translation = block.translation,
        preview = context.preview,
        timestamps = block.timestamps || block.terminal || LookTheme.terminalLyrics,
        cursor = block.cursor || block.terminal || LookTheme.terminalLyrics,
        activeFill = block.activeFill?.let(context::color),
        activeInk = block.activeInk?.let(context::color),
        onSeek = onSeek,
        modifier = modifier,
    )
}

@Composable
internal fun FlowLyricsView(
    lines: List<AirBeatsLyricsEntry>,
    position: LivePosition,
    clock: LyricClock,
    height: Dp,
    fontSize: TextUnit,
    color: Color,
    activeColor: Color,
    prefix: String = "",
    align: SkinAlign = SkinAlign.Start,
    blur: Float = 0f,
    pastBlur: Float? = null,
    nextBlur: Float? = null,
    edgeFade: Boolean = true,
    gap: Dp = 6.dp,
    weight: FontWeight? = null,
    activeScale: Float = 1.06f,
    pastOpacity: Float = 0.35f,
    nextOpacity: Float = 0.6f,
    linesAbove: Int = 1,
    sweep: Boolean = false,
    translation: Boolean = false,
    preview: Boolean = false,
    timestamps: Boolean = false,
    cursor: Boolean = false,
    activeFill: Color? = null,
    activeInk: Color? = null,
    onSeek: ((Long) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val current by remember(lines, position) {
        derivedStateOf { findActiveStyleLyricIndex(lines, position.positionMs()) }
    }
    val cursorOnState = remember { mutableStateOf(true) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val obscured = LocalAppContentObscured.current
    LaunchedEffect(cursor, preview, lifecycle) {
        if (!cursor || preview) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(520L)
                if (!obscured) cursorOnState.value = !cursorOnState.value
            }
        }
    }
    val state = rememberLazyListState()
    LaunchedEffect(current, lines, linesAbove) {
        val target = (current - linesAbove).coerceIn(0, (lines.size - 1).coerceAtLeast(0))
        if (state.firstVisibleItemIndex == target && state.firstVisibleItemScrollOffset == 0) return@LaunchedEffect
        if (preview) state.scrollToItem(target) else state.animateScrollToItem(target)
    }
    val allowBlur = !LocalReduceDynamicBlur.current && !LookTheme.noBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val blank = remember(prefix) { " ".repeat(prefix.length) }
    val origin = when (align) {
        SkinAlign.Start -> TransformOrigin(0f, 0.5f)
        SkinAlign.Center -> TransformOrigin(0.5f, 0.5f)
        SkinAlign.End -> TransformOrigin(1f, 0.5f)
    }
    val fadeModifier = if (!edgeFade) Modifier else Modifier
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            drawRect(brush = FlowEdgeFadeBrush, blendMode = BlendMode.DstIn)
        }
    LazyColumn(
        state = state,
        userScrollEnabled = onSeek != null,
        contentPadding = PaddingValues(vertical = if (edgeFade) 8.dp else 0.dp),
        verticalArrangement = Arrangement.spacedBy(gap),
        modifier = modifier.fillMaxWidth().height(height).then(fadeModifier),
    ) {
        itemsIndexed(lines, key = { index, _ -> index }, contentType = { _, _ -> 0 }) { index, line ->
            val sung = index == current
            val isPast = index < current
            val blurDp = if (sung || !allowBlur) 0f else if (isPast) (pastBlur ?: blur) else (nextBlur ?: blur)
            val targetAlpha = if (sung) 1f else if (isPast) pastOpacity else nextOpacity
            val targetScale = if (sung) activeScale else 1f
            val scale by animateFloatAsState(
                targetValue = targetScale,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 360f),
                label = "flowScale",
            )
            val alphaAnim by animateFloatAsState(
                targetValue = targetAlpha,
                animationSpec = spring(dampingRatio = 0.9f, stiffness = 300f),
                label = "flowAlpha",
            )
            val stamp = if (timestamps) "[${makeStyleTimeString(line.time)}] " else ""
            val text = (if (sung) prefix else blank) + stamp + line.text.ifBlank { Instrumental }
            val layoutHolder = remember(text) { FlowLayoutHolder() }
            val wordRanges = remember(line, prefix, stamp) { if (sweep) flowWordRanges(line, prefix.length + stamp.length) else emptyList() }
            val rowFill = if (sung && activeFill != null) activeFill else Color.Transparent
            val resolvedColor = when {
                sung && activeInk != null -> activeInk
                sung && !sweep -> activeColor
                else -> color
            }
            val drawCursor = cursor && sung
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = alphaAnim
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = origin
                    }
                    .then(if (blurDp > 0.5f) Modifier.blur(blurDp.dp) else Modifier)
                    .then(if (rowFill != Color.Transparent) Modifier.clip(RoundedCornerShape(6.dp)).background(rowFill).padding(horizontal = 6.dp, vertical = 2.dp) else Modifier)
                    .then(if (onSeek != null) Modifier.clickable { onSeek(line.time) } else Modifier),
            ) {
                Text(
                    text = text,
                    color = resolvedColor,
                    fontSize = fontSize,
                    fontWeight = if (sung) (weight ?: FontWeight.Bold) else (weight ?: FontWeight.SemiBold),
                    textAlign = align.textAlign,
                    onTextLayout = { layoutHolder.result = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if ((sweep && sung && !preview) || drawCursor) {
                                Modifier.drawWithContent {
                                    drawContent()
                                    val result = layoutHolder.result ?: return@drawWithContent
                                    if (sweep && sung && !preview) {
                                        val chars = flowSungChars(line, wordRanges, clock, prefix.length, text.length)
                                        drawFlowSweep(result, chars, activeColor)
                                    }
                                    if (drawCursor && (preview || cursorOnState.value) && text.isNotEmpty()) {
                                        val box = result.getBoundingBox(text.lastIndex)
                                        val cursorW = (box.height * 0.48f).coerceAtLeast(4f)
                                        val gapPx = (box.height * 0.22f).coerceAtLeast(2f)
                                        val left = (box.right + gapPx).coerceAtMost((size.width - cursorW).coerceAtLeast(0f))
                                        drawRect(
                                            color = resolvedColor,
                                            topLeft = Offset(left, box.top + box.height * 0.1f),
                                            size = Size(cursorW, box.height * 0.8f),
                                        )
                                    }
                                }
                            } else Modifier,
                        ),
                )
                if (translation && sung) {
                    val sub = line.translatedText?.takeIf { it.isNotBlank() }
                    if (sub != null) {
                        Text(
                            text = sub,
                            color = activeColor.copy(alpha = 0.72f),
                            fontSize = (fontSize.value * 0.78f).coerceAtLeast(10f).sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = align.textAlign,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SkinCustomLyrics(
    lines: List<AirBeatsLyricsEntry>,
    style: SkinLyricStyle,
    factor: Float,
    context: SkinContext,
    modifier: Modifier,
) {
    val fill = style.fill?.let { lyricProgram(context, it) }
    val effect = style.effect?.let { lyricProgram(context, it) }
    val textStyle = rememberLyricText(style, factor, fill)
    val clock = context.lyricClock
    val current = clock.line()

    val focus = remember { Animatable(current.coerceAtLeast(0).toFloat()) }
    LaunchedEffect(current) {
        if (current < 0) return@LaunchedEffect
        val target = current.toFloat()
        if (style.scroll != null) {
            val spec = style.scroll.let { tr ->
                if (tr.spring) spring<Float>(dampingRatio = 0.78f, stiffness = 240f)
                else androidx.compose.animation.core.tween<Float>(tr.durationMs, easing = tr.easing)
            }
            if (context.preview || abs(target - focus.value) > 4f) {
                focus.snapTo(target)
            } else {
                focus.animateTo(target, spec)
            }
        } else {
            if (context.preview || abs(target - focus.value) > 4f) {
                focus.snapTo(target)
            } else {
                focus.animateTo(target, spring(dampingRatio = 0.78f, stiffness = 240f))
            }
        }
    }
    val enteredAt = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(current, style.enter) {
        if (style.enter == null || current < 0 || context.preview) return@LaunchedEffect
        val clockPulse = context.pulse
        val start = clockPulse.time
        enteredAt.floatValue = 0f
        val end = style.enter.delayMs + style.enter.durationMs + 40
        while (enteredAt.floatValue < end) {
            clockPulse.frame
            enteredAt.floatValue = (clockPulse.time - start) * 1000f
        }
    }

    val focusAt: () -> Float = rememberUpdatedState(focus.value).let { s -> { s.value } }
    val enteredProvider: () -> Float = { enteredAt.floatValue }
    val base = context.color(style.color)
    val sung = context.color(style.sung)
    val align = style.align ?: context.layout.align

    val bent = if (effect != null && style.effect != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Modifier.lyricEffect(effect, style.effect, context)
    } else Modifier
    BoxWithConstraints(modifier.then(bent)) {
        val top = maxHeight * style.anchor
        val state = rememberLazyListState(initialFirstVisibleItemIndex = current.coerceIn(0, (lines.size - 1).coerceAtLeast(0)))
        LaunchedEffect(current, lines) {
            val target = current.coerceIn(0, (lines.size - 1).coerceAtLeast(0))
            if (context.preview) state.scrollToItem(target) else state.animateScrollToItem(target)
        }
        LazyColumn(
            state = state,
            userScrollEnabled = false,
            contentPadding = PaddingValues(top = top, bottom = (maxHeight - top).coerceAtLeast(0.dp)),
            verticalArrangement = Arrangement.spacedBy(style.gap * factor),
            modifier = Modifier.fillMaxWidth(),
        ) {
            itemsIndexed(lines, key = { index, _ -> index }, contentType = { _, _ -> 0 }) { index, line ->
                LyricRow(index, line, style, clock, focusAt, enteredProvider, textStyle, base, sung, align, fill, context)
            }
        }
    }
}

@Composable
private fun LyricRow(
    index: Int,
    line: AirBeatsLyricsEntry,
    style: SkinLyricStyle,
    clock: LyricClock,
    focus: () -> Float,
    entered: () -> Float,
    textStyle: TextStyle,
    base: Color,
    sung: Color,
    align: SkinAlign,
    fill: SkinProgram?,
    context: SkinContext,
) {
    val place by remember(clock, index) { derivedStateOf { (index - clock.line()).coerceIn(-1, 1) } }
    val layout = remember { LayoutHolder() }
    val words = remember(line) { wordRanges(line) }
    val pose = remember { PoseSum() }
    val wordPose = remember { PoseSum() }
    val cutout = remember { Path() }
    val origin = when (align) {
        SkinAlign.Start -> TransformOrigin(0f, 0.5f)
        SkinAlign.Center -> TransformOrigin(0.5f, 0.5f)
        SkinAlign.End -> TransformOrigin(1f, 0.5f)
    }
    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                poseFor(pose, index - focus(), style)
                val enter = style.enter
                if (enter != null && place == 0) {
                    val elapsed = entered()
                    if (elapsed < enter.delayMs + enter.durationMs) {
                        for (track in enter.frames.tracks) pose.add(track.prop, track.valueAt(enter.position(elapsed), FastOutSlowInEasing), 1f)
                    }
                }
                translationX = pose.x.dp.toPx()
                translationY = pose.y.dp.toPx()
                scaleX = pose.scaleX
                scaleY = pose.scaleY
                rotationZ = pose.rotate
                rotationX = pose.rotateX
                rotationY = pose.rotateY
                if (pose.rotateX != 0f || pose.rotateY != 0f) cameraDistance = 14f * density
                alpha = pose.alpha.coerceIn(0f, 1f)
                transformOrigin = origin
                renderEffect = if (alpha > 0.01f) blockBlur(pose.blur.dp.toPx()) else null
            },
    ) {
        Text(
            text = line.text,
            style = textStyle,
            color = if (fill != null) Color.Unspecified else if (place < 0 || (place == 0 && !style.sweep)) sung else base,
            maxLines = style.lines,
            overflow = TextOverflow.Ellipsis,
            textAlign = align.textAlign,
            onTextLayout = { layout.result = it },
            modifier = Modifier
                .fillMaxWidth()
                .drawWithContent {
                    if (fill != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        setRowUniforms(fill, style.fill, context, index - focus(), if (place < 0) 1f else if (place > 0) 0f else clock.lineProgress())
                    }
                    val pop = style.wordEnter
                    val measured = layout.result
                    if (pop != null && fill == null && place == 0 && measured != null) {
                        val now = context.lyricsPosition.positionMs()
                        if (cutWords(cutout, measured, line, words, now, pop)) {
                            clipPath(cutout, ClipOp.Difference) {
                                this@drawWithContent.drawContent()
                                if (style.sweep) sweep(measured, sungChars(line, words, clock), sung)
                            }
                            popWords(measured, line, words, now, pop, wordPose, sung)
                            return@drawWithContent
                        }
                    }
                    drawContent()
                    if (fill != null || !style.sweep || place != 0) return@drawWithContent
                    val result = measured ?: return@drawWithContent
                    sweep(result, sungChars(line, words, clock), sung)
                },
        )
        if (style.translation) {
            line.translatedText?.takeIf { it.isNotBlank() }?.let { translation ->
                Text(
                    text = translation,
                    style = TextStyle(
                        fontFamily = textStyle.fontFamily,
                        fontWeight = textStyle.fontWeight,
                        fontSize = textStyle.fontSize * 0.6f,
                        lineHeight = textStyle.lineHeight * 0.6f,
                    ),
                    color = base.copy(alpha = base.alpha * 0.8f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.sweep(result: TextLayoutResult, chars: Float, sung: Color) {
    if (chars <= 0f) return
    for (l in 0 until result.lineCount) {
        val start = result.getLineStart(l)
        val end = result.getLineEnd(l, visibleEnd = true)
        if (chars <= start) break
        val left = result.getLineLeft(l)
        val right = result.getLineRight(l)
        val rtl = result.getParagraphDirection(start) == ResolvedTextDirection.Rtl
        val whole = floor(chars).toInt().coerceIn(0, end)
        val next = (whole + 1).coerceAtMost(end)
        val edge = if (chars >= end) {
            if (rtl) left else right
        } else {
            val a = result.getHorizontalPosition(whole, usePrimaryDirection = true)
            val b = result.getHorizontalPosition(next, usePrimaryDirection = true)
            a + (b - a) * (chars - whole)
        }
        val top = result.getLineTop(l)
        val bottom = result.getLineBottom(l)
        clipRect(left = if (rtl) edge else min(left, edge), top = top, right = if (rtl) right else edge, bottom = bottom) {
            drawText(result, color = sung)
        }
    }
}

private fun cutWords(into: Path, result: TextLayoutResult, line: AirBeatsLyricsEntry, ranges: List<IntRange>, nowMs: Long, pop: SkinTimeline): Boolean {
    into.reset()
    var any = false
    forEachPopping(line, ranges, nowMs, pop) { range, _ ->
        val rect = wordRect(result, range) ?: return@forEachPopping
        into.addRect(rect)
        any = true
    }
    return any
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.popWords(
    result: TextLayoutResult,
    line: AirBeatsLyricsEntry,
    ranges: List<IntRange>,
    nowMs: Long,
    pop: SkinTimeline,
    pose: PoseSum,
    sung: Color,
) {
    forEachPopping(line, ranges, nowMs, pop) { range, elapsed ->
        val rect = wordRect(result, range) ?: return@forEachPopping
        pose.reset()
        val at = pop.position(elapsed)
        for (track in pop.frames.tracks) pose.add(track.prop, track.valueAt(at, FastOutSlowInEasing), 1f)
        val center = rect.center
        val dx = pose.x.dp.toPx()
        val dy = pose.y.dp.toPx()
        withTransform({
            translate(dx, dy)
            rotate(pose.rotate, center)
            scale(pose.scaleX, pose.scaleY, center)
        }) {
            clipRect(rect.left, rect.top, rect.right, rect.bottom) {
                drawText(result, color = sung, alpha = pose.alpha.coerceIn(0f, 1f))
            }
        }
    }
}

private inline fun forEachPopping(line: AirBeatsLyricsEntry, ranges: List<IntRange>, nowMs: Long, pop: SkinTimeline, each: (IntRange, Float) -> Unit) {
    val timed = line.words ?: return
    val window = (pop.delayMs + pop.durationMs).toFloat()
    for (i in ranges.indices) {
        val word = timed.getOrNull(i) ?: return
        val elapsed = (nowMs - (word.startTime * 1000).toLong()).toFloat()
        if (elapsed >= 0f && elapsed < window) each(ranges[i], elapsed)
    }
}

private fun wordRect(result: TextLayoutResult, range: IntRange): Rect? {
    val length = result.layoutInput.text.length
    if (range.isEmpty() || range.first >= length) return null
    val row = result.getLineForOffset(range.first)
    var last = range.first
    while (last + 1 <= range.last && last + 1 < length && result.getLineForOffset(last + 1) == row) last++
    val a = result.getBoundingBox(range.first)
    val b = result.getBoundingBox(last)
    return Rect(minOf(a.left, b.left) - 1f, minOf(a.top, b.top) - 1f, maxOf(a.right, b.right) + 1f, maxOf(a.bottom, b.bottom) + 1f)
}

private fun sungChars(line: AirBeatsLyricsEntry, words: List<IntRange>, clock: LyricClock): Float {
    val word = clock.word()
    if (words.isEmpty() || word < 0) return line.text.length * clock.lineProgress()
    val range = words.getOrNull(word) ?: return line.text.length.toFloat()
    return range.first + (range.last + 1 - range.first) * clock.wordProgress()
}

private fun wordRanges(line: AirBeatsLyricsEntry): List<IntRange> {
    val words = line.words ?: return emptyList()
    var cursor = 0
    return words.map { word ->
        val text = word.text.trim()
        val at = if (text.isEmpty()) -1 else line.text.indexOf(text, cursor)
        val start = if (at >= 0) at else cursor
        val end = if (at >= 0) at + text.length else (cursor + text.length).coerceAtMost(line.text.length)
        cursor = end
        start until end
    }
}

private fun poseFor(pose: PoseSum, distance: Float, style: SkinLyricStyle) {
    pose.reset()
    val away = min(abs(distance), 1f)
    val side = if (distance < 0f) style.past else style.next
    for (prop in PoseProp.entries) {
        val sung = style.current[prop] ?: prop.neutral
        val there = side[prop] ?: prop.neutral
        pose.add(prop, sung + (there - sung) * away, 1f)
    }
}

@Composable
private fun rememberLyricText(style: SkinLyricStyle, factor: Float, fill: SkinProgram?): TextStyle {
    val inherited = LocalTextStyle.current
    return remember(inherited, style, factor, fill) {
        val sized = inherited.merge(TextStyle(fontSize = style.size * factor, fontWeight = style.weight, lineHeight = style.size * factor * 1.18f))
        if (fill != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) sized.merge(TextStyle(brush = ShaderBrush(fill.shader.asAgslPaintShader()))) else sized
    }
}

@Composable
private fun lyricProgram(context: SkinContext, source: SkinShaderSource): SkinProgram? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) ActiveSkin.shader(context.skin.moduleId, source.file)?.takeIf { it.isNative } else null

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun androidx.compose.ui.graphics.drawscope.DrawScope.setRowUniforms(program: SkinProgram, source: SkinShaderSource?, context: SkinContext, distance: Float, progress: Float) {
    val shader = program.shader
    val declared = program.declared
    commonUniforms(shader, declared, context, size.width, size.height, density)
    if ("lineOffset" in declared) shader.setAgslUniform("lineOffset", distance)
    if ("lineProgress" in declared) shader.setAgslUniform("lineProgress", progress)
    source?.uniforms?.forEach { (name, value) -> if (name in declared) shader.setAgslUniform(name, value) }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun Modifier.lyricEffect(program: SkinProgram, source: SkinShaderSource, context: SkinContext): Modifier = graphicsLayer {
    val shader = program.shader
    commonUniforms(shader, program.declared, context, size.width, size.height, density)
    source.uniforms.forEach { (name, value) -> if (name in program.declared) shader.setAgslUniform(name, value) }
    renderEffect = agslRenderEffect(shader, "content").asComposeRenderEffect()
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun commonUniforms(shader: Any, declared: Set<String>, context: SkinContext, width: Float, height: Float, density: Float) {
    val pulse = context.pulse
    if (declared.any { it in DynamicLyricUniforms }) pulse.frame
    if ("size" in declared) shader.setAgslUniform("size", width, height)
    if ("time" in declared) shader.setAgslUniform("time", pulse.time)
    if ("density" in declared) shader.setAgslUniform("density", density)
    if ("level" in declared) shader.setAgslUniform("level", pulse.level)
    if ("bass" in declared) shader.setAgslUniform("bass", pulse.bass)
    if ("mid" in declared) shader.setAgslUniform("mid", pulse.mid)
    if ("treble" in declared) shader.setAgslUniform("treble", pulse.treble)
    if ("progress" in declared) shader.setAgslUniform("progress", (context.position.positionMs().toFloat() / context.duration.coerceAtLeast(1L)).coerceIn(0f, 1f))
    if ("cover" in declared) shader.setAgslColorUniform("cover", context.coverColor.toArgb())
    if ("accent" in declared) shader.setAgslColorUniform("accent", context.accent.toArgb())
    if ("played" in declared) shader.setAgslColorUniform("played", context.tones.played.toArgb())
    if ("remaining" in declared) shader.setAgslColorUniform("remaining", context.tones.remaining.toArgb())
    if ("line" in declared) shader.setAgslUniform("line", context.lyricClock.line().toFloat())
    if ("lineCount" in declared) shader.setAgslUniform("lineCount", context.lyricClock.lines.size.toFloat())
    if ("lineProgress" in declared) shader.setAgslUniform("lineProgress", context.lyricClock.lineProgress())
    if ("wordProgress" in declared) shader.setAgslUniform("wordProgress", context.lyricClock.wordProgress())
    if ("singing" in declared) shader.setAgslUniform("singing", if (context.lyricClock.singing()) 1f else 0f)
}

private val FlowEdgeFadeBrush = Brush.verticalGradient(
    0f to Color.Transparent,
    0.16f to Color.Black,
    0.84f to Color.Black,
    1f to Color.Transparent,
)

private class FlowLayoutHolder {
    var result: TextLayoutResult? = null
}

private class LayoutHolder {
    var result: TextLayoutResult? = null
}

private fun flowWordRanges(line: AirBeatsLyricsEntry, prefixLen: Int): List<IntRange> {
    val words = line.words ?: return emptyList()
    var cursor = 0
    return words.map { word ->
        val text = word.text.trim()
        val at = if (text.isEmpty()) -1 else line.text.indexOf(text, cursor)
        val start = if (at >= 0) at else cursor
        val end = if (at >= 0) at + text.length else (cursor + text.length).coerceAtMost(line.text.length)
        cursor = end
        (start + prefixLen) until (end + prefixLen)
    }
}

private fun flowSungChars(line: AirBeatsLyricsEntry, words: List<IntRange>, clock: LyricClock, prefixLen: Int, totalLen: Int): Float {
    val word = clock.word()
    if (words.isEmpty() || word < 0) return prefixLen + (totalLen - prefixLen) * clock.lineProgress()
    val range = words.getOrNull(word) ?: return totalLen.toFloat()
    return range.first + (range.last + 1 - range.first) * clock.wordProgress()
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFlowSweep(result: TextLayoutResult, chars: Float, sung: Color) {
    if (chars <= 0f) return
    for (l in 0 until result.lineCount) {
        val start = result.getLineStart(l)
        val end = result.getLineEnd(l, visibleEnd = true)
        if (chars <= start) break
        val left = result.getLineLeft(l)
        val right = result.getLineRight(l)
        val rtl = result.getParagraphDirection(start) == ResolvedTextDirection.Rtl
        val whole = floor(chars).toInt().coerceIn(0, end)
        val next = (whole + 1).coerceAtMost(end)
        val edge = if (chars >= end) {
            if (rtl) left else right
        } else {
            val a = result.getHorizontalPosition(whole, usePrimaryDirection = true)
            val b = result.getHorizontalPosition(next, usePrimaryDirection = true)
            a + (b - a) * (chars - whole)
        }
        val top = result.getLineTop(l)
        val bottom = result.getLineBottom(l)
        clipRect(left = if (rtl) edge else min(left, edge), top = top, right = if (rtl) right else edge, bottom = bottom) {
            drawText(result, color = sung)
        }
    }
}

private val DynamicLyricUniforms = setOf(
    "time", "level", "bass", "mid", "treble", "progress",
    "line", "lineProgress", "wordProgress", "singing", "position",
)

private const val Instrumental = "♪"
