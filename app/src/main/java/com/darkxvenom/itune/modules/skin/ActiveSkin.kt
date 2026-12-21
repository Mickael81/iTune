// active look state across players, nav bar, mini player, glass, themes, fonts, and page takeovers

package com.darkxvenom.itune.modules.skin

import android.graphics.Typeface
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.darkxvenom.itune.modules.security.ShaderSecurityGuard
import com.darkxvenom.itune.ui.components.createAgslShader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
class ModuleStyle(
    val key: String,
    val skin: ModuleSkin,
    val player: SkinPlayer,
    val playerName: String,
    val variantName: String?,
    val values: Map<String, String>,
) {
    val label: String get() = if (variantName != null) "$playerName · $variantName" else playerName
    val settings: Map<String, String> get() = values
}

@Immutable
data class SkinProgram(val shader: Any, val declared: Set<String>, val isNative: Boolean = true)

@Immutable
class ActiveGlass(
    val moduleId: String,
    val shader: Any?,
    val blurDp: Float,
    val marginDp: Float,
    val uniforms: Map<String, Float>,
    val outline: Boolean = true,
    val shadow: Boolean = true,
    val drawsPill: Boolean = false,
    val isNative: Boolean = true,
    val fallback: SkinGlassFallback? = null,
    val shaderSource: String? = null,
)

@Immutable
class ActiveBar(
    val skin: ModuleSkin,
    val bar: SkinBar,
    val values: Map<String, String>,
    val program: SkinProgram?,
) {
    override fun equals(other: Any?): Boolean =
        other is ActiveBar && skin === other.skin && bar == other.bar && values == other.values && program === other.program

    override fun hashCode(): Int = System.identityHashCode(skin) * 31 + bar.hashCode()
}

@Immutable
class ActiveMini(
    val skin: ModuleSkin,
    val mini: SkinPlayer,
    val values: Map<String, String>,
) {
    override fun equals(other: Any?): Boolean =
        other is ActiveMini && skin === other.skin && mini == other.mini && values == other.values

    override fun hashCode(): Int = System.identityHashCode(skin) * 31 + mini.hashCode()
}

@Immutable
class Takeover(
    val skin: ModuleSkin,
    val page: SkinPage,
    val values: Map<String, String>,
)

@Immutable
class ActiveFloating(
    val skin: ModuleSkin,
    val floating: SkinFloating,
    val values: Map<String, String>,
) {
    override fun equals(other: Any?): Boolean =
        other is ActiveFloating && skin === other.skin && floating == other.floating && values == other.values

    override fun hashCode(): Int = System.identityHashCode(skin) * 31 + floating.hashCode()
}

@Immutable
class ActiveSheet(
    val skin: ModuleSkin,
    val sheet: SkinSheetStyle,
    val values: Map<String, String>,
) {
    override fun equals(other: Any?): Boolean =
        other is ActiveSheet && skin === other.skin && sheet == other.sheet && values == other.values

    override fun hashCode(): Int = System.identityHashCode(skin) * 31 + sheet.hashCode()
}

@Immutable
class ActiveAppBackground(
    val skin: ModuleSkin,
    val background: SkinAppBackground,
    val values: Map<String, String>,
) {
    override fun equals(other: Any?): Boolean =
        other is ActiveAppBackground && skin === other.skin && background == other.background && values == other.values

    override fun hashCode(): Int = System.identityHashCode(skin) * 31 + background.hashCode()
}

@Immutable
class ActiveMenuStyle(
    val skin: ModuleSkin,
    val menu: SkinMenuStyle,
    val values: Map<String, String>,
) {
    override fun equals(other: Any?): Boolean =
        other is ActiveMenuStyle && skin === other.skin && menu == other.menu && values == other.values

    override fun hashCode(): Int = System.identityHashCode(skin) * 31 + menu.hashCode()
}

@Immutable
class ActiveModuleSheets(
    val skin: ModuleSkin,
    val values: Map<String, String>,
) {
    override fun equals(other: Any?): Boolean =
        other is ActiveModuleSheets && skin === other.skin && values == other.values

    override fun hashCode(): Int = System.identityHashCode(skin) * 31 + values.hashCode()
}

