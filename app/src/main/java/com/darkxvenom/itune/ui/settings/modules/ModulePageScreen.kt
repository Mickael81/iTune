// Renders declarative SkinPage layouts, interactive settings/feed/explore/search blocks,
// and standalone module page overlays triggered from ModuleOptions or navigation actions.

package com.darkxvenom.itune.ui.settings.modules

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.darkxvenom.itune.R
import com.darkxvenom.itune.audio.AudioEngineManager
import com.darkxvenom.itune.backend.MoodsAndGenresCatalog
import com.darkxvenom.itune.backend.MusicArtist
import com.darkxvenom.itune.backend.MusicBackend
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.MusicPlaylistRef
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.backend.NewReleaseAlbum
import com.darkxvenom.itune.backend.UnifiedSearchResults
import com.darkxvenom.itune.data.library.HomeDiscoveryRepository
import com.darkxvenom.itune.data.library.LibraryStore
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.modules.FieldKind
import com.darkxvenom.itune.modules.ModuleEntry
import com.darkxvenom.itune.modules.ModuleManager
import com.darkxvenom.itune.modules.security.ModuleActionGuard
import com.darkxvenom.itune.modules.security.SafeAppSettings
import com.darkxvenom.itune.modules.skin.ActiveSkin
import com.darkxvenom.itune.modules.skin.MediaListLayout
import com.darkxvenom.itune.modules.skin.MediaSource
import com.darkxvenom.itune.modules.skin.ModuleSkin
import com.darkxvenom.itune.modules.skin.PageBlock
import com.darkxvenom.itune.modules.skin.PageControl
import com.darkxvenom.itune.modules.skin.PlaylistSource
import com.darkxvenom.itune.modules.skin.SheetKind
import com.darkxvenom.itune.modules.skin.SkinColor
import com.darkxvenom.itune.modules.skin.SkinPage
import com.darkxvenom.itune.modules.skin.SkinProgram
import com.darkxvenom.itune.modules.skin.SongSource
import com.darkxvenom.itune.modules.skin.parseHexColor
import com.darkxvenom.itune.ui.artist.components.LocalReduceDynamicBlur
import com.darkxvenom.itune.ui.artist.components.backdrop.backdrops.LayerBackdrop
import com.darkxvenom.itune.ui.artist.components.backdrop.backdrops.layerBackdrop
import com.darkxvenom.itune.ui.artist.components.backdrop.backdrops.rememberLayerBackdrop
import com.darkxvenom.itune.ui.artist.components.frostedBarGlass
import com.darkxvenom.itune.ui.components.asAgslPaintShader
import com.darkxvenom.itune.ui.components.setAgslColorUniform
import com.darkxvenom.itune.ui.components.setAgslUniform
import com.darkxvenom.itune.ui.player.SFProDisplay
import com.darkxvenom.itune.ui.player.styles.FlowLyricsView
import com.darkxvenom.itune.ui.player.styles.LocalModuleStyle
import com.darkxvenom.itune.ui.player.styles.ModulePlayerStyle
import com.darkxvenom.itune.ui.player.styles.ScaledContent
import com.darkxvenom.itune.ui.player.styles.StyleActions
import com.darkxvenom.itune.ui.player.styles.alignment
import com.darkxvenom.itune.ui.player.styles.makeStyleTimeString
import com.darkxvenom.itune.ui.player.styles.modulePageRoute
import com.darkxvenom.itune.ui.player.styles.movingPictureRequest
import com.darkxvenom.itune.ui.player.styles.openModuleTarget
import com.darkxvenom.itune.ui.player.styles.rememberLivePosition
import com.darkxvenom.itune.ui.player.styles.rememberLyricClock
import com.darkxvenom.itune.ui.player.styles.rememberStyleLyricsEntries
import com.darkxvenom.itune.ui.theme.LookTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class PageSubject(
    val title: String = "",
    val subtitle: String = "",
    val cover: String? = null,
    val songs: List<MusicTrack> = emptyList(),
    val args: Map<String, String> = emptyMap(),
    val description: String? = null,
) {
    companion object {
        val None = PageSubject()
    }
}

internal class PageContext(
    val entry: ModuleEntry,
    val skin: ModuleSkin,
    val onField: (String, String) -> Unit,
    val subject: PageSubject,
    val onOriginal: (() -> Unit)?,
    val onBack: (() -> Unit)?,
    val onNavigateRoute: (String) -> Unit,
) {
    fun resolveColor(c: SkinColor, fallback: Color = Color.White): Color = when (c) {
        is SkinColor.Fixed -> c.color
        SkinColor.Ink -> LookTheme.ink ?: fallback
        SkinColor.InkSoft -> LookTheme.muted ?: fallback.copy(alpha = 0.65f)
        SkinColor.Played, SkinColor.Accent -> LookTheme.accent ?: Color(0xFFFA2D48)
        SkinColor.Remaining, SkinColor.Chip -> Color.White.copy(alpha = 0.14f)
        SkinColor.Cover -> Color(0xFF1A1A22)
        is SkinColor.Setting -> parseHexOrFallback(entry.values[c.key], c.fallback, fallback)
    }

    private fun parseHexOrFallback(raw: String?, fb: SkinColor, base: Color): Color =
        parseHexColor(raw) ?: resolveColor(fb, base)
}

