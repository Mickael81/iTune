// puts the values of every look module that's on onto iTune's look settings, and gives the user's own back once no look sets them

package com.darkxvenom.itune.modules

import android.content.Context
import com.darkxvenom.itune.data.library.SettingsStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

internal object LookSetting {
    const val PLAYER_STYLE = "player_style"
    const val COVER_ROUNDING = "cover_rounding"
    const val FULL_SCREEN_COVER = "full_screen_cover"
    const val DYNAMIC_COLORING = "dynamic_coloring"
    const val ANIMATED_ARTWORK = "animated_artwork"
    const val CANVAS_ALL_PLAYERS = "canvas_all_players"
    const val HIDE_QUALITY_TAG = "hide_quality_tag"
    const val HIDE_VOLUME_BAR = "hide_volume_bar"
    const val BLUR = "blur"
    const val BLUR_STRENGTH = "blur_strength"
    const val PROGRESSIVE_BLUR = "progressive_blur"
    const val ELEMENT_BLUR = "element_blur"
    const val BLUR_HIGH_QUALITY = "blur_high_quality"
    const val IPOD_THEME = "ipod_theme"
    const val IPOD_WHEEL = "ipod_wheel"
    const val BOTTOM_BAR = "bottom_bar"
    const val NAV_BAR_LABELS = "nav_bar_labels"
    const val FLAGSHIP_BACKDROP = "flagship_backdrop"
    const val FLAGSHIP_COVER_STYLE = "flagship_cover_style"
}

internal object ModuleLooks {

    private const val PREFS_NAME = "itune_module_looks_holds"
    private const val KEY_HOLDS = "held"
    private val lock = Mutex()

    /** puts the looks that are on onto iTune's settings, the first in [looks] winning where two set the same one, and gives back the user's own where none does anymore */
    suspend fun sync(context: Context, looks: List<Map<String, String>>) = lock.withLock {
        val app = context.applicationContext
        SettingsStore.ensureInit(app)
        val backups = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val wanted = LinkedHashMap<String, String>()
        looks.forEach { look ->
            look.forEach { (rawName, rawValue) ->
                val name = normalizeKey(rawName)
                if (name !in wanted && Settings[name]?.normalise(rawValue) != null) {
                    wanted[name] = rawValue
                }
            }
        }
        val held = readHolds(backups)

        // Restore anything no longer set by any active look
        (held.keys - wanted.keys).forEach { name ->
            val hold = held.remove(name) ?: return@forEach
            val setting = Settings[name] ?: return@forEach
            if (setting.read() != hold.wanted) return@forEach
            setting.restore(app, hold.own)
        }

        // Apply wanted values while preserving the user's original value
        wanted.forEach { (name, raw) ->
            val setting = Settings.getValue(name)
            val value = setting.normalise(raw) ?: return@forEach
            val hold = held[name]
            if (hold != null && hold.wanted == value) return@forEach
            held[name] = Hold(own = hold?.own ?: setting.read(), wanted = value)
            setting.write(app, raw)
        }

        writeHolds(backups, held)
    }

    private fun normalizeKey(raw: String): String = when (raw.trim().lowercase().replace('-', '_')) {
        "playerstyle", "player_style" -> LookSetting.PLAYER_STYLE
        "coverrounding", "cover_rounding", "cover_corner_radius", "thumbnail_corner_radius" -> LookSetting.COVER_ROUNDING
        "fullscreen_cover", "full_screen_cover", "full_screen_cover_art" -> LookSetting.FULL_SCREEN_COVER
        "dynamic_theme", "dynamic_coloring", "player_dynamic_coloring" -> LookSetting.DYNAMIC_COLORING
        "animated_artwork", "canvas" -> LookSetting.ANIMATED_ARTWORK
        "canvas_all_players", "canvas_in_all_players" -> LookSetting.CANVAS_ALL_PLAYERS
        "hide_quality_tag" -> LookSetting.HIDE_QUALITY_TAG
        "hide_volume_bar" -> LookSetting.HIDE_VOLUME_BAR
        "blur" -> LookSetting.BLUR
        "blur_strength", "blur_strength_px" -> LookSetting.BLUR_STRENGTH
        "progressive_blur", "progressive_blur_enabled" -> LookSetting.PROGRESSIVE_BLUR
        "element_blur", "element_blur_enabled" -> LookSetting.ELEMENT_BLUR
        "blur_quality", "blur_high_quality" -> LookSetting.BLUR_HIGH_QUALITY
        "ipod_theme" -> LookSetting.IPOD_THEME
        "ipod_wheel", "ipod_wheel_color" -> LookSetting.IPOD_WHEEL
        "bottom_bar", "nav_bar", "nav_bar_style" -> LookSetting.BOTTOM_BAR
        "nav_bar_labels", "nav_bar_show_labels" -> LookSetting.NAV_BAR_LABELS
        "flagship_backdrop", "player_background" -> LookSetting.FLAGSHIP_BACKDROP
        "flagship_cover_style" -> LookSetting.FLAGSHIP_COVER_STYLE
        else -> raw.trim().lowercase().replace('-', '_')
    }

