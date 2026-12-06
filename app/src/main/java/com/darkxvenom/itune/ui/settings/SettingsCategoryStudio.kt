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

package com.darkxvenom.itune.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.backend.MusicCacheManager
import com.darkxvenom.itune.data.library.SettingsUiState
import com.darkxvenom.itune.data.updates.AppUpdateManager
import com.darkxvenom.itune.ui.artist.haptics.Haptic
import com.darkxvenom.itune.ui.artist.haptics.Haptics
import com.darkxvenom.itune.ui.settings.audiolab.LabCard
import com.darkxvenom.itune.ui.settings.audiolab.LabColors
import com.darkxvenom.itune.ui.settings.audiolab.pressBounce
import com.darkxvenom.itune.ui.settings.audiolab.rememberLabTime
import com.darkxvenom.itune.ui.settings.audiolab.rememberOnScreen
import com.darkxvenom.itune.ui.settings.audiolab.trackOnScreen
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import kotlin.math.PI
import kotlin.math.sin

@Composable
internal fun SettingsCategoryStudioBody(
    section: SettingsSection,
    state: SettingsUiState,
    activeOutputName: String,
    autoBackupEnabled: Boolean,
    haptics: Haptics,
    onOpenPicker: (SettingsEntry.Picker) -> Unit,
    onOpenSources: () -> Unit,
    onOpenAudioLab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        when (section.id) {
            "audio_playback" -> PlaybackStudioHero(
                state = state,
                activeOutputName = activeOutputName,
                onOpenSources = onOpenSources,
                onOpenAudioLab = onOpenAudioLab,
            )
            "content_settings" -> ContentLocaleHero(state = state)
            "downloads_storage" -> StorageAllocationHero(state = state)
            "library_activity" -> LibrarySyncHero(state = state)
            "backup_restore" -> BackupVaultHero(autoBackupEnabled = autoBackupEnabled)
            "privacy_card" -> PrivacyShieldHero(state = state)
            "notifications_general" -> SystemStatusHero(state = state)
        }

        StudioSectionEntriesCard(
            entries = section.entries,
            haptics = haptics,
            onOpenPicker = onOpenPicker,
        )
    }
}

@Composable
private fun StudioSectionEntriesCard(
    entries: List<SettingsEntry>,
    haptics: Haptics,
    onOpenPicker: (SettingsEntry.Picker) -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(LabColors.Card)
            .border(0.6.dp, Color.White.copy(alpha = 0.08f), shape),
    ) {
        entries.forEachIndexed { index, entry ->
            SettingsEntryRow(
                entry = entry,
                haptics = haptics,
                onOpenPicker = onOpenPicker,
            )
            if (index < entries.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 54.dp),
                    thickness = 0.5.dp,
                    color = SettingsDividerGrey,
                )
            }
        }
    }
}

