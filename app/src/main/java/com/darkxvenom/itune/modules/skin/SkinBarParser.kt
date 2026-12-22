// parses a manifest's "bar" object into a SkinBar model

package com.darkxvenom.itune.modules.skin

import androidx.compose.ui.unit.dp
import com.darkxvenom.itune.modules.security.SafeModuleRoutes
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object SkinBarParser {

    fun bar(o: JsonObject, fromZip: Boolean): SkinBar {
        val library = SkinAnimationParser.library(o["keyframes"])
        fun oneShot(name: String) = (o[name] as? JsonObject)?.let { SkinAnimationParser.timeline(it, library, SkinRepeat.Once, DefaultTapMs) }?.copy(clock = SkinClock.Time)
        val settingsInHeader = o.bool("settingsInHeader") ?: false
        return SkinBar(
            tabs = tabs(o["tabs"] ?: o["items"], settingsInHeader),
            height = (o.float("height") ?: 64f).coerceIn(40f, 72f).dp,
            side = (o.float("side") ?: o.float("margin") ?: 24f).coerceIn(0f, 48f).dp,
            corner = o.float("corner")?.coerceIn(0f, 40f)?.dp,
            glass = o.bool("glass") ?: true,
            fill = colors(o),
            gradient = when (o.string("gradient")?.lowercase()) {
                "vertical", "down" -> GradientKind.Vertical
                "diagonal" -> GradientKind.Diagonal
                "radial", "round" -> GradientKind.Radial
                else -> GradientKind.Horizontal
            },
            shader = shader(o, fromZip),
            labels = when (o.string("labels")?.lowercase()) {
                "always", "all", "true" -> BarLabels.Always
                "selected", "lit", "active" -> BarLabels.Selected
                else -> BarLabels.Never
            },
            iconSize = (o.float("iconSize") ?: 24f).coerceIn(14f, 40f).dp,
            color = skinColor(o.string("color")),
            active = skinColor(o.string("active")),
            indicator = indicator(o["indicator"]),
            drag = o.bool("drag") ?: true,
            press = oneShot("press"),
            select = oneShot("select"),
            idle = (o["idle"] as? JsonObject)?.let { SkinAnimationParser.timeline(it, library, SkinRepeat.Loop, DefaultIdleMs) },
            outline = o.bool("outline") ?: true,
            shadow = o.bool("shadow") ?: true,
            size = SkinSize.of(o),
            collapse = collapse(o["collapse"]),
            pillOverflow = o.bool("pillOverflow") ?: false,
            settingsInHeader = settingsInHeader,
        )
    }

    private fun collapse(element: JsonElement?): BarCollapseConfig? {
        if (element == null) return null
        if (element is JsonPrimitive) {
            return if (element.contentOrNull?.trim()?.lowercase() in setOf("true", "scroll", "inline")) BarCollapseConfig() else null
        }
        val o = element as? JsonObject ?: return null
        val onScroll = o.bool("onScroll") ?: o.bool("enabled") ?: true
        val standaloneRaw = o["standalone"] ?: o["detached"]
        val standalone = standaloneRaw?.let(::tab)?.target
        return BarCollapseConfig(
            onScroll = onScroll,
            condition = o.string("when")?.let(SkinAnimationParser::condition),
            thresholdDp = (o.float("threshold") ?: 50f).coerceIn(16f, 160f).dp,
            standalone = standalone,
            mergeWhenExpanded = o.bool("mergeWhenExpanded") ?: o.bool("mergeExpanded") ?: true,
            mergeMini = o.bool("mergeMini") ?: o.bool("inlineMini") ?: true,
            collapsedHeight = (o.float("height") ?: o.float("collapsedHeight") ?: 48f).coerceIn(40f, 58f).dp,
            gap = (o.float("gap") ?: 12f).coerceIn(6f, 24f).dp,
        )
    }

    private fun tabs(element: JsonElement?, settingsInHeader: Boolean): List<SkinBarTab> {
        val list = (element as? JsonArray).orEmpty().mapNotNull(::tab).distinctBy { it.target }.take(MaxTabs)
        if (list.isEmpty()) return emptyList()
        if (settingsInHeader) return list
        val keepsSettings = list.any { (it.target as? BarTarget.Tab)?.route == SettingsTab }
        return if (keepsSettings) list else list.take(MaxTabs - 1) + SkinBarTab(BarTarget.Tab(SettingsTab), null, null, null)
    }

    private fun tab(element: JsonElement): SkinBarTab? {
        val o = element as? JsonObject
        val name = (element as? JsonPrimitive)?.contentOrNull
            ?: o?.string("tab")
            ?: o?.string("id")
            ?: o?.string("key")
            ?: o?.string("target")
            ?: o?.string("name")
        val target = name?.let(::hostTab)?.let(BarTarget::Tab)
            ?: o?.string("page")?.lowercase()?.takeIf { PageId.matches(it) }?.let(BarTarget::Page)
            ?: (o?.string("route") ?: (element as? JsonPrimitive)?.contentOrNull?.takeIf { hostTab(it) == null })
                ?.trim()
                ?.trimStart('/')
                ?.let(SafeModuleRoutes::sanitize)
                ?.let { clean -> if (clean == "home" || clean == "search_input" || clean == "library" || clean == "browse" || clean == "radio" || clean == "settings") BarTarget.Tab(clean) else BarTarget.Route(clean) }
            ?: return null
        return SkinBarTab(target, o?.string("icon"), o?.string("iconOn") ?: o?.string("activeIcon"), o?.string("label")?.take(20))
    }

    private fun hostTab(raw: String): String? {
        val clean = raw.trim().lowercase()
        return when {
            clean == "home" -> "home"
            clean == "search" || clean == "search_input" || clean == "find" -> "search_input"
            clean == "browse" || clean == "new" || clean == "explore" || clean == "discover" -> "browse"
            clean == "radio" -> "radio"
            clean == "library" -> "library"
            clean == SettingsTab || clean == "setting" || clean.endsWith("_settings") -> SettingsTab
            else -> null
        }
    }

    private fun indicator(element: JsonElement?): BarIndicator {
        val o = element as? JsonObject
        val kind = when (((element as? JsonPrimitive)?.contentOrNull ?: o?.string("type"))?.trim()?.lowercase()) {
            "dot" -> IndicatorKind.Dot
            "line", "underline" -> IndicatorKind.Line
            "glow" -> IndicatorKind.Glow
            "none", "false", "off" -> IndicatorKind.None
            else -> IndicatorKind.Pill
        }
        return BarIndicator(kind, skinColor(o?.string("color")), o?.float("corner")?.coerceIn(0f, 40f)?.dp, o?.float("stroke")?.coerceIn(0.5f, 6f)?.dp)
    }

    private fun colors(o: JsonObject): List<SkinColor> =
        (o["colors"] as? JsonArray)?.mapNotNull { skinColor((it as? JsonPrimitive)?.contentOrNull) }?.take(6)
            ?: listOfNotNull(skinColor(o.string("fill") ?: o.string("background")))

    private fun shader(o: JsonObject, fromZip: Boolean): SkinShaderSource? {
        if (!fromZip) return null
        val file = o.string("shader")?.takeIf { name -> name.endsWith(".agsl", ignoreCase = true) || name.endsWith(".sksl", ignoreCase = true) } ?: return null
        return SkinShaderSource(file, shaderUniforms(o["uniforms"], BarUniforms))
    }

    private const val SettingsTab = "settings"
    private const val MaxTabs = 6
    private const val DefaultTapMs = 320
    private const val DefaultIdleMs = 2400
    private val PageId = Regex("[a-z0-9_-]{1,40}")
    val BarUniforms = setOf("size", "time", "density", "tabs", "selected", "pill", "pillShown", "pillLift", "pressed", "accent", "chrome")
}
