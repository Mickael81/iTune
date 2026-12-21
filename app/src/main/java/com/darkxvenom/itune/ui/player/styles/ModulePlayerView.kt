// Complete declarative player layout engine rendered directly from installed look modules.

package com.darkxvenom.itune.ui.player.styles

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.darkxvenom.itune.audio.AudioEngineManager
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.modules.skin.ActiveSkin
import com.darkxvenom.itune.modules.skin.CoverMedia
import com.darkxvenom.itune.modules.skin.CoverShape
import com.darkxvenom.itune.modules.skin.GradientKind
import com.darkxvenom.itune.modules.skin.LookFont
import com.darkxvenom.itune.modules.skin.LookShapes
import com.darkxvenom.itune.modules.skin.MenuSide
import com.darkxvenom.itune.modules.skin.ModuleSkin
import com.darkxvenom.itune.modules.skin.ModuleStyle
import com.darkxvenom.itune.modules.skin.ProgressStyle
import com.darkxvenom.itune.modules.skin.SkinAlign
import com.darkxvenom.itune.modules.skin.SkinBlock
import com.darkxvenom.itune.modules.skin.SkinColor
import com.darkxvenom.itune.modules.skin.SkinCondition
import com.darkxvenom.itune.modules.skin.SkinFlag
import com.darkxvenom.itune.modules.skin.SkinPictureSource
import com.darkxvenom.itune.modules.skin.SkinPlayer
import com.darkxvenom.itune.modules.skin.SkinSize
import com.darkxvenom.itune.modules.skin.SkinText
import com.darkxvenom.itune.modules.skin.StackAlign
import com.darkxvenom.itune.ui.artist.canvas.CanvasContentMode
import com.darkxvenom.itune.ui.artist.components.LocalReduceDynamicBlur
import com.darkxvenom.itune.ui.artist.components.backdrop.backdrops.LayerBackdrop
import com.darkxvenom.itune.ui.artist.components.backdrop.backdrops.rememberLayerBackdrop
import com.darkxvenom.itune.ui.player.AirBeatsLyricsEntry
import com.darkxvenom.itune.ui.player.AirBeatsLyricsV2Content
import com.darkxvenom.itune.ui.player.SFProDisplay
import com.darkxvenom.itune.ui.player.menu.SkinCustomiseSheet
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import com.darkxvenom.itune.ui.theme.LookTheme
import kotlinx.coroutines.delay

internal fun isModuleStyleId(rawStyle: String): Boolean =
    rawStyle.equals(SettingsStore.PLAYER_STYLE_MODULE, ignoreCase = true) ||
        rawStyle.startsWith("module:", ignoreCase = true)

@Stable
internal class ModuleEditorState(
    val active: () -> Boolean = { false },
) {
    var open by mutableStateOf<String?>(null)
}

internal val LocalModuleEditor = staticCompositionLocalOf<ModuleEditorState?> { null }

@Stable
internal class SkinContext(
    val style: ModuleStyle,
    val tones: StyleTones,
    val accent: Color,
    val coverColor: Color,
    val artwork: String?,
    val trackTitle: String,
    val trackArtist: String,
    val trackAlbum: String,
    val position: LivePosition,
    val lyricsPosition: LivePosition,
    val duration: Long,
    val preview: Boolean,
    val scale: Float,
    val lines: List<AirBeatsLyricsEntry>,
    val lyricClock: LyricClock,
    val queue: SkinQueue?,
    val audio: SkinAudio?,
    val song: SkinSongInfo?,
    val pulse: SkinPulse,
    val live: SkinLive,
    val events: SkinEvents?,
    val backdrop: LayerBackdrop?,
    val lockScreen: Boolean,
    val actions: StyleActions,
    val carousel: (() -> Unit)?,
    val openMenu: () -> Unit,
    val openCustomise: () -> Unit,
) {
    val skin: ModuleSkin get() = style.skin
    val layout: SkinPlayer get() = style.player
    val values: Map<String, String> get() = style.values
    val cover: Color get() = coverColor

    fun color(skinColor: SkinColor): Color = when (skinColor) {
        is SkinColor.Fixed -> skinColor.color
        SkinColor.Ink -> LookTheme.ink ?: tones.ink
        SkinColor.InkSoft -> LookTheme.muted ?: tones.inkSoft
        SkinColor.Played -> tones.played
        SkinColor.Remaining -> tones.remaining
        SkinColor.Chip -> tones.chip
        SkinColor.Cover -> coverColor
        SkinColor.Accent -> LookTheme.accent ?: accent
        is SkinColor.Setting -> parseHexOrNull(values[skinColor.key]) ?: color(skinColor.fallback)
    }

    fun holds(condition: SkinCondition?): Boolean {
        if (condition == null) return true
        val flag = SkinFlag.of(condition.key)
        if (flag != null) {
            val active = when (flag) {
                SkinFlag.Playing -> live.playing
                SkinFlag.Paused -> !live.playing
                SkinFlag.Liked -> live.liked
                SkinFlag.Shuffle -> live.shuffle
                SkinFlag.Repeat -> live.repeat
                SkinFlag.RepeatOne -> live.repeatOne
                SkinFlag.Lyrics -> lines.isNotEmpty()
                SkinFlag.Singing -> live.singing
                SkinFlag.HasNext -> queue?.hasNext ?: MusicPlayerState.hasNextTrack()
                SkinFlag.HasPrev -> queue?.hasPrev ?: MusicPlayerState.hasPreviousTrack()
                SkinFlag.Lossless -> audio?.isLossless == true
                SkinFlag.About -> song?.hasAbout == true
                SkinFlag.Landscape -> false
            }
            return if (condition.negate) !active else active
        }
        return condition.holdsFor(values)
    }
}

