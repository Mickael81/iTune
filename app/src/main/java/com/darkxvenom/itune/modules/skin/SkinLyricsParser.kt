// parses a lyrics block's "style": "custom" definition

package com.darkxvenom.itune.modules.skin

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

internal object SkinLyricsParser {

    fun style(o: JsonObject, library: Map<String, SkinKeyframes>, shader: (JsonElement?) -> SkinShaderSource?): SkinLyricStyle {
        val color = skinColor(o.string("color")) ?: SkinColor.InkSoft
        return SkinLyricStyle(
            size = (o.float("size") ?: 26f).coerceIn(10f, 72f).sp,
            weight = skinWeight(o.string("weight")) ?: FontWeight.Bold,
            color = color,
            sung = skinColor(o.string("sung") ?: o.string("active")) ?: SkinColor.Ink,
            align = skinAlign(o.string("align")),
            gap = (o.float("gap") ?: 14f).coerceIn(0f, 80f).dp,
            anchor = (o.float("anchor") ?: 0.3f).coerceIn(0f, 1f),
            lines = (o.float("lines")?.toInt() ?: 3).coerceIn(1, 4),
            current = (o["current"] as? JsonObject)?.let(SkinAnimationParser::pose).orEmpty(),
            past = (o["past"] as? JsonObject)?.let(SkinAnimationParser::pose) ?: DefaultPast,
            next = (o["next"] as? JsonObject)?.let(SkinAnimationParser::pose) ?: DefaultNext,
            transition = SkinAnimationParser.transition(o["transition"]) ?: DefaultTransition,
            enter = (o["lineEnter"] as? JsonObject)?.let { SkinAnimationParser.timeline(it, library, SkinRepeat.Once, DefaultEnterMs) }?.copy(clock = SkinClock.Time),
            sweep = o.bool("sweep") ?: true,
            fill = shader(o["fill"]),
            effect = shader(o["effect"]),
            scale = SkinSize.of(o, scaleName = "textScale").copy(designWidth = null),
            translation = o.bool("translation") ?: false,
            wordEnter = (o["wordEnter"] as? JsonObject)?.let { SkinAnimationParser.timeline(it, library, SkinRepeat.Once, DefaultWordMs) }?.copy(clock = SkinClock.Time),
        )
    }

    private val DefaultPast = mapOf(PoseProp.Opacity to 0.35f, PoseProp.Scale to 0.94f)
    private val DefaultNext = mapOf(PoseProp.Opacity to 0.55f, PoseProp.Scale to 0.94f)
    private val DefaultTransition = SkinTransition(450, FastOutSlowInEasing, spring = true)
    private const val DefaultEnterMs = 500
    private const val DefaultWordMs = 320
}
