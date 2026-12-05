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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size as CoilSize
import com.darkxvenom.itune.R
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.backend.highQualityThumbnail
import com.darkxvenom.itune.ui.artist.components.ExplicitBadge
import com.darkxvenom.itune.ui.artist.components.backdrop.Backdrop
import com.darkxvenom.itune.ui.artist.components.liquidGlass
import com.darkxvenom.itune.ui.player.SFProDisplay

internal val FlagshipMiniHeight = 58.dp
internal val FlagshipMiniHorizontalMargin = 14.dp
internal val FlagshipMiniCornerRadius = 29.dp
internal val FlagshipMiniArtSize = 42.dp
internal val FlagshipMiniArtRadius = 11.dp

/**
 * Flagship Player's own frosted floating mini player bar docked above Home navigation bar.
 * Morphs smoothly 1:1 into [FlagshipPlayerScreen] when expanded and back when minimized.
 */
@Composable
fun FlagshipMiniPlayerBar(
    track: MusicTrack,
    isPlaying: Boolean,
    isLoading: Boolean,
    showEmptyPlaceholder: Boolean,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit,
    onClick: () -> Unit,
    liquidGlassBackdrop: Backdrop? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val artUrl = track.thumbnailUrl?.highQualityThumbnail() ?: track.thumbnailUrl
    val ambient = rememberFlagshipAmbientColors()
    FollowArtworkAmbient(ambient, artUrl)

    val duration = MusicPlayerState.durationMs.coerceAtLeast(1L)
    val progressFrac = (MusicPlayerState.positionMs.toFloat() / duration).coerceIn(0f, 1f)
    val playbackState = MusicPlayerState.playbackState

    val pillShape = RoundedCornerShape(FlagshipMiniCornerRadius)
    val seamTint = ambient.seam()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = FlagshipMiniHorizontalMargin)
            .height(FlagshipMiniHeight)
            .then(
                if (liquidGlassBackdrop != null) {
                    Modifier.liquidGlass(CircleShape, backdropOverride = liquidGlassBackdrop)
                } else {
                    Modifier
                        .shadow(
                            elevation = 18.dp,
                            shape = pillShape,
                            ambientColor = Color.Black.copy(alpha = 0.6f),
                            spotColor = Color.Black.copy(alpha = 0.6f),
                        )
                        .clip(pillShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xE816161B),
                                    seamTint.copy(alpha = 0.34f),
                                    Color(0xE8141418),
                                ),
                            ),
                        )
                        .border(0.75.dp, Color.White.copy(alpha = 0.14f), pillShape)
                },
            )
            .clickable(enabled = !showEmptyPlaceholder, onClick = onClick),
    ) {
        if (!showEmptyPlaceholder) {
            // Subtle glossy top highlight inside the frosted capsule
            Canvas(Modifier.fillMaxSize()) {
                drawRect(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.08f),
                        0.45f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.18f),
                    ),
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 8.dp, end = 10.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(FlagshipMiniArtSize)
                        .clip(RoundedCornerShape(FlagshipMiniArtRadius))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(FlagshipMiniArtRadius)),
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
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_itune_waves),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                Brush.horizontalGradient(
                                    0f to Color.Black,
                                    0.86f to Color.Black,
                                    1f to Color.Transparent,
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                        },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = track.title.ifBlank { "No Title" },
                            color = Color.White,
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (track.isExplicit) {
                            Spacer(Modifier.width(5.dp))
                            ExplicitBadge(color = Color.White.copy(alpha = 0.72f))
                        }
                    }
                    val subtitle = listOfNotNull(
                        track.artists.takeIf { it.isNotBlank() },
                        track.album?.takeIf { it.isNotBlank() },
                    ).joinToString(" — ")
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            color = Color.White.copy(alpha = 0.68f),
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.Normal,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                        )
                    }
                }

                Spacer(Modifier.width(4.dp))

                MiniTransportIconButton(onClick = onPlayPauseClick) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color.White,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        val iconRes = when {
                            playbackState == Player.STATE_ENDED -> R.drawable.replay
                            isPlaying -> R.drawable.pause
                            else -> R.drawable.play
                        }
                        AnimatedContent(
                            targetState = iconRes,
                            transitionSpec = {
                                (fadeIn(tween(140)) + scaleIn(initialScale = 0.72f, animationSpec = tween(140)))
                                    .togetherWith(fadeOut(tween(110)) + scaleOut(targetScale = 0.72f, animationSpec = tween(110)))
                            },
                            label = "flagshipMiniPlayState",
                        ) { targetRes ->
                            Icon(
                                painter = painterResource(targetRes),
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                }

                MiniTransportIconButton(onClick = onNextClick) {
                    Icon(
                        painter = painterResource(R.drawable.skip_next),
                        contentDescription = "Next",
                        tint = Color.White,
                        modifier = Modifier.size(width = 24.dp, height = 16.dp),
                    )
                }
            }

            // Sleek hairline progress bar anchored to the bottom of the Flagship pill
            Canvas(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .height(2.dp),
            ) {
                drawRect(Color.White.copy(alpha = 0.14f), size = Size(size.width, 1.5f))
                if (progressFrac > 0f) {
                    drawRect(
                        Color.White.copy(alpha = 0.78f),
                        topLeft = Offset.Zero,
                        size = Size(size.width * progressFrac, 1.5f),
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniTransportIconButton(
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.82f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 460f),
        label = "miniIconScale",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .background(if (pressed) Color.White.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        content()
    }
}
