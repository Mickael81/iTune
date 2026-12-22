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

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.R
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.data.library.SettingsUiState
import com.darkxvenom.itune.ui.player.SFProDisplay
import com.darkxvenom.itune.ui.settings.AppleGlassSwitch
import kotlinx.coroutines.launch

@Composable
fun StudioSheets(
    studio: PlayerStudioState,
    settingsState: SettingsUiState,
    menuLayout: FlagshipMenuLayout,
    onDoneResetAll: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val openSheet = studio.sheet
    var displayed by remember { mutableStateOf<StudioSheet?>(null) }
    val slide = remember { Animatable(0f) }

    LaunchedEffect(openSheet) {
        if (openSheet != null) {
            displayed = openSheet
            slide.animateTo(1f, StudioSpring)
        } else if (displayed != null) {
            slide.animateTo(0f, tween(200))
            displayed = null
        }
    }

    val sheet = displayed ?: return
    if (openSheet != null) {
        BackHandler { studio.closeSheet() }
    }

    val context = LocalContext.current
    val view = LocalView.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f * slide.value.coerceIn(0f, 1f)))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { studio.closeSheet() },
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer {
                    val p = slide.value.coerceIn(0f, 1f)
                    translationY = (1f - p) * 420.dp.toPx()
                    alpha = p
                }
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(Color.Black)
                .border(
                    width = 0.75.dp,
                    color = Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {}
                .padding(horizontal = 20.dp)
                .padding(top = 10.dp, bottom = navBottom + 16.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Apple drag handle pill
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.34f)),
                )
                Spacer(Modifier.height(16.dp))

                val subtitle = when (sheet) {
                    StudioSheet.CONTROLS -> stringResource(R.string.studio_sheet_controls)
                    StudioSheet.SEEKBAR -> stringResource(R.string.studio_sheet_seekbar)
                    StudioSheet.END_TIME -> stringResource(R.string.studio_sheet_end_time)
                    StudioSheet.MENU_SLOT -> {
                        if (studio.sheetMenuSlot == FlagshipMenuLayout.SideSlot) stringResource(R.string.studio_sheet_side_action)
                        else stringResource(R.string.studio_sheet_action_btn_n, studio.sheetMenuSlot + 1)
                    }
                    StudioSheet.COVER_OPTIONS -> stringResource(R.string.studio_sheet_player_artwork)
                }

                Text(
                    text = subtitle,
                    color = Color.White,
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    letterSpacing = (-0.3).sp,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.studio_sheet_tap_hint),
                    color = Color(0xFF98989F),
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.Normal,
                    fontSize = 13.sp,
                )
                Spacer(Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(Color.White.copy(alpha = 0.08f)),
                )
                Spacer(Modifier.height(14.dp))

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val maxListH = (maxHeight * 0.55f).coerceAtLeast(240.dp)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = maxListH)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        when (sheet) {
                            StudioSheet.SEEKBAR -> {
                                val selectedBadge = stringResource(R.string.studio_selected_badge)
                                val currentStyle = SeekBarStyle.fromPref(settingsState.flagshipSeekBarStyle)
                                SeekBarStyle.entries.forEach { styleOption ->
                                    val isSelected = currentStyle == styleOption
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = stringResource(styleOption.displayNameRes),
                                            color = Color.White.copy(alpha = 0.72f),
                                            fontFamily = SFProDisplay,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.padding(start = 4.dp),
                                        )
                                        StudioOptionRow(
                                            selected = isSelected,
                                            badge = if (isSelected) selectedBadge else null,
                                            onClick = {
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                SettingsStore.setString(
                                                    context,
                                                    SettingsStore.KEY_FLAGSHIP_SEEK_BAR_STYLE,
                                                    styleOption.prefValue,
                                                )
                                            },
                                        ) {
                                            SeekBarTrack(
                                                style = styleOption,
                                                fractionProvider = { 0.52f },
                                                activeColor = Color.White,
                                                inactiveColor = Color.White.copy(alpha = 0.22f),
                                                animateWave = isSelected,
                                                clockRunning = isSelected,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    }
                                }
                            }

                            StudioSheet.CONTROLS -> {
                                val selectedBadge = stringResource(R.string.studio_selected_badge)
                                val currentTransport = settingsState.flagshipTransportLayout
                                StudioOptionRow(
                                    selected = currentTransport == SettingsStore.FLAGSHIP_TRANSPORT_THREE,
                                    badge = if (currentTransport == SettingsStore.FLAGSHIP_TRANSPORT_THREE) selectedBadge else null,
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        SettingsStore.setString(context, SettingsStore.KEY_FLAGSHIP_TRANSPORT, SettingsStore.FLAGSHIP_TRANSPORT_THREE)
                                    },
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.flagship_transport_skip),
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(22.dp).graphicsLayer { rotationY = 180f },
                                            )
                                            Icon(
                                                painter = painterResource(R.drawable.flagship_transport_play),
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(22.dp),
                                            )
                                            Icon(
                                                painter = painterResource(R.drawable.flagship_transport_skip),
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                        Text(
                                            text = stringResource(R.string.studio_ctrl_three_desc),
                                            color = Color.White,
                                            fontFamily = SFProDisplay,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp,
                                        )
                                        Text(
                                            text = stringResource(R.string.studio_ctrl_three_sub),
                                            color = Color.White.copy(alpha = 0.55f),
                                            fontFamily = SFProDisplay,
                                            fontSize = 12.sp,
                                        )
                                    }
                                }

                                StudioOptionRow(
                                    selected = currentTransport == SettingsStore.FLAGSHIP_TRANSPORT_TEN_SEC,
                                    badge = if (currentTransport == SettingsStore.FLAGSHIP_TRANSPORT_TEN_SEC) selectedBadge else null,
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        SettingsStore.setString(context, SettingsStore.KEY_FLAGSHIP_TRANSPORT, SettingsStore.FLAGSHIP_TRANSPORT_TEN_SEC)
                                    },
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.flagship_ten_seconds),
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp).graphicsLayer { rotationY = 180f },
                                            )
                                            Icon(
                                                painter = painterResource(R.drawable.flagship_transport_skip),
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp).graphicsLayer { rotationY = 180f },
                                            )
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.size(28.dp).clip(CircleShape).background(Color.White),
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.flagship_transport_play),
                                                    contentDescription = null,
                                                    tint = Color.Black,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                            }
                                            Icon(
                                                painter = painterResource(R.drawable.flagship_transport_skip),
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Icon(
                                                painter = painterResource(R.drawable.flagship_ten_seconds),
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        Text(
                                            text = stringResource(R.string.studio_ctrl_10s_desc),
                                            color = Color.White,
                                            fontFamily = SFProDisplay,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp,
                                        )
                                        Text(
                                            text = stringResource(R.string.studio_ctrl_10s_sub),
                                            color = Color.White.copy(alpha = 0.55f),
                                            fontFamily = SFProDisplay,
                                            fontSize = 12.sp,
                                        )
                                    }
                                }

                                StudioOptionRow(
                                    selected = currentTransport == SettingsStore.FLAGSHIP_TRANSPORT_QUEUE_REPEAT,
                                    badge = if (currentTransport == SettingsStore.FLAGSHIP_TRANSPORT_QUEUE_REPEAT) selectedBadge else null,
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        SettingsStore.setString(context, SettingsStore.KEY_FLAGSHIP_TRANSPORT, SettingsStore.FLAGSHIP_TRANSPORT_QUEUE_REPEAT)
                                    },
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.flagship_queue),
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Icon(
                                                painter = painterResource(R.drawable.flagship_transport_skip),
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp).graphicsLayer { rotationY = 180f },
                                            )
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.size(28.dp).clip(CircleShape).background(Color.White),
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.flagship_transport_play),
                                                    contentDescription = null,
                                                    tint = Color.Black,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                            }
                                            Icon(
                                                painter = painterResource(R.drawable.flagship_transport_skip),
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Icon(
                                                painter = painterResource(R.drawable.flagship_repeat),
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        Text(
                                            text = stringResource(R.string.studio_ctrl_qr_desc),
                                            color = Color.White,
                                            fontFamily = SFProDisplay,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp,
                                        )
                                        Text(
                                            text = stringResource(R.string.studio_ctrl_qr_sub),
                                            color = Color.White.copy(alpha = 0.55f),
                                            fontFamily = SFProDisplay,
                                            fontSize = 12.sp,
                                        )
                                    }
                                }
                            }

                            StudioSheet.END_TIME -> {
                                val selectedBadge = stringResource(R.string.studio_selected_badge)
                                val endMode = settingsState.flagshipEndTimestamp
                                StudioOptionRow(
                                    selected = !endMode,
                                    badge = if (!endMode) selectedBadge else null,
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        SettingsStore.setBoolean(context, SettingsStore.KEY_FLAGSHIP_END_TIMESTAMP, false)
                                    },
                                ) {
                                    Column {
                                        Text(stringResource(R.string.studio_time_left_title), color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                        Text(stringResource(R.string.studio_time_left_sub), color = Color.White.copy(alpha = 0.55f), fontFamily = SFProDisplay, fontSize = 12.sp)
                                    }
                                }
                                StudioOptionRow(
                                    selected = endMode,
                                    badge = if (endMode) selectedBadge else null,
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        SettingsStore.setBoolean(context, SettingsStore.KEY_FLAGSHIP_END_TIMESTAMP, true)
                                    },
                                ) {
                                    Column {
                                        Text(stringResource(R.string.studio_end_time_title), color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                        Text(stringResource(R.string.studio_end_time_sub), color = Color.White.copy(alpha = 0.55f), fontFamily = SFProDisplay, fontSize = 12.sp)
                                    }
                                }
                            }

                            StudioSheet.MENU_SLOT -> {
                                val slot = studio.sheetMenuSlot
                                val currentAction = menuLayout.actionAt(slot)
                                val assignedSet = (menuLayout.slots + menuLayout.side).toSet()
                                FlagshipStudioMenuAction.entries.forEach { action ->
                                    val isSelected = action == currentAction
                                    val swaps = !isSelected && action in assignedSet
                                    val actionLabel = stringResource(action.labelRes)
                                    StudioOptionRow(
                                        selected = isSelected,
                                        badge = when {
                                            isSelected -> stringResource(R.string.menu_slot_selected)
                                            swaps -> stringResource(R.string.menu_slot_swaps)
                                            else -> null
                                        },
                                        onClick = {
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            menuLayout.assign(slot, action)
                                        },
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Icon(
                                                painter = painterResource(action.icon),
                                                contentDescription = actionLabel,
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp),
                                            )
                                            Text(
                                                text = actionLabel,
                                                color = Color.White,
                                                fontFamily = SFProDisplay,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 15.sp,
                                            )
                                        }
                                    }
                                }
                            }

                            StudioSheet.COVER_OPTIONS -> {
                                StudioSwitchOptionRow(
                                    title = stringResource(R.string.studio_opt_anim_artwork),
                                    description = stringResource(R.string.studio_opt_anim_artwork_sub),
                                    checked = settingsState.animatedArtwork,
                                    onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_ANIMATED_ARTWORK, it) },
                                )
                                StudioSwitchOptionRow(
                                    title = stringResource(R.string.settings_prioritize_spotify_canvas),
                                    description = stringResource(R.string.studio_opt_prioritize_canvas_sub),
                                    checked = settingsState.prioritizeSpotifyCanvas,
                                    onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_PRIORITIZE_SPOTIFY_CANVAS, it) },
                                )
                                StudioSwitchOptionRow(
                                    title = stringResource(R.string.studio_opt_dynamic_coloring),
                                    description = stringResource(R.string.studio_opt_dynamic_coloring_sub),
                                    checked = settingsState.playerDynamicColoring,
                                    onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_PLAYER_DYNAMIC_COLORING, it) },
                                )
                                StudioSwitchOptionRow(
                                    title = stringResource(R.string.studio_opt_expanded_deck),
                                    description = stringResource(R.string.studio_opt_expanded_deck_sub),
                                    checked = settingsState.flagshipBarExpanded,
                                    onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_FLAGSHIP_BAR_EXPANDED, it) },
                                )
                                StudioSwitchOptionRow(
                                    title = stringResource(R.string.studio_opt_output_pill),
                                    description = stringResource(R.string.studio_opt_output_pill_sub),
                                    checked = settingsState.flagshipShowOutputPill,
                                    onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_FLAGSHIP_SHOW_OUTPUT_PILL, it) },
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1C1C1E))
                        .border(0.6.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            studio.closeSheet()
                        },
                ) {
                    Text(
                        text = stringResource(R.string.done),
                        color = Color.White,
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioOptionRow(
    selected: Boolean,
    badge: String?,
    onClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) Color(0xFF1C1C1E) else Color(0xFF121214))
            .border(
                width = if (selected) 1.dp else 0.6.dp,
                color = if (selected) Color.White.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(18.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Column(modifier = Modifier.weight(1f), content = content)
        if (!badge.isNullOrBlank()) {
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) Color.White else Color.White.copy(alpha = 0.10f))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            ) {
                Text(
                    text = badge,
                    color = if (selected) Color.Black else Color.White.copy(alpha = 0.72f),
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    letterSpacing = 0.5.sp,
                )
            }
        }
    }
}

@Composable
private fun StudioSwitchOptionRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val view = LocalView.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF121214))
            .border(0.6.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
            .clickable {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onCheckedChange(!checked)
            }
            .padding(horizontal = 16.dp, vertical = 13.dp),
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
            Text(description, color = Color(0xFF98989F), fontFamily = SFProDisplay, fontSize = 12.sp)
        }
        AppleGlassSwitch(
            checked = checked,
            onCheckedChange = {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onCheckedChange(it)
            },
        )
    }
}
