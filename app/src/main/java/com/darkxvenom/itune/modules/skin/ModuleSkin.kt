// full declarative skin model for module players, nav bars, mini players, themes, glass, sheets, and takeover pages

package com.darkxvenom.itune.modules.skin

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.modules.security.ModuleSanitizer
import com.darkxvenom.itune.modules.security.ModuleUrlGuard
import java.io.File

enum class SkinBackdropStyle { AMBIENT, APPLE_MUSIC, DARK_GRADIENT, SOLID }

internal fun resolveModulePath(path: String?, files: File?, base: String?): Any? {
    val clean = path?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (clean.startsWith("https://", ignoreCase = true) || clean.startsWith("http://", ignoreCase = true)) {
        return clean.takeIf { ModuleUrlGuard.isSafeRemoteUrl(it) }
    }
    if (clean.startsWith("/") || ".." in clean || '\u0000' in clean || '\\' in clean) return null
    if (files != null && files.isDirectory) {
        val parts = clean.split('/').filter { it.isNotEmpty() }.toTypedArray()
        ModuleSanitizer.safeChild(files, *parts)?.takeIf { it.isFile }?.let { return it }
    }
    if (!base.isNullOrBlank()) {
        val root = base.trimEnd('/') + "/"
        val url = root + clean.trimStart('/')
        if (ModuleUrlGuard.isSafeRemoteUrl(url)) return url
    }
    return null
}

@Immutable
class ModuleSkin(
    val moduleId: String,
    val moduleName: String,
    val players: List<SkinPlayer>,
    val lockScreens: List<SkinPlayer> = emptyList(),
    val font: SkinFont?,
    val pages: List<SkinPage>,
    private val files: File?,
    private val base: String?,
    val actions: List<SkinAction> = emptyList(),
    val glass: SkinGlass? = null,
    val bar: SkinBar? = null,
    val mini: SkinPlayer? = null,
    val miniPill: SkinMiniPill? = null,
    val floating: SkinFloating? = null,
    val sheet: SkinSheetStyle? = null,
    val appBackground: SkinAppBackground? = null,
    val menuStyle: SkinMenuStyle? = null,
    val sheets: List<SkinSheet> = emptyList(),
    val theme: SkinTheme? = null,
) {
    val player: SkinPlayer? get() = players.firstOrNull()

    val restyles: Boolean
        get() = players.isNotEmpty() || lockScreens.isNotEmpty() || font != null || glass != null || bar != null || mini != null ||
            floating != null || sheet != null || appBackground != null || menuStyle != null || theme != null

    val takeovers: List<SkinPage> get() = pages.filter { it.replaces.isNotEmpty() }

    val filesDir: File? get() = files

    fun resolve(path: String?): Any? = resolveModulePath(path, files, base)

    fun fontFile(path: String?): File? = resolve(path) as? File

    val customLyricShaders: Set<String> by lazy {
        val found = mutableSetOf<String>()
        fun walk(p: SkinPlayer) {
            p.all.forEach { block ->
                if (block is SkinBlock.Lyrics) {
                    block.custom?.let { style -> listOfNotNull(style.fill, style.effect).forEach { found += it.file } }
                }
            }
        }
        players.forEach { p -> p.withPages.forEach(::walk); p.variants.forEach { v -> v.player.withPages.forEach(::walk) } }
        lockScreens.forEach { p -> p.withPages.forEach(::walk); p.variants.forEach { v -> v.player.withPages.forEach(::walk) } }
        mini?.let(::walk)
        sheets.forEach { walk(it.layout) }
        found
    }

    val playerShaders: Set<String> by lazy {
        val found = mutableSetOf<String>()
        fun background(b: SkinBackground) {
            if (b is SkinBackground.Shader) found += b.program.file
            if (b is SkinBackground.Live) background(b.fallback)
        }
        fun pageBg(b: PageBackground) {
            if (b is PageBackground.Shader) found += b.program.file
        }
        fun player(p: SkinPlayer) {
            background(p.background)
            p.layers.forEach { background(it.background) }
            p.all.forEach { block ->
                when (block) {
                    is SkinBlock.Shader -> found += block.program.file
                    is SkinBlock.Cover -> block.effect?.let { found += it.file }
                    is SkinBlock.Box -> block.glassConfig?.shader?.let { found += it.file }
                    is SkinBlock.BottomBar -> block.glassConfig?.shader?.let { found += it.file }
                    is SkinBlock.Lyrics -> block.custom?.let { style -> listOfNotNull(style.fill, style.effect).forEach { found += it.file } }
                    else -> Unit
                }
            }
        }
        players.forEach { p ->
            p.withPages.forEach(::player)
            p.variants.forEach { v -> v.player.withPages.forEach(::player) }
        }
        lockScreens.forEach { p ->
            p.withPages.forEach(::player)
            p.variants.forEach { v -> v.player.withPages.forEach(::player) }
        }
        mini?.let(::player)
        sheets.forEach { player(it.layout) }
        bar?.shader?.let { found += it.file }
        theme?.let { found += it.shaderFiles }
        appBackground?.let { bg ->
            pageBg(bg.background)
            bg.layers.forEach { pageBg(it.background) }
        }
        found
    }
}

