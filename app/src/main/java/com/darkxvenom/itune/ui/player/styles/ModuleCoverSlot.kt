// Tracks the module cover slot position in the open player for smooth transitions.

package com.darkxvenom.itune.ui.player.styles

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.darkxvenom.itune.backend.MusicPlayerState

internal object ModuleCoverSlot {
    var rect: FloatArray? by mutableStateOf(null)
        private set
    var corner: Dp by mutableStateOf(0.dp)
        private set

    fun record(x: Float, y: Float, width: Float, height: Float, cornerDp: Dp) {
        val old = rect
        if (old != null && old[0] == x && old[1] == y && old[2] == width && old[3] == height && corner == cornerDp) return
        rect = floatArrayOf(x, y, width, height)
        corner = cornerDp
    }

    fun clear() {
        rect = null
        corner = 0.dp
    }

    fun handoff(progress: Float): Float = ((progress - 0.97f) / 0.03f).coerceIn(0f, 1f)
}

@Composable
internal fun Modifier.moduleCoverSlot(corner: Dp, preview: Boolean): Modifier {
    if (preview) return this
    val minWidthPx = with(LocalDensity.current) { 120.dp.toPx() }
    return this.onGloballyPositioned { coords ->
        if (!MusicPlayerState.expanded || coords.size.width < minWidthPx) return@onGloballyPositioned
        val bounds = coords.boundsInRoot()
        ModuleCoverSlot.record(bounds.left, bounds.top, bounds.width, bounds.height, corner)
    }
}
