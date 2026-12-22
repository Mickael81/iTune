// Custom mini player bar rendered directly from a look module's SkinPlayer ("mini").

package com.darkxvenom.itune.ui.player.styles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.modules.skin.ActiveMini
import com.darkxvenom.itune.modules.skin.ModuleStyle
import com.darkxvenom.itune.ui.artist.haptics.Haptic
import com.darkxvenom.itune.ui.artist.haptics.rememberHaptics

@Composable
fun ModuleMiniPlayerBar(
    active: ActiveMini,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mini = active.mini
    val pillSpec = active.skin.miniPill
    val miniHeight = pillSpec?.height ?: 62.dp
    val sidePad = pillSpec?.side ?: 12.dp
    val shape = RoundedCornerShape(22.dp)
    val haptics = rememberHaptics()
    val density = LocalDensity.current

    val style = remember(active) {
        ModuleStyle(
            key = "${active.skin.moduleId}/mini",
            skin = active.skin,
            player = mini,
            playerName = mini.name,
            variantName = null,
            values = active.values,
        )
    }
    val actions = remember(onClick) {
        StyleActions(
            onOtherMenu = onClick,
            onCustomize = onClick,
            onCollapse = onClick,
            onClose = onClick,
        )
    }
    val context = rememberSkinContext(
        style = style,
        actions = actions,
        preview = false,
        carousel = null,
        values = active.values,
        openMenu = onClick,
        openCustomise = onClick,
    )

    var totalDrag by remember { mutableFloatStateOf(0f) }
    val thresholdPx = with(density) { 56.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = sidePad)
            .height(miniHeight)
            .clip(shape)
            .background(Color(0xE0141418), shape)
            .border(0.75.dp, Color.White.copy(alpha = 0.14f), shape)
            .pointerInput(thresholdPx) {
                detectHorizontalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onHorizontalDrag = { _, delta -> totalDrag += delta },
                    onDragEnd = {
                        when {
                            totalDrag < -thresholdPx -> {
                                haptics.play(Haptic.Tick)
                                MusicPlayerState.skipNext()
                            }
                            totalDrag > thresholdPx -> {
                                haptics.play(Haptic.Tick)
                                MusicPlayerState.skipPrevious()
                            }
                        }
                        totalDrag = 0f
                    },
                )
            }
            .clickable { onClick() },
    ) {
        CompositionLocalProvider(LocalInMiniPlayer provides true) {
            SkinBackdrop(context)
            PlayerFont(active.skin.moduleId) {
                ScaledContent(context.scale) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = mini.padding),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = mini.align.horizontal,
                    ) {
                        ColumnBlocks(mini.blocks, context, grow = true)
                    }
                }
            }
        }
    }
}