@Composable
fun ModulePageOverlayDialog(
    moduleId: String,
    pageId: String,
    onNavigateRoute: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val context = LocalContext.current
    val entries by ModuleManager.entries.collectAsState()
    val entry = entries.firstOrNull { it.id == moduleId }
    val skin = remember(entry) { entry?.parsedSkin }
    val page = remember(skin, pageId) { skin?.pages?.firstOrNull { it.id == pageId } }

    Box(Modifier.fillMaxSize().background(Color(0xFF0A0A0E))) {
        if (entry != null && skin != null && page != null) {
            ModulePage(
                page = page,
                entry = entry,
                skin = skin,
                onField = { key, value -> ModuleManager.setField(context, entry.id, key, value) },
                subject = PageSubject.None,
                onOriginal = null,
                onBack = onDismiss,
                onNavigateRoute = onNavigateRoute,
            )
        } else {
            Column(Modifier.fillMaxSize().statusBarsPadding().padding(20.dp)) {
                BackHeaderBar(title = entry?.name ?: "Module Page", onBack = onDismiss)
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.module_page_missing),
                    color = Color.White.copy(alpha = 0.65f),
                    fontFamily = SFProDisplay,
                    fontSize = 14.sp,
                )
            }
        }
    }
}

@Composable
fun ModulePage(
    page: SkinPage,
    entry: ModuleEntry,
    skin: ModuleSkin,
    onField: (String, String) -> Unit,
    subject: PageSubject = PageSubject.None,
    onOriginal: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    onNavigateRoute: (String) -> Unit = {},
) {
    val pageCtx = remember(page, entry, skin, subject, onOriginal, onBack, onNavigateRoute) {
        PageContext(entry, skin, onField, subject, onOriginal, onBack, onNavigateRoute)
    }
    val screenW = LocalConfiguration.current.screenWidthDp.toFloat()
    val factor = remember(page.size, screenW, entry.values) {
        if (page.size.plain) 1f else page.size.factor(screenW, entry.values)
    }
    val glass = if (page.frosted && !LocalReduceDynamicBlur.current && !LookTheme.noBlur) rememberLayerBackdrop() else null
    val hasBackground = page.background != null || page.layers.isNotEmpty()

    Box(Modifier.fillMaxSize()) {
        if (hasBackground) {
            Box(Modifier.fillMaxSize().then(glass?.let { Modifier.layerBackdrop(it) } ?: Modifier)) {
                PageBackgroundLayer(page.background, entry.values, skin, subject.cover)
                page.layers.forEach { layer ->
                    Box(Modifier.fillMaxSize().graphicsLayer { alpha = layer.opacity.coerceIn(0f, 1f) }) {
                        PageBackgroundLayer(layer.background, entry.values, skin, subject.cover)
                    }
                }
            }
        }

        ScaledContent(factor) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .then(if (page.edgeToEdge) Modifier else Modifier.statusBarsPadding().navigationBarsPadding())
                    .padding(horizontal = if (page.edgeToEdge) 0.dp else 18.dp, vertical = if (page.edgeToEdge) 0.dp else 12.dp),
            ) {
                if (page.header && onBack != null) {
                    BackHeaderBar(
                        title = page.title.ifBlank { entry.name },
                        onBack = onBack,
                    )
                    Spacer(Modifier.height(12.dp))
                }
                PageBlocks(page.blocks, pageCtx, glass)
                Spacer(Modifier.navigationBarsPadding().height(156.dp))
            }
        }
    }
}

@Composable
private fun BackHeaderBar(title: String, onBack: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.12f))
                .clickable(onClick = onBack),
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            color = Color.White,
            fontFamily = SFProDisplay,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun PageBlocks(blocks: List<PageBlock>, page: PageContext, glass: LayerBackdrop?) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        blocks.forEach { block ->
            RenderPageBlock(block, page, glass)
        }
    }
}

