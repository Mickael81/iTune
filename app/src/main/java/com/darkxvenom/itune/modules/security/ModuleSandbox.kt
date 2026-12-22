// keeps module shaders, routes, settings, URLs, and callers inside strict sandbox boundaries

package com.darkxvenom.itune.modules.security

import android.content.Context
import com.darkxvenom.itune.audio.AudioEngineManager
import com.darkxvenom.itune.data.library.SettingsStore
import java.io.File
import java.net.URI
import java.util.ArrayDeque
import java.util.concurrent.ConcurrentHashMap

internal object SecretGuard {
    private val SecretKeys = setOf(
        "cookie", "token", "secret", "password", "pass", "auth", "authorization",
        "apikey", "api_key", "sp_dc", "spdc", "sapisid", "psid", "session",
    )

    fun looksLikeSecretProbe(key: String): Boolean {
        val clean = key.trim().lowercase().replace("-", "_")
        return SecretKeys.any { it in clean }
    }

    fun containsSecret(value: String?): Boolean {
        if (value.isNullOrBlank()) return false
        val low = value.lowercase()
        return low.contains("bearer ") || low.contains("sapisid=") || low.contains("sp_dc=")
    }

    fun redact(text: String): String = text
}

internal object ModuleSanitizer {
    private val UnsafeChars = Regex("[^a-z0-9._-]")
    private val ValidId = Regex("^[a-zA-Z0-9][a-zA-Z0-9._-]{0,79}$")
    private val ValidNavArg = Regex("^[A-Za-z0-9._~:+=-]{1,160}$")
    private val ReservedIds = setOf("youtube", "settings", "source_modules", "module_browser", "module_looks", "default")

    fun safeSegment(raw: String): String {
        val cleaned = raw.trim().lowercase()
            .replace(UnsafeChars, "-")
            .replace(Regex("\\.{2,}"), "-")
            .trimStart('.')
            .trimEnd('.')
        return cleaned.take(80).ifBlank { "module" }
    }

    fun safeChild(root: File, vararg parts: String): File? {
        if (parts.isEmpty()) return null
        val base = runCatching { root.canonicalFile }.getOrNull() ?: return null
        var cur = base
        for (part in parts) {
            if (part.isBlank() || part == "." || part == ".." || '/' in part || '\\' in part || '\u0000' in part) return null
            cur = File(cur, part)
        }
        val resolved = runCatching { cur.canonicalFile }.getOrNull() ?: return null
        val prefix = base.path.trimEnd(File.separatorChar) + File.separatorChar
        return resolved.takeIf { it.path.startsWith(prefix) }
    }

    fun isValidModuleId(id: String): Boolean {
        val trimmed = id.trim()
        if (!ValidId.matches(trimmed) || ".." in trimmed) return false
        return trimmed.lowercase() !in ReservedIds
    }

    fun safeNavArg(raw: String?): String? {
        val trimmed = raw?.trim() ?: return null
        if (trimmed.isEmpty() || ".." in trimmed) return null
        return trimmed.takeIf { ValidNavArg.matches(it) }
    }
}

internal object ModuleUrlGuard {
    fun isSafeRemoteUrl(raw: String?): Boolean {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty() || text.length > 4096) return false
        if (text.any { it.code < 0x20 || it.code == 0x7F }) return false
        val uri = runCatching { URI(text) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme != "https" && scheme != "http") return false
        if (!uri.rawUserInfo.isNullOrEmpty()) return false
        val host = uri.host?.lowercase()?.trimEnd('.')?.takeIf { it.isNotBlank() } ?: return false
        if (host == "localhost" || host.endsWith(".localhost")) return false
        return true
    }
}

internal object ShaderSecurityGuard {
    private const val MaxBytes = 64 * 1024
    private const val MaxLoopIterations = 256
    private val ForbiddenTokens = Regex("""\bwhile\b|\bdo\s*\{|\brecursion\b|\bdiscard\s*;\s*while\b""", RegexOption.IGNORE_CASE)
    private val ForBound = Regex("""\bfor\s*\([^;]*;[^;]*?(?:<|<=)\s*(\d+)\s*;""")

