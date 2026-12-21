// Declarative bottom bar (Up Next cards, Lyrics/Queue pills, or Volume slider).

package com.darkxvenom.itune.ui.player.styles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.darkxvenom.itune.R
import com.darkxvenom.itune.modules.skin.BottomBarKind
import com.darkxvenom.itune.modules.skin.SkinBlock
import com.darkxvenom.itune.modules.skin.SkinGlassConfig
import com.darkxvenom.itune.ui.artist.components.LocalReduceDynamicBlur
import com.darkxvenom.itune.ui.artist.components.frostedBarGlass
import com.darkxvenom.itune.ui.theme.LookTheme

@Composable
internal fun SkinBottomBar(block: SkinBlock.BottomBar, context: SkinContext, modifier: Modifier) {
    val interactive = LocalStyleInteractive.current
    fun tap(blockAction: (() -> Unit)?): () -> Unit = {
        if (!context.preview && interactive()) blockAction?.invoke()
    }
    when (block.kind) {
        BottomBarKind.Cards -> {
            Row(
                modifier = modifier.fillMaxWidth().height(block.height),
                horizontalArrangement = Arrangement.spacedBy(block.gap),
            ) {
                LyricsCard(block, context, onClick = tap(context.actions.onLyrics))
                UpNextCard(block, context, onClick = tap(context.actions.onQueue))
            }
        }
        BottomBarKind.Pills -> {
            Row(
                modifier = modifier.fillMaxWidth().height(block.height),
                horizontalArrangement = Arrangement.spacedBy(block.gap),
            ) {
                BarPill(block, context, Icons.Rounded.Lyrics, stringResource(R.string.lyrics), tap(context.actions.onLyrics))
                BarPill(block, context, Icons.Rounded.QueueMusic, stringResource(R.string.queue), tap(context.actions.onQueue))
            }
        }
        BottomBarKind.Volume -> {
            val fill = block.color?.let(context::color) ?: context.tones.played
            val track = context.tones.remaining
            BarSurface(block, context, modifier.fillMaxWidth().height(block.height), onClick = {}) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SkinVolume(
                        block = SkinBlock.Volume(
                            style = com.darkxvenom.itune.modules.skin.ProgressStyle.Thin,
                            color = com.darkxvenom.itune.modules.skin.SkinColor.Fixed(fill),
                            track = com.darkxvenom.itune.modules.skin.SkinColor.Fixed(track),
                            icons = true,
                        ),
                        context = context,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.LyricsCard(block: SkinBlock.BottomBar, context: SkinContext, onClick: () -> Unit) {
    val lines = context.lines
    val currentIdx = findActiveStyleLyricIndex(lines, context.lyricsPosition.positionMs())
    val activeLine = lines.getOrNull(currentIdx)?.text?.takeIf { it.isNotBlank() }
    val previewText = activeLine ?: lines.firstOrNull()?.text?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.skin_bar_no_lyrics)
    BarSurface(block, context, Modifier.weight(1f).fillMaxHeight(), onClick) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.Center) {
            Text(stringResource(R.string.lyrics), color = soft(block, context), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Text(
                text = previewText,
                color = ink(block, context),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RowScope.UpNextCard(block: SkinBlock.BottomBar, context: SkinContext, onClick: () -> Unit) {
    val next = context.queue?.itemAt(1)
    BarSurface(block, context, Modifier.weight(1f).fillMaxHeight(), onClick) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (next?.thumbnailUrl != null) {
                AsyncImage(
                    model = next.thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)),
                )
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(stringResource(R.string.skin_bar_up_next), color = soft(block, context), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Spacer(Modifier.height(2.dp))
                Text(
                    next?.title ?: stringResource(R.string.skin_bar_nothing_next),
                    color = ink(block, context),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                next?.artists?.takeIf { it.isNotBlank() }?.let {
                    Text(it, color = soft(block, context), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun RowScope.BarPill(block: SkinBlock.BottomBar, context: SkinContext, icon: ImageVector, label: String, onClick: () -> Unit) {
    BarSurface(block, context, Modifier.weight(1f).fillMaxHeight(), onClick) {
        Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = null, tint = ink(block, context), modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, color = ink(block, context), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun BarSurface(block: SkinBlock.BottomBar, context: SkinContext, modifier: Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(block.corner)
    val colors = block.fill.map(context::color)
    val cfg = block.glassConfig ?: block.glass?.let { SkinGlassConfig(blur = it) }
    val noBlur = LocalReduceDynamicBlur.current || LookTheme.noBlur
    val glassBackdrop = if (!noBlur && cfg != null && !context.preview) context.backdrop else null

    val bgMod = if (glassBackdrop != null && cfg != null) {
        val tint = cfg.tint?.let(context::color) ?: colors.singleOrNull() ?: Color.Black
        val tintAlpha = (cfg.tint?.let { tint.alpha } ?: colors.singleOrNull()?.alpha ?: 0.52f).coerceIn(0.3f, 0.9f)
        modifier.frostedBarGlass(
            shape = shape,
            backdropOverride = glassBackdrop,
            tintColor = tint.copy(alpha = 1f),
            tintAlpha = tintAlpha,
            blurStrengthPx = cfg.blur.coerceIn(6f, 60f),
            borderWidth = if (cfg.outline) 0.75.dp else 0.dp,
            borderColor = Color.White.copy(alpha = 0.2f),
        )
    } else {
        val fill = colors.ifEmpty { listOf(context.tones.chip) }
        val brush = if (fill.size == 1) SolidColor(fill[0]) else Brush.horizontalGradient(fill)
        modifier.clip(shape).background(brush)
    }
    Box(bgMod.clickable(onClick = onClick), contentAlignment = Alignment.CenterStart) {
        if (glassBackdrop != null && cfg?.shader != null) {
            SkinShaderSurface(cfg.shader, context, Modifier.matchParentSize()) {}
        }
        content()
    }
}

private fun ink(block: SkinBlock.BottomBar, context: SkinContext): Color = block.color?.let(context::color) ?: context.tones.ink
private fun soft(block: SkinBlock.BottomBar, context: SkinContext): Color = ink(block, context).let { it.copy(alpha = it.alpha * 0.6f) }
