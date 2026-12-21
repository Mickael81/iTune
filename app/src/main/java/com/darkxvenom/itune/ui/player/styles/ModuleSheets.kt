// In-player bottom sheets declared by an enabled look/layout module.

package com.darkxvenom.itune.ui.player.styles

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.darkxvenom.itune.modules.security.ModuleActionGuard
import com.darkxvenom.itune.modules.skin.ActiveModuleSheets
import com.darkxvenom.itune.modules.skin.ActiveSkin
import com.darkxvenom.itune.modules.skin.ModuleStyle
import com.darkxvenom.itune.modules.skin.SheetLook
import com.darkxvenom.itune.modules.skin.SkinSheet
import kotlinx.coroutines.launch

internal data class ModuleSheetRequest(val moduleId: String, val sheetId: String, val stamp: Long = System.nanoTime())

internal object ModuleSheets {
    val openSheets = mutableStateListOf<ModuleSheetRequest>()

    fun open(moduleId: String, sheetId: String) {
        if (openSheets.size >= ModuleActionGuard.MaxModuleSheetDepth) return
        val existing = openSheets.indexOfFirst { it.moduleId == moduleId && it.sheetId == sheetId }
        if (existing >= 0) return
        openSheets.add(ModuleSheetRequest(moduleId, sheetId))
    }

    fun close(request: ModuleSheetRequest) {
        openSheets.remove(request)
    }

    fun clear() {
        openSheets.clear()
    }
}

@Composable
internal fun ModuleSheetHost(actions: StyleActions) {
    val active = ModuleSheets.openSheets.toList()
    if (active.isEmpty()) return
    active.forEach { req ->
        val module = ActiveSkin.moduleSheets[req.moduleId]
        val sheet = module?.skin?.sheets?.firstOrNull { it.id == req.sheetId }
        if (module == null || sheet == null) {
            LaunchedEffect(req) { ModuleSheets.close(req) }
        } else if (sheet.look == SheetLook.Host) {
            HostSheet(req, sheet, module, actions)
        } else {
            OwnSheet(req, sheet, module, actions)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HostSheet(request: ModuleSheetRequest, sheet: SkinSheet, module: ActiveModuleSheets, actions: StyleActions) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = { ModuleSheets.close(request) },
        sheetState = sheetState,
        containerColor = Color(0xFF16161A),
        contentColor = Color.White,
    ) {
        val context = rememberSheetContext(sheet, module, actions, close = { ModuleSheets.close(request) })
        val layout = sheet.layout
        val screen = LocalConfiguration.current.screenHeightDp.dp
        val fixed = sheet.height
        PlayerFont(module.skin.moduleId) {
            ScaledContent(context.scale) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (fixed != null) Modifier.height(screen * fixed) else Modifier)
                        .then(if (fixed == null || layout.scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                        .navigationBarsPadding()
                        .padding(horizontal = layout.padding, vertical = 12.dp),
                    horizontalAlignment = layout.align.horizontal,
                ) {
                    ColumnBlocks(layout.blocks, context, grow = fixed != null && !layout.scroll)
                }
            }
        }
    }
}