@Immutable
class ActiveTheme(
    val skin: ModuleSkin,
    val theme: SkinTheme,
    val values: Map<String, String>,
    val cover: SkinProgram? = null,
    val coverUniforms: Map<String, Float> = emptyMap(),
    val screen: SkinProgram? = null,
    val screenUniforms: Map<String, Float> = emptyMap(),
    val startupShader: SkinProgram? = null,
) {
    fun color(color: SkinColor?): Color? = when (color) {
        null -> null
        is SkinColor.Fixed -> color.color
        is SkinColor.Setting -> skinColor(values[color.key])?.let(::color) ?: color(color.fallback)
        else -> null
    }

    val square: Boolean get() = theme.corners == ThemeCorners.Square
    val flickerPress: Boolean get() = theme.press == ThemePress.Flicker && holds(theme.pressWhen)
    val flickerMotion: Boolean get() = theme.motion == ThemeMotion.Flicker && holds(theme.motionWhen)
    val glitchMotion: Boolean get() = theme.motion == ThemeMotion.Glitch && holds(theme.motionWhen)
    val hideTopBar: Boolean get() = theme.topBar == ThemeTopBar.Hidden && holds(theme.topBarWhen)
    val noBlur: Boolean get() = !theme.blur && holds(theme.blurWhen)
    val noCoverTint: Boolean get() = !theme.coverTint
    val terminalLyrics: Boolean get() = theme.lyrics == ThemeLyrics.Terminal && holds(theme.lyricsWhen)
    val treeQueue: Boolean get() = theme.queue == ThemeQueue.Tree && holds(theme.queueWhen)
    val detailLayout: ThemeDetailLayout get() = if (holds(theme.detailLayoutWhen)) theme.detailLayout else ThemeDetailLayout.Default
    val outlinedDropdown: Boolean get() = theme.dropdown == ThemeDropdown.Outlined && holds(theme.dropdownWhen)

    private fun holds(condition: SkinCondition?): Boolean = condition?.holdsFor(values) != false

    override fun equals(other: Any?): Boolean =
        other is ActiveTheme && skin === other.skin && theme == other.theme && values == other.values &&
            cover === other.cover && screen === other.screen && startupShader === other.startupShader

    override fun hashCode(): Int = System.identityHashCode(skin) * 31 + theme.hashCode()
}

data class LookValues(val skin: ModuleSkin, val values: Map<String, String>)

data class SkinParts(
    val players: List<LookValues>,
    val lockScreens: List<LookValues> = emptyList(),
    val font: ModuleSkin?,
    val glassSkin: ModuleSkin?,
    val glass: SkinGlass?,
    val bar: LookValues? = null,
    val mini: LookValues? = null,
    val pages: List<LookValues> = emptyList(),
    val floating: LookValues? = null,
    val sheet: LookValues? = null,
    val appBackground: LookValues? = null,
    val menuStyle: LookValues? = null,
    val sheets: List<LookValues> = emptyList(),
    val theme: LookValues? = null,
)

object LookFont {
    var family: FontFamily? by mutableStateOf(null)
        internal set
}

object LookShapes {
    var square: Boolean by mutableStateOf(false)
        internal set
}

object ActiveSkin {

    internal var onPick: ((String) -> Unit)? = null
    internal var onPickLock: ((String) -> Unit)? = null

    var styles: List<ModuleStyle> by mutableStateOf(emptyList())
        private set

    var lockStyles: List<ModuleStyle> by mutableStateOf(emptyList())
        private set

    var picked: String by mutableStateOf("")
        private set

    var pickedLock: String by mutableStateOf("")
        private set

    val style: ModuleStyle?
        get() = styles.firstOrNull { it.key == picked }
            ?: (picked.takeIf { it.isNotEmpty() }?.let { key -> styles.firstOrNull { it.key.startsWith(key) } })
            ?: styles.firstOrNull()

