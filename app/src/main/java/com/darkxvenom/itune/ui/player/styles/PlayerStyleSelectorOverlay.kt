package com.darkxvenom.itune.ui.player.styles

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.SparseArray
import androidx.activity.compose.BackHandler
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import com.darkxvenom.itune.modules.ModuleManager
import com.darkxvenom.itune.modules.skin.ActiveSkin
import com.darkxvenom.itune.ui.settings.AppleGlassSwitch
import com.darkxvenom.itune.ui.settings.modules.ModuleOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.darkxvenom.itune.R
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.highQualityThumbnail
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.ui.artist.theme.rememberArtworkPalette
import com.darkxvenom.itune.ui.player.SFProDisplay
import com.darkxvenom.itune.ui.player.flagship.FlagshipSelectorPreviewCard
import com.darkxvenom.itune.ui.player.studio.FlagshipStudioMenuAction
import com.darkxvenom.itune.ui.player.studio.SeekBarStyle
import com.darkxvenom.itune.ui.player.studio.SeekBarTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

// ---- Catalog & Geometry Constants --------------------------------------------------------

private const val CardScale = 0.72f
private const val CardCenterY = 0.465f
private const val LandscapeCardScale = 0.54f
private const val LandscapeCardCenterY = 0.485f
private fun cardScaleFor(w: Float, h: Float): Float = if (w > h) LandscapeCardScale else CardScale
private fun cardCenterYFor(w: Float, h: Float): Float = if (w > h) LandscapeCardCenterY else CardCenterY

private val CardCorner = 34.dp
private val CardGap = 18.dp
private const val HoldRampMs = 110L
private val StudioSpring: AnimationSpec<Float> = spring(dampingRatio = 0.88f, stiffness = 210f)

@Immutable
data class StyleCatalogItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val column: Int,
    val row: Int,
    val customizable: Boolean = true,
    @param:StringRes val titleRes: Int? = null,
    @param:StringRes val subtitleRes: Int? = null,
)

@Composable
private fun StyleCatalogItem.displayTitle(): String = titleRes?.let { stringResource(it) } ?: title

@Composable
private fun StyleCatalogItem.displaySubtitle(): String = subtitleRes?.let { stringResource(it) } ?: subtitle

private val BuiltinStyleColumns: List<List<StyleCatalogItem>> = listOf(
    listOf(
        StyleCatalogItem(SettingsStore.PLAYER_STYLE_PRIMARY, "Current", "iTune Original Player", 0, 0, customizable = true, R.string.player_style_current, R.string.player_style_current_sub),
        StyleCatalogItem(SettingsStore.PLAYER_STYLE_SECONDARY, "Secondary", "Album-Led Layout", 0, 1, customizable = true, R.string.player_style_secondary, R.string.player_style_secondary_sub),
    ),
    listOf(
        StyleCatalogItem(SettingsStore.PLAYER_STYLE_FLAGSHIP, "Flagship", "Ambient Frost & Own Lyrics/Queue", 1, 0, customizable = true, R.string.player_style_flagship, R.string.player_style_flagship_sub),
    ),
    listOf(
        StyleCatalogItem(SettingsStore.PLAYER_STYLE_TURNTABLE, "Turntable", "Vinyl Platter & Tonearm", 2, 0, customizable = true, R.string.player_style_turntable, R.string.player_style_turntable_sub),
    ),
    listOf(
        StyleCatalogItem(SettingsStore.PLAYER_STYLE_VIDEO, "Video", "Full-Screen Canvas & Lyrics Pane", 3, 0, customizable = true, R.string.player_style_video, R.string.player_style_video_sub),
    ),
    listOf(
        StyleCatalogItem(SettingsStore.PLAYER_STYLE_IPOD, "iPod", "Classic Click Wheel", 4, 0, customizable = true, R.string.player_style_ipod, R.string.player_style_ipod_sub),
    ),
    listOf(
        StyleCatalogItem(SettingsStore.PLAYER_STYLE_STANDBY, "Standby", "Split Clocks & Live Lyrics", 5, 0, customizable = true, R.string.player_style_standby, R.string.player_style_standby_sub),
        StyleCatalogItem(SettingsStore.PLAYER_STYLE_STANDBY_CLOCK, "Big Clock", "Full-Screen StandBy Clocks", 5, 1, customizable = true, R.string.player_style_big_clock, R.string.player_style_big_clock_sub),
    ),
    listOf(
        StyleCatalogItem(SettingsStore.PLAYER_STYLE_POSTER, "Poster", "Editorial Circle & Stage", 6, 0, customizable = true, R.string.player_style_poster, R.string.player_style_poster_sub),
    ),
    listOf(
        StyleCatalogItem(SettingsStore.PLAYER_STYLE_TIMELINE, "Timeline", "Playhead Split Screen", 7, 0, customizable = true, R.string.player_style_timeline, R.string.player_style_timeline_sub),
        StyleCatalogItem(SettingsStore.PLAYER_STYLE_LYRICS_STAGE, "Lyrics Stage", "Oversized Live Lyrics", 7, 1, customizable = true, R.string.player_style_lyrics_stage, R.string.player_style_lyrics_stage_sub),
    ),
)

private fun buildStyleColumns(): List<List<StyleCatalogItem>> {
    val entriesById = ModuleManager.entries.value.associateBy { it.id }
    val moduleGroups = ActiveSkin.styles.groupBy { "${it.skin.moduleId}/${it.player.id}" }.values.toList()
    val rawColumns = buildList {
        add(BuiltinStyleColumns[0])
        moduleGroups.forEach { group ->
            add(
                group.mapIndexed { rowIdx, modStyle ->
                    val entry = entriesById[modStyle.skin.moduleId]
                    val hasOptions = modStyle.player.customise != null || (entry?.fields?.isNotEmpty() == true)
                    StyleCatalogItem(
                        id = "module:${modStyle.key}",
                        title = modStyle.label,
                        subtitle = modStyle.skin.moduleName,
                        column = 0,
                        row = rowIdx,
                        customizable = hasOptions,
                    )
                },
            )
        }
        BuiltinStyleColumns.drop(1).forEach(::add)
    }
    return rawColumns.mapIndexed { colIdx, rows ->
        rows.mapIndexed { rowIdx, item -> item.copy(column = colIdx, row = rowIdx) }
    }
}

private fun flatCatalog(columns: List<List<StyleCatalogItem>> = buildStyleColumns()): List<StyleCatalogItem> =
    columns.flatten()

private fun findCatalogItem(styleId: String, columns: List<List<StyleCatalogItem>> = buildStyleColumns()): StyleCatalogItem {
    val flat = flatCatalog(columns)
    if (styleId.equals(SettingsStore.PLAYER_STYLE_MODULE, ignoreCase = true)) {
        val activeKey = ActiveSkin.style?.key
        if (activeKey != null) {
            flat.firstOrNull { it.id == "module:$activeKey" }?.let { return it }
        }
        flat.firstOrNull { it.id.startsWith("module:") }?.let { return it }
    }
    return flat.firstOrNull { it.id.equals(styleId, ignoreCase = true) }
        ?: flat.firstOrNull { styleId.startsWith("module:") && it.id.startsWith("module:") && it.id.removePrefix("module:").startsWith(styleId.removePrefix("module:")) }
        ?: flat.first()
}

// ---- Studio Motion State -----------------------------------------------------------------

@Stable
class StudioMotion(private val scope: CoroutineScope, initial: Float = 0f) {
    private val state = mutableFloatStateOf(initial)
    private var job: Job? = null

    var value: Float
        get() = state.floatValue
        set(v) {
            job?.cancel()
            job = null
            state.floatValue = v
        }

    val settling: Boolean get() = job?.isActive == true

    fun stop() {
        job?.cancel()
        job = null
    }

    fun animateTo(
        target: Float,
        velocity: Float = 0f,
        spec: AnimationSpec<Float> = StudioSpring,
        onEnd: (() -> Unit)? = null,
    ) {
        job?.cancel()
        val from = state.floatValue
        if (abs(from - target) < 0.0005f && abs(velocity) < 0.01f) {
            state.floatValue = target
            onEnd?.invoke()
            return
        }
        job = scope.launch {
            animate(from, target, velocity, spec) { v, _ -> state.floatValue = v }
            onEnd?.invoke()
        }
    }
}

