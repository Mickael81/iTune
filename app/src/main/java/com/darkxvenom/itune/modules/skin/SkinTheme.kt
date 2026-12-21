// app-wide theme restyling from look modules: corners, palette, outlines, press/motion physics, and screen shaders

package com.darkxvenom.itune.modules.skin

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class ThemeColors(
    val background: SkinColor? = null,
    val surface: SkinColor? = null,
    val ink: SkinColor? = null,
    val muted: SkinColor? = null,
    val accent: SkinColor? = null,
    val line: SkinColor? = null,
    val press: SkinColor? = null,
)

@Immutable
data class ThemeShader(
    val program: SkinShaderSource,
    val condition: SkinCondition? = null,
    val settingUniforms: Map<String, String> = emptyMap(),
)

@Immutable
data class ThemeStartup(
    val lines: List<String>,
    val shader: SkinShaderSource?,
    val powerMs: Int = 700,
    val typeMs: Int = 24,
    val holdMs: Int = 600,
    val cursor: Boolean = true,
    val condition: SkinCondition? = null,
)

@Immutable
data class SkinTheme(
    val corners: ThemeCorners,
    val colors: ThemeColors,
    val outline: Dp,
    val press: ThemePress,
    val pressWhen: SkinCondition?,
    val motion: ThemeMotion,
    val motionWhen: SkinCondition?,
    val motionFps: Int = 12,
    val topBar: ThemeTopBar = ThemeTopBar.Default,
    val topBarWhen: SkinCondition? = null,
    val blur: Boolean = true,
    val blurWhen: SkinCondition? = null,
    val coverTint: Boolean = true,
    val lyrics: ThemeLyrics = ThemeLyrics.Default,
    val lyricsWhen: SkinCondition? = null,
    val lyricsConfig: ThemeLyricsConfig = ThemeLyricsConfig(),
    val queue: ThemeQueue = ThemeQueue.Default,
    val queueWhen: SkinCondition? = null,
    val queueConfig: ThemeQueueConfig = ThemeQueueConfig(),
    val detailLayout: ThemeDetailLayout = ThemeDetailLayout.Default,
    val detailLayoutWhen: SkinCondition? = null,
    val dropdown: ThemeDropdown = ThemeDropdown.Default,
    val dropdownWhen: SkinCondition? = null,
    val dropdownConfig: ThemeDropdownConfig = ThemeDropdownConfig(),
    val cover: List<ThemeShader> = emptyList(),
    val screen: List<ThemeShader> = emptyList(),
    val startup: ThemeStartup? = null,
) {
    val shaderFiles: Set<String>
        get() = (cover + screen).map { it.program.file }.toSet() + listOfNotNull(startup?.shader?.file)
}

enum class ThemeCorners { Default, Square }
enum class ThemePress { Default, Flicker }
enum class ThemeMotion { Default, Flicker, Glitch }
enum class ThemeTopBar { Default, Hidden }
enum class ThemeLyrics { Default, Terminal }
enum class ThemeQueue { Default, Tree }
enum class ThemeDetailLayout { Default, Terminal, Compact }
enum class ThemeDropdown { Default, Outlined }

@Immutable
data class ThemeLyricsConfig(
    val header: String = "LYRICS://TTY0",
    val prompt: String = "> ",
    val timestamps: Boolean = true,
    val cursor: Boolean = true,
    val transport: Boolean = true,
)

@Immutable
data class ThemeQueueConfig(
    val header: String = "QUEUE://TREE",
    val collapsible: Boolean = true,
    val reorder: Boolean = true,
    val remove: Boolean = true,
)

@Immutable
data class ThemeDropdownConfig(
    val chevron: String? = null,
    val chevronOpen: String? = null,
)
