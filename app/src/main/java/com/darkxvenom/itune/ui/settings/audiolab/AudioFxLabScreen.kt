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

package com.darkxvenom.itune.ui.settings.audiolab

import android.content.Context
import android.media.AudioManager
import android.media.MediaCodecList
import android.os.Build
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import com.darkxvenom.itune.R
import com.darkxvenom.itune.audio.AudioEngineManager
import com.darkxvenom.itune.audio.AudioEngineUiState
import com.darkxvenom.itune.audio.AudioOutputUiState
import com.darkxvenom.itune.audio.AudioVisualizerStats
import com.darkxvenom.itune.audio.FxPreset
import com.darkxvenom.itune.audio.LowPassFilterController
import com.darkxvenom.itune.audio.NormalizationProfile
import com.darkxvenom.itune.audio.ReverbPresets
import com.darkxvenom.itune.audio.SpatialMode
import com.darkxvenom.itune.audio.mixer.MixerState
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.ui.player.AudioEngineSubpageContent
import com.darkxvenom.itune.ui.player.EnginePopupPage
import com.darkxvenom.itune.ui.settings.audiolab.mixer.MixerCard
import com.darkxvenom.itune.ui.settings.audiolab.stage.StageCard
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

private fun pct(v: Float) = "${(v * 100).roundToInt()}%"

// ── Full Audio FX Studio Page (All Effects + Fanned Header Stack + FX Presets) ──

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun AudioFxLabScreen(
    engineState: AudioEngineUiState,
    vizStats: AudioVisualizerStats,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onOpenInner: (AudioLabRoute) -> Unit,
    onBack: () -> Unit,
    mixerState: MixerState = MixerState(),
) {
    ListenToAudio()
    val effects = remember(engineState, mixerState.enabled) { activeEffectsList(engineState, mixerState.enabled) }

    AudioLabPage(
        title = LabTitle(stringResource(R.string.lab_audio_first), stringResource(R.string.lab_fx_second), firstSize = 40.sp, secondSize = 78.sp, firstDim = true),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        onBack = onBack,
        art = { hidden -> FxCardStack(effects, hidden) },
    ) {
        FxPresetsSection(
            presets = engineState.fxPresets,
            pickedId = engineState.activeFxPresetId,
        )
        Spacer(Modifier.height(22.dp))
        StageCard(engineState.stage) { onOpenInner(AudioLabRoute.STAGE) }
        Spacer(Modifier.height(14.dp))
        MixerCard(mixerState) { onOpenInner(AudioLabRoute.MIXER) }
        Spacer(Modifier.height(14.dp))
        ReverbCard(engineState, onOpenStudio = { onOpenInner(AudioLabRoute.REVERB) })
        Spacer(Modifier.height(14.dp))
        EightDAudioCard(engineState, onOpenStudio = { onOpenInner(AudioLabRoute.EIGHT_D) })
        Spacer(Modifier.height(14.dp))
        LoudnessAndNormCard(engineState, onOpenStudio = { onOpenInner(AudioLabRoute.NORMALIZATION) })
        Spacer(Modifier.height(14.dp))
        SpatialCard(engineState, onOpenStudio = { onOpenInner(AudioLabRoute.SPATIAL) })
        Spacer(Modifier.height(14.dp))
        MonoCard(engineState)
        Spacer(Modifier.height(14.dp))
        AtmosCard(engineState, onOpenStudio = { onOpenInner(AudioLabRoute.DOLBY_ATMOS) })
        Spacer(Modifier.height(14.dp))
        SpeedAndPitchCard(engineState, onOpenStudio = { onOpenInner(AudioLabRoute.SPEED_PITCH) })
        Spacer(Modifier.height(14.dp))
        DjStudioSummaryCard(engineState, vizStats) { onOpenInner(AudioLabRoute.DJ_CONSOLE) }
        Spacer(Modifier.height(14.dp))
        LowPassCard(engineState, onOpenStudio = { onOpenInner(AudioLabRoute.LOW_PASS) })
        Spacer(Modifier.height(14.dp))
        VolumeCurveCard(engineState, onOpenStudio = { onOpenInner(AudioLabRoute.VOLUME_CURVE) })
    }
}