@Stable
class PlayerStudioController internal constructor(
    private val scope: CoroutineScope,
    initialStyle: String,
    private val onApplyStyle: (String) -> Unit,
) {
    var isOpen by mutableStateOf(false)
        private set
    val selector = StudioMotion(scope, 0f)
    val page = StudioMotion(scope, 0f)
    val handoff = StudioMotion(scope, 0f)
    private val rowMap = mutableStateMapOf<Int, StudioMotion>()

    var liveStyle by mutableStateOf(initialStyle)
    var customizeStyleId by mutableStateOf<String?>(null)

    private val columns: List<List<StyleCatalogItem>> get() = buildStyleColumns()
    val flat: List<StyleCatalogItem> get() = columns.flatten()

    val liveColumn: Int get() = findCatalogItem(liveStyle, columns).column
    val liveRow: Int get() = findCatalogItem(liveStyle, columns).row
    val columnCount: Int get() = columns.size

    fun rowCount(col: Int): Int = columns.getOrNull(col)?.size ?: 1

    fun itemAt(col: Int, row: Int): StyleCatalogItem =
        columns.getOrNull(col)?.getOrNull(row) ?: flat.first()

    fun rowMotion(col: Int): StudioMotion =
        rowMap.getOrPut(col) { StudioMotion(scope, 0f) }

    fun open() {
        val cols = columns
        val current = findCatalogItem(liveStyle, cols)
        page.value = current.column.toFloat()
        cols.indices.forEach { col ->
            rowMotion(col).value = if (col == current.column) current.row.toFloat() else 0f
        }
        customizeStyleId = null
        handoff.value = 0f
        isOpen = true
        scope.launch {
            withFrameNanos { }
            withFrameNanos { }
            selector.animateTo(1f)
        }
    }

    fun dismiss(velocity: Float = 0f) {
        if (!isOpen) return
        customizeStyleId = null
        val cur = findCatalogItem(liveStyle, columns)
        page.animateTo(cur.column.toFloat())
        rowMotion(cur.column).animateTo(cur.row.toFloat())
        selector.animateTo(0f, velocity = velocity) {
            isOpen = false
        }
    }

    fun selectAndClose(styleId: String, velocity: Float = 0f) {
        customizeStyleId = null
        val target = findCatalogItem(styleId, columns)
        val sameStyle = target.id.equals(liveStyle, ignoreCase = true)
        page.animateTo(target.column.toFloat())
        rowMotion(target.column).animateTo(target.row.toFloat())
        if (target.id.startsWith("module:", ignoreCase = true)) {
            ActiveSkin.pick(target.id.removePrefix("module:"))
        }
        if (!sameStyle) {
            liveStyle = target.id
            onApplyStyle(target.id)
            handoff.value = 1f
            scope.launch {
                withFrameNanos { }
                withFrameNanos { }
                handoff.animateTo(0f, spec = tween(220))
            }
        }
        selector.animateTo(0f, velocity = velocity) {
            isOpen = false
        }
    }
}

@Composable
fun rememberPlayerStudioController(
    activeStyle: String,
    onApplyStyle: (String) -> Unit,
): PlayerStudioController {
    val scope = rememberCoroutineScope()
    val controller = remember(scope) { PlayerStudioController(scope, activeStyle, onApplyStyle) }
    LaunchedEffect(activeStyle) {
        if (!controller.isOpen) controller.liveStyle = activeStyle
    }
    return controller
}

// ---- Sheet Scale Layer & Long-Press Detector ---------------------------------------------

private class SelectorCardGeometry(val e: Float, val w: Float, val h: Float, gapPx: Float) {
    val scale = 1f + (cardScaleFor(w, h) - 1f) * e
    val stride = w * scale + gapPx
    val centerY = h / 2f + (cardCenterYFor(w, h) * h - h / 2f) * e
    val cardW = w * scale
    val cardH = h * scale
    val strideY = h * scale + gapPx
    fun centerX(col: Int, pos: Float) = w / 2f + (col - pos) * stride
    fun centerY(row: Int, rowPos: Float) = centerY + (row - rowPos) * strideY
    fun visibleX(col: Int, pos: Float) = abs(centerX(col, pos) - w / 2f) < w / 2f + cardW / 2f
    fun visibleY(row: Int, rowPos: Float) = abs(centerY(row, rowPos) - h / 2f) < h / 2f + cardH / 2f
}

private val CornerShapeCache = SparseArray<RoundedCornerShape>()

private fun cachedSelectorCornerShape(radiusPx: Float): RoundedCornerShape {
    val k = (radiusPx.coerceAtLeast(0f) * 2f).roundToInt()
    return CornerShapeCache.get(k) ?: RoundedCornerShape(k / 2f).also { CornerShapeCache.put(k, it) }
}

private fun rowLeavingAlpha(row: Int, rowPosition: Float): Float = (1f - (rowPosition - row)).coerceIn(0f, 1f)

private fun variantFadeAlpha(col: Int, row: Int, controller: PlayerStudioController, e: Float): Float =
    if (col == controller.liveColumn && row != controller.liveRow) ((e - 0.35f) / 0.5f).coerceIn(0f, 1f) else 1f

fun Modifier.studioSheetLayer(controller: PlayerStudioController): Modifier = graphicsLayer {
    val e = controller.selector.value
    if (e <= 0.0005f) return@graphicsLayer
    val w = size.width
    val h = size.height
    val gap = CardGap.toPx()
    val g = SelectorCardGeometry(e, w, h, gap)
    val col = controller.liveColumn
    val rowPos = controller.rowMotion(col).value
    val leaving = rowLeavingAlpha(controller.liveRow, rowPos)
    alpha = leaving
    scaleX = g.scale
    scaleY = g.scale
    translationX = g.centerX(col, controller.page.value) - w / 2f
    translationY = g.centerY(controller.liveRow, rowPos) - h / 2f
    val corner = CardCorner.toPx() * e.coerceIn(0f, 1f)
    shape = cachedSelectorCornerShape(corner / g.scale.coerceAtLeast(0.01f))
    clip = true
}

fun Context.playHoldRampHaptic() {
    com.darkxvenom.itune.ui.artist.haptics.Haptics.playHoldRamp(this, HoldRampMs)
}

fun Modifier.holdAnywhereToOpenSelector(
    enabled: () -> Boolean,
    onHold: () -> Unit,
): Modifier = pointerInput(Unit) {
    val slop = viewConfiguration.touchSlop
    val timeout = viewConfiguration.longPressTimeoutMillis
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (!enabled()) return@awaitEachGesture
        val seen = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id }
        if (seen == null || seen.isConsumed) return@awaitEachGesture
        val endedEarly = withTimeoutOrNull(timeout) {
            var done = false
            while (!done) {
                val ev = awaitPointerEvent(PointerEventPass.Initial)
                val ch = ev.changes.firstOrNull { it.id == down.id }
                done = ch == null || !ch.pressed || ev.changes.size > 1 ||
                    (ch.position - down.position).getDistance() > slop || ch.isConsumed
            }
            true
        }
        if (endedEarly != null || !enabled()) return@awaitEachGesture
        onHold()
        while (true) {
            val ev = awaitPointerEvent(PointerEventPass.Initial)
            ev.changes.forEach { it.consume() }
            if (ev.changes.none { it.pressed }) break
        }
    }
}

// ---- Router & Card Previews --------------------------------------------------------------

@Composable
fun AlternatePlayerRouter(
    style: String,
    actions: StyleActions,
    modifier: Modifier = Modifier,
    previewMode: Boolean = false,
) {
    if (isModuleStyleId(style)) {
        val target = ActiveSkin.findStyle(style)
        ModulePlayerStyle(target, actions, modifier, previewMode)
        return
    }
    when (style) {
        SettingsStore.PLAYER_STYLE_FLAGSHIP -> FlagshipSelectorPreviewCard(modifier = modifier)
        SettingsStore.PLAYER_STYLE_TURNTABLE -> TurntablePlayerStyle(actions, modifier, previewMode)
        SettingsStore.PLAYER_STYLE_VIDEO -> VideoPlayerStyle(actions, modifier, previewMode)
        SettingsStore.PLAYER_STYLE_IPOD -> IpodPlayerStyle(actions, modifier, previewMode)
        SettingsStore.PLAYER_STYLE_STANDBY -> StandbyTilesStyle(actions, modifier, previewMode)
        SettingsStore.PLAYER_STYLE_STANDBY_CLOCK -> StandbyBigClockStyle(actions, modifier, previewMode)
        SettingsStore.PLAYER_STYLE_POSTER -> PosterPlayerStyle(actions, modifier, previewMode)
        SettingsStore.PLAYER_STYLE_TIMELINE -> TimelinePlayerStyle(actions, modifier, previewMode)
        SettingsStore.PLAYER_STYLE_LYRICS_STAGE -> LyricsStagePlayerStyle(actions, modifier, previewMode)
        else -> FlagshipPreviewCard(secondary = style == SettingsStore.PLAYER_STYLE_SECONDARY, modifier = modifier)
    }
}