    fun findStyle(rawKey: String?): ModuleStyle? {
        val clean = rawKey?.removePrefix("module:")?.trim().orEmpty()
        if (clean.isEmpty() || clean.equals("module", ignoreCase = true)) return style
        return styles.firstOrNull { it.key == clean }
            ?: styles.firstOrNull { it.key.startsWith(clean) }
            ?: style
    }

    var glass: ActiveGlass? by mutableStateOf(null)
        private set

    var bar: ActiveBar? by mutableStateOf(null)
        private set

    var mini: ActiveMini? by mutableStateOf(null)
        private set

    var takeovers: Map<String, List<Takeover>> by mutableStateOf(emptyMap())
        private set

    var floating: ActiveFloating? by mutableStateOf(null)
        private set

    var sheet: ActiveSheet? by mutableStateOf(null)
        private set

    var appBackground: ActiveAppBackground? by mutableStateOf(null)
        private set

    var menuStyle: ActiveMenuStyle? by mutableStateOf(null)
        private set

    var theme: ActiveTheme? by mutableStateOf(null)
        private set

    var ready: Boolean by mutableStateOf(false)
        private set

    var moduleSheets: Map<String, ActiveModuleSheets> by mutableStateOf(emptyMap())
        private set

    var glassProblem: Pair<String, String>? by mutableStateOf(null)
        private set

    var shaderProblems: Map<String, String> by mutableStateOf(emptyMap())
        private set

    private var playerFonts: Map<String, FontFamily> by mutableStateOf(emptyMap())
    fun playerFont(moduleId: String): FontFamily? = playerFonts[moduleId]

    private var shaders: Map<String, SkinProgram> by mutableStateOf(emptyMap())
    fun shader(moduleId: String, file: String): SkinProgram? = shaders["$moduleId/$file"]

    fun pick(key: String) {
        val normalized = key.removePrefix("module:")
        if (normalized == picked) return
        picked = normalized
        onPick?.invoke(normalized)
    }

    fun pickLock(key: String) {
        if (key == pickedLock) return
        pickedLock = key
        onPickLock?.invoke(key)
    }

    internal fun restorePick(key: String) {
        picked = key.removePrefix("module:")
    }

    internal fun restoreLockPick(key: String) {
        pickedLock = key
    }

    @Volatile
    private var requested: SkinParts? = null
    private var fonts: Map<ModuleSkin, FontFamily?> = emptyMap()
    private val programs = LinkedHashMap<String, SkinProgram>(32, 0.75f, true)
    private const val MaxCachedPrograms = 24
    private const val MaxShaderBytes = 64 * 1024
    internal val DeclaredUniform = Regex("""\buniform\s+\w+\s+(\w+)\s*[;\[]""")