    fun validate(source: String): String? {
        if (source.length > MaxBytes) return "Shader exceeds 64 KB size limit."
        if (ForbiddenTokens.containsMatchIn(source)) return "Unsupported loop construct in shader."
        var depth = 0
        var maxDepth = 0
        for (ch in source) {
            when (ch) {
                '{' -> {
                    depth++
                    if (depth > maxDepth) maxDepth = depth
                }
                '}' -> depth--
            }
            if (depth < 0) return "Unbalanced braces in shader."
        }
        if (depth != 0) return "Unclosed block in shader."
        if (maxDepth > 12) return "Shader nesting depth too high."
        ForBound.findAll(source).forEach { m ->
            val n = m.groupValues[1].toIntOrNull() ?: 0
            if (n > MaxLoopIterations) return "Shader loop limit exceeded ($n > $MaxLoopIterations)."
        }
        return null
    }
}

internal object SafeModuleRoutes {
    private val SafePattern = Regex("""^[a-z0-9_/-]{1,120}$""")
    private val SensitiveRoutes = setOf(
        "login", "google_login", "spotify_login", "backup", "restore", "proxy", "account",
        "accounts", "auth", "token", "cookies", "discord", "lastfm",
    )

    fun isSensitiveRoute(route: String?): Boolean {
        val clean = route?.trim()?.lowercase()?.substringBefore('?')?.substringBefore('/') ?: return false
        return clean in SensitiveRoutes
    }

    fun isSafeSettingsRoute(route: String): Boolean {
        val low = route.trim().lowercase()
        return low in setOf("itune_settings", "settings", "settings_hub", "modules", "audio_lab", "equalizer", "sources") ||
            low.endsWith("_settings") ||
            low.startsWith("module_page/") ||
            low.startsWith("module/")
    }

    fun sanitize(raw: String?): String? {
        val trimmed = raw?.trim() ?: return null
        if (trimmed.isEmpty() || ".." in trimmed || '?' in trimmed) return null
        val normalized = if (trimmed.endsWith("_settings", ignoreCase = true)) {
            "itune_settings"
        } else trimmed
        return normalized.takeIf { !isSensitiveRoute(it) && SafePattern.matches(it.lowercase()) }
    }
}

internal object SafeAppSettings {
    sealed class Spec(
        val id: String,
        val category: String,
        val title: String,
        val description: String,
    )

    class Toggle(
        id: String,
        category: String,
        title: String,
        description: String,
        val read: () -> Boolean,
        val write: (Context, Boolean) -> Unit,
    ) : Spec(id, category, title, description)

    class Choice(
        id: String,
        category: String,
        title: String,
        description: String,
        val options: List<Pair<String, String>>,
        val read: () -> String,
        val write: (Context, String) -> Unit,
    ) : Spec(id, category, title, description)

    class Slider(
        id: String,
        category: String,
        title: String,
        description: String,
        val default: Float,
        val min: Float,
        val max: Float,
        val step: Float,
        val unit: String,
        val read: () -> Float,
        val write: (Context, Float) -> Unit,
    ) : Spec(id, category, title, description)

