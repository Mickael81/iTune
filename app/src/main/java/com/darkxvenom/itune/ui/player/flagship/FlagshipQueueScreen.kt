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

package com.darkxvenom.itune.ui.player.flagship

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size as CoilSize
import com.darkxvenom.itune.R
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.backend.highQualityThumbnail
import com.darkxvenom.itune.ui.components.AnimatedEqualizer
import com.darkxvenom.itune.ui.player.SFProDisplay
import kotlin.math.roundToInt

private val QueueRowHeight = 64.dp
private val QueueArtSize = 46.dp
private val QueueHorizontalMargin = 28.dp
private val HeaderTopMargin = 26.dp

/**
 * Flagship Player's own dedicated Queue Screen with:
 * - History, Now Playing, and Up Next sections synced live with [MusicPlayerState.queue]
 * - Drag-to-reorder upcoming tracks using [MusicPlayerState.moveUpcomingTrack]
 * - Play Next, Remove Track, and Clear Up Next actions
 * - Top and bottom soft edge fades melting smoothly behind the Morphing Header and Seek Bar
 */
@Composable
internal fun FlagshipQueueScreen(
    currentTrack: MusicTrack,
    isPlaying: Boolean,
    contentBottomInset: Dp,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val queue = MusicPlayerState.queue.toList()
    val currentIndex = MusicPlayerState.queueIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0))

    val historyTracks = remember(queue, currentIndex) {
        if (currentIndex > 0 && queue.isNotEmpty()) queue.subList(0, currentIndex) else emptyList()
    }
    val upcomingTracks = remember(queue, currentIndex) {
        if (currentIndex in 0 until queue.size - 1) queue.subList(currentIndex + 1, queue.size) else emptyList()
    }

    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = if (historyTracks.isNotEmpty()) historyTracks.size + 1 else 0,
    )
    var draggingUpcomingIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    val rowHeightPx = with(density) { QueueRowHeight.toPx() }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Column(modifier = modifier.fillMaxSize()) {
        // Header spacer matching MorphingCover & MorphingSongInfo header band
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = statusTop + HeaderTopMargin, start = QueueHorizontalMargin, end = QueueHorizontalMargin, bottom = 10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onClose() },
            )
            Spacer(Modifier.weight(1f))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable { onClose() },
            ) {
                Icon(
                    painter = painterResource(R.drawable.close),
                    contentDescription = "Close Queue",
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 6.dp, bottom = 150.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(bottom = contentBottomInset)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.05f to Color.Black,
                            0.84f to Color.Black,
                            1f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
        ) {
            if (historyTracks.isNotEmpty()) {
                item(key = "hdr_history") {
                    FlagshipQueueSectionHeader(
                        title = "History",
                        subtitle = "${historyTracks.size} played",
                    )
                }
                itemsIndexed(
                    items = historyTracks,
                    key = { idx, t -> "hist_${idx}_${t.id}" },
                ) { _, item ->
                    FlagshipQueueTrackRow(
                        track = item,
                        dimmed = true,
                        nowPlaying = false,
                        isPlaying = false,
                        isDragging = false,
                        translationY = 0f,
                        onClick = { MusicPlayerState.play(item, null) },
                        trailing = null,
                    )
                }
            }

            item(key = "hdr_now") {
                FlagshipQueueSectionHeader(title = "Now Playing")
            }
            item(key = "now_playing_${currentTrack.id}") {
                FlagshipQueueTrackRow(
                    track = currentTrack,
                    dimmed = false,
                    nowPlaying = true,
                    isPlaying = isPlaying,
                    isDragging = false,
                    translationY = 0f,
                    onClick = { MusicPlayerState.togglePlayPause() },
                    trailing = {
                        if (currentTrack.duration.isNotBlank()) {
                            Text(
                                text = currentTrack.duration,
                                color = Color.White.copy(alpha = 0.6f),
                                fontFamily = SFProDisplay,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(end = 6.dp),
                            )
                        }
                    },
                )
            }

            item(key = "hdr_up_next") {
                FlagshipQueueSectionHeader(
                    title = "Next in Queue",
                    subtitle = if (upcomingTracks.isEmpty()) "Queue is empty" else "${upcomingTracks.size} tracks • Long-press to reorder",
                    actionLabel = if (upcomingTracks.isNotEmpty()) "Clear" else null,
                    onAction = if (upcomingTracks.isNotEmpty()) {
                        {
                            for (removeIdx in queue.lastIndex downTo currentIndex + 1) {
                                MusicPlayerState.removeFromQueue(removeIdx)
                            }
                        }
                    } else null,
                )
            }

            if (upcomingTracks.isEmpty()) {
                item(key = "empty_up_next") {
                    Text(
                        text = "Add songs or enable Infinite Queue for continuous playback.",
                        color = Color.White.copy(alpha = 0.5f),
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = QueueHorizontalMargin, vertical = 12.dp),
                    )
                }
            } else {
                itemsIndexed(
                    items = upcomingTracks,
                    key = { idx, t -> "up_${idx}_${t.id}" },
                ) { upcomingIdx, item ->
                    val actualQueueIndex = currentIndex + 1 + upcomingIdx
                    val isDragging = draggingUpcomingIndex == upcomingIdx
                    val localDragModifier = Modifier.pointerInput(upcomingTracks.size, upcomingIdx) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                draggingUpcomingIndex = upcomingIdx
                                dragOffsetPx = 0f
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragOffsetPx += dragAmount.y
                                val stepsMoved = (dragOffsetPx / rowHeightPx).roundToInt()
                                if (stepsMoved != 0) {
                                    val target = (draggingUpcomingIndex + stepsMoved)
                                        .coerceIn(0, (MusicPlayerState.queue.size - MusicPlayerState.queueIndex - 2).coerceAtLeast(0))
                                    if (target != draggingUpcomingIndex && draggingUpcomingIndex >= 0) {
                                        MusicPlayerState.moveUpcomingTrack(draggingUpcomingIndex, target)
                                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        dragOffsetPx -= (target - draggingUpcomingIndex) * rowHeightPx
                                        draggingUpcomingIndex = target
                                    }
                                }
                            },
                            onDragEnd = {
                                draggingUpcomingIndex = -1
                                dragOffsetPx = 0f
                            },
                            onDragCancel = {
                                draggingUpcomingIndex = -1
                                dragOffsetPx = 0f
                            },
                        )
                    }

                    FlagshipQueueTrackRow(
                        track = item,
                        dimmed = false,
                        nowPlaying = false,
                        isPlaying = false,
                        isDragging = isDragging,
                        translationY = if (isDragging) dragOffsetPx else 0f,
                        onClick = { MusicPlayerState.play(item, null) },
                        modifier = localDragModifier.then(if (isDragging) Modifier.zIndex(5f) else Modifier),
                        trailing = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (upcomingIdx > 0) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.09f))
                                            .clickable {
                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                MusicPlayerState.moveUpcomingTrack(upcomingIdx, 0)
                                            },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.VerticalAlignTop,
                                            contentDescription = "Play Next",
                                            tint = Color.White.copy(alpha = 0.85f),
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.09f))
                                        .clickable {
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            MusicPlayerState.removeFromQueue(actualQueueIndex)
                                        },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove",
                                        tint = Color.White.copy(alpha = 0.78f),
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.DragHandle,
                                    contentDescription = "Reorder",
                                    tint = Color.White.copy(alpha = 0.45f),
                                    modifier = Modifier
                                        .padding(start = 4.dp)
                                        .size(20.dp),
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun FlagshipQueueSectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = QueueHorizontalMargin, end = QueueHorizontalMargin, top = 16.dp, bottom = 8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontFamily = SFProDisplay,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.58f),
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                color = Color.White.copy(alpha = 0.9f),
                fontFamily = SFProDisplay,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }
    }
}