@Immutable
data class SkinGlassFallback(
    val tint: SkinColor? = null,
    val rim: SkinColor? = null,
    val sheen: Float = 0.08f,
)

@Immutable
data class SkinMiniPill(val height: Dp, val side: Dp)

@Immutable
data class SkinGlass(
    val shader: String,
    val blurDp: Float,
    val marginDp: Float,
    val uniforms: Map<String, Float>,
    val outline: Boolean = true,
    val shadow: Boolean = true,
    val fallback: SkinGlassFallback? = null,
    val bindings: Map<String, String> = emptyMap(),
    val blurKey: String? = null,
    val blurRange: Pair<Float, Float>? = null,
    val blurBy: String? = null,
) {
    fun with(change: GlassChange): SkinGlass =
        copy(blurDp = change.blurDp ?: blurDp, marginDp = change.marginDp ?: marginDp, uniforms = uniforms + change.uniforms)
}

@Immutable
data class GlassChange(val blurDp: Float?, val marginDp: Float?, val uniforms: Map<String, Float>)

@Immutable
sealed interface SkinColor {
    data class Fixed(val color: Color) : SkinColor
    data object Ink : SkinColor
    data object InkSoft : SkinColor
    data object Played : SkinColor
    data object Remaining : SkinColor
    data object Chip : SkinColor
    data object Cover : SkinColor
    data object Accent : SkinColor
    data class Setting(val key: String, val fallback: SkinColor) : SkinColor
}

enum class SkinAlign { Start, Center, End }

@Immutable
data class SkinText(
    val size: TextUnit,
    val weight: FontWeight,
    val color: SkinColor,
    val lines: Int,
    val upper: Boolean,
    val align: SkinAlign?,
    val wrap: Boolean = false,
    val spacing: Float = 0f,
)

@Immutable
data class SkinFont(val regular: String, val bold: String?, val wholeApp: Boolean = false)

@Immutable
data class SkinMenuButton(
    val side: MenuSide,
    val color: SkinColor?,
    val fill: SkinColor?,
    val image: String? = null,
    val imageOpen: String? = null,
    val size: Dp? = null,
    val corner: Dp? = null,
    val imageScale: Float = 0.5f,
    val turns: Boolean = true,
    val stroke: Dp? = null,
    val strokeColor: SkinColor? = null,
)

enum class MenuSide { Start, End, Hidden }

@Immutable
data class SkinPlayer(
    val name: String,
    val background: SkinBackground,
    val dim: Float,
    val padding: Dp,
    val align: SkinAlign,
    val blocks: List<SkinBlock>,
    val layers: List<SkinLayer> = emptyList(),
    val customise: SkinCustomise? = null,
    val menu: List<SkinMenuItem> = emptyList(),
    val menuButton: SkinMenuButton = DefaultMenuButton,
    val header: List<SkinBlock> = emptyList(),
    val scroll: Boolean = false,
    val id: String = "main",
    val variants: List<SkinVariant> = emptyList(),
    val editor: String? = null,
    val size: SkinSize = SkinSize.Plain,
    val edit: List<SkinEditPart> = emptyList(),
    val menuStyle: SkinMenuStyle? = null,
    val handle: Boolean = true,
    val lyricsPage: SkinPlayer? = null,
    val queuePage: SkinPlayer? = null,
) {
    val withPages: List<SkinPlayer> get() = listOfNotNull(this, lyricsPage, queuePage)

    val moves: Boolean get() = layers.any { it.motion != null } || background.drawsShader || blocks.any(SkinBlock::moves) || header.any(SkinBlock::moves)

    val all: List<SkinBlock> by lazy { (header + blocks).flatMap { it.walk() } }

    val flags: Set<SkinFlag> by lazy {
        (all.filterIsInstance<SkinBlock.Styled>().flatMap { styled ->
            listOfNotNull(styled.condition) + styled.states.map { it.condition }
        } + menu.mapNotNull { it.condition }).mapNotNull { SkinFlag.of(it.key) }.toSet()
    }

    val events: Set<SkinEvent> by lazy { all.filterIsInstance<SkinBlock.Styled>().flatMap { s -> s.triggers.map { it.event } }.toSet() }

    val alwaysMoves: Boolean by lazy { all.filterIsInstance<SkinBlock.Styled>().any { s -> s.timelines.any { it.always && it.clock == SkinClock.Time } } }

    val frosted: Boolean by lazy {
        menuStyle?.glass != null || (menuStyle?.backdropBlur ?: 0f) > 0f || all.any {
            it is SkinBlock.Blur ||
                (it is SkinBlock.Box && (it.glass != null || it.glassConfig != null)) ||
                (it is SkinBlock.BottomBar && (it.glass != null || it.glassConfig != null))
        }
    }

    val partIds: Set<String> by lazy { all.mapNotNull { (it as? SkinBlock.Styled)?.part }.toSet() }

    val audio: Boolean by lazy { SkinFlag.Lossless in flags || all.any { it is SkinBlock.Label && SkinAudioField.containsMatchIn(it.value) } }

    val lyrics: Boolean by lazy {
        SkinFlag.Lyrics in flags || SkinFlag.Singing in flags || SkinEvent.Line in events || all.any { block ->
            block is SkinBlock.Lyrics || (block is SkinBlock.Label && SkinLyricField.containsMatchIn(block.value)) ||
                (block is SkinBlock.BottomBar && block.kind == BottomBarKind.Cards) ||
                (block is SkinBlock.Styled && block.timelines.any { it.clock == SkinClock.Line || it.clock == SkinClock.Word })
        }
    }

    val songInfo: Boolean by lazy { SkinFlag.About in flags || all.any { it is SkinBlock.Label && SkinSongInfoField.containsMatchIn(it.value) } }

    val playerFields: Boolean by lazy { all.any { it is SkinBlock.Label && SkinPlayerField.containsMatchIn(it.value) } }

    val queue: Boolean by lazy {
        SkinFlag.HasNext in flags || SkinFlag.HasPrev in flags || all.any { block ->
            block is SkinBlock.QueueList ||
                (block is SkinBlock.BottomBar && block.kind == BottomBarKind.Cards) ||
                (block is SkinBlock.Picture && block.source is SkinPictureSource.QueueCover) ||
                (block is SkinBlock.Label && SkinQueueField.containsMatchIn(block.value))
        }
    }
}

