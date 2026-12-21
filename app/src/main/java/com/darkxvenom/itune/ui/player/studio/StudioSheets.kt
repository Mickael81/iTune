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
                    StudioSheet.CONTROLS -> "Playback Controls"
                    StudioSheet.SEEKBAR -> "Seek Bar Style"
                    StudioSheet.END_TIME -> "Time Display"
                    StudioSheet.MENU_SLOT -> {
                        if (studio.sheetMenuSlot == FlagshipMenuLayout.SideSlot) "Side Action Button"
                        else "Action Button ${studio.sheetMenuSlot + 1}"
                    }
                    StudioSheet.COVER_OPTIONS -> "Player & Artwork"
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
                    text = "Tap an option to apply it live",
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
                                val currentStyle = SeekBarStyle.fromPref(settingsState.flagshipSeekBarStyle)
                                SeekBarStyle.entries.forEach { styleOption ->
                                    val isSelected = currentStyle == styleOption
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = styleOption.displayName,
                                            color = Color.White.copy(alpha = 0.72f),
                                            fontFamily = SFProDisplay,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.padding(start = 4.dp),
                                        )
                                        StudioOptionRow(
                                            selected = isSelected,
                                            badge = if (isSelected) "SELECTED" else null,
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
                                val currentTransport = settingsState.flagshipTransportLayout
                                StudioOptionRow(
                                    selected = currentTransport == SettingsStore.FLAGSHIP_TRANSPORT_THREE,
                                    badge = if (currentTransport == SettingsStore.FLAGSHIP_TRANSPORT_THREE) "SELECTED" else null,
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
                                            text = "Back, play, next",
                                            color = Color.White,
                                            fontFamily = SFProDisplay,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp,
                                        )
                                        Text(
                                            text = "Three big buttons, nothing round them",
                                            color = Color.White.copy(alpha = 0.55f),
                                            fontFamily = SFProDisplay,
                                            fontSize = 12.sp,
                                        )
                                    }
                                }

                                StudioOptionRow(
                                    selected = currentTransport == SettingsStore.FLAGSHIP_TRANSPORT_TEN_SEC,
                                    badge = if (currentTransport == SettingsStore.FLAGSHIP_TRANSPORT_TEN_SEC) "SELECTED" else null,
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
                                            text = "With 10 second skips",
                                            color = Color.White,
                                            fontFamily = SFProDisplay,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp,
                                        )
                                        Text(
                                            text = "Jump 10 seconds either way, play in a circle",
                                            color = Color.White.copy(alpha = 0.55f),
                                            fontFamily = SFProDisplay,
                                            fontSize = 12.sp,
                                        )
                                    }
                                }

                                StudioOptionRow(
                                    selected = currentTransport == SettingsStore.FLAGSHIP_TRANSPORT_QUEUE_REPEAT,
                                    badge = if (currentTransport == SettingsStore.FLAGSHIP_TRANSPORT_QUEUE_REPEAT) "SELECTED" else null,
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
                                            text = "With queue and repeat",
                                            color = Color.White,
                                            fontFamily = SFProDisplay,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp,
                                        )
                                        Text(
                                            text = "Queue and repeat on the outside, play in a circle",
                                            color = Color.White.copy(alpha = 0.55f),
                                            fontFamily = SFProDisplay,
                                            fontSize = 12.sp,
                                        )
                                    }
                                }
                            }

                            StudioSheet.END_TIME -> {
                                val endMode = settingsState.flagshipEndTimestamp
                                StudioOptionRow(
                                    selected = !endMode,
                                    badge = if (!endMode) "SELECTED" else null,
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        SettingsStore.setBoolean(context, SettingsStore.KEY_FLAGSHIP_END_TIMESTAMP, false)
                                    },
                                ) {
                                    Column {
                                        Text("Time left (-2:08)", color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                        Text("Showing the time left for this song", color = Color.White.copy(alpha = 0.55f), fontFamily = SFProDisplay, fontSize = 12.sp)
                                    }
                                }
                                StudioOptionRow(
                                    selected = endMode,
                                    badge = if (endMode) "SELECTED" else null,
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        SettingsStore.setBoolean(context, SettingsStore.KEY_FLAGSHIP_END_TIMESTAMP, true)
                                    },
                                ) {
                                    Column {
                                        Text("End time (3:40)", color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                        Text("Showing the end / total duration for this song", color = Color.White.copy(alpha = 0.55f), fontFamily = SFProDisplay, fontSize = 12.sp)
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
                                    StudioOptionRow(
                                        selected = isSelected,
                                        badge = when {
                                            isSelected -> "SELECTED"
                                            swaps -> "SWAPS"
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
                                                contentDescription = action.label,
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp),
                                            )
                                            Text(
                                                text = action.label,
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
                                    title = "Animated artwork",
                                    description = "Play animated covers and Canvas artwork on player",
                                    checked = settingsState.animatedArtwork,
                                    onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_ANIMATED_ARTWORK, it) },
                                )
                                StudioSwitchOptionRow(
                                    title = "Prioritize Spotify Canvas",
                                    description = "Prefer vertical Canvas loop when available",
                                    checked = settingsState.prioritizeSpotifyCanvas,
                                    onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_PRIORITIZE_SPOTIFY_CANVAS, it) },
                                )
                                StudioSwitchOptionRow(
                                    title = "Dynamic coloring",
                                    description = "Adapt Ambient Frost glow to song artwork",
                                    checked = settingsState.playerDynamicColoring,
                                    onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_PLAYER_DYNAMIC_COLORING, it) },
                                )
                                StudioSwitchOptionRow(
                                    title = "Expanded card deck",
                                    description = "Give lyrics & queue cards extra breathing room",
                                    checked = settingsState.flagshipBarExpanded,
                                    onCheckedChange = { SettingsStore.setBoolean(context, SettingsStore.KEY_FLAGSHIP_BAR_EXPANDED, it) },
                                )
                                StudioSwitchOptionRow(
                                    title = "Show audio output pill",
                                    description = "Show active speaker or headphones button in Volume bar",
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
                        text = "Done",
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
                    .background(if (badge == "SELECTED") Color.White else Color.White.copy(alpha = 0.10f))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            ) {
                Text(
                    text = badge,
                    color = if (badge == "SELECTED") Color.Black else Color.White.copy(alpha = 0.72f),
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
