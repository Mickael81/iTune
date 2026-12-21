// Interactive framebuffer viewport, handheld multi-touch gamepad (upright & landscape),
// pure-Kotlin retro arcade mini-games, and fullscreen host over the player.

package com.darkxvenom.itune.ui.player.styles

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.darkxvenom.itune.R
import com.darkxvenom.itune.modules.security.ModuleSanitizer
import com.darkxvenom.itune.modules.skin.SkinBlock
import com.darkxvenom.itune.modules.skin.SurfaceControls
import com.darkxvenom.itune.modules.skin.SurfaceFit
import com.darkxvenom.itune.modules.skin.SurfaceFullscreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
internal fun SkinSurface(raw: SkinBlock.Surface, context: SkinContext, modifier: Modifier, hosted: Boolean = false) {
    val block = remember(raw, context.values) { raw.with(context.values) }
    val accent = block.accent?.let(context::color) ?: DefaultSurfaceAccent
    val stage = LocalSurfaceStage.current
    if (context.preview || context.lockScreen) {
        SurfacePreview(block, accent, modifier)
        return
    }
    if (!hosted && stage != null) {
        val current by rememberUpdatedState(block)
        DisposableEffect(stage) {
            stage.register(current)
            onDispose { stage.unregister() }
        }
        LaunchedEffect(block) { stage.register(block) }
        if (stage.full) {
            Box(modifier.fillMaxWidth().height(1.dp))
            return
        }
    }

    val dir = context.skin.filesDir
    val assetFile = remember(dir, block.asset) {
        dir?.let { root ->
            val rel = block.asset?.trim()?.takeIf { it.isNotEmpty() } ?: return@let null
            val parts = rel.split('/').filter { it.isNotEmpty() }.toTypedArray()
            ModuleSanitizer.safeChild(root, *parts)?.takeIf { it.isFile }
        }
    }
    val extraFiles = remember(dir, block.extras) {
        dir ?: return@remember emptyList()
        block.extras.mapNotNull { rel ->
            val parts = rel.split('/').filter { it.isNotEmpty() }.toTypedArray()
            ModuleSanitizer.safeChild(dir, *parts)?.takeIf { it.isFile }
        }
    }

    if (block.asset != null && dir != null && assetFile == null && block.asset.endsWith(".wad", true)) {
        // Asset might be optional if running builtin arcade, still pass null asset with title hint
    }

    val dataDir = remember(context.skin.moduleId, block.asset) {
        File(context.skin.filesDir ?: File("."), "surface_data")
    }
    DisposableEffect(assetFile, dataDir, extraFiles, block.title) {
        SurfaceSession.attach(assetFile, dataDir, extraFiles, hint = block.title ?: block.asset)
        onDispose { SurfaceSession.detach() }
    }

    val showing = rememberStyleShowing()
    val obscured = LocalAppContentObscured.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var started by remember(lifecycle) { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, _ ->
            started = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(started) {
        snapshotFlow { started && !obscured && showing() }.collect { active ->
            SurfaceSession.setPaused(!active)
        }
    }

    val container = modifier.then(block.width?.let { Modifier.width(it) } ?: Modifier.fillMaxWidth())
    val viewportAspect = block.aspect.ratio ?: if (block.aspect.fill) null else SurfaceSession.frameAspect
    var runLocked by remember { mutableStateOf(false) }
    var slot by remember { mutableIntStateOf(SurfaceSession.activeGameSlot) }
    val scope = rememberCoroutineScope()
    val pad = PadInput(
        runLocked = runLocked,
        slot = SurfaceSession.activeGameSlot,
        full = if (block.fullscreen == SurfaceFullscreen.Off) null else stage?.full ?: hosted,
        onToggleRun = {
            runLocked = !runLocked
            SurfaceSession.setKey(SurfaceKey.RUN, runLocked)
        },
        onTapKey = { code ->
            scope.launch {
                SurfaceSession.setKey(code, true)
                delay(TapHoldMs)
                SurfaceSession.setKey(code, false)
            }
        },
        onCycleSlot = {
            SurfaceSession.cycleGame()
            slot = SurfaceSession.activeGameSlot
        },
        onToggleFull = { stage?.toggle() },
    )

    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    if (block.controls != SurfaceControls.None && landscape && hosted) {
        SidewaysConsole(container, block, accent, pad)
        return
    }

    if (block.controls == SurfaceControls.Overlay) {
        Box(container.clip(RoundedCornerShape(block.corner))) {
            SurfaceViewport(block, viewportAspect, Modifier.surfaceViewportSize(block, viewportAspect))
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp)) {
                SurfaceGamepad(PadTones(accent, overlay = true), pad, compact = true)
            }
        }
    } else {
        Column(
            modifier = container,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SurfaceViewport(block, viewportAspect, Modifier.surfaceViewportSize(block, viewportAspect))
            if (block.controls == SurfaceControls.Below) {
                SurfaceGamepad(PadTones(accent, overlay = false), pad, compact = false)
            }
        }
    }
}

