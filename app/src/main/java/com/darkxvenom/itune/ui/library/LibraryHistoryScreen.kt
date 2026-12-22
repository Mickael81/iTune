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

package com.darkxvenom.itune.ui.library

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darkxvenom.itune.R
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.data.auth.GoogleAuthStore
import com.darkxvenom.itune.data.auth.YouTubeLibrarySyncManager
import com.darkxvenom.itune.data.library.LibraryDestination
import com.darkxvenom.itune.data.library.LibraryStore
import com.darkxvenom.itune.data.library.SavedSongMetadata
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.data.spotify.SpotifyHomeRepository
import com.darkxvenom.itune.data.model.Song
import com.darkxvenom.itune.data.model.toMusicTrack
import com.darkxvenom.itune.ui.artist.components.SongRow
import com.darkxvenom.itune.ui.artist.icons.ITubeIcons
import com.darkxvenom.itune.ui.artist.icons.SfIcons
import com.darkxvenom.itune.ui.theme.AppleMusicRed
import com.darkxvenom.itune.ui.theme.AppleTextSecondary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class HistoryFilterTab(@param:androidx.annotation.StringRes val labelRes: Int) {
    ALL(R.string.ui_all),
    LOCAL(R.string.lib_history_recent_plays),
    YOUTUBE(R.string.youtube_music),
    SPOTIFY(R.string.ui_spotify),
}
// Originally created by DxV Studio ~~ Dark | Credits: DxV Studio, AirBeats, Dark — Licensed under GPL-3.0.