private fun parseHexOrNull(raw: String?): Color? {
    val digits = raw?.trim()?.removePrefix("#") ?: return null
    val value = digits.toLongOrNull(16) ?: return null
    return when (digits.length) {
        6 -> Color(0xFF000000L or value)
        8 -> Color(value)
        else -> null
    }
}

@Composable
internal fun rememberSkinContext(
    style: ModuleStyle,
    actions: StyleActions,
    preview: Boolean,
    carousel: (() -> Unit)?,
    values: Map<String, String> = style.values,
    lockScreen: Boolean = false,
    openMenu: () -> Unit,
    openCustomise: () -> Unit,
): SkinContext {
    val layout = style.player
    val snapshot = rememberSkinTrackSnapshot(preview)
    val tones = rememberStyleTones(snapshot.artwork, dynamicColoring = true)
    val position = rememberLivePosition(animated = !preview, active = !preview)
    val lyricsPos = rememberLyricsPosition(position)
    val duration = if (preview) 220_000L else rememberDurationMs()
    val lines = rememberStyleLyricsEntries()
    val clock = rememberLyricClock(lines, lyricsPos)
    val queue = rememberSkinQueue(layout.queue, preview)
    val audio = rememberSkinAudio(layout.audio, preview)
    val songInfo = rememberSkinSongInfo(layout.songInfo, preview)

    val pulse = remember { SkinPulse() }
    val showing = rememberStyleShowing()
    val obscured = LocalAppContentObscured.current
    LaunchedEffect(layout.moves, preview) {
        if (preview) {
            pulse.clear()
            return@LaunchedEffect
        }
        if (!layout.moves) return@LaunchedEffect
        var startNs = 0L
        var lastAudioNs = 0L
        while (true) {
            withFrameMillis { ms ->
                if (!obscured && (showing() || layout.alwaysMoves)) {
                    val nowNs = ms * 1_000_000L
                    if (startNs == 0L) startNs = nowNs
                    val t = (nowNs - startNs) / 1_000_000_000f
                    pulse.time = t
                    pulse.wall = ms / 1000f
                    if (MusicPlayerState.isPlaying) {
                        if (nowNs - lastAudioNs >= 24_000_000L) {
                            lastAudioNs = nowNs
                            val levels = AudioEngineManager.primaryStageLevels()
                            val hasSignal = levels.any { it > 0.01f }
                            if (hasSignal) pulse.update(levels) else pulse.synthesize(t)
                        }
                    } else {
                        pulse.synthesize(t)
                    }
                    pulse.frame++
                }
            }
            if (!MusicPlayerState.isPlaying && !layout.alwaysMoves) delay(16)
        }
    }

    val live = rememberSkinLive(layout.flags, preview, clock)
    val events = rememberSkinEvents(layout.events, pulse, preview, clock)
    val screenW = LocalConfiguration.current.screenWidthDp.toFloat()
    val scale = remember(layout.size, screenW, values) {
        if (layout.size.plain) 1f else layout.size.factor(screenW, values)
    }
    val backdrop = if (!preview && layout.frosted && !LocalReduceDynamicBlur.current && !LookTheme.noBlur) {
        rememberLayerBackdrop()
    } else null

    val resolvedStyle = if (values === style.values) style else remember(style, values) {
        ModuleStyle(style.key, style.skin, style.player, style.playerName, style.variantName, values)
    }

    return remember(
        resolvedStyle, tones, snapshot, position, lyricsPos, duration, preview,
        scale, lines, clock, queue, audio, songInfo, pulse, live, events, backdrop, lockScreen,
    ) {
        SkinContext(
            style = resolvedStyle,
            tones = tones,
            accent = tones.played,
            coverColor = tones.chip,
            artwork = snapshot.artwork,
            trackTitle = snapshot.title,
            trackArtist = snapshot.artist,
            trackAlbum = snapshot.album,
            position = position,
            lyricsPosition = lyricsPos,
            duration = duration,
            preview = preview,
            scale = scale,
            lines = lines,
            lyricClock = clock,
            queue = queue,
            audio = audio,
            song = songInfo,
            pulse = pulse,
            live = live,
            events = events,
            backdrop = backdrop,
            lockScreen = lockScreen,
            actions = actions,
            carousel = carousel,
            openMenu = openMenu,
            openCustomise = openCustomise,
        )
    }
}

