// Small building blocks for declarative skins: buttons, shapes, time labels, volume slider, chevron menu items, and safe target runner.

package com.darkxvenom.itune.ui.player.styles

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.LibraryAddCheck
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOn
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Replay30
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.ShuffleOn
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.darkxvenom.itune.R
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.modules.ModuleManager
import com.darkxvenom.itune.modules.security.ModuleActionGuard
import com.darkxvenom.itune.modules.security.SafeAppSettings
import com.darkxvenom.itune.modules.security.SafeModuleRoutes
import com.darkxvenom.itune.modules.skin.ActionTarget
import com.darkxvenom.itune.modules.skin.ButtonKind
import com.darkxvenom.itune.modules.skin.ProgressStyle
import com.darkxvenom.itune.modules.skin.ShapeKind
import com.darkxvenom.itune.modules.skin.SheetKind
import com.darkxvenom.itune.modules.skin.SkinBlock
import com.darkxvenom.itune.modules.skin.SkinTarget
import com.darkxvenom.itune.modules.skin.TimeKind
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.net.URLEncoder
import kotlin.math.roundToInt

@Composable
internal fun SkinButton(block: SkinBlock.Button, context: SkinContext, modifier: Modifier) {
    val on = rememberTargetOn(block.target, context)
    val run = rememberTargetRunner(context)
    val picture = (if (on) block.imageOn ?: block.image else block.image)?.let(context.skin::resolve)
    val fill = block.fill?.let(context::color) ?: context.tones.chip
    val tint = block.color?.let(context::color) ?: context.tones.ink
    val tones = remember(context.tones, fill, tint) { context.tones.copy(chip = fill, ink = tint) }
    StyleCircle(
        icon = iconFor(block.target, on),
        tones = tones,
        size = block.size,
        onClick = { run(block.target) },
        modifier = modifier,
        active = on && picture == null && block.fill == null,
        picture = picture,
        pictureTint = if (picture != null && block.color != null) tint else null,
    )
}

@Composable
internal fun SkinShape(block: SkinBlock.Shape, context: SkinContext, modifier: Modifier) {
    val shape = when (block.kind) {
        ShapeKind.Rect -> if (block.corner.value > 0f) RoundedCornerShape(block.corner) else RectangleShape
        ShapeKind.Circle -> CircleShape
        ShapeKind.Pill, ShapeKind.Line -> RoundedCornerShape(percent = 50)
    }
    val colors = block.colors.map(context::color)
    val brush = if (colors.size <= 1) SolidColor(colors.firstOrNull() ?: context.tones.chip) else Brush.horizontalGradient(colors)
    val sized = modifier
        .then(
            when {
                block.kind == ShapeKind.Circle -> Modifier.size(block.width ?: block.height)
                block.width != null -> Modifier.width(block.width)
                else -> Modifier.fillMaxWidth()
            },
        )
        .then(if (block.kind == ShapeKind.Circle) Modifier else Modifier.height(block.height))
    Box(if (block.stroke != null) sized.border(block.stroke, brush, shape) else sized.background(brush, shape))
}

@Composable
internal fun SkinTime(block: SkinBlock.Time, context: SkinContext, modifier: Modifier) {
    val fill = modifier.textWidth(block.text)
    when (block.kind) {
        TimeKind.Elapsed -> {
            val seconds = rememberPlayedSeconds(context.position)
            SkinTextLine(makeStyleTimeString(seconds * 1_000L), block.text, context, fill)
        }
        TimeKind.Remaining -> {
            val seconds = rememberPlayedSeconds(context.position)
            val left by remember(context.duration) { derivedStateOf { (context.duration - seconds * 1_000L).coerceAtLeast(0L) } }
            SkinTextLine("-" + makeStyleTimeString(left), block.text, context, fill)
        }
        TimeKind.Length -> SkinTextLine(makeStyleTimeString(context.duration), block.text, context, fill)
    }
}

