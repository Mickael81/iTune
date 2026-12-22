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

package com.darkxvenom.itune.ui.settings.audiolab.stage

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import com.darkxvenom.itune.R
import com.darkxvenom.itune.audio.AudioEngineManager
import com.darkxvenom.itune.audio.AudioEngineUiState
import com.darkxvenom.itune.audio.stage.StageOutput
import com.darkxvenom.itune.audio.stage.StageOutputKind
import com.darkxvenom.itune.audio.stage.StagePresets
import com.darkxvenom.itune.audio.stage.StageSettings
import com.darkxvenom.itune.audio.stage.StageSpeakers
import com.darkxvenom.itune.audio.stage.StageWalls
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.ui.settings.audiolab.AudioLabPage
import com.darkxvenom.itune.ui.settings.audiolab.LabCard
import com.darkxvenom.itune.ui.settings.audiolab.LabChip
import com.darkxvenom.itune.ui.settings.audiolab.LabChips
import com.darkxvenom.itune.ui.settings.audiolab.LabColors
import com.darkxvenom.itune.ui.settings.audiolab.LabPanel
import com.darkxvenom.itune.ui.settings.audiolab.LabSectionLabel
import com.darkxvenom.itune.ui.settings.audiolab.LabSegmented
import com.darkxvenom.itune.ui.settings.audiolab.LabSlider
import com.darkxvenom.itune.ui.settings.audiolab.LabTextAction
import com.darkxvenom.itune.ui.settings.audiolab.LabTitle
import com.darkxvenom.itune.ui.settings.audiolab.ListenToAudio
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import kotlin.math.roundToInt

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun StageLabScreen(
    engineState: AudioEngineUiState,
    hasMiniPlayer: Boolean,
    backLabel: String?,
    onBack: () -> Unit,
) {
    ListenToAudio()
    val stageState = remember { mutableStateOf(engineState.stage) }
    stageState.value = engineState.stage

    var selected by rememberSaveable { mutableStateOf<Int?>(engineState.stage.objects.firstOrNull()?.id) }
    var showAddDialog by remember { mutableStateOf(false) }

    val shownSelection by remember {
        derivedStateOf { selected?.takeIf { it == ListenerKey || stageState.value.objects.any { o -> o.id == it } } }
    }

    AudioLabPage(
        title = LabTitle(stringResource(R.string.lab_3d_first), stringResource(R.string.lab_sims_second), firstSize = 40.sp, secondSize = 80.sp, firstDim = true),
        hasMiniPlayer = hasMiniPlayer,
        backLabel = backLabel,
        onBack = onBack,
    ) {
        StageRoom(
            stage = stageState,
            selected = shownSelection,
            onSelect = { selected = it },
            onMove = { key, spot ->
                if (key == ListenerKey) {
                    AudioEngineManager.updateStageListener { it.copy(x = spot.x, y = spot.y, z = spot.z) }
                } else {
                    AudioEngineManager.updateStageObject(key) { it.copy(x = spot.x, y = spot.y, z = spot.z) }
                }
            },
            levelsProvider = { AudioEngineManager.primaryStageLevels() },
            isPlaying = { MusicPlayerState.isPlaying },
            onAdd = { showAddDialog = true },
        )
        Spacer(Modifier.height(14.dp))
        StageControlsCard(stageState, shownSelection) { selected = it }
        Spacer(Modifier.height(14.dp))
        StagePresetsCard(stageState)
        Spacer(Modifier.height(14.dp))
        StageRoomCard(stageState)
        Spacer(Modifier.height(14.dp))
        StageOutputCard(engineState.stageOutput, stageState)
        Spacer(Modifier.height(14.dp))
        Footnote(stringResource(R.string.stage_surround_footnote))
        Footnote(stringResource(R.string.stage_kemar_footnote))
    }

    if (showAddDialog) {
        StageAddDialog(
            stage = stageState.value,
            onPick = { source -> AudioEngineManager.addStageObject(source)?.let { selected = it } },
            onDismiss = { showAddDialog = false },
        )
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun StagePresetsCard(stage: State<StageSettings>) {
    val presetId by remember { derivedStateOf { stage.value.presetId } }
    LabCard(padding = 14.dp) {
        LabSectionLabel(stringResource(R.string.stage_rooms_hdr), Modifier.padding(horizontal = 6.dp))
        LabChips(
            chips = StagePresets.All.map { LabChip(it.id, it.title) },
            selectedKey = presetId,
            onSelect = AudioEngineManager::applyStagePreset,
        )
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun StageRoomCard(stage: State<StageSettings>) {
    val box by remember { derivedStateOf { stage.value.box } }
    val sizeVal by remember { derivedStateOf { stage.value.roomSize } }
    val walls by remember { derivedStateOf { stage.value.walls } }
    val amount by remember { derivedStateOf { stage.value.roomAmount } }
    val levelDb by remember { derivedStateOf { stage.value.levelDb } }

    LabCard(padding = 14.dp) {
        LabSectionLabel(stringResource(R.string.stage_room_hdr), Modifier.padding(horizontal = 6.dp))
        LabSegmented(
            options = listOf(stringResource(R.string.stage_wall_soft), stringResource(R.string.stage_wall_wood), stringResource(R.string.stage_wall_concrete)),
            selectedIndex = walls.ordinal,
            onSelect = { i -> AudioEngineManager.updateStage { it.copy(walls = StageWalls.entries[i], presetId = null) } },
            height = 42.dp,
        )
        Spacer(Modifier.height(10.dp))
        LabPanel {
            LabSlider(
                stringResource(R.string.stage_size),
                "${box.width.roundToInt()} × ${box.depth.roundToInt()} m",
                sizeVal,
                { v -> AudioEngineManager.updateStage { it.copy(roomSize = v, presetId = null) } },
                0f..1f,
            )
            LabSlider(
                stringResource(R.string.stage_room_sound),
                "${(amount * 100).roundToInt()}%",
                amount,
                { v -> AudioEngineManager.updateStage { it.copy(roomAmount = v, presetId = null) } },
                0f..1f,
            )
            LabSlider(
                stringResource(R.string.stage_output_level),
                dbText(levelDb),
                levelDb,
                { v -> AudioEngineManager.updateStage { it.copy(levelDb = (v * 2).roundToInt() / 2f) } },
                -12f..6f,
            )
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun StageOutputCard(output: StageOutput, stage: State<StageSettings>) {
    val fontFamily = LocalAppFontFamily.current
    val kinds by remember { derivedStateOf { stage.value.outputKinds } }
    val onSpeakers by remember { derivedStateOf { stage.value.onSpeakers } }
    val chosen = kinds[output.key]
    val speaker = chosen ?: output.guessedSpeaker

    val deviceLabel = output.name.ifBlank {
        when (output.kind) {
            StageOutputKind.PHONE -> stringResource(R.string.stage_dev_phone)
            StageOutputKind.WIRED -> stringResource(R.string.stage_dev_wired)
            StageOutputKind.USB -> stringResource(R.string.stage_dev_usb)
            StageOutputKind.BLUETOOTH -> stringResource(R.string.stage_dev_bt)
            StageOutputKind.HDMI -> stringResource(R.string.stage_dev_hdmi)
        }
    }

    LabCard(padding = 14.dp) {
        Column(Modifier.padding(horizontal = 6.dp)) {
            Text(stringResource(R.string.stage_playing_on), fontFamily = fontFamily, fontSize = 12.sp, color = LabColors.Secondary)
            Text(deviceLabel, fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = LabColors.Primary)
        }
        Spacer(Modifier.height(10.dp))
        LabSegmented(
            options = listOf(stringResource(R.string.stage_headphones), stringResource(R.string.stage_speaker)),
            selectedIndex = if (speaker) 1 else 0,
            onSelect = { i -> AudioEngineManager.setStageOutputKind(output.key, i == 1) },
            height = 42.dp,
        )
        if (chosen == null) {
            Footnote(stringResource(R.string.stage_auto_detect_footnote))
        } else {
            Footnote(stringResource(R.string.stage_manual_override_footnote))
            LabTextAction(stringResource(R.string.stage_auto_detect_btn)) { AudioEngineManager.setStageOutputKind(output.key, null) }
        }
        Spacer(Modifier.height(14.dp))
        LabSectionLabel(stringResource(R.string.stage_on_speakers_hdr), Modifier.padding(horizontal = 6.dp))
        LabSegmented(
            options = listOf(stringResource(R.string.off), stringResource(R.string.stage_plain_stereo), stringResource(R.string.stage_keep_3d)),
            selectedIndex = onSpeakers.ordinal,
            onSelect = { i -> AudioEngineManager.updateStage { it.copy(onSpeakers = StageSpeakers.entries[i]) } },
            height = 42.dp,
        )
        Footnote(stringResource(R.string.stage_speakers_footnote))
    }
}

@Composable
private fun Footnote(text: String) {
    Text(
        text = text,
        fontFamily = LocalAppFontFamily.current,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = LabColors.Secondary,
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
    )
}