@Immutable
data class SkinEditPart(val id: String, val title: String, val choose: String?, val settings: List<String>, val hold: String?)

@Immutable
data class SkinVariant(val id: String, val name: String, val player: SkinPlayer, val values: Map<String, String>)

val DefaultMenuButton = SkinMenuButton(MenuSide.End, color = null, fill = null)

val SkinAudioField = Regex("""\{(codec|khz|kbps|bits|size|quality|device|volume|cpu)\}""", RegexOption.IGNORE_CASE)
val SkinLyricField = Regex("""\{(line|nextline|prevline|translation|word)\}""", RegexOption.IGNORE_CASE)
val SkinSongInfoField = Regex("""\{(about|genres?|released|year|writers|producers|label)\}""", RegexOption.IGNORE_CASE)
val SkinQueueField = Regex("""\{(next(?:[1-9]|10)?(?:artist|length)?|prev(?:artist|length)?|queue(?:size|position|left|title)?)\}""", RegexOption.IGNORE_CASE)
val SkinPlayerField = Regex("""\{(elapsed|remaining|length|percent|time|clock|date|shortdate|hour|minute|period|next(?:[1-9]|10)?(?:artist|length)?|prev(?:artist|length)?|queue(?:size|position|left|title)?)\}""", RegexOption.IGNORE_CASE)

@Immutable
data class SkinCustomise(val title: String?, val keys: List<String>)

@Immutable
sealed interface SkinTarget {
    data class Control(val kind: ButtonKind) : SkinTarget
    data class Action(val target: ActionTarget) : SkinTarget
}

@Immutable
data class SkinMenuItem(
    val title: String,
    val icon: String?,
    val target: SkinTarget,
    val condition: SkinCondition? = null,
    val accent: SkinColor? = null,
)

@Immutable
sealed interface SkinBackground {
    data class Player(val style: SkinBackdropStyle) : SkinBackground
    data object Tones : SkinBackground
    data class Fill(val colors: List<SkinColor>) : SkinBackground
    data class Picture(val image: String, val blur: Float = 0f, val edgeBlur: Boolean = false) : SkinBackground
    data class CoverBlur(val blur: Float = 40f, val dim: Float = 0.25f) : SkinBackground
    data class Shader(val program: SkinShaderSource, val fallback: SkinBackground) : SkinBackground
    data class Live(val media: List<CoverMedia>, val fallback: SkinBackground) : SkinBackground

    val drawsShader: Boolean get() = this is Shader || (this is Live && fallback is Shader)
}

@Immutable
sealed interface CoverMedia {
    data object Animated : CoverMedia
    data object Video : CoverMedia
    data object Auto : CoverMedia
    data class Loop(val path: String) : CoverMedia
}

@Immutable
data class SkinShaderSource(val file: String, val uniforms: Map<String, Float>)

@Immutable
data class SkinLayer(val background: SkinBackground, val opacity: Float, val motion: SkinMotion?)

@Immutable
data class SkinMotion(val kind: MotionKind, val speed: Float, val amount: Float)

enum class MotionKind { Float, Sway, Breathe, Pulse, Spin, Beat, Drift, Zoom, Shake }

@Immutable
data class SkinEnter(val kind: EnterKind, val delayMs: Int, val durationMs: Int, val eachSong: Boolean, val frames: SkinKeyframes? = null)

enum class EnterKind { Fade, Rise, Drop, Zoom, SlideStart, SlideEnd, Keyframes }

@Immutable
data class SkinCondition(val key: String, val value: String?, val negate: Boolean) {
    fun holdsFor(values: Map<String, String>): Boolean {
        val now = if (key.startsWith("@")) null else values[key]?.trim()
        val matches = if (value == null) !now.isNullOrEmpty() && !now.equals("false", ignoreCase = true) && now != "0" else now.equals(value, ignoreCase = true)
        return matches != negate
    }
}

