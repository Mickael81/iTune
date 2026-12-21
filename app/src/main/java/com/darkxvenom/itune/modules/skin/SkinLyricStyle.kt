// custom lyrics presentation model for module player blocks

package com.darkxvenom.itune.modules.skin

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit

@Immutable
data class SkinLyricStyle(
    val size: TextUnit,
    val weight: FontWeight,
    val color: SkinColor,
    val sung: SkinColor,
    val align: SkinAlign?,
    val gap: Dp,
    val anchor: Float,
    val lines: Int,
    val current: Map<PoseProp, Float>,
    val past: Map<PoseProp, Float>,
    val next: Map<PoseProp, Float>,
    val transition: SkinTransition,
    val enter: SkinTimeline?,
    val sweep: Boolean,
    val fill: SkinShaderSource?,
    val effect: SkinShaderSource?,
    val scale: SkinSize,
    val translation: Boolean,
    val wordEnter: SkinTimeline? = null,
)