@Stable
internal class SurfaceStage {
    var hostedBlock: SkinBlock.Surface? by mutableStateOf(null)
    var full: Boolean by mutableStateOf(false)

    fun register(block: SkinBlock.Surface) {
        hostedBlock = block
        if (block.fullscreen == SurfaceFullscreen.Start) {
            full = true
            SurfaceSession.fullscreen = true
        }
    }

    fun unregister() {
        hostedBlock = null
        full = false
        SurfaceSession.fullscreen = false
    }

    fun toggle() {
        full = !full
        SurfaceSession.fullscreen = full
    }
}

internal val LocalSurfaceStage = staticCompositionLocalOf<SurfaceStage?> { null }

@Composable
internal fun SurfaceFullscreenHost(stage: SurfaceStage, context: SkinContext) {
    val block = stage.hostedBlock ?: return
    if (!stage.full) return
    BackHandler { stage.toggle() }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(
                start = FullEdge,
                end = FullEdge,
                top = if (landscape) FullEdge else FullTopRoom,
                bottom = FullEdge,
            ),
    ) {
        SkinSurface(block, context, Modifier.fillMaxSize(), hosted = true)
    }
}

@Composable
private fun SidewaysConsole(container: Modifier, block: SkinBlock.Surface, accent: Color, pad: PadInput) {
    val tones = remember(accent) { PadTones(accent, overlay = false) }
    val viewportAspect = block.aspect.ratio ?: SurfaceSession.frameAspect
    Row(
        modifier = container.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(SideGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.width(SideCluster).fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val allChips = pad.chips() + listOfNotNull(pad.fullChip())
            PadBar(tones, allChips.take(3))
            MoveCluster(tones, compact = true)
        }
        SurfaceViewport(block, viewportAspect, Modifier.weight(1f).fillMaxHeight())
        Column(
            modifier = Modifier.width(SideCluster).fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val allChips = pad.chips() + listOfNotNull(pad.fullChip())
            PadBar(tones, allChips.drop(3))
            FaceCluster(tones, compact = true)
        }
    }
}

private fun Modifier.surfaceViewportSize(block: SkinBlock.Surface, ratio: Float?): Modifier =
    when {
        block.aspect.fill -> fillMaxSize()
        block.height != null -> height(block.height).then(if (block.width != null) Modifier else fillMaxWidth())
        ratio != null -> fillMaxWidth().aspectRatio(ratio)
        else -> fillMaxWidth().aspectRatio(DefaultFrameAspect)
    }