enum class CoverShape { Square, Rounded, Circle }
enum class ProgressStyle { Line, Thick, Pill, Thin }
enum class VisualizerStyle { Bars, Mirror, Wave, Dots, Ring }

enum class ButtonKind {
    PlayPause, Play, Pause, Previous, Next, Like, Shuffle, Repeat, Lyrics, Queue,
    Forward, Rewind, Forward30, Rewind30, Restart,
    OtherMenu, Artist, Album, Menu, Customise, Close, Editor,
    Equalizer, AudioLab, FloatingLyrics, Library, Download, Pin, Radio, Share,
    SleepTimer, Output, Speed, SongDetails, StreamInfo, AddToPlaylist, CreatePlaylist,
    LyricsProvider, LyricsOffset, LyricsTranslation, LyricsEditor,
    SongEdit, VideoQuality, CanvasQuality, VideoPicker, Devices, EditPlayer,
    VolumeUp, VolumeDown, Mute, OpenPlayer,
    Rotate, FullVideo, Settings, Search, Home, Back, Unlock,
}

enum class ShapeKind { Rect, Circle, Pill, Line }
enum class TimeKind { Elapsed, Remaining, Length }
enum class QueueTap { Play, Queue, None }

@Immutable
sealed interface SkinPictureSource {
    data class Asset(val path: String) : SkinPictureSource
    data object CurrentCover : SkinPictureSource
    data class QueueCover(val offset: Int) : SkinPictureSource
}

enum class BottomBarKind { Cards, Pills, Volume }
enum class StackAlign { Center, Top, Bottom, Start, End }
enum class SurfaceControls { Below, Overlay, None }
enum class SurfaceFit { Stretch, Contain, Cover, Pixel }
enum class SurfaceFullscreen { Button, Start, Off }

object SurfaceOptions {
    const val Controls = "controls"
    const val Fit = "fit"
    const val Aspect = "aspect"
    const val Fullscreen = "fullscreen"
    val Bindable = setOf(Controls, Fit, Aspect, Fullscreen)

    fun controls(raw: String?): SurfaceControls? = when (raw?.trim()?.lowercase()) {
        "below", "under", "true" -> SurfaceControls.Below
        "overlay", "over" -> SurfaceControls.Overlay
        "none", "off", "false", "hidden" -> SurfaceControls.None
        else -> null
    }

    fun fit(raw: String?): SurfaceFit? = when (raw?.trim()?.lowercase()) {
        "stretch", "fill" -> SurfaceFit.Stretch
        "contain", "fit", "letterbox" -> SurfaceFit.Contain
        "cover", "crop", "zoom" -> SurfaceFit.Cover
        "pixel", "integer", "sharp" -> SurfaceFit.Pixel
        else -> null
    }

    fun fullscreen(raw: String?): SurfaceFullscreen? = when (raw?.trim()?.lowercase()) {
        "button", "true", "on" -> SurfaceFullscreen.Button
        "start", "always" -> SurfaceFullscreen.Start
        "off", "false", "none" -> SurfaceFullscreen.Off
        else -> null
    }

    fun aspect(raw: String?): SurfaceAspect? {
        val text = raw?.trim()?.lowercase() ?: return null
        when (text) {
            "frame", "native", "source" -> return SurfaceAspect(ratio = null, fill = false)
            "fill", "full", "screen" -> return SurfaceAspect(ratio = null, fill = true)
        }
        val sides = text.split(':', '/', 'x')
        val ratio = if (sides.size == 2) {
            val w = sides[0].trim().toFloatOrNull()
            val h = sides[1].trim().toFloatOrNull()
            if (w != null && h != null && h > 0f) w / h else null
        } else {
            text.toFloatOrNull()
        }
        return ratio?.takeIf { it.isFinite() && it > 0f }?.let { SurfaceAspect(it.coerceIn(0.25f, 4f), fill = false) }
    }
}

@Immutable
data class SurfaceAspect(val ratio: Float?, val fill: Boolean)

enum class GradientKind { Vertical, Horizontal, Diagonal, Radial }

