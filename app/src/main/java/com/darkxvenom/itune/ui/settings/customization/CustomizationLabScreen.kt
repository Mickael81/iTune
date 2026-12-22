/*
 * Copyright (C) 2026 DxV Studio ~~ Dark
 *
 * Originally created by DxV Studio ~~ Dark.
 * Credits: DxV Studio, AirBeats, and Dark.
 *
 * This file is part of iTune and is licensed under the GNU General Public License v3.0 (GPL-3.0).
 * Any copying, modification, or redistribution of this code must strictly comply with the
 * terms of the project LICENSE file and retain full author credit.
 */

package com.darkxvenom.itune.ui.settings.customization

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darkxvenom.itune.R
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.data.library.SettingsUiState
import com.darkxvenom.itune.data.library.SongSwipeAction
import com.darkxvenom.itune.ui.artist.components.LocalAppBackdrop
import com.darkxvenom.itune.ui.artist.components.LocalLiquidGlassEnabled
import com.darkxvenom.itune.ui.artist.components.backdrop.backdrops.rememberLayerBackdrop
import com.darkxvenom.itune.ui.artist.components.isGlassSupported
import com.darkxvenom.itune.ui.artist.components.stableStatusBarInsets
import com.darkxvenom.itune.ui.artist.haptics.Haptic
import com.darkxvenom.itune.ui.artist.haptics.rememberHaptics
import com.darkxvenom.itune.ui.artist.theme.ITubeArtistTheme
import com.darkxvenom.itune.ui.components.rememberSpringOverscrollState
import com.darkxvenom.itune.ui.components.springOverscroll
import com.darkxvenom.itune.ui.settings.audiolab.LabCard
import com.darkxvenom.itune.ui.settings.audiolab.LabCollapsingTopBar
import com.darkxvenom.itune.ui.settings.audiolab.LabColors
import com.darkxvenom.itune.ui.settings.audiolab.LabExpandedHeaderHeight
import com.darkxvenom.itune.ui.settings.audiolab.LabSegmented
import com.darkxvenom.itune.ui.settings.audiolab.LabToggleRow
import com.darkxvenom.itune.ui.settings.audiolab.pressBounce
import com.darkxvenom.itune.ui.settings.audiolab.rememberLazyListCollapseProgress
import com.darkxvenom.itune.ui.theme.AppFont
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class CustomSectionId(
    @param:StringRes val labelRes: Int,
    @param:StringRes val keywordsRes: Int,
) {
    PLAYER_STYLE(R.string.cust_sec_player_style, R.string.cust_kw_player_style),
    NOW_PLAYING_CHROME(R.string.cust_sec_now_playing_chrome, R.string.cust_kw_now_playing_chrome),
    COVER_ROUNDING(R.string.cust_sec_cover_rounding, R.string.cust_kw_cover_rounding),
    LIQUID_GLASS(R.string.cust_sec_liquid_glass, R.string.cust_kw_liquid_glass),
    SWITCH_STYLE(R.string.cust_sec_switch_style, R.string.cust_kw_switch_style),
    MOTION(R.string.cust_sec_motion, R.string.cust_kw_motion),
    CANVAS(R.string.cust_sec_canvas, R.string.cust_kw_canvas),
    LYRICS(R.string.cust_sec_lyrics, R.string.cust_kw_lyrics),
    HOME_CHROME(R.string.cust_sec_home_chrome, R.string.cust_kw_home_chrome),
    GESTURES(R.string.cust_sec_gestures, R.string.cust_kw_gestures),
    ;

    fun matches(context: Context, query: String): Boolean {
        val parts = query.trim().lowercase().split(' ').filter { it.isNotBlank() }
        if (parts.isEmpty()) return true
        val hay = "${context.getString(labelRes)} ${context.getString(keywordsRes)}".lowercase()
        return parts.all { it in hay }
    }
}

@Composable
private fun playerStyleDisplayName(style: String): String = when (style) {
    SettingsStore.PLAYER_STYLE_PRIMARY -> stringResource(R.string.player_style_primary)
    SettingsStore.PLAYER_STYLE_SECONDARY -> stringResource(R.string.player_style_secondary)
    SettingsStore.PLAYER_STYLE_FLAGSHIP -> stringResource(R.string.player_style_flagship)
    SettingsStore.PLAYER_STYLE_TURNTABLE -> stringResource(R.string.player_style_turntable)
    SettingsStore.PLAYER_STYLE_IPOD -> stringResource(R.string.player_style_ipod)
    SettingsStore.PLAYER_STYLE_STANDBY -> stringResource(R.string.player_style_standby)
    SettingsStore.PLAYER_STYLE_STANDBY_CLOCK -> stringResource(R.string.player_style_big_clock)
    SettingsStore.PLAYER_STYLE_POSTER -> stringResource(R.string.player_style_poster)
    SettingsStore.PLAYER_STYLE_TIMELINE -> stringResource(R.string.player_style_timeline)
    SettingsStore.PLAYER_STYLE_LYRICS_STAGE -> stringResource(R.string.player_style_lyrics_stage)
    SettingsStore.PLAYER_STYLE_VIDEO -> stringResource(R.string.player_style_video)
    SettingsStore.PLAYER_STYLE_MODULE -> stringResource(R.string.player_style_module)
    else -> style
}