@Composable
private fun RenderPageBlock(block: PageBlock, page: PageContext, glass: LayerBackdrop?) {
    val android = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = LookTheme.accent ?: Color(0xFFFA2D48)

    fun fireAction(target: com.darkxvenom.itune.modules.skin.ActionTarget) {
        openModuleTarget(
            context = android,
            target = target,
            song = MusicPlayerState.currentTrack,
            moduleId = page.entry.id,
            openRoute = page.onNavigateRoute,
            onOpenSheet = { _, pageId ->
                if (pageId != null) page.onNavigateRoute(modulePageRoute(page.entry.id, pageId))
            },
            onSetField = { key, value ->
                val next = value ?: if (page.entry.values[key].equals("true", true)) "false" else "true"
                page.onField(key, next)
            },
            onSetAppSetting = { key, value ->
                scope.launch { com.darkxvenom.itune.ui.player.styles.applySafeAppSetting(android, key, value) }
            },
        )
    }

    when (block) {
        is PageBlock.Heading -> Text(
            text = block.text,
            color = LookTheme.ink ?: Color.White,
            fontFamily = SFProDisplay,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
        )
        is PageBlock.Paragraph -> Text(
            text = block.text,
            color = LookTheme.muted ?: Color.White.copy(alpha = 0.72f),
            fontFamily = SFProDisplay,
            fontSize = 14.sp,
            lineHeight = 20.sp,
        )
        is PageBlock.Picture -> {
            val resolved = remember(page.skin, block.image) { page.skin.resolve(block.image) }
            val model = remember(android, resolved) { movingPictureRequest(android, resolved) }
            if (model != null) {
                AsyncImage(
                    model = model,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(block.height).clip(RoundedCornerShape(block.corner)),
                )
            }
        }
        is PageBlock.Button -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(accent)
                    .clickable {
                        if (ModuleActionGuard.isSafeFinalUrl(block.link)) {
                            runCatching {
                                android.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(block.link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }
                    }
                    .padding(vertical = 13.dp),
            ) {
                Text(block.text, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        }
        PageBlock.Divider -> HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
        is PageBlock.Space -> Spacer(Modifier.height(block.size))
        is PageBlock.Song -> {
            val track = remember(block) {
                MusicTrack(id = block.id, title = block.title, artists = block.artist.orEmpty())
            }
            SongRowItem(track = track, index = null, showCover = true, corner = 8.dp) {
                MusicPlayerState.play(track, null)
            }
        }
        is PageBlock.Playlist -> NavRefCard(block.title, block.subtitle, Icons.Rounded.QueueMusic) {
            page.onNavigateRoute("playlist:${block.id}")
        }
        is PageBlock.Album -> NavRefCard(block.title, block.subtitle, Icons.Rounded.Album) {
            page.onNavigateRoute("album:${block.id}")
        }
        is PageBlock.Artist -> NavRefCard(block.title, null, Icons.Rounded.Person) {
            page.onNavigateRoute("artist:${block.id}")
        }
        is PageBlock.Search -> NavRefCard(block.title, block.query, Icons.Rounded.Search) {
            page.onNavigateRoute("search:${block.query}")
        }
        is PageBlock.Setting -> {
            val field = page.entry.fields.firstOrNull { it.id == block.key }
            if (field != null) {
                ModuleOptions(
                    entry = page.entry.copy(choices = emptyList(), fields = listOf(field)),
                    onPick = { _, _ -> },
                    onField = { k, v -> page.onField(k, v) },
                )
            }
        }
        is PageBlock.Card -> {
            val cols = block.colors.map { page.resolveColor(it, Color(0xFF17171E)) }
            val shape = RoundedCornerShape(block.corner)
            val useGlass = block.glass != null && glass != null && !LocalReduceDynamicBlur.current && !LookTheme.noBlur
            val mod = if (useGlass) {
                Modifier.fillMaxWidth().frostedBarGlass(
                    shape = shape,
                    backdropOverride = glass!!,
                    tintColor = cols.firstOrNull()?.copy(alpha = 1f) ?: Color(0xFF15151B),
                    tintAlpha = (cols.firstOrNull()?.alpha ?: 0.56f).coerceIn(0.3f, 0.9f),
                    blurStrengthPx = block.glass!!.coerceIn(6f, 60f),
                    borderWidth = block.stroke ?: 0.75.dp,
                    borderColor = block.strokeColor?.let { page.resolveColor(it) } ?: Color.White.copy(alpha = 0.14f),
                )
            } else {
                val bgBrush = when {
                    cols.isEmpty() -> SolidColor(LookTheme.cardFill(Color(0xFF17171E)))
                    cols.size == 1 -> SolidColor(cols[0])
                    else -> Brush.verticalGradient(cols)
                }
                Modifier.fillMaxWidth().clip(shape).background(bgBrush, shape).then(
                    block.stroke?.let { Modifier.border(it, block.strokeColor?.let { sc -> page.resolveColor(sc) } ?: Color.White.copy(alpha = 0.15f), shape) } ?: Modifier,
                )
            }
            Box(
                modifier = mod
                    .then(if (block.target != null) Modifier.clickable { fireAction(block.target) } else Modifier)
                    .padding(block.padding),
            ) {
                PageBlocks(block.blocks, page, glass)
            }
        }
        is PageBlock.Shader -> {
            val prog: SkinProgram? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ActiveSkin.shader(page.skin.moduleId, block.program.file)?.takeIf { it.isNative }
            } else null
            val shape = RoundedCornerShape(block.corner)
            if (prog != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val shader = prog.shader
                val brush = remember(shader) { androidx.compose.ui.graphics.ShaderBrush(shader.asAgslPaintShader()) }
                val declared = prog.declared
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(block.height)
                        .clip(shape)
                        .drawBehind {
                            if ("size" in declared) shader.setAgslUniform("size", size.width, size.height)
                            if ("density" in declared) shader.setAgslUniform("density", density)
                            if ("accent" in declared) shader.setAgslColorUniform("accent", accent.toArgb())
                            block.program.uniforms.forEach { (k, v) -> if (k in declared) shader.setAgslUniform(k, v) }
                            drawRect(brush)
                        },
                )
            } else {
                val fb = block.fallback?.let { page.resolveColor(it) } ?: Color.White.copy(alpha = 0.08f)
                Box(Modifier.fillMaxWidth().height(block.height).clip(shape).background(fb))
            }
        }
        is PageBlock.Cover -> {
            val url = page.subject.cover ?: MusicPlayerState.currentTrack?.thumbnailUrl
            val shape = if (block.circle) CircleShape else RoundedCornerShape(block.corner)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (url != null) {
                    AsyncImage(
                        model = url,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(block.height).clip(shape),
                    )
                } else {
                    Box(Modifier.size(block.height).clip(shape).background(Color.White.copy(alpha = 0.1f)))
                }
            }
        }
        is PageBlock.Songs -> PageSongsBlock(block, page)
        is PageBlock.Control -> {
            val fill = if (block.filled) accent else Color.White.copy(alpha = 0.12f)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(fill)
                    .clickable {
                        when (block.kind) {
                            PageControl.Play -> page.subject.songs.firstOrNull()?.let { MusicPlayerState.play(it, page.subject.songs) }
                                ?: MusicPlayerState.togglePlayPause()
                            PageControl.Shuffle -> {
                                if (!MusicPlayerState.shuffleEnabled) MusicPlayerState.toggleShuffle()
                                page.subject.songs.shuffled().firstOrNull()?.let { MusicPlayerState.play(it, page.subject.songs.shuffled()) }
                            }
                            PageControl.Original -> page.onOriginal?.invoke()
                            PageControl.UsePlayer -> {
                                ActiveSkin.styles.firstOrNull { it.skin.moduleId == page.entry.id }?.let { st ->
                                    ActiveSkin.pick(st.key)
                                    SettingsStore.setPlayerStyle(android, "module:${st.key}")
                                }
                            }
                        }
                    }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(block.text, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        }
        is PageBlock.Player -> {
            val style = ActiveSkin.styles.firstOrNull { it.skin.moduleId == page.entry.id } ?: ActiveSkin.style
            val cfg = LocalConfiguration.current
            val sw = cfg.screenWidthDp.dp
            val sh = cfg.screenHeightDp.dp
            val actions = remember { StyleActions(onOtherMenu = {}, onCustomize = {}) }
            if (style != null) {
                BoxWithConstraints(Modifier.fillMaxWidth().height(block.height), contentAlignment = Alignment.Center) {
                    val scale = (maxHeight / sh).coerceAtMost(maxWidth / sw).coerceAtLeast(0.05f)
                    Box(Modifier.size(sw * scale, sh * scale).clip(RoundedCornerShape(block.corner)).background(Color.Black)) {
                        Box(Modifier.requiredSize(sw, sh).graphicsLayer { scaleX = scale; scaleY = scale }) {
                            CompositionLocalProvider(LocalModuleStyle provides style) {
                                ModulePlayerStyle(style = style, actions = actions, previewMode = true, modifier = Modifier.fillMaxSize())
                            }
                        }
                    }
                }
            }
        }
        PageBlock.Styles -> {
            val mine = ActiveSkin.styles.filter { it.skin.moduleId == page.entry.id }
            if (mine.isNotEmpty()) {
                val activeStyle by SettingsStore.state.collectAsState()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    mine.forEach { st ->
                        val picked = activeStyle.playerStyle == "module:${st.key}"
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (picked) Color.White else Color.White.copy(alpha = 0.12f))
                                .clickable {
                                    ActiveSkin.pick(st.key)
                                    SettingsStore.setPlayerStyle(android, "module:${st.key}")
                                }
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                        ) {
                            Text(
                                text = st.label,
                                color = if (picked) Color.Black else Color.White,
                                fontFamily = SFProDisplay,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
            }
        }
        is PageBlock.Conditional -> {
            if (block.condition.holdsFor(page.entry.values)) {
                RenderPageBlock(block.inner, page, glass)
            }
        }
        is PageBlock.Blur -> {
            val cols = block.colors.map { page.resolveColor(it, Color.Black.copy(alpha = 0.5f)) }
            val shape = RoundedCornerShape(block.corner)
            val useGlass = glass != null && !LocalReduceDynamicBlur.current && !LookTheme.noBlur
            if (useGlass) {
                Box(
                    Modifier.fillMaxWidth().height(block.height).frostedBarGlass(
                        shape = shape,
                        backdropOverride = glass!!,
                        tintColor = cols.firstOrNull()?.copy(alpha = 1f) ?: Color.Black,
                        tintAlpha = (cols.firstOrNull()?.alpha ?: 0.5f).coerceIn(0.25f, 0.88f),
                        blurStrengthPx = block.radius.coerceIn(6f, 60f),
                        borderWidth = 0.dp,
                    ),
                )
            } else {
                val bg = if (cols.isEmpty()) Color.Black.copy(alpha = 0.4f) else cols.first()
                Box(Modifier.fillMaxWidth().height(block.height).clip(shape).background(bg))
            }
        }
        is PageBlock.Row -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(block.gap)) {
            block.blocks.forEach { child -> Box(Modifier.weight(1f)) { RenderPageBlock(child, page, glass) } }
        }
        is PageBlock.Column -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(block.gap)) {
            block.blocks.forEach { child -> RenderPageBlock(child, page, glass) }
        }
        is PageBlock.Stack -> Box(
            modifier = Modifier.fillMaxWidth().then(block.height?.let { Modifier.height(it) } ?: Modifier),
            contentAlignment = block.align.alignment,
        ) {
            block.blocks.forEach { child -> RenderPageBlock(child, page, glass) }
        }
        is PageBlock.ArtistBanner -> PageArtistBannerBlock(block, page)
        is PageBlock.Bio -> {
            val desc = page.subject.description?.takeIf { it.isNotBlank() } ?: MusicPlayerState.currentTrack?.album?.takeIf { it.isNotBlank() }
            if (desc != null) {
                var expanded by remember { mutableStateOf(false) }
                Column(Modifier.fillMaxWidth().clickable(enabled = block.expandable) { expanded = !expanded }) {
                    block.title?.let {
                        Text(it, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(Modifier.height(4.dp))
                    }
                    Text(
                        text = desc,
                        color = Color.White.copy(alpha = 0.72f),
                        fontFamily = SFProDisplay,
                        fontSize = 14.sp,
                        maxLines = if (expanded) Int.MAX_VALUE else block.maxLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        is PageBlock.Playlists -> PagePlaylistsBlock(block, page)
        is PageBlock.Albums -> PageAlbumsBlock(block, page)
        is PageBlock.Artists -> PageArtistsBlock(block, page)
        is PageBlock.NowPlaying -> PageNowPlayingBlock(block, glass)
        is PageBlock.Lyrics -> {
            val lines = rememberStyleLyricsEntries()
            val pos = rememberLivePosition(animated = true, active = true)
            val clock = rememberLyricClock(lines, pos)
            FlowLyricsView(
                lines = lines,
                position = pos,
                clock = clock,
                height = block.height,
                fontSize = block.size,
                color = page.resolveColor(block.color),
                activeColor = block.active?.let { page.resolveColor(it) } ?: Color.White,
                blur = block.blur,
                sweep = block.sweep,
                translation = block.translation,
                onSeek = if (block.seek) ({ MusicPlayerState.seekTo(it) }) else null,
            )
        }
        is PageBlock.ActionButton -> {
            val fill = if (block.filled) (block.colors.firstOrNull()?.let { page.resolveColor(it) } ?: accent) else Color.White.copy(alpha = 0.12f)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(block.corner))
                    .background(fill)
                    .clickable { fireAction(block.target) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(block.text, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        }
        is PageBlock.SettingsSearch -> PageSettingsSearchBlock(block, page)
        is PageBlock.SettingsCategories -> PageSettingsCategoriesBlock(block, page)
        is PageBlock.AppSetting -> PageAppSettingBlock(block)
        is PageBlock.SettingsLink -> NavRefCard(
            title = block.title ?: block.target,
            subtitle = block.subtitle,
            icon = Icons.Rounded.Settings,
        ) {
            page.onNavigateRoute(block.target)
        }
        is PageBlock.ModuleSettingsPages -> {
            val modPages = page.skin.pages.filter { it.inSettings && it.id != "" }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                modPages.forEach { mp ->
                    NavRefCard(mp.title, mp.subtitle, Icons.Rounded.Extension) {
                        page.onNavigateRoute(modulePageRoute(page.entry.id, mp.id))
                    }
                }
            }
        }
        is PageBlock.SearchBar -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(block.corner))
                    .background(Color.White.copy(alpha = 0.1f))
                    .clickable { page.onNavigateRoute("search") }
                    .padding(horizontal = 16.dp, vertical = 13.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Search, null, tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = block.placeholder ?: "Search songs, albums, artists...",
                        color = Color.White.copy(alpha = 0.6f),
                        fontFamily = SFProDisplay,
                        fontSize = 14.sp,
                    )
                }
            }
        }
        is PageBlock.SpeedDial -> PageSpeedDialBlock(block)
        is PageBlock.Stats -> PageStatsBlock(block)
        is PageBlock.Tabs -> {
            val activeTab = page.entry.values[block.settingKey] ?: block.items.firstOrNull()?.first.orEmpty()
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            ) {
                block.items.forEach { (id, title) ->
                    val on = activeTab == id
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(block.corner))
                            .background(if (on) accent else Color.White.copy(alpha = 0.1f))
                            .clickable { page.onField(block.settingKey, id) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(title, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }
        }
        is PageBlock.HomeFeed -> PageHomeFeedBlock(block)
        is PageBlock.ExploreGrid -> PageExploreGridBlock(block, page)
        is PageBlock.SearchLive -> PageSearchLiveBlock(block, page)
        is PageBlock.FloatingBar -> {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                if (block.showBack && page.onBack != null) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(34.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).clickable { page.onBack.invoke() },
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                }
                block.title?.let {
                    Text(it, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }
            }
        }
        is PageBlock.DetailHeader -> {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (page.subject.title.isNotBlank()) {
                    Text(page.subject.title, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                }
                if (page.subject.subtitle.isNotBlank()) {
                    Text(page.subject.subtitle, color = Color.White.copy(alpha = 0.65f), fontFamily = SFProDisplay, fontSize = 13.sp)
                }
            }
        }
        is PageBlock.ArtistShowcase -> PageArtistBannerBlock(PageBlock.ArtistBanner(motion = block.motion), page)
        is PageBlock.LibraryLinks -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                block.items.forEach { key ->
                    val label = block.labels[key] ?: key.replaceFirstChar { it.uppercase() }
                    val icon = when (key.lowercase()) {
                        "playlists" -> Icons.Rounded.QueueMusic
                        "artists" -> Icons.Rounded.Person
                        "albums" -> Icons.Rounded.Album
                        "downloaded" -> Icons.Rounded.Download
                        else -> Icons.Rounded.MusicNote
                    }
                    NavRefCard(label, null, icon) { page.onNavigateRoute("library/$key") }
                }
            }
        }
    }
}

