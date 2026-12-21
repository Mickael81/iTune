// Renders a look module's custom lyricsPage / queuePage inside the open player.

package com.darkxvenom.itune.ui.player.styles

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.darkxvenom.itune.modules.skin.ActiveSkin
import com.darkxvenom.itune.modules.skin.ModuleStyle
import com.darkxvenom.itune.modules.skin.SkinBackground
import com.darkxvenom.itune.modules.skin.SkinPlayer
import com.darkxvenom.itune.ui.theme.LookTheme
import com.darkxvenom.itune.ui.theme.applyLookTransition

internal fun moduleHidesHandle(playerStyle: String, isModuleLyrics: Boolean = false): Boolean =
    isModuleStyleId(playerStyle) && !isModuleLyrics && ActiveSkin.style?.player?.handle == false

@Composable
internal fun ModuleLyricsOrQueuePage(
    style: ModuleStyle,
    page: SkinPlayer,
    name: String,
    open: Boolean,
    actions: StyleActions,
    onClose: () -> Unit,
    onCoveredChange: (Boolean) -> Unit,
) {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(open) {
        shown.animateTo(if (open) 1f else 0f, tween(if (open) 240 else 180))
    }
    val opaque = page.background !is SkinBackground.Player
    val currentOnCovered by rememberUpdatedState(onCoveredChange)
    LaunchedEffect(opaque) {
        snapshotFlow { opaque && shown.value >= 0.999f }.collect { currentOnCovered(it) }
    }
    val visible by remember(open) { derivedStateOf { open || shown.value >= 0.001f } }
    if (!visible) return

    val pageStyle = remember(style, page, name) {
        ModuleStyle("${style.key}#$name", style.skin, page, style.playerName, style.variantName, style.values)
    }
    val pageActions = remember(actions, onClose) { actions.closingWith(onClose) }
    val context = rememberSkinContext(pageStyle, pageActions, preview = false, carousel = null, values = style.values, openMenu = {}, openCustomise = {})
    val top = if (style.player.handle) 40.dp else 12.dp
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = shown.value.coerceIn(0f, 1f)
                if (LookTheme.flickerMotion) {
                    applyLookTransition(p)
                } else {
                    alpha = p
                    translationY = (1f - p) * 48.dp.toPx()
                }
                compositingStrategy = CompositingStrategy.ModulateAlpha
            },
    ) {
        SkinBackdrop(context)
        PlayerFont(style.skin.moduleId) {
            ScaledContent(context.scale) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (page.scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(start = page.padding, end = page.padding, top = top, bottom = 16.dp),
                    horizontalAlignment = page.align.horizontal,
                ) {
                    ColumnBlocks(page.blocks, context, grow = !page.scroll)
                }
            }
        }
    }
}
