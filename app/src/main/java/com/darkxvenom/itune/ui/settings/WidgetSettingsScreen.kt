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

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.R
import com.darkxvenom.itune.ui.artist.haptics.Haptic
import com.darkxvenom.itune.ui.artist.haptics.rememberHaptics
import com.darkxvenom.itune.ui.settings.audiolab.LabCard
import com.darkxvenom.itune.ui.settings.audiolab.LabColors
import com.darkxvenom.itune.ui.settings.audiolab.LabSectionLabel
import com.darkxvenom.itune.ui.settings.audiolab.LabSegmented
import com.darkxvenom.itune.ui.settings.audiolab.LabSubSettingsScaffold
import com.darkxvenom.itune.ui.settings.audiolab.LabToggleRow
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import com.darkxvenom.itune.widget.ITuneWidgetUpdater
import com.darkxvenom.itune.widget.WidgetPreferences

@Composable
fun WidgetSettingsScreen(
    hasMiniPlayer: Boolean,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val fontFamily = LocalAppFontFamily.current

    var size by remember { mutableStateOf(WidgetPreferences.size(context)) }
    var style by remember { mutableStateOf(WidgetPreferences.style(context)) }
    var artwork by remember { mutableStateOf(WidgetPreferences.showArtwork(context)) }
    var controls by remember { mutableStateOf(WidgetPreferences.showControls(context)) }
    var favorite by remember { mutableStateOf(WidgetPreferences.showFavorite(context)) }
    var blurredArtwork by remember { mutableStateOf(WidgetPreferences.blurArtworkBackground(context)) }

    fun refresh() = ITuneWidgetUpdater.refreshAll(context)

    BackHandler {
        haptics.play(Haptic.Tap)
        onBack()
    }

    LabSubSettingsScaffold(
        title = "Widget Customisation",
        backLabel = "Settings",
        hasMiniPlayer = hasMiniPlayer,
        onBack = {
            haptics.play(Haptic.Tap)
            onBack()
        },
    ) {
        Text(
            text = stringResource(R.string.ui_customize_your_home_screen_player),
            fontFamily = fontFamily,
            fontSize = 14.sp,
            color = LabColors.Secondary,
            modifier = Modifier.padding(bottom = 14.dp),
        )

        LabCard(padding = 16.dp) {
            Text(
                text = "LIVE PREVIEW",
                fontFamily = fontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 1.2.sp,
                color = LabColors.Secondary,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            WidgetPreview(
                size = size,
                style = style,
                artwork = artwork,
                controls = controls,
                favorite = favorite,
                blurredArtwork = blurredArtwork,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.ui_choose_how_itune_appears_on_your_home_screen_resize_th),
                fontFamily = fontFamily,
                color = LabColors.Secondary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }

        LabSectionLabel("LAYOUT & THEME")
        LabCard(padding = 16.dp) {
            Text(
                text = "SIZE",
                fontFamily = fontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 1.1.sp,
                color = LabColors.Secondary,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            val sizeOptions = listOf("Compact", "Standard", "Expanded")
            val sizeIdx = when (size) {
                WidgetPreferences.SIZE_COMPACT -> 0
                WidgetPreferences.SIZE_EXPANDED -> 2
                else -> 1
            }
            LabSegmented(
                options = sizeOptions,
                selectedIndex = sizeIdx,
                onSelect = { idx ->
                    haptics.play(Haptic.Select)
                    size = when (idx) {
                        0 -> WidgetPreferences.SIZE_COMPACT
                        2 -> WidgetPreferences.SIZE_EXPANDED
                        else -> WidgetPreferences.SIZE_STANDARD
                    }
                    WidgetPreferences.setSize(context, size)
                    refresh()
                },
            )

            Spacer(Modifier.height(16.dp))

            Text(
                text = "APPEARANCE",
                fontFamily = fontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 1.1.sp,
                color = LabColors.Secondary,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            val styleOptions = listOf("Artwork", "Dark", "Light")
            val styleIdx = when (style) {
                WidgetPreferences.STYLE_DARK -> 1
                WidgetPreferences.STYLE_LIGHT -> 2
                else -> 0
            }
            LabSegmented(
                options = styleOptions,
                selectedIndex = styleIdx,
                onSelect = { idx ->
                    haptics.play(Haptic.Select)
                    style = when (idx) {
                        1 -> WidgetPreferences.STYLE_DARK
                        2 -> WidgetPreferences.STYLE_LIGHT
                        else -> WidgetPreferences.STYLE_ARTWORK
                    }
                    WidgetPreferences.setStyle(context, style)
                    refresh()
                },
            )
        }

        LabSectionLabel("COMPONENTS")
        LabCard(padding = 14.dp) {
            LabToggleRow(
                title = "Album artwork",
                subtitle = "Show the current song cover",
                checked = artwork,
                onCheckedChange = {
                    haptics.play(if (it) Haptic.ToggleOn else Haptic.ToggleOff)
                    artwork = it
                    WidgetPreferences.setArtwork(context, it)
                    refresh()
                },
            )
            LabToggleRow(
                title = "Playback controls",
                subtitle = "Play, pause, previous and next",
                checked = controls,
                onCheckedChange = {
                    haptics.play(if (it) Haptic.ToggleOn else Haptic.ToggleOff)
                    controls = it
                    WidgetPreferences.setControls(context, it)
                    refresh()
                },
            )
            LabToggleRow(
                title = "Favorite button",
                subtitle = "Like the current song directly from the widget",
                checked = favorite,
                onCheckedChange = {
                    haptics.play(if (it) Haptic.ToggleOn else Haptic.ToggleOff)
                    favorite = it
                    WidgetPreferences.setFavorite(context, it)
                    refresh()
                },
            )
            LabToggleRow(
                title = "Blurred artwork background",
                subtitle = "Use a softened cover image behind the player",
                checked = blurredArtwork,
                onCheckedChange = {
                    haptics.play(if (it) Haptic.ToggleOn else Haptic.ToggleOff)
                    blurredArtwork = it
                    WidgetPreferences.setBlurArtworkBackground(context, it)
                    refresh()
                },
            )
        }
    }
}

@Composable
private fun WidgetPreview(
    size: String,
    style: String,
    artwork: Boolean,
    controls: Boolean,
    favorite: Boolean,
    blurredArtwork: Boolean,
) {
    val bgBrush = when {
        blurredArtwork && artwork -> Brush.linearGradient(listOf(Color(0xFF5D3A4E), Color(0xFF2D2B3D)))
        style == WidgetPreferences.STYLE_DARK -> Brush.linearGradient(listOf(Color(0xFF151518), Color(0xFF1E1E22)))
        style == WidgetPreferences.STYLE_LIGHT -> Brush.linearGradient(listOf(Color(0xFFF2F2F5), Color(0xFFE0E0E6)))
        else -> Brush.linearGradient(listOf(Color(0xFF433348), Color(0xFF2B2736)))
    }
    val fg = if (style == WidgetPreferences.STYLE_LIGHT) Color(0xFF171719) else Color.White
    val compact = size == WidgetPreferences.SIZE_COMPACT
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(bgBrush)
            .border(0.8.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(22.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 68.dp else 88.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF72647C), Color(0xFF3E3845)))),
            contentAlignment = Alignment.Center,
        ) {
            if (artwork) Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(28.dp))
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.app_name), color = fg.copy(alpha = 0.72f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (favorite) Icon(Icons.Rounded.StarBorder, "Favorite", tint = fg, modifier = Modifier.size(18.dp))
            }
            Text(stringResource(R.string.ui_now_playing), color = fg, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(stringResource(R.string.ui_artist_name), color = fg.copy(alpha = 0.72f), fontSize = 12.sp, maxLines = 1)
            if (!compact) {
                Text(stringResource(R.string.ui_text_a118c40635), color = fg.copy(alpha = 0.45f), fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
            }
            if (controls) {
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    if (!compact) Icon(Icons.Rounded.SkipPrevious, "Previous", tint = fg, modifier = Modifier.size(19.dp))
                    Icon(Icons.Rounded.Pause, "Play or pause", tint = fg, modifier = Modifier.size(19.dp))
                    Icon(Icons.Rounded.SkipNext, "Next", tint = fg, modifier = Modifier.size(19.dp))
                }
            }
        }
    }
}