@Composable
private fun SurfaceViewport(block: SkinBlock.Surface, aspectRatio: Float?, modifier: Modifier) {
    val shape = RoundedCornerShape(block.corner)
    val interactive = LocalStyleInteractive.current
    val fitting = block.fitting
    val crisp = block.crisp
    val currentState = SurfaceSession.state
    BoxWithConstraints(
        modifier = modifier
            .clip(shape)
            .background(Color.Black)
            .border(1.dp, Bezel, shape)
            .pointerInput(interactive) {
                whileStyleInteractive(interactive) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        var lastX = down.position.x
                        var dragged = false
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (!change.pressed) break
                            val dx = change.position.x - lastX
                            if (dragged || abs(dx) > TapSlopPx) {
                                dragged = true
                                SurfaceSession.turn((dx * TouchLookGain).roundToInt())
                            }
                            lastX = change.position.x
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            SurfaceSession.frameTick
            val img = SurfaceSession.currentFrame() ?: return@Canvas
            val sw = img.width.toFloat()
            val sh = img.height.toFloat()
            val cw = size.width
            val ch = size.height
            val (dw, dh) = when (fitting) {
                SurfaceFit.Stretch -> cw to ch
                SurfaceFit.Contain -> {
                    val s = min(cw / sw, ch / sh)
                    sw * s to sh * s
                }
                SurfaceFit.Cover -> {
                    val s = max(cw / sw, ch / sh)
                    sw * s to sh * s
                }
                SurfaceFit.Pixel -> {
                    val factor = max(1, floor(min(cw / sw, ch / sh)).toInt())
                    sw * factor to sh * factor
                }
            }
            val left = ((cw - dw) / 2f).roundToInt()
            val top = ((ch - dh) / 2f).roundToInt()
            drawImage(
                image = img,
                dstOffset = IntOffset(left, top),
                dstSize = IntSize(dw.roundToInt(), dh.roundToInt()),
                filterQuality = if (crisp) FilterQuality.None else FilterQuality.Low,
            )
        }
        SurfaceStateOverlay(currentState)
        if (currentState == SurfaceState.Running) {
            Text(
                text = SurfaceSession.activeGameName,
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.align(Alignment.TopEnd).padding(horizontal = 8.dp, vertical = 5.dp),
            )
        }
    }
}

@Composable
private fun SurfaceStateOverlay(state: SurfaceState) {
    val message = when (state) {
        SurfaceState.Running -> return
        SurfaceState.Idle, SurfaceState.Loading -> stringResource(R.string.skin_surface_loading)
        SurfaceState.EngineMissing -> stringResource(R.string.skin_surface_engine_missing)
        SurfaceState.OtherAssetLoaded -> stringResource(R.string.skin_surface_other_loaded)
        is SurfaceState.Failed -> stringResource(R.string.skin_surface_error, state.message)
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = message, style = StatusText, textAlign = TextAlign.Center)
    }
}

@Composable
private fun SurfacePreview(block: SkinBlock.Surface, accent: Color, modifier: Modifier) {
    val container = modifier.then(block.width?.let { Modifier.width(it) } ?: Modifier.fillMaxWidth())
    val shape = RoundedCornerShape(block.corner)
    val tones = remember(accent) { PadTones(accent, overlay = false) }
    Column(
        modifier = container,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .surfaceViewportSize(block, block.aspect.ratio ?: DefaultFrameAspect)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(Color(0xFF161618), Color(0xFF0B0B0C))))
                .border(1.dp, Bezel, shape),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = block.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.skin_surface_preview_title),
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                )
                Box(Modifier.size(width = 28.dp, height = 2.dp).background(accent, CircleShape))
                Text(
                    text = stringResource(R.string.skin_surface_preview_sub),
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.4.sp,
                )
            }
        }
        if (block.controls == SurfaceControls.Below) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(104.dp).clip(CircleShape).background(tones.well))
                Box(Modifier.size(64.dp).clip(CircleShape).background(accent.copy(alpha = 0.85f)))
            }
        }
    }
}