@Composable
fun FlagshipPreviewCard(
    secondary: Boolean,
    modifier: Modifier = Modifier,
) {
    val settings by SettingsStore.state.collectAsStateWithLifecycle()
    val track = MusicPlayerState.currentTrack
    val artUrl = track?.thumbnailUrl?.highQualityThumbnail() ?: track?.thumbnailUrl
    val palette = rememberArtworkPalette(artUrl, dark = true, fallbackAccent = Color(0xFF3E4C63))
    val playing = MusicPlayerState.isPlaying
    val livePosition = rememberLivePosition(animated = true, active = true)
    val durationMs = rememberDurationMs()
    val pos = livePosition.positionMs()
    val frac = (pos.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    val isDynamic = !settings.playerType.equals("Static", ignoreCase = true)
    val accent = if (settings.playerDynamicColoring) palette.accent else Color(0xFF4E5B70)
    val corner = settings.coverCornerRadius.coerceIn(0, 36).dp
    val fullScreenArt = settings.fullScreenCoverArt && !secondary
    val traces by com.darkxvenom.itune.audio.StreamTraceStore.traces.collectAsStateWithLifecycle()
    val qualityLabel = track?.let { traces[it.id]?.quality }?.takeIf { it.isNotBlank() } ?: "Audio"
    val lyrics = MusicPlayerState.lyrics
    val activeLine = remember(lyrics, pos / 400L) { lyrics.lastOrNull { it.timeMs <= pos }?.text }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (isDynamic) Color(0xFF0E0E13) else Color(0xFF09090B))
            .graphicsLayer(),
    ) {
        if (isDynamic) {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(
                    Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.68f), accent.copy(alpha = 0.24f), Color(0xFF0A0A0D)),
                    ),
                )
            }
        }
        if (fullScreenArt && !artUrl.isNullOrBlank()) {
            AsyncImage(
                model = artUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.14f),
                            0.50f to Color.Black.copy(alpha = 0.34f),
                            0.74f to Color.Black.copy(alpha = 0.80f),
                            1f to Color.Black.copy(alpha = 0.96f),
                        ),
                    ),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 28.dp),
        ) {
            // Grab handle matching real player
            Box(
                Modifier
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.35f)),
            )

            if (!fullScreenArt) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(if (secondary) 0.78f else 0.90f)
                        .height(if (secondary) 220.dp else 280.dp)
                        .clip(RoundedCornerShape(corner))
                        .background(Color.White.copy(alpha = 0.08f)),
                ) {
                    if (!artUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = artUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            } else {
                Spacer(Modifier.weight(1f))
            }

            Column(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = track?.title?.ifBlank { stringResource(R.string.player_no_track) } ?: stringResource(R.string.player_not_playing),
                            color = Color.White,
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = track?.artists.orEmpty(),
                            color = Color.White.copy(alpha = 0.68f),
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f)),
                    ) {
                        Icon(Icons.Rounded.Favorite, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }

                if (secondary && !activeLine.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = activeLine,
                            color = Color.White.copy(alpha = 0.9f),
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                SeekBarTrack(
                    style = SeekBarStyle.fromPref(settings.flagshipSeekBarStyle),
                    fractionProvider = { frac },
                    activeColor = Color.White,
                    inactiveColor = Color.White.copy(alpha = 0.25f),
                    animateWave = playing,
                    clockRunning = playing,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(makeStyleTimeString(pos), color = Color.White.copy(alpha = 0.58f), fontFamily = SFProDisplay, fontSize = 10.5.sp)
                    if (!settings.hideQualityTag) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.12f))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(qualityLabel, color = Color.White.copy(alpha = 0.85f), fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 9.5.sp)
                        }
                    }
                    Text(makeStyleTimeString(durationMs), color = Color.White.copy(alpha = 0.58f), fontFamily = SFProDisplay, fontSize = 10.5.sp)
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(30.dp))
                    Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(40.dp))
                    Icon(Icons.Rounded.SkipNext, null, tint = Color.White, modifier = Modifier.size(30.dp))
                }

                if (!settings.hideVolumeBar) {
                    Spacer(Modifier.height(10.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.18f)),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(0.65f)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.85f)),
                        )
                    }
                }
            }
        }
    }
}

// ---- Grid / Carousel Selector Overlay ----------------------------------------------------