@Composable
fun ModulePlayerStyle(
    actions: StyleActions,
    modifier: Modifier = Modifier,
    previewMode: Boolean = false,
) {
    ModulePlayerStyle(
        style = LocalModuleStyle.current ?: ActiveSkin.style,
        actions = actions,
        modifier = modifier,
        previewMode = previewMode,
    )
}

@Composable
fun ModulePlayerStyle(
    style: ModuleStyle?,
    actions: StyleActions,
    modifier: Modifier = Modifier,
    previewMode: Boolean = false,
) {
    if (style == null) {
        FlagshipPreviewCard(secondary = false, modifier = modifier)
        return
    }
    val player = style.player
    var menuOpen by remember { mutableStateOf(false) }
    var customiseOpen by remember { mutableStateOf(false) }
    val surfaceStage = remember(style.key) { SurfaceStage() }

    val context = rememberSkinContext(
        style = style,
        actions = actions,
        preview = previewMode,
        carousel = null,
        openMenu = { menuOpen = !menuOpen },
        openCustomise = { customiseOpen = true },
    )

    CompositionLocalProvider(LocalSurfaceStage provides surfaceStage) {
        Box(modifier.fillMaxSize()) {
            SkinBackdrop(context)

            PlayerFont(style.skin.moduleId) {
                ScaledContent(context.scale) {
                    val topPad = if (previewMode) player.padding else if (player.handle) 40.dp else 12.dp
                    val baseMod = Modifier
                        .fillMaxSize()
                        .then(if (player.scroll && !previewMode) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                        .then(if (previewMode) Modifier else Modifier.statusBarsPadding().navigationBarsPadding())
                        .padding(start = player.padding, end = player.padding, top = topPad, bottom = 16.dp)

                    Column(
                        modifier = baseMod,
                        horizontalAlignment = player.align.horizontal,
                    ) {
                        if (player.header.isNotEmpty()) {
                            SkinHeader(player.header, context)
                            Spacer(Modifier.height(10.dp))
                        }
                        ColumnBlocks(player.blocks, context, grow = !player.scroll)
                    }
                }
            }

            if (!previewMode && surfaceStage.full) {
                SurfaceFullscreenHost(surfaceStage, context)
            }

            if (!previewMode && player.menuButton.side != MenuSide.Hidden) {
                val atStart = player.menuButton.side == MenuSide.Start
                val extras = rememberSkinMenuExtras(context)
                val mb = player.menuButton
                val chevron = ChevronArt(
                    picture = mb.image?.let(style.skin::resolve),
                    pictureOpen = mb.imageOpen?.let(style.skin::resolve),
                    size = mb.size,
                    shape = mb.corner?.let { RoundedCornerShape(it) },
                    tint = mb.color?.let(context::color),
                    scale = mb.imageScale,
                    turns = mb.turns,
                    ring = mb.stroke?.let {
                        androidx.compose.foundation.BorderStroke(
                            it,
                            mb.strokeColor?.let(context::color) ?: Color.White.copy(alpha = 0.25f),
                        )
                    },
                )
                val menuStyle = player.menuStyle ?: ActiveSkin.menuStyle?.menu
                val buttonSize = mb.size ?: 34.dp
                val btnFill = mb.fill?.let(context::color) ?: context.tones.chip
                val btnInk = mb.color?.let(context::color) ?: context.tones.ink
                val btnTones = context.tones.copy(chip = btnFill, ink = btnInk)
                val edgePad = if (player.handle) 42.dp else 14.dp
                if (menuStyle != null) {
                    SkinBubbleMenu(
                        style = menuStyle,
                        context = context,
                        open = menuOpen,
                        onOpenChange = { menuOpen = it },
                        buttonTones = btnTones,
                        atBottom = false,
                        end = 16.dp,
                        edge = edgePad,
                        buttonSize = buttonSize,
                        showButton = true,
                        atStart = atStart,
                        extras = extras,
                        chevron = chevron,
                    )
                } else {
                    StyleMenu(
                        open = menuOpen,
                        onOpenChange = { menuOpen = it },
                        tones = btnTones,
                        actions = actions,
                        atBottom = false,
                        end = 16.dp,
                        edge = edgePad,
                        buttonSize = buttonSize,
                        showButton = true,
                        extras = extras,
                        atStart = atStart,
                        chevron = chevron,
                    )
                }
            }

            if (customiseOpen && !previewMode) {
                SkinCustomiseSheet(
                    onDismiss = { customiseOpen = false },
                    targetStyle = style,
                )
            }

            if (!previewMode) {
                ModuleSheetHost(actions)
            }
        }
    }
}

@Composable
private fun SkinHeader(blocks: List<SkinBlock>, context: SkinContext) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowBlocks(blocks, context)
    }
}