@Immutable
sealed interface SkinBlock {
    data class Cover(
        val shape: CoverShape,
        val corner: Dp,
        val size: Float,
        val spin: Boolean,
        val frame: String?,
        val shadow: Boolean,
        val spinSpeed: Float = 1f,
        val width: Dp? = null,
        val height: Dp? = null,
        val aspect: Float = 1f,
        val fit: Boolean = false,
        val media: List<CoverMedia> = emptyList(),
        val effect: SkinShaderSource? = null,
        val bleed: Boolean = false,
    ) : SkinBlock
    data class Title(val text: SkinText) : SkinBlock
    data class Artist(val text: SkinText) : SkinBlock
    data class Album(val text: SkinText) : SkinBlock
    data class Label(val value: String, val text: SkinText) : SkinBlock
    data class Picture(
        val image: String,
        val width: Dp?,
        val height: Dp,
        val corner: Dp,
        val fit: Boolean = false,
        val tint: SkinColor? = null,
        val source: SkinPictureSource = SkinPictureSource.Asset(image),
        val fallback: String? = null,
    ) : SkinBlock
    data class Progress(val style: ProgressStyle, val color: SkinColor, val track: SkinColor, val times: Boolean, val seek: Boolean) : SkinBlock
    data class Volume(val style: ProgressStyle, val color: SkinColor, val track: SkinColor, val icons: Boolean) : SkinBlock
    data class Controls(val size: Dp, val plain: Boolean, val color: SkinColor?, val icon: SkinColor?) : SkinBlock
    data class Lyrics(
        val height: Dp,
        val size: TextUnit,
        val color: SkinColor,
        val flow: Boolean = false,
        val active: SkinColor? = null,
        val prefix: String = "",
        val align: SkinAlign? = null,
        val custom: SkinLyricStyle? = null,
        val blur: Float = 0f,
        val pastBlur: Float? = null,
        val nextBlur: Float? = null,
        val edgeFade: Boolean = true,
        val gap: Dp = 6.dp,
        val weight: FontWeight? = null,
        val activeScale: Float = 1.06f,
        val pastOpacity: Float = 0.35f,
        val nextOpacity: Float = 0.6f,
        val linesAbove: Int = 1,
        val sweep: Boolean = false,
        val translation: Boolean = false,
        val seek: Boolean = false,
        val terminal: Boolean = false,
        val timestamps: Boolean = false,
        val cursor: Boolean = false,
        val activeFill: SkinColor? = null,
        val activeInk: SkinColor? = null,
    ) : SkinBlock
    data class Blur(
        val radius: Float,
        val direction: SkinBlurDirection? = null,
        val ramp: Float = 1f,
        val colors: List<SkinColor> = emptyList(),
        val width: Dp? = null,
        val height: Dp = 96.dp,
        val corner: Dp = 0.dp,
        val bleed: Boolean = true,
        val steps: Int = 5,
    ) : SkinBlock
    data class Space(val size: Dp, val grow: Boolean) : SkinBlock
    data class Row(val blocks: List<SkinBlock>, val gap: Dp) : SkinBlock
    data class Column(val blocks: List<SkinBlock>, val gap: Dp) : SkinBlock
    data class Stack(val blocks: List<SkinBlock>, val align: StackAlign, val height: Dp?) : SkinBlock
    data class Visualizer(val style: VisualizerStyle, val count: Int, val height: Dp, val color: SkinColor, val fill: Float, val round: Boolean) : SkinBlock
    data class Button(val target: SkinTarget, val size: Dp, val color: SkinColor?, val fill: SkinColor?, val image: String?, val imageOn: String?) : SkinBlock
    data class Shape(val kind: ShapeKind, val width: Dp?, val height: Dp, val colors: List<SkinColor>, val corner: Dp, val stroke: Dp?) : SkinBlock
    data class Time(val kind: TimeKind, val text: SkinText) : SkinBlock
    data class Shader(val program: SkinShaderSource, val width: Dp?, val height: Dp, val corner: Dp, val fallback: SkinColor?) : SkinBlock
    data class Surface(
        val asset: String? = null,
        val extras: List<String> = emptyList(),
        val title: String? = null,
        val width: Dp? = null,
        val height: Dp? = null,
        val aspect: SurfaceAspect = SurfaceAspect(4f / 3f, fill = false),
        val corner: Dp = 12.dp,
        val controls: SurfaceControls = SurfaceControls.Below,
        val crisp: Boolean = true,
        val accent: SkinColor? = null,
        val fit: SurfaceFit? = null,
        val fullscreen: SurfaceFullscreen = SurfaceFullscreen.Button,
        val bound: Map<String, String> = emptyMap(),
    ) : SkinBlock {
        val fitting: SurfaceFit get() = fit ?: if (aspect.fill) SurfaceFit.Contain else SurfaceFit.Stretch
        fun with(values: Map<String, String>): Surface {
            if (bound.isEmpty()) return this
            fun read(field: String) = bound[field]?.let(values::get)
            return copy(
                controls = SurfaceOptions.controls(read(SurfaceOptions.Controls)) ?: controls,
                aspect = SurfaceOptions.aspect(read(SurfaceOptions.Aspect)) ?: aspect,
                fit = SurfaceOptions.fit(read(SurfaceOptions.Fit)) ?: fit,
                fullscreen = SurfaceOptions.fullscreen(read(SurfaceOptions.Fullscreen)) ?: fullscreen,
            )
        }
    }
    data class BottomBar(
        val kind: BottomBarKind,
        val height: Dp,
        val corner: Dp,
        val fill: List<SkinColor>,
        val glass: Float?,
        val color: SkinColor?,
        val gap: Dp,
        val glassConfig: SkinGlassConfig? = null,
    ) : SkinBlock
    data class QueueList(
        val limit: Int,
        val covers: Boolean,
        val coverSize: Dp,
        val corner: Dp,
        val gap: Dp,
        val text: SkinText,
        val artistColor: SkinColor,
        val times: Boolean,
        val numbers: Boolean,
        val tap: QueueTap,
        val height: Dp?,
        val empty: String?,
        val tree: Boolean = false,
        val showCurrent: Boolean = false,
        val showHistory: Boolean = false,
        val collapsible: Boolean = true,
        val reorder: Boolean = false,
        val remove: Boolean = false,
    ) : SkinBlock
    data class Box(
        val blocks: List<SkinBlock>,
        val row: Boolean,
        val gap: Dp,
        val padding: Dp,
        val corner: Dp,
        val fill: List<SkinColor>,
        val gradient: GradientKind,
        val stroke: Dp?,
        val strokeColor: SkinColor,
        val glass: Float?,
        val width: Dp?,
        val height: Dp?,
        val shadow: Boolean,
        val target: SkinTarget? = null,
        val glassConfig: SkinGlassConfig? = null,
    ) : SkinBlock
    data class Scroll(val blocks: List<SkinBlock>, val gap: Dp, val height: Dp?, val row: Boolean) : SkinBlock
    data class HostLyrics(val height: Dp?, val header: Boolean) : SkinBlock
    data class HostQueue(val height: Dp?, val header: Boolean) : SkinBlock
    data class Vector(
        val data: String,
        val viewWidth: Float,
        val viewHeight: Float,
        val width: Dp?,
        val height: Dp,
        val fill: List<SkinColor>,
        val stroke: Dp?,
        val strokeColor: SkinColor?,
    ) : SkinBlock
    data class Styled(
        val inner: SkinBlock,
        val motions: List<SkinMotion>,
        val enter: SkinEnter?,
        val condition: SkinCondition?,
        val opacity: Float,
        val x: Dp,
        val y: Dp,
        val rotate: Float,
        val scale: Float = 1f,
        val blur: Float = 0f,
        val originX: Float = 0.5f,
        val originY: Float = 0.5f,
        val timelines: List<SkinTimeline> = emptyList(),
        val states: List<SkinState> = emptyList(),
        val transition: SkinTransition? = null,
        val triggers: List<SkinTrigger> = emptyList(),
        val part: String? = null,
    ) : SkinBlock