@Composable
fun PlayerStyleSelectorOverlay(
    controller: PlayerStudioController,
    modifier: Modifier = Modifier,
) {
    val shown by remember(controller) { derivedStateOf { controller.isOpen || controller.selector.value > 0.0005f } }
    if (!shown) return
    val active = controller.isOpen
    if (active) BackHandler { controller.dismiss() }

    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val previewActions = remember { StyleActions(onOtherMenu = {}, onCustomize = {}) }
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val columnCount = controller.columnCount
    val lastColumn = columnCount - 1

    val focusedColumn by remember(controller) {
        derivedStateOf { controller.page.value.roundToInt().coerceIn(0, lastColumn) }
    }
    val focusedItem by remember(controller) {
        derivedStateOf {
            val col = focusedColumn
            val row = controller.rowMotion(col).value.roundToInt().coerceIn(0, controller.rowCount(col) - 1)
            controller.itemAt(col, row)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = (controller.selector.value * 0.94f).coerceIn(0f, 0.94f))),
    ) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val gapPx = with(density) { CardGap.toPx() }
        fun geometry() = SelectorCardGeometry(controller.selector.value, w, h, gapPx)
        val restingBottomPx = SelectorCardGeometry(1f, w, h, gapPx).let { it.centerY + it.cardH / 2f }
        val cardsTopPx = with(density) { (statusTop + 50.dp).toPx() }
        val cardsBottomPx = restingBottomPx + with(density) { 18.dp.toPx() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (!active || controller.customizeStyleId != null) Modifier else Modifier.pointerInput(columnCount, w, h, cardsTopPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val tracker = VelocityTracker()
                            tracker.addPointerInputChange(down)
                            val col = focusedColumn
                            val rows = controller.rowMotion(col)
                            val caught = controller.page.settling || rows.settling
                            controller.page.stop()
                            rows.stop()
                            val startPage = controller.page.value
                            val startRow = rows.value
                            val lastRow = controller.rowCount(col) - 1
                            var dx = 0f
                            var dy = 0f
                            var mode = 0
                            var released = false
                            val resting = SelectorCardGeometry(1f, w, h, gapPx)
                            val sinkRange = h * 0.9f

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    released = true
                                    break
                                }
                                val delta = change.positionChangeIgnoreConsumed()
                                dx += delta.x
                                dy += delta.y
                                tracker.addPointerInputChange(change)
                                if (mode == 0 && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                                    mode = if (abs(dx) >= abs(dy)) 1 else 2
                                }
                                if (mode == 1) {
                                    change.consume()
                                    val raw = startPage - dx / resting.stride
                                    controller.page.value = when {
                                        raw < 0f -> raw * 0.3f
                                        raw > lastColumn -> lastColumn + (raw - lastColumn) * 0.3f
                                        else -> raw
                                    }
                                } else if (mode == 2) {
                                    change.consume()
                                    val raw = startRow - dy / resting.strideY
                                    if (raw < 0f) {
                                        rows.value = 0f
                                        controller.selector.value = (1f + raw * resting.strideY / sinkRange).coerceIn(0f, 1f)
                                    } else {
                                        controller.selector.value = 1f
                                        rows.value = if (raw > lastRow) lastRow + (raw - lastRow) * 0.3f else raw
                                    }
                                }
                            }

                            val velocity = tracker.calculateVelocity()
                            fun settlePage() {
                                if (abs(controller.page.value - col) > 0.0005f) controller.page.animateTo(col.toFloat())
                            }
                            when (mode) {
                                0 -> if (released) {
                                    if (caught) {
                                        controller.page.animateTo(controller.page.value.roundToInt().coerceIn(0, lastColumn).toFloat())
                                        rows.animateTo(rows.value.roundToInt().coerceIn(0, lastRow).toFloat())
                                        return@awaitEachGesture
                                    }
                                    val tap = down.position
                                    if (tap.y < cardsTopPx || tap.y > cardsBottomPx) return@awaitEachGesture
                                    val position = controller.page.value
                                    val tappedCol = (position + (tap.x - w / 2f) / resting.stride).roundToInt()
                                    if (tappedCol !in 0..lastColumn) return@awaitEachGesture
                                    val rowPos = controller.rowMotion(tappedCol).value
                                    val tappedRow = (rowPos + (tap.y - resting.centerY) / resting.strideY).roundToInt()
                                    if (tappedRow !in 0 until controller.rowCount(tappedCol)) return@awaitEachGesture
                                    val onCard = abs(tap.x - resting.centerX(tappedCol, position)) < resting.cardW / 2f &&
                                        abs(tap.y - resting.centerY(tappedRow, rowPos)) < resting.cardH / 2f
                                    if (!onCard || rowLeavingAlpha(tappedRow, rowPos) < 0.5f) return@awaitEachGesture
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    when {
                                        tappedCol != focusedColumn -> controller.page.animateTo(tappedCol.toFloat())
                                        tappedRow != rowPos.roundToInt() -> controller.rowMotion(tappedCol).animateTo(tappedRow.toFloat())
                                        else -> controller.selectAndClose(controller.itemAt(tappedCol, tappedRow).id, 0f)
                                    }
                                }
                                1 -> {
                                    val flick = (-velocity.x / resting.stride).coerceIn(-3f, 3f)
                                    val target = (controller.page.value + flick * 0.3f).roundToInt().coerceIn(0, lastColumn)
                                    controller.page.animateTo(target.toFloat(), velocity = flick)
                                }
                                2 -> if (controller.selector.value < 0.999f) {
                                    val sinkVelocity = -velocity.y / sinkRange
                                    val pulled = (1f - controller.selector.value) * sinkRange
                                    if (pulled > 120.dp.toPx() || velocity.y > 1_400f) {
                                        controller.selectAndClose(controller.itemAt(col, 0).id, sinkVelocity)
                                    } else {
                                        controller.selector.animateTo(1f, velocity = sinkVelocity)
                                        settlePage()
                                    }
                                } else {
                                    val rowVelocity = (-velocity.y / resting.strideY).coerceIn(-4f, 4f)
                                    val position = rows.value
                                    val target = when {
                                        rowVelocity > 0.35f -> maxOf(ceil(position), (position + rowVelocity * 0.25f).roundToInt().toFloat())
                                        rowVelocity < -0.35f -> minOf(floor(position), (position + rowVelocity * 0.25f).roundToInt().toFloat())
                                        else -> position.roundToInt().toFloat()
                                    }.coerceIn(0f, lastRow.toFloat())
                                    rows.animateTo(target, velocity = rowVelocity)
                                    settlePage()
                                }
                            }
                        }
                    },
                ),
        ) {
            val catalog = controller.flat
            val mountedItems by remember(controller, catalog) {
                derivedStateOf {
                    val pos = controller.page.value
                    val minCol = (floor(pos).toInt() - 1).coerceIn(0, lastColumn)
                    val maxCol = (ceil(pos).toInt() + 1).coerceIn(0, lastColumn)
                    val focusCol = pos.roundToInt().coerceIn(0, lastColumn)
                    val liveCol = controller.liveColumn
                    val liveRow = controller.liveRow
                    val handoff = controller.handoff.value > 0.001f
                    buildList {
                        catalog.forEach { item ->
                            val isLive = item.column == liveCol && item.row == liveRow
                            if (isLive && !handoff) return@forEach
                            if (item.column !in minCol..maxCol) return@forEach
                            val rp = controller.rowMotion(item.column).value
                            val inRowWindow = if (item.column == focusCol) {
                                item.row in floor(rp).toInt()..(ceil(rp).toInt() + 1)
                            } else {
                                item.row == rp.roundToInt()
                            }
                            if (inRowWindow) add(item)
                        }
                    }
                }
            }

            mountedItems.forEach { item ->
                key(item.id) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val g = geometry()
                                val position = controller.page.value
                                val rowPos = controller.rowMotion(item.column).value
                                val isLive = item.column == controller.liveColumn && item.row == controller.liveRow
                                val leaving = rowLeavingAlpha(item.row, rowPos) * variantFadeAlpha(item.column, item.row, controller, g.e)
                                val vis = g.visibleX(item.column, position) && g.visibleY(item.row, rowPos) && leaving > 0f &&
                                    (!isLive || controller.handoff.value > 0.001f)
                                if (!vis) {
                                    alpha = 0f
                                    return@graphicsLayer
                                }
                                alpha = if (isLive) controller.handoff.value.coerceIn(0f, 1f) * leaving else leaving
                                scaleX = g.scale
                                scaleY = g.scale
                                translationX = g.centerX(item.column, position) - w / 2f
                                translationY = g.centerY(item.row, rowPos) - h / 2f
                                shape = cachedSelectorCornerShape(CardCorner.toPx() * g.e.coerceIn(0f, 1f) / g.scale.coerceAtLeast(0.01f))
                                clip = true
                            }
                            .background(Color.Black),
                    ) {
                        AlternatePlayerRouter(
                            style = item.id,
                            actions = previewActions,
                            previewMode = true,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            // Hairline card borders + side variant dots
            Canvas(modifier = Modifier.fillMaxSize()) {
                val g = geometry()
                if (g.e < 0.02f) return@Canvas
                val e = g.e.coerceIn(0f, 1f)
                val stroke = 1.dp.toPx()
                val radius = CardCorner.toPx() * e
                val position = controller.page.value
                catalog.forEach { item ->
                    val rowPos = controller.rowMotion(item.column).value
                    if (!g.visibleX(item.column, position) || !g.visibleY(item.row, rowPos)) return@forEach
                    val cx = g.centerX(item.column, position)
                    val cy = g.centerY(item.row, rowPos)
                    drawRoundRect(
                        color = Color.White.copy(
                            alpha = 0.16f * e * rowLeavingAlpha(item.row, rowPos) * variantFadeAlpha(item.column, item.row, controller, e),
                        ),
                        topLeft = Offset(cx - g.cardW / 2f + stroke / 2f, cy - g.cardH / 2f + stroke / 2f),
                        size = Size(g.cardW - stroke, g.cardH - stroke),
                        cornerRadius = CornerRadius(radius),
                        style = Stroke(stroke),
                    )
                }
                val col = focusedColumn
                val count = controller.rowCount(col)
                if (count > 1) {
                    val settled = (1f - abs(position - col) * 2f).coerceIn(0f, 1f)
                    val dot = 8.dp.toPx()
                    val step = 17.dp.toPx()
                    val x = (w - g.cardW) / 4f
                    val top = g.centerY - (count - 1) * step / 2f
                    val rowPos = controller.rowMotion(col).value.coerceIn(0f, (count - 1).toFloat())
                    repeat(count) { i ->
                        val near = (1f - abs(rowPos - i)).coerceIn(0f, 1f)
                        drawCircle(
                            color = Color.White.copy(alpha = (0.32f + 0.6f * near) * settled * e),
                            radius = dot / 2f,
                            center = Offset(x, top + i * step),
                        )
                    }
                }
            }

            // Bottom gradient scrim
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val from = restingBottomPx + 2.dp.toPx()
                        val scrim = Brush.verticalGradient(
                            0f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.92f),
                            startY = from,
                            endY = from + 64.dp.toPx(),
                        )
                        onDrawBehind {
                            val e = controller.selector.value.coerceIn(0f, 1f)
                            if (e > 0.01f) drawRect(scrim, topLeft = Offset(0f, from), alpha = e)
                        }
                    },
            )

            // Header
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = statusTop + 10.dp, start = 22.dp, end = 22.dp)
                    .height(40.dp)
                    .graphicsLayer {
                        val e = controller.selector.value.coerceIn(0f, 1f)
                        translationY = -(1f - e) * (statusTop.toPx() + 70.dp.toPx())
                        alpha = e
                    },
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable(enabled = active) { controller.dismiss() },
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.back),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.player_styles_header),
                        color = Color.White,
                        fontFamily = SFProDisplay,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    AnimatedContent(
                        targetState = focusedItem.displayTitle(),
                        transitionSpec = {
                            (slideInVertically(tween(300)) { it } + fadeIn(tween(220))) togetherWith
                                (slideOutVertically(tween(260)) { -it } + fadeOut(tween(180)))
                        },
                        label = "selectorStyleSubtitle",
                    ) { name ->
                        Text(
                            text = name,
                            color = Color.White.copy(alpha = 0.62f),
                            fontFamily = SFProDisplay,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            // Page Dots & Action Buttons
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .layout { measurable, constraints ->
                        val p = measurable.measure(constraints.copy(minHeight = 0))
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            p.placeWithLayer(0, (restingBottomPx + 18.dp.toPx()).roundToInt()) {
                                val e = controller.selector.value.coerceIn(0f, 1f)
                                translationY = (1f - e) * 160.dp.toPx()
                                alpha = e
                            }
                        }
                    },
            ) {
                Canvas(modifier = Modifier.size(width = (columnCount * 11).dp, height = 5.dp)) {
                    val dot = 5.dp.toPx()
                    val step = 11.dp.toPx()
                    val position = controller.page.value.coerceIn(0f, lastColumn.toFloat())
                    val start = (size.width - (columnCount - 1) * step - dot) / 2f
                    repeat(columnCount) { i ->
                        val near = (1f - abs(position - i)).coerceIn(0f, 1f)
                        drawCircle(
                            color = Color.White.copy(alpha = 0.32f + 0.68f * near),
                            radius = dot / 2f,
                            center = Offset(start + i * step + dot / 2f, size.height / 2f),
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier
                        .then(if (w > h) Modifier.widthIn(max = 440.dp) else Modifier)
                        .fillMaxWidth()
                        .padding(horizontal = 30.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val canCustomize = focusedItem.customizable
                    SelectorActionButton(
                        label = stringResource(R.string.player_style_edit_btn),
                        enabled = active && canCustomize,
                        dimmed = !canCustomize,
                        onClick = { controller.customizeStyleId = focusedItem.id },
                        modifier = Modifier.weight(1f),
                    )
                    SelectorActionButton(
                        label = stringResource(R.string.player_style_set_btn),
                        enabled = active,
                        onClick = { controller.selectAndClose(focusedItem.id, 0f) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Customize Popup Sheet
        val editId = controller.customizeStyleId
        if (editId != null) {
            BackHandler { controller.customizeStyleId = null }
            PlayerStyleCustomizeSheet(
                styleId = editId,
                onDismiss = { controller.customizeStyleId = null },
                onApplyStyle = { controller.selectAndClose(editId, 0f) },
            )
        }
    }
}

@Composable
private fun SelectorActionButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = if (dimmed) 0.06f else 0.16f))
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = if (dimmed) 0.35f else 1f),
            fontFamily = SFProDisplay,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
        )
    }
}

