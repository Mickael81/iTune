// Adjusts velocity tracking for rotated player containers so scrolling flings naturally.

package com.darkxvenom.itune.ui.player.styles

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.pointer.util.VelocityTrackerAddPointsFix

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TurnedFlingFix(active: Boolean = true) {
    if (!active) return
    DisposableEffect(Unit) {
        TurnedFrames.open()
        onDispose { TurnedFrames.close() }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
private object TurnedFrames {
    private var count = 0

    fun open() {
        if (count++ == 0) VelocityTrackerAddPointsFix = false
    }

    fun close() {
        if (--count == 0) VelocityTrackerAddPointsFix = true
    }
}