    val moves: Boolean
        get() = when (this) {
            is Styled -> motions.isNotEmpty() || timelines.isNotEmpty() || inner.moves
            is Visualizer, is Shader -> true
            is Lyrics -> custom != null && (custom.fill != null || custom.effect != null)
            is Row -> blocks.any { it.moves }
            is Column -> blocks.any { it.moves }
            is Stack -> blocks.any { it.moves }
            is Box -> blocks.any { it.moves }
            is Scroll -> blocks.any { it.moves }
            else -> false
        }

    fun walk(): List<SkinBlock> = listOf(this) + when (this) {
        is Styled -> inner.walk()
        is Row -> blocks.flatMap { it.walk() }
        is Column -> blocks.flatMap { it.walk() }
        is Stack -> blocks.flatMap { it.walk() }
        is Box -> blocks.flatMap { it.walk() }
        is Scroll -> blocks.flatMap { it.walk() }
        else -> emptyList()
    }
}

enum class SheetLook { Host, Own }

@Immutable
data class SkinSheet(
    val id: String,
    val look: SheetLook,
    val layout: SkinPlayer,
    val height: Float?,
    val corner: Dp,
    val dim: Float,
    val handle: Boolean,
)

@Immutable
data class SkinPage(
    val id: String,
    val title: String,
    val blocks: List<PageBlock>,
    val inSettings: Boolean = false,
    val subtitle: String? = null,
    val icon: String? = null,
    val background: PageBackground? = null,
    val replaces: List<String> = emptyList(),
    val condition: SkinCondition? = null,
    val size: SkinSize = SkinSize.Plain,
    val header: Boolean = true,
    val layers: List<PageBgLayer> = emptyList(),
    val edgeToEdge: Boolean = false,
) {
    val frosted: Boolean get() = allBlocks.any { block ->
        when (block) {
            is PageBlock.Card -> block.glass != null
            is PageBlock.Blur -> true
            is PageBlock.Songs -> block.glass != null
            is PageBlock.NowPlaying -> block.glass != null
            is PageBlock.ActionButton -> block.glass != null
            is PageBlock.SettingsSearch -> block.glass != null
            is PageBlock.SettingsCategories -> block.glass != null
            is PageBlock.AppSetting -> block.glass != null
            is PageBlock.SettingsLink -> block.glass != null
            is PageBlock.ModuleSettingsPages -> block.glass != null
            is PageBlock.SearchBar -> block.glass != null
            is PageBlock.Stats -> block.glass != null
            is PageBlock.Tabs -> block.glass != null
            else -> false
        }
    }

    val allBlocks: List<PageBlock> by lazy { blocks.flatMap { it.walk() } }
}

@Immutable
sealed interface PageBackground {
    data class Fill(val colors: List<SkinColor>, val gradient: GradientKind = GradientKind.Vertical) : PageBackground
    data class Picture(val image: String, val blur: Float, val dim: Float) : PageBackground
    data class SubjectCover(val blur: Float = 36f, val dim: Float = 0.45f) : PageBackground
    data class PlayingCover(val blur: Float = 36f, val dim: Float = 0.45f) : PageBackground
    data class Ambient(val dim: Float = 0.3f) : PageBackground
    data class SubjectPalette(val wash: Float = 0.85f) : PageBackground
    data class Shader(val program: SkinShaderSource, val fallback: List<SkinColor>) : PageBackground
}