@Composable
private fun topCardDisplayName(type: String): String = when (type) {
    SettingsStore.TOP_CARD_TYPE_PORTRAIT -> stringResource(R.string.top_card_portrait)
    SettingsStore.TOP_CARD_TYPE_LANDSCAPE -> stringResource(R.string.top_card_landscape)
    SettingsStore.TOP_CARD_TYPE_APPLE -> stringResource(R.string.top_card_apple)
    SettingsStore.TOP_CARD_TYPE_DYNAMIC -> stringResource(R.string.top_card_dynamic)
    else -> type
}

private val PlayerStyleOptions = listOf(
    SettingsStore.PLAYER_STYLE_FLAGSHIP,
    SettingsStore.PLAYER_STYLE_PRIMARY,
    SettingsStore.PLAYER_STYLE_SECONDARY,
    SettingsStore.PLAYER_STYLE_TURNTABLE,
    SettingsStore.PLAYER_STYLE_VIDEO,
    SettingsStore.PLAYER_STYLE_IPOD,
    SettingsStore.PLAYER_STYLE_STANDBY,
    SettingsStore.PLAYER_STYLE_STANDBY_CLOCK,
    SettingsStore.PLAYER_STYLE_POSTER,
    SettingsStore.PLAYER_STYLE_TIMELINE,
    SettingsStore.PLAYER_STYLE_LYRICS_STAGE,
    SettingsStore.PLAYER_STYLE_MODULE,
)

private val TopCardOptions = listOf(
    SettingsStore.TOP_CARD_TYPE_DYNAMIC,
    SettingsStore.TOP_CARD_TYPE_PORTRAIT,
    SettingsStore.TOP_CARD_TYPE_APPLE,
    SettingsStore.TOP_CARD_TYPE_LANDSCAPE,
)

private val SwitchStyleOptions = listOf(
    SettingsStore.SWITCH_STYLE_APPLE,
    SettingsStore.SWITCH_STYLE_DYNAMIC,
)

private val LyricsStyleOptions = listOf(
    SettingsStore.LYRICS_ANIM_APPLE,
    SettingsStore.LYRICS_ANIM_WAVE,
    SettingsStore.LYRICS_ANIM_RISE,
    SettingsStore.LYRICS_ANIM_PLAIN,
    SettingsStore.LYRICS_ANIM_CLASSIC,
)

private val AnimationSpeedStops = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