    val All: List<Spec> = listOf(
        Toggle(
            "blur", "blur", "Blur effects", "Frosted glass & backdrop blur",
            read = { !SettingsStore.state.value.disableBlurEffects },
            write = { ctx, on -> SettingsStore.setBoolean(ctx, SettingsStore.KEY_DISABLE_BLUR_EFFECTS, !on) },
        ),
        Toggle(
            "progressiveblur", "blur", "Progressive blur", "Smooth gradient blur along sheet edges",
            read = { SettingsStore.state.value.progressiveBlurEnabled },
            write = { ctx, on -> SettingsStore.setBoolean(ctx, SettingsStore.KEY_PROGRESSIVE_BLUR, on) },
        ),
        Toggle(
            "elementblur", "blur", "Element blur", "Translucent blur behind player pills & cards",
            read = { SettingsStore.state.value.elementBlurEnabled },
            write = { ctx, on -> SettingsStore.setBoolean(ctx, SettingsStore.KEY_ELEMENT_BLUR, on) },
        ),
        Slider(
            "blurstrength", "blur", "Blur radius", "Intensity of liquid glass blur",
            default = 25f, min = 10f, max = 50f, step = 1f, unit = "px",
            read = { SettingsStore.state.value.blurStrengthPx },
            write = { ctx, v -> SettingsStore.setFloat(ctx, SettingsStore.KEY_BLUR_STRENGTH_PX, v) },
        ),
        Toggle(
            "dynamiccoloring", "customisation", "Dynamic theme colors", "Tint player controls from album artwork",
            read = { SettingsStore.state.value.playerDynamicColoring },
            write = { ctx, on -> SettingsStore.setBoolean(ctx, SettingsStore.KEY_PLAYER_DYNAMIC_COLORING, on) },
        ),
        Slider(
            "coverrounding", "customisation", "Cover corner radius", "Rounded corners for album artwork",
            default = 16f, min = 0f, max = 45f, step = 1f, unit = "dp",
            read = { SettingsStore.state.value.coverCornerRadius.toFloat() },
            write = { ctx, v -> SettingsStore.setInt(ctx, SettingsStore.KEY_COVER_CORNER_RADIUS, v.toInt()) },
        ),
        Toggle(
            "fullscreencover", "customisation", "Full-screen artwork", "Extend cover artwork edge to edge",
            read = { SettingsStore.state.value.fullScreenCoverArt },
            write = { ctx, on -> SettingsStore.setBoolean(ctx, SettingsStore.KEY_FULL_SCREEN_COVER_ART, on) },
        ),
        Toggle(
            "animatedcanvas", "canvas", "Animated Canvas", "Loop motion artwork when available",
            read = { SettingsStore.state.value.animatedArtwork },
            write = { ctx, on ->
                SettingsStore.setBoolean(ctx, SettingsStore.KEY_ANIMATED_ARTWORK, on)
                SettingsStore.setBoolean(ctx, SettingsStore.KEY_CANVAS_IN_ALL_PLAYERS, on)
            },
        ),
        Toggle(
            "formatbadge", "now_playing", "Audio quality badge", "Show codec badge on the player",
            read = { !SettingsStore.state.value.hideQualityTag },
            write = { ctx, on -> SettingsStore.setBoolean(ctx, SettingsStore.KEY_HIDE_QUALITY_TAG, !on) },
        ),
        Toggle(
            "volumebar", "now_playing", "Volume bar", "Show interactive volume bar in player",
            read = { !SettingsStore.state.value.hideVolumeBar },
            write = { ctx, on -> SettingsStore.setBoolean(ctx, SettingsStore.KEY_HIDE_VOLUME_BAR, !on) },
        ),
        Toggle(
            "navlabels", "customisation", "Nav bar labels", "Show titles under floating nav icons",
            read = { SettingsStore.state.value.navBarShowLabels },
            write = { ctx, on -> SettingsStore.setBoolean(ctx, SettingsStore.KEY_NAV_BAR_SHOW_LABELS, on) },
        ),
        Toggle(
            "tactilehaptics", "behaviour", "Tactile haptics", "Vibrate on UI controls & buttons",
            read = { SettingsStore.state.value.tactileHaptics },
            write = { ctx, on -> SettingsStore.setBoolean(ctx, SettingsStore.KEY_TACTILE_HAPTICS, on) },
        ),
        Toggle(
            "spatialaudio", "audio_lab", "Spatial Audio", "Enable virtual 3D spatial sound stage",
            read = { SettingsStore.state.value.spatialAudioMode != "Off" },
            write = { ctx, on -> SettingsStore.setString(ctx, SettingsStore.KEY_SPATIAL_AUDIO, if (on) "Headphone" else "Off") },
        ),
        Toggle(
            "dolbyatmos", "audio_lab", "Dolby Atmos FX", "Immersive multi-dimensional soundfield enhancement",
            read = { AudioEngineManager.state.value.dolbyAtmosEnabled },
            write = { _, on -> AudioEngineManager.setDolbyAtmosEnabled(on) },
        ),
        Toggle(
            "dolbywidth", "audio_lab", "Wide Stage", "Expand Atmos stereo stage width",
            read = { AudioEngineManager.state.value.dolbyWidthWide },
            write = { _, on -> AudioEngineManager.setDolbyWidthWide(on) },
        ),
        Toggle(
            "eightdaudio", "audio_lab", "8D Orbit Audio", "Smoothly pan sound around your head",
            read = { AudioEngineManager.state.value.eightDAudioEnabled },
            write = { _, on -> AudioEngineManager.setEightDAudioEnabled(on) },
        ),
        Slider(
            "eightdlevel", "audio_lab", "8D Orbit Speed", "Rotation speed across stereo headphones",
            default = 4f, min = 1f, max = 16f, step = 1f, unit = "x",
            read = { AudioEngineManager.state.value.eightDAudioLevel.toFloat() },
            write = { _, v -> AudioEngineManager.setEightDAudioLevel(v.toInt().coerceIn(1, 16)) },
        ),
        Slider(
            "spatialwidth", "audio_lab", "Spatial Width", "Stereo soundstage expansion percentage",
            default = 140f, min = 100f, max = 300f, step = 5f, unit = "%",
            read = { AudioEngineManager.state.value.spatialWidth * 100f },
            write = { _, v -> AudioEngineManager.setSpatialWidth((v / 100f).coerceIn(1.0f, 3.0f)) },
        ),
        Toggle(
            "spatialcrossfeed", "audio_lab", "Binaural Crossfeed", "Blend natural speaker crosstalk for headphones",
            read = { AudioEngineManager.state.value.spatialCrossfeed },
            write = { _, on -> AudioEngineManager.setSpatialCrossfeed(on) },
        ),
        Toggle(
            "equalizer", "audio_lab", "10-Band Equalizer", "Master parametric equalizer processing",
            read = { AudioEngineManager.state.value.eqEnabled },
            write = { _, on -> AudioEngineManager.setEqualizerEnabled(on) },
        ),
        Slider(
            "eqpreamp", "audio_lab", "EQ Preamp Gain", "Input gain staging before frequency bands",
            default = 0f, min = -12f, max = 6f, step = 1f, unit = " dB",
            read = { AudioEngineManager.state.value.eqPreampDb.toFloat() },
            write = { _, v -> AudioEngineManager.setEqPreampDb(v.toDouble().coerceIn(-12.0, 6.0)) },
        ),
        Toggle(
            "lowpass", "audio_lab", "Analog Low-Pass Filter", "Roll off harsh highs for warm vinyl character",
            read = { AudioEngineManager.state.value.lowPassFilterEnabled },
            write = { _, on -> AudioEngineManager.setLowPassFilterEnabled(on) },
        ),
        Toggle(
            "djecho", "audio_lab", "Club Echo FX", "Atmospheric studio delay tail",
            read = { AudioEngineManager.state.value.echoEnabled },
            write = { _, on -> AudioEngineManager.setEchoEnabled(on) },
        ),
        Slider(
            "djboost", "audio_lab", "Club Bass & Loudness", "Live headroom boost from 100% to 200%",
            default = 100f, min = 100f, max = 200f, step = 5f, unit = "%",
            read = { AudioEngineManager.state.value.djBoostPercent.toFloat() },
            write = { _, v -> AudioEngineManager.setDjBoostPercent(v.toInt().coerceIn(100, 200)) },
        ),
        Toggle(
            "audionormalization", "audio_lab", "Sound Check Normalization", "Keep loudness consistent across tracks",
            read = { AudioEngineManager.state.value.normalizationEnabled },
            write = { _, on -> AudioEngineManager.setNormalizationEnabled(on) },
        ),
        Toggle(
            "bitperfect", "audio_lab", "Bit-Perfect Output", "Bypass resampling for external DACs",
            read = { AudioEngineManager.state.value.bitPerfectEnabled },
            write = { _, on -> AudioEngineManager.setBitPerfectEnabled(on) },
        ),
        Choice(
            "playerstyle", "customisation", "Player Design", "Switch active full-screen player layout",
            options = listOf(
                SettingsStore.PLAYER_STYLE_MODULE to "Module",
                SettingsStore.PLAYER_STYLE_PRIMARY to "Primary",
                SettingsStore.PLAYER_STYLE_SECONDARY to "Secondary",
                SettingsStore.PLAYER_STYLE_FLAGSHIP to "Flagship",
                SettingsStore.PLAYER_STYLE_POSTER to "Poster",
                SettingsStore.PLAYER_STYLE_TURNTABLE to "Turntable",
                SettingsStore.PLAYER_STYLE_TIMELINE to "Timeline",
                SettingsStore.PLAYER_STYLE_LYRICS_STAGE to "Lyrics Stage",
                SettingsStore.PLAYER_STYLE_VIDEO to "Video",
            ),
            read = { SettingsStore.state.value.playerStyle },
            write = { ctx, value -> SettingsStore.setPlayerStyle(ctx, value) },
        ),
        Choice(
            "navbarstyle", "customisation", "Navigation Bar Style", "Switch bottom bar presentation",
            options = listOf(
                SettingsStore.NAV_BAR_STYLE_FLOATING to "Floating",
                SettingsStore.NAV_BAR_STYLE_COMPACT to "Compact",
                SettingsStore.NAV_BAR_STYLE_CLASSIC to "Classic",
                SettingsStore.NAV_BAR_STYLE_MINIMAL to "Minimal",
                SettingsStore.NAV_BAR_STYLE_MODULE to "Module",
            ),
            read = { SettingsStore.state.value.navBarStyle },
            write = { ctx, value -> SettingsStore.setString(ctx, SettingsStore.KEY_NAV_BAR_STYLE, SettingsStore.normalizeNavBarStyle(value)) },
        ),
        Choice(
            "lyricsmotion", "now_playing", "Lyrics Animation", "Choose word-by-word lyrics transition style",
            options = listOf(
                SettingsStore.LYRICS_ANIM_APPLE to "Apple",
                SettingsStore.LYRICS_ANIM_CLASSIC to "Classic",
                SettingsStore.LYRICS_ANIM_WAVE to "Wave",
                SettingsStore.LYRICS_ANIM_RISE to "Rise",
                SettingsStore.LYRICS_ANIM_PLAIN to "Plain",
            ),
            read = { SettingsStore.state.value.lyricsAnimationStyle },
            write = { ctx, value -> SettingsStore.setString(ctx, SettingsStore.KEY_LYRICS_ANIMATION_STYLE, SettingsStore.normalizeLyricsAnimationStyle(value)) },
        ),
        Choice(
            "hapticstrength", "behaviour", "Haptic Strength", "Adjust tactile vibration intensity",
            options = listOf(
                SettingsStore.HAPTIC_STRENGTH_GENTLE to "Gentle",
                SettingsStore.HAPTIC_STRENGTH_STRONG to "Strong",
            ),
            read = { SettingsStore.state.value.hapticStrength },
            write = { ctx, value -> SettingsStore.setString(ctx, SettingsStore.KEY_HAPTIC_STRENGTH, SettingsStore.normalizeHapticStrength(value)) },
        ),
    )