    private class Hold(val own: String, val wanted: String)

    private fun readHolds(prefs: android.content.SharedPreferences): MutableMap<String, Hold> {
        val saved = prefs.getString(KEY_HOLDS, null)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return mutableMapOf()
        val out = mutableMapOf<String, Hold>()
        val keys = saved.keys()
        while (keys.hasNext()) {
            val name = keys.next()
            val obj = saved.optJSONObject(name) ?: continue
            out[name] = Hold(own = obj.optString("own"), wanted = obj.optString("wanted"))
        }
        return out
    }

    private fun writeHolds(prefs: android.content.SharedPreferences, held: Map<String, Hold>) {
        val json = JSONObject()
        held.forEach { (name, hold) ->
            json.put(name, JSONObject().put("own", hold.own).put("wanted", hold.wanted))
        }
        prefs.edit().putString(KEY_HOLDS, json.toString()).apply()
    }

    private interface SettingSpec {
        fun read(): String
        fun normalise(raw: String): String?
        fun write(context: Context, raw: String)
        fun restore(context: Context, own: String)
    }

    private fun boolSetting(
        getter: () -> Boolean,
        setter: (Context, Boolean) -> Unit,
        invert: Boolean = false,
    ) = object : SettingSpec {
        override fun read(): String = getter().toString()
        override fun normalise(raw: String): String? = raw.trim().lowercase().toBooleanStrictOrNull()?.let { (if (invert) !it else it).toString() }
        override fun write(context: Context, raw: String) {
            raw.trim().lowercase().toBooleanStrictOrNull()?.let { setter(context, if (invert) !it else it) }
        }
        override fun restore(context: Context, own: String) {
            own.toBooleanStrictOrNull()?.let { setter(context, it) }
        }
    }

    private fun intSetting(
        range: IntRange,
        getter: () -> Int,
        setter: (Context, Int) -> Unit,
    ) = object : SettingSpec {
        override fun read(): String = getter().toString()
        override fun normalise(raw: String): String? = raw.trim().toFloatOrNull()?.toInt()?.takeIf { it in range }?.toString()
        override fun write(context: Context, raw: String) {
            raw.trim().toFloatOrNull()?.toInt()?.takeIf { it in range }?.let { setter(context, it) }
        }
        override fun restore(context: Context, own: String) {
            own.toIntOrNull()?.takeIf { it in range }?.let { setter(context, it) }
        }
    }

    private fun floatSetting(
        range: ClosedFloatingPointRange<Float>,
        getter: () -> Float,
        setter: (Context, Float) -> Unit,
    ) = object : SettingSpec {
        override fun read(): String = getter().toString()
        override fun normalise(raw: String): String? = raw.trim().toFloatOrNull()?.takeIf { it in range }?.toString()
        override fun write(context: Context, raw: String) {
            raw.trim().toFloatOrNull()?.takeIf { it in range }?.let { setter(context, it) }
        }
        override fun restore(context: Context, own: String) {
            own.toFloatOrNull()?.takeIf { it in range }?.let { setter(context, it) }
        }
    }

    private fun stringSetting(
        getter: () -> String,
        setter: (Context, String) -> Unit,
        mapValue: (String) -> String?,
    ) = object : SettingSpec {
        override fun read(): String = getter()
        override fun normalise(raw: String): String? = mapValue(raw)
        override fun write(context: Context, raw: String) {
            mapValue(raw)?.let { setter(context, it) }
        }
        override fun restore(context: Context, own: String) {
            setter(context, own)
        }
    }