@Composable
internal fun CustomizationLabScreen(
    hasMiniPlayer: Boolean,
    onBack: () -> Unit,
    onOpenSpotifySetup: () -> Unit,
    onOpenLyricsProviders: () -> Unit,
    onOpenLivePlayerStudio: () -> Unit,
    modifier: Modifier = Modifier,
    initialQuery: String = "",
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val settings by SettingsStore.state.collectAsStateWithLifecycle()
    val hazeState = remember { HazeState() }
    val appBackdrop = rememberLayerBackdrop()
    val listState = rememberLazyListState()
    val overscrollState = rememberSpringOverscrollState()
    val collapse = rememberLazyListCollapseProgress(listState)
    val statusBarTop = stableStatusBarInsets().asPaddingValues().calculateTopPadding()
    var query by rememberSaveable(initialQuery) { mutableStateOf(initialQuery) }
    var showFontPicker by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    val localeTag = LocalConfiguration.current.locales.toLanguageTags()
    val shownSections = remember(query, localeTag) {
        CustomSectionId.entries.filter { it.matches(context, query) }
    }

    ITubeArtistTheme {
        CompositionLocalProvider(
            LocalAppBackdrop provides appBackdrop,
            LocalLiquidGlassEnabled provides (settings.liquidGlassChrome && !settings.disableBlurEffects && isGlassSupported()),
        ) {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(Color.Black),
            ) {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(
                        top = statusBarTop + LabExpandedHeaderHeight + 4.dp,
                        bottom = if (hasMiniPlayer) 180.dp else 96.dp,
                    ),
                    modifier = Modifier
                        .fillMaxSize()
                        .springOverscroll(overscrollState)
                        .hazeSource(state = hazeState),
                ) {
                    item(key = "custom_search") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = CustomisePageMargin, vertical = 6.dp),
                        ) {
                            CustomisationSearchField(
                                query = query,
                                onQueryChange = { query = it },
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                    }

                    if (shownSections.isEmpty()) {
                        item(key = "custom_empty") {
                            Text(
                                text = stringResource(R.string.cust_nothing_matches, query),
                                fontFamily = LocalAppFontFamily.current,
                                fontSize = 15.sp,
                                color = Color.White.copy(alpha = 0.6f),
                                modifier = Modifier.padding(horizontal = CustomisePageMargin, vertical = 16.dp),
                            )
                        }
                    } else {
                        shownSections.forEachIndexed { idx, section ->
                            item(key = "sec_${section.name}") {
                                if (idx > 0) {
                                    HorizontalDivider(
                                        thickness = 1.dp,
                                        color = Color.White.copy(alpha = 0.08f),
                                        modifier = Modifier.padding(
                                            horizontal = CustomisePageMargin,
                                            vertical = 20.dp,
                                        ),
                                    )
                                }
                                CustomSectionBody(
                                    section = section,
                                    settings = settings,
                                    onOpenFontPicker = { showFontPicker = true },
                                    onOpenSpotifySetup = onOpenSpotifySetup,
                                    onOpenLyricsProviders = onOpenLyricsProviders,
                                    onOpenLivePlayerStudio = {
                                        haptics.play(Haptic.Tap)
                                        if (MusicPlayerState.currentTrack != null) {
                                            onOpenLivePlayerStudio()
                                        } else {
                                            Toast.makeText(context, context.getString(R.string.cust_start_song_studio), Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                LabCollapsingTopBar(
                    title = stringResource(R.string.ui_now_playing),
                    collapse = collapse,
                    hazeState = hazeState,
                    backLabel = stringResource(R.string.ui_settings),
                    horizontalPadding = CustomisePageMargin,
                    onBack = onBack,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
        }

        if (showFontPicker) {
            FontPickerDialog(
                currentKey = settings.appFont,
                onSelect = { key ->
                    haptics.play(Haptic.Select)
                    SettingsStore.setString(context, SettingsStore.KEY_APP_FONT, key)
                    showFontPicker = false
                },
                onDismiss = { showFontPicker = false },
            )
        }
    }
}

@Composable
private fun CustomSectionBody(
    section: CustomSectionId,
    settings: SettingsUiState,
    onOpenFontPicker: () -> Unit,
    onOpenSpotifySetup: () -> Unit,
    onOpenLyricsProviders: () -> Unit,
    onOpenLivePlayerStudio: () -> Unit,
) {
    val context = LocalContext.current
    val fontFamily = LocalAppFontFamily.current

    when (section) {
        CustomSectionId.PLAYER_STYLE -> Column(Modifier.fillMaxWidth()) {
            StylePagerVisualSection(
                category = stringResource(R.string.cust_player_style_cat),
                styles = PlayerStyleOptions,
                selected = settings.playerStyle,
                nameOf = { playerStyleDisplayName(it) },
                onSelect = { style -> SettingsStore.setString(context, SettingsStore.KEY_PLAYER_STYLE, style) },
                caption = stringResource(R.string.cust_player_style_caption),
            ) { styleKey ->
                PlayerStyleLivePreview(styleKey = styleKey, settings = settings)
            }
            Spacer(Modifier.height(12.dp))
            ActionPillTile(
                icon = Icons.Rounded.Tune,
                title = stringResource(R.string.cust_customize_player_style),
                subtitle = stringResource(R.string.cust_customize_player_sub),
                trailing = playerStyleDisplayName(settings.playerStyle),
                onClick = onOpenLivePlayerStudio,
                modifier = Modifier.padding(horizontal = CustomisePageMargin),
            )
        }

        CustomSectionId.NOW_PLAYING_CHROME -> Column(
            Modifier.fillMaxWidth().padding(horizontal = CustomisePageMargin),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EffectVisualCard(
                title = stringResource(R.string.cust_artwork_chrome),
                checked = settings.playerDynamicColoring,
                onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_PLAYER_DYNAMIC_COLORING, it) },
                previewWidth = 118.dp,
                preview = { PlayerStyleLivePreview(styleKey = settings.playerStyle, settings = settings) },
            ) {
                Text(
                    text = if (settings.playerStyle == SettingsStore.PLAYER_STYLE_FLAGSHIP) stringResource(R.string.cust_flagship_bg_hdr) else stringResource(R.string.cust_backdrop_hdr),
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 9.5.sp,
                    letterSpacing = 1.sp,
                    color = LabColors.Secondary,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
                )
                if (settings.playerStyle == SettingsStore.PLAYER_STYLE_FLAGSHIP) {
                    val backdropChoices = listOf(
                        SettingsStore.FLAGSHIP_BACKDROP_AMBIENT,
                        SettingsStore.FLAGSHIP_BACKDROP_GRADIENT,
                        SettingsStore.FLAGSHIP_BACKDROP_BLACK,
                    )
                    MiniSegmented(
                        options = listOf(
                            stringResource(R.string.cust_opt_ambient),
                            stringResource(R.string.cust_opt_gradient),
                            stringResource(R.string.cust_opt_black),
                        ),
                        selectedIndex = backdropChoices.indexOf(settings.flagshipBackdrop).coerceAtLeast(0),
                        onSelect = { idx ->
                            SettingsStore.setString(
                                context,
                                SettingsStore.KEY_FLAGSHIP_BACKDROP,
                                backdropChoices.getOrElse(idx) { SettingsStore.FLAGSHIP_BACKDROP_AMBIENT },
                            )
                        },
                    )
                } else {
                    MiniSegmented(
                        options = listOf(
                            stringResource(R.string.player_type_dynamic),
                            stringResource(R.string.player_type_static),
                        ),
                        selectedIndex = if (settings.playerType == "Static") 1 else 0,
                        onSelect = { idx ->
                            SettingsStore.setString(
                                context,
                                SettingsStore.KEY_PLAYER_TYPE,
                                if (idx == 1) "Static" else "Dynamic",
                            )
                        },
                    )
                }
                Spacer(Modifier.height(8.dp))
                MiniPillSwitchRow(
                    title = stringResource(R.string.cust_full_cover_art),
                    checked = settings.fullScreenCoverArt,
                    onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_FULL_SCREEN_COVER_ART, it) },
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (settings.playerDynamicColoring) stringResource(R.string.cust_tint_glow_sub) else stringResource(R.string.cust_mono_white_sub),
                    fontFamily = fontFamily,
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    color = LabColors.Secondary,
                )
            }

            LabCard(padding = 14.dp) {
                LabToggleRow(
                    title = stringResource(R.string.cust_dynamic_coloring),
                    subtitle = stringResource(R.string.cust_dynamic_coloring_sub),
                    checked = settings.playerDynamicColoring,
                    onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_PLAYER_DYNAMIC_COLORING, it) },
                )
                LabToggleRow(
                    title = stringResource(R.string.cust_hide_quality_pill),
                    subtitle = stringResource(R.string.cust_hide_quality_pill_sub),
                    checked = settings.hideQualityTag,
                    onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_HIDE_QUALITY_TAG, it) },
                )
                LabToggleRow(
                    title = stringResource(R.string.cust_hide_volume_bar),
                    subtitle = stringResource(R.string.cust_hide_volume_bar_sub),
                    checked = settings.hideVolumeBar,
                    onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_HIDE_VOLUME_BAR, it) },
                )
                LabToggleRow(
                    title = stringResource(R.string.cust_app_launch_splash),
                    subtitle = stringResource(R.string.cust_app_launch_splash_sub),
                    checked = settings.splashScreenEnabled,
                    onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_SPLASH_SCREEN, it) },
                )
            }
        }

        CustomSectionId.COVER_ROUNDING -> Box(Modifier.fillMaxWidth().padding(horizontal = CustomisePageMargin)) {
            CoverRoundingVisualCard(
                radiusDp = settings.coverCornerRadius,
                onRadiusChange = { next ->
                    SettingsStore.setInt(context, SettingsStore.KEY_COVER_CORNER_RADIUS, next)
                },
            )
        }

        CustomSectionId.LIQUID_GLASS -> Column(
            Modifier.fillMaxWidth().padding(horizontal = CustomisePageMargin),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val blurDisabled = settings.disableBlurEffects
            val blurOn = settings.liquidGlassChrome && !blurDisabled
            val navGlassOn = settings.liquidGlassNav && !blurDisabled
            val elementBlurOn = settings.elementBlurEnabled && !blurDisabled
            val changed = blurDisabled != SettingsStore.defaultDisableBlurEffects() ||
                !settings.liquidGlassChrome || !settings.progressiveBlurEnabled || !settings.blurHighQuality ||
                abs(settings.blurStrengthPx - 25f) >= 0.5f || settings.liquidGlassNav
            EffectVisualCard(
                title = stringResource(R.string.cust_liquid_glass_blur),
                checked = blurOn,
                switchEnabled = !blurDisabled,
                onCheckedChange = {
                    if (!blurDisabled) SettingsStore.setBoolean(context, SettingsStore.KEY_LIQUID_GLASS, it)
                },
                previewWidth = VisualBlurPreviewWidth,
                canReset = changed,
                onReset = {
                    SettingsStore.setBoolean(
                        context,
                        SettingsStore.KEY_DISABLE_BLUR_EFFECTS,
                        SettingsStore.defaultDisableBlurEffects(),
                    )
                    SettingsStore.setBoolean(context, SettingsStore.KEY_LIQUID_GLASS, true)
                    SettingsStore.setBoolean(context, SettingsStore.KEY_PROGRESSIVE_BLUR, true)
                    SettingsStore.setBoolean(context, SettingsStore.KEY_BLUR_HIGH_QUALITY, true)
                    SettingsStore.setFloat(context, SettingsStore.KEY_BLUR_STRENGTH_PX, 25f)
                    SettingsStore.setBoolean(context, SettingsStore.KEY_LIQUID_GLASS_NAV, false)
                },
                preview = { LiquidGlassLivePreview(settings) },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    MiniPillSwitchRow(
                        title = stringResource(R.string.cust_disable_blur),
                        checked = blurDisabled,
                        onCheckedChange = {
                            SettingsStore.setBoolean(context, SettingsStore.KEY_DISABLE_BLUR_EFFECTS, it)
                        },
                        enabled = true,
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.graphicsLayer { alpha = if (blurOn) 1f else 0.45f },
                    ) {
                        MiniPillSwitchRow(
                            title = stringResource(R.string.cust_progressive),
                            checked = settings.progressiveBlurEnabled && !blurDisabled,
                            onCheckedChange = {
                                SettingsStore.setBoolean(context, SettingsStore.KEY_PROGRESSIVE_BLUR, it)
                            },
                            enabled = blurOn,
                        )
                        MiniPillSwitchRow(
                            title = stringResource(R.string.cust_glass_nav_pill),
                            checked = navGlassOn,
                            onCheckedChange = {
                                SettingsStore.setBoolean(context, SettingsStore.KEY_LIQUID_GLASS_NAV, it)
                            },
                            enabled = !blurDisabled,
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.cust_blur_quality_hdr),
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 9.5.sp,
                                letterSpacing = 1.sp,
                                color = LabColors.Secondary,
                                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
                            )
                            MiniSegmented(
                                options = listOf(stringResource(R.string.cust_opt_balanced), stringResource(R.string.cust_opt_high)),
                                selectedIndex = if (settings.blurHighQuality) 1 else 0,
                                onSelect = { idx ->
                                    SettingsStore.setBoolean(context, SettingsStore.KEY_BLUR_HIGH_QUALITY, idx == 1)
                                },
                                enabled = blurOn,
                            )
                        }
                    }
                }
            }

            CustomisationSliderCard(
                title = stringResource(R.string.cust_glass_blur_strength),
                valueText = stringResource(R.string.cust_px_fmt, settings.blurStrengthPx.roundToInt()),
                startLabel = stringResource(R.string.cust_px_fmt, 10),
                endLabel = stringResource(R.string.cust_px_fmt, 50),
                fraction = ((settings.blurStrengthPx - 10f) / 40f).coerceIn(0f, 1f),
                enabled = blurOn,
                onFractionChange = { f ->
                    val next = (10f + f * 40f).roundToInt().toFloat()
                    SettingsStore.setFloat(context, SettingsStore.KEY_BLUR_STRENGTH_PX, next)
                },
            )

            EffectVisualCard(
                title = stringResource(R.string.cust_element_blur),
                checked = elementBlurOn,
                switchEnabled = !blurDisabled,
                onCheckedChange = {
                    if (!blurDisabled) SettingsStore.setBoolean(context, SettingsStore.KEY_ELEMENT_BLUR, it)
                },
                modifier = Modifier.graphicsLayer { alpha = if (blurDisabled) 0.45f else 1f },
                preview = { ElementBlurLivePreview(elementBlurOn) },
            ) {
                Text(
                    text = if (blurDisabled) {
                        stringResource(R.string.cust_blur_locked_sub)
                    } else {
                        stringResource(R.string.cust_element_blur_sub)
                    },
                    fontFamily = fontFamily,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = Color.White.copy(alpha = 0.56f),
                )
            }
        }

        CustomSectionId.SWITCH_STYLE -> StylePagerVisualSection(
            category = stringResource(R.string.cust_on_off_switches_cat),
            styles = SwitchStyleOptions,
            selected = settings.switchStyle,
            nameOf = { stringResource(SettingsStore.switchStyleLabelRes(it)) },
            onSelect = { style -> SettingsStore.setString(context, SettingsStore.KEY_SWITCH_STYLE, style) },
            caption = stringResource(SettingsStore.switchStyleSummaryRes(settings.switchStyle)),
        ) { styleKey ->
            SwitchStyleLivePreview(styleKey = styleKey)
        }

        CustomSectionId.MOTION -> Column(
            Modifier.fillMaxWidth().padding(horizontal = CustomisePageMargin),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val animOn = settings.animationsEnabled
            val speedIdx = AnimationSpeedStops.indexOfFirst { it >= settings.animationSpeed - 0.01f }
                .takeIf { it >= 0 } ?: 2
            val speedLabel = if (settings.animationSpeed == 1f) "1.0×" else "${settings.animationSpeed}×"

            EffectVisualCard(
                title = stringResource(R.string.cust_animations),
                checked = animOn,
                onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_ANIMATIONS_ENABLED, it) },
                value = if (animOn) speedLabel else stringResource(R.string.off),
                preview = { AnimationSpeedLivePreview(animOn, settings.animationSpeed) },
            ) {
                Text(
                    text = if (settings.animationSpeed == 1f) stringResource(R.string.cust_natural_spring_sub) else stringResource(R.string.cust_custom_motion_sub),
                    fontFamily = fontFamily,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = Color.White.copy(alpha = 0.56f),
                )
            }

            CustomisationSliderCard(
                title = stringResource(R.string.cust_animation_speed),
                valueText = speedLabel,
                startLabel = stringResource(R.string.cust_slower),
                endLabel = stringResource(R.string.cust_faster),
                fraction = speedIdx / AnimationSpeedStops.lastIndex.toFloat(),
                enabled = animOn,
                onFractionChange = { f ->
                    val next = AnimationSpeedStops[(f * AnimationSpeedStops.lastIndex).roundToInt()]
                    SettingsStore.setFloat(context, SettingsStore.KEY_ANIMATION_SPEED, next)
                },
            )

            LabCard(padding = 14.dp) {
                LabToggleRow(
                    title = stringResource(R.string.settings_tactile_haptics),
                    subtitle = stringResource(R.string.cust_tactile_haptics_sub),
                    checked = settings.tactileHaptics,
                    onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_TACTILE_HAPTICS, it) },
                )
            }
        }

        CustomSectionId.CANVAS -> Column(
            Modifier.fillMaxWidth().padding(horizontal = CustomisePageMargin),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EffectVisualCard(
                title = stringResource(R.string.cust_animated_cover_art),
                checked = settings.animatedArtwork,
                onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_ANIMATED_ARTWORK, it) },
                preview = {
                    CanvasMotionLivePreview(
                        animatedArtwork = settings.animatedArtwork,
                        autoHideControls = settings.spotifyCanvasAutoHide,
                        showLyrics = settings.showSyncedLyricsOverCanvas,
                    )
                },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    MiniPillSwitchRow(
                        title = stringResource(R.string.cust_auto_hide_controls),
                        checked = settings.spotifyCanvasAutoHide,
                        onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_SPOTIFY_CANVAS_AUTO_HIDE, it) },
                        enabled = settings.animatedArtwork,
                    )
                    MiniPillSwitchRow(
                        title = stringResource(R.string.cust_lyrics_over_art),
                        checked = settings.showSyncedLyricsOverCanvas,
                        onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_SHOW_SYNCED_LYRICS_OVER_CANVAS, it) },
                        enabled = settings.animatedArtwork,
                    )
                }
            }

            LabCard(padding = 14.dp) {
                LabToggleRow(
                    title = stringResource(R.string.settings_prioritize_spotify_canvas),
                    subtitle = stringResource(R.string.cust_prioritize_spotify_sub),
                    checked = settings.prioritizeSpotifyCanvas,
                    onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_PRIORITIZE_SPOTIFY_CANVAS, it) },
                )
                LabToggleRow(
                    title = stringResource(R.string.cust_play_cellular),
                    subtitle = stringResource(R.string.cust_play_cellular_sub),
                    checked = settings.canvasOverCellular,
                    onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_CANVAS_OVER_CELLULAR, it) },
                )
            }

            ActionPillTile(
                icon = Icons.Rounded.Tune,
                title = stringResource(R.string.settings_spotify_canvas_setup),
                subtitle = if (settings.spotifySpdcToken.isNotBlank()) stringResource(R.string.settings_spotify_connected_sub) else stringResource(R.string.spotify_connect_sub),
                trailing = if (settings.spotifySpdcToken.isNotBlank()) stringResource(R.string.settings_connected_badge) else stringResource(R.string.settings_setup_badge),
                onClick = onOpenSpotifySetup,
            )
        }

        CustomSectionId.LYRICS -> Column(Modifier.fillMaxWidth()) {
            StylePagerVisualSection(
                category = stringResource(R.string.cust_lyrics_motion_cat),
                styles = LyricsStyleOptions,
                selected = settings.lyricsAnimationStyle,
                nameOf = { stringResource(SettingsStore.lyricsAnimationLabelRes(it)) },
                onSelect = { style -> SettingsStore.setString(context, SettingsStore.KEY_LYRICS_ANIMATION_STYLE, style) },
                caption = stringResource(SettingsStore.lyricsAnimationSummaryRes(settings.lyricsAnimationStyle)),
            ) { styleKey ->
                LyricsStyleLivePreview(
                    styleKey = styleKey,
                    timeSynced = settings.timeSyncedLyrics,
                    appFontKey = settings.appFont,
                )
            }
            Spacer(Modifier.height(12.dp))
            Column(
                Modifier.fillMaxWidth().padding(horizontal = CustomisePageMargin),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LabCard(padding = 14.dp) {
                    LabToggleRow(
                        title = stringResource(R.string.settings_time_synced_lyrics),
                        subtitle = stringResource(R.string.cust_time_synced_sub),
                        checked = settings.timeSyncedLyrics,
                        onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_TIME_SYNCED_LYRICS, it) },
                    )
                }

                // Font Customizer Specimen Card
                val interaction = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressBounce(interaction, 0.98f)
                        .clip(VisualCardShape)
                        .background(LabColors.Card)
                        .border(0.6.dp, Color.White.copy(alpha = 0.08f), VisualCardShape)
                        .clickable(interaction, null, onClick = onOpenFontPicker)
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                ) {
                    AnimatedFontSpecimen(appFontKey = settings.appFont)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.cust_app_typography), fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                        Text(
                            text = AppFont.fromKey(settings.appFont).label,
                            fontFamily = fontFamily,
                            fontSize = 12.5.sp,
                            color = LabColors.Secondary,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = LabColors.Secondary,
                    )
                }

                ActionPillTile(
                    icon = Icons.Rounded.Tune,
                    title = stringResource(R.string.cust_lyrics_providers_title),
                    subtitle = stringResource(R.string.cust_lyrics_providers_sub, settings.lyricsProviderOrder.count { it !in settings.disabledLyricsProviders }),
                    trailing = stringResource(R.string.settings_configure),
                    onClick = onOpenLyricsProviders,
                )
            }
        }

        CustomSectionId.HOME_CHROME -> Column(Modifier.fillMaxWidth()) {
            StylePagerVisualSection(
                category = stringResource(R.string.cust_home_top_card_cat),
                styles = TopCardOptions,
                selected = settings.topCardType,
                nameOf = { topCardDisplayName(it) },
                onSelect = { SettingsStore.setString(context, SettingsStore.KEY_TOP_CARD_TYPE, it) },
                caption = stringResource(R.string.cust_home_top_card_caption),
            ) { cardType ->
                HomeTopCardLivePreview(topCardType = cardType, coverRadiusDp = settings.coverCornerRadius)
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().padding(horizontal = CustomisePageMargin)) {
                EffectVisualCard(
                    title = stringResource(R.string.settings_hide_status_bar),
                    checked = settings.hideStatusBar,
                    onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_HIDE_STATUS_BAR, it) },
                    preview = { StatusBarLivePreview(settings.hideStatusBar) },
                ) {
                    Text(
                        text = stringResource(R.string.cust_hide_status_bar_desc),
                        fontFamily = fontFamily,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = Color.White.copy(alpha = 0.56f),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().padding(horizontal = CustomisePageMargin)) {
                EffectVisualCard(
                    title = stringResource(R.string.cust_hide_system_navs_title),
                    checked = settings.hideSystemNavInPlayer,
                    onCheckedChange = {
                        SettingsStore.setBoolean(context, SettingsStore.KEY_HIDE_SYSTEM_NAV_IN_PLAYER, it)
                    },
                    preview = { SystemNavLivePreview(settings.hideSystemNavInPlayer) },
                ) {
                    Text(
                        text = stringResource(R.string.cust_hide_system_navs_desc),
                        fontFamily = fontFamily,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = Color.White.copy(alpha = 0.56f),
                    )
                }
            }
        }

        CustomSectionId.GESTURES -> Column(
            Modifier.fillMaxWidth().padding(horizontal = CustomisePageMargin),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.cust_gestures_swipes),
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                letterSpacing = (-0.04).em,
                color = Color.White,
            )

            SwipeConfigCard(
                title = stringResource(R.string.cust_swipe_right),
                subtitle = stringResource(R.string.cust_swipe_right_sub),
                toRight = true,
                action = SongSwipeAction.fromKey(settings.swipeRightAction),
                onPick = { picked -> SettingsStore.setString(context, SettingsStore.KEY_SWIPE_RIGHT_ACTION, picked.key) },
            )

            SwipeConfigCard(
                title = stringResource(R.string.cust_swipe_left),
                subtitle = stringResource(R.string.cust_swipe_left_sub),
                toRight = false,
                action = SongSwipeAction.fromKey(settings.swipeLeftAction),
                onPick = { picked -> SettingsStore.setString(context, SettingsStore.KEY_SWIPE_LEFT_ACTION, picked.key) },
            )

            LabCard(padding = 18.dp) {
                Text(
                    text = stringResource(R.string.cust_player_gestures),
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    color = Color.White,
                )
                Text(
                    text = stringResource(R.string.cust_player_gestures_sub),
                    fontFamily = fontFamily,
                    fontSize = 12.5.sp,
                    color = LabColors.Secondary,
                    modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
                )
                LabToggleRow(
                    title = stringResource(R.string.cust_swipe_down_anywhere),
                    subtitle = stringResource(R.string.cust_swipe_down_anywhere_sub),
                    checked = settings.playerSwipeDownAnywhere,
                    onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_PLAYER_SWIPE_DOWN_ANYWHERE, it) },
                )
                LabToggleRow(
                    title = stringResource(R.string.cust_mini_pull_up),
                    subtitle = stringResource(R.string.cust_mini_pull_up_sub),
                    checked = settings.playerSwipeUpFollows,
                    onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_PLAYER_SWIPE_UP_FOLLOWS, it) },
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.cust_vol_bar_edge_hdr),
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 1.2.sp,
                    color = LabColors.Secondary,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                LabSegmented(
                    options = listOf(stringResource(R.string.cust_opt_right), stringResource(R.string.cust_opt_left)),
                    selectedIndex = if (settings.volumeBarSide.equals("Left", true)) 1 else 0,
                    onSelect = { idx ->
                        SettingsStore.setString(context, SettingsStore.KEY_VOLUME_BAR_SIDE, if (idx == 1) "Left" else "Right")
                    },
                    height = 42.dp,
                )
            }
        }
    }
}