@Composable
internal fun rememberSkinMenuExtras(context: SkinContext): List<StyleMenuExtra> {
    val run = rememberTargetRunner(context)
    val layout = context.layout
    val customiseLabel = stringResource(R.string.skin_customise_title)
    val visibleItems = layout.menu.filter { context.holds(it.condition) }
    val customise = layout.customise?.let {
        StyleMenuExtra(it.title ?: customiseLabel, icon = Icons.Rounded.Tune) { context.openCustomise() }
    }
    return listOfNotNull(customise) + visibleItems.map { item ->
        val on = rememberTargetOn(item.target, context)
        val toggles = (item.target as? SkinTarget.Control)?.kind in ToggleButtons ||
            (item.target as? SkinTarget.Action)?.target is ActionTarget.SetField ||
            (item.target as? SkinTarget.Action)?.target is ActionTarget.SetAppSetting
        StyleMenuExtra(
            label = item.title,
            icon = iconFor(item.target, on = on),
            picture = context.skin.resolve(item.icon),
            active = on,
            keepsOpen = toggles,
            accent = item.accent?.let(context::color),
        ) { run(item.target) }
    }
}

@Composable
private fun rememberTargetOn(target: SkinTarget, context: SkinContext): Boolean {
    val kind = (target as? SkinTarget.Control)?.kind ?: ((target as? SkinTarget.Action)?.target as? ActionTarget.Control)?.kind
    if (kind == null) {
        val action = (target as? SkinTarget.Action)?.target
        if (action is ActionTarget.SetField) {
            val current = context.values[action.key]?.trim()
            return if (action.value == null) current.equals("true", ignoreCase = true) else current.equals(action.value, ignoreCase = true)
        }
        return false
    }
    val track = MusicPlayerState.currentTrack
    return when (kind) {
        ButtonKind.PlayPause, ButtonKind.Play -> MusicPlayerState.isPlaying
        ButtonKind.Shuffle -> MusicPlayerState.shuffleEnabled
        ButtonKind.Repeat -> MusicPlayerState.repeatMode != Player.REPEAT_MODE_OFF
        ButtonKind.Like, ButtonKind.Library -> track?.let { MusicPlayerState.isFavorite(it.id) || it.liked } == true
        else -> false
    }
}

@Stable
private class MusicVolumeController(private val audio: AudioManager?) {
    var shown by mutableFloatStateOf(readFraction())
        private set
    private var dragging = false

    private fun readFraction(): Float {
        val mgr = audio ?: return 0.6f
        val cur = mgr.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = mgr.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return (cur.toFloat() / max).coerceIn(0f, 1f)
    }

    fun refresh() {
        if (!dragging) shown = readFraction()
    }