    private val ById = All.associateBy { it.id }

    private val Aliases = mapOf(
        "disableblur" to "blur",
        "enableprogressiveblur" to "progressiveblur",
        "blurstrengthpx" to "blurstrength",
        "thumbnailcornerradius" to "coverrounding",
        "covercornerradius" to "coverrounding",
        "dynamictheme" to "dynamiccoloring",
        "animatedartwork" to "animatedcanvas",
        "canvas" to "animatedcanvas",
        "showformatbadge" to "formatbadge",
        "navbarlabels" to "navlabels",
        "dolby" to "dolbyatmos",
        "8daudio" to "eightdaudio",
        "8d" to "eightdaudio",
        "8dlevel" to "eightdlevel",
        "eq" to "equalizer",
        "preamp" to "eqpreamp",
        "echo" to "djecho",
        "boost" to "djboost",
        "normalization" to "audionormalization",
        "soundcheck" to "audionormalization",
        "player" to "playerstyle",
        "navbar" to "navbarstyle",
    )

    val Categories: Set<String> = setOf("blur", "customisation", "now_playing", "canvas", "behaviour", "audio_lab")

    fun normalizeKey(raw: String?): String = raw?.trim()?.lowercase()?.replace("_", "")?.replace("-", "").orEmpty()

    fun find(raw: String?): Spec? {
        val clean = normalizeKey(raw)
        if (clean.isEmpty() || SecretGuard.looksLikeSecretProbe(clean)) return null
        return ById[clean] ?: Aliases[clean]?.let(ById::get)
    }

