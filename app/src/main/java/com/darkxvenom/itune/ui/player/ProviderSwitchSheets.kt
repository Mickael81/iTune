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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.darkxvenom.itune.R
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

private val SheetBg = Color(0xFF000000)
private val SheetGroup = Color(0xFF121214)
private val SheetSurface = Color(0xFF1C1C1E)
private val SheetMuted = Color(0xFF98989F)
private val SheetSectionLabel = Color(0xFF8E8E93)
private val SheetBorder = Color.White.copy(alpha = 0.14f)
private val SheetCardBorder = Color.White.copy(alpha = 0.08f)
private val SheetDivider = Color.White.copy(alpha = 0.08f)
private val AppleGreen = Color(0xFF30D158)
private val AppleRed = Color(0xFFFA2D48)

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
    val currentTrace = traces[track.id]
    val currentSourceName = currentTrace?.source.orEmpty()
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
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                )
                .padding(horizontal = 14.dp, vertical = 18.dp)
                .navigationBarsPadding(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .heightIn(max = 660.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(SheetBg)
                    .border(0.75.dp, SheetBorder, RoundedCornerShape(28.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {}
                    .padding(horizontal = 18.dp)
                    .padding(top = 10.dp, bottom = 18.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                AppleSheetGrabber()
                Spacer(Modifier.height(12.dp))
                AppleTrackPopupHeader(
                    artUrl = track.thumbnailUrl,
                    title = stringResource(R.string.more_switch_provider),
                    subtitle = listOfNotNull(
                        track.title.takeIf { it.isNotBlank() },
                        track.artists.takeIf { it.isNotBlank() },
                    ).joinToString(" • ").ifBlank { stringResource(R.string.provider_switch_live_sub) },
                    trailing = {
                        AppleHeaderCircleButton(
                            icon = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.provider_search_on_desc),
                            onClick = {
                                haptics.play(Haptic.Tap)
                                onOpenSearch()
                            },
                        )
                        Spacer(Modifier.width(8.dp))
                        AppleHeaderCircleButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.close),
                            onClick = {
                                haptics.play(Haptic.SheetClose)
                                onDismiss()
                            },
                        )
                    },
                )

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = SheetDivider, thickness = 0.5.dp)
                Spacer(Modifier.height(14.dp))

                SwitchStatusBanner(switchState)

                if (switchState is ProviderSwitchState.Working) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { ProviderSwitchManager.cancel() }) {
                            Text(stringResource(R.string.provider_cancel_switch), color = AppleRed, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                AppleSectionHeaderRow(
                    title = stringResource(R.string.provider_active_hdr),
                    trailing = if (providers.isNotEmpty()) stringResource(R.string.provider_ready_count, providers.size) else null,
                )

                if (providers.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(SheetGroup)
                            .border(0.6.dp, SheetCardBorder, RoundedCornerShape(18.dp))
                            .padding(16.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.provider_none_enabled),
                            color = SheetMuted,
                            fontFamily = SFProDisplay,
                            fontSize = 13.5.sp,
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(SheetGroup)
                            .border(0.6.dp, SheetCardBorder, RoundedCornerShape(18.dp)),
                    ) {
                        providers.forEachIndexed { index, source ->
                            val options = remember(source.configId, source.kind) {
                                ProviderSwitchManager.availableQualityOptions(source)
                            }
                            val activeLabel = selectedQuality[source.configId] ?: options.firstOrNull()?.first
                            val isCurrent = currentSourceName.contains(source.displayName, ignoreCase = true)
                            val isBusy = (switchState as? ProviderSwitchState.Working)?.providerId == source.configId

                            ProviderChoiceRow(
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
                            if (index < providers.lastIndex) {
                                HorizontalDivider(
                                    color = SheetDivider,
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(start = 66.dp),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    AppleSectionHeaderRow(title = stringResource(R.string.provider_manual_lookup_hdr))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(SheetGroup)
                            .border(0.6.dp, SheetCardBorder, RoundedCornerShape(18.dp))
                            .clickable {
                                haptics.play(Haptic.Tap)
                                onOpenSearch()
                            }
                            .padding(horizontal = 14.dp, vertical = 13.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SheetSurface),
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.more_search_song_provider),
                                color = Color.White,
                                fontFamily = SFProDisplay,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.5.sp,
                            )
                            Text(
                                text = stringResource(R.string.provider_pick_exact_sub),
                                color = SheetMuted,
                                fontFamily = SFProDisplay,
                                fontSize = 12.sp,
                            )
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = SheetMuted, modifier = Modifier.size(20.dp))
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
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                )
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 18.dp)
                .navigationBarsPadding(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 540.dp)
                    .fillMaxWidth()
                    .heightIn(max = 700.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(SheetBg)
                    .border(0.75.dp, SheetBorder, RoundedCornerShape(28.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {}
                    .padding(horizontal = 18.dp)
                    .padding(top = 10.dp, bottom = 18.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                AppleSheetGrabber()
                Spacer(Modifier.height(12.dp))
                AppleTrackPopupHeader(
                    artUrl = track.thumbnailUrl,
                    title = stringResource(R.string.provider_search_header),
                    subtitle = stringResource(R.string.provider_search_sub),
                    trailing = {
                        AppleHeaderCircleButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.close),
                            onClick = {
                                haptics.play(Haptic.SheetClose)
                                onDismiss()
                            },
                        )
                    },
                )

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = SheetDivider, thickness = 0.5.dp)
                Spacer(Modifier.height(12.dp))

                SwitchStatusBanner(switchState)

                if (providers.isNotEmpty()) {
                    AppleSectionHeaderRow(title = stringResource(R.string.provider_hdr))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        providers.forEach { source ->
                            val active = source.configId == selectedProviderId
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (active) Color.White else SheetSurface)
                                    .border(
                                        width = 0.6.dp,
                                        color = if (active) Color.White else SheetCardBorder,
                                        shape = RoundedCornerShape(50),
                                    )
                                    .clickable {
                                        haptics.play(Haptic.Tick)
                                        selectedProviderId = source.configId
                                    }
                                    .padding(horizontal = 13.dp),
                            ) {
                                Icon(
                                    imageVector = sourceIcon(source.kind),
                                    contentDescription = null,
                                    tint = if (active) Color.Black else Color.White.copy(alpha = 0.8f),
                                    modifier = Modifier.size(14.dp),
                                )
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
                }

                // Authentic iOS dark search field
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(SheetSurface)
                        .border(0.6.dp, SheetCardBorder, RoundedCornerShape(13.dp))
                        .padding(horizontal = 12.dp),
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = SheetMuted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = stringResource(R.string.provider_search_placeholder),
                                color = SheetMuted,
                                fontFamily = SFProDisplay,
                                fontSize = 14.sp,
                            )
                        }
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
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (query.isNotEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .clickable { query = "" },
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.ui_clear),
                                tint = Color.White,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                AppleSectionHeaderRow(
                    title = stringResource(R.string.provider_results_hdr),
                    trailing = when {
                        searching -> stringResource(R.string.provider_searching)
                        results.isNotEmpty() -> stringResource(R.string.provider_matches_count, results.size)
                        else -> null
                    },
                )

                when {
                    searching -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(SheetGroup)
                                .border(0.6.dp, SheetCardBorder, RoundedCornerShape(18.dp))
                                .padding(vertical = 30.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    results.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(SheetGroup)
                                .border(0.6.dp, SheetCardBorder, RoundedCornerShape(18.dp))
                                .padding(18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.provider_no_matches),
                                color = SheetMuted,
                                fontFamily = SFProDisplay,
                                fontSize = 13.5.sp,
                            )
                        }
                    }
                    else -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(SheetGroup)
                                .border(0.6.dp, SheetCardBorder, RoundedCornerShape(18.dp)),
                        ) {
                            results.forEachIndexed { idx, candidate ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            haptics.play(Haptic.Select)
                                            MusicPlayerState.switchCurrentTrackProvider(
                                                providerId = candidate.providerId,
                                                overrideTrackId = candidate.trackId,
                                                restartFromZero = false,
                                            )
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(SheetSurface)
                                            .border(0.5.dp, SheetCardBorder, RoundedCornerShape(9.dp)),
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
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = candidate.title,
                                            color = Color.White,
                                            fontFamily = SFProDisplay,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.5.sp,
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
                                    Spacer(Modifier.width(8.dp))
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(SheetSurface),
                                    ) {
                                        Icon(Icons.Rounded.SwapHoriz, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    }
                                }
                                if (idx < results.lastIndex) {
                                    HorizontalDivider(
                                        color = SheetDivider,
                                        thickness = 0.5.dp,
                                        modifier = Modifier.padding(start = 70.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppleSheetGrabber() {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 4.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.34f)),
        )
    }
}