@Composable
private fun PlayerStyleCustomizeSheet(
    styleId: String,
    onDismiss: () -> Unit,
    onApplyStyle: () -> Unit,
) {
    val context = LocalContext.current
    val state by SettingsStore.state.collectAsStateWithLifecycle()
    val item = remember(styleId) { findCatalogItem(styleId) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.68f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .heightIn(max = 690.dp)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(Color.Black)
                .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {}
                .navigationBarsPaddingSafe()
                .padding(horizontal = 20.dp)
                .padding(top = 10.dp, bottom = 18.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            // Apple drag handle pill
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.34f)),
            )
            Spacer(Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.player_style_sheet_title, item.displayTitle()),
                        color = Color.White,
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        letterSpacing = (-0.3).sp,
                    )
                    Text(
                        text = item.displaySubtitle(),
                        color = Color(0xFF98989F),
                        fontFamily = SFProDisplay,
                        fontSize = 13.sp,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1C1C1E))
                        .border(0.5.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                        .clickable { onDismiss() },
                ) {
                    Icon(Icons.Rounded.Close, null, tint = Color.White, modifier = Modifier.size(17.dp))
                }
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)
            Spacer(Modifier.height(16.dp))

            when {
                isModuleStyleId(styleId) -> {
                    val modStyle = remember(styleId, ActiveSkin.styles) { ActiveSkin.findStyle(styleId) }
                    val entries by ModuleManager.entries.collectAsStateWithLifecycle()
                    val entry = modStyle?.skin?.let { s -> entries.firstOrNull { it.id == s.moduleId } }
                    val customiseKeys = modStyle?.player?.customise?.keys
                    val fields = if (entry != null) {
                        if (customiseKeys != null) {
                            customiseKeys.mapNotNull { k -> entry.fields.firstOrNull { it.id == k } }
                        } else {
                            entry.fields
                        }
                    } else emptyList()
                    CustomizeGroupedCard(title = stringResource(R.string.player_module_options_hdr)) {
                        if (entry != null && fields.isNotEmpty()) {
                            ModuleOptions(
                                entry = entry.copy(fields = fields),
                                onPick = { c, o -> ModuleManager.setPick(context, entry.id, c, o) },
                                onField = { f, v -> ModuleManager.setField(context, entry.id, f, v) },
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.player_module_no_customise),
                                color = Color(0xFF98989F),
                                fontFamily = SFProDisplay,
                                fontSize = 13.5.sp,
                            )
                        }
                    }
                }
                styleId == SettingsStore.PLAYER_STYLE_FLAGSHIP -> {
                    var flagshipTab by remember { mutableStateOf("cover") }
                    CustomizeGroupedCard(title = stringResource(R.string.player_customize_part_hdr)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 140.dp, height = 212.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp)),
                            ) {
                                FlagshipSelectorPreviewCard(
                                    highlightedPart = flagshipTab,
                                    onSelectPart = { flagshipTab = it },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Column(
                                verticalArrangement = Arrangement.spacedBy(7.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                listOf(
                                    "cover" to stringResource(R.string.player_part_cover),
                                    "controls" to stringResource(R.string.player_part_controls),
                                    "menu" to stringResource(R.string.player_part_menu),
                                    "bar" to stringResource(R.string.player_part_bar),
                                ).forEach { (partKey, partLabel) ->
                                    val active = flagshipTab == partKey
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (active) Color.White else Color(0xFF1C1C1E))
                                            .border(
                                                0.5.dp,
                                                if (active) Color.White else Color.White.copy(alpha = 0.08f),
                                                RoundedCornerShape(12.dp),
                                            )
                                            .clickable { flagshipTab = partKey }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                    ) {
                                        Text(
                                            text = partLabel,
                                            color = if (active) Color.Black else Color.White,
                                            fontFamily = SFProDisplay,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.5.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    when (flagshipTab) {
                        "cover" -> {
                            CustomizeGroupedCard(title = stringResource(R.string.player_appearance_hdr)) {
                                CustomizeChipsRow(
                                    label = stringResource(R.string.player_background_lbl),
                                    options = listOf(
                                        SettingsStore.FLAGSHIP_BACKDROP_AMBIENT,
                                        SettingsStore.FLAGSHIP_BACKDROP_GRADIENT,
                                        SettingsStore.FLAGSHIP_BACKDROP_BLACK,
                                    ),
                                    displayOf = {
                                        when (it) {
                                            SettingsStore.FLAGSHIP_BACKDROP_AMBIENT -> context.getString(R.string.player_opt_backdrop_ambient)
                                            SettingsStore.FLAGSHIP_BACKDROP_GRADIENT -> context.getString(R.string.player_opt_backdrop_gradient)
                                            else -> context.getString(R.string.player_opt_backdrop_black)
                                        }
                                    },
                                    selected = state.flagshipBackdrop,
                                    onSelect = { SettingsStore.setString(context, SettingsStore.KEY_FLAGSHIP_BACKDROP, it) },
                                )
                                Spacer(Modifier.height(12.dp))
                                CustomizeInsetDivider()
                                Spacer(Modifier.height(10.dp))
                                CustomizeChipsRow(
                                    label = stringResource(R.string.player_cover_artwork_lbl),
                                    options = listOf(
                                        SettingsStore.FLAGSHIP_COVER_EDGE,
                                        SettingsStore.FLAGSHIP_COVER_SQUARED,
                                    ),
                                    displayOf = {
                                        if (it == SettingsStore.FLAGSHIP_COVER_EDGE) context.getString(R.string.player_opt_cover_edge)
                                        else context.getString(R.string.player_opt_cover_squared)
                                    },
                                    selected = state.flagshipCoverStyle,
                                    onSelect = { SettingsStore.setString(context, SettingsStore.KEY_FLAGSHIP_COVER_STYLE, it) },
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            CustomizeGroupedCard(title = stringResource(R.string.player_artwork_motion_hdr)) {
                                CustomizeToggleRow(
                                    label = stringResource(R.string.player_animated_artwork_lbl),
                                    subtitle = stringResource(R.string.player_animated_artwork_sub),
                                    checked = state.animatedArtwork,
                                    onToggle = { SettingsStore.setBoolean(context, SettingsStore.KEY_ANIMATED_ARTWORK, it) },
                                )
                                CustomizeInsetDivider()
                                CustomizeToggleRow(
                                    label = stringResource(R.string.settings_prioritize_spotify_canvas),
                                    subtitle = stringResource(R.string.player_prioritize_spotify_sub),
                                    checked = state.prioritizeSpotifyCanvas,
                                    onToggle = { SettingsStore.setBoolean(context, SettingsStore.KEY_PRIORITIZE_SPOTIFY_CANVAS, it) },
                                )
                            }
                        }
                        "controls" -> {
                            CustomizeGroupedCard(title = stringResource(R.string.player_control_icons_hdr)) {
                                CustomizeChipsRow(
                                    label = stringResource(R.string.player_layout_lbl),
                                    options = listOf(
                                        SettingsStore.FLAGSHIP_TRANSPORT_THREE,
                                        SettingsStore.FLAGSHIP_TRANSPORT_TEN_SEC,
                                        SettingsStore.FLAGSHIP_TRANSPORT_QUEUE_REPEAT,
                                    ),
                                    displayOf = {
                                        when (it) {
                                            SettingsStore.FLAGSHIP_TRANSPORT_THREE -> context.getString(R.string.player_opt_transport_three)
                                            SettingsStore.FLAGSHIP_TRANSPORT_TEN_SEC -> context.getString(R.string.player_opt_transport_tensec)
                                            else -> context.getString(R.string.player_opt_transport_queue_repeat)
                                        }
                                    },
                                    selected = state.flagshipTransportLayout,
                                    onSelect = { SettingsStore.setString(context, SettingsStore.KEY_FLAGSHIP_TRANSPORT, it) },
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            CustomizeGroupedCard(title = stringResource(R.string.player_seek_timing_hdr)) {
                                val currentSeekStyle = SeekBarStyle.fromPref(state.flagshipSeekBarStyle)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SeekBarStyle.entries.forEach { seekOption ->
                                        val selected = currentSeekStyle == seekOption
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(if (selected) Color(0xFF1C1C1E) else Color(0xFF0A0A0C))
                                                .border(
                                                    width = if (selected) 1.dp else 0.5.dp,
                                                    color = Color.White.copy(alpha = if (selected) 0.34f else 0.08f),
                                                    shape = RoundedCornerShape(14.dp),
                                                )
                                                .clickable {
                                                    SettingsStore.setString(
                                                        context,
                                                        SettingsStore.KEY_FLAGSHIP_SEEK_BAR_STYLE,
                                                        seekOption.prefValue,
                                                    )
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = stringResource(seekOption.displayNameRes),
                                                    color = Color.White,
                                                    fontFamily = SFProDisplay,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 12.5.sp,
                                                )
                                                if (selected) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(15.dp),
                                                    )
                                                }
                                            }
                                            SeekBarTrack(
                                                style = seekOption,
                                                fractionProvider = { 0.52f },
                                                activeColor = Color.White,
                                                inactiveColor = Color.White.copy(alpha = 0.24f),
                                                animateWave = selected,
                                                clockRunning = selected,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                CustomizeInsetDivider()
                                CustomizeToggleRow(
                                    label = stringResource(R.string.player_show_end_time_lbl),
                                    subtitle = stringResource(R.string.player_show_end_time_sub),
                                    checked = state.flagshipEndTimestamp,
                                    onToggle = { SettingsStore.setBoolean(context, SettingsStore.KEY_FLAGSHIP_END_TIMESTAMP, it) },
                                )
                                CustomizeInsetDivider()
                                CustomizeToggleRow(
                                    label = stringResource(R.string.player_dynamic_colors_lbl),
                                    subtitle = stringResource(R.string.player_dynamic_colors_sub),
                                    checked = state.playerDynamicColoring,
                                    onToggle = { SettingsStore.setBoolean(context, SettingsStore.KEY_PLAYER_DYNAMIC_COLORING, it) },
                                )
                            }
                        }
                        "menu" -> {
                            val currentSide = remember(state.flagshipSideButton) {
                                FlagshipStudioMenuAction.parseSide(state.flagshipSideButton)
                            }
                            CustomizeGroupedCard(title = stringResource(R.string.player_side_button_hdr)) {
                                FlagshipStudioMenuAction.entries.chunked(3).forEach { rowItems ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                    ) {
                                        rowItems.forEach { action ->
                                            val selected = action == currentSide
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(34.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (selected) Color.White else Color(0xFF1C1C1E))
                                                    .clickable {
                                                        SettingsStore.setString(
                                                            context,
                                                            SettingsStore.KEY_FLAGSHIP_SIDE_BUTTON,
                                                            action.id,
                                                        )
                                                    }
                                                    .padding(horizontal = 8.dp),
                                            ) {
                                                Icon(
                                                    painter = painterResource(action.icon),
                                                    contentDescription = null,
                                                    tint = if (selected) Color.Black else Color.White,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                                Text(
                                                    text = stringResource(action.labelRes),
                                                    color = if (selected) Color.Black else Color.White,
                                                    fontFamily = SFProDisplay,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        if (rowItems.size < 3) {
                                            repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(14.dp))
                            val activeSlots = remember(state.flagshipMenuSlots) {
                                state.flagshipMenuSlots.split(',').map { it.trim().uppercase() }.filter { it.isNotEmpty() }.toSet()
                            }
                            CustomizeGroupedCard(title = stringResource(R.string.player_chevron_actions_hdr)) {
                                val menuChoices = FlagshipStudioMenuAction.entries.map { it.id to stringResource(it.labelRes) }
                                menuChoices.chunked(3).forEach { rowItems ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                    ) {
                                        rowItems.forEach { (slotId, slotName) ->
                                            val selected = slotId in activeSlots
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(34.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (selected) Color.White else Color(0xFF1C1C1E))
                                                    .clickable {
                                                        val next = if (selected && activeSlots.size > 1) {
                                                            activeSlots - slotId
                                                        } else {
                                                            activeSlots + slotId
                                                        }
                                                        val ordered = menuChoices.map { it.first }.filter { it in next }
                                                        SettingsStore.setString(
                                                            context,
                                                            SettingsStore.KEY_FLAGSHIP_MENU_SLOTS,
                                                            ordered.joinToString(","),
                                                        )
                                                    }
                                                    .padding(horizontal = 4.dp),
                                            ) {
                                                Text(
                                                    text = slotName,
                                                    color = if (selected) Color.Black else Color.White,
                                                    fontFamily = SFProDisplay,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 11.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        if (rowItems.size < 3) {
                                            repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            CustomizeGroupedCard(title = stringResource(R.string.player_bottom_deck_hdr)) {
                                CustomizeChipsRow(
                                    label = stringResource(R.string.player_bottom_bar_mode_lbl),
                                    options = listOf(
                                        SettingsStore.FLAGSHIP_BAR_STACK,
                                        SettingsStore.FLAGSHIP_BAR_VOLUME,
                                    ),
                                    displayOf = {
                                        if (it == SettingsStore.FLAGSHIP_BAR_STACK) context.getString(R.string.player_opt_bar_stack)
                                        else context.getString(R.string.player_opt_bar_volume)
                                    },
                                    selected = state.flagshipBarStyle,
                                    onSelect = { SettingsStore.setString(context, SettingsStore.KEY_FLAGSHIP_BAR_STYLE, it) },
                                )
                                Spacer(Modifier.height(10.dp))
                                CustomizeInsetDivider()
                                CustomizeToggleRow(
                                    label = stringResource(R.string.player_expanded_lyrics_lbl),
                                    subtitle = stringResource(R.string.player_expanded_lyrics_sub),
                                    checked = state.flagshipBarExpanded,
                                    onToggle = { SettingsStore.setBoolean(context, SettingsStore.KEY_FLAGSHIP_BAR_EXPANDED, it) },
                                )
                                CustomizeInsetDivider()
                                CustomizeToggleRow(
                                    label = stringResource(R.string.player_show_output_pill_lbl),
                                    subtitle = stringResource(R.string.player_show_output_pill_sub),
                                    checked = state.flagshipShowOutputPill,
                                    onToggle = { SettingsStore.setBoolean(context, SettingsStore.KEY_FLAGSHIP_SHOW_OUTPUT_PILL, it) },
                                )
                                CustomizeInsetDivider()
                                CustomizeToggleRow(
                                    label = stringResource(R.string.player_hide_vol_slider_lbl),
                                    subtitle = stringResource(R.string.player_hide_vol_slider_sub),
                                    checked = state.hideVolumeBar,
                                    onToggle = { SettingsStore.setBoolean(context, SettingsStore.KEY_HIDE_VOLUME_BAR, it) },
                                )
                            }
                        }
                    }
                }
                styleId == SettingsStore.PLAYER_STYLE_IPOD -> {
                    CustomizeGroupedCard(title = stringResource(R.string.player_ipod_hardware_hdr)) {
                        CustomizeChipsRow(
                            label = stringResource(R.string.player_ipod_body_finish_lbl),
                            options = listOf(
                                SettingsStore.IPOD_THEME_SILVER,
                                SettingsStore.IPOD_THEME_BLACK,
                                SettingsStore.IPOD_THEME_U2,
                                SettingsStore.IPOD_THEME_DARK,
                            ),
                            displayOf = {
                                when (it) {
                                    SettingsStore.IPOD_THEME_SILVER -> context.getString(R.string.player_opt_color_silver)
                                    SettingsStore.IPOD_THEME_BLACK -> context.getString(R.string.player_opt_color_black)
                                    SettingsStore.IPOD_THEME_DARK -> context.getString(R.string.player_opt_color_dark)
                                    else -> it
                                }
                            },
                            selected = state.ipodTheme,
                            onSelect = { SettingsStore.setString(context, SettingsStore.KEY_IPOD_THEME, it) },
                        )
                        Spacer(Modifier.height(12.dp))
                        CustomizeInsetDivider()
                        Spacer(Modifier.height(10.dp))
                        CustomizeChipsRow(
                            label = stringResource(R.string.player_ipod_click_wheel_lbl),
                            options = listOf(
                                SettingsStore.IPOD_WHEEL_MATCH,
                                SettingsStore.IPOD_WHEEL_WHITE,
                                SettingsStore.IPOD_WHEEL_BLACK,
                                SettingsStore.IPOD_WHEEL_RED,
                            ),
                            displayOf = {
                                when (it) {
                                    SettingsStore.IPOD_WHEEL_MATCH -> context.getString(R.string.player_opt_color_match)
                                    SettingsStore.IPOD_WHEEL_WHITE -> context.getString(R.string.player_opt_color_white)
                                    SettingsStore.IPOD_WHEEL_BLACK -> context.getString(R.string.player_opt_color_black)
                                    else -> context.getString(R.string.player_opt_color_red)
                                }
                            },
                            selected = state.ipodWheelColor,
                            onSelect = { SettingsStore.setString(context, SettingsStore.KEY_IPOD_WHEEL_COLOR, it) },
                        )
                        Spacer(Modifier.height(10.dp))
                        CustomizeInsetDivider()
                        CustomizeToggleRow(
                            label = stringResource(R.string.player_ipod_tall_glass_lbl),
                            subtitle = stringResource(R.string.player_ipod_tall_glass_sub),
                            checked = state.ipodTallScreen,
                            onToggle = { SettingsStore.setBoolean(context, SettingsStore.KEY_IPOD_TALL_SCREEN, it) },
                        )
                    }
                }
                styleId == SettingsStore.PLAYER_STYLE_STANDBY || styleId == SettingsStore.PLAYER_STYLE_STANDBY_CLOCK -> {
                    CustomizeGroupedCard(title = stringResource(R.string.player_standby_display_hdr)) {
                        CustomizeChipsRow(
                            label = stringResource(R.string.player_standby_clock_design_lbl),
                            options = listOf(
                                SettingsStore.STANDBY_CLOCK_BIG,
                                SettingsStore.STANDBY_CLOCK_STACKED,
                                SettingsStore.STANDBY_CLOCK_ANALOG,
                                SettingsStore.STANDBY_CLOCK_COVER,
                            ),
                            displayOf = {
                                when (it) {
                                    SettingsStore.STANDBY_CLOCK_BIG -> context.getString(R.string.player_opt_clock_big)
                                    SettingsStore.STANDBY_CLOCK_STACKED -> context.getString(R.string.player_opt_clock_stacked)
                                    SettingsStore.STANDBY_CLOCK_ANALOG -> context.getString(R.string.player_opt_clock_analog)
                                    else -> context.getString(R.string.player_opt_clock_cover)
                                }
                            },
                            selected = state.standbyClockFace,
                            onSelect = { SettingsStore.setString(context, SettingsStore.KEY_STANDBY_CLOCK_FACE, it) },
                        )
                        Spacer(Modifier.height(12.dp))
                        CustomizeInsetDivider()
                        Spacer(Modifier.height(10.dp))
                        CustomizeChipsRow(
                            label = stringResource(R.string.player_standby_night_tint_lbl),
                            options = listOf(SettingsStore.STANDBY_TINT_OFF, SettingsStore.STANDBY_TINT_ORANGE, SettingsStore.STANDBY_TINT_COVER),
                            displayOf = {
                                when (it) {
                                    SettingsStore.STANDBY_TINT_OFF -> context.getString(R.string.settings_off_state)
                                    SettingsStore.STANDBY_TINT_ORANGE -> context.getString(R.string.player_opt_color_orange)
                                    else -> context.getString(R.string.player_opt_clock_cover)
                                }
                            },
                            selected = state.standbyNightTint,
                            onSelect = { SettingsStore.setString(context, SettingsStore.KEY_STANDBY_NIGHT_TINT, it) },
                        )
                        Spacer(Modifier.height(10.dp))
                        CustomizeInsetDivider()
                        CustomizeToggleRow(
                            label = stringResource(R.string.player_standby_burnin_lbl),
                            subtitle = stringResource(R.string.player_standby_burnin_sub),
                            checked = state.standbyScreenSaver,
                            onToggle = { SettingsStore.setBoolean(context, SettingsStore.KEY_STANDBY_SCREEN_SAVER, it) },
                        )
                        CustomizeInsetDivider()
                        CustomizeToggleRow(
                            label = stringResource(R.string.player_standby_keep_awake_lbl),
                            subtitle = stringResource(R.string.player_standby_keep_awake_sub),
                            checked = state.standbyKeepAwake,
                            onToggle = { SettingsStore.setBoolean(context, SettingsStore.KEY_STANDBY_KEEP_AWAKE, it) },
                        )
                    }
                }
                styleId == SettingsStore.PLAYER_STYLE_POSTER -> {
                    CustomizeGroupedCard(title = stringResource(R.string.player_poster_effects_hdr)) {
                        CustomizeToggleRow(
                            label = stringResource(R.string.player_rim_visualizer_lbl),
                            subtitle = stringResource(R.string.player_rim_visualizer_sub),
                            checked = state.posterVisualizer,
                            onToggle = { SettingsStore.setBoolean(context, SettingsStore.KEY_POSTER_VISUALIZER, it) },
                        )
                        CustomizeInsetDivider()
                        CustomizeToggleRow(
                            label = stringResource(R.string.player_canvas_artwork_lbl),
                            subtitle = stringResource(R.string.player_canvas_artwork_sub),
                            checked = state.canvasInAllPlayers && state.animatedArtwork,
                            onToggle = {
                                SettingsStore.setBoolean(context, SettingsStore.KEY_ANIMATED_ARTWORK, it)
                                SettingsStore.setBoolean(context, SettingsStore.KEY_CANVAS_IN_ALL_PLAYERS, it)
                            },
                        )
                    }
                }
                styleId == SettingsStore.PLAYER_STYLE_VIDEO -> {
                    CustomizeGroupedCard(title = stringResource(R.string.player_video_player_hdr)) {
                        CustomizeToggleRow(
                            label = stringResource(R.string.player_show_whole_video_lbl),
                            subtitle = stringResource(R.string.player_show_whole_video_sub),
                            checked = state.videoModeWholeVideo,
                            onToggle = { SettingsStore.setBoolean(context, SettingsStore.KEY_VIDEO_MODE_WHOLE_VIDEO, it) },
                        )
                        CustomizeInsetDivider()
                        CustomizeToggleRow(
                            label = stringResource(R.string.player_animated_canvas_lbl),
                            subtitle = stringResource(R.string.player_animated_canvas_video_sub),
                            checked = state.animatedArtwork && state.canvasInAllPlayers,
                            onToggle = {
                                SettingsStore.setBoolean(context, SettingsStore.KEY_ANIMATED_ARTWORK, it)
                                SettingsStore.setBoolean(context, SettingsStore.KEY_CANVAS_IN_ALL_PLAYERS, it)
                            },
                        )
                        Spacer(Modifier.height(8.dp))
                        CustomizeInsetDivider()
                        Spacer(Modifier.height(10.dp))
                        CustomizeChipsRow(
                            label = stringResource(R.string.player_seek_bar_style_lbl),
                            options = SeekBarStyle.entries.map { it.prefValue },
                            displayOf = { context.getString(SeekBarStyle.fromPref(it).displayNameRes) },
                            selected = state.flagshipSeekBarStyle,
                            onSelect = { SettingsStore.setString(context, SettingsStore.KEY_FLAGSHIP_SEEK_BAR_STYLE, it) },
                        )
                    }
                }
                else -> {
                    CustomizeGroupedCard(title = stringResource(R.string.player_layout_hdr)) {
                        CustomizeChipsRow(
                            label = stringResource(R.string.player_mode_lbl),
                            options = listOf("Dynamic", "Static"),
                            displayOf = {
                                if (it == "Dynamic") context.getString(R.string.player_type_dynamic)
                                else context.getString(R.string.player_type_static)
                            },
                            selected = state.playerType,
                            onSelect = { SettingsStore.setString(context, SettingsStore.KEY_PLAYER_TYPE, it) },
                        )
                        Spacer(Modifier.height(10.dp))
                        CustomizeInsetDivider()
                        CustomizeToggleRow(
                            label = stringResource(R.string.player_dynamic_colors_lbl),
                            subtitle = stringResource(R.string.player_dynamic_colors_opt_sub),
                            checked = state.playerDynamicColoring,
                            onToggle = { SettingsStore.setBoolean(context, SettingsStore.KEY_PLAYER_DYNAMIC_COLORING, it) },
                        )
                        CustomizeInsetDivider()
                        CustomizeToggleRow(
                            label = stringResource(R.string.settings_full_screen_cover_art),
                            subtitle = stringResource(R.string.player_full_cover_opt_sub),
                            checked = state.fullScreenCoverArt,
                            onToggle = { SettingsStore.setBoolean(context, SettingsStore.KEY_FULL_SCREEN_COVER_ART, it) },
                        )
                        CustomizeInsetDivider()
                        CustomizeToggleRow(
                            label = stringResource(R.string.player_hide_quality_lbl),
                            subtitle = stringResource(R.string.player_hide_quality_sub),
                            checked = state.hideQualityTag,
                            onToggle = { SettingsStore.setBoolean(context, SettingsStore.KEY_HIDE_QUALITY_TAG, it) },
                        )
                        CustomizeInsetDivider()
                        CustomizeToggleRow(
                            label = stringResource(R.string.player_hide_vol_slider_lbl),
                            subtitle = stringResource(R.string.player_hide_vol_slider_alt_sub),
                            checked = state.hideVolumeBar,
                            onToggle = { SettingsStore.setBoolean(context, SettingsStore.KEY_HIDE_VOLUME_BAR, it) },
                        )
                        CustomizeInsetDivider()
                        CustomizeToggleRow(
                            label = stringResource(R.string.player_animated_canvas_lbl),
                            subtitle = stringResource(R.string.player_animated_canvas_all_sub),
                            checked = state.animatedArtwork && state.canvasInAllPlayers,
                            onToggle = {
                                SettingsStore.setBoolean(context, SettingsStore.KEY_ANIMATED_ARTWORK, it)
                                SettingsStore.setBoolean(context, SettingsStore.KEY_CANVAS_IN_ALL_PLAYERS, it)
                            },
                        )
                        Spacer(Modifier.height(8.dp))
                        CustomizeInsetDivider()
                        Spacer(Modifier.height(10.dp))
                        CustomizeChipsRow(
                            label = stringResource(R.string.player_seek_bar_style_lbl),
                            options = SeekBarStyle.entries.map { it.prefValue },
                            displayOf = { context.getString(SeekBarStyle.fromPref(it).displayNameRes) },
                            selected = state.flagshipSeekBarStyle,
                            onSelect = { SettingsStore.setString(context, SettingsStore.KEY_FLAGSHIP_SEEK_BAR_STYLE, it) },
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            CustomizeGroupedCard(title = stringResource(R.string.player_lyrics_anim_hdr)) {
                CustomizeChipsRow(
                    label = stringResource(R.string.player_word_line_style_lbl),
                    options = listOf(
                        SettingsStore.LYRICS_ANIM_APPLE,
                        SettingsStore.LYRICS_ANIM_WAVE,
                        SettingsStore.LYRICS_ANIM_RISE,
                        SettingsStore.LYRICS_ANIM_PLAIN,
                        SettingsStore.LYRICS_ANIM_CLASSIC,
                    ),
                    selected = state.lyricsAnimationStyle,
                    displayOf = { SettingsStore.lyricsAnimationLabel(context, it) },
                    onSelect = { SettingsStore.setString(context, SettingsStore.KEY_LYRICS_ANIMATION_STYLE, it) },
                )
            }

            Spacer(Modifier.height(18.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable { onApplyStyle() },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Check, null, tint = Color.Black, modifier = Modifier.size(18.dp))
                    Text(
                        text = stringResource(R.string.player_style_use_cta, item.displayTitle()),
                        color = Color.Black,
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomizeGroupedCard(
    title: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            color = Color(0xFF8E8E93),
            fontFamily = SFProDisplay,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 0.6.sp,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF121214))
                .border(0.6.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            content = content,
        )
    }
}

@Composable
private fun CustomizeInsetDivider() {
    HorizontalDivider(
        color = Color.White.copy(alpha = 0.08f),
        thickness = 0.5.dp,
        modifier = Modifier.padding(vertical = 4.dp),
    )
}

@Composable
private fun Modifier.navigationBarsPaddingSafe(): Modifier {
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return padding(bottom = nav)
}

@Composable
private fun CustomizeChipsRow(
    label: String,
    options: List<String>,
    selected: String,
    displayOf: (String) -> String = { it },
    onSelect: (String) -> Unit,
) {
    Column {
        Text(
            text = label,
            color = Color(0xFF98989F),
            fontFamily = SFProDisplay,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.5.sp,
        )
        Spacer(Modifier.height(8.dp))
        val scrollable = options.size > 3
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (scrollable) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
        ) {
            options.forEach { option ->
                val active = option.equals(selected, ignoreCase = true)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .then(if (scrollable) Modifier else Modifier.weight(1f))
                        .height(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (active) Color.White else Color(0xFF1C1C1E))
                        .border(
                            0.5.dp,
                            if (active) Color.White else Color.White.copy(alpha = 0.08f),
                            RoundedCornerShape(11.dp),
                        )
                        .clickable { onSelect(option) }
                        .padding(horizontal = if (scrollable) 14.dp else 4.dp),
                ) {
                    Text(
                        text = displayOf(option),
                        color = if (active) Color.Black else Color.White,
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomizeToggleRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!checked) }
            .padding(vertical = 8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                color = Color.White,
                fontFamily = SFProDisplay,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp,
            )
            Text(
                text = subtitle,
                color = Color(0xFF98989F),
                fontFamily = SFProDisplay,
                fontSize = 12.sp,
            )
        }
        Spacer(Modifier.width(12.dp))
        AppleGlassSwitch(checked = checked, onCheckedChange = onToggle)
    }
}
