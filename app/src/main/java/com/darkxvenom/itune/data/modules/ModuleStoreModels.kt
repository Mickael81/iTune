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

package com.darkxvenom.itune.data.modules

import androidx.compose.runtime.Immutable

enum class ModuleKind(val label: String) {
    LOOK("Looks"),
    PLAYER("Players"),
    SOURCE("Sources"),
    AUDIO_FX("Audio FX"),
    LYRICS("Lyrics"),
    PACK("Packs"),
    OTHER("Tools");

    companion object {
        fun fromRaw(raw: String?): ModuleKind = when (raw?.trim()?.lowercase()) {
            "look", "looks", "theme", "skin" -> LOOK
            "player", "players" -> PLAYER
            "source", "sources", "audio", "songs", "provider" -> SOURCE
            "audiofx", "audio_fx", "fx", "dsp", "mixer", "effects" -> AUDIO_FX
            "lyrics", "lyric" -> LYRICS
            "pack", "packs" -> PACK
            else -> OTHER
        }
    }
}

enum class ModuleInstallKind {
    ZIP,
    LINK,
    SCRIPT,
    SKIN,
    PACK,
}

@Immutable
data class ModulePackEntry(
    val id: String,
    val name: String,
    val version: String = "1.0",
    val url: String = "",
    val sizeBytes: Long? = null,
    val iconUrl: String? = null,
    val kind: ModuleKind = ModuleKind.OTHER,
)

@Immutable
data class StoreModuleItem(
    val id: String,
    val name: String,
    val author: String = "Community",
    val version: String = "1.0",
    val description: String = "",
    val kind: ModuleKind = ModuleKind.OTHER,
    val installKind: ModuleInstallKind = ModuleInstallKind.LINK,
    val downloadUrl: String = "",
    val repoUrl: String = "",
    val iconUrl: String? = null,
    val bannerUrl: String? = null,
    val previews: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val sizeBytes: Long? = null,
    val updatedAtMs: Long? = null,
    val packItems: List<ModulePackEntry> = emptyList(),
)

@Immutable
data class ModuleMenuActionItem(
    val id: String,
    val title: String,
    val urlTemplate: String = "",
    val searchTemplate: String = "",
)

@Immutable
data class ModuleNavTabConfig(
    val route: String,
    val label: String,
)

@Immutable
data class ModuleSkinManifest(
    val id: String,
    val name: String,
    val author: String = "Community",
    val version: String = "1.0",
    val description: String = "",
    val accentColorHex: Long = 0xFFFA2D48L,
    val backgroundColorHex: Long = 0xFF0A0A0EL,
    val surfaceColorHex: Long = 0xFF1A1A20L,
    val textColorHex: Long = 0xFFFFFFFFL,
    val secondaryTextHex: Long = 0xB3FFFFFFL,
    val useCoverAmbient: Boolean = true,
    val useCanvasArtwork: Boolean = true,
    val coverShape: String = "Rounded", // Rounded, Edge, Circle, Square
    val coverCornerDp: Int = 20,
    val showLyricsStrip: Boolean = true,
    val showQualityBadge: Boolean = true,
    val showVolumeSlider: Boolean = false,
    val frostedControls: Boolean = true,
    val centerAlignInfo: Boolean = false,
    val navBarStyle: String = "Floating",
    val navBarCornerDp: Int = 28,
    val navBarHeightDp: Int = 58,
    val navBarShowLabels: Boolean = true,
    val navBarTabs: List<ModuleNavTabConfig> = emptyList(),
    val menuActions: List<ModuleMenuActionItem> = emptyList(),
)

@Immutable
data class InstalledModuleRecord(
    val id: String,
    val name: String,
    val author: String = "Community",
    val version: String = "1.0",
    val description: String = "",
    val kind: ModuleKind = ModuleKind.OTHER,
    val sourceUrl: String = "",
    val iconUrl: String? = null,
    val enabled: Boolean = true,
    val localPath: String? = null,
    val installedAtMs: Long = System.currentTimeMillis(),
    val skin: ModuleSkinManifest? = null,
)