@Composable
internal fun ColumnScope.ColumnBlocks(blocks: List<SkinBlock>, context: SkinContext, grow: Boolean) {
    blocks.forEach { raw ->
        if (!context.holds((raw as? SkinBlock.Styled)?.condition)) return@forEach
        val plain = raw.plain
        val mod = when {
            plain is SkinBlock.Space && plain.grow -> if (grow) Modifier.weight(1f) else Modifier.height(plain.size)
            plain.fillsColumn -> if (grow) Modifier.weight(1f) else Modifier.height(FillHeightWhenScrolling)
            else -> Modifier
        }
        if (plain is SkinBlock.Space) Spacer(mod.height(plain.size)) else Block(raw, context, mod, inRow = false)
    }
}

@Composable
internal fun RowScope.RowBlocks(blocks: List<SkinBlock>, context: SkinContext) {
    blocks.forEach { raw ->
        if (!context.holds((raw as? SkinBlock.Styled)?.condition)) return@forEach
        val plain = raw.plain
        val mod = if (plain is SkinBlock.Space && plain.grow) Modifier.weight(1f) else Modifier
        if (plain is SkinBlock.Space) Spacer(mod.width(plain.size)) else Block(raw, context, mod, inRow = true)
    }
}

private val SkinBlock.plain: SkinBlock
    get() = if (this is SkinBlock.Styled) inner.plain else this

private val SkinBlock.fillsColumn: Boolean
    get() = (this is SkinBlock.Scroll && height == null) ||
        (this is SkinBlock.HostLyrics && height == null) ||
        (this is SkinBlock.HostQueue && height == null)

private val FillHeightWhenScrolling = 360.dp

@Composable
internal fun Block(raw: SkinBlock, context: SkinContext, modifier: Modifier, inRow: Boolean) {
    if (raw is SkinBlock.Styled) {
        if (!context.holds(raw.condition)) return
        val editor = LocalModuleEditor.current
        val motion = rememberBlockMotion(raw, context)
        val styledMod = modifier.skinMotion(raw, motion, context, editor)
        Block(raw.inner, context, styledMod, inRow)
        return
    }
    when (raw) {
        is SkinBlock.Cover -> SkinCover(raw, context, modifier)
        is SkinBlock.Title -> {
            val fill = if (inRow) modifier.textWidth(raw.text) else modifier.fillMaxWidth()
            SkinTextLine(context.trackTitle, raw.text, context, fill)
        }
        is SkinBlock.Artist -> {
            val fill = if (inRow) modifier.textWidth(raw.text) else modifier.fillMaxWidth()
            SkinTextLine(context.trackArtist, raw.text, context, fill)
        }
        is SkinBlock.Album -> {
            if (context.trackAlbum.isNotBlank()) {
                val fill = if (inRow) modifier.textWidth(raw.text) else modifier.fillMaxWidth()
                SkinTextLine(context.trackAlbum, raw.text, context, fill)
            }
        }
        is SkinBlock.Label -> {
            val value = rememberPlayerFields(raw.value, context)
            val resolved = context.audio?.fill(value) ?: value
            val songFilled = context.song?.fill(resolved) ?: resolved
            val fill = if (inRow) modifier.textWidth(raw.text) else modifier.fillMaxWidth()
            SkinTextLine(songFilled, raw.text, context, fill)
        }
        is SkinBlock.Picture -> SkinPicture(raw, context, modifier)
        is SkinBlock.Progress -> SkinProgress(raw, context, modifier)
        is SkinBlock.Volume -> SkinVolume(raw, context, modifier)
        is SkinBlock.Controls -> SkinControls(raw, context, modifier)
        is SkinBlock.Lyrics -> SkinLyricsBlock(raw, context, modifier)
        is SkinBlock.HostLyrics -> SkinHostLyrics(raw, context, modifier)
        is SkinBlock.HostQueue -> SkinHostQueue(raw, context, modifier)
        is SkinBlock.Blur -> SkinBlurBlock(raw, context, modifier)
        is SkinBlock.Box -> SkinBox(raw, context, modifier)
        is SkinBlock.Scroll -> SkinScroll(raw, context, modifier)
        is SkinBlock.Space -> Spacer(modifier.size(raw.size))
        is SkinBlock.Row -> Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(raw.gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RowBlocks(raw.blocks, context)
        }
        is SkinBlock.Column -> Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(raw.gap),
            horizontalAlignment = context.layout.align.horizontal,
        ) {
            ColumnBlocks(raw.blocks, context, grow = false)
        }
        is SkinBlock.Stack -> Box(
            modifier = modifier
                .fillMaxWidth()
                .then(raw.height?.let { Modifier.height(it) } ?: Modifier),
            contentAlignment = raw.align.alignment,
        ) {
            raw.blocks.forEach { child ->
                Block(child, context, Modifier, inRow = false)
            }
        }
        is SkinBlock.Visualizer -> SkinVisualizer(raw, context, modifier)
        is SkinBlock.Button -> SkinButton(raw, context, modifier)
        is SkinBlock.Shape -> SkinShape(raw, context, modifier)
        is SkinBlock.Time -> SkinTime(raw, context, modifier)
        is SkinBlock.Shader -> SkinShaderBlock(raw, context, modifier)
        is SkinBlock.Surface -> SkinSurface(raw, context, modifier)
        is SkinBlock.BottomBar -> SkinBottomBar(raw, context, modifier)
        is SkinBlock.QueueList -> SkinQueueList(raw, context, modifier)
        is SkinBlock.Vector -> SkinVector(raw, context, modifier)
        is SkinBlock.Styled -> Unit
    }
}

