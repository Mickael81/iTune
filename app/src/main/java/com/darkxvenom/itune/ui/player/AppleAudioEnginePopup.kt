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

package com.darkxvenom.itune.ui.player


import androidx.compose.ui.res.stringResource
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.darkxvenom.itune.R
import com.darkxvenom.itune.audio.AirBeatsEqPresets
import com.darkxvenom.itune.audio.AudioEngineManager
import com.darkxvenom.itune.audio.AudioEngineUiState
import com.darkxvenom.itune.audio.AudioOutputManager
import com.darkxvenom.itune.audio.AudioOutputUiState
import com.darkxvenom.itune.audio.AudioVisualizerStats
import com.darkxvenom.itune.audio.DjPreset
import com.darkxvenom.itune.audio.NormalizationProfile
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.ui.settings.AppleGlassSwitch
import com.darkxvenom.itune.ui.theme.AppleMusicRed
import com.darkxvenom.itune.ui.theme.AppleTextSecondary
import kotlin.math.abs
import kotlin.math.roundToInt

internal val LocalEngineCardSurface = compositionLocalOf { Color(0xFF0E0E10) }
internal val LocalEngineElevatedSurface = compositionLocalOf { Color(0xFF1C1C1E) }

private val EngineCardBlack: Color
    @Composable get() = LocalEngineCardSurface.current
private val EngineElevatedBlack: Color
    @Composable get() = LocalEngineElevatedSurface.current
private val EngineActivePillBlack = Color(0xFF343438)
private val EngineActiveGreen = Color(0xFF30D158)

enum class EnginePopupPage {
    MAIN,
    DOLBY_ATMOS,
    EIGHT_D,
    SPATIAL,
    EQUALIZER,
    DJ_CONSOLE,
    NORMALIZATION,
    BIT_PERFECT,
    PIPELINE,
}

@Composable
internal fun audioEnginePageTitle(page: EnginePopupPage): String = when (page) {
    EnginePopupPage.MAIN -> stringResource(R.string.eng_title_main)
    EnginePopupPage.DOLBY_ATMOS -> stringResource(R.string.lab_dolby_atmos)
    EnginePopupPage.EIGHT_D -> stringResource(R.string.eng_title_8d)
    EnginePopupPage.SPATIAL -> stringResource(R.string.lab_spatial_audio)
    EnginePopupPage.EQUALIZER -> stringResource(R.string.lab_tile_eq)
    EnginePopupPage.DJ_CONSOLE -> stringResource(R.string.fx_dj_console_title)
    EnginePopupPage.NORMALIZATION -> stringResource(R.string.eng_title_norm)
    EnginePopupPage.BIT_PERFECT -> stringResource(R.string.eng_title_bitperfect)
    EnginePopupPage.PIPELINE -> stringResource(R.string.lab_signal_pipeline)
}

@Composable
internal fun audioEnginePageSubtitle(
    page: EnginePopupPage,
    state: AudioEngineUiState,
    outputName: String,
    bitPerfectActive: Boolean,
    trackTitle: String?,
): String = when (page) {
    EnginePopupPage.MAIN -> if (state.bypassAllEffects) {
        stringResource(R.string.eng_pure_bypass_active)
    } else {
        "${state.pillBadge.text} • $outputName"
    }
    EnginePopupPage.DOLBY_ATMOS -> if (state.dolbyAtmosEnabled) {
        stringResource(if (state.dolbyWidthWide) R.string.eng_wide_atmos_active else R.string.eng_bal_atmos_active)
    } else {
        stringResource(R.string.sources_disabled)
    }
    EnginePopupPage.EIGHT_D -> if (state.eightDAudioEnabled) stringResource(R.string.eng_8d_orbit_active, state.eightDAudioLevel) else stringResource(R.string.sources_disabled)
    EnginePopupPage.SPATIAL -> if (state.spatialAudioEnabled) stringResource(R.string.eng_soundstage_fmt, "%.1f".format(state.spatialWidth)) else stringResource(R.string.sources_disabled)
    EnginePopupPage.EQUALIZER -> if (state.eqEnabled) stringResource(R.string.eng_eq_preset_fmt, state.eqPreset) else stringResource(R.string.eq_disabled_flat)
    EnginePopupPage.DJ_CONSOLE -> if (state.djEnabled) stringResource(R.string.eng_dj_live_active) else stringResource(R.string.eng_turned_off)
    EnginePopupPage.NORMALIZATION -> if (state.normalizationEnabled) {
        "${state.normalizationProfile.label} (${state.normalizationProfile.targetLufs.toInt()} LUFS)"
    } else {
        stringResource(R.string.sources_disabled)
    }
    EnginePopupPage.BIT_PERFECT -> stringResource(if (bitPerfectActive) R.string.eng_bit_exact_path else R.string.eng_api34_dac)
    EnginePopupPage.PIPELINE -> stringResource(R.string.eng_pipeline_sub_fmt, trackTitle ?: stringResource(R.string.output_ready), outputName)
}

