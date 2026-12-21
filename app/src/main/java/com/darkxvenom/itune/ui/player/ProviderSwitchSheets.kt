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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.darkxvenom.itune.audio.StreamTraceStore
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.backend.formatMusicDuration
import com.darkxvenom.itune.data.sources.MusicSource
import com.darkxvenom.itune.data.sources.ProviderSearchCandidate
import com.darkxvenom.itune.data.sources.ProviderSwitchManager
import com.darkxvenom.itune.data.sources.ProviderSwitchState
import com.darkxvenom.itune.data.sources.SourceKind
import com.darkxvenom.itune.data.sources.SourceRegistry
import com.darkxvenom.itune.ui.artist.haptics.Haptic
import com.darkxvenom.itune.ui.artist.haptics.rememberHaptics
import kotlinx.coroutines.delay

private val SheetBg = Color(0xFF16161A)
private val SheetCard = Color(0xFF232329)
private val SheetMuted = Color(0xFF9898A0)
private val SheetBorder = Color.White.copy(alpha = 0.10f)

@Composable
fun ForceProviderSheet(
    track: MusicTrack,
    onOpenSearch: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberHaptics()
    val switchState by ProviderSwitchManager.state.collectAsState()
    val configs by SourceRegistry.configs.collectAsState()
    val traces by StreamTraceStore.traces.collectAsState()
    val currentSourceName = traces[track.id]?.source.orEmpty()
    val providers = remember(configs) { ProviderSwitchManager.activeProviders() }
    val selectedQuality = remember { mutableStateMapOf<String, String>() }

    DisposableEffect(Unit) {
        onDispose { ProviderSwitchManager.acknowledge() }
    }

    LaunchedEffect(switchState) {
        if (switchState is ProviderSwitchState.Done) {
            haptics.play(Haptic.Confirm)
            delay(650)
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .navigationBarsPadding(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .heightIn(max = 640.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(SheetBg)
                    .border(1.dp, SheetBorder, RoundedCornerShape(28.dp))
                    .padding(horizontal = 18.dp, vertical = 18.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Switch Provider",
                            color = Color.White,
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                        )
                        Text(
                            text = "Switch '${track.title}' live without losing your spot",
                            color = SheetMuted,
                            fontFamily = SFProDisplay,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(SheetCard)
                            .clickable {
                                haptics.play(Haptic.Tap)
                                onOpenSearch()
                            },
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search on provider", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(SheetCard)
                            .clickable {
                                haptics.play(Haptic.SheetClose)
                                onDismiss()
                            },
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }

                Spacer(Modifier.height(14.dp))
                SwitchStatusBanner(switchState)

                if (switchState is ProviderSwitchState.Working) {
                    TextButton(onClick = { ProviderSwitchManager.cancel() }) {
                        Text("Cancel", color = Color.White.copy(alpha = 0.8f), fontFamily = SFProDisplay)
                    }
                }

                if (providers.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(SheetCard)
                            .padding(16.dp),
                    ) {
                        Text(
                            text = "No enabled streaming providers found. Enable one in Sources / Modules.",
                            color = SheetMuted,
                            fontFamily = SFProDisplay,
                            fontSize = 13.sp,
                        )
                    }
                } else {
                    providers.forEach { source ->
                        val options = remember(source.configId, source.kind) {
                            ProviderSwitchManager.availableQualityOptions(source)
                        }
                        val activeLabel = selectedQuality[source.configId] ?: options.firstOrNull()?.first
                        val isCurrent = currentSourceName.contains(source.displayName, ignoreCase = true)
                        val isBusy = (switchState as? ProviderSwitchState.Working)?.providerId == source.configId

                        ProviderChoiceCard(
                            source = source,
                            isCurrent = isCurrent,
                            busy = isBusy,
                            options = options.map { it.first },
                            selectedOption = activeLabel,
                            onSelect = { label ->
                                haptics.play(Haptic.Select)
                                if (label != null) selectedQuality[source.configId] = label
                                val chosenReq = options.firstOrNull { it.first == (label ?: activeLabel) }?.second
                                    ?: options.first().second
                                MusicPlayerState.switchCurrentTrackProvider(
                                    providerId = source.configId,
                                    request = chosenReq,
                                    restartFromZero = false,
                                )
                            },
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun ProviderSearchSheet(
    track: MusicTrack,
    onDismiss: () -> Unit,
) {
    val haptics = rememberHaptics()
    val keyboard = LocalSoftwareKeyboardController.current
    val configs by SourceRegistry.configs.collectAsState()
    val switchState by ProviderSwitchManager.state.collectAsState()
    val providers = remember(configs) { ProviderSwitchManager.activeProviders() }
    var selectedProviderId by remember(providers) { mutableStateOf(providers.firstOrNull()?.configId) }
    var query by remember(track.id) { mutableStateOf("${track.title} ${track.artists}".trim()) }
    var submittedQuery by remember(track.id) { mutableStateOf(query) }
    var retryTick by remember { mutableIntStateOf(0) }
    var searching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<ProviderSearchCandidate>>(emptyList()) }
    val cache = remember(track.id) { HashMap<Pair<String, String>, List<ProviderSearchCandidate>>() }

    DisposableEffect(Unit) {
        onDispose { ProviderSwitchManager.acknowledge() }
    }

    LaunchedEffect(switchState) {
        if (switchState is ProviderSwitchState.Done) {
            haptics.play(Haptic.Confirm)
            delay(500)
            onDismiss()
        }
    }

    LaunchedEffect(query) {
        delay(240)
        submittedQuery = query.trim()
    }

    LaunchedEffect(selectedProviderId, submittedQuery, retryTick) {
        val pid = selectedProviderId ?: run {
            results = emptyList()
            searching = false
            return@LaunchedEffect
        }
        val q = submittedQuery
        if (q.isBlank()) {
            results = emptyList()
            searching = false
            return@LaunchedEffect
        }
        val key = pid to q
        cache[key]?.let {
            results = it
            searching = false
            return@LaunchedEffect
        }
        searching = true
        val fetched = ProviderSwitchManager.searchOnProvider(pid, q, referenceTrack = track)
        if (fetched.isNotEmpty()) cache[key] = fetched
        results = fetched
        searching = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .navigationBarsPadding(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 540.dp)
                    .fillMaxWidth()
                    .heightIn(max = 680.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(SheetBg)
                    .border(1.dp, SheetBorder, RoundedCornerShape(28.dp))
                    .padding(horizontal = 18.dp, vertical = 18.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Search on Provider",
                            color = Color.White,
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                        )
                        Text(
                            text = "Pick an exact match to play immediately",
                            color = SheetMuted,
                            fontFamily = SFProDisplay,
                            fontSize = 12.5.sp,
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(SheetCard)
                            .clickable {
                                haptics.play(Haptic.SheetClose)
                                onDismiss()
                            },
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }

                Spacer(Modifier.height(12.dp))
                SwitchStatusBanner(switchState)

                // Provider selector chips
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    providers.forEach { source ->
                        val active = source.configId == selectedProviderId
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (active) Color.White else SheetCard)
                                .clickable {
                                    haptics.play(Haptic.Tick)
                                    selectedProviderId = source.configId
                                }
                                .padding(horizontal = 14.dp),
                        ) {
                            Text(
                                text = source.displayName,
                                color = if (active) Color.Black else Color.White,
                                fontFamily = SFProDisplay,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Search field
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SheetCard)
                        .padding(horizontal = 12.dp),
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = SheetMuted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = Color.White,
                            fontFamily = SFProDisplay,
                            fontSize = 14.sp,
                        ),
                        cursorBrush = SolidColor(Color.White),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                submittedQuery = query.trim()
                                retryTick++
                                keyboard?.hide()
                            },
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    if (query.isNotEmpty()) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Clear",
                            tint = SheetMuted,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { query = "" },
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                when {
                    searching -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                    results.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(SheetCard)
                                .padding(16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "No matching songs found on this provider.",
                                color = SheetMuted,
                                fontFamily = SFProDisplay,
                                fontSize = 13.sp,
                            )
                        }
                    }
                    else -> {
                        results.forEach { candidate ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SheetCard)
                                    .clickable {
                                        haptics.play(Haptic.Select)
                                        MusicPlayerState.switchCurrentTrackProvider(
                                            providerId = candidate.providerId,
                                            overrideTrackId = candidate.trackId,
                                            restartFromZero = true,
                                        )
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White.copy(alpha = 0.08f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (!candidate.thumbnailUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = candidate.thumbnailUrl,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(44.dp),
                                        )
                                    } else {
                                        Icon(Icons.Rounded.MusicNote, null, tint = SheetMuted, modifier = Modifier.size(20.dp))
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = candidate.title,
                                        color = Color.White,
                                        fontFamily = SFProDisplay,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = buildString {
                                            append(candidate.artists.ifBlank { candidate.providerName })
                                            if (candidate.durationSec > 0L) {
                                                append(" • ")
                                                append(formatMusicDuration(candidate.durationSec))
                                            }
                                        },
                                        color = SheetMuted,
                                        fontFamily = SFProDisplay,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(Icons.Rounded.SwapHoriz, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SwitchStatusBanner(state: ProviderSwitchState) {
    AnimatedVisibility(
        visible = state !is ProviderSwitchState.Idle,
        enter = fadeIn(tween(180)) + expandVertically(tween(220)),
        exit = fadeOut(tween(150)) + shrinkVertically(tween(180)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(SheetCard)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            when (state) {
                is ProviderSwitchState.Working -> {
                    Text(
                        text = "Switching to ${state.providerName}...",
                        color = Color.White,
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                    )
                    Text(
                        text = "Attempt ${state.attempt} of ${state.totalAttempts}",
                        color = SheetMuted,
                        fontFamily = SFProDisplay,
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    val p by animateFloatAsState(
                        targetValue = (state.attempt.toFloat() / state.totalAttempts.coerceAtLeast(1)).coerceIn(0f, 1f),
                        label = "providerSwitchProgress",
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f)),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(p)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(Color.White),
                        )
                    }
                }
                is ProviderSwitchState.Done -> {
                    Text(
                        text = "Now playing from ${state.providerName}",
                        color = Color(0xFF30D158),
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                    )
                    Text(
                        text = state.qualitySummary,
                        color = SheetMuted,
                        fontFamily = SFProDisplay,
                        fontSize = 12.sp,
                    )
                }
                is ProviderSwitchState.Failed -> {
                    Text(
                        text = "Couldn't switch to ${state.providerName}",
                        color = Color(0xFFFF6961),
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                    )
                    Text(
                        text = state.reason,
                        color = SheetMuted,
                        fontFamily = SFProDisplay,
                        fontSize = 12.sp,
                    )
                }
                ProviderSwitchState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun ProviderChoiceCard(
    source: MusicSource,
    isCurrent: Boolean,
    busy: Boolean,
    options: List<String>,
    selectedOption: String?,
    onSelect: (String?) -> Unit,
) {
    val icon = when (source.kind) {
        SourceKind.HIRES -> Icons.Rounded.GraphicEq
        SourceKind.YOUTUBE -> Icons.Rounded.Public
        SourceKind.ADDON, SourceKind.CUSTOM_MODULE, SourceKind.MODULE -> Icons.Rounded.Extension
        else -> Icons.Rounded.MusicNote
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SheetCard)
            .clickable(enabled = !busy) { onSelect(null) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.08f)),
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = source.displayName,
                    color = Color.White,
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isCurrent) "Currently playing here" else "Tap to switch live",
                    color = if (isCurrent) Color(0xFF30D158) else SheetMuted,
                    fontFamily = SFProDisplay,
                    fontSize = 12.sp,
                )
            }
            if (busy) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            }
        }
        if (options.size > 1) {
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                options.forEach { label ->
                    val selected = label == selectedOption
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(28.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) Color.White else Color.White.copy(alpha = 0.08f))
                            .clickable(enabled = !busy) { onSelect(label) }
                            .padding(horizontal = 12.dp),
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color.Black else Color.White.copy(alpha = 0.85f),
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp,
                        )
                    }
                }
            }
        }
    }
}