@Composable
private fun SkinCover(block: SkinBlock.Cover, context: SkinContext, modifier: Modifier) {
    val android = LocalContext.current
    val effectiveShape = if (LookShapes.square) {
        RectangleShape
    } else when (block.shape) {
        CoverShape.Circle -> CircleShape
        CoverShape.Rounded -> RoundedCornerShape(block.corner)
        CoverShape.Square -> RectangleShape
    }
    val playing = MusicPlayerState.isPlaying && !context.preview
    var spinAngle by remember(block.spin) { mutableFloatStateOf(0f) }
    LaunchedEffect(block.spin, playing, block.spinSpeed) {
        if (!block.spin || !playing) return@LaunchedEffect
        var lastMs = 0L
        while (true) {
            withFrameMillis { ms ->
                if (lastMs > 0L) {
                    val dt = ((ms - lastMs) / 1000f).coerceIn(0f, 0.1f)
                    spinAngle = (spinAngle + dt * DegreesPerSecond * block.spinSpeed) % 360f
                }
                lastMs = ms
            }
        }
    }

    val sizedMod = modifier
        .then(
            when {
                block.width != null && block.height != null -> Modifier.size(block.width, block.height)
                block.width != null -> Modifier.width(block.width).aspectRatio(block.aspect)
                block.height != null -> Modifier.height(block.height).aspectRatio(block.aspect)
                else -> Modifier.fillMaxWidth(block.size).aspectRatio(block.aspect)
            },
        )
        .then(if (block.shadow) Modifier.shadow(18.dp, effectiveShape) else Modifier)
        .clip(effectiveShape)
        .graphicsLayer {
            if (block.spin) rotationZ = spinAngle
        }
        .moduleCoverSlot(if (block.shape == CoverShape.Circle) 999.dp else block.corner, context.preview)

    val scale = if (block.fit) ContentScale.Fit else ContentScale.Crop
    val wantsAnimated = block.media.any { it is CoverMedia.Animated || it is CoverMedia.Video || it is CoverMedia.Auto }
    val loopMedia = block.media.firstOrNull { it is CoverMedia.Loop } as? CoverMedia.Loop

    Box(sizedMod, contentAlignment = Alignment.Center) {
        when {
            loopMedia != null -> {
                val res = remember(context.skin, loopMedia.path) { context.skin.resolve(loopMedia.path) }
                AsyncImage(
                    model = movingPictureRequest(android, res),
                    contentDescription = null,
                    contentScale = scale,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            context.artwork != null -> {
                AsyncImage(
                    model = context.artwork,
                    contentDescription = null,
                    contentScale = scale,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                Box(Modifier.fillMaxSize().background(context.tones.chip), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = context.tones.inkSoft,
                        modifier = Modifier.size(48.dp),
                    )
                }
            }
        }
        if (wantsAnimated && !context.preview) {
            TrackCanvasOverlay(
                isPlaying = MusicPlayerState.isPlaying,
                previewMode = false,
                contentMode = if (block.fit) CanvasContentMode.FIT else CanvasContentMode.FILL,
                modifier = Modifier.fillMaxSize(),
            )
        }
        block.frame?.let { framePath ->
            val resolvedFrame = remember(context.skin, framePath) { context.skin.resolve(framePath) }
            if (resolvedFrame != null) {
                AsyncImage(
                    model = resolvedFrame,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun SkinPicture(block: SkinBlock.Picture, context: SkinContext, modifier: Modifier) {
    val android = LocalContext.current
    val model: Any? = when (val src = block.source) {
        is SkinPictureSource.Asset -> context.skin.resolve(src.path)
        SkinPictureSource.CurrentCover -> context.artwork
        is SkinPictureSource.QueueCover -> context.queue?.itemAt(src.offset)?.thumbnailUrl
    } ?: block.fallback?.let(context.skin::resolve)

    val request = remember(android, model) { movingPictureRequest(android, model) }
    val shape = RoundedCornerShape(block.corner)
    val sizedMod = modifier
        .then(block.width?.let { Modifier.width(it) } ?: Modifier.fillMaxWidth())
        .height(block.height)
        .clip(shape)
    val tintColor = block.tint?.let(context::color)

    if (request != null) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = if (block.fit) ContentScale.Fit else ContentScale.Crop,
            colorFilter = tintColor?.let { ColorFilter.tint(it) },
            modifier = sizedMod,
        )
    } else {
        Spacer(sizedMod.background(context.tones.chip.copy(alpha = 0.25f)))
    }
}

@Composable
private fun SkinProgress(block: SkinBlock.Progress, context: SkinContext, modifier: Modifier) {
    val interactive = LocalStyleInteractive.current
    val filled = context.color(block.color)
    val rest = context.color(block.track)
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val thickness = when (block.style) {
        ProgressStyle.Line -> 3.dp
        ProgressStyle.Thick -> 7.dp
        ProgressStyle.Pill -> 14.dp
        ProgressStyle.Thin -> if (dragging) 10.dp else 5.dp
    }
    val duration = context.duration.coerceAtLeast(1L)
    val playedMs = if (dragging) (dragFraction * duration).toLong() else context.position.positionMs().coerceIn(0L, duration)

    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(thickness + 20.dp)
                .then(
                    if (!block.seek || context.preview) Modifier else Modifier
                        .pointerInput(duration) {
                            whileStyleInteractive(interactive) {
                                detectTapGestures { offset ->
                                    val frac = (offset.x / size.width).coerceIn(0f, 1f)
                                    MusicPlayerState.seekTo((frac * duration).toLong())
                                }
                            }
                        }
                        .pointerInput(duration) {
                            whileStyleInteractive(interactive) {
                                detectHorizontalDragGestures(
                                    onDragStart = { offset ->
                                        dragging = true
                                        dragFraction = (offset.x / size.width).coerceIn(0f, 1f)
                                    },
                                    onDragEnd = {
                                        dragging = false
                                        MusicPlayerState.seekTo((dragFraction * duration).toLong())
                                    },
                                    onDragCancel = { dragging = false },
                                ) { change, _ ->
                                    change.consume()
                                    dragFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                                }
                            }
                        },
                )
                .drawBehind {
                    val frac = if (context.preview) 0.35f else if (dragging) dragFraction else (context.position.positionMs().toFloat() / duration).coerceIn(0f, 1f)
                    val stroke = thickness.toPx()
                    val y = size.height / 2f
                    val start = stroke / 2f
                    val end = size.width - stroke / 2f
                    drawLine(rest, Offset(start, y), Offset(end, y), stroke, StrokeCap.Round)
                    if (frac > 0f) {
                        drawLine(filled, Offset(start, y), Offset(start + (end - start) * frac, y), stroke, StrokeCap.Round)
                    }
                },
        )
        if (block.times) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(makeStyleTimeString(playedMs), color = context.tones.inkSoft, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                val rem = (duration - playedMs).coerceAtLeast(0L)
                Text("-" + makeStyleTimeString(rem), color = context.tones.inkSoft, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun SkinControls(block: SkinBlock.Controls, context: SkinContext, modifier: Modifier) {
    val interactive = LocalStyleInteractive.current
    val playing = if (context.preview) true else MusicPlayerState.isPlaying
    val shuffle = if (context.preview) false else MusicPlayerState.shuffleEnabled
    val repeat = if (context.preview) Player.REPEAT_MODE_OFF else MusicPlayerState.repeatMode
    val iconColor = block.icon?.let(context::color) ?: context.tones.ink
    val chipFill = block.color?.let(context::color) ?: context.tones.chip

    fun run(act: () -> Unit) {
        if (!context.preview && interactive()) act()
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (block.plain) {
            Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = null,
                tint = if (shuffle) context.accent else iconColor.copy(alpha = 0.65f),
                modifier = Modifier.size(block.size * 0.52f).clickable { run { MusicPlayerState.toggleShuffle() } },
            )
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(block.size * 0.72f).clickable { run { MusicPlayerState.skipPrevious() } },
            )
            Icon(
                imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(block.size).clickable { run { MusicPlayerState.togglePlayPause() } },
            )
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(block.size * 0.72f).clickable { run { MusicPlayerState.skipNext() } },
            )
            Icon(
                imageVector = if (repeat == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                contentDescription = null,
                tint = if (repeat != Player.REPEAT_MODE_OFF) context.accent else iconColor.copy(alpha = 0.65f),
                modifier = Modifier.size(block.size * 0.52f).clickable { run { MusicPlayerState.toggleRepeat() } },
            )
        } else {
            val tones = context.tones.copy(chip = chipFill, ink = iconColor)
            StyleCircle(
                icon = Icons.Rounded.Shuffle,
                tones = tones,
                size = block.size * 0.68f,
                active = shuffle,
                onClick = { MusicPlayerState.toggleShuffle() },
            )
            StyleCircle(
                icon = Icons.Rounded.SkipPrevious,
                tones = tones,
                size = block.size * 0.82f,
                onClick = { MusicPlayerState.skipPrevious() },
            )
            StyleCircle(
                icon = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                tones = tones,
                size = block.size,
                active = true,
                onClick = { MusicPlayerState.togglePlayPause() },
            )
            StyleCircle(
                icon = Icons.Rounded.SkipNext,
                tones = tones,
                size = block.size * 0.82f,
                onClick = { MusicPlayerState.skipNext() },
            )
            StyleCircle(
                icon = if (repeat == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                tones = tones,
                size = block.size * 0.68f,
                active = repeat != Player.REPEAT_MODE_OFF,
                onClick = { MusicPlayerState.toggleRepeat() },
            )
        }
    }
}

@Composable
private fun SkinLyricsBlock(block: SkinBlock.Lyrics, context: SkinContext, modifier: Modifier) {
    val lines = context.lines
    val interactive = LocalStyleInteractive.current
    val onSeek: ((Long) -> Unit)? = if (block.seek && !context.preview) {
        { ms -> if (interactive()) MusicPlayerState.seekTo(ms) }
    } else null

    when {
        block.custom != null -> SkinCustomLyrics(lines, block.custom, 1f, context, modifier.fillMaxWidth().height(block.height))
        block.flow -> SkinFlowLyrics(block, lines, context, onSeek, modifier)
        else -> {
            val currentIdx by remember(lines, context.lyricsPosition) {
                derivedStateOf { findActiveStyleLyricIndex(lines, context.lyricsPosition.positionMs()) }
            }
            val currentLine = lines.getOrNull(currentIdx)?.text?.takeIf { it.isNotBlank() } ?: ""
            Box(modifier.fillMaxWidth().height(block.height), contentAlignment = Alignment.CenterStart) {
                Text(
                    text = currentLine,
                    color = block.active?.let(context::color) ?: context.color(block.color),
                    fontSize = block.size,
                    fontWeight = block.weight ?: FontWeight.SemiBold,
                    textAlign = (block.align ?: context.layout.align).textAlign,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun SkinHostLyrics(block: SkinBlock.HostLyrics, context: SkinContext, modifier: Modifier) {
    Box(modifier.fillMaxWidth().heightIn(max = block.height ?: 480.dp).clipToBounds()) {
        if (context.preview) return@Box
        AirBeatsLyricsV2Content(
            lyrics = MusicPlayerState.lyrics,
            sliderPositionProvider = { null },
            onSeek = { MusicPlayerState.seekTo(it) },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun SkinHostQueue(block: SkinBlock.HostQueue, context: SkinContext, modifier: Modifier) {
    val fallbackQueueBlock = SkinBlock.QueueList(
        limit = 30,
        covers = true,
        coverSize = 42.dp,
        corner = 8.dp,
        gap = 8.dp,
        text = SkinText(14.sp, FontWeight.SemiBold, SkinColor.Ink, lines = 1, upper = false, align = null),
        artistColor = SkinColor.InkSoft,
        times = true,
        numbers = false,
        tap = com.darkxvenom.itune.modules.skin.QueueTap.Play,
        height = block.height ?: 360.dp,
        empty = null,
    )
    SkinQueueList(fallbackQueueBlock, context, modifier)
}

@Composable
internal fun SkinScroll(block: SkinBlock.Scroll, context: SkinContext, modifier: Modifier) {
    val state = rememberScrollState()
    val sized = modifier
        .fillMaxWidth()
        .then(block.height?.let { Modifier.height(it) } ?: Modifier.heightIn(max = 1200.dp))
        .clipToBounds()
    if (block.row) {
        Row(
            modifier = sized.widthIn(max = 4800.dp).horizontalScroll(state, enabled = !context.preview).padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(block.gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            block.blocks.forEach { child ->
                if (!context.holds((child as? SkinBlock.Styled)?.condition)) return@forEach
                val plain = child.plain
                if (plain is SkinBlock.Space) Spacer(Modifier.width(plain.size)) else Block(child, context, Modifier, inRow = true)
            }
        }
        return
    }
    Column(
        modifier = sized.verticalScroll(state, enabled = !context.preview),
        verticalArrangement = Arrangement.spacedBy(block.gap),
        horizontalAlignment = context.layout.align.horizontal,
    ) {
        ColumnBlocks(block.blocks, context, grow = false)
    }
}

@Composable
internal fun SkinTextLine(value: String, spec: SkinText, context: SkinContext, modifier: Modifier) {
    val color = context.color(spec.color)
    val align = spec.align ?: context.layout.align
    val text = if (spec.upper) value.uppercase() else value
    val maxLines = if (spec.wrap) Int.MAX_VALUE else spec.lines
    Text(
        text = text,
        color = color,
        fontSize = spec.size,
        fontWeight = spec.weight,
        letterSpacing = if (spec.spacing != 0f) spec.spacing.em else TextStyle.Default.letterSpacing,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        textAlign = align.textAlign,
        modifier = modifier,
    )
}

internal fun Modifier.textWidth(spec: SkinText): Modifier =
    if (spec.align != null) fillMaxWidth() else this

@Composable
internal fun PlayerFont(moduleId: String, content: @Composable () -> Unit) {
    val family = ActiveSkin.playerFont(moduleId) ?: LookFont.family ?: LocalAppFontFamily.current
    CompositionLocalProvider(LocalAppFontFamily provides family) {
        ProvideTextStyle(LocalTextStyle.current.copy(fontFamily = family), content = content)
    }
}

@Composable
internal fun ScaledContent(factor: Float, content: @Composable () -> Unit) {
    if (factor == 1f) {
        content()
        return
    }
    val parent = LocalDensity.current
    val scaled = remember(parent, factor) { Density(parent.density * factor, parent.fontScale * factor) }
    CompositionLocalProvider(LocalDensity provides scaled, content = content)
}

@Composable
internal fun PreviewSkinCard(style: ModuleStyle, modifier: Modifier = Modifier) {
    val config = LocalConfiguration.current
    val screenW = config.screenWidthDp.dp
    val screenH = config.screenHeightDp.dp
    val actions = remember { StyleActions(onOtherMenu = {}, onCustomize = {}) }
    BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val scale = (maxHeight / screenH).coerceAtMost(maxWidth / screenW).coerceAtLeast(0.05f)
        Box(
            Modifier
                .requiredSize(screenW, screenH)
                .graphicsLayer { scaleX = scale; scaleY = scale },
        ) {
            CompositionLocalProvider(LocalModuleStyle provides style) {
                ModulePlayerStyle(style = style, actions = actions, modifier = Modifier.fillMaxSize(), previewMode = true)
            }
        }
    }
}

internal val SkinAlign.textAlign: TextAlign
    get() = when (this) {
        SkinAlign.Start -> TextAlign.Start
        SkinAlign.Center -> TextAlign.Center
        SkinAlign.End -> TextAlign.End
    }

internal val SkinAlign.horizontal: Alignment.Horizontal
    get() = when (this) {
        SkinAlign.Start -> Alignment.Start
        SkinAlign.Center -> Alignment.CenterHorizontally
        SkinAlign.End -> Alignment.End
    }

internal val StackAlign.alignment: Alignment
    get() = when (this) {
        StackAlign.Center -> Alignment.Center
        StackAlign.Top -> Alignment.TopCenter
        StackAlign.Bottom -> Alignment.BottomCenter
        StackAlign.Start -> Alignment.CenterStart
        StackAlign.End -> Alignment.CenterEnd
    }

internal fun GradientKind.brush(colors: List<Color>): Brush = when (this) {
    GradientKind.Vertical -> Brush.verticalGradient(colors)
    GradientKind.Horizontal -> Brush.horizontalGradient(colors)
    GradientKind.Diagonal -> Brush.linearGradient(colors)
    GradientKind.Radial -> Brush.radialGradient(colors)
}

internal fun blockBlur(blurPx: Float): androidx.compose.ui.graphics.RenderEffect? {
    if (blurPx <= 0.5f || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    return RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP).asComposeRenderEffect()
}

private const val DegreesPerSecond = 200f