@Immutable
sealed interface PageBlock {
    data class Heading(val text: String) : PageBlock
    data class Paragraph(val text: String) : PageBlock
    data class Picture(val image: String, val height: Dp, val corner: Dp) : PageBlock
    data class Button(val text: String, val link: String) : PageBlock
    data object Divider : PageBlock
    data class Space(val size: Dp) : PageBlock
    data class Song(val id: String, val title: String, val artist: String?) : PageBlock
    data class Playlist(val id: String, val title: String, val subtitle: String?) : PageBlock
    data class Album(val id: String, val title: String, val subtitle: String?) : PageBlock
    data class Artist(val id: String, val title: String) : PageBlock
    data class Search(val query: String, val title: String) : PageBlock
    data class Setting(val key: String, val style: String = "default") : PageBlock
    data class Card(
        val blocks: List<PageBlock>,
        val colors: List<SkinColor>,
        val glass: Float?,
        val corner: Dp,
        val padding: Dp,
        val progressive: SkinBlurDirection? = null,
        val stroke: Dp? = null,
        val strokeColor: SkinColor? = null,
        val target: ActionTarget? = null,
    ) : PageBlock
    data class Shader(val program: SkinShaderSource, val height: Dp, val corner: Dp, val fallback: SkinColor?) : PageBlock
    data class Cover(val height: Dp, val corner: Dp, val circle: Boolean) : PageBlock
    data class Songs(
        val limit: Int,
        val numbers: Boolean,
        val covers: Boolean,
        val corner: Dp,
        val source: SongSource = SongSource.Subject,
        val layout: MediaListLayout = MediaListLayout.List,
        val searchable: Boolean = false,
        val showMenu: Boolean = true,
        val empty: String? = null,
        val glass: Float? = null,
        val cleanDividers: Boolean = false,
    ) : PageBlock
    data class Control(val text: String, val kind: PageControl, val filled: Boolean) : PageBlock
    data class Player(val height: Dp, val corner: Dp) : PageBlock
    data object Styles : PageBlock
    data class Conditional(val inner: PageBlock, val condition: SkinCondition) : PageBlock
    data class Blur(
        val radius: Float,
        val direction: SkinBlurDirection? = null,
        val ramp: Float = 1f,
        val colors: List<SkinColor> = emptyList(),
        val height: Dp = 80.dp,
        val corner: Dp = 20.dp,
        val steps: Int = 5,
    ) : PageBlock
    data class Row(val blocks: List<PageBlock>, val gap: Dp = 10.dp) : PageBlock
    data class Column(val blocks: List<PageBlock>, val gap: Dp = 10.dp) : PageBlock
    data class Stack(val blocks: List<PageBlock>, val align: StackAlign = StackAlign.Center, val height: Dp? = null) : PageBlock
    data class ArtistBanner(
        val artistId: String? = null,
        val height: Dp = 320.dp,
        val corner: Dp = 24.dp,
        val edgeBlur: Boolean = true,
        val motion: Boolean = true,
        val showAvatar: Boolean = true,
        val showLogo: Boolean = true,
        val showStats: Boolean = true,
        val showActions: Boolean = true,
        val scrim: Float = 0.25f,
    ) : PageBlock
    data class Bio(val maxLines: Int = 4, val expandable: Boolean = true, val title: String? = null) : PageBlock
    data class Playlists(
        val source: PlaylistSource = PlaylistSource.Library,
        val layout: MediaListLayout = MediaListLayout.List,
        val limit: Int = 30,
        val columns: Int = 2,
        val covers: Boolean = true,
        val corner: Dp = 14.dp,
        val showCount: Boolean = true,
        val showMenu: Boolean = true,
        val empty: String? = null,
    ) : PageBlock
    data class Albums(
        val source: MediaSource = MediaSource.Subject,
        val layout: MediaListLayout = MediaListLayout.Row,
        val limit: Int = 20,
        val columns: Int = 2,
        val corner: Dp = 14.dp,
        val showMenu: Boolean = true,
        val empty: String? = null,
        val cards: Boolean = true,
    ) : PageBlock
    data class Artists(
        val source: MediaSource = MediaSource.Subject,
        val layout: MediaListLayout = MediaListLayout.Row,
        val limit: Int = 20,
        val columns: Int = 3,
        val empty: String? = null,
    ) : PageBlock
    data class NowPlaying(
        val glass: Float? = null,
        val corner: Dp = 22.dp,
        val showControls: Boolean = true,
        val showLyrics: Boolean = false,
    ) : PageBlock
    data class Lyrics(
        val height: Dp = 200.dp,
        val size: TextUnit = 15.sp,
        val color: SkinColor = SkinColor.Ink,
        val active: SkinColor? = null,
        val blur: Float = 0f,
        val sweep: Boolean = true,
        val seek: Boolean = true,
        val flow: Boolean = true,
        val translation: Boolean = false,
    ) : PageBlock
    data class ActionButton(
        val text: String,
        val target: ActionTarget,
        val icon: String? = null,
        val filled: Boolean = true,
        val colors: List<SkinColor> = emptyList(),
        val corner: Dp = 24.dp,
        val glass: Float? = null,
    ) : PageBlock
    data class SettingsSearch(
        val placeholder: String? = null,
        val glass: Float? = null,
        val corner: Dp = 22.dp,
    ) : PageBlock
    data class SettingsCategories(
        val layout: MediaListLayout = MediaListLayout.List,
        val categories: List<String> = emptyList(),
        val columns: Int = 2,
        val glass: Float? = null,
        val colors: List<SkinColor> = emptyList(),
        val corner: Dp = 22.dp,
    ) : PageBlock
    data class AppSetting(
        val settingKey: String? = null,
        val category: String? = null,
        val glass: Float? = null,
        val corner: Dp = 20.dp,
    ) : PageBlock
    data class SettingsLink(
        val target: String,
        val title: String? = null,
        val subtitle: String? = null,
        val icon: String? = null,
        val glass: Float? = null,
        val corner: Dp = 22.dp,
    ) : PageBlock
    data class ModuleSettingsPages(
        val glass: Float? = null,
        val corner: Dp = 22.dp,
    ) : PageBlock
    data class SearchBar(
        val placeholder: String? = null,
        val glass: Float? = null,
        val corner: Dp = 24.dp,
    ) : PageBlock
    data class SpeedDial(
        val layout: MediaListLayout = MediaListLayout.Grid,
        val columns: Int = 3,
        val limit: Int = 9,
        val corner: Dp = 14.dp,
        val empty: String? = null,
    ) : PageBlock
    data class Stats(
        val glass: Float? = null,
        val corner: Dp = 22.dp,
        val showLibrary: Boolean = true,
    ) : PageBlock
    data class Tabs(
        val settingKey: String,
        val items: List<Pair<String, String>>,
        val glass: Float? = null,
        val corner: Dp = 20.dp,
    ) : PageBlock
    data class HomeFeed(
        val heroFirst: Boolean = true,
        val quickPicksRows: Int = 4,
        val showChips: Boolean = true,
        val showMoods: Boolean = true,
        val cardWidth: Dp = 150.dp,
        val cardCorner: Dp = 12.dp,
        val hideTopPicksKey: String? = null,
        val hideRecentsKey: String? = null,
        val hideMoodsKey: String? = null,
        val hideVideosKey: String? = null,
        val labels: Map<String, String> = emptyMap(),
    ) : PageBlock
    data class ExploreGrid(
        val columns: Int = 2,
        val corner: Dp = 18.dp,
        val aspect: Float = 1.72f,
        val showNewReleases: Boolean = true,
        val cardWidth: Dp = 150.dp,
        val labels: Map<String, String> = emptyMap(),
    ) : PageBlock
    data class SearchLive(
        val placeholder: String? = null,
        val corner: Dp = 22.dp,
        val glass: Boolean = true,
        val showSourceSwitcher: Boolean = true,
        val showFilters: Boolean = true,
        val showHistory: Boolean = true,
        val labels: Map<String, String> = emptyMap(),
    ) : PageBlock
    data class FloatingBar(
        val title: String? = null,
        val showBack: Boolean = false,
        val actions: List<String> = emptyList(),
    ) : PageBlock
    data class DetailHeader(
        val fullBleedKey: String? = null,
        val showAbout: Boolean = true,
        val showBookmark: Boolean = true,
        val showDownload: Boolean = true,
        val showSearchFilter: Boolean = true,
        val labels: Map<String, String> = emptyMap(),
    ) : PageBlock
    data class ArtistShowcase(
        val motion: Boolean = true,
        val showLatestRelease: Boolean = true,
        val showBio: Boolean = true,
        val showStats: Boolean = true,
        val labels: Map<String, String> = emptyMap(),
    ) : PageBlock
    data class LibraryLinks(
        val items: List<String> = listOf("playlists", "artists", "albums", "songs", "downloaded"),
        val labels: Map<String, String> = emptyMap(),
    ) : PageBlock

    fun walk(): List<PageBlock> = listOf(this) + when (this) {
        is Conditional -> inner.walk()
        is Card -> blocks.flatMap { it.walk() }
        is Row -> blocks.flatMap { it.walk() }
        is Column -> blocks.flatMap { it.walk() }
        is Stack -> blocks.flatMap { it.walk() }
        else -> emptyList()
    }
}

enum class PageControl { Play, Shuffle, Original, UsePlayer }

@Immutable
data class SkinAction(
    val title: String,
    val icon: String?,
    val target: ActionTarget,
)

@Immutable
sealed interface ActionTarget {
    data class Link(val template: String) : ActionTarget
    data class Page(val id: String) : ActionTarget
    data class Search(val template: String) : ActionTarget
    data class Sheet(val kind: SheetKind, val pageId: String? = null) : ActionTarget
    data class Route(val route: String) : ActionTarget
    data class Control(val kind: ButtonKind) : ActionTarget
    data class SetField(val key: String, val value: String? = null) : ActionTarget
    data class SetAppSetting(val key: String, val value: String? = null) : ActionTarget
    data class ModuleSheet(val id: String) : ActionTarget
}