@Composable
private fun SwipeConfigCard(
    title: String,
    subtitle: String,
    toRight: Boolean,
    action: SongSwipeAction,
    onPick: (SongSwipeAction) -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    var expanded by remember { mutableStateOf(false) }
    val chevronDeg by animateFloatAsState(if (expanded) 180f else 0f, tween(200), label = "swipeChevron")
    LabCard(padding = 18.dp) {
        Text(
            text = title,
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 19.sp,
            color = LabColors.Primary,
        )
        Text(
            text = subtitle,
            fontFamily = fontFamily,
            fontSize = 12.5.sp,
            color = LabColors.Secondary,
            modifier = Modifier.padding(top = 2.dp),
        )
        Spacer(Modifier.height(18.dp))
        LiveSwipeActionPreview(action = action, toRight = toRight)
        Spacer(Modifier.height(18.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(LabColors.Row)
                .clickable { expanded = !expanded }
                .padding(horizontal = 14.dp),
        ) {
            SwipeActionBadge(action)
            Crossfade(targetState = action, animationSpec = tween(180), modifier = Modifier.weight(1f), label = "swipePickLabel") { a ->
                Text(
                    text = stringResource(a.titleRes),
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp,
                    color = LabColors.Primary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = LabColors.Secondary,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = chevronDeg },
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(220)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF141416))
                    .padding(8.dp),
            ) {
                SongSwipeAction.entries.forEach { option ->
                    val selected = option == action
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) LabColors.Row else Color.Transparent)
                            .clickable {
                                onPick(option)
                                expanded = false
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        SwipeActionBadge(option)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = stringResource(option.titleRes),
                            fontFamily = fontFamily,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = 14.sp,
                            color = if (selected) Color.White else LabColors.Secondary,
                            modifier = Modifier.weight(1f),
                        )
                        if (selected) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SwipeActionBadge(action: SongSwipeAction) {
    val c = Color(action.colorHex)
    val icon = when (action) {
        SongSwipeAction.PLAY_NEXT -> Icons.Rounded.PlaylistPlay
        SongSwipeAction.ADD_TO_QUEUE -> Icons.Rounded.QueueMusic
        SongSwipeAction.TOGGLE_LIKE -> Icons.Rounded.Favorite
        SongSwipeAction.DOWNLOAD -> Icons.Rounded.Download
        SongSwipeAction.DETAILS -> Icons.Rounded.Info
        SongSwipeAction.OFF -> Icons.Rounded.PlaylistPlay
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(c.copy(alpha = 0.22f)),
    ) {
        Icon(icon, contentDescription = null, tint = c, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun ActionPillTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailing: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fontFamily = LocalAppFontFamily.current
    val interaction = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .pressBounce(interaction, 0.98f)
            .clip(RoundedCornerShape(22.dp))
            .background(LabColors.Card)
            .border(0.6.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
            .clickable(interaction, null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(LabColors.Row),
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Color.White)
            Text(
                text = subtitle,
                fontFamily = fontFamily,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                color = LabColors.Secondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(trailing, fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = LabColors.Secondary)
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = LabColors.Secondary, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun FontPickerDialog(
    currentKey: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Color.Black)
                .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp))
                .padding(20.dp),
        ) {
            Text(stringResource(R.string.cust_app_font), fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Color.White)
            Text(stringResource(R.string.cust_app_font_sub), fontFamily = fontFamily, fontSize = 12.5.sp, color = LabColors.Secondary)
            Spacer(Modifier.height(14.dp))
            AppFont.entries.forEach { font ->
                val selected = font.key == currentKey || (currentKey == "system" && font == AppFont.SYSTEM)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) LabColors.Row else Color.Transparent)
                        .clickable { onSelect(font.key) }
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                ) {
                    Text(
                        text = font.label,
                        fontFamily = fontFamily,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 15.sp,
                        color = if (selected) Color.White else LabColors.Secondary,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        Box(Modifier.size(22.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
    }
}