@Composable
private fun AppleTrackPopupHeader(
    artUrl: String?,
    title: String,
    subtitle: String,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(SheetSurface)
                .border(0.6.dp, SheetCardBorder, RoundedCornerShape(11.dp)),
        ) {
            if (!artUrl.isNullOrBlank()) {
                AsyncImage(
                    model = artUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(46.dp),
                )
            } else {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = SheetMuted, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontFamily = SFProDisplay,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                letterSpacing = (-0.3).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = SheetMuted,
                fontFamily = SFProDisplay,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) { trailing() }
    }
}

@Composable
private fun AppleHeaderCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(SheetSurface)
            .border(0.5.dp, Color.White.copy(alpha = 0.10f), CircleShape)
            .clickable(onClick = onClick),
    ) {
        Icon(icon, contentDescription = contentDescription, tint = Color.White, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun AppleSectionHeaderRow(
    title: String,
    trailing: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = SheetSectionLabel,
            fontFamily = SFProDisplay,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 0.6.sp,
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                color = SheetMuted,
                fontFamily = SFProDisplay,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
            )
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
                .background(SheetGroup)
                .border(0.6.dp, SheetCardBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            when (state) {
                is ProviderSwitchState.Working -> {
                    Text(
                        text = stringResource(R.string.provider_switching_to, state.providerName),
                        color = Color.White,
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                    )
                    Text(
                        text = stringResource(R.string.provider_attempt_of, state.attempt, state.totalAttempts),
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
                        text = stringResource(R.string.provider_now_playing_from, state.providerName),
                        color = AppleGreen,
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
                        text = stringResource(R.string.provider_could_not_switch, state.providerName),
                        color = AppleRed,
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

private fun sourceIcon(kind: SourceKind): ImageVector = when (kind) {
    SourceKind.HIRES -> Icons.Rounded.GraphicEq
    SourceKind.YOUTUBE -> Icons.Rounded.Public
    SourceKind.ADDON, SourceKind.CUSTOM_MODULE, SourceKind.MODULE -> Icons.Rounded.Extension
    else -> Icons.Rounded.MusicNote
}

@Composable
private fun ProviderChoiceRow(
    source: MusicSource,
    isCurrent: Boolean,
    busy: Boolean,
    options: List<String>,
    selectedOption: String?,
    onSelect: (String?) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !busy) { onSelect(null) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(SheetSurface)
                    .border(0.5.dp, if (isCurrent) AppleGreen.copy(alpha = 0.45f) else SheetCardBorder, RoundedCornerShape(11.dp)),
            ) {
                Icon(
                    imageVector = sourceIcon(source.kind),
                    contentDescription = null,
                    tint = if (isCurrent) AppleGreen else Color.White,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = source.displayName,
                    color = Color.White,
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(if (isCurrent) R.string.provider_active_source else R.string.provider_tap_switch_live),
                    color = if (isCurrent) AppleGreen else SheetMuted,
                    fontFamily = SFProDisplay,
                    fontSize = 12.sp,
                )
            }
            if (busy) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            } else if (isCurrent) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(AppleGreen.copy(alpha = 0.14f))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = AppleGreen, modifier = Modifier.size(13.dp))
                    Text(
                        text = stringResource(R.string.provider_active_badge),
                        color = AppleGreen,
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                    )
                }
            } else {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = SheetMuted, modifier = Modifier.size(20.dp))
            }
        }
        if (options.size > 1) {
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .padding(start = 52.dp)
                    .horizontalScroll(rememberScrollState()),
            ) {
                options.forEach { label ->
                    val selected = label == selectedOption
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(27.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) Color.White else SheetSurface)
                            .border(0.5.dp, if (selected) Color.White else SheetCardBorder, RoundedCornerShape(50))
                            .clickable(enabled = !busy) { onSelect(label) }
                            .padding(horizontal = 11.dp),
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