    internal fun publish(parts: SkinParts, scope: CoroutineScope) {
        if (parts == requested) return
        requested = parts
        val glassSkin = parts.glassSkin
        val allPlayerSkins = (parts.players + parts.lockScreens).map { it.skin }
        val shaded = (allPlayerSkins + parts.sheets.map { it.skin } + listOfNotNull(parts.bar?.skin, parts.mini?.skin, parts.appBackground?.skin, parts.theme?.skin)).distinct()
        scope.launch(Dispatchers.IO) {
            val loaded = synchronized(this@ActiveSkin) {
                val wanted = (listOfNotNull(parts.font) + allPlayerSkins.filter { it.font != null }).distinct()
                fonts = wanted.associateWith { skin -> if (skin in fonts) fonts[skin] else skin.font?.let { fontFamily(skin, it) } }
                val compiledGlass = if (glassSkin != null && parts.glass != null) compileGlass(glassSkin, parts.glass) else null
                val problems = mutableMapOf<String, String>()
                val activeKeys = HashSet<String>()
                val loadedPrograms = shaded.flatMap { skin ->
                    compilePlayer(skin, activeKeys) { problems[skin.moduleId] = it }
                        .map { (file, program) -> "${skin.moduleId}/$file" to program }
                }.toMap()
                while (programs.size > MaxCachedPrograms) {
                    val evictKey = programs.keys.firstOrNull { it !in activeKeys } ?: break
                    programs.remove(evictKey)
                }
                val pFonts = (parts.players + parts.lockScreens).mapNotNull { (skin, _) -> fonts[skin]?.let { skin.moduleId to it } }.toMap()
                Loaded(parts.font?.let { fonts[it] }, pFonts, compiledGlass, loadedPrograms, problems)
            }
            withContext(Dispatchers.Main) {
                if (requested != parts) return@withContext
                val nextStyles = stylesOf(parts.players) { it.players }
                val same = nextStyles.size == styles.size && nextStyles.zip(styles).all { (a, b) -> a.key == b.key && a.values == b.values && a.skin === b.skin && a.player == b.player }
                if (!same) styles = nextStyles
                val nextLockStyles = stylesOf(parts.lockScreens) { it.lockScreens }
                val sameLocks = nextLockStyles.size == lockStyles.size && nextLockStyles.zip(lockStyles).all { (a, b) -> a.key == b.key && a.values == b.values && a.skin === b.skin && a.player == b.player }
                if (!sameLocks) lockStyles = nextLockStyles
                LookFont.family = loaded.appFonts
                if (playerFonts != loaded.playerFonts) playerFonts = loaded.playerFonts
                glass = loaded.glass
                if (shaderProblems != loaded.problems) shaderProblems = loaded.problems
                if (shaders != loaded.programs) shaders = loaded.programs
                val nextBar = parts.bar?.let { (skin, values) ->
                    val own = skin.bar ?: return@let null
                    ActiveBar(skin, own, values, own.shader?.let { loaded.programs["${skin.moduleId}/${it.file}"] })
                }
                if (nextBar != bar) bar = nextBar
                val nextMini = parts.mini?.let { (skin, values) -> skin.mini?.let { ActiveMini(skin, it, values) } }
                if (nextMini != mini) mini = nextMini
                val nextFloating = parts.floating?.let { (skin, values) -> skin.floating?.let { ActiveFloating(skin, it, values) } }
                if (nextFloating != floating) floating = nextFloating
                val nextSheet = parts.sheet?.let { (skin, values) -> skin.sheet?.let { ActiveSheet(skin, it, values) } }
                if (nextSheet != sheet) sheet = nextSheet
                val nextAppBg = parts.appBackground?.let { (skin, values) -> skin.appBackground?.let { ActiveAppBackground(skin, it, values) } }
                if (nextAppBg != appBackground) appBackground = nextAppBg
                val nextMenuStyle = parts.menuStyle?.let { (skin, values) -> skin.menuStyle?.let { ActiveMenuStyle(skin, it, values) } }
                if (nextMenuStyle != menuStyle) menuStyle = nextMenuStyle
                val nextSheets = parts.sheets.associate { (skin, values) -> skin.moduleId to ActiveModuleSheets(skin, values) }
                if (nextSheets != moduleSheets) moduleSheets = nextSheets
                val nextTheme = parts.theme?.let { (skin, values) -> skin.theme?.let { themeOf(skin, it, values, loaded.programs) } }
                if (nextTheme != theme) theme = nextTheme
                LookShapes.square = nextTheme?.square == true
                val nextTakeovers = takeoversOf(parts.pages)
                if (nextTakeovers != takeovers) takeovers = nextTakeovers
                ready = true
            }
        }
    }

    private fun themeOf(skin: ModuleSkin, theme: SkinTheme, values: Map<String, String>, programs: Map<String, SkinProgram>): ActiveTheme {
        fun pick(list: List<ThemeShader>) = list.firstOrNull { it.condition?.holdsFor(values) != false }
        fun program(source: SkinShaderSource?) = source?.let { programs["${skin.moduleId}/${it.file}"] }?.takeIf { it.isNative }
        val cover = pick(theme.cover)
        val screen = pick(theme.screen)
        return ActiveTheme(
            skin = skin,
            theme = theme,
            values = values,
            cover = program(cover?.program),
            coverUniforms = resolveUniforms(cover?.settingUniforms, values),
            screen = program(screen?.program),
            screenUniforms = resolveUniforms(screen?.settingUniforms, values),
            startupShader = program(theme.startup?.shader),
        )
    }