@Composable
private fun SongRowItem(track: MusicTrack, index: Int?, showCover: Boolean, corner: Dp, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
    ) {
        if (index != null) {
            Text(
                text = index.toString(),
                color = Color.White.copy(alpha = 0.5f),
                fontFamily = SFProDisplay,
                fontSize = 13.sp,
                modifier = Modifier.width(24.dp),
            )
        }
        if (showCover) {
            AsyncImage(
                model = track.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(corner)).background(Color.White.copy(alpha = 0.08f)),
            )
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(track.title, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (track.artists.isNotBlank()) {
                Text(track.artists, color = Color.White.copy(alpha = 0.62f), fontFamily = SFProDisplay, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (track.duration.isNotBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(track.duration, color = Color.White.copy(alpha = 0.55f), fontFamily = SFProDisplay, fontSize = 12.sp)
        }
    }
}

@Composable
private fun NavRefCard(title: String, subtitle: String?, icon: ImageVector, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, color = Color.White.copy(alpha = 0.6f), fontFamily = SFProDisplay, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun PageSongsBlock(block: PageBlock.Songs, page: PageContext) {
    val liked by LibraryStore.likedSongs.collectAsState()
    val recent by LibraryStore.recentSongs.collectAsState()
    val trending by HomeDiscoveryRepository.trendingTracks.collectAsState()
    val songs = remember(block.source, page.subject.songs, liked, recent, trending) {
        when (block.source) {
            SongSource.Subject -> page.subject.songs
            SongSource.Liked -> liked.map { it.toMusicTrack() }
            SongSource.Recent -> recent.map { it.toMusicTrack() }
            SongSource.Queue -> MusicPlayerState.queue.toList()
            SongSource.Top -> trending
            SongSource.Library, SongSource.Downloaded -> liked.map { it.toMusicTrack() }.ifEmpty { recent.map { it.toMusicTrack() } }
        }.take(block.limit)
    }
    var filter by remember { mutableStateOf("") }
    val filtered = remember(songs, filter) {
        val q = filter.trim()
        if (q.isEmpty()) songs else songs.filter { it.title.contains(q, true) || it.artists.contains(q, true) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (block.searchable) {
            SearchInputBox(filter, onQuery = { filter = it }, placeholder = "Filter songs...")
        }
        if (filtered.isEmpty()) {
            block.empty?.let {
                Text(it, color = Color.White.copy(alpha = 0.55f), fontFamily = SFProDisplay, fontSize = 13.sp)
            }
        } else if (block.layout == MediaListLayout.Row) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                filtered.forEach { t ->
                    Column(Modifier.width(128.dp).clickable { MusicPlayerState.play(t, songs) }) {
                        AsyncImage(t.thumbnailUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.size(128.dp).clip(RoundedCornerShape(block.corner)).background(Color.White.copy(alpha = 0.08f)))
                        Spacer(Modifier.height(6.dp))
                        Text(t.title, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(t.artists, color = Color.White.copy(alpha = 0.6f), fontFamily = SFProDisplay, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        } else {
            filtered.forEachIndexed { idx, t ->
                SongRowItem(t, if (block.numbers) idx + 1 else null, block.covers, block.corner) {
                    MusicPlayerState.play(t, songs)
                }
            }
        }
    }
}

@Composable
private fun PageArtistBannerBlock(block: PageBlock.ArtistBanner, page: PageContext) {
    val track = MusicPlayerState.currentTrack
    val title = page.subject.title.ifBlank { track?.artists.orEmpty() }
    val cover = page.subject.cover ?: track?.thumbnailUrl
    if (title.isBlank() && cover == null) return
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(block.height)
            .clip(RoundedCornerShape(block.corner))
            .background(Color(0xFF15151C)),
    ) {
        if (cover != null) {
            AsyncImage(model = cover, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = block.scrim.coerceIn(0.25f, 0.9f)))),
            ),
        )
        Column(Modifier.align(Alignment.BottomStart).padding(18.dp)) {
            Text(title, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.Bold, fontSize = 26.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (page.subject.subtitle.isNotBlank()) {
                Text(page.subject.subtitle, color = Color.White.copy(alpha = 0.72f), fontFamily = SFProDisplay, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun PagePlaylistsBlock(block: PageBlock.Playlists, page: PageContext) {
    val userPlaylists by LibraryStore.userPlaylists.collectAsState()
    val savedPlaylists by LibraryStore.savedPlaylists.collectAsState()
    val popPlaylists by HomeDiscoveryRepository.popularPlaylists.collectAsState()
    val items = remember(block.source, userPlaylists, savedPlaylists, popPlaylists) {
        when (block.source) {
            PlaylistSource.Library -> userPlaylists.map { Triple(it.id, it.name, it.leadArtwork) } +
                savedPlaylists.map { Triple(it.browseId, it.title, it.thumbnailUrl) }
            PlaylistSource.Auto, PlaylistSource.All -> popPlaylists.map { Triple(it.id, it.title, it.thumbnailUrl) }
            PlaylistSource.Subject -> savedPlaylists.map { Triple(it.browseId, it.title, it.thumbnailUrl) }
        }.take(block.limit)
    }
    if (items.isEmpty()) {
        block.empty?.let { Text(it, color = Color.White.copy(alpha = 0.55f), fontFamily = SFProDisplay, fontSize = 13.sp) }
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        items.forEach { (id, name, art) ->
            Column(Modifier.width(132.dp).clickable { page.onNavigateRoute("playlist:$id") }) {
                AsyncImage(art, null, contentScale = ContentScale.Crop, modifier = Modifier.size(132.dp).clip(RoundedCornerShape(block.corner)).background(Color.White.copy(alpha = 0.08f)))
                Spacer(Modifier.height(6.dp))
                Text(name, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun PageAlbumsBlock(block: PageBlock.Albums, page: PageContext) {
    val savedAlbums by LibraryStore.savedAlbums.collectAsState()
    val popAlbums by HomeDiscoveryRepository.popularAlbums.collectAsState()
    val items = remember(block.source, savedAlbums, popAlbums) {
        (if (block.source == MediaSource.Library) savedAlbums.map { Triple(it.browseId, it.title, it.thumbnailUrl) }
        else popAlbums.map { Triple(it.id, it.title, it.thumbnailUrl) }).take(block.limit)
    }
    if (items.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        items.forEach { (id, title, art) ->
            Column(Modifier.width(132.dp).clickable { page.onNavigateRoute("album:$id") }) {
                AsyncImage(art, null, contentScale = ContentScale.Crop, modifier = Modifier.size(132.dp).clip(RoundedCornerShape(block.corner)).background(Color.White.copy(alpha = 0.08f)))
                Spacer(Modifier.height(6.dp))
                Text(title, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun PageArtistsBlock(block: PageBlock.Artists, page: PageContext) {
    val likedArtists by LibraryStore.likedArtists.collectAsState()
    val popArtists by HomeDiscoveryRepository.popularArtists.collectAsState()
    val items = remember(block.source, likedArtists, popArtists) {
        (if (block.source == MediaSource.Library) likedArtists.map { Triple(it.browseId, it.title, it.thumbnailUrl) }
        else popArtists.map { Triple(it.id, it.name, it.thumbnailUrl) }).take(block.limit)
    }
    if (items.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        items.forEach { (id, name, art) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(92.dp).clickable { page.onNavigateRoute("artist:$id") }) {
                AsyncImage(art, null, contentScale = ContentScale.Crop, modifier = Modifier.size(84.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f)))
                Spacer(Modifier.height(6.dp))
                Text(name, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.Medium, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun PageNowPlayingBlock(block: PageBlock.NowPlaying, glass: LayerBackdrop?) {
    val track = MusicPlayerState.currentTrack ?: return
    val playing = MusicPlayerState.isPlaying
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(block.corner))
            .background(Color.White.copy(alpha = 0.1f))
            .padding(12.dp),
    ) {
        AsyncImage(track.thumbnailUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(track.title, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artists, color = Color.White.copy(alpha = 0.65f), fontFamily = SFProDisplay, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (block.showControls) {
            Icon(
                imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(30.dp).clickable { MusicPlayerState.togglePlayPause() },
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(28.dp).clickable { MusicPlayerState.skipNext() },
            )
        }
    }
}

@Composable
private fun PageSettingsSearchBlock(block: PageBlock.SettingsSearch, page: PageContext) {
    val android = LocalContext.current
    var q by remember { mutableStateOf("") }
    val results = remember(q) {
        if (q.isBlank()) emptyList()
        else SafeAppSettings.All.filter { it.title.contains(q, true) || it.description.contains(q, true) }.take(12)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SearchInputBox(q, onQuery = { q = it }, placeholder = block.placeholder ?: "Search settings...")
        results.forEach { spec ->
            RenderSafeAppSpec(spec, android)
        }
    }
}

@Composable
private fun PageSettingsCategoriesBlock(block: PageBlock.SettingsCategories, page: PageContext) {
    val cats = if (block.categories.isNotEmpty()) block.categories else SafeAppSettings.Categories.toList()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        cats.forEach { cat ->
            val label = when (cat) {
                "blur" -> "Blur & Glass"
                "customisation" -> "Customisation"
                "now_playing" -> "Now Playing"
                "canvas" -> "Canvas Artwork"
                "behaviour" -> "Behaviour"
                "audio_lab" -> "Audio Lab"
                else -> cat.replaceFirstChar { it.uppercase() }
            }
            NavRefCard(label, null, Icons.Rounded.Tune) { page.onNavigateRoute("settings/$cat") }
        }
    }
}

@Composable
private fun PageAppSettingBlock(block: PageBlock.AppSetting) {
    val android = LocalContext.current
    val specs = remember(block.settingKey, block.category) {
        when {
            block.settingKey != null -> listOfNotNull(SafeAppSettings.find(block.settingKey))
            block.category != null -> SafeAppSettings.byCategory(block.category)
            else -> emptyList()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        specs.forEach { RenderSafeAppSpec(it, android) }
    }
}

@Composable
private fun RenderSafeAppSpec(spec: SafeAppSettings.Spec, context: android.content.Context) {
    val state by SettingsStore.state.collectAsState()
    val engineState by AudioEngineManager.state.collectAsState()
    when (spec) {
        is SafeAppSettings.Toggle -> {
            var checked = remember(state, engineState) { spec.read() }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.07f)).padding(14.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(spec.title, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(spec.description, color = Color.White.copy(alpha = 0.6f), fontFamily = SFProDisplay, fontSize = 12.sp)
                }
                Switch(checked = checked, onCheckedChange = { spec.write(context, it) })
            }
        }
        is SafeAppSettings.Slider -> {
            var v by remember(state, engineState) { mutableFloatStateOf(spec.read()) }
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.07f)).padding(14.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(spec.title, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text("${kotlin.math.round(v).toInt()}${spec.unit}", color = Color.White.copy(alpha = 0.7f), fontFamily = SFProDisplay, fontSize = 13.sp)
                }
                Slider(
                    value = v,
                    onValueChange = { v = it },
                    onValueChangeFinished = { spec.write(context, v) },
                    valueRange = spec.min..spec.max,
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White),
                )
            }
        }
        is SafeAppSettings.Choice -> {
            val current = remember(state, engineState) { spec.read() }
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.07f)).padding(14.dp),
            ) {
                Text(spec.title, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    spec.options.forEach { (id, label) ->
                        val picked = current.equals(id, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (picked) Color.White else Color.White.copy(alpha = 0.12f))
                                .clickable { spec.write(context, id) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(label, color = if (picked) Color.Black else Color.White, fontFamily = SFProDisplay, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PageSpeedDialBlock(block: PageBlock.SpeedDial) {
    val recent by LibraryStore.recentSongs.collectAsState()
    val liked by LibraryStore.likedSongs.collectAsState()
    val tracks = remember(recent, liked, block.limit) {
        (recent + liked).distinctBy { it.id }.take(block.limit).map { it.toMusicTrack() }
    }
    if (tracks.isEmpty()) {
        block.empty?.let { Text(it, color = Color.White.copy(alpha = 0.55f), fontFamily = SFProDisplay, fontSize = 13.sp) }
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        tracks.forEach { t ->
            Column(Modifier.width(104.dp).clickable { MusicPlayerState.play(t, tracks) }) {
                AsyncImage(t.thumbnailUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.size(104.dp).clip(RoundedCornerShape(block.corner)).background(Color.White.copy(alpha = 0.08f)))
                Spacer(Modifier.height(5.dp))
                Text(t.title, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.Medium, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun PageStatsBlock(block: PageBlock.Stats) {
    val liked by LibraryStore.likedSongs.collectAsState()
    val recent by LibraryStore.recentSongs.collectAsState()
    val playlists by LibraryStore.userPlaylists.collectAsState()
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(block.corner)).background(Color.White.copy(alpha = 0.08f)).padding(14.dp),
    ) {
        StatTile("Liked", liked.size.toString(), Modifier.weight(1f))
        StatTile("Recent", recent.size.toString(), Modifier.weight(1f))
        StatTile("Playlists", playlists.size.toString(), Modifier.weight(1f))
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Text(label, color = Color.White.copy(alpha = 0.65f), fontFamily = SFProDisplay, fontSize = 12.sp)
    }
}

@Composable
private fun PageHomeFeedBlock(block: PageBlock.HomeFeed) {
    LaunchedEffect(Unit) { HomeDiscoveryRepository.ensureLoaded() }
    val trending by HomeDiscoveryRepository.trendingTracks.collectAsState()
    val playlists by HomeDiscoveryRepository.popularPlaylists.collectAsState()
    val albums by HomeDiscoveryRepository.popularAlbums.collectAsState()

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (trending.isNotEmpty()) {
            Text(block.labels["quickPicks"] ?: "Quick Picks", color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                trending.take(block.quickPicksRows * 2).forEach { track ->
                    SongRowItem(track, null, true, block.cardCorner) {
                        MusicPlayerState.play(track, trending)
                    }
                }
            }
        }
        if (albums.isNotEmpty()) {
            Text(block.labels["albums"] ?: "Trending Albums", color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                albums.forEach { al ->
                    Column(Modifier.width(block.cardWidth)) {
                        AsyncImage(al.thumbnailUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.size(block.cardWidth).clip(RoundedCornerShape(block.cardCorner)).background(Color.White.copy(alpha = 0.08f)))
                        Spacer(Modifier.height(6.dp))
                        Text(al.title, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (playlists.isNotEmpty()) {
            Text(block.labels["playlists"] ?: "Curated Playlists", color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                playlists.forEach { pl ->
                    Column(Modifier.width(block.cardWidth)) {
                        AsyncImage(pl.thumbnailUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.size(block.cardWidth).clip(RoundedCornerShape(block.cardCorner)).background(Color.White.copy(alpha = 0.08f)))
                        Spacer(Modifier.height(6.dp))
                        Text(pl.title, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun PageExploreGridBlock(block: PageBlock.ExploreGrid, page: PageContext) {
    var catalog by remember { mutableStateOf<MoodsAndGenresCatalog?>(null) }
    var releases by remember { mutableStateOf<List<NewReleaseAlbum>>(emptyList()) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            catalog = runCatching { MusicBackend.fetchMoodsAndGenresCatalog() }.getOrNull()
            if (block.showNewReleases) {
                releases = runCatching { MusicBackend.fetchNewReleaseAlbums() }.getOrDefault(emptyList())
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (releases.isNotEmpty()) {
            Text(block.labels["newReleases"] ?: "New Releases", color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                releases.take(16).forEach { rel ->
                    Column(Modifier.width(block.cardWidth).clickable { page.onNavigateRoute("album:${rel.browseId}") }) {
                        AsyncImage(rel.thumbnailUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.size(block.cardWidth).clip(RoundedCornerShape(block.corner)).background(Color.White.copy(alpha = 0.08f)))
                        Spacer(Modifier.height(5.dp))
                        Text(rel.title, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(rel.artist, color = Color.White.copy(alpha = 0.6f), fontFamily = SFProDisplay, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        val moods = (catalog?.moods.orEmpty() + catalog?.genres.orEmpty()).take(16)
        if (moods.isNotEmpty()) {
            Text(block.labels["moods"] ?: "Moods & Genres", color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            moods.chunked(block.columns.coerceIn(1, 3)).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { m ->
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .clip(RoundedCornerShape(block.corner))
                                .background(Color.White.copy(alpha = 0.1f))
                                .clickable { page.onNavigateRoute("search:${m.title}") }
                                .padding(horizontal = 14.dp),
                        ) {
                            Text(m.title, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    repeat(block.columns.coerceIn(1, 3) - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun PageSearchLiveBlock(block: PageBlock.SearchLive, page: PageContext) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(UnifiedSearchResults()) }
    var searching by remember { mutableStateOf(false) }
    LaunchedEffect(query) {
        val clean = query.trim()
        if (clean.length < 2) {
            results = UnifiedSearchResults()
            return@LaunchedEffect
        }
        searching = true
        val fetched = withContext(Dispatchers.IO) { runCatching { MusicBackend.searchAllCategories(clean) }.getOrDefault(UnifiedSearchResults()) }
        results = fetched
        searching = false
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SearchInputBox(query, onQuery = { query = it }, placeholder = block.placeholder ?: "Search music...")
        if (searching) {
            Text("Searching...", color = Color.White.copy(alpha = 0.6f), fontFamily = SFProDisplay, fontSize = 13.sp)
        }
        results.songs.take(15).forEach { track ->
            SongRowItem(track, null, true, 8.dp) {
                MusicPlayerState.play(track, results.songs)
            }
        }
    }
}

@Composable
private fun SearchInputBox(query: String, onQuery: (String) -> Unit, placeholder: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.1f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Icon(Icons.Rounded.Search, null, tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(placeholder, color = Color.White.copy(alpha = 0.5f), fontFamily = SFProDisplay, fontSize = 14.sp)
            }
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontFamily = SFProDisplay, fontSize = 14.sp),
                cursorBrush = SolidColor(Color.White),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Icon(Icons.Rounded.Close, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.dp).clickable { onQuery("") })
        }
    }
}
