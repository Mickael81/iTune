// Custom module bottom navigation bar rendered directly from a look module's SkinBar manifest.

package com.darkxvenom.itune.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.darkxvenom.itune.R
import com.darkxvenom.itune.modules.skin.ActiveBar
import com.darkxvenom.itune.modules.skin.BarLabels
import com.darkxvenom.itune.modules.skin.BarTarget
import com.darkxvenom.itune.modules.skin.GradientKind
import com.darkxvenom.itune.modules.skin.IndicatorKind
import com.darkxvenom.itune.modules.skin.SkinBarTab
import com.darkxvenom.itune.modules.skin.SkinColor
import com.darkxvenom.itune.modules.skin.SkinProgram
import com.darkxvenom.itune.modules.skin.parseHexColor
import com.darkxvenom.itune.ui.artist.components.LocalReduceDynamicBlur
import com.darkxvenom.itune.ui.artist.components.backdrop.Backdrop
import com.darkxvenom.itune.ui.artist.components.frostedBarGlass
import com.darkxvenom.itune.ui.artist.haptics.Haptic
import com.darkxvenom.itune.ui.artist.haptics.rememberHaptics
import com.darkxvenom.itune.ui.player.SFProDisplay
import com.darkxvenom.itune.ui.player.styles.ModuleRouteRouter
import com.darkxvenom.itune.ui.player.styles.modulePageRoute
import com.darkxvenom.itune.ui.theme.LookTheme