    fun drag(fraction: Float) {
        dragging = true
        val clamped = fraction.coerceIn(0f, 1f)
        shown = clamped
        val mgr = audio
        if (mgr != null) {
            val max = mgr.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val target = (clamped * max).roundToInt().coerceIn(0, max)
            runCatching { mgr.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
        }
    }

    fun release() {
        dragging = false
        shown = readFraction()
    }
}

@Composable
internal fun SkinVolume(block: SkinBlock.Volume, context: SkinContext, modifier: Modifier) {
    val android = LocalContext.current
    val mgr = remember(android) { android.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val volume = remember(mgr) { MusicVolumeController(mgr) }
    LaunchedEffect(volume, context.preview) {
        if (context.preview) return@LaunchedEffect
        while (true) {
            volume.refresh()
            delay(500L)
        }
    }
    val interactive = LocalStyleInteractive.current
    val filled = context.color(block.color)
    val rest = context.color(block.track)
    var dragging by remember { mutableStateOf(false) }
    val thickness by animateDpAsState(
        targetValue = when (block.style) {
            ProgressStyle.Line -> 3.dp
            ProgressStyle.Thick -> 7.dp
            ProgressStyle.Pill -> 14.dp
            ProgressStyle.Thin -> if (dragging) 10.dp else 6.dp
        },
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "skinVolumeThickness",
    )
    val baseHeight = when (block.style) {
        ProgressStyle.Line -> 3.dp
        ProgressStyle.Thick -> 7.dp
        ProgressStyle.Pill -> 14.dp
        ProgressStyle.Thin -> 10.dp
    }
    val muted by remember(volume) { derivedStateOf { volume.shown <= 0f } }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        if (block.icons) {
            Icon(
                imageVector = if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeDown,
                contentDescription = null,
                tint = filled.copy(alpha = filled.alpha * 0.75f),
                modifier = Modifier.size(18.dp),
            )
        }
        Box(
            Modifier
                .weight(1f)
                .height(baseHeight + 20.dp)
                .then(
                    if (context.preview) Modifier else Modifier
                        .pointerInput(volume) {
                            whileStyleInteractive(interactive) {
                                detectTapGestures { offset ->
                                    volume.drag((offset.x / size.width).coerceIn(0f, 1f))
                                    volume.release()
                                }
                            }
                        }
                        .pointerInput(volume) {
                            whileStyleInteractive(interactive) {
                                detectHorizontalDragGestures(
                                    onDragStart = {
                                        dragging = true
                                        volume.drag((it.x / size.width).coerceIn(0f, 1f))
                                    },
                                    onDragEnd = {
                                        dragging = false
                                        volume.release()
                                    },
                                    onDragCancel = {
                                        dragging = false
                                        volume.release()
                                    },
                                ) { change, _ ->
                                    change.consume()
                                    volume.drag((change.position.x / size.width).coerceIn(0f, 1f))
                                }
                            }
                        },
                )
                .drawBehind {
                    val fraction = (if (context.preview) 0.6f else volume.shown).coerceIn(0f, 1f)
                    val stroke = thickness.toPx()
                    val y = size.height / 2f
                    val start = stroke / 2f
                    val end = size.width - stroke / 2f
                    drawLine(rest, Offset(start, y), Offset(end, y), stroke, StrokeCap.Round)
                    if (fraction > 0f) drawLine(filled, Offset(start, y), Offset(start + (end - start) * fraction, y), stroke, StrokeCap.Round)
                },
        )
        if (block.icons) {
            Icon(
                imageVector = Icons.Rounded.VolumeUp,
                contentDescription = null,
                tint = filled.copy(alpha = filled.alpha * 0.75f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
internal fun rememberTargetRunner(context: SkinContext): (SkinTarget) -> Unit {
    val android = LocalContext.current
    val scope = rememberCoroutineScope()
    return remember(android, context.actions, context.skin, context.lockScreen) {
        { target ->
            if (ModuleActionGuard.allowTrigger(context.skin.moduleId)) {
                val runBtn: (ButtonKind) -> Unit = { kind -> runControl(kind, android, context) }
                val openSheet: (SheetKind, String?) -> Unit = { kind, pageId ->
                    if (kind == SheetKind.ModulePage && pageId != null) {
                        ModuleRouteRouter.open(modulePageRoute(context.skin.moduleId, pageId))
                    } else if (kind == SheetKind.Customise) {
                        context.openCustomise()
                    } else {
                        context.actions.onOpenSheet?.invoke(kind)
                    }
                }
                when (target) {
                    is SkinTarget.Control -> runBtn(target.kind)
                    is SkinTarget.Action -> {
                        if (context.lockScreen) {
                            when (val a = target.target) {
                                is ActionTarget.Control -> runBtn(a.kind)
                                is ActionTarget.SetField -> {
                                    val next = a.value ?: if (ModuleManager.fieldValues(context.skin.moduleId)[a.key].equals("true", true)) "false" else "true"
                                    ModuleManager.setField(android, context.skin.moduleId, a.key, next)
                                }
                                else -> Unit
                            }
                            return@remember
                        }
                        openModuleTarget(
                            context = android,
                            target = target.target,
                            song = MusicPlayerState.currentTrack,
                            moduleId = context.skin.moduleId,
                            openRoute = { route ->
                                context.actions.onOpenRoute?.invoke(route) ?: ModuleRouteRouter.open(route)
                            },
                            onOpenSheet = openSheet,
                            onControl = runBtn,
                            onSetField = { key, value ->
                                val next = value ?: if (ModuleManager.fieldValues(context.skin.moduleId)[key].equals("true", true)) "false" else "true"
                                ModuleManager.setField(android, context.skin.moduleId, key, next)
                            },
                            onSetAppSetting = { key, value ->
                                scope.launch { applySafeAppSetting(android, key, value) }
                            },
                        )
                    }
                }
            }
        }
    }
}

internal fun openModuleTarget(
    context: Context,
    target: ActionTarget,
    song: MusicTrack?,
    moduleId: String,
    openRoute: (String) -> Unit,
    onOpenSheet: ((SheetKind, String?) -> Unit)? = null,
    onControl: ((ButtonKind) -> Unit)? = null,
    onSetField: ((key: String, value: String?) -> Unit)? = null,
    onSetAppSetting: ((key: String, value: String?) -> Unit)? = null,
) {
    when (target) {
        is ActionTarget.Link -> {
            val url = fillTrackTemplate(target.template, song, encode = true)
            if (ModuleActionGuard.isSafeFinalUrl(url)) {
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }.onFailure {
                    Toast.makeText(context, "Unable to open link", Toast.LENGTH_SHORT).show()
                }
            }
        }
        is ActionTarget.Page -> openRoute(modulePageRoute(moduleId, target.id))
        is ActionTarget.Search -> openRoute("search:${fillTrackTemplate(target.template, song, encode = false)}")
        is ActionTarget.Sheet -> onOpenSheet?.invoke(target.kind, target.pageId)
        is ActionTarget.Route -> SafeModuleRoutes.sanitize(target.route)?.let(openRoute)
        is ActionTarget.Control -> onControl?.invoke(target.kind)
        is ActionTarget.SetField -> onSetField?.invoke(target.key, target.value)
        is ActionTarget.SetAppSetting -> onSetAppSetting?.invoke(target.key, target.value)
        is ActionTarget.ModuleSheet -> ModuleSheets.open(moduleId, target.id)
    }
}

internal fun modulePageRoute(moduleId: String, pageId: String): String =
    "module_page/${Uri.encode(moduleId)}/${Uri.encode(pageId)}"

private fun fillTrackTemplate(template: String, song: MusicTrack?, encode: Boolean): String {
    fun part(value: String?) = value.orEmpty().let { if (encode) URLEncoder.encode(it, "UTF-8").replace("+", "%20") else it }
    return template
        .replace("{title}", part(song?.title))
        .replace("{artist}", part(song?.artists))
        .replace("{album}", part(song?.album))
        .replace("{id}", part(song?.id))
}

internal fun applySafeAppSetting(context: Context, key: String, value: String?) {
    when (val spec = SafeAppSettings.find(key) ?: return) {
        is SafeAppSettings.Toggle -> {
            val current = spec.read()
            val next = value?.trim()?.lowercase()?.toBooleanStrictOrNull() ?: !current
            spec.write(context, next)
        }
        is SafeAppSettings.Choice -> {
            val wanted = value?.trim()?.lowercase()
            val match = spec.options.firstOrNull { it.first.equals(wanted, ignoreCase = true) }?.first
            if (match != null) {
                spec.write(context, match)
            } else if (spec.options.isNotEmpty()) {
                val cur = spec.read()
                val idx = spec.options.indexOfFirst { it.first.equals(cur, ignoreCase = true) }
                spec.write(context, spec.options[(idx + 1) % spec.options.size].first)
            }
        }
        is SafeAppSettings.Slider -> {
            val parsed = value?.trim()?.toFloatOrNull()?.takeIf { it.isFinite() } ?: return
            spec.write(context, parsed.coerceIn(spec.min, spec.max))
        }
    }
}

private val SafeLockScreenButtons = setOf(
    ButtonKind.PlayPause, ButtonKind.Play, ButtonKind.Pause,
    ButtonKind.Previous, ButtonKind.Next, ButtonKind.Like,
    ButtonKind.Shuffle, ButtonKind.Repeat,
    ButtonKind.Forward, ButtonKind.Rewind, ButtonKind.Forward30, ButtonKind.Rewind30, ButtonKind.Restart,
    ButtonKind.VolumeUp, ButtonKind.VolumeDown, ButtonKind.Mute,
    ButtonKind.Close, ButtonKind.Back, ButtonKind.Unlock,
)

private fun runControl(kind: ButtonKind, android: Context, context: SkinContext) {
    if (context.lockScreen && kind !in SafeLockScreenButtons) return
    val openRoute: (String) -> Unit = { route ->
        context.actions.onOpenRoute?.invoke(route) ?: ModuleRouteRouter.open(route)
    }
    when (kind) {
        ButtonKind.PlayPause, ButtonKind.Play, ButtonKind.Pause -> MusicPlayerState.togglePlayPause()
        ButtonKind.Previous -> MusicPlayerState.skipPrevious()
        ButtonKind.Next -> MusicPlayerState.skipNext()
        ButtonKind.Like, ButtonKind.Library -> MusicPlayerState.currentTrack?.let { MusicPlayerState.toggleFavorite(it) }
        ButtonKind.Shuffle -> MusicPlayerState.toggleShuffle()
        ButtonKind.Repeat -> MusicPlayerState.toggleRepeat()
        ButtonKind.Lyrics -> context.actions.onLyrics?.invoke()
        ButtonKind.Queue -> context.actions.onQueue?.invoke()
        ButtonKind.Forward -> {
            val end = context.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
            MusicPlayerState.seekTo((context.position.positionMs() + SeekStepMs).coerceAtMost(end))
        }
        ButtonKind.Rewind -> MusicPlayerState.seekTo((context.position.positionMs() - SeekStepMs).coerceAtLeast(0L))
        ButtonKind.Forward30 -> {
            val end = context.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
            MusicPlayerState.seekTo((context.position.positionMs() + SeekBigStepMs).coerceAtMost(end))
        }
        ButtonKind.Rewind30 -> MusicPlayerState.seekTo((context.position.positionMs() - SeekBigStepMs).coerceAtLeast(0L))
        ButtonKind.Restart -> MusicPlayerState.seekTo(0L)
        ButtonKind.OtherMenu -> context.actions.onOtherMenu()
        ButtonKind.Artist -> MusicPlayerState.currentTrack?.artistId?.takeIf { it.isNotBlank() }?.let { context.actions.onOpenArtist?.invoke(it) }
        ButtonKind.Album -> MusicPlayerState.currentTrack?.albumId?.takeIf { it.isNotBlank() }?.let { context.actions.onOpenAlbum?.invoke(it) }
        ButtonKind.Menu -> context.openMenu()
        ButtonKind.Customise -> context.openCustomise()
        ButtonKind.EditPlayer -> (context.actions.onEditPlayer ?: context.actions.onCustomize).invoke()
        ButtonKind.Close, ButtonKind.Back, ButtonKind.Unlock -> (context.actions.onClose ?: context.actions.onCollapse)?.invoke()
        ButtonKind.Editor -> context.style.player.editor?.let { openRoute(modulePageRoute(context.skin.moduleId, it)) } ?: context.openCustomise()
        ButtonKind.Equalizer, ButtonKind.AudioLab -> context.actions.onEqualizer?.invoke() ?: openRoute("audio_lab")
        ButtonKind.FloatingLyrics -> Unit
        ButtonKind.VolumeUp -> adjustVolume(android, AudioManager.ADJUST_RAISE)
        ButtonKind.VolumeDown -> adjustVolume(android, AudioManager.ADJUST_LOWER)
        ButtonKind.Mute -> adjustVolume(android, AudioManager.ADJUST_TOGGLE_MUTE)
        ButtonKind.FullVideo -> context.actions.onFullVideo?.invoke()
        ButtonKind.Settings -> openRoute("settings")
        ButtonKind.Search -> openRoute("search")
        ButtonKind.Home -> openRoute("home")
        ButtonKind.Share -> {
            val track = MusicPlayerState.currentTrack ?: return
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "${track.title} — ${track.artists}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { android.startActivity(Intent.createChooser(shareIntent, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        ButtonKind.SleepTimer -> context.actions.onOpenSheet?.invoke(SheetKind.SleepTimer)
        ButtonKind.Output, ButtonKind.Devices -> context.actions.onOpenSheet?.invoke(SheetKind.Output)
        ButtonKind.Speed -> context.actions.onOpenSheet?.invoke(SheetKind.Speed)
        ButtonKind.SongDetails, ButtonKind.StreamInfo -> context.actions.onOpenSheet?.invoke(SheetKind.SongDetails)
        ButtonKind.AddToPlaylist, ButtonKind.CreatePlaylist -> context.actions.onOpenSheet?.invoke(SheetKind.AddToPlaylist)
        ButtonKind.LyricsProvider, ButtonKind.LyricsOffset -> context.actions.onOpenSheet?.invoke(SheetKind.LyricsProvider)
        ButtonKind.LyricsTranslation -> context.actions.onOpenSheet?.invoke(SheetKind.LyricsTranslation)
        ButtonKind.LyricsEditor, ButtonKind.SongEdit -> context.actions.onOpenSheet?.invoke(SheetKind.SongEdit)
        ButtonKind.VideoQuality, ButtonKind.CanvasQuality, ButtonKind.VideoPicker -> context.actions.onOpenSheet?.invoke(SheetKind.VideoQuality)
        ButtonKind.Radio -> MusicPlayerState.currentTrack?.let { MusicPlayerState.playWithRadioQueue(it) }
        ButtonKind.Download, ButtonKind.Pin, ButtonKind.OpenPlayer, ButtonKind.Rotate -> Unit
    }
}

internal fun adjustVolume(context: Context, direction: Int) {
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    runCatching { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI) }
}

internal fun iconForButton(kind: ButtonKind, on: Boolean = false): ImageVector = when (kind) {
    ButtonKind.PlayPause -> if (on) Icons.Rounded.Pause else Icons.Rounded.PlayArrow
    ButtonKind.Play -> Icons.Rounded.PlayArrow
    ButtonKind.Pause -> Icons.Rounded.Pause
    ButtonKind.Previous -> Icons.Rounded.SkipPrevious
    ButtonKind.Next -> Icons.Rounded.SkipNext
    ButtonKind.Like -> if (on) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder
    ButtonKind.Shuffle -> if (on) Icons.Rounded.ShuffleOn else Icons.Rounded.Shuffle
    ButtonKind.Repeat -> if (on) Icons.Rounded.RepeatOn else Icons.Rounded.Repeat
    ButtonKind.Lyrics -> Icons.Rounded.Lyrics
    ButtonKind.Queue -> Icons.Rounded.QueueMusic
    ButtonKind.Forward -> Icons.Rounded.Forward10
    ButtonKind.Forward30 -> Icons.Rounded.Forward30
    ButtonKind.Rewind -> Icons.Rounded.Replay10
    ButtonKind.Rewind30 -> Icons.Rounded.Replay30
    ButtonKind.Restart -> Icons.Rounded.Replay
    ButtonKind.OtherMenu -> Icons.Rounded.MoreVert
    ButtonKind.Artist -> Icons.Rounded.Person
    ButtonKind.Album -> Icons.Rounded.Album
    ButtonKind.Menu -> Icons.Rounded.MoreHoriz
    ButtonKind.Customise, ButtonKind.EditPlayer -> Icons.Rounded.Tune
    ButtonKind.Close -> Icons.Rounded.ExpandMore
    ButtonKind.Editor, ButtonKind.LyricsEditor, ButtonKind.SongEdit -> Icons.Rounded.Edit
    ButtonKind.Equalizer, ButtonKind.AudioLab -> Icons.Rounded.Equalizer
    ButtonKind.FloatingLyrics -> Icons.Rounded.Lyrics
    ButtonKind.Library -> if (on) Icons.Rounded.LibraryAddCheck else Icons.Rounded.LibraryAdd
    ButtonKind.Download -> if (on) Icons.Rounded.DownloadDone else Icons.Rounded.Download
    ButtonKind.Pin -> Icons.Rounded.PushPin
    ButtonKind.Radio -> Icons.Rounded.Radio
    ButtonKind.Share -> Icons.Rounded.Share
    ButtonKind.SleepTimer -> Icons.Rounded.Bedtime
    ButtonKind.Output, ButtonKind.Devices -> Icons.Rounded.CastConnected
    ButtonKind.Speed -> Icons.Rounded.Speed
    ButtonKind.SongDetails, ButtonKind.StreamInfo -> Icons.Rounded.Info
    ButtonKind.AddToPlaylist, ButtonKind.CreatePlaylist -> Icons.Rounded.PlaylistAdd
    ButtonKind.LyricsProvider, ButtonKind.LyricsOffset -> Icons.Rounded.Lyrics
    ButtonKind.LyricsTranslation -> Icons.Rounded.Translate
    ButtonKind.VideoQuality, ButtonKind.CanvasQuality, ButtonKind.VideoPicker, ButtonKind.FullVideo -> Icons.Rounded.PlayArrow
    ButtonKind.VolumeUp -> Icons.Rounded.VolumeUp
    ButtonKind.VolumeDown -> Icons.Rounded.VolumeDown
    ButtonKind.Mute -> Icons.Rounded.VolumeOff
    ButtonKind.OpenPlayer -> Icons.Rounded.ExpandMore
    ButtonKind.Rotate -> Icons.Rounded.ScreenRotation
    ButtonKind.Settings -> Icons.Rounded.Settings
    ButtonKind.Search -> Icons.Rounded.Search
    ButtonKind.Home -> Icons.Rounded.Home
    ButtonKind.Back -> Icons.Rounded.ArrowBack
    ButtonKind.Unlock -> Icons.Rounded.LockOpen
}

private fun iconFor(target: SkinTarget, on: Boolean): ImageVector = when (target) {
    is SkinTarget.Control -> iconForButton(target.kind, on)
    is SkinTarget.Action -> when (val a = target.target) {
        is ActionTarget.Control -> iconForButton(a.kind, on)
        is ActionTarget.Sheet -> iconForSheet(a.kind)
        is ActionTarget.Search -> Icons.Rounded.Search
        is ActionTarget.Route -> Icons.Rounded.ChevronRight
        is ActionTarget.SetField, is ActionTarget.SetAppSetting -> Icons.Rounded.Tune
        is ActionTarget.Link, is ActionTarget.Page, is ActionTarget.ModuleSheet -> Icons.Rounded.Extension
    }
}

internal fun iconForSheet(kind: SheetKind): ImageVector = when (kind) {
    SheetKind.PlayerMenu -> Icons.Rounded.MoreHoriz
    SheetKind.SleepTimer -> Icons.Rounded.Bedtime
    SheetKind.Output, SheetKind.Devices -> Icons.Rounded.CastConnected
    SheetKind.Speed -> Icons.Rounded.Speed
    SheetKind.SongDetails, SheetKind.StreamInfo -> Icons.Rounded.Info
    SheetKind.Share -> Icons.Rounded.Share
    SheetKind.AddToPlaylist, SheetKind.CreatePlaylist -> Icons.Rounded.PlaylistAdd
    SheetKind.LyricsProvider, SheetKind.LyricsOffset -> Icons.Rounded.Lyrics
    SheetKind.LyricsTranslation -> Icons.Rounded.Translate
    SheetKind.LyricsEditor, SheetKind.SongEdit -> Icons.Rounded.Edit
    SheetKind.Customise, SheetKind.EditPlayer -> Icons.Rounded.Tune
    SheetKind.SongMenu, SheetKind.PlaylistMenu -> Icons.Rounded.QueueMusic
    SheetKind.ArtistMenu -> Icons.Rounded.Person
    SheetKind.VideoQuality, SheetKind.CanvasQuality, SheetKind.VideoPicker -> Icons.Rounded.PlayArrow
    SheetKind.ModulePage -> Icons.Rounded.Extension
}

private val ToggleButtons = setOf(
    ButtonKind.Like, ButtonKind.Shuffle, ButtonKind.Repeat, ButtonKind.PlayPause,
    ButtonKind.Library, ButtonKind.Download, ButtonKind.Pin, ButtonKind.FloatingLyrics,
)
private const val SeekStepMs = 10_000L
private const val SeekBigStepMs = 30_000L