    fun normalizeCategory(raw: String?): String? {
        val clean = raw?.trim()?.lowercase()?.replace("-", "_") ?: return null
        val mapped = when (clean) {
            "appearance", "customization", "looks" -> "customisation"
            "behavior", "general" -> "behaviour"
            "nowplaying", "player" -> "now_playing"
            "audiolab", "audio" -> "audio_lab"
            else -> clean
        }
        return mapped.takeIf { it in Categories }
    }

    fun byCategory(category: String): List<Spec> {
        val cat = normalizeCategory(category) ?: return emptyList()
        return All.filter { it.category == cat }
    }
}

internal object ModuleActionGuard {
    const val MaxModuleSheetDepth = 2
    private const val WindowMs = 1_000L
    private const val MaxTriggersPerWindow = 8
    private val windows = ConcurrentHashMap<String, ArrayDeque<Long>>()

    fun allowTrigger(moduleId: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val queue = windows.computeIfAbsent(moduleId) { ArrayDeque() }
        synchronized(queue) {
            while (queue.isNotEmpty()) {
                val oldest = queue.peekFirst() ?: break
                if (nowMs - oldest <= WindowMs) break
                queue.removeFirst()
            }
            if (queue.size >= MaxTriggersPerWindow) return false
            queue.addLast(nowMs)
            return true
        }
    }

    fun isSafeFinalUrl(url: String?): Boolean =
        ModuleUrlGuard.isSafeRemoteUrl(url) && !SecretGuard.containsSecret(url)
}