    private fun resolveUniforms(bindings: Map<String, String>?, values: Map<String, String>): Map<String, Float> {
        if (bindings.isNullOrEmpty()) return emptyMap()
        return bindings.mapNotNull { (uniformName, settingKey) ->
            values[settingKey]?.toFloatOrNull()?.let { uniformName to it }
        }.toMap()
    }

    private fun stylesOf(players: List<LookValues>, list: (ModuleSkin) -> List<SkinPlayer>): List<ModuleStyle> = players.flatMap { (skin, values) ->
        list(skin).flatMap { player ->
            listOf(ModuleStyle("${skin.moduleId}/${player.id}", skin, player, player.name, null, values)) +
                player.variants.map { variant ->
                    ModuleStyle("${skin.moduleId}/${player.id}/${variant.id}", skin, variant.player, player.name, variant.name, values + variant.values)
                }
        }
    }

    private fun takeoversOf(pages: List<LookValues>): Map<String, List<Takeover>> {
        val found = linkedMapOf<String, MutableList<Takeover>>()
        pages.forEach { (skin, values) ->
            skin.takeovers.forEach { page -> page.replaces.forEach { name -> found.getOrPut(name) { mutableListOf() } += Takeover(skin, page, values) } }
        }
        return found
    }

    private class Loaded(
        val appFonts: FontFamily?,
        val playerFonts: Map<String, FontFamily>,
        val glass: ActiveGlass?,
        val programs: Map<String, SkinProgram>,
        val problems: Map<String, String>,
    )

    private fun compileGlass(skin: ModuleSkin, look: SkinGlass): ActiveGlass? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return if (look.fallback != null) {
                ActiveGlass(skin.moduleId, null, look.blurDp, look.marginDp, look.uniforms, look.outline, look.shadow, false, false, look.fallback, null)
            } else null
        }
        val file = skin.fontFile(look.shader)?.takeIf { it.isFile && it.length() <= MaxShaderBytes } ?: return null
        val source = runCatching { file.readText() }.getOrNull() ?: return null
        if (ShaderSecurityGuard.validate(source) != null) return null
        val shader = runCatching { createAgslShader(source) }.getOrNull() ?: return null
        val drawsPill = DeclaredUniform.findAll(source).any { it.groupValues[1] == "pill" }
        return ActiveGlass(skin.moduleId, shader, look.blurDp, look.marginDp, look.uniforms, look.outline, look.shadow, drawsPill, true, look.fallback, source)
    }

    private fun compilePlayer(skin: ModuleSkin, activeKeys: MutableSet<String>, problem: (String) -> Unit): Map<String, SkinProgram> {
        if (skin.playerShaders.isEmpty()) return emptyMap()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return emptyMap()
        return skin.playerShaders.mapNotNull { name ->
            val file = skin.fontFile(name)?.takeIf { it.isFile && it.length() <= MaxShaderBytes } ?: return@mapNotNull null
            val key = "agsl:${file.path}:${file.lastModified()}:${file.length()}"
            activeKeys.add(key)
            programs[key]?.let { return@mapNotNull name to it }
            runCatching {
                val source = file.readText()
                ShaderSecurityGuard.validate(source)?.let { rejected ->
                    problem("$name: $rejected")
                    return@mapNotNull null
                }
                val program = SkinProgram(createAgslShader(source), DeclaredUniform.findAll(source).map { it.groupValues[1] }.toSet(), isNative = true)
                programs[key] = program
                name to program
            }.onFailure { e ->
                problem("$name: ${e.message?.lineSequence()?.firstOrNull()?.take(180) ?: e.javaClass.simpleName}")
            }.getOrNull()
        }.toMap()
    }

    private fun fontFamily(skin: ModuleSkin, font: SkinFont): FontFamily? = runCatching {
        val regular = skin.fontFile(font.regular)?.takeIf { it.isFile } ?: return null
        val bold = skin.fontFile(font.bold)?.takeIf { it.isFile }
        val typeface = Typeface.createFromFile(regular)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            FontFamily(listOfNotNull(Font(regular, FontWeight.Normal), bold?.let { Font(it, FontWeight.Bold) }))
        } else {
            FontFamily(typeface)
        }
    }.getOrNull()
}