// ── Dedicated Inner Screens for 8D, Dolby Atmos, Spatial, Normalization, Low-Pass, Reverb, Speed, Volume & DJ Console ──

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun LowPassLabScreen(
    engineState: AudioEngineUiState,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onOpenAllFx: () -> Unit,
    onBack: () -> Unit,
) {
    ListenToAudio()
    val badge = when {
        engineState.lowPassFilterActive -> stringResource(R.string.lab_sweep_live)
        engineState.lowPassAlwaysOn -> stringResource(R.string.fx_warm_on)
        engineState.lowPassFilterEnabled -> stringResource(R.string.lab_hook_armed)
        else -> null
    }
    AudioLabPage(
        title = LabTitle(stringResource(R.string.lab_lowpass_first), stringResource(R.string.lab_filter_second), firstSize = 40.sp, secondSize = 48.sp, firstDim = true, secondBadge = badge),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        subtitle = stringResource(R.string.fx_cutoff_depth_sub, engineState.lowPassCutoffHz.roundToInt(), pct(engineState.lowPassDepth)),
        headerActions = {
            LabTextAction(stringResource(R.string.fx_all_fx), Icons.AutoMirrored.Rounded.ArrowForward, onClick = onOpenAllFx)
        },
        onBack = onBack,
    ) {
        LowPassCard(engineState, forceExpand = true)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun ReverbLabScreen(
    engineState: AudioEngineUiState,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onOpenAllFx: () -> Unit,
    onBack: () -> Unit,
) {
    ListenToAudio()
    val presetName = ReverbPresets.All.firstOrNull { it.id == engineState.reverb.presetId }?.name ?: stringResource(R.string.fx_custom)
    AudioLabPage(
        title = LabTitle(stringResource(R.string.lab_room_first), stringResource(R.string.lab_reverb_second), firstSize = 40.sp, secondSize = 52.sp, firstDim = true),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        subtitle = if (engineState.reverb.enabled) stringResource(R.string.fx_reverb_room_sub, presetName.uppercase(), pct(engineState.reverb.roomSize)) else stringResource(R.string.fx_freeverb_space),
        headerActions = {
            LabTextAction(stringResource(R.string.fx_all_fx), Icons.AutoMirrored.Rounded.ArrowForward, onClick = onOpenAllFx)
        },
        onBack = onBack,
    ) {
        ReverbCard(engineState)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun SpeedPitchLabScreen(
    engineState: AudioEngineUiState,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onOpenAllFx: () -> Unit,
    onBack: () -> Unit,
) {
    ListenToAudio()
    AudioLabPage(
        title = LabTitle(stringResource(R.string.lab_speed_amp_first), stringResource(R.string.lab_pitch_second), firstSize = 40.sp, secondSize = 52.sp, firstDim = true),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        subtitle = "${String.format("%.2fx", engineState.playbackSpeed)} · ${if (engineState.preservePitch) "${engineState.pitchSemitones.roundToInt()} ST" else stringResource(R.string.fx_vinyl_linked)}",
        headerActions = {
            LabTextAction(stringResource(R.string.fx_all_fx), Icons.AutoMirrored.Rounded.ArrowForward, onClick = onOpenAllFx)
        },
        onBack = onBack,
    ) {
        SpeedAndPitchCard(engineState)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun VolumeCurveLabScreen(
    engineState: AudioEngineUiState,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onOpenAllFx: () -> Unit,
    onBack: () -> Unit,
) {
    ListenToAudio()
    AudioLabPage(
        title = LabTitle(stringResource(R.string.lab_volume_first), stringResource(R.string.lab_curve_second), firstSize = 40.sp, secondSize = 52.sp, firstDim = true),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        subtitle = if (engineState.volumeCurve.enabled) {
            "X^${String.format("%.1f", engineState.volumeCurve.exponent)} · ${pct(engineState.volumeCurve.limit)}"
        } else {
            stringResource(R.string.lab_linear_gain_taper)
        },
        headerActions = {
            LabTextAction(stringResource(R.string.fx_all_fx), Icons.AutoMirrored.Rounded.ArrowForward, onClick = onOpenAllFx)
        },
        onBack = onBack,
    ) {
        VolumeCurveCard(engineState)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun DolbyAtmosLabScreen(
    engineState: AudioEngineUiState,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onOpenAllFx: () -> Unit,
    onBack: () -> Unit,
) {
    ListenToAudio()
    AudioLabPage(
        title = LabTitle(stringResource(R.string.lab_dolby_first), stringResource(R.string.lab_atmos_second), firstSize = 40.sp, secondSize = 56.sp, firstDim = true),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        subtitle = if (engineState.dolbyAtmosEnabled) {
            if (engineState.dolbyWidthWide) stringResource(R.string.fx_wide_concert) else stringResource(R.string.fx_studio_balanced)
        } else {
            stringResource(R.string.fx_spatializer_disabled)
        },
        headerActions = {
            LabTextAction(stringResource(R.string.fx_all_fx), Icons.AutoMirrored.Rounded.ArrowForward, onClick = onOpenAllFx)
        },
        onBack = onBack,
    ) {
        AtmosCard(engineState)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun EightDAudioLabScreen(
    engineState: AudioEngineUiState,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onOpenAllFx: () -> Unit,
    onBack: () -> Unit,
) {
    ListenToAudio()
    AudioLabPage(
        title = LabTitle(stringResource(R.string.lab_8d_first), stringResource(R.string.lab_audio_first), firstSize = 62.sp, secondSize = 46.sp),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        subtitle = if (engineState.eightDAudioEnabled) {
            stringResource(R.string.fx_8d_orbit_caps, engineState.eightDAudioLevel)
        } else {
            stringResource(R.string.fx_8d_hrtf_caps)
        },
        headerActions = {
            LabTextAction(stringResource(R.string.fx_all_fx), Icons.AutoMirrored.Rounded.ArrowForward, onClick = onOpenAllFx)
        },
        onBack = onBack,
    ) {
        EightDAudioCard(engineState)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun SpatialAudioLabScreen(
    engineState: AudioEngineUiState,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onOpenAllFx: () -> Unit,
    onBack: () -> Unit,
) {
    ListenToAudio()
    AudioLabPage(
        title = LabTitle(stringResource(R.string.lab_spatial_first), stringResource(R.string.lab_audio_first), firstSize = 46.sp, secondSize = 48.sp),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        subtitle = if (engineState.spatialAudioEnabled) {
            "${if (engineState.spatialMode == SpatialMode.CROSSFEED) stringResource(R.string.fx_crossfeed_caps) else stringResource(R.string.fx_speakers_caps)} · ${pct(engineState.spatialAmount)}"
        } else {
            stringResource(R.string.fx_mid_side_caps)
        },
        headerActions = {
            LabTextAction(stringResource(R.string.fx_all_fx), Icons.AutoMirrored.Rounded.ArrowForward, onClick = onOpenAllFx)
        },
        onBack = onBack,
    ) {
        SpatialCard(engineState)
        Spacer(Modifier.height(14.dp))
        MonoCard(engineState)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun NormalizationLabScreen(
    engineState: AudioEngineUiState,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onOpenAllFx: () -> Unit,
    onBack: () -> Unit,
) {
    ListenToAudio()
    AudioLabPage(
        title = LabTitle(stringResource(R.string.lab_audio_first), stringResource(R.string.lab_loudness_second), firstSize = 40.sp, secondSize = 48.sp, firstDim = true),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        subtitle = if (engineState.normalizationEnabled) {
            "${engineState.normalizationProfile.label.uppercase()} · ${engineState.normalizationProfile.targetLufs.toInt()} LUFS"
        } else {
            stringResource(R.string.fx_dynamics_sound_check)
        },
        headerActions = {
            LabTextAction(stringResource(R.string.fx_all_fx), Icons.AutoMirrored.Rounded.ArrowForward, onClick = onOpenAllFx)
        },
        onBack = onBack,
    ) {
        LoudnessAndNormCard(engineState)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun DjConsoleLabScreen(
    engineState: AudioEngineUiState,
    outputState: AudioOutputUiState,
    vizStats: AudioVisualizerStats,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onBack: () -> Unit,
) {
    ListenToAudio()
    AudioLabPage(
        title = LabTitle(stringResource(R.string.lab_dj_first), stringResource(R.string.lab_studio_second), firstSize = 56.sp, secondSize = 46.sp),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        subtitle = if (engineState.djEnabled) stringResource(R.string.fx_dj_live_sub, engineState.djBoostPercent) else stringResource(R.string.fx_dj_idle_sub),
        onBack = onBack,
    ) {
        AudioEngineSubpageContent(
            page = EnginePopupPage.DJ_CONSOLE,
            track = MusicPlayerState.currentTrack,
            state = engineState,
            outputState = outputState,
            vizStats = vizStats,
            onOpenSystemDolby = { false },
        )
    }
}

// ── Shared Effect Card Shell ──

@Composable
internal fun EffectCard(
    picture: @Composable () -> Unit,
    header: @Composable () -> Unit,
    expanded: Boolean,
    options: @Composable ColumnScope.() -> Unit,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
) {
    LabCard(padding = 14.dp) {
        LabStage(height = 132.dp) { picture() }
        Spacer(Modifier.height(10.dp))
        header()
        LabCollapsible(expanded) {
            Spacer(Modifier.height(10.dp))
            options()
        }
        footer?.invoke(this)
    }
}

@Composable
private fun EffectOpenStudioFooter(label: String, onClick: () -> Unit) {
    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(LabColors.Row)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontFamily = LocalAppFontFamily.current,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.5.sp,
            color = LabColors.Secondary,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = LabColors.Secondary,
            modifier = Modifier.size(15.dp),
        )
    }
}

// ── FX Presets Section ──

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun FxPresetsSection(
    presets: List<FxPreset>,
    pickedId: String?,
) {
    val fontFamily = LocalAppFontFamily.current
    var showCreate by remember { mutableStateOf(false) }
    var editingPreset by remember { mutableStateOf<FxPreset?>(null) }

    Row(Modifier.fillMaxWidth().height(34.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.fx_presets_hdr),
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            letterSpacing = (-0.02).em,
            color = Color.White,
            modifier = Modifier.weight(1f),
        )
        pickedId?.let { id ->
            presets.firstOrNull { it.id == id }?.let { preset ->
                LabTextAction(stringResource(R.string.player_style_edit_btn), Icons.Rounded.Edit) { editingPreset = preset }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    LabChips(
        chips = presets.map { LabChip(it.id, it.name) },
        selectedKey = pickedId,
        onSelect = { id ->
            if (id == pickedId) AudioEngineManager.releaseFxPreset()
            else AudioEngineManager.applyFxPreset(id)
        },
        onLongPress = { id -> editingPreset = presets.firstOrNull { it.id == id } },
        leading = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(LabColors.Chip)
                    .clickable(remember { MutableInteractionSource() }, null) { showCreate = true },
            ) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.fx_save_preset_cd), tint = Color.White, modifier = Modifier.size(19.dp))
            }
        },
    )

    if (showCreate) {
        PresetNameDialog(
            title = stringResource(R.string.fx_new_preset_title),
            subtitle = stringResource(R.string.fx_new_preset_sub),
            initialName = "",
            placeholder = stringResource(R.string.fx_new_preset_hint),
            takenNames = presets.map { it.name },
            onConfirm = { name ->
                AudioEngineManager.saveFxPreset(name)
                showCreate = false
            },
            onDismiss = { showCreate = false },
        )
    }

    editingPreset?.let { preset ->
        PresetNameDialog(
            title = stringResource(R.string.fx_edit_preset_title),
            subtitle = stringResource(R.string.fx_edit_preset_sub),
            initialName = preset.name,
            placeholder = stringResource(R.string.fx_preset_name_hint),
            takenNames = presets.map { it.name },
            onConfirm = { name ->
                AudioEngineManager.renameFxPreset(preset.id, name)
                editingPreset = null
            },
            onDelete = {
                AudioEngineManager.deleteFxPreset(preset.id)
                editingPreset = null
            },
            onDismiss = { editingPreset = null },
        )
    }
}

// ── 1. Reverb Card ──

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun ReverbCard(state: AudioEngineUiState, onOpenStudio: (() -> Unit)? = null) {
    val reverb = state.reverb
    EffectCard(
        picture = { ReverbPicture(reverb) },
        header = {
            LabToggleRow(
                title = stringResource(R.string.fx_reverb_title),
                subtitle = if (reverb.enabled) {
                    val presetName = ReverbPresets.All.firstOrNull { it.id == reverb.presetId }?.name ?: stringResource(R.string.fx_custom)
                    stringResource(R.string.fx_reverb_sub_fmt, presetName, pct(reverb.roomSize), pct(reverb.mix))
                } else null,
                checked = reverb.enabled,
                onCheckedChange = { on -> AudioEngineManager.updateReverb { it.copy(enabled = on) } },
            )
        },
        expanded = reverb.enabled,
        options = {
            val customChipLabel = stringResource(R.string.fx_custom)
            LabChips(
                chips = ReverbPresets.All.map { LabChip(it.id, it.name) } +
                    (if (reverb.presetId == null) listOf(LabChip("custom", customChipLabel)) else emptyList()),
                selectedKey = reverb.presetId ?: "custom",
                onSelect = { id ->
                    ReverbPresets.All.firstOrNull { it.id == id }?.let { p ->
                        AudioEngineManager.updateReverb { it.withPreset(p) }
                    }
                },
            )
            Spacer(Modifier.height(10.dp))
            LabPanel {
                LabSlider(stringResource(R.string.fx_slider_mix), pct(reverb.mix), reverb.mix, { v -> AudioEngineManager.updateReverb { it.copy(mix = v, presetId = null) } }, 0f..1f)
                LabSlider(stringResource(R.string.fx_slider_room_size), pct(reverb.roomSize), reverb.roomSize, { v -> AudioEngineManager.updateReverb { it.copy(roomSize = v, presetId = null) } }, 0f..1f)
                LabSlider(stringResource(R.string.fx_slider_damping), pct(reverb.damping), reverb.damping, { v -> AudioEngineManager.updateReverb { it.copy(damping = v, presetId = null) } }, 0f..1f)
                LabSlider(stringResource(R.string.fx_slider_wet), pct(reverb.wet), reverb.wet, { v -> AudioEngineManager.updateReverb { it.copy(wet = v, presetId = null) } }, 0f..1f)
                Text(
                    text = stringResource(R.string.fx_fine_tune_hdr),
                    fontFamily = LocalAppFontFamily.current,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 1.3.sp,
                    color = LabColors.Secondary,
                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                )
                LabSlider(stringResource(R.string.fx_slider_dry), pct(reverb.dry), reverb.dry, { v -> AudioEngineManager.updateReverb { it.copy(dry = v, presetId = null) } }, 0f..1f)
                LabSlider(stringResource(R.string.fx_slider_stereo_width), pct(reverb.width), reverb.width, { v -> AudioEngineManager.updateReverb { it.copy(width = v, presetId = null) } }, 0f..1f)
                LabSlider(stringResource(R.string.fx_slider_pre_delay), "${reverb.preDelayMs.roundToInt()} ms", reverb.preDelayMs, { v -> AudioEngineManager.updateReverb { it.copy(preDelayMs = v.roundToInt().toFloat(), presetId = null) } }, 0f..120f)
                LabSlider(
                    stringResource(R.string.fx_slider_low_cut),
                    "${reverb.lowCutHz.roundToInt()} Hz",
                    log10(reverb.lowCutHz.coerceAtLeast(20f)),
                    { v -> AudioEngineManager.updateReverb { it.copy(lowCutHz = 10f.pow(v).roundToInt().toFloat(), presetId = null) } },
                    log10(20f)..log10(1000f),
                )
            }
        },
        footer = onOpenStudio?.let { { EffectOpenStudioFooter(stringResource(R.string.fx_open_reverb_studio), it) } },
    )
}

// ── 2. 8D Audio Card ──

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun EightDAudioCard(state: AudioEngineUiState, onOpenStudio: (() -> Unit)? = null) {
    val fontFamily = LocalAppFontFamily.current
    val enabled = state.eightDAudioEnabled
    val speedHz = state.eightDSpeedHz
    val depth = state.eightDDepth
    val reverb = state.eightDReverbLevel
    val space = when {
        reverb < 0.4f -> stringResource(R.string.fx_small_room)
        reverb < 0.75f -> stringResource(R.string.fx_medium_hall)
        else -> stringResource(R.string.fx_large_arena)
    }

    val isChill = enabled && kotlin.math.abs(speedHz - 0.08f) < 0.01f && kotlin.math.abs(depth - 0.45f) < 0.03f
    val isBalanced = enabled && kotlin.math.abs(speedHz - 0.15f) < 0.01f && kotlin.math.abs(depth - 0.85f) < 0.03f
    val isExtreme = enabled && kotlin.math.abs(speedHz - 0.50f) < 0.01f && kotlin.math.abs(depth - 1.0f) < 0.03f

    LabCard {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.fx_8d_title), fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = LabColors.Primary)
                Spacer(Modifier.height(2.dp))
                Text(
                    stringResource(R.string.fx_8d_sub),
                    fontFamily = fontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = LabColors.Secondary,
                )
            }
            IconButton(
                onClick = { AudioEngineManager.updateEightD(enabled = false, speedHz = 0.15f, depth = 0.85f, reverbLevel = 0.4f) },
                modifier = Modifier.size(40.dp),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.fx_reset_8d_cd), tint = LabColors.Secondary, modifier = Modifier.size(20.dp))
            }
            com.darkxvenom.itune.ui.settings.AppleGlassSwitch(
                checked = enabled,
                onCheckedChange = { AudioEngineManager.setEightDAudioEnabled(it) },
            )
        }

        Spacer(Modifier.height(12.dp))
        LabStage(height = 148.dp) {
            OrbitIndicator(enabled = enabled, rotationSpeedHz = speedHz, depth = depth)
        }
        Spacer(Modifier.height(12.dp))
        LabChips(
            chips = listOf(
                LabChip("chill", stringResource(R.string.fx_chip_chill)),
                LabChip("balanced", stringResource(R.string.fx_chip_balanced)),
                LabChip("extreme", stringResource(R.string.fx_chip_extreme)),
            ),
            selectedKey = when {
                isChill -> "chill"
                isBalanced -> "balanced"
                isExtreme -> "extreme"
                else -> null
            },
            onSelect = { key ->
                when (key) {
                    "chill" -> AudioEngineManager.updateEightD(enabled = true, speedHz = 0.08f, depth = 0.45f, reverbLevel = 0.2f)
                    "balanced" -> AudioEngineManager.updateEightD(enabled = true, speedHz = 0.15f, depth = 0.85f, reverbLevel = 0.4f)
                    "extreme" -> AudioEngineManager.updateEightD(enabled = true, speedHz = 0.50f, depth = 1.0f, reverbLevel = 0.85f)
                }
            },
        )
        Spacer(Modifier.height(10.dp))
        LabPanel {
            LabSlider(
                label = stringResource(R.string.fx_rotation_speed),
                valueText = stringResource(R.string.fx_rotation_speed_val, String.format("%.2f", speedHz), (1f / speedHz).roundToInt()),
                value = speedHz,
                onValueChange = { AudioEngineManager.updateEightD(speedHz = it) },
                valueRange = 0.05f..0.50f,
                enabled = enabled,
            )
            LabSlider(
                label = stringResource(R.string.fx_spatial_depth),
                valueText = pct(depth),
                value = depth,
                onValueChange = { AudioEngineManager.updateEightD(depth = it) },
                valueRange = 0f..1f,
                enabled = enabled,
            )
            LabSlider(
                label = stringResource(R.string.lab_room_reverb),
                valueText = "${pct(reverb)} · $space",
                value = reverb,
                onValueChange = { AudioEngineManager.updateEightD(reverbLevel = it) },
                valueRange = 0f..1f,
                enabled = enabled,
            )
            onOpenStudio?.let { EffectOpenStudioFooter(stringResource(R.string.fx_open_8d_studio), it) }
        }
    }
}

// ── 3. Loudness & Normalization Card ──

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun LoudnessAndNormCard(state: AudioEngineUiState, onOpenStudio: (() -> Unit)? = null) {
    val loudness = state.loudness
    EffectCard(
        picture = { LoudnessPicture(loudness) },
        header = {
            LabToggleRow(
                title = stringResource(R.string.fx_loudness_dynamics),
                subtitle = if (loudness.enabled) stringResource(R.string.fx_loudness_sub_fmt, String.format("%.1f", loudness.boostDb), pct(loudness.compression)) else null,
                checked = loudness.enabled,
                onCheckedChange = { on -> AudioEngineManager.updateLoudness { it.copy(enabled = on) } },
            )
        },
        expanded = loudness.enabled,
        options = {
            LabChips(
                chips = listOf(
                    LabChip("gentle", stringResource(R.string.fx_chip_gentle)),
                    LabChip("punchy", stringResource(R.string.fx_chip_punchy)),
                    LabChip("night", stringResource(R.string.fx_chip_night)),
                    LabChip("max", stringResource(R.string.fx_chip_max)),
                ),
                selectedKey = when {
                    loudness.boostDb == 2f && loudness.compression == 0.15f -> "gentle"
                    loudness.boostDb == 4f && loudness.compression == 0.3f -> "punchy"
                    loudness.boostDb == 3f && loudness.compression == 0.85f -> "night"
                    loudness.boostDb == 9f && loudness.compression == 0.5f -> "max"
                    else -> null
                },
                onSelect = { key ->
                    val (boost, comp) = when (key) {
                        "gentle" -> 2f to 0.15f
                        "night" -> 3f to 0.85f
                        "max" -> 9f to 0.5f
                        else -> 4f to 0.3f
                    }
                    AudioEngineManager.updateLoudness { it.copy(boostDb = boost, compression = comp) }
                },
            )
            Spacer(Modifier.height(10.dp))
            LabPanel {
                LabSlider(stringResource(R.string.fx_slider_boost), "+${String.format("%.1f", loudness.boostDb)} dB", loudness.boostDb, { v -> AudioEngineManager.updateLoudness { it.copy(boostDb = (v * 2).roundToInt() / 2f) } }, 0f..12f)
                LabSlider(stringResource(R.string.fx_slider_compression), pct(loudness.compression), loudness.compression, { v -> AudioEngineManager.updateLoudness { it.copy(compression = (v * 100).roundToInt() / 100f) } }, 0f..1f)
                Text(
                    stringResource(R.string.fx_loudness_footnote),
                    fontFamily = LocalAppFontFamily.current,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = LabColors.Secondary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        },
        footer = {
            Spacer(Modifier.height(6.dp))
            LabToggleRow(
                title = stringResource(R.string.fx_norm_title),
                subtitle = if (state.normalizationEnabled) {
                    stringResource(
                        R.string.fx_norm_sub_fmt,
                        state.normalizationProfile.label,
                        state.normalizationProfile.targetLufs.toInt(),
                        "%+.1f".format(state.activeAppliedGainMb / 100f),
                    )
                } else null,
                checked = state.normalizationEnabled,
                onCheckedChange = AudioEngineManager::setNormalizationEnabled,
            )
            LabCollapsible(state.normalizationEnabled) {
                Spacer(Modifier.height(4.dp))
                LabPanel {
                    Text(
                        stringResource(R.string.fx_target_lufs_hdr),
                        fontFamily = LocalAppFontFamily.current,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        letterSpacing = 1.3.sp,
                        color = LabColors.Secondary,
                    )
                    LabChips(
                        chips = NormalizationProfile.entries.map { LabChip(it.name, "${it.label} ${it.targetLufs.toInt()}") },
                        selectedKey = state.normalizationProfile.name,
                        onSelect = { key ->
                            NormalizationProfile.entries.firstOrNull { it.name == key }?.let {
                                AudioEngineManager.setNormalizationProfile(it)
                            }
                        },
                    )
                    LabSlider(
                        label = stringResource(R.string.fx_pregain_offset),
                        valueText = "%+.1f dB".format(state.normalizationOffsetMb / 100f),
                        value = state.normalizationOffsetMb.toFloat(),
                        onValueChange = { AudioEngineManager.setNormalizationOffsetMb(it.roundToInt()) },
                        valueRange = -1200f..1200f,
                    )
                }
            }
            onOpenStudio?.let { EffectOpenStudioFooter(stringResource(R.string.fx_open_loudness_studio), it) }
        },
    )
}

// ── 4. Spatial Audio & Mono Card ──

private data class CrossfeedLevelSpec(val key: String, @param:StringRes val labelRes: Int, val cutoff: Float, val feed: Float)

private val CrossfeedLevels = listOf(
    CrossfeedLevelSpec("light", R.string.fx_cf_light, 700f, 4.5f),
    CrossfeedLevelSpec("natural", R.string.fx_cf_natural, 700f, 6.0f),
    CrossfeedLevelSpec("strong", R.string.fx_cf_strong, 650f, 9.5f),
)

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun SpatialCard(state: AudioEngineUiState, onOpenStudio: (() -> Unit)? = null) {
    EffectCard(
        picture = {
            SpatialPicture(
                enabled = state.spatialAudioEnabled,
                mode = state.spatialMode,
                feedDb = state.spatialFeedDb,
                speakerAngle = state.spatialSpeakerAngle,
                amount = state.spatialAmount,
            )
        },
        header = {
            LabToggleRow(
                title = stringResource(R.string.lab_spatial_audio),
                subtitle = if (state.spatialAudioEnabled) {
                    "${if (state.spatialMode == SpatialMode.CROSSFEED) stringResource(R.string.fx_crossfeed) else stringResource(R.string.fx_speakers)} · ${pct(state.spatialAmount)}"
                } else null,
                checked = state.spatialAudioEnabled,
                onCheckedChange = AudioEngineManager::setSpatialAudioEnabled,
            )
        },
        expanded = state.spatialAudioEnabled,
        options = {
            LabSegmented(
                options = listOf(stringResource(R.string.fx_crossfeed), stringResource(R.string.fx_speakers)),
                selectedIndex = if (state.spatialMode == SpatialMode.CROSSFEED) 0 else 1,
                onSelect = { i -> AudioEngineManager.updateSpatial(mode = if (i == 0) SpatialMode.CROSSFEED else SpatialMode.SPEAKERS) },
                height = 42.dp,
            )
            Spacer(Modifier.height(10.dp))
            if (state.spatialMode == SpatialMode.CROSSFEED) {
                LabChips(
                    chips = CrossfeedLevels.map { LabChip(it.key, stringResource(it.labelRes)) },
                    selectedKey = CrossfeedLevels.firstOrNull { it.cutoff == state.spatialCutoffHz && it.feed == state.spatialFeedDb }?.key,
                    onSelect = { key ->
                        CrossfeedLevels.firstOrNull { it.key == key }?.let { l ->
                            AudioEngineManager.updateSpatial(cutoffHz = l.cutoff, feedDb = l.feed)
                        }
                    },
                )
                Spacer(Modifier.height(10.dp))
                LabPanel {
                    LabSlider(stringResource(R.string.fx_head_shadow), "${state.spatialCutoffHz.roundToInt()} Hz", state.spatialCutoffHz, { v -> AudioEngineManager.updateSpatial(cutoffHz = (v / 10).roundToInt() * 10f) }, 300f..1500f)
                    LabSlider(stringResource(R.string.fx_crossfeed), "−${String.format("%.1f", state.spatialFeedDb)} dB", 16f - state.spatialFeedDb, { v -> AudioEngineManager.updateSpatial(feedDb = ((16f - v) * 2).roundToInt() / 2f) }, 1f..15f)
                    LabSlider(stringResource(R.string.fx_amount), pct(state.spatialAmount), state.spatialAmount, { v -> AudioEngineManager.updateSpatial(amount = v) }, 0f..1f)
                }
            } else {
                LabPanel {
                    LabSlider(stringResource(R.string.fx_speaker_angle), "±${state.spatialSpeakerAngle.roundToInt()}°", state.spatialSpeakerAngle, { v -> AudioEngineManager.updateSpatial(speakerAngle = v.roundToInt().toFloat()) }, 10f..90f)
                    LabSlider(stringResource(R.string.fx_amount), pct(state.spatialAmount), state.spatialAmount, { v -> AudioEngineManager.updateSpatial(amount = v) }, 0f..1f)
                    Text(
                        stringResource(R.string.fx_speakers_footnote),
                        fontFamily = LocalAppFontFamily.current,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = LabColors.Secondary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        },
        footer = onOpenStudio?.let { { EffectOpenStudioFooter(stringResource(R.string.fx_open_spatial_studio), it) } },
    )
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun MonoCard(state: AudioEngineUiState) {
    LabCard(padding = 10.dp) {
        LabToggleRow(
            title = stringResource(R.string.fx_mono_title),
            subtitle = if (state.monoEnabled) stringResource(R.string.fx_mono_sub) else null,
            checked = state.monoEnabled,
            onCheckedChange = AudioEngineManager::setMonoEnabled,
            leadingDot = true,
        )
    }
}

// ── 5. Dolby Atmos Card ──

private class AtmosSupportInfo(val decoder: String, val spatializer: String)

private fun inspectAtmosSupport(context: Context): AtmosSupportInfo {
    val hasDecoder = runCatching {
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
            !info.isEncoder && info.supportedTypes.any { it.contains("eac3", ignoreCase = true) }
        }
    }.getOrDefault(false)
    val spatializer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
        spatializerStatusLabel(context)
    } else {
        context.getString(R.string.fx_needs_android_12l)
    }
    return AtmosSupportInfo(
        decoder = context.getString(if (hasDecoder) R.string.fx_supported else R.string.fx_virtual_dsp),
        spatializer = spatializer,
    )
}

@RequiresApi(Build.VERSION_CODES.S_V2)
private fun spatializerStatusLabel(context: Context): String = runCatching {
    val manager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val s = manager.spatializer
    when {
        !s.isAvailable -> context.getString(R.string.fx_not_available)
        s.isEnabled -> context.getString(R.string.on)
        else -> context.getString(R.string.off)
    }
}.getOrDefault(context.getString(R.string.fx_unknown))

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun AtmosCard(state: AudioEngineUiState, onOpenStudio: (() -> Unit)? = null) {
    val context = LocalContext.current
    val localeTag = LocalConfiguration.current.locales.toLanguageTags()
    var support by remember { mutableStateOf<AtmosSupportInfo?>(null) }
    LaunchedEffect(localeTag) {
        support = withContext(Dispatchers.Default) { inspectAtmosSupport(context) }
    }

    EffectCard(
        picture = { AtmosPicture(enabled = state.dolbyAtmosEnabled, wideStage = state.dolbyWidthWide) },
        header = {
            LabToggleRow(
                title = stringResource(R.string.lab_dolby_atmos),
                subtitle = if (state.dolbyAtmosEnabled) {
                    stringResource(if (state.dolbyWidthWide) R.string.fx_dolby_wide_active else R.string.fx_dolby_bal_active)
                } else null,
                checked = state.dolbyAtmosEnabled,
                onCheckedChange = AudioEngineManager::setDolbyAtmosEnabled,
            )
        },
        expanded = state.dolbyAtmosEnabled,
        options = {
            LabChips(
                chips = listOf(
                    LabChip("balanced", stringResource(R.string.fx_chip_bal_225)),
                    LabChip("wide", stringResource(R.string.fx_chip_wide_275)),
                ),
                selectedKey = if (state.dolbyWidthWide) "wide" else "balanced",
                onSelect = { key -> AudioEngineManager.setDolbyWidthWide(key == "wide") },
            )
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(LabColors.Row)
                    .clickable {
                        if (!AudioEngineManager.openSystemDolbyOrAudioEffects(context)) {
                            Toast.makeText(context, context.getString(R.string.fx_panel_unavail), Toast.LENGTH_SHORT).show()
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.fx_open_sys_dolby), fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = Color.White)
            }
        },
        footer = {
            Text(
                stringResource(R.string.fx_dolby_footnote),
                fontFamily = LocalAppFontFamily.current,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = LabColors.Secondary,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            )
            support?.let { info ->
                Spacer(Modifier.height(6.dp))
                Row(Modifier.padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    SupportPill(stringResource(R.string.fx_decoder_hdr), info.decoder)
                    SupportPill(stringResource(R.string.fx_spatializer_hdr), info.spatializer)
                }
            }
            onOpenStudio?.let { EffectOpenStudioFooter(stringResource(R.string.fx_open_dolby_studio), it) }
        },
    )
}

@Composable
private fun SupportPill(label: String, value: String) {
    val fontFamily = LocalAppFontFamily.current
    Column {
        Text(label, fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, letterSpacing = 1.sp, color = LabColors.Faint)
        Text(value, fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = LabColors.Secondary)
    }
}

// ── 6. Speed & Pitch Card ──

private data class SpeedPresetSpec(
    val key: String,
    @param:StringRes val labelRes: Int?,
    val fixedLabel: String?,
    val speed: Float,
    val preservePitch: Boolean,
    val withReverb: Boolean = false,
)

private val SpeedPresets = listOf(
    SpeedPresetSpec("normal", R.string.fx_speed_normal, null, 1f, true),
    SpeedPresetSpec("slowed", R.string.fx_speed_slowed, null, 0.85f, false),
    SpeedPresetSpec("slowed_reverb", R.string.fx_speed_slowed_reverb, null, 0.85f, false, withReverb = true),
    SpeedPresetSpec("nightcore", R.string.fx_speed_nightcore, null, 1.25f, false),
    SpeedPresetSpec("0.75", null, "0.75×", 0.75f, true),
    SpeedPresetSpec("1.25", null, "1.25×", 1.25f, true),
    SpeedPresetSpec("1.5", null, "1.5×", 1.5f, true),
    SpeedPresetSpec("2", null, "2×", 2f, true),
)

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun SpeedAndPitchCard(state: AudioEngineUiState, onOpenStudio: (() -> Unit)? = null) {
    val fontFamily = LocalAppFontFamily.current
    val effectivePitch = if (state.preservePitch) 2f.pow(state.pitchSemitones / 12f) else state.playbackSpeed
    val isNormal = state.playbackSpeed == 1f && state.preservePitch && state.pitchSemitones == 0f

    EffectCard(
        picture = { SpeedPicture(speed = state.playbackSpeed, pitch = effectivePitch) },
        header = {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.lab_speed_pitch), fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Color.White)
                    Text(
                        stringResource(if (state.preservePitch) R.string.fx_pitch_indep else R.string.fx_pitch_speed_tape),
                        fontFamily = fontFamily,
                        fontSize = 12.sp,
                        color = LabColors.Secondary,
                    )
                }
                StepCircleButton("−") {
                    AudioEngineManager.updatePlaybackSpeedPitch(speed = ((state.playbackSpeed - 0.05f) * 100).roundToInt() / 100f)
                }
                Text(
                    text = String.format("%.2f×", state.playbackSpeed),
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp),
                )
                StepCircleButton("+") {
                    AudioEngineManager.updatePlaybackSpeedPitch(speed = ((state.playbackSpeed + 0.05f) * 100).roundToInt() / 100f)
                }
            }
        },
        expanded = true,
        options = {
            LabChips(
                chips = SpeedPresets.map { p ->
                    LabChip(p.key, p.labelRes?.let { stringResource(it) } ?: p.fixedLabel.orEmpty())
                },
                selectedKey = if (state.playbackSpeed == 0.85f && !state.preservePitch) {
                    if (state.reverb.enabled) "slowed_reverb" else "slowed"
                } else {
                    SpeedPresets.firstOrNull { p ->
                        !p.withReverb && p.speed == state.playbackSpeed && p.preservePitch == state.preservePitch &&
                            (!p.preservePitch || state.pitchSemitones == 0f)
                    }?.key
                },
                onSelect = { key ->
                    val p = SpeedPresets.first { it.key == key }
                    AudioEngineManager.updatePlaybackSpeedPitch(speed = p.speed, preservePitch = p.preservePitch, pitchSemitones = 0f)
                    if (p.withReverb) {
                        ReverbPresets.All.firstOrNull { it.id == "hall" }?.let { hall ->
                            AudioEngineManager.updateReverb { it.withPreset(hall).copy(enabled = true) }
                        }
                    } else if (key == "slowed" && state.reverb.enabled) {
                        AudioEngineManager.updateReverb { it.copy(enabled = false) }
                    }
                },
            )
            Spacer(Modifier.height(10.dp))
            LabPanel {
                LabSlider(
                    label = stringResource(R.string.fx_slider_speed),
                    valueText = String.format("%.2f×", state.playbackSpeed),
                    value = log10(state.playbackSpeed.coerceAtLeast(0.5f)),
                    onValueChange = { v -> AudioEngineManager.updatePlaybackSpeedPitch(speed = (10f.pow(v) * 100).roundToInt() / 100f) },
                    valueRange = log10(0.5f)..log10(2.0f),
                )
                LabToggleRow(
                    title = stringResource(R.string.fx_preserve_pitch),
                    checked = state.preservePitch,
                    onCheckedChange = { on -> AudioEngineManager.updatePlaybackSpeedPitch(preservePitch = on) },
                )
                LabCollapsible(state.preservePitch) {
                    LabSlider(
                        label = stringResource(R.string.fx_pitch_shift),
                        valueText = stringResource(
                            R.string.fx_st_fmt,
                            if (state.pitchSemitones > 0) "+" else "",
                            state.pitchSemitones.roundToInt(),
                        ),
                        value = state.pitchSemitones,
                        onValueChange = { v -> AudioEngineManager.updatePlaybackSpeedPitch(pitchSemitones = v.roundToInt().toFloat()) },
                        valueRange = -12f..12f,
                    )
                }
            }
            if (!isNormal) {
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    LabTextAction(stringResource(R.string.ui_reset), Icons.Rounded.Refresh) {
                        AudioEngineManager.updatePlaybackSpeedPitch(speed = 1f, preservePitch = true, pitchSemitones = 0f)
                    }
                }
            }
        },
        footer = onOpenStudio?.let { { EffectOpenStudioFooter(stringResource(R.string.fx_open_speed_studio), it) } },
    )
}

@Composable
private fun StepCircleButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(32.dp).clip(CircleShape).background(LabColors.Row).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
    }
}