@Composable
private fun OwnSheet(request: ModuleSheetRequest, sheet: SkinSheet, module: ActiveModuleSheets, actions: StyleActions) {
    val scope = rememberCoroutineScope()
    val shown = remember { Animatable(0f) }
    var dragged by remember { mutableFloatStateOf(0f) }
    val panelHeight = remember { floatArrayOf(1f) }
    var closing by remember { mutableStateOf(false) }
    val dismiss = remember(request) {
        {
            if (!closing) {
                closing = true
                scope.launch {
                    shown.animateTo(0f, spring(dampingRatio = 1f, stiffness = 520f))
                    ModuleSheets.close(request)
                }
            }
        }
    }
    val settle: (Float) -> Unit = remember(dismiss) {
        { velocity ->
            if (dragged > panelHeight[0] * 0.25f || velocity > FlingToClose) {
                dismiss()
            } else {
                scope.launch { animate(dragged, 0f, animationSpec = spring(dampingRatio = 0.9f, stiffness = 500f)) { v, _ -> dragged = v } }
            }
        }
    }
    val pull = remember(settle) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y >= 0f || dragged <= 0f) return Offset.Zero
                val used = maxOf(available.y, -dragged)
                dragged += used
                return Offset(0f, used)
            }
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y <= 0f || source != NestedScrollSource.UserInput) return Offset.Zero
                dragged += available.y
                return Offset(0f, available.y)
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (dragged <= 0f) return Velocity.Zero
                settle(available.y)
                return available
            }
        }
    }
    LaunchedEffect(Unit) { shown.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = 300f)) }
    BackHandler(onBack = dismiss)

    val context = rememberSheetContext(sheet, module, actions, dismiss)
    val layout = sheet.layout
    val fixed = sheet.height
    val shape = RoundedCornerShape(topStart = sheet.corner, topEnd = sheet.corner)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = shown.value.coerceIn(0f, 1f) }
                .background(Color.Black.copy(alpha = sheet.dim))
                .pointerInput(dismiss) { detectTapGestures { dismiss() } },
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .then(if (fixed != null) Modifier.fillMaxHeight(fixed) else Modifier.heightIn(max = maxHeight * MaxOwnHeight))
                .onSizeChanged { panelHeight[0] = it.height.coerceAtLeast(1).toFloat() }
                .graphicsLayer { translationY = (1f - shown.value) * size.height + dragged }
                .clip(shape)
                .nestedScroll(pull)
                .pointerInput(settle) {
                    detectVerticalDragGestures(
                        onDragEnd = { settle(0f) },
                        onDragCancel = { settle(0f) },
                        onVerticalDrag = { change, amount ->
                            change.consume()
                            dragged = (dragged + amount).coerceAtLeast(0f)
                        },
                    )
                }
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            Box(Modifier.matchParentSize()) { SkinBackdrop(context) }
            PlayerFont(module.skin.moduleId) {
                ScaledContent(context.scale) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (fixed != null) Modifier.fillMaxHeight() else Modifier)
                            .then(if (fixed == null || layout.scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                            .navigationBarsPadding()
                            .padding(horizontal = layout.padding)
                            .padding(top = if (sheet.handle) 0.dp else layout.padding, bottom = 16.dp),
                        horizontalAlignment = layout.align.horizontal,
                    ) {
                        if (sheet.handle) Grabber(context)
                        ColumnBlocks(layout.blocks, context, grow = fixed != null && !layout.scroll)
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.Grabber(context: SkinContext) {
    Box(
        Modifier
            .align(Alignment.CenterHorizontally)
            .padding(vertical = 12.dp)
            .size(width = 36.dp, height = 5.dp)
            .clip(RoundedCornerShape(50))
            .background(context.tones.inkSoft.copy(alpha = 0.5f)),
    )
}

@Composable
private fun rememberSheetContext(sheet: SkinSheet, module: ActiveModuleSheets, actions: StyleActions, close: () -> Unit): SkinContext {
    val style = remember(sheet, module) {
        ModuleStyle("${module.skin.moduleId}/sheet/${sheet.id}", module.skin, sheet.layout, sheet.layout.name, null, module.values)
    }
    val sheetActions = remember(actions, close) { actions.closingWith(close) }
    return rememberSkinContext(style, sheetActions, preview = false, carousel = null, values = module.values, openMenu = {}, openCustomise = {})
}

internal fun StyleActions.closingWith(close: () -> Unit) = StyleActions(
    onOtherMenu = onOtherMenu,
    onCustomize = onCustomize,
    onLyrics = onLyrics,
    onQueue = onQueue,
    onCollapse = close,
    onSwitchStyle = onSwitchStyle,
    onOpenArtist = onOpenArtist,
    onOpenAlbum = onOpenAlbum,
    onOpenRoute = onOpenRoute,
    onOpenSheet = onOpenSheet,
    onEditPlayer = onEditPlayer,
    onClose = close,
    onEqualizer = onEqualizer,
    onFullVideo = onFullVideo,
    onExitVideoMode = onExitVideoMode,
)

private const val MaxOwnHeight = 0.92f
private const val FlingToClose = 1800f
