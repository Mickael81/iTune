// extra immutable skin models: custom bubble menus, floating lyrics skins, custom sheets, app backgrounds, progressive blur config

package com.darkxvenom.itune.modules.skin

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class SheetKind {
    PlayerMenu,
    SleepTimer,
    Output,
    Speed,
    SongDetails,
    StreamInfo,
    Share,
    AddToPlaylist,
    LyricsProvider,
    LyricsOffset,
    LyricsTranslation,
    LyricsEditor,
    Customise,
    CreatePlaylist,
    SongMenu,
    PlaylistMenu,
    ArtistMenu,
    SongEdit,
    VideoQuality,
    CanvasQuality,
    VideoPicker,
    Devices,
    EditPlayer,
    ModulePage,
}

enum class SkinMenuLayout { Stack, Pill, Card, Grid }

enum class SkinBlurDirection { TopToBottom, BottomToTop, Radial }

enum class MediaListLayout { List, Grid, Row, Compact }

enum class SongSource { Subject, Library, Liked, Downloaded, Recent, Queue, Top }

enum class PlaylistSource { Library, Subject, Auto, All }

enum class MediaSource { Subject, Library, Liked }

@Immutable
data class SkinGlassConfig(
    val blur: Float,
    val progressive: SkinBlurDirection? = null,
    val ramp: Float = 1f,
    val tint: SkinColor? = null,
    val bleed: Boolean = true,
    val outline: Boolean = false,
    val shader: SkinShaderSource? = null,
)

@Immutable
data class SkinMenuStyle(
    val layout: SkinMenuLayout = SkinMenuLayout.Stack,
    val dim: Float = 0.72f,
    val backdropBlur: Float = 0f,
    val glass: Float? = null,
    val fill: List<SkinColor> = emptyList(),
    val activeFill: SkinColor? = null,
    val ink: SkinColor? = null,
    val labelColor: SkinColor? = null,
    val labelFill: SkinColor? = null,
    val corner: Dp? = null,
    val stroke: Dp? = null,
    val strokeColor: SkinColor? = null,
    val size: Dp? = null,
    val gap: Dp = 10.dp,
    val atBottom: Boolean = false,
    val showDefaults: Boolean = true,
    val triggerIcon: String? = null,
    val columns: Int = 2,
)

@Immutable
data class SkinFloating(
    val bubble: List<SkinColor> = emptyList(),
    val gradient: GradientKind = GradientKind.Horizontal,
    val ink: SkinColor? = null,
    val waiting: SkinColor? = null,
    val soft: SkinColor? = null,
    val corner: Dp = 18.dp,
    val tail: Boolean = true,
    val border: Dp? = null,
    val borderColor: SkinColor? = null,
    val coverShape: CoverShape = CoverShape.Circle,
    val coverCorner: Dp = 14.dp,
    val opacity: Float = 1f,
    val blur: Float = 0f,
    val fontSize: Float? = null,
    val weight: FontWeight? = null,
    val shadow: Boolean = true,
    val widthScale: Float = 1f,
    val progressColor: SkinColor? = null,
    val trackColor: SkinColor? = null,
)

@Immutable
data class SkinSheetStyle(
    val surface: SkinColor? = null,
    val rowSurface: SkinColor? = null,
    val ink: SkinColor? = null,
    val accent: SkinColor? = null,
    val corner: Dp? = null,
    val rowCorner: Dp? = null,
    val dim: Float? = null,
    val glass: Float? = null,
    val stroke: Dp? = null,
    val strokeColor: SkinColor? = null,
)

@Immutable
data class PageBgLayer(
    val background: PageBackground,
    val opacity: Float = 1f,
)

@Immutable
data class SkinAppBackground(
    val background: PageBackground,
    val layers: List<PageBgLayer> = emptyList(),
    val dim: Float = 0.35f,
    val opacity: Float = 1f,
    val screens: Set<String> = emptySet(),
)