@Composable
fun LibraryHistoryScreen(
    controller: LibraryHostController,
    hasMiniPlayer: Boolean,
    onBack: () -> Unit,
    onExploreClick: () -> Unit,
) {
    val context = LocalContext.current
    val recentMeta by LibraryStore.recentSongs.collectAsStateWithLifecycle()
    val ytmHistoryMeta by LibraryStore.ytmHistorySongs.collectAsStateWithLifecycle()
    val ytAccount by GoogleAuthStore.state.collectAsStateWithLifecycle()
    val query = controller.searchQuery

    var selectedTab by remember { mutableStateOf(HistoryFilterTab.ALL) }
    val spotifyLinked = SettingsStore.state.collectAsStateWithLifecycle().value.spotifySpdcToken.isNotBlank()
    val spotifyLocal by LibraryStore.spotifyHistory.collectAsStateWithLifecycle()
    var spotifyRemote by remember { mutableStateOf<List<SavedSongMetadata>>(emptyList()) }
    val spotifyMeta = remember(spotifyLocal, spotifyRemote, spotifyLinked) {
        if (!spotifyLinked) emptyList() else {
            val seen = LinkedHashSet<String>()
            (spotifyLocal + spotifyRemote).sortedByDescending { it.addedAtMs }.filter { seen.add(it.id) }
        }
    }
    LaunchedEffect(spotifyLinked) {
        spotifyRemote = if (spotifyLinked) runCatching { SpotifyHomeRepository.history() }.getOrDefault(emptyList()) else emptyList()
        if (!spotifyLinked && selectedTab == HistoryFilterTab.SPOTIFY) selectedTab = HistoryFilterTab.ALL
    }
    var isSyncingYtm by remember { mutableStateOf(false) }

    LaunchedEffect(ytAccount.isSignedIn, ytAccount.activeSessionKey) {
        if (ytAccount.isSignedIn) {
            isSyncingYtm = true
            runCatching {
                YouTubeLibrarySyncManager.syncHistory(context)
            }
            isSyncingYtm = false
        }
    }

    // Filter metadata according to selected tab
    val displayedMeta = remember(recentMeta, ytmHistoryMeta, spotifyMeta, selectedTab, ytAccount.isSignedIn, spotifyLinked) {
        when {
            spotifyLinked && selectedTab == HistoryFilterTab.SPOTIFY -> spotifyMeta
            !ytAccount.isSignedIn && !spotifyLinked -> recentMeta
            !ytAccount.isSignedIn && selectedTab == HistoryFilterTab.ALL -> {
                val seen = LinkedHashSet<String>()
                buildList {
                    recentMeta.forEach { if (seen.add(it.id)) add(it) }
                    spotifyMeta.forEach { if (seen.add(it.id)) add(it) }
                }
            }
            !ytAccount.isSignedIn -> recentMeta
            selectedTab == HistoryFilterTab.LOCAL -> recentMeta
            selectedTab == HistoryFilterTab.YOUTUBE -> ytmHistoryMeta
            else -> {
                // Unified merge with local first, then remote history
                val seen = LinkedHashSet<String>()
                buildList {
                    recentMeta.forEach { if (seen.add(it.id)) add(it) }
                    ytmHistoryMeta.forEach { if (seen.add(it.id)) add(it) }
                    spotifyMeta.forEach { if (seen.add(it.id)) add(it) }
                }
            }
        }
    }

    val visibleMeta = remember(displayedMeta, query) {
        if (query.isBlank()) displayedMeta else displayedMeta.filter { m ->
            m.title.contains(query, ignoreCase = true) ||
                m.artists.contains(query, ignoreCase = true) ||
                m.album?.contains(query, ignoreCase = true) == true
        }
    }

    val visibleSongs = remember(visibleMeta) {
        visibleMeta.map { meta ->
            val timeText = formatHistoryTime(context, meta.addedAtMs)
            val sub = if (timeText.isNotBlank()) "${meta.artists} • $timeText" else meta.artists
            val durText = if (meta.durationSec > 0L) {
                val m = meta.durationSec / 60L
                val s = meta.durationSec % 60L
                "%d:%02d".format(m, s)
            } else null
            Song(
                videoId = meta.id,
                title = meta.title,
                artist = sub,
                albumName = meta.album,
                thumbnailUrl = meta.thumbnailUrl,
                durationText = durText,
                isExplicit = meta.isExplicit,
            )
        }
    }

    val backdropArts = remember(displayedMeta) {
        displayedMeta.mapNotNull { it.thumbnailUrl.ifBlank { null } }.distinct().take(4)
    }

    val listState = controller.listStates.getOrPut(LibraryDestination.HISTORY) { LazyListState() }
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 140
        }
    }
    val currentSongId = MusicPlayerState.currentTrack?.id
    val isPlaying = MusicPlayerState.isPlaying

    LibraryFrostedScreenScaffold(
        controller = controller,
        artworkUrls = backdropArts,
        scrolledTitle = stringResource(R.string.ui_history),
        isScrolled = isScrolled,
        hasMiniPlayer = hasMiniPlayer,
        fallbackAccent = AppleMusicRed,
        onBack = onBack,
        topBarActions = {
            LibraryTopBarActionButtons(
                controller = controller,
                showSort = false,
                onMoreClick = {
                    controller.openTopMenu(
                        LibraryTopMenuRequest(
                            destination = LibraryDestination.HISTORY,
                            songs = visibleSongs,
                            stationLabel = context.getString(R.string.ui_history),
                            showSort = false,
                        ),
                    )
                },
            )
        },
    ) { contentPadding ->
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding() + 8.dp,
                bottom = contentPadding.calculateBottomPadding(),
            ),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "history_header") {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp)) {
                        Text(
                            text = stringResource(R.string.ui_history),
                            color = Color.White,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.6).sp,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (ytAccount.isSignedIn) {
                                if (isSyncingYtm) stringResource(R.string.lib_history_syncing)
                                else stringResource(R.string.lib_history_tracks_ytm, displayedMeta.size)
                            } else {
                                stringResource(R.string.lib_history_tracks_local, displayedMeta.size)
                            },
                            color = Color.White.copy(alpha = 0.64f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    LibraryFilterBar(
                        visible = controller.searchOpen,
                        query = query,
                        onQueryChange = { controller.searchQuery = it },
                        onClose = controller::toggleSearch,
                        autoFocus = controller.focusSearchNext,
                        onFocused = { controller.focusSearchNext = false },
                        placeholder = stringResource(R.string.lib_history_filter_hint),
                    )

                    // Tab Selector if signed in to Google/YouTube Music
                    if (ytAccount.isSignedIn || spotifyLinked) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .padding(2.5.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            HistoryFilterTab.values().filter {
                                (it != HistoryFilterTab.YOUTUBE || ytAccount.isSignedIn) &&
                                    (it != HistoryFilterTab.SPOTIFY || spotifyLinked)
                            }.forEach { tab ->
                                val isSelected = selectedTab == tab
                                val bg by animateColorAsState(
                                    targetValue = if (isSelected) AppleMusicRed else Color.Transparent,
                                    label = "HistoryTabBg"
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(bg)
                                        .clickable { selectedTab = tab }
                                        .padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        color = if (isSelected) Color.White else AppleTextSecondary,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    if (visibleSongs.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            LibraryGlassPillButton(
                                icon = ITubeIcons.Play,
                                label = stringResource(R.string.play),
                                onClick = { controller.playSongs(visibleSongs, 0) },
                                filled = true,
                                height = 46.dp,
                                modifier = Modifier.weight(1f),
                            )
                            LibraryGlassPillButton(
                                icon = ITubeIcons.Shuffle,
                                label = stringResource(R.string.shuffle),
                                onClick = { controller.playSongs(visibleSongs, 0, shuffle = true) },
                                filled = false,
                                height = 46.dp,
                                modifier = Modifier.weight(1f),
                            )
                            LibraryGlassPillButton(
                                icon = SfIcons.Radio,
                                label = stringResource(R.string.ui_radio),
                                onClick = { controller.startRadioFromSongs(visibleSongs, context.getString(R.string.lib_history_station)) },
                                filled = false,
                                accentTint = AppleMusicRed,
                                height = 46.dp,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }

            if (displayedMeta.isEmpty()) {
                item(key = "history_empty") {
                    LibraryGlassEmptyCard(
                        icon = SfIcons.MusicNote,
                        title = stringResource(R.string.lib_no_history_yet),
                        subtitle = stringResource(R.string.lib_no_history_sub),
                        actionLabel = stringResource(R.string.lib_explore_music),
                        onAction = onExploreClick,
                    )
                }
            } else if (visibleMeta.isEmpty()) {
                item(key = "history_no_match") {
                    LibraryGlassEmptyCard(
                        icon = ITubeIcons.Search,
                        title = stringResource(R.string.lib_no_history_found),
                        subtitle = stringResource(R.string.lib_no_history_match, query),
                        actionLabel = stringResource(R.string.lib_clear_filter),
                        onAction = { controller.searchQuery = "" },
                    )
                }
            } else {
                itemsIndexed(
                    items = visibleSongs,
                    key = { idx, song -> "${song.videoId}_$idx" },
                ) { index, song ->
                    val isCurrent = song.videoId == currentSongId
                    SongRow(
                        song = song,
                        onClick = { controller.playSongs(visibleSongs, index) },
                        onLongPress = { controller.openSongMenu(song) },
                        onMore = { controller.openSongMenu(song) },
                        onSwipeToQueue = {
                            MusicPlayerState.playNext(song.toMusicTrack())
                            controller.showToast(context.getString(R.string.lib_toast_playing_next, song.title))
                        },
                        rowBackground = Color.Transparent,
                        subtitleColor = Color.White.copy(alpha = 0.64f),
                        isCurrent = isCurrent,
                        isPlaying = isPlaying,
                    )

                    if (index < visibleSongs.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 76.dp, end = 20.dp),
                            color = Color.White.copy(alpha = 0.08f),
                            thickness = 0.5.dp,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Formats a playback timestamp into a user-friendly human string.
 */
private fun formatHistoryTime(context: Context, timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    val now = System.currentTimeMillis()
    val diff = now - timestampMs
    if (diff < 60_000L) return context.getString(R.string.lib_just_now)
    if (diff < 3600_000L) return context.getString(R.string.lib_mins_ago, (diff / 60_000L).toInt())

    val calNow = Calendar.getInstance()
    val calThen = Calendar.getInstance().apply { timeInMillis = timestampMs }
    val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
    val formattedTime = timeFormat.format(Date(timestampMs))

    return if (calNow.get(Calendar.YEAR) == calThen.get(Calendar.YEAR)) {
        if (calNow.get(Calendar.DAY_OF_YEAR) == calThen.get(Calendar.DAY_OF_YEAR)) {
            context.getString(R.string.lib_today_time, formattedTime)
        } else if (calNow.get(Calendar.DAY_OF_YEAR) - calThen.get(Calendar.DAY_OF_YEAR) == 1) {
            context.getString(R.string.lib_yesterday_time, formattedTime)
        } else {
            val dateFormat = SimpleDateFormat("d MMM, h:mm a", Locale.getDefault())
            dateFormat.format(Date(timestampMs))
        }
    } else {
        val dateFormat = SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault())
        dateFormat.format(Date(timestampMs))
    }
}