@Composable
fun ModuleNavBar(
    active: ActiveBar,
    selectedTab: NavTab?,
    isSearchActive: Boolean,
    activeRoute: String? = null,
    onTabSelected: (NavTab) -> Unit,
    onSearchClick: () -> Unit,
    liquidGlassBackdrop: Backdrop? = null,
    blurStrengthPx: Float = 25f,
    includeNavigationBarPadding: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val bar = active.bar
    val values = active.values
    val accent = LookTheme.accent ?: MaterialTheme.colorScheme.primary
    val noBlur = LocalReduceDynamicBlur.current || LookTheme.noBlur
    val haptics = rememberHaptics()
    val effectiveTabs = remember(bar.tabs) {
        if (bar.tabs.isNotEmpty()) bar.tabs else defaultModuleNavTabs()
    }

    fun resolveColor(c: SkinColor?, fallback: Color): Color = when (c) {
        null -> fallback
        is SkinColor.Fixed -> c.color
        SkinColor.Ink -> LookTheme.ink ?: Color.White
        SkinColor.InkSoft -> LookTheme.muted ?: Color.White.copy(alpha = 0.65f)
        SkinColor.Played, SkinColor.Accent -> accent
        SkinColor.Remaining, SkinColor.Chip -> Color.White.copy(alpha = 0.16f)
        SkinColor.Cover -> Color(0xFF16161A)
        is SkinColor.Setting -> parseHexColor(values[c.key]) ?: resolveColor(c.fallback, fallback)
    }

    val shape = bar.corner?.let { RoundedCornerShape(it) } ?: RoundedCornerShape(percent = 50)
    val fills = bar.fill.map { resolveColor(it, Color(0xFF141418)) }
    val baseFillBrush = when {
        fills.isEmpty() -> SolidColor(Color(0xD9141418))
        fills.size == 1 -> SolidColor(fills[0])
        else -> when (bar.gradient) {
            GradientKind.Horizontal -> Brush.horizontalGradient(fills)
            GradientKind.Vertical -> Brush.verticalGradient(fills)
            GradientKind.Diagonal -> Brush.linearGradient(fills)
            GradientKind.Radial -> Brush.radialGradient(fills)
        }
    }

    val dockMod = Modifier
        .fillMaxWidth()
        .height(bar.height)
        .then(if (bar.shadow) Modifier.shadow(14.dp, shape) else Modifier)
        .clip(shape)
        .then(
            if (bar.glass && !noBlur && liquidGlassBackdrop != null) {
                Modifier.frostedBarGlass(
                    shape = shape,
                    backdropOverride = liquidGlassBackdrop,
                    tintColor = fills.firstOrNull()?.copy(alpha = 1f) ?: Color(0xFF131313),
                    tintAlpha = (fills.firstOrNull()?.alpha ?: 0.72f).coerceIn(0.42f, 0.92f),
                    blurStrengthPx = blurStrengthPx,
                    borderWidth = if (bar.outline) 0.75.dp else 0.dp,
                    borderColor = Color.White.copy(alpha = 0.18f),
                )
            } else {
                Modifier
                    .background(baseFillBrush, shape)
                    .then(if (bar.outline) Modifier.border(0.75.dp, LookTheme.line ?: Color.White.copy(alpha = 0.18f), shape) else Modifier)
            },
        )

    val idleInk = resolveColor(bar.color, Color.White.copy(alpha = 0.72f))
        .let { if (it.alpha < 0.08f) Color.White.copy(alpha = 0.72f) else it }
    val activeInk = resolveColor(bar.active, accent)
        .let { if (it.alpha < 0.08f) accent else it }
    val indColor = resolveColor(bar.indicator.color, activeInk.copy(alpha = 0.22f))
    val indShape = bar.indicator.corner?.let { RoundedCornerShape(it) } ?: RoundedCornerShape(percent = 50)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (includeNavigationBarPadding) Modifier.navigationBarsPadding() else Modifier)
            .padding(horizontal = bar.side, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(dockMod) {
            val prog: SkinProgram? = active.program
            val shaderSrc = bar.shader
            if (prog != null && shaderSrc != null && prog.isNative && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val brush = remember(prog) { ShaderBrush(prog.shader.asAgslPaintShader()) }
                val declared = prog.declared
                val s = prog.shader
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawBehind {
                            if ("size" in declared) s.setAgslUniform("size", size.width, size.height)
                            if ("density" in declared) s.setAgslUniform("density", density)
                            if ("tabs" in declared) s.setAgslUniform("tabs", effectiveTabs.size.toFloat())
                            if ("accent" in declared) s.setAgslColorUniform("accent", accent.toArgb())
                            shaderSrc.uniforms.forEach { (k, v) -> if (k in declared) s.setAgslUniform(k, v) }
                            drawRect(brush)
                        },
                )
            }

            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                effectiveTabs.forEach { tab ->
                    val isSelected = isTabSelected(tab.target, selectedTab, isSearchActive, activeRoute)
                    val tint by animateColorAsState(if (isSelected) activeInk else idleInk, label = "modTabTint")
                    val showLabel = when (bar.labels) {
                        BarLabels.Always -> true
                        BarLabels.Selected -> isSelected
                        BarLabels.Never -> false
                    } && !tab.label.isNullOrBlank()

                    val iconPath = if (isSelected) (tab.iconOn ?: tab.icon) else tab.icon
                    val resolvedIcon = remember(active.skin, iconPath) { iconPath?.let(active.skin::resolve) }
                    val loadableIcon = remember(resolvedIcon) { isLoadableIconAsset(resolvedIcon) }
                    var iconFailed by remember(resolvedIcon) { mutableStateOf(false) }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(vertical = 4.dp, horizontal = 2.dp)
                            .clip(indShape)
                            .then(
                                if (isSelected && bar.indicator.kind == IndicatorKind.Pill) {
                                    Modifier.background(indColor, indShape)
                                } else Modifier,
                            )
                            .clickable {
                                haptics.play(Haptic.Select)
                                when (val t = tab.target) {
                                    is BarTarget.Tab -> {
                                        when (t.route.lowercase()) {
                                            "home" -> onTabSelected(NavTab.HOME)
                                            "explore", "browse", "new" -> onTabSelected(NavTab.NEW)
                                            "radio" -> onTabSelected(NavTab.RADIO)
                                            "library" -> onTabSelected(NavTab.LIBRARY)
                                            "search", "search_input" -> onSearchClick()
                                            else -> ModuleRouteRouter.open(t.route)
                                        }
                                    }
                                    is BarTarget.Page -> ModuleRouteRouter.open(modulePageRoute(active.skin.moduleId, t.id))
                                    is BarTarget.Route -> ModuleRouteRouter.open(t.route)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            val displayLabel = localizedModuleTabLabel(tab)
                            if (resolvedIcon != null && loadableIcon && !iconFailed) {
                                AsyncImage(
                                    model = resolvedIcon,
                                    contentDescription = displayLabel,
                                    contentScale = ContentScale.Fit,
                                    colorFilter = ColorFilter.tint(tint),
                                    onError = { iconFailed = true },
                                    modifier = Modifier.size(bar.iconSize),
                                )
                            } else {
                                val resId = builtinResForTarget(tab.target)
                                if (resId != 0) {
                                    Icon(
                                        painter = painterResource(resId),
                                        contentDescription = displayLabel,
                                        tint = tint,
                                        modifier = Modifier.size(bar.iconSize),
                                    )
                                } else {
                                    Icon(
                                        imageVector = vectorForTarget(tab.target),
                                        contentDescription = displayLabel,
                                        tint = tint,
                                        modifier = Modifier.size(bar.iconSize),
                                    )
                                }
                            }
                            if (showLabel) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = displayLabel,
                                    color = tint,
                                    fontFamily = SFProDisplay,
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (isSelected && bar.indicator.kind == IndicatorKind.Dot) {
                                Spacer(Modifier.height(2.dp))
                                Box(Modifier.size(4.dp).clip(CircleShape).background(activeInk))
                            }
                            if (isSelected && bar.indicator.kind == IndicatorKind.Line) {
                                Spacer(Modifier.height(2.dp))
                                val w by animateDpAsState(20.dp, spring(), label = "indLineW")
                                Box(Modifier.width(w).height(2.dp).clip(CircleShape).background(activeInk))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun isTabSelected(
    target: BarTarget,
    selectedTab: NavTab?,
    isSearchActive: Boolean,
    activeRoute: String?,
): Boolean = when (target) {
    is BarTarget.Tab -> when (target.route.lowercase()) {
        "home" -> !isSearchActive && selectedTab == NavTab.HOME
        "explore", "browse", "new" -> !isSearchActive && selectedTab == NavTab.NEW
        "radio" -> !isSearchActive && selectedTab == NavTab.RADIO
        "library" -> !isSearchActive && selectedTab == NavTab.LIBRARY
        "search", "search_input" -> isSearchActive
        else -> activeRoute == target.route
    }
    is BarTarget.Page -> activeRoute != null && activeRoute.endsWith("/${target.id}")
    is BarTarget.Route -> activeRoute == target.route
}

private fun builtinResForTarget(target: BarTarget): Int = when (target) {
    is BarTarget.Tab -> when (target.route.lowercase()) {
        "home" -> R.drawable.ic_nav_home
        "explore", "browse", "new" -> R.drawable.ic_nav_new
        "radio" -> R.drawable.ic_nav_radio
        "library" -> R.drawable.ic_nav_library
        "search", "search_input" -> R.drawable.ic_nav_search
        else -> 0
    }
    else -> 0
}

@Composable
private fun localizedModuleTabLabel(tab: SkinBarTab): String {
    val raw = tab.label.orEmpty().trim()
    val t = tab.target
    if (t is BarTarget.Tab) {
        when (t.route.lowercase()) {
            "home" -> if (raw.isEmpty() || raw.equals("Home", true)) return stringResource(R.string.nav_home)
            "explore", "browse", "new" -> if (raw.isEmpty() || raw.equals("Explore", true) || raw.equals("New", true) || raw.equals("Browse", true)) return stringResource(R.string.ui_new)
            "radio" -> if (raw.isEmpty() || raw.equals("Radio", true)) return stringResource(R.string.ui_radio)
            "library" -> if (raw.isEmpty() || raw.equals("Library", true)) return stringResource(R.string.ui_library)
            "search", "search_input" -> if (raw.isEmpty() || raw.equals("Search", true)) return stringResource(R.string.ui_search)
        }
    }
    return raw
}

private fun defaultModuleNavTabs(): List<SkinBarTab> = listOf(
    SkinBarTab(BarTarget.Tab("home"), null, null, "Home"),
    SkinBarTab(BarTarget.Tab("browse"), null, null, "Explore"),
    SkinBarTab(BarTarget.Tab("radio"), null, null, "Radio"),
    SkinBarTab(BarTarget.Tab("library"), null, null, "Library"),
    SkinBarTab(BarTarget.Tab("search_input"), null, null, "Search"),
)

private fun isLoadableIconAsset(resolved: Any?): Boolean = when (resolved) {
    is java.io.File -> resolved.isFile && resolved.length() > 0L
    is String -> resolved.startsWith("data:", ignoreCase = true) ||
        resolved.substringBefore('?').substringBefore('#').lowercase().let { p ->
            p.endsWith(".png") ||
                p.endsWith(".jpg") ||
                p.endsWith(".jpeg") ||
                p.endsWith(".webp") ||
                p.endsWith(".gif") ||
                p.endsWith(".svg")
        }
    else -> false
}

private fun vectorForTarget(target: BarTarget): ImageVector = when (target) {
    is BarTarget.Tab -> when (target.route.lowercase()) {
        "home" -> Icons.Rounded.Home
        "explore", "browse", "new" -> Icons.Rounded.Explore
        "radio" -> Icons.Rounded.Radio
        "library" -> Icons.Rounded.LibraryMusic
        "search", "search_input" -> Icons.Rounded.Search
        "settings" -> Icons.Rounded.Settings
        else -> Icons.Rounded.Star
    }
    else -> Icons.Rounded.Star
}
