// a look module's custom bottom navigation bar configuration

package com.darkxvenom.itune.modules.skin

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class SkinBar(
    val tabs: List<SkinBarTab>,
    val height: Dp,
    val side: Dp,
    val corner: Dp?,
    val glass: Boolean,
    val fill: List<SkinColor>,
    val gradient: GradientKind,
    val shader: SkinShaderSource?,
    val labels: BarLabels,
    val iconSize: Dp,
    val color: SkinColor?,
    val active: SkinColor?,
    val indicator: BarIndicator,
    val drag: Boolean,
    val press: SkinTimeline?,
    val select: SkinTimeline?,
    val idle: SkinTimeline?,
    val outline: Boolean,
    val shadow: Boolean,
    val size: SkinSize,
    val collapse: BarCollapseConfig? = null,
    val pillOverflow: Boolean = false,
    val settingsInHeader: Boolean = false,
)

@Immutable
data class BarCollapseConfig(
    val onScroll: Boolean = true,
    val condition: SkinCondition? = null,
    val thresholdDp: Dp = 50.dp,
    val standalone: BarTarget? = null,
    val mergeWhenExpanded: Boolean = true,
    val mergeMini: Boolean = true,
    val collapsedHeight: Dp = 48.dp,
    val gap: Dp = 12.dp,
)

@Immutable
data class SkinBarTab(val target: BarTarget, val icon: String?, val iconOn: String?, val label: String?)

@Immutable
sealed interface BarTarget {
    data class Tab(val route: String) : BarTarget
    data class Page(val id: String) : BarTarget
    data class Route(val route: String) : BarTarget
}

enum class BarLabels { Never, Selected, Always }

@Immutable
data class BarIndicator(val kind: IndicatorKind, val color: SkinColor?, val corner: Dp?, val stroke: Dp? = null)

enum class IndicatorKind { Pill, Dot, Line, Glow, None }