@Composable
private fun PlaybackStudioHero(
    state: SettingsUiState,
    activeOutputName: String,
    onOpenSources: () -> Unit,
    onOpenAudioLab: () -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    val onScreen = rememberOnScreen()
    val held = remember(onScreen) { derivedStateOf { !onScreen.value } }
    val time = rememberLabTime(held) { true }

    LabCard(padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFA2D48).copy(alpha = 0.16f)),
            ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = Color(0xFFFA2D48), modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (state.losslessAudio) "Lossless Signal Path" else "${state.audioQuality} Stream Tier",
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = LabColors.Primary,
                )
                Text(
                    text = "Output: $activeOutputName · Download: ${state.downloadQuality}",
                    fontFamily = fontFamily,
                    fontSize = 12.sp,
                    color = LabColors.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(LabColors.Stage)
                .trackOnScreen(onScreen),
        ) {
            val count = 28
            val barW = size.width / (count * 1.6f)
            val gap = (size.width - count * barW) / (count + 1)
            val baseAmp = if (state.losslessAudio) 0.78f else 0.48f
            for (i in 0 until count) {
                val wave = 0.45f + 0.55f * (0.5f + 0.5f * sin(time.value * 3.1f + i * 0.45f))
                val h = size.height * baseAmp * wave.coerceIn(0.2f, 0.9f)
                val x = gap + i * (barW + gap)
                val y = (size.height - h) / 2f
                drawRoundRect(
                    color = if (state.losslessAudio) Color(0xFFFA2D48).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.65f),
                    topLeft = Offset(x, y),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 2f),
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            CategoryQuickPill(
                icon = Icons.Rounded.Extension,
                label = "Sources & Addons",
                onClick = onOpenSources,
                modifier = Modifier.weight(1f),
            )
            CategoryQuickPill(
                icon = Icons.Rounded.Tune,
                label = "Audio Lab Studio",
                onClick = onOpenAudioLab,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ContentLocaleHero(state: SettingsUiState) {
    HeroBannerCard(
        icon = Icons.Rounded.Language,
        accent = Color(0xFF5AC8FA),
        title = "Catalogue & Locale",
        subtitle = "Country: ${state.contentCountry} · Language: ${state.contentLanguage}",
        chips = listOf(
            "Explicit" to if (state.hideExplicitContent) "Filtered" else "Allowed",
            "Region" to state.contentCountry.take(12),
        ),
    )
}

@Composable
private fun StorageAllocationHero(state: SettingsUiState) {
    val fontFamily = LocalAppFontFamily.current
    val cachedSongs = MusicCacheManager.cachedTracks.size
    val cachedBytes = MusicCacheManager.totalStorageBytes.longValue
    val cachedLabel = MusicCacheManager.formatStorageSize(cachedBytes)
    val limitMb = MusicCacheManager.maxCacheLimitMB.longValue
    val limitLabel = when (limitMb) {
        500L -> "500 MB"
        1024L -> "1 GB"
        2048L -> "2 GB"
        5120L -> "5 GB"
        10240L -> "10 GB"
        else -> "Unlimited"
    }
    val fraction by animateFloatAsState(
        targetValue = if (limitMb <= 0L) {
            (cachedBytes / (512f * 1024f * 1024f)).coerceIn(0.05f, 0.85f)
        } else {
            (cachedBytes / (limitMb * 1024f * 1024f)).coerceIn(0.03f, 1f)
        },
        animationSpec = tween(420),
        label = "storageBarFrac",
    )

    LabCard(padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF34C759).copy(alpha = 0.16f)),
            ) {
                Icon(Icons.Rounded.SdStorage, contentDescription = null, tint = Color(0xFF34C759), modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "$cachedLabel Cached",
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = LabColors.Primary,
                )
                Text(
                    text = "$cachedSongs offline tracks · Limit: $limitLabel · Buffer: ${state.cachedSizeLabel}",
                    fontFamily = fontFamily,
                    fontSize = 12.sp,
                    color = LabColors.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape)
                .background(LabColors.Row),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(Color(0xFF34C759), Color(0xFF6BD9C4)))),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusChip(label = "Wi-Fi Only", value = if (state.downloadOverWifiOnly) "On" else "Any", active = state.downloadOverWifiOnly, modifier = Modifier.weight(1f))
            StatusChip(label = "Auto Save", value = if (state.automaticDownloads) "On" else "Off", active = state.automaticDownloads, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun LibrarySyncHero(state: SettingsUiState) {
    HeroBannerCard(
        icon = Icons.Rounded.CloudDone,
        accent = Color(0xFF6BD9C4),
        title = "Library & Activity",
        subtitle = if (state.syncLibrary) "Cloud library & tastes stay synced in real time" else "Local device storage only",
        chips = listOf(
            "Cloud Sync" to if (state.syncLibrary) "Active" else "Paused",
            "History" to if (state.useListeningHistory) "Enabled" else "Off",
            "Local Likes" to if (state.addFavoriteSongs) "Saved" else "Cloud",
        ),
    )
}

@Composable
private fun BackupVaultHero(autoBackupEnabled: Boolean) {
    HeroBannerCard(
        icon = Icons.Rounded.Backup,
        accent = Color(0xFF0A84FF),
        title = "Encrypted iTune Vault",
        subtitle = "Accounts, playlists, Audio Lab DSP presets & history in one portable archive",
        chips = listOf(
            "Auto Daily" to if (autoBackupEnabled) "Scheduled" else "Off",
            "Encryption" to "AES",
        ),
    )
}

@Composable
private fun PrivacyShieldHero(state: SettingsUiState) {
    val activeShields = listOf(
        state.pauseSearchHistory,
        state.pauseListeningHistory,
        state.disableScreenshot,
    ).count { it }
    HeroBannerCard(
        icon = if (activeShields > 0) Icons.Rounded.Shield else Icons.Rounded.Lock,
        accent = Color(0xFFBF5AF2),
        title = if (activeShields == 0) "Standard Privacy" else "$activeShields Privacy Shields Active",
        subtitle = "Search logging, listening history & capture protection controls",
        chips = listOf(
            "Search" to if (state.pauseSearchHistory) "Paused" else "Saved",
            "History" to if (state.pauseListeningHistory) "Paused" else "Recorded",
            "Screen" to if (state.disableScreenshot) "Blocked" else "Open",
        ),
    )
}

@Composable
private fun SystemStatusHero(state: SettingsUiState) {
    HeroBannerCard(
        icon = Icons.Rounded.NotificationsActive,
        accent = Color(0xFFFF9F0A),
        title = "iTune v${AppUpdateManager.installedVersion}",
        subtitle = "Build ${AppUpdateManager.installedVersionCode} · ${if (state.offlineMode) "Offline Mode Active" else "Online Ready"}",
        chips = listOf(
            "Proxy" to if (state.proxyEnabled) state.proxyType else "Direct",
            "Sleep Schedule" to if (state.autoSleepTimerEnabled) "Active" else "Off",
            "Dev Mode" to if (state.developerMode) "On" else "Off",
        ),
    )
}

@Composable
private fun HeroBannerCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    chips: List<Pair<String, String>>,
) {
    val fontFamily = LocalAppFontFamily.current
    LabCard(padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    letterSpacing = (-0.02).em,
                    color = LabColors.Primary,
                )
                Text(
                    text = subtitle,
                    fontFamily = fontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = LabColors.Secondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            chips.forEach { (k, v) ->
                StatusChip(label = k, value = v, active = true, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatusChip(
    label: String,
    value: String,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val fontFamily = LocalAppFontFamily.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(LabColors.Row)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            fontFamily = fontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = LabColors.Secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            fontFamily = fontFamily,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (active) LabColors.Primary else LabColors.Secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CategoryQuickPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fontFamily = LocalAppFontFamily.current
    val interaction = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .pressBounce(interaction, 0.97f)
            .clip(RoundedCornerShape(14.dp))
            .background(LabColors.Row)
            .clickable(interaction, null, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            fontFamily = fontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = LabColors.Secondary, modifier = Modifier.size(16.dp))
    }
}