@Composable
private fun FlagshipQueueTrackRow(
    track: MusicTrack,
    dimmed: Boolean,
    nowPlaying: Boolean,
    isPlaying: Boolean,
    isDragging: Boolean,
    translationY: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)?,
) {
    val context = LocalContext.current
    val artUrl = track.thumbnailUrl?.highQualityThumbnail() ?: track.thumbnailUrl
    val rowScale by animateFloatAsState(
        targetValue = if (isDragging) 1.03f else 1f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
        label = "queueRowScale",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(QueueRowHeight)
            .padding(horizontal = 18.dp)
            .graphicsLayer {
                this.translationY = translationY
                scaleX = rowScale
                scaleY = rowScale
                alpha = if (dimmed) 0.55f else 1f
            }
            .clip(RoundedCornerShape(14.dp))
            .background(
                when {
                    isDragging -> Color.White.copy(alpha = 0.16f)
                    nowPlaying -> Color.White.copy(alpha = 0.09f)
                    else -> Color.Transparent
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(QueueArtSize)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.08f)),
        ) {
            if (!artUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(artUrl)
                        .size(CoilSize(160, 160))
                        .crossfade(true)
                        .build(),
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (nowPlaying) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.44f)),
                ) {
                    AnimatedEqualizer(
                        isPlaying = isPlaying,
                        color = Color.White,
                        size = 18.dp,
                    )
                }
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title.ifBlank { "No Title" },
                color = Color.White,
                fontFamily = SFProDisplay,
                fontWeight = if (nowPlaying) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (track.artists.isNotBlank()) {
                Text(
                    text = track.artists,
                    color = Color.White.copy(alpha = 0.65f),
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.Normal,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}