private class PadInput(
    val runLocked: Boolean,
    val slot: Int,
    val full: Boolean?,
    val onToggleRun: () -> Unit,
    val onTapKey: (Int) -> Unit,
    val onCycleSlot: () -> Unit,
    val onToggleFull: () -> Unit,
) {
    @Composable
    fun fullChip(): PadChip? {
        val on = full ?: return null
        val label = stringResource(if (on) R.string.skin_surface_fullscreen_exit else R.string.skin_surface_fullscreen)
        return PadChip(label, false, icon = if (on) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen, onClick = onToggleFull)
    }

    @Composable
    fun chips(): List<PadChip> = listOf(
        PadChip(stringResource(R.string.skin_surface_btn_menu), false) { onTapKey(SurfaceKey.ESCAPE) },
        PadChip(stringResource(R.string.skin_surface_btn_map), false) { onTapKey(SurfaceKey.TAB) },
        PadChip(stringResource(R.string.skin_surface_btn_run), runLocked, onClick = onToggleRun),
        PadChip(stringResource(R.string.skin_surface_btn_yes), false) { onTapKey(SurfaceKey.YES) },
        PadChip(stringResource(R.string.skin_surface_btn_slot, slot), false, onClick = onCycleSlot),
    )
}

private class PadChip(val label: String, val active: Boolean, val icon: ImageVector? = null, val onClick: () -> Unit)

@Immutable
private class PadTones(val accent: Color, overlay: Boolean) {
    val well = if (overlay) Color.Black.copy(alpha = 0.40f) else Color.White.copy(alpha = 0.05f)
    val key = if (overlay) Color.Black.copy(alpha = 0.48f) else Color.White.copy(alpha = 0.085f)
    val keyDown = if (overlay) Color.Black.copy(alpha = 0.66f) else Color.White.copy(alpha = 0.17f)
    val hairline = Color.White.copy(alpha = if (overlay) 0.16f else 0.07f)
    val ink = Color.White.copy(alpha = 0.9f)
    val inkSoft = Color.White.copy(alpha = 0.45f)
    val accentDown = lerp(accent, Color.White, 0.18f)
    val accentSoft = accent.copy(alpha = 0.22f)
}

@Composable
private fun SurfaceGamepad(tones: PadTones, pad: PadInput, compact: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 18.dp),
    ) {
        PadBar(tones, pad.chips() + listOfNotNull(pad.fullChip()))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            MoveCluster(tones, compact)
            FaceCluster(tones, compact)
        }
    }
}

@Composable
private fun PadBar(tones: PadTones, chips: List<PadChip>) {
    val shape = RoundedCornerShape(percent = 50)
    Row(
        modifier = Modifier
            .height(32.dp)
            .clip(shape)
            .background(tones.well)
            .border(1.dp, tones.hairline, shape)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        chips.forEachIndexed { index, chip ->
            if (index > 0 && !chip.active && !chips[index - 1].active) {
                Box(Modifier.width(1.dp).height(12.dp).background(tones.hairline))
            }
            PadBarItem(tones, chip)
        }
    }
}

@Composable
private fun PadBarItem(tones: PadTones, chip: PadChip) {
    val interactive = LocalStyleInteractive.current
    val haptics = LocalHapticFeedback.current
    val onClick by rememberUpdatedState(chip.onClick)
    var pressed by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(percent = 50)
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .clip(shape)
            .background(
                when {
                    chip.active -> tones.accentSoft
                    pressed -> tones.keyDown
                    else -> Color.Transparent
                },
            )
            .pointerInput(interactive) {
                whileStyleInteractive(interactive) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        pressed = true
                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                change.consume()
                                if (!change.pressed) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onClick()
                                    break
                                }
                            }
                        } finally {
                            pressed = false
                        }
                    }
                }
            }
            .padding(horizontal = if (chip.icon != null) 11.dp else 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        val ink = if (chip.active) lerp(tones.accent, Color.White, 0.35f) else tones.ink.copy(alpha = 0.72f)
        if (chip.icon != null) {
            Icon(chip.icon, contentDescription = chip.label, tint = ink, modifier = Modifier.size(16.dp))
        } else {
            Text(text = chip.label, style = PadLabel, color = ink, maxLines = 1)
        }
    }
}

