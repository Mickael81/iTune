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

package com.darkxvenom.itune.ui.player.studio

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darkxvenom.itune.R
import com.darkxvenom.itune.data.library.SettingsStore

/**
 * Every action assignable to the button beside the chevron or any of the four slots inside the chevron expand menu.
 */
enum class FlagshipStudioMenuAction(
    val id: String,
    @param:StringRes val labelRes: Int,
    @param:DrawableRes val icon: Int,
) {
    FAVORITE("FAVORITE", R.string.menu_favorite, R.drawable.flagship_heart_outline),
    OTHER_MENU("OTHER_MENU", R.string.ps_action_other_menu, R.drawable.more_horiz),
    SLEEP_TIMER("SLEEP_TIMER", R.string.menu_sleep_timer, R.drawable.ic_menu_sleep_timer),
    REPEAT("REPEAT", R.string.repeat, R.drawable.flagship_repeat),
    SHUFFLE("SHUFFLE", R.string.shuffle, R.drawable.flagship_shuffle),
    LYRICS("LYRICS", R.string.lyrics, R.drawable.flagship_lyrics),
    QUEUE("QUEUE", R.string.queue, R.drawable.flagship_queue),
    OUTPUT("OUTPUT", R.string.menu_device_output, R.drawable.ic_cast),
    EQUALIZER("EQUALIZER", R.string.menu_audio_engine, R.drawable.ic_settings_equalizer),
    DOWNLOAD("DOWNLOAD", R.string.menu_download, R.drawable.ic_menu_download),
    TRANSLATE_LYRICS("TRANSLATE_LYRICS", R.string.menu_translate_lyrics, R.drawable.ic_sparkles),
    CUSTOMIZE("CUSTOMIZE", R.string.menu_customize, R.drawable.ic_itune_waves);

    companion object {
        val DefaultSlots = listOf(OTHER_MENU, SLEEP_TIMER, LYRICS, REPEAT)
        val DefaultSide = FAVORITE

        fun parseSlots(stored: String): List<FlagshipStudioMenuAction> {
            val parsed = stored.split(',')
                .mapNotNull { token ->
                    val trimmed = token.trim().uppercase()
                    entries.firstOrNull { it.id == trimmed || it.name == trimmed }
                }
                .distinct()
            return if (parsed.size >= 4) parsed.take(4) else DefaultSlots
        }

        fun parseSide(stored: String): FlagshipStudioMenuAction {
            val trimmed = stored.trim().uppercase()
            return entries.firstOrNull { it.id == trimmed || it.name == trimmed } ?: DefaultSide
        }
    }
}

class FlagshipMenuLayout(
    val slots: List<FlagshipStudioMenuAction>,
    val side: FlagshipStudioMenuAction,
    private val writeSlots: (String) -> Unit,
    private val writeSide: (String) -> Unit,
) {
    fun assign(slot: Int, action: FlagshipStudioMenuAction) {
        val all = slots + side
        if (slot !in all.indices) return
        val previous = all[slot]
        if (previous == action) return
        val elsewhere = all.indexOf(action)
        val next = all.toMutableList()
        next[slot] = action
        if (elsewhere >= 0) next[elsewhere] = previous
        writeSlots(next.take(slots.size).joinToString(",") { it.id })
        writeSide(next.last().id)
    }

    fun actionAt(slot: Int): FlagshipStudioMenuAction =
        if (slot == SideSlot) side else slots.getOrElse(slot) { FlagshipStudioMenuAction.DefaultSlots.first() }

    companion object {
        const val SideSlot = 4
    }
}

@Composable
fun rememberFlagshipMenuLayout(): FlagshipMenuLayout {
    val context = LocalContext.current
    val settingsState by SettingsStore.state.collectAsStateWithLifecycle()
    val slots = remember(settingsState.flagshipMenuSlots) {
        FlagshipStudioMenuAction.parseSlots(settingsState.flagshipMenuSlots)
    }
    val side = remember(settingsState.flagshipSideButton) {
        FlagshipStudioMenuAction.parseSide(settingsState.flagshipSideButton)
    }
    return remember(slots, side, context) {
        FlagshipMenuLayout(
            slots = slots,
            side = side,
            writeSlots = { csv -> SettingsStore.setString(context, SettingsStore.KEY_FLAGSHIP_MENU_SLOTS, csv) },
            writeSide = { id -> SettingsStore.setString(context, SettingsStore.KEY_FLAGSHIP_SIDE_BUTTON, id) },
        )
    }
}