/**
 * Apple liquid-glass water-drop popup opened from the Full Player center quality/engine pill (`iMusic • 128k` / `Dolby Atmos` / `8D Audio`).
 * Main screen exposes clean On/Off cards for every AirBeats audio effect + Equalizer + DJ Panel + Bit-Perfect + Normalization.
 * Tapping any toggle updates DSP immediately; tapping a title card opens that effect's dedicated options view.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun AppleAudioEnginePopup(
    visible: Boolean,
    track: MusicTrack? = null,
    artUrl: String?,
    anchorCenterXPx: Float,
    anchorCenterYPx: Float,
    statusBarTopDp: Dp,
    navBottomDp: Dp,
    maxHeightDp: Dp,
    rootCoordsProvider: () -> LayoutCoordinates?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current

    val state by AudioEngineManager.state.collectAsStateWithLifecycle()
    val outputState by AudioOutputManager.state.collectAsStateWithLifecycle()
    val vizStats by AudioEngineManager.visualizerManager.stats.collectAsStateWithLifecycle()

    var activePage by remember(visible) { androidx.compose.runtime.mutableStateOf(EnginePopupPage.MAIN) }

    BackHandler(enabled = visible) {
        if (activePage != EnginePopupPage.MAIN) {
            activePage = EnginePopupPage.MAIN
        } else {
            onDismiss()
        }
    }

    val headerTitle = audioEnginePageTitle(activePage)
    val headerSubtitle = audioEnginePageSubtitle(
        page = activePage,
        state = state,
        outputName = outputState.activeDevice?.name ?: stringResource(R.string.settings_phone_speaker),
        bitPerfectActive = outputState.bitPerfectActive,
        trackTitle = track?.title,
    )

    AppleFrostedPopupOverlay(
        visible = visible,
        title = headerTitle,
        subtitle = headerSubtitle,
        artUrl = artUrl,
        anchorCenterXPx = anchorCenterXPx,
        anchorCenterYPx = anchorCenterYPx,
        maxHeightDp = maxHeightDp,
        statusBarTopDp = statusBarTopDp,
        rootCoordsProvider = rootCoordsProvider,
        onDismiss = onDismiss,
        onBack = {
            if (activePage != EnginePopupPage.MAIN) {
                activePage = EnginePopupPage.MAIN
            } else {
                onDismiss()
            }
        },
        isTopAnchored = false,
        bottomClearanceDp = (88.dp + navBottomDp).coerceIn(76.dp, maxHeightDp * 0.45f),
        hasInputFocusPage = false,
        modifier = modifier,
        headerActions = {
            if (activePage != EnginePopupPage.MAIN) {
                EngineHeaderIconButton(
                    contentDescription = stringResource(R.string.ui_back_to_audio_engine),
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        activePage = EnginePopupPage.MAIN
                    },
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (activePage == EnginePopupPage.EQUALIZER || activePage == EnginePopupPage.DJ_CONSOLE) {
                EngineHeaderIconButton(
                    contentDescription = stringResource(R.string.ui_reset),
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        if (activePage == EnginePopupPage.EQUALIZER) {
                            AudioEngineManager.resetEqualizer()
                        } else {
                            AudioEngineManager.applyDjPreset(DjPreset.DEFAULT)
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.ui_reset),
                        tint = Color.White,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        },
    ) {
        AnimatedContent(
            targetState = activePage,
            transitionSpec = {
                if (targetState == EnginePopupPage.MAIN) {
                    (slideInHorizontally(tween(240)) { -it / 3 } + fadeIn(tween(180))) togetherWith
                        (slideOutHorizontally(tween(240)) { it / 3 } + fadeOut(tween(150)))
                } else {
                    (slideInHorizontally(tween(240)) { it / 3 } + fadeIn(tween(180))) togetherWith
                        (slideOutHorizontally(tween(240)) { -it / 3 } + fadeOut(tween(150)))
                }
            },
            label = "audioEngineSubpage",
        ) { page ->
            when (page) {
                EnginePopupPage.MAIN -> MainAudioEngineList(
                    state = state,
                    bitPerfectActive = outputState.bitPerfectActive,
                    activeOutputName = outputState.activeDevice?.name ?: stringResource(R.string.settings_phone_speaker),
                    onOpenPage = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        activePage = it
                    },
                )
                else -> AudioEngineSubpageContent(
                    page = page,
                    track = track,
                    state = state,
                    outputState = outputState,
                    vizStats = vizStats,
                    onOpenSystemDolby = { AudioEngineManager.openSystemDolbyOrAudioEffects(context) },
                    onDismiss = onDismiss,
                )
            }
        }
    }
}

/**
 * Reusable editable detail content shared between [AppleAudioEnginePopup] and Settings Audio Effect sub-screens.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun AudioEngineSubpageContent(
    page: EnginePopupPage,
    track: MusicTrack?,
    state: AudioEngineUiState,
    outputState: AudioOutputUiState,
    vizStats: AudioVisualizerStats,
    onOpenSystemDolby: () -> Boolean,
    onDismiss: () -> Unit = {},
) {
    when (page) {
        EnginePopupPage.DOLBY_ATMOS -> DolbyAtmosOptionsPage(
            state = state,
            onOpenSystemDolby = onOpenSystemDolby,
        )
        EnginePopupPage.EIGHT_D -> EightDOptionsPage(state = state)
        EnginePopupPage.SPATIAL -> SpatialAudioOptionsPage(state = state)
        EnginePopupPage.EQUALIZER -> EqualizerOptionsPage(state = state)
        EnginePopupPage.DJ_CONSOLE -> DjConsoleOptionsPage(state = state, vizStats = vizStats)
        EnginePopupPage.NORMALIZATION -> NormalizationOptionsPage(state = state)
        EnginePopupPage.BIT_PERFECT -> BitPerfectOptionsPage(
            state = state,
            bitPerfectActive = outputState.bitPerfectActive,
            usbPresent = outputState.usbDevicePresent,
            bitPerfectFormatLabel = outputState.bitPerfectFormatLabel,
        )
        EnginePopupPage.PIPELINE, EnginePopupPage.MAIN -> SignalPipelinePage(
            track = track,
            state = state,
            deviceName = outputState.activeDevice?.name ?: stringResource(R.string.settings_phone_speaker),
            sampleRate = outputState.activeDevice?.sampleRateLabel ?: "48 kHz",
            onUpgradeQuality = {
                onDismiss()
                com.darkxvenom.itune.backend.MusicPlayerState.upgradeCurrentQuality()
            },
        )
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun MainAudioEngineList(
    state: AudioEngineUiState,
    bitPerfectActive: Boolean,
    activeOutputName: String,
    onOpenPage: (EnginePopupPage) -> Unit,
) {
    val view = LocalView.current
    val effectsDisabled = state.bypassAllEffects || (state.bitPerfectEnabled && bitPerfectActive)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EngineSectionLabel(stringResource(R.string.eng_sec_fx_eq), stringResource(R.string.eng_tap_options_hint))

        EngineToggleCardRow(
            iconRes = R.drawable.ic_dolby_atmos,
            title = stringResource(R.string.lab_dolby_atmos),
            subtitle = if (state.dolbyAtmosEnabled && !effectsDisabled) {
                stringResource(if (state.dolbyWidthWide) R.string.eng_dolby_wide_row_sub else R.string.eng_dolby_bal_row_sub)
            } else {
                stringResource(R.string.eng_dolby_off_sub)
            },
            checked = state.dolbyAtmosEnabled && !effectsDisabled,
            switchEnabled = !effectsDisabled,
            onCardClick = { onOpenPage(EnginePopupPage.DOLBY_ATMOS) },
            onCheckedChange = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                AudioEngineManager.setDolbyAtmosEnabled(it)
            },
        )

        EngineToggleCardRow(
            iconRes = R.drawable.ic_fx_8d,
            title = stringResource(R.string.fx_8d_title),
            subtitle = if (state.eightDAudioEnabled && !effectsDisabled) {
                stringResource(R.string.eng_8d_row_on_sub, state.eightDAudioLevel)
            } else {
                stringResource(R.string.eng_8d_row_off_sub)
            },
            checked = state.eightDAudioEnabled && !effectsDisabled,
            switchEnabled = !effectsDisabled,
            onCardClick = { onOpenPage(EnginePopupPage.EIGHT_D) },
            onCheckedChange = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                AudioEngineManager.setEightDAudioEnabled(it)
            },
        )

        EngineToggleCardRow(
            iconRes = R.drawable.ic_fx_spatial,
            title = stringResource(R.string.lab_spatial_audio),
            subtitle = if (state.spatialAudioEnabled && !effectsDisabled) {
                stringResource(R.string.eng_spatial_row_on_sub, "%.1f".format(state.spatialWidth))
            } else {
                stringResource(R.string.eng_spatial_row_off_sub)
            },
            checked = state.spatialAudioEnabled && !effectsDisabled,
            switchEnabled = !effectsDisabled,
            onCardClick = { onOpenPage(EnginePopupPage.SPATIAL) },
            onCheckedChange = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                AudioEngineManager.setSpatialAudioEnabled(it)
            },
        )

        EngineToggleCardRow(
            iconRes = R.drawable.ic_settings_equalizer,
            title = stringResource(R.string.lab_tile_eq),
            subtitle = if (state.eqEnabled && !effectsDisabled) {
                stringResource(R.string.eng_eq_row_on_sub, state.eqPreset)
            } else {
                stringResource(R.string.eng_eq_row_off_sub)
            },
            checked = state.eqEnabled && !effectsDisabled,
            switchEnabled = !effectsDisabled,
            onCardClick = { onOpenPage(EnginePopupPage.EQUALIZER) },
            onCheckedChange = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                AudioEngineManager.setEqualizerEnabled(it)
            },
        )

        EngineToggleCardRow(
            iconRes = R.drawable.ic_fx_low_pass,
            title = stringResource(R.string.fx_lp_title),
            subtitle = if (state.lowPassFilterActive && !effectsDisabled) {
                stringResource(R.string.eng_lp_row_live_sub)
            } else if (state.lowPassFilterEnabled && !effectsDisabled) {
                stringResource(R.string.eng_lp_row_armed_sub)
            } else {
                stringResource(R.string.eng_lp_row_off_sub)
            },
            checked = state.lowPassFilterEnabled && !effectsDisabled,
            switchEnabled = !effectsDisabled,
            onCardClick = {
                val next = !state.lowPassFilterEnabled
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                AudioEngineManager.setLowPassFilterEnabled(next)
            },
            onCheckedChange = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                AudioEngineManager.setLowPassFilterEnabled(it)
            },
        )

        val boostTag = stringResource(R.string.fx_slider_boost)
        val echoTag = stringResource(R.string.eng_dj_tab_echo)
        val filterTag = stringResource(R.string.ui_filter)
        val djFallback = stringResource(R.string.eng_dj_row_fallback)
        EngineToggleCardRow(
            iconRes = R.drawable.ic_dj_console,
            title = stringResource(R.string.eng_dj_panel_title),
            subtitle = if (state.djEnabled && !effectsDisabled) {
                buildString {
                    if (state.djBoostEnabled) append("${state.djBoostPercent}% $boostTag • ")
                    if (state.echoEnabled) append("$echoTag • ")
                    if (abs(state.filterSweep) > 0.02f) append("$filterTag • ")
                    if (state.tempoSpeed != 1f) append("${"%.2f".format(state.tempoSpeed)}x")
                    if (isEmpty()) append(djFallback)
                }
            } else {
                stringResource(R.string.eng_dj_row_off_sub)
            },
            checked = state.djEnabled && !effectsDisabled,
            switchEnabled = !effectsDisabled,
            onCardClick = { onOpenPage(EnginePopupPage.DJ_CONSOLE) },
            onCheckedChange = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                AudioEngineManager.setDjEnabled(it)
            },
        )

        Spacer(Modifier.height(2.dp))
        EngineSectionLabel(stringResource(R.string.eng_sec_loudness_pure), null)

        EngineToggleCardRow(
            iconRes = R.drawable.ic_fx_normalization,
            title = stringResource(R.string.eng_title_norm),
            subtitle = if (state.normalizationEnabled && !effectsDisabled) {
                "${state.normalizationProfile.label} (${state.normalizationProfile.targetLufs.toInt()} LUFS)"
            } else {
                stringResource(R.string.eng_norm_row_off_sub)
            },
            checked = state.normalizationEnabled && !effectsDisabled,
            switchEnabled = !effectsDisabled,
            onCardClick = { onOpenPage(EnginePopupPage.NORMALIZATION) },
            onCheckedChange = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                AudioEngineManager.setNormalizationEnabled(it)
            },
        )

        EngineToggleCardRow(
            iconRes = R.drawable.ic_output_bit_perfect,
            title = stringResource(R.string.eng_title_bitperfect),
            subtitle = if (bitPerfectActive) {
                stringResource(R.string.eng_usb_row_lock_sub)
            } else if (state.bitPerfectEnabled) {
                stringResource(R.string.eng_usb_row_armed_sub)
            } else {
                stringResource(R.string.eng_usb_row_off_sub)
            },
            checked = state.bitPerfectEnabled,
            switchEnabled = true,
            onCardClick = { onOpenPage(EnginePopupPage.BIT_PERFECT) },
            onCheckedChange = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                AudioEngineManager.setBitPerfectEnabled(it)
            },
        )

        EngineToggleCardRow(
            iconRes = R.drawable.ic_fx_bypass,
            title = stringResource(R.string.pass_bypass_title),
            subtitle = stringResource(
                if (state.bypassAllEffects) R.string.eng_bypass_row_on_sub else R.string.eng_bypass_row_off_sub,
            ),
            checked = state.bypassAllEffects,
            switchEnabled = true,
            onCardClick = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                AudioEngineManager.setBypassAllEffects(!state.bypassAllEffects)
            },
            onCheckedChange = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                AudioEngineManager.setBypassAllEffects(it)
            },
        )

        EngineActionCardRow(
            iconRes = R.drawable.ic_output_pipeline,
            title = stringResource(R.string.lab_signal_pipeline),
            subtitle = "${state.pillBadge.text} -> $activeOutputName",
            onClick = { onOpenPage(EnginePopupPage.PIPELINE) },
        )
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun DolbyAtmosOptionsPage(
    state: AudioEngineUiState,
    onOpenSystemDolby: () -> Boolean,
) {
    val context = LocalContext.current
    val view = LocalView.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        EngineSwitchBannerCard(
            iconRes = R.drawable.ic_dolby_atmos,
            title = stringResource(R.string.lab_dolby_atmos),
            subtitle = stringResource(
                if (state.dolbyAtmosEnabled) R.string.eng_dolby_on_sub else R.string.eng_dolby_off_toggle_sub,
            ),
            checked = state.dolbyAtmosEnabled,
            onCheckedChange = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                AudioEngineManager.setDolbyAtmosEnabled(it)
            },
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(EngineCardBlack)
                .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EngineSectionLabel(stringResource(R.string.eng_sec_atmos_proc), null)
            EngineKeyValueRow(
                stringResource(R.string.eng_decoder_hw),
                stringResource(if (state.dolbyHardwareSupported) R.string.eng_eac3_supported else R.string.eng_virtual_atmos),
            )
            EngineKeyValueRow(
                stringResource(R.string.eng_soundstage_mode),
                stringResource(if (state.dolbyWidthWide) R.string.eng_wide_275 else R.string.eng_bal_225),
            )

            Spacer(Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EngineBlackChoiceChip(
                    label = stringResource(R.string.fx_chip_bal_225),
                    selected = !state.dolbyWidthWide,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        AudioEngineManager.setDolbyWidthWide(false)
                    },
                    modifier = Modifier.weight(1f),
                )
                EngineBlackChoiceChip(
                    label = stringResource(R.string.fx_chip_wide_275),
                    selected = state.dolbyWidthWide,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        AudioEngineManager.setDolbyWidthWide(true)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        EngineBlackPillButton(
            label = stringResource(R.string.eng_open_dolby_panel),
            onClick = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                if (!onOpenSystemDolby()) {
                    android.widget.Toast.makeText(context, context.getString(R.string.toast_system_sound_panel_opened), android.widget.Toast.LENGTH_SHORT).show()
                }
            },
        )
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun EightDOptionsPage(state: AudioEngineUiState) {
    val view = LocalView.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        EngineSwitchBannerCard(
            iconRes = R.drawable.ic_fx_8d,
            title = stringResource(R.string.eng_8d_toggle_title),
            subtitle = if (state.eightDAudioEnabled) stringResource(R.string.eng_8d_toggle_on_sub, state.eightDAudioLevel) else stringResource(R.string.eng_8d_toggle_off_sub),
            checked = state.eightDAudioEnabled,
            onCheckedChange = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                AudioEngineManager.setEightDAudioEnabled(it)
            },
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(EngineCardBlack)
                .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                .padding(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.ui_orbit_intensity_speed),
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.ui_d_eeda119e, state.eightDAudioLevel),
                    color = EngineActiveGreen,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = stringResource(
                    when {
                        state.eightDAudioLevel <= 3 -> R.string.eng_8d_desc_3
                        state.eightDAudioLevel <= 7 -> R.string.eng_8d_desc_7
                        state.eightDAudioLevel == 8 -> R.string.eng_8d_desc_8
                        state.eightDAudioLevel <= 12 -> R.string.eng_8d_desc_12
                        else -> R.string.eng_8d_desc_max
                    },
                ),
                color = Color.White.copy(alpha = 0.58f),
                fontSize = 11.5.sp,
                modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
            )

            EngineCapsuleSlider(
                fraction = (state.eightDAudioLevel - 1) / 15f,
                onFractionChange = { frac ->
                    val lvl = (1 + (frac * 15f).roundToInt()).coerceIn(1, 16)
                    if (lvl != state.eightDAudioLevel) {
                        AudioEngineManager.setEightDAudioLevel(lvl)
                    }
                },
            )

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(1, 4, 8, 12, 16).forEach { lvl ->
                    EngineBlackChoiceChip(
                        label = "${lvl}D",
                        selected = state.eightDAudioLevel == lvl,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            AudioEngineManager.setEightDAudioLevel(lvl)
                            if (!state.eightDAudioEnabled) AudioEngineManager.setEightDAudioEnabled(true)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun SpatialAudioOptionsPage(state: AudioEngineUiState) {
    val view = LocalView.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        EngineSwitchBannerCard(
            iconRes = R.drawable.ic_fx_spatial,
            title = stringResource(R.string.lab_spatial_audio),
            subtitle = stringResource(R.string.eng_spatial_sub),
            checked = state.spatialAudioEnabled,
            onCheckedChange = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                AudioEngineManager.setSpatialAudioEnabled(it)
            },
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(EngineCardBlack)
                .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(R.string.ui_soundstage_width), color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                Text("${"%.2f".format(state.spatialWidth)}x", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            EngineCapsuleSlider(
                fraction = (state.spatialWidth - 1.0f) / 2.0f,
                onFractionChange = { f -> AudioEngineManager.setSpatialWidth(1.0f + f * 2.0f) },
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        AudioEngineManager.setSpatialCrossfeed(!state.spatialCrossfeed)
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.ui_acoustic_head_shadow_crossfeed), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text(stringResource(R.string.ui_text_4e37ece023), color = Color.White.copy(alpha = 0.56f), fontSize = 11.sp)
                }
                AppleGlassSwitch(
                    checked = state.spatialCrossfeed,
                    onCheckedChange = { AudioEngineManager.setSpatialCrossfeed(it) },
                )
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun EqualizerOptionsPage(state: AudioEngineUiState) {
    val view = LocalView.current
    // View mode: 0 = Both (Dot Curve + Seekbars simultaneously), 1 = Dots Only, 2 = Sliders Only
    var viewMode by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        EngineSwitchBannerCard(
            iconRes = R.drawable.ic_settings_equalizer,
            title = stringResource(R.string.lab_tile_eq),
            subtitle = if (state.eqEnabled) {
                val hwNote = stringResource(if (state.eqHardwareAttached) R.string.eng_eq_hw_linked else R.string.eng_eq_sess_active)
                "${state.eqPreset} • $hwNote"
            } else {
                stringResource(R.string.eng_eq_off_toggle_sub)
            },
            checked = state.eqEnabled,
            onCheckedChange = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                AudioEngineManager.setEqualizerEnabled(it)
            },
        )

        // Apple-styled black segmented mode switcher: Both / Dot Curve / Seekbars
        EngineBlackSegmentedBar(
            labels = listOf(
                stringResource(R.string.eng_eq_tab_both),
                stringResource(R.string.eng_eq_tab_dots),
                stringResource(R.string.eng_eq_tab_seekbars),
            ),
            selectedIndex = viewMode,
            onSelect = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                viewMode = it
            },
        )

        // Interactive Apple Dot-Based Spline EQ Graph
        AnimatedVisibility(visible = viewMode == 0 || viewMode == 1) {
            EqualizerDotCurveCard(
                bandsMb = state.eqBandsMb,
                freqsHz = state.eqFrequenciesHz,
                minMb = state.eqMinMb,
                maxMb = state.eqMaxMb,
                enabled = state.eqEnabled,
                onBandChange = { idx, mb ->
                    AudioEngineManager.setEqualizerBandLevel(idx, mb)
                },
            )
        }

        // Apple Capsule Seekbar-Based Band Sliders
        AnimatedVisibility(visible = viewMode == 0 || viewMode == 2) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(EngineCardBlack)
                    .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EngineSectionLabel(stringResource(R.string.eq_band_faders_hdr), "dB")
                state.eqBandsMb.forEachIndexed { index, levelMb ->
                    val hz = state.eqFrequenciesHz.getOrNull(index) ?: 0
                    val label = if (hz >= 1000) "${hz / 1000} kHz" else "${hz} Hz"
                    val span = (state.eqMaxMb - state.eqMinMb).coerceAtLeast(1).toFloat()
                    val frac = ((levelMb - state.eqMinMb) / span).coerceIn(0f, 1f)
                    val db = levelMb / 100f

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = label,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.width(52.dp),
                        )
                        EngineCapsuleSlider(
                            fraction = frac,
                            onFractionChange = { nextFrac ->
                                val nextMb = (state.eqMinMb + (nextFrac * span)).roundToInt()
                                AudioEngineManager.setEqualizerBandLevel(index, nextMb)
                            },
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = stringResource(R.string.ui_text_c6a3564f1d).format(db),
                            color = if (levelMb == 0) Color.White.copy(alpha = 0.50f) else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.width(42.dp).padding(start = 6.dp),
                        )
                    }
                }
            }
        }

        // AirBeats 12 EQ Presets in Obsidian Black Pills
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(EngineCardBlack)
                .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                .padding(12.dp),
        ) {
            EngineSectionLabel(stringResource(R.string.eng_presets_hdr_brand), state.eqPreset)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                AirBeatsEqPresets.forEach { preset ->
                    val selected = state.eqPreset.equals(preset.name, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) EngineActivePillBlack else EngineElevatedBlack)
                            .border(
                                width = 0.6.dp,
                                color = if (selected) Color.White.copy(alpha = 0.40f) else Color.White.copy(alpha = 0.12f),
                                shape = CircleShape,
                            )
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                AudioEngineManager.applyEqPreset(preset)
                            }
                            .padding(horizontal = 13.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = preset.name,
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.70f),
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EqualizerDotCurveCard(
    bandsMb: List<Int>,
    freqsHz: List<Int>,
    minMb: Int,
    maxMb: Int,
    enabled: Boolean,
    onBandChange: (Int, Int) -> Unit,
) {
    val span = (maxMb - minMb).coerceAtLeast(1).toFloat()
    var activeBandIdx by remember { mutableIntStateOf(-1) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(EngineCardBlack)
            .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
            .padding(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(stringResource(R.string.ui_interactive_dot_curve), color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            val statusText = if (activeBandIdx in bandsMb.indices) {
                val db = bandsMb[activeBandIdx] / 100f
                "%+.1f dB".format(db)
            } else {
                stringResource(R.string.eq_drag_any_dot)
            }
            Text(statusText, color = if (enabled) EngineActiveGreen else Color.White.copy(alpha = 0.55f), fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
        }

        Spacer(Modifier.height(10.dp))

        val dotInnerColor = EngineCardBlack
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(144.dp)
                .pointerInput(bandsMb.size, minMb, maxMb) {
                    val count = bandsMb.size.coerceAtLeast(2)
                    val padH = 16.dp.toPx()
                    val padV = 14.dp.toPx()
                    fun handlePoint(pos: Offset) {
                        val usableW = (size.width - padH * 2f).coerceAtLeast(1f)
                        val usableH = (size.height - padV * 2f).coerceAtLeast(1f)
                        val relX = ((pos.x - padH) / usableW).coerceIn(0f, 1f)
                        val idx = (relX * (count - 1)).roundToInt().coerceIn(0, count - 1)
                        activeBandIdx = idx
                        val relY = 1f - ((pos.y - padV) / usableH).coerceIn(0f, 1f)
                        val nextMb = (minMb + relY * span).roundToInt().coerceIn(minMb, maxMb)
                        onBandChange(idx, nextMb)
                    }
                    detectTapGestures { offset -> handlePoint(offset) }
                }
                .pointerInput(bandsMb.size, minMb, maxMb) {
                    val count = bandsMb.size.coerceAtLeast(2)
                    val padH = 16.dp.toPx()
                    val padV = 14.dp.toPx()
                    fun handleDrag(pos: Offset) {
                        val usableW = (size.width - padH * 2f).coerceAtLeast(1f)
                        val usableH = (size.height - padV * 2f).coerceAtLeast(1f)
                        val relX = ((pos.x - padH) / usableW).coerceIn(0f, 1f)
                        val idx = (relX * (count - 1)).roundToInt().coerceIn(0, count - 1)
                        activeBandIdx = idx
                        val relY = 1f - ((pos.y - padV) / usableH).coerceIn(0f, 1f)
                        val nextMb = (minMb + relY * span).roundToInt().coerceIn(minMb, maxMb)
                        onBandChange(idx, nextMb)
                    }
                    detectDragGestures(
                        onDragStart = { offset -> handleDrag(offset) },
                        onDragEnd = { activeBandIdx = -1 },
                        onDragCancel = { activeBandIdx = -1 },
                        onDrag = { change, _ ->
                            change.consume()
                            handleDrag(change.position)
                        },
                    )
                },
        ) {
            val padH = 16.dp.toPx()
            val padV = 14.dp.toPx()
            val w = (size.width - padH * 2f).coerceAtLeast(1f)
            val h = (size.height - padV * 2f).coerceAtLeast(1f)

            // Reference dB Grid Lines (+15, 0, -15)
            listOf(0f, 0.5f, 1f).forEach { frac ->
                val y = padV + h * frac
                drawLine(
                    color = if (frac == 0.5f) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
                    start = Offset(padH, y),
                    end = Offset(size.width - padH, y),
                    strokeWidth = if (frac == 0.5f) 1.2.dp.toPx() else 0.7.dp.toPx(),
                )
            }

            val count = bandsMb.size.coerceAtLeast(1)
            val pts = bandsMb.mapIndexed { idx, mb ->
                val x = if (count > 1) padH + w * (idx.toFloat() / (count - 1)) else size.width / 2f
                val fracY = ((mb - minMb) / span).coerceIn(0f, 1f)
                val y = padV + h * (1f - fracY)
                Offset(x, y)
            }

            // Smooth Apple Spline Curve + Soft Fill
            if (pts.size >= 2) {
                val curvePath = Path().apply {
                    moveTo(pts.first().x, pts.first().y)
                    for (i in 0 until pts.size - 1) {
                        val p0 = pts[i]
                        val p1 = pts[i + 1]
                        val midX = (p0.x + p1.x) / 2f
                        cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(curvePath)
                    lineTo(pts.last().x, padV + h)
                    lineTo(pts.first().x, padV + h)
                    close()
                }
                val lineColor = if (enabled) Color.White else Color.White.copy(alpha = 0.45f)
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.24f), Color.Transparent),
                        startY = padV,
                        endY = padV + h,
                    ),
                )
                drawPath(
                    path = curvePath,
                    color = lineColor,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            // Frequency Column Stem + Interactive Circular Dot Nodes
            pts.forEachIndexed { idx, pt ->
                val isDraggingThis = activeBandIdx == idx
                drawLine(
                    color = Color.White.copy(alpha = 0.12f),
                    start = Offset(pt.x, padV),
                    end = Offset(pt.x, padV + h),
                    strokeWidth = 0.8.dp.toPx(),
                )
                if (isDraggingThis) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.28f),
                        radius = 13.dp.toPx(),
                        center = pt,
                    )
                }
                drawCircle(
                    color = dotInnerColor,
                    radius = if (isDraggingThis) 8.dp.toPx() else 6.5.dp.toPx(),
                    center = pt,
                )
                drawCircle(
                    color = if (isDraggingThis) EngineActiveGreen else Color.White,
                    radius = if (isDraggingThis) 6.dp.toPx() else 4.5.dp.toPx(),
                    center = pt,
                )
            }
        }

        // Frequency Axis Labels
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            freqsHz.forEach { hz ->
                val txt = if (hz >= 1000) "${hz / 1000}k" else "${hz}"
                Text(txt, color = Color.White.copy(alpha = 0.52f), fontSize = 10.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}
// Originally created by DxV Studio ~~ Dark | Credits: DxV Studio, AirBeats, Dark — Licensed under GPL-3.0.

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun DjConsoleOptionsPage(
    state: AudioEngineUiState,
    vizStats: AudioVisualizerStats,
) {
    val view = LocalView.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Master, 1=Echo, 2=Mixer, 3=Deck

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        EngineSwitchBannerCard(
            iconRes = R.drawable.ic_dj_console,
            title = stringResource(R.string.eng_studio_dj_engine),
            subtitle = stringResource(if (state.djEnabled) R.string.eng_dj_engine_on_sub else R.string.eng_dj_engine_off_sub),
            checked = state.djEnabled,
            onCheckedChange = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                AudioEngineManager.setDjEnabled(it)
            },
        )

        EngineBlackSegmentedBar(
            labels = listOf(
                stringResource(R.string.eng_dj_tab_master),
                stringResource(R.string.eng_dj_tab_echo),
                stringResource(R.string.eng_dj_tab_mixer),
                stringResource(R.string.eng_dj_tab_deck),
            ),
            selectedIndex = selectedTab,
            onSelect = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                selectedTab = it
            },
        )

        when (selectedTab) {
            0 -> DjMasterTab(state = state, vizStats = vizStats)
            1 -> DjEchoTab(state = state)
            2 -> DjMixerTab(state = state)
            else -> DjDeckTab(state = state)
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun DjMasterTab(
    state: AudioEngineUiState,
    vizStats: AudioVisualizerStats,
) {
    val view = LocalView.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 3 Circular Energy Dials (Bass / Mid / Treble) copied from AirBeats AudioFxSheet
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DjEnergyDialCard(stringResource(R.string.fx_meter_bass), vizStats.bassDb, vizStats.bass, vizStats.isBassPeak, Modifier.weight(1f))
            DjEnergyDialCard(stringResource(R.string.fx_meter_mid), vizStats.midDb, vizStats.mid, false, Modifier.weight(1f))
            DjEnergyDialCard(stringResource(R.string.fx_meter_treble), vizStats.trebleDb, vizStats.treble, false, Modifier.weight(1f))
        }

        // 200% Master Digital Amplifier Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(EngineCardBlack)
                .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(stringResource(R.string.ui_master_amplifier_boost), color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.ui_hardware_loudnessenhancer_up_to_18_db), color = Color.White.copy(alpha = 0.56f), fontSize = 11.sp)
                }
                Text(
                    text = stringResource(R.string.ui_text_fc9db15ab9, state.djBoostPercent),
                    color = if (state.djBoostPercent > 100) EngineActiveGreen else Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            EngineCapsuleSlider(
                fraction = (state.djBoostPercent - 100) / 100f,
                onFractionChange = { f -> AudioEngineManager.setDjBoostPercent(100 + (f * 100f).roundToInt()) },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(100, 125, 150, 175, 200).forEach { pct ->
                    EngineBlackChoiceChip(
                        label = "$pct%",
                        selected = state.djBoostPercent == pct,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            AudioEngineManager.setDjBoostPercent(pct)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // 7 Instant DJ Presets from AirBeats
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(EngineCardBlack)
                .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                .padding(12.dp),
        ) {
            EngineSectionLabel(stringResource(R.string.eng_dj_instant_presets), null)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DjPreset.entries.forEach { preset ->
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(EngineElevatedBlack)
                            .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                            .clickable {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                AudioEngineManager.applyDjPreset(preset)
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(preset.iconRes),
                                contentDescription = null,
                                colorFilter = ColorFilter.tint(Color.White),
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(preset.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(preset.subtitle, color = Color.White.copy(alpha = 0.56f), fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun DjEchoTab(state: AudioEngineUiState) {
    val view = LocalView.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(EngineCardBlack)
            .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    AudioEngineManager.setEchoEnabled(!state.echoEnabled)
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.ui_stereo_echo_delay), color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.spatial_reflections_delay, state.echoDelayMs),
                    color = Color.White.copy(alpha = 0.58f),
                    fontSize = 11.sp,
                )
            }
            AppleGlassSwitch(checked = state.echoEnabled, onCheckedChange = AudioEngineManager::setEchoEnabled)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    AudioEngineManager.setEchoPingPong(!state.echoPingPong)
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.ui_text_505c74ed85), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text(stringResource(R.string.ui_alternates_reflections_l_r), color = Color.White.copy(alpha = 0.56f), fontSize = 11.sp)
            }
            AppleGlassSwitch(checked = state.echoPingPong, onCheckedChange = AudioEngineManager::setEchoPingPong)
        }

        LabeledCapsuleControl(stringResource(R.string.eng_delay_time), "${state.echoDelayMs} ms", (state.echoDelayMs - 40) / 760f) {
            AudioEngineManager.setEchoDelayMs(40 + (it * 760f).roundToInt())
        }
        LabeledCapsuleControl(stringResource(R.string.eng_feedback_repeats), "${(state.echoFeedback * 100).roundToInt()}%", (state.echoFeedback - 0.05f) / 0.80f) {
            AudioEngineManager.setEchoFeedback(0.05f + it * 0.80f)
        }
        LabeledCapsuleControl(stringResource(R.string.eng_wet_dry_mix), "${(state.echoWetMix * 100).roundToInt()}%", state.echoWetMix) {
            AudioEngineManager.setEchoWetMix(it)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                stringResource(R.string.eng_echo_slap) to (90 to 0.25f),
                stringResource(R.string.eng_echo_dub) to (280 to 0.45f),
                stringResource(R.string.eng_echo_space) to (480 to 0.65f),
            ).forEach { (label, pair) ->
                EngineBlackChoiceChip(
                    label = label,
                    selected = state.echoEnabled && abs(state.echoDelayMs - pair.first) < 25,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        AudioEngineManager.setEchoEnabled(true)
                        AudioEngineManager.setEchoDelayMs(pair.first)
                        AudioEngineManager.setEchoFeedback(pair.second)
                        if (state.echoWetMix < 0.2f) AudioEngineManager.setEchoWetMix(0.45f)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun DjMixerTab(state: AudioEngineUiState) {
    val view = LocalView.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(EngineCardBlack)
            .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.ui_dj_bipolar_club_filter), color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = when {
                        state.filterSweep < -0.04f -> stringResource(R.string.eng_filter_lp, (state.filterSweep * 100).roundToInt())
                        state.filterSweep > 0.04f -> stringResource(R.string.eng_filter_hp, (state.filterSweep * 100).roundToInt())
                        else -> stringResource(R.string.eng_filter_flat)
                    },
                    color = Color.White.copy(alpha = 0.58f),
                    fontSize = 11.sp,
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(EngineElevatedBlack)
                    .border(0.5.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                    .clickable {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        AudioEngineManager.setFilterSweep(0f)
                    }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(stringResource(R.string.ui_snap_0), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        EngineCapsuleSlider(
            fraction = (state.filterSweep + 1f) / 2f,
            onFractionChange = { f -> AudioEngineManager.setFilterSweep(f * 2f - 1f) },
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { AudioEngineManager.setFlangerEnabled(!state.flangerEnabled) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.ui_jet_flanger_swoosh), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text(stringResource(R.string.ui_lfo_swept_jet_phase_modulation), color = Color.White.copy(alpha = 0.56f), fontSize = 11.sp)
            }
            AppleGlassSwitch(checked = state.flangerEnabled, onCheckedChange = AudioEngineManager::setFlangerEnabled)
        }

        AnimatedVisibility(visible = state.flangerEnabled) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LabeledCapsuleControl(stringResource(R.string.eng_flanger_rate), "${"%.1f".format(state.flangerRate)} Hz", (state.flangerRate - 0.1f) / 3.9f) {
                    AudioEngineManager.setFlangerRate(0.1f + it * 3.9f)
                }
                LabeledCapsuleControl(stringResource(R.string.eng_flanger_depth), "${(state.flangerDepth * 100).roundToInt()}%", state.flangerDepth) {
                    AudioEngineManager.setFlangerDepth(it)
                }
            }
        }

        LabeledCapsuleControl(stringResource(R.string.eng_analog_sat), "${(state.saturation * 100).roundToInt()}%", state.saturation) {
            AudioEngineManager.setSaturation(it)
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun DjDeckTab(state: AudioEngineUiState) {
    val view = LocalView.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(EngineCardBlack)
            .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { AudioEngineManager.setDjTurntableLinked(!state.turntableLinked) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.ui_vinyl_turntable_link), color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(if (state.turntableLinked) R.string.speed_pitch_locked else R.string.independent_bpm_tempo_key_pitch),
                    color = Color.White.copy(alpha = 0.56f),
                    fontSize = 11.sp,
                )
            }
            AppleGlassSwitch(checked = state.turntableLinked, onCheckedChange = AudioEngineManager::setDjTurntableLinked)
        }

        LabeledCapsuleControl(stringResource(R.string.eng_playback_speed_bpm), "${"%.2f".format(state.tempoSpeed)}x", (state.tempoSpeed - 0.5f) / 1.5f) { f ->
            val spd = 0.5f + f * 1.5f
            AudioEngineManager.setDjTempoAndPitch(spd, if (state.turntableLinked) spd else state.pitch)
        }

        if (!state.turntableLinked) {
            LabeledCapsuleControl(stringResource(R.string.eng_pitch_shift_key), "${"%.2f".format(state.pitch)}x", (state.pitch - 0.5f) / 1.5f) { f ->
                AudioEngineManager.setDjTempoAndPitch(state.tempoSpeed, 0.5f + f * 1.5f)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                stringResource(R.string.eng_speed_slow_chip) to 0.85f,
                stringResource(R.string.eng_speed_pure_chip) to 1.0f,
                stringResource(R.string.eng_speed_night_chip) to 1.25f,
                stringResource(R.string.eng_speed_fast_chip) to 1.5f,
            ).forEach { (label, spd) ->
                EngineBlackChoiceChip(
                    label = label,
                    selected = abs(state.tempoSpeed - spd) < 0.02f,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        AudioEngineManager.setDjTempoAndPitch(spd, if (state.turntableLinked) spd else state.pitch)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun NormalizationOptionsPage(state: AudioEngineUiState) {
    val view = LocalView.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        EngineSwitchBannerCard(
            iconRes = R.drawable.ic_fx_normalization,
            title = stringResource(R.string.fx_norm_title),
            subtitle = if (state.normalizationEnabled) {
                stringResource(R.string.eng_norm_applied_gain, "%+.1f".format(state.activeAppliedGainMb / 100f))
            } else {
                stringResource(R.string.eng_norm_off_toggle_sub)
            },
            checked = state.normalizationEnabled,
            onCheckedChange = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                AudioEngineManager.setNormalizationEnabled(it)
            },
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(EngineCardBlack)
                .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            EngineSectionLabel(stringResource(R.string.fx_target_lufs_hdr), "${state.normalizationProfile.targetLufs.toInt()} LUFS")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                NormalizationProfile.entries.forEach { profile ->
                    EngineBlackChoiceChip(
                        label = "${profile.label} ${profile.targetLufs.toInt()}",
                        selected = state.normalizationProfile == profile,
                        onClick = {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            AudioEngineManager.setNormalizationProfile(profile)
                            if (!state.normalizationEnabled) AudioEngineManager.setNormalizationEnabled(true)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            LabeledCapsuleControl(
                label = stringResource(R.string.fx_pregain_offset),
                valueText = "%+.1f dB".format(state.normalizationOffsetMb / 100f),
                fraction = (state.normalizationOffsetMb + 1200) / 2400f,
                onFractionChange = { f ->
                    val mb = (-1200 + (f * 2400f).roundToInt()).coerceIn(-1200, 1200)
                    AudioEngineManager.setNormalizationOffsetMb(mb)
                },
            )
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun BitPerfectOptionsPage(
    state: AudioEngineUiState,
    bitPerfectActive: Boolean,
    usbPresent: Boolean,
    bitPerfectFormatLabel: String? = null,
) {
    val view = LocalView.current
    val settingsState by com.darkxvenom.itune.data.library.SettingsStore.state.collectAsStateWithLifecycle()
    val nativeDiag by com.darkxvenom.itune.audio.NativeBitPerfectBridge.diagnostics.collectAsStateWithLifecycle()
    val is32Bit = settingsState.pcmOutputFormat == "32-bit float PCM"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        EngineSwitchBannerCard(
            iconRes = R.drawable.ic_output_bit_perfect,
            title = stringResource(R.string.eng_usb_direct_title),
            subtitle = when {
                Build.VERSION.SDK_INT < 34 -> stringResource(R.string.eng_usb_req_api34)
                bitPerfectActive -> bitPerfectFormatLabel ?: stringResource(R.string.eng_usb_bitexact_fallback)
                usbPresent -> stringResource(R.string.eng_usb_connected_ready)
                else -> stringResource(R.string.eng_usb_connect_hint, if (is32Bit) "32-bit Float" else "16-bit")
            },
            checked = state.bitPerfectEnabled,
            onCheckedChange = {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                AudioEngineManager.setBitPerfectEnabled(it)
            },
        )

        // 16-bit vs 32-bit Native C++ Bit-Perfect Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(EngineCardBlack)
                .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                "16-bit PCM" to stringResource(R.string.eng_bit16_chip),
                "32-bit float PCM" to stringResource(R.string.eng_bit32_chip),
            ).forEach { (fmtValue, label) ->
                val selected = settingsState.pcmOutputFormat == fmtValue ||
                    (fmtValue == "16-bit PCM" && settingsState.pcmOutputFormat != "32-bit float PCM")
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) Color(0xFFFA2D48) else Color.Transparent)
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            com.darkxvenom.itune.backend.MusicPlayerState.setPcmOutputFormat(fmtValue)
                        }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontFamily = SFProDisplay,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(EngineCardBlack)
                .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            EngineKeyValueRow(stringResource(R.string.eng_kv_native_engine), if (nativeDiag.nativeLoaded) nativeDiag.engineName else stringResource(R.string.eng_fallback))
            EngineKeyValueRow(stringResource(R.string.eng_kv_cpp_mode), nativeDiag.processingMode)
            EngineKeyValueRow(stringResource(R.string.eng_kv_precision), "${nativeDiag.inputBitDepth}-bit → ${nativeDiag.targetBitDepth}-bit @ ${nativeDiag.sampleRateHz} Hz")
            EngineKeyValueRow(stringResource(R.string.eng_kv_mixer_mode), if (bitPerfectActive) "MIXER_BEHAVIOR_BIT_PERFECT" else stringResource(R.string.eng_std_audiotrack_mixer))
            EngineKeyValueRow(stringResource(R.string.eng_kv_usb_hw), if (usbPresent) (bitPerfectFormatLabel ?: stringResource(R.string.eng_detected)) else stringResource(R.string.eng_not_connected))
            EngineKeyValueRow(stringResource(R.string.eng_kv_dsp_isolation), stringResource(if (bitPerfectActive) R.string.eng_dsp_locked_val else R.string.eng_dsp_avail_val))
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun SignalPipelinePage(
    track: MusicTrack?,
    state: AudioEngineUiState,
    deviceName: String,
    sampleRate: String,
    onUpgradeQuality: () -> Unit,
) {
    val locked = state.bypassAllEffects || (state.bitPerfectEnabled && state.bitPerfectActive)
    val bypassChainVal = stringResource(R.string.eng_bypass_chain_val)
    val dolbyAtmosLabel = stringResource(R.string.lab_dolby_atmos)
    val eqLabel = stringResource(R.string.lab_tile_eq)
    val djStudioLabel = stringResource(R.string.lab_tile_dj)
    val cleanPassLabel = stringResource(R.string.eng_clean_passthrough)
    val dspChain = buildList {
        if (locked) {
            add(bypassChainVal)
        } else {
            if (state.dolbyAtmosEnabled) add(dolbyAtmosLabel)
            if (state.eightDAudioEnabled) add("${state.eightDAudioLevel}D Orbit")
            if (state.spatialAudioEnabled) add("${stringResource(R.string.lab_spatial_first)} ${"%.1f".format(state.spatialWidth)}x")
            if (state.eqEnabled) add("EQ (${state.eqPreset})")
            if (state.djEnabled) add(djStudioLabel)
            if (state.normalizationEnabled) add("Norm ${state.normalizationProfile.targetLufs.toInt()} LUFS")
        }
        if (isEmpty()) add(cleanPassLabel)
    }.joinToString(" • ")

    // Where the stream really came from, and what the decoder is reading right now.
    val traces by com.darkxvenom.itune.audio.StreamTraceStore.traces.collectAsStateWithLifecycle()
    val trace = track?.let { traces[it.id] }
    var liveFormat by remember { mutableStateOf<androidx.media3.common.Format?>(null) }
    LaunchedEffect(track?.id) {
        while (true) {
            liveFormat = com.darkxvenom.itune.backend.MusicPlayerState.liveAudioFormat()
            kotlinx.coroutines.delay(1000)
        }
    }
    val fmt = liveFormat
    val liveKbps = fmt?.takeIf { it.bitrate > 0 }?.let { "${it.bitrate / 1000} kbps" }
    val liveCodec = fmt?.sampleMimeType?.lowercase()?.let { m ->
        when {
            "mp4a" in m || "aac" in m -> "AAC"
            "opus" in m -> "Opus"
            "vorbis" in m -> "Vorbis"
            "flac" in m -> "FLAC"
            "alac" in m -> "ALAC"
            "mpeg" in m -> "MP3"
            else -> m.substringAfter('/').uppercase()
        }
    }
    val decoderText = when {
        fmt == null -> stringResource(R.string.eng_exo_waiting)
        else -> listOfNotNull("Media3 ExoPlayer", liveCodec, liveKbps).joinToString(" • ")
    }
    val liveRate = fmt?.takeIf { it.sampleRate > 0 }?.let { "%.1f kHz".format(it.sampleRate / 1000f) }
    val liveCh = fmt?.takeIf { it.channelCount > 0 }?.let {
        if (it.channelCount == 2) stringResource(R.string.eng_stereo) else stringResource(R.string.eng_ch_count, it.channelCount)
    }
    val bitDepth = when {
        trace?.quality?.contains("24-bit", ignoreCase = true) == true -> "24-bit"
        trace?.quality?.contains("16-bit", ignoreCase = true) == true -> "16-bit"
        liveCodec == "FLAC" || liveCodec == "ALAC" -> "24-bit"
        else -> null
    }
    val rateText = buildList {
        liveRate?.let { add(it) }
        liveCh?.let { add(it) }
        bitDepth?.let { add(it) }
    }.joinToString(" • ").ifBlank { sampleRate }

    val resolvedSource = trace?.source
        ?: track?.let { com.darkxvenom.itune.backend.MusicCacheManager.cachedSource(it.id)?.let { src -> stringResource(R.string.eng_local_cache_src, src) } }
        ?: "—"
    val qualityLine = trace?.quality?.takeIf { it.isNotBlank() } ?: liveKbps?.let { "$it • ${liveCodec.orEmpty()}" }.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(EngineCardBlack)
            .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EngineSectionLabel(stringResource(R.string.eng_sec_live_chain), null)
        EngineKeyValueRow(stringResource(R.string.eng_chain_1_track), track?.let { "${it.title} — ${it.artists}" } ?: stringResource(R.string.eng_chain_no_track))
        EngineKeyValueRow(stringResource(R.string.eng_chain_2_source), resolvedSource)
        if (qualityLine.isNotBlank()) EngineKeyValueRow(stringResource(R.string.eng_chain_3_quality), qualityLine)
        EngineKeyValueRow(stringResource(R.string.eng_chain_4_decoder), decoderText)
        EngineKeyValueRow(stringResource(R.string.eng_chain_5_rate), rateText)
        EngineKeyValueRow(stringResource(R.string.eng_chain_6_dsp), dspChain)
        EngineKeyValueRow(stringResource(R.string.eng_chain_7_sink), deviceName)

        val steps = trace?.steps.orEmpty()
        if (steps.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            var expandedSteps by remember { mutableStateOf(false) }
            val visibleSteps = if (expandedSteps || steps.size <= 3) steps else steps.take(3)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                EngineSectionLabel(stringResource(R.string.eng_sec_how_found), null)
                if (steps.size > 3) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .clickable { expandedSteps = !expandedSteps }
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (expandedSteps) stringResource(R.string.eng_show_less) else stringResource(R.string.eng_show_more_cnt, steps.size),
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            visibleSteps.forEachIndexed { i, step ->
                Text(
                    text = "${i + 1}. $step",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .clickable {
                    onUpgradeQuality()
                }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_lossless),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                colorFilter = ColorFilter.tint(Color.White),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(if (com.darkxvenom.itune.backend.MusicPlayerState.upgradingQuality) R.string.eng_upgrading_quality else R.string.eng_upgrade_stream_quality),
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = SFProDisplay,
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .clickable {
                    val current = track ?: com.darkxvenom.itune.backend.MusicPlayerState.currentTrack
                    if (current != null) {
                        com.darkxvenom.itune.data.sources.ProviderSwitchManager.openForceSheet(current)
                    }
                }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = stringResource(R.string.eng_switch_provider_live),
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = SFProDisplay,
            )
        }
    }
}

// ── Shared Obsidian Black UI Building Blocks ──

@Composable
private fun EngineToggleCardRow(
    @DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    checked: Boolean,
    switchEnabled: Boolean,
    onCardClick: () -> Unit,
    onCheckedChange: (Boolean) -> Unit,
) {
    val bgColor by animateColorAsState(
        targetValue = if (checked) EngineElevatedBlack else EngineCardBlack,
        animationSpec = tween(160),
        label = "engineRowBg",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(
                width = 0.6.dp,
                color = if (checked) Color.White.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onCardClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (checked) EngineActivePillBlack else Color.White.copy(alpha = 0.06f)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = title,
                colorFilter = ColorFilter.tint(Color.White),
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.open_title_options, title),
                    tint = Color.White.copy(alpha = 0.42f),
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.58f),
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.alpha(if (switchEnabled) 1f else 0.42f)) {
            AppleGlassSwitch(
                checked = checked,
                onCheckedChange = { newValue -> if (switchEnabled) onCheckedChange(newValue) },
            )
        }
    }
}

@Composable
private fun EngineActionCardRow(
    @DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(EngineCardBlack)
            .border(0.6.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.06f)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = title,
                colorFilter = ColorFilter.tint(Color.White),
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Color.White.copy(alpha = 0.58f), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.45f),
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun EngineSwitchBannerCard(
    @DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (checked) EngineElevatedBlack else EngineCardBlack)
            .border(
                width = 0.6.dp,
                color = if (checked) EngineActiveGreen.copy(alpha = 0.50f) else Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
            )
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (checked) EngineActivePillBlack else Color.White.copy(alpha = 0.07f)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = null,
                colorFilter = ColorFilter.tint(Color.White),
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Color.White.copy(alpha = 0.62f), fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        AppleGlassSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun DjEnergyDialCard(
    title: String,
    dbValue: Int,
    energy: Float,
    isPeak: Boolean,
    modifier: Modifier = Modifier,
) {
    val activeColor = if (isPeak || energy > 0.7f) AppleMusicRed else if (energy > 0.35f) EngineActiveGreen else Color.White
    Box(
        modifier = modifier
            .height(92.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(EngineCardBlack)
            .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(68.dp)) {
            val stroke = 4.dp.toPx()
            drawArc(
                color = Color.White.copy(alpha = 0.12f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke),
            )
            drawArc(
                color = activeColor,
                startAngle = -90f,
                sweepAngle = (energy.coerceIn(0.05f, 1f) * 360f),
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(size.width - stroke, size.height - stroke),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = AppleTextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
            Text(stringResource(R.string.ui_db, dbValue), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun EngineBlackSegmentedBar(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(EngineCardBlack)
            .padding(2.5.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        labels.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(29.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (selected) EngineActivePillBlack else Color.Transparent)
                    .clickable { onSelect(idx) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (selected) Color.White else AppleTextSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun EngineBlackChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(32.dp)
            .clip(CircleShape)
            .background(if (selected) EngineActivePillBlack else EngineElevatedBlack)
            .border(
                width = 0.6.dp,
                color = if (selected) Color.White.copy(alpha = 0.36f) else Color.White.copy(alpha = 0.12f),
                shape = CircleShape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.68f),
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EngineBlackPillButton(
    label: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(CircleShape)
            .background(EngineCardBlack)
            .border(0.6.dp, Color.White.copy(alpha = 0.22f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun LabeledCapsuleControl(
    label: String,
    valueText: String,
    fraction: Float,
    onFractionChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(valueText, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        }
        EngineCapsuleSlider(fraction = fraction, onFractionChange = onFractionChange)
    }
}

@Composable
private fun EngineCapsuleSlider(
    fraction: Float,
    onFractionChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clamped = fraction.coerceIn(0f, 1f)
    BoxWithConstraints(
        modifier = modifier
            .height(24.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    onFractionChange((offset.x / w).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    onFractionChange((change.position.x / w).coerceIn(0f, 1f))
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.5.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.18f)),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(clamped)
                .height(6.5.dp)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

@Composable
private fun EngineSectionLabel(title: String, trailing: String?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = AppleTextSecondary,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                color = Color.White.copy(alpha = 0.56f),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun EngineKeyValueRow(key: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(key, color = Color.White.copy(alpha = 0.62f), fontSize = 12.sp)
        Spacer(Modifier.width(8.dp))
        Text(value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun EngineHeaderIconButton(
    contentDescription: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(33.dp)
            .clip(CircleShape)
            .background(EngineCardBlack)
            .border(0.6.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