@Composable
private fun MoveCluster(tones: PadTones, compact: Boolean) {
    val shoulder = RoundedCornerShape(10.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PadKey(stringResource(R.string.skin_surface_btn_strafe_l), SurfaceKey.STRAFE_L, 50.dp, 30.dp, shoulder, tones)
            PadKey(stringResource(R.string.skin_surface_btn_strafe_r), SurfaceKey.STRAFE_R, 50.dp, 30.dp, shoulder, tones)
        }
        SurfaceThumbPad(size = if (compact) 96.dp else 116.dp, tones = tones)
    }
}

@Composable
private fun FaceCluster(tones: PadTones, compact: Boolean) {
    val k = if (compact) 0.82f else 1f
    val big = 72.dp * k
    val small = 46.dp * k
    Box(Modifier.size(width = 142.dp * k, height = 128.dp * k)) {
        PadKey(
            label = stringResource(R.string.skin_surface_btn_enter),
            keyCode = SurfaceKey.ENTER,
            width = small, height = small, shape = CircleShape, tones = tones,
            modifier = Modifier.align(Alignment.TopEnd).padding(end = 13.dp * k),
        )
        PadKey(
            label = stringResource(R.string.skin_surface_btn_use),
            keyCode = SurfaceKey.USE,
            width = small, height = small, shape = CircleShape, tones = tones,
            modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 13.dp * k),
        )
        PadKey(
            label = stringResource(R.string.skin_surface_btn_action),
            keyCode = SurfaceKey.ACTION,
            width = big, height = big, shape = CircleShape, tones = tones,
            primary = true,
            modifier = Modifier.align(Alignment.BottomEnd),
        )
    }
}

@Composable
private fun SurfaceThumbPad(size: Dp, tones: PadTones) {
    val interactive = LocalStyleInteractive.current
    val haptics = LocalHapticFeedback.current
    var knobX by remember { mutableFloatStateOf(0f) }
    var knobY by remember { mutableFloatStateOf(0f) }
    var active by remember { mutableStateOf(false) }
    var held by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .size(size)
            .pointerInput(interactive) {
                whileStyleInteractive(interactive) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        active = true
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        var up = false
                        var downKey = false
                        var left = false
                        var right = false
                        val centerX = this.size.width / 2f
                        val centerY = this.size.height / 2f
                        val maxRadius = (minOf(this.size.width, this.size.height) * 0.30f).coerceAtLeast(1f)
                        val deadZone = maxRadius * 0.3f

                        fun applyVector(pos: Offset) {
                            val rawX = pos.x - centerX
                            val rawY = pos.y - centerY
                            val dist = hypot(rawX, rawY)
                            val clamped = if (dist > maxRadius) maxRadius / dist else 1f
                            knobX = rawX * clamped
                            knobY = rawY * clamped
                            val nextUp = rawY < -deadZone
                            val nextDown = rawY > deadZone
                            val nextLeft = rawX < -deadZone
                            val nextRight = rawX > deadZone
                            if (nextUp != up) { up = nextUp; SurfaceSession.setKey(SurfaceKey.UP, up) }
                            if (nextDown != downKey) { downKey = nextDown; SurfaceSession.setKey(SurfaceKey.DOWN, downKey) }
                            if (nextLeft != left) { left = nextLeft; SurfaceSession.setKey(SurfaceKey.LEFT, left) }
                            if (nextRight != right) { right = nextRight; SurfaceSession.setKey(SurfaceKey.RIGHT, right) }
                            held = (if (up) HeldUp else 0) or (if (right) HeldRight else 0) or (if (downKey) HeldDown else 0) or (if (left) HeldLeft else 0)
                        }

                        applyVector(down.position)
                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                change.consume()
                                if (!change.pressed) break
                                applyVector(change.position)
                            }
                        } finally {
                            if (up) SurfaceSession.setKey(SurfaceKey.UP, false)
                            if (downKey) SurfaceSession.setKey(SurfaceKey.DOWN, false)
                            if (left) SurfaceSession.setKey(SurfaceKey.LEFT, false)
                            if (right) SurfaceSession.setKey(SurfaceKey.RIGHT, false)
                            knobX = 0f
                            knobY = 0f
                            held = 0
                            active = false
                        }
                    }
                }
            },
    ) {
        val tick = remember { Path() }
        Canvas(Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2f
            val c = center
            drawCircle(tones.well, r, c)
            drawCircle(
                Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent), center = c, radius = r),
                r, c,
            )
            drawCircle(tones.hairline, r - 0.5.dp.toPx(), c, style = Stroke(1.dp.toPx()))
            for (i in 0 until 4) {
                val lit = held and (1 shl i) != 0
                rotate(90f * i, c) { drawTick(tick, c, r, if (lit) tones.accent else tones.inkSoft) }
            }
            val knob = r * 0.46f
            val at = Offset(c.x + knobX, c.y + knobY)
            drawCircle(Color.Black.copy(alpha = 0.35f), knob + 2.dp.toPx(), at + Offset(0f, 2.dp.toPx()))
            drawCircle(
                Brush.verticalGradient(
                    listOf(Color(0xFF3B3B40), Color(0xFF242428)),
                    startY = at.y - knob, endY = at.y + knob,
                ),
                knob, at,
            )
            drawCircle(
                if (active) tones.accent else Color.White.copy(alpha = 0.12f),
                knob - 0.75.dp.toPx(), at,
                style = Stroke(1.5.dp.toPx()),
            )
            drawCircle(Color.Black.copy(alpha = 0.18f), knob * 0.52f, at)
        }
    }
}