// ── 7. DJ Studio Summary Card ──

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun DjStudioSummaryCard(
    state: AudioEngineUiState,
    vizStats: AudioVisualizerStats,
    onOpenDj: () -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    LabCard(padding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiniMeterPill(stringResource(R.string.fx_meter_bass), vizStats.bassDb, vizStats.bass, Modifier.weight(1f))
            MiniMeterPill(stringResource(R.string.fx_meter_mid), vizStats.midDb, vizStats.mid, Modifier.weight(1f))
            MiniMeterPill(stringResource(R.string.fx_meter_treble), vizStats.trebleDb, vizStats.treble, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        LabToggleRow(
            title = stringResource(R.string.fx_dj_console_title),
            subtitle = if (state.djEnabled) stringResource(R.string.fx_dj_console_on_sub, state.djBoostPercent) else stringResource(R.string.fx_dj_console_off_sub),
            checked = state.djEnabled,
            onCheckedChange = AudioEngineManager::setDjEnabled,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            LabTextAction(stringResource(R.string.fx_open_dj_console), Icons.AutoMirrored.Rounded.ArrowForward, onClick = onOpenDj)
        }
    }
}

@Composable
private fun MiniMeterPill(label: String, db: Int, level: Float, modifier: Modifier = Modifier) {
    val fontFamily = LocalAppFontFamily.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(LabColors.Stage)
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontFamily = fontFamily, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = LabColors.Secondary)
            Text("${db}dB", fontFamily = fontFamily, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f))) {
            Box(Modifier.fillMaxWidth(level.coerceIn(0.05f, 1f)).height(4.dp).clip(CircleShape).background(Color(0xFF8BE07A)))
        }
    }
}