    private val Settings: Map<String, SettingSpec> = mapOf(
        LookSetting.PLAYER_STYLE to stringSetting(
            getter = { SettingsStore.state.value.playerStyle },
            setter = { ctx, v -> SettingsStore.setString(ctx, SettingsStore.KEY_PLAYER_STYLE, v) },
            mapValue = { raw ->
                val clean = raw.trim()
                if (clean.startsWith("module:", ignoreCase = true)) {
                    clean
                } else when (clean.lowercase()) {
                    "primary", "dynamic" -> SettingsStore.PLAYER_STYLE_PRIMARY
                    "secondary", "static", "classic" -> SettingsStore.PLAYER_STYLE_SECONDARY
                    "flagship" -> SettingsStore.PLAYER_STYLE_FLAGSHIP
                    "turntable", "vinyl" -> SettingsStore.PLAYER_STYLE_TURNTABLE
                    "ipod", "classic_ipod" -> SettingsStore.PLAYER_STYLE_IPOD
                    "standby", "bedside" -> SettingsStore.PLAYER_STYLE_STANDBY
                    "big_clock", "big clock", "clock" -> SettingsStore.PLAYER_STYLE_STANDBY_CLOCK
                    "editorial", "poster" -> SettingsStore.PLAYER_STYLE_POSTER
                    "timeline" -> SettingsStore.PLAYER_STYLE_TIMELINE
                    "lyrics_stage", "lyrics stage" -> SettingsStore.PLAYER_STYLE_LYRICS_STAGE
                    "video" -> SettingsStore.PLAYER_STYLE_VIDEO
                    "module", "skin", "custom" -> SettingsStore.PLAYER_STYLE_MODULE
                    else -> null
                }
            },
        ),
        LookSetting.COVER_ROUNDING to intSetting(
            range = 0..45,
            getter = { SettingsStore.state.value.coverCornerRadius },
            setter = { ctx, v -> SettingsStore.setInt(ctx, SettingsStore.KEY_COVER_CORNER_RADIUS, v) },
        ),
        LookSetting.FULL_SCREEN_COVER to boolSetting(
            getter = { SettingsStore.state.value.fullScreenCoverArt },
            setter = { ctx, v -> SettingsStore.setBoolean(ctx, SettingsStore.KEY_FULL_SCREEN_COVER_ART, v) },
        ),
        LookSetting.DYNAMIC_COLORING to boolSetting(
            getter = { SettingsStore.state.value.playerDynamicColoring },
            setter = { ctx, v -> SettingsStore.setBoolean(ctx, SettingsStore.KEY_PLAYER_DYNAMIC_COLORING, v) },
        ),
        LookSetting.ANIMATED_ARTWORK to boolSetting(
            getter = { SettingsStore.state.value.animatedArtwork },
            setter = { ctx, v -> SettingsStore.setBoolean(ctx, SettingsStore.KEY_ANIMATED_ARTWORK, v) },
        ),
        LookSetting.CANVAS_ALL_PLAYERS to boolSetting(
            getter = { SettingsStore.state.value.canvasInAllPlayers },
            setter = { ctx, v -> SettingsStore.setBoolean(ctx, SettingsStore.KEY_CANVAS_IN_ALL_PLAYERS, v) },
        ),
        LookSetting.HIDE_QUALITY_TAG to boolSetting(
            getter = { SettingsStore.state.value.hideQualityTag },
            setter = { ctx, v -> SettingsStore.setBoolean(ctx, SettingsStore.KEY_HIDE_QUALITY_TAG, v) },
        ),
        LookSetting.HIDE_VOLUME_BAR to boolSetting(
            getter = { SettingsStore.state.value.hideVolumeBar },
            setter = { ctx, v -> SettingsStore.setBoolean(ctx, SettingsStore.KEY_HIDE_VOLUME_BAR, v) },
        ),
        LookSetting.BLUR to boolSetting(
            getter = { SettingsStore.state.value.disableBlurEffects },
            setter = { ctx, v -> SettingsStore.setBoolean(ctx, SettingsStore.KEY_DISABLE_BLUR_EFFECTS, v) },
            invert = true,
        ),
        LookSetting.BLUR_STRENGTH to floatSetting(
            range = 10f..50f,
            getter = { SettingsStore.state.value.blurStrengthPx },
            setter = { ctx, v -> SettingsStore.setFloat(ctx, SettingsStore.KEY_BLUR_STRENGTH_PX, v) },
        ),
        LookSetting.PROGRESSIVE_BLUR to boolSetting(
            getter = { SettingsStore.state.value.progressiveBlurEnabled },
            setter = { ctx, v -> SettingsStore.setBoolean(ctx, SettingsStore.KEY_PROGRESSIVE_BLUR, v) },
        ),
        LookSetting.ELEMENT_BLUR to boolSetting(
            getter = { SettingsStore.state.value.elementBlurEnabled },
            setter = { ctx, v -> SettingsStore.setBoolean(ctx, SettingsStore.KEY_ELEMENT_BLUR, v) },
        ),
        LookSetting.BLUR_HIGH_QUALITY to stringSetting(
            getter = { SettingsStore.state.value.blurHighQuality.toString() },
            setter = { ctx, v -> SettingsStore.setBoolean(ctx, SettingsStore.KEY_BLUR_HIGH_QUALITY, v.toBoolean()) },
            mapValue = { raw ->
                when (raw.trim().lowercase()) {
                    "high", "true", "full" -> "true"
                    "low", "medium", "false", "fast" -> "false"
                    else -> null
                }
            },
        ),
        LookSetting.BOTTOM_BAR to stringSetting(
            getter = { SettingsStore.state.value.navBarStyle },
            setter = { ctx, v -> SettingsStore.setString(ctx, SettingsStore.KEY_NAV_BAR_STYLE, v) },
            mapValue = { raw ->
                when (raw.trim().lowercase()) {
                    "floating", "pill", "glass" -> SettingsStore.NAV_BAR_STYLE_FLOATING
                    "compact" -> SettingsStore.NAV_BAR_STYLE_COMPACT
                    "classic" -> SettingsStore.NAV_BAR_STYLE_CLASSIC
                    "minimal" -> SettingsStore.NAV_BAR_STYLE_MINIMAL
                    "module", "skin", "custom" -> SettingsStore.NAV_BAR_STYLE_MODULE
                    else -> null
                }
            },
        ),
        LookSetting.NAV_BAR_LABELS to boolSetting(
            getter = { SettingsStore.state.value.navBarShowLabels },
            setter = { ctx, v -> SettingsStore.setBoolean(ctx, SettingsStore.KEY_NAV_BAR_SHOW_LABELS, v) },
        ),
        LookSetting.IPOD_THEME to stringSetting(
            getter = { SettingsStore.state.value.ipodTheme },
            setter = { ctx, v -> SettingsStore.setString(ctx, SettingsStore.KEY_IPOD_THEME, v) },
            mapValue = { raw -> raw.trim().replaceFirstChar { it.uppercase() }.takeIf { it.isNotBlank() } },
        ),
        LookSetting.IPOD_WHEEL to stringSetting(
            getter = { SettingsStore.state.value.ipodWheelColor },
            setter = { ctx, v -> SettingsStore.setString(ctx, SettingsStore.KEY_IPOD_WHEEL_COLOR, v) },
            mapValue = { raw -> raw.trim().replaceFirstChar { it.uppercase() }.takeIf { it.isNotBlank() } },
        ),
        LookSetting.FLAGSHIP_BACKDROP to stringSetting(
            getter = { SettingsStore.state.value.flagshipBackdrop },
            setter = { ctx, v -> SettingsStore.setString(ctx, SettingsStore.KEY_FLAGSHIP_BACKDROP, v) },
            mapValue = { raw -> raw.trim().replaceFirstChar { it.uppercase() }.takeIf { it.isNotBlank() } },
        ),
        LookSetting.FLAGSHIP_COVER_STYLE to stringSetting(
            getter = { SettingsStore.state.value.flagshipCoverStyle },
            setter = { ctx, v -> SettingsStore.setString(ctx, SettingsStore.KEY_FLAGSHIP_COVER_STYLE, v) },
            mapValue = { raw -> raw.trim().replaceFirstChar { it.uppercase() }.takeIf { it.isNotBlank() } },
        ),
    )
}