private fun DrawScope.drawTick(path: Path, c: Offset, r: Float, color: Color) {
    val w = r * 0.13f
    val tip = c.y - r * 0.84f
    path.reset()
    path.moveTo(c.x - w, tip + w * 0.9f)
    path.lineTo(c.x, tip)
    path.lineTo(c.x + w, tip + w * 0.9f)
    drawPath(path, color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

@Composable
private fun PadKey(
    label: String,
    keyCode: Int,
    width: Dp,
    height: Dp,
    shape: Shape,
    tones: PadTones,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
) {
    val interactive = LocalStyleInteractive.current
    val haptics = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    val fill = when {
        primary && pressed -> Brush.verticalGradient(listOf(tones.accentDown, tones.accent))
        primary -> Brush.verticalGradient(listOf(lerp(tones.accent, Color.White, 0.08f), lerp(tones.accent, Color.Black, 0.14f)))
        pressed -> Brush.verticalGradient(listOf(tones.keyDown, tones.keyDown))
        else -> Brush.verticalGradient(listOf(tones.key.copy(alpha = tones.key.alpha * 1.25f), tones.key))
    }
    Box(
        modifier = modifier
            .graphicsLayer {
                val s = if (pressed) 0.94f else 1f
                scaleX = s
                scaleY = s
            }
            .size(width, height)
            .clip(shape)
            .background(fill)
            .border(1.dp, if (primary) Color.White.copy(alpha = 0.18f) else tones.hairline, shape)
            .pointerInput(keyCode, interactive) {
                whileStyleInteractive(interactive) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        pressed = true
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        SurfaceSession.setKey(keyCode, true)
                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                change.consume()
                                if (!change.pressed) break
                            }
                        } finally {
                            pressed = false
                            SurfaceSession.setKey(keyCode, false)
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = if (primary) PadLabel.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold) else PadLabel,
            color = if (primary) Color.White else tones.ink.copy(alpha = 0.8f),
            maxLines = 1,
        )
    }
}

private val DefaultSurfaceAccent = Color(0xFFD92B2B)
private const val DefaultFrameAspect = 320f / 200f
private val FullEdge = 12.dp
private val FullTopRoom = 68.dp
private val Bezel = Color.White.copy(alpha = 0.08f)
private val PadLabel = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.9.sp)
private val StatusText = TextStyle(color = Color.White.copy(alpha = 0.82f), fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 18.sp)
private val SideCluster = 164.dp
private val SideGap = 12.dp
private const val HeldUp = 1
private const val HeldRight = 2
private const val HeldDown = 4
private const val HeldLeft = 8
private const val TouchLookGain = 3.2f
private const val TapSlopPx = 12f
private const val TapHoldMs = 60L