// ── 8. Low-Pass Hook & Continuous Filtering Card ──

private data class LowPassPresetSpec(val key: String, @param:StringRes val labelRes: Int, val cutoffHz: Float, val depth: Float)

private val LowPassPresets = listOf(
    LowPassPresetSpec("sub", R.string.fx_lp_sub, 420f, 1.0f),
    LowPassPresetSpec("hook", R.string.fx_lp_hook, 900f, 1.0f),
    LowPassPresetSpec("lofi", R.string.fx_lp_lofi, 1600f, 0.82f),
    LowPassPresetSpec("vinyl", R.string.fx_lp_vinyl, 2800f, 0.65f),
)

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun LowPassCard(
    state: AudioEngineUiState,
    forceExpand: Boolean = false,
    onOpenStudio: (() -> Unit)? = null,
) {
    val fontFamily = LocalAppFontFamily.current
    val lpActive = state.lowPassFilterEnabled || state.lowPassAlwaysOn || state.lowPassFilterActive
    val hookFallback = stringResource(R.string.fx_lp_hook_fallback)
    val subtitle = when {
        state.lowPassFilterActive -> stringResource(R.string.fx_lp_sweep_live, LowPassFilterController.targetLyricLineText.ifBlank { hookFallback })
        state.lowPassAlwaysOn -> stringResource(R.string.fx_lp_continuous_sub, state.lowPassCutoffHz.roundToInt())
        state.lowPassFilterEnabled -> stringResource(R.string.fx_lp_armed_sub, state.lowPassCutoffHz.roundToInt())
        else -> stringResource(R.string.fx_lp_idle_sub)
    }
    EffectCard(
        picture = {
            LowPassPicture(
                hookEnabled = state.lowPassFilterEnabled,
                hookActive = state.lowPassFilterActive,
                alwaysOn = state.lowPassAlwaysOn,
                cutoffHz = state.lowPassCutoffHz,
                depth = state.lowPassDepth,
            )
        },
        header = {
            LabToggleRow(
                title = stringResource(R.string.fx_lp_title),
                subtitle = subtitle,
                checked = lpActive,
                onCheckedChange = { on ->
                    if (on) {
                        if (!state.lowPassFilterEnabled && !state.lowPassAlwaysOn) {
                            AudioEngineManager.setLowPassFilterEnabled(true)
                        }
                    } else {
                        AudioEngineManager.setLowPassFilterEnabled(false)
                        AudioEngineManager.updateLowPassSettings(alwaysOn = false)
                    }
                },
            )
        },
        expanded = forceExpand || lpActive,
        options = {
            LabChips(
                chips = LowPassPresets.map { LabChip(it.key, stringResource(it.labelRes)) },
                selectedKey = LowPassPresets.firstOrNull {
                    kotlin.math.abs(it.cutoffHz - state.lowPassCutoffHz) < 10f &&
                        kotlin.math.abs(it.depth - state.lowPassDepth) < 0.03f
                }?.key,
                onSelect = { key ->
                    LowPassPresets.firstOrNull { it.key == key }?.let { p ->
                        AudioEngineManager.updateLowPassSettings(cutoffHz = p.cutoffHz, depth = p.depth)
                    }
                },
            )
            Spacer(Modifier.height(10.dp))
            LabPanel {
                LabToggleRow(
                    title = stringResource(R.string.fx_lp_auto_hook),
                    subtitle = if (state.lowPassFilterActive && LowPassFilterController.targetLyricLineText.isNotBlank()) {
                        stringResource(R.string.fx_lp_active_on_fmt, LowPassFilterController.targetLyricLineText)
                    } else {
                        stringResource(R.string.fx_lp_auto_hook_sub)
                    },
                    checked = state.lowPassFilterEnabled,
                    onCheckedChange = AudioEngineManager::setLowPassFilterEnabled,
                )
                LabToggleRow(
                    title = stringResource(R.string.fx_lp_cont_title),
                    subtitle = stringResource(R.string.fx_lp_cont_sub),
                    checked = state.lowPassAlwaysOn,
                    onCheckedChange = { AudioEngineManager.updateLowPassSettings(alwaysOn = it) },
                )
                Spacer(Modifier.height(4.dp))
                LabSlider(
                    label = stringResource(R.string.fx_cutoff_freq),
                    valueText = "${state.lowPassCutoffHz.roundToInt()} Hz",
                    value = log10(state.lowPassCutoffHz.coerceIn(250f, 4000f)),
                    onValueChange = { v ->
                        AudioEngineManager.updateLowPassSettings(cutoffHz = (10f.pow(v) / 10f).roundToInt() * 10f)
                    },
                    valueRange = log10(250f)..log10(4000f),
                )
                LabSlider(
                    label = stringResource(R.string.fx_filter_depth),
                    valueText = pct(state.lowPassDepth),
                    value = state.lowPassDepth,
                    onValueChange = { v -> AudioEngineManager.updateLowPassSettings(depth = (v * 100).roundToInt() / 100f) },
                    valueRange = 0f..1f,
                )
                Text(
                    stringResource(R.string.fx_lp_footnote),
                    fontFamily = fontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = LabColors.Secondary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        },
        footer = onOpenStudio?.let { { EffectOpenStudioFooter(stringResource(R.string.fx_open_lp_studio), it) } },
    )
}

// ── 9. Volume Curve Card ──

private data class CurveShapeSpec(val key: String, @param:StringRes val labelRes: Int, val exponent: Float)

private val CurveShapes = listOf(
    CurveShapeSpec("gentle", R.string.fx_chip_gentle, 1.6f),
    CurveShapeSpec("exponential", R.string.fx_curve_exponential, 2.2f),
    CurveShapeSpec("steep", R.string.fx_curve_steep, 3.2f),
)

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun VolumeCurveCard(state: AudioEngineUiState, onOpenStudio: (() -> Unit)? = null) {
    val vol = state.volumeCurve
    EffectCard(
        picture = { VolumeCurvePicture(vol, MusicPlayerState.volume) },
        header = {
            LabToggleRow(
                title = stringResource(R.string.lab_volume_curve),
                subtitle = if (vol.enabled) stringResource(R.string.fx_vol_curve_sub, String.format("%.1f", vol.exponent), pct(vol.limit)) else null,
                checked = vol.enabled,
                onCheckedChange = { on -> AudioEngineManager.updateVolumeCurve { it.copy(enabled = on) } },
            )
        },
        expanded = vol.enabled,
        options = {
            LabChips(
                chips = CurveShapes.map { LabChip(it.key, stringResource(it.labelRes)) },
                selectedKey = CurveShapes.firstOrNull { it.exponent == vol.exponent }?.key,
                onSelect = { key ->
                    CurveShapes.firstOrNull { it.key == key }?.let { s ->
                        AudioEngineManager.updateVolumeCurve { it.copy(exponent = s.exponent) }
                    }
                },
            )
            Spacer(Modifier.height(10.dp))
            LabPanel {
                LabSlider(
                    label = stringResource(R.string.fx_curve_label),
                    valueText = String.format("x^%.1f", vol.exponent),
                    value = vol.exponent,
                    onValueChange = { v -> AudioEngineManager.updateVolumeCurve { it.copy(exponent = (v * 10).roundToInt() / 10f) } },
                    valueRange = 1f..4f,
                )
                LabSlider(
                    label = stringResource(R.string.fx_max_vol_limit),
                    valueText = pct(vol.limit),
                    value = vol.limit,
                    onValueChange = { v -> AudioEngineManager.updateVolumeCurve { it.copy(limit = (v * 100).roundToInt() / 100f) } },
                    valueRange = 0.2f..1f,
                )
                Text(
                    stringResource(R.string.fx_vol_curve_footnote),
                    fontFamily = LocalAppFontFamily.current,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = LabColors.Secondary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        },
        footer = onOpenStudio?.let { { EffectOpenStudioFooter(stringResource(R.string.fx_open_vol_studio), it) } },
    )
}
