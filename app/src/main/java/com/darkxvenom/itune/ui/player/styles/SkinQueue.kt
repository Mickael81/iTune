// Declarative player queue block supporting both card rows and interactive ASCII tree mode.

package com.darkxvenom.itune.ui.player.styles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.darkxvenom.itune.R
import com.darkxvenom.itune.backend.MusicPlayerState
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.modules.skin.QueueTap
import com.darkxvenom.itune.modules.skin.SkinBlock
import com.darkxvenom.itune.ui.theme.LookTheme

@Composable
internal fun SkinQueueList(block: SkinBlock.QueueList, context: SkinContext, modifier: Modifier) {
    val interactive = LocalStyleInteractive.current
    val items: List<MusicTrack> = if (context.preview) PreviewQueueTracks else MusicPlayerState.queue
    val currentIdx = if (context.preview) 0 else MusicPlayerState.queueIndex.coerceIn(-1, items.lastIndex)

    val titleColor = context.color(block.text.color)
    val artistColor = context.color(block.artistColor)
    val accentColor = LookTheme.accent ?: context.accent
    val lineColor = LookTheme.line ?: artistColor.copy(alpha = 0.45f)
    val bgColor = LookTheme.background ?: Color.Black

    val onPlayTrack: (Int) -> Unit = { queueIndex ->
        items.getOrNull(queueIndex)?.let { track -> MusicPlayerState.play(track, null) }
    }
    val onMoveUpcoming: (Int, Int) -> Unit = { fromUp, toUp ->
        MusicPlayerState.moveUpcomingTrack(fromUp, toUp)
    }
    val onRemoveIndex: (Int) -> Unit = { queueIndex ->
        MusicPlayerState.removeFromQueue(queueIndex)
    }

    if (block.tree || LookTheme.treeQueue) {
        SkinQueueTree(
            items = items,
            currentIdx = currentIdx,
            block = block,
            titleColor = titleColor,
            artistColor = artistColor,
            accentColor = accentColor,
            lineColor = lineColor,
            bgColor = bgColor,
            preview = context.preview,
            interactive = interactive,
            onPlay = onPlayTrack,
            onMove = onMoveUpcoming,
            onRemove = onRemoveIndex,
            modifier = modifier,
        )
        return
    }

    val start = (currentIdx + 1).coerceAtLeast(0)
    val upcoming = if (start < items.size) items.subList(start, (start + block.limit).coerceAtMost(items.size)) else emptyList()
    if (upcoming.isEmpty()) {
        val note = block.empty ?: stringResource(R.string.skin_bar_nothing_next)
        if (note.isNotEmpty()) {
            Text(
                text = if (block.text.upper) note.uppercase() else note,
                color = artistColor,
                fontSize = block.text.size,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = modifier.fillMaxWidth(),
            )
        }
        return
    }
    val scroll = if (block.height != null && !context.preview) rememberScrollState() else null
    Column(
        verticalArrangement = Arrangement.spacedBy(block.gap),
        modifier = modifier
            .fillMaxWidth()
            .then(block.height?.let { Modifier.height(it) } ?: Modifier)
            .then(if (scroll != null) Modifier.verticalScroll(scroll) else Modifier),
    ) {
        upcoming.forEachIndexed { i, item ->
            val qIdx = start + i
            val onTap: (() -> Unit)? = when (block.tap) {
                QueueTap.Play -> {
                    { if (!context.preview && interactive()) onPlayTrack(qIdx) }
                }
                QueueTap.Queue -> {
                    { if (!context.preview && interactive()) context.actions.onQueue?.invoke() }
                }
                QueueTap.None -> null
            }
            QueueRow(
                item = item,
                index = i + 1,
                block = block,
                titleColor = titleColor,
                artistColor = artistColor,
                chipColor = context.tones.chip,
                onTap = onTap,
            )
        }
    }
}

@Composable
private fun QueueRow(
    item: MusicTrack,
    index: Int,
    block: SkinBlock.QueueList,
    titleColor: Color,
    artistColor: Color,
    chipColor: Color,
    onTap: (() -> Unit)?,
) {
    val shape = RoundedCornerShape(block.corner)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (onTap != null) Modifier.clickable(onClick = onTap) else Modifier),
    ) {
        if (block.numbers) {
            Text(
                text = index.toString(),
                color = artistColor,
                fontSize = block.text.size * 0.85f,
                maxLines = 1,
                modifier = Modifier.width(22.dp),
            )
        }
        if (block.covers) {
            if (!item.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = item.thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(block.coverSize).clip(shape),
                )
            } else {
                Box(Modifier.size(block.coverSize).clip(shape).background(chipColor))
            }
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                text = if (block.text.upper) item.title.uppercase() else item.title,
                color = titleColor,
                fontSize = block.text.size,
                fontWeight = block.text.weight,
                maxLines = block.text.lines,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.artists.isNotBlank()) {
                Text(
                    text = if (block.text.upper) item.artists.uppercase() else item.artists,
                    color = artistColor,
                    fontSize = block.text.size * 0.85f,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (block.times && item.durationSec > 0L) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = makeStyleTimeString(item.durationSec * 1000L),
                color = artistColor,
                fontSize = block.text.size * 0.85f,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SkinQueueTree(
    items: List<MusicTrack>,
    currentIdx: Int,
    block: SkinBlock.QueueList,
    titleColor: Color,
    artistColor: Color,
    accentColor: Color,
    lineColor: Color,
    bgColor: Color,
    preview: Boolean,
    interactive: () -> Boolean,
    onPlay: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
    modifier: Modifier,
) {
    var historyOpen by remember { mutableStateOf(false) }
    var upNextOpen by remember { mutableStateOf(true) }
    val history = if (block.showHistory && currentIdx > 0) items.subList(0, currentIdx) else emptyList()
    val current = if (block.showCurrent) items.getOrNull(currentIdx) else null
    val upStart = (currentIdx + 1).coerceAtLeast(0)
    val rawUpNext = if (upStart < items.size) items.subList(upStart, items.size) else emptyList()
    val upNext = rawUpNext.take(block.limit)
    val textSize = block.text.size

    if (!preview && block.height != null) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(block.gap),
            modifier = modifier.fillMaxWidth().height(block.height),
        ) {
            if (history.isNotEmpty()) {
                item(key = "branch_history", contentType = "branch") {
                    Text(
                        text = "├─ [${if (historyOpen) "-" else "+"}] HISTORY [${history.size}]/",
                        color = artistColor,
                        fontSize = textSize * 0.9f,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = block.collapsible) { historyOpen = !historyOpen }
                            .padding(vertical = 2.dp),
                    )
                }
                if (historyOpen) {
                    itemsIndexed(history, key = { i, item -> "h_${i}_${item.id}" }, contentType = { _, _ -> "row" }) { i, item ->
                        val prefix = if (i == history.lastIndex) "│  └─ " else "│  ├─ "
                        SkinTreeTrackRow(
                            prefix = prefix,
                            item = item,
                            active = false,
                            block = block,
                            titleColor = artistColor,
                            artistColor = artistColor,
                            accentColor = accentColor,
                            lineColor = lineColor,
                            bgColor = bgColor,
                            canMoveUp = false,
                            canMoveDown = false,
                            canRemove = block.remove,
                            onPlay = { if (interactive()) onPlay(i) },
                            onMoveUp = {},
                            onMoveDown = {},
                            onRemove = { if (interactive()) onRemove(i) },
                        )
                    }
                }
            }
            if (current != null) {
                item(key = "branch_now", contentType = "branch") {
                    Text(
                        text = "${if (upNext.isNotEmpty()) "├─" else "└─"} [*] NOW_PLAYING/",
                        color = accentColor,
                        fontSize = textSize * 0.9f,
                        fontWeight = FontWeight.Bold,
                    )
                }
                item(key = "now_${current.id}", contentType = "row") {
                    SkinTreeTrackRow(
                        prefix = if (upNext.isNotEmpty()) "│  └─ " else "   └─ ",
                        item = current,
                        active = true,
                        block = block,
                        titleColor = titleColor,
                        artistColor = artistColor,
                        accentColor = accentColor,
                        lineColor = lineColor,
                        bgColor = bgColor,
                        canMoveUp = false,
                        canMoveDown = false,
                        canRemove = false,
                        onPlay = {},
                        onMoveUp = {},
                        onMoveDown = {},
                        onRemove = {},
                    )
                }
            }
            item(key = "branch_upnext", contentType = "branch") {
                Text(
                    text = "└─ [${if (upNextOpen) "-" else "+"}] UP_NEXT [${upNext.size}]/",
                    color = titleColor,
                    fontSize = textSize * 0.9f,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = block.collapsible) { upNextOpen = !upNextOpen }
                        .padding(vertical = 2.dp),
                )
            }
            if (upNextOpen) {
                if (upNext.isEmpty()) {
                    item(key = "empty_upnext", contentType = "empty") {
                        val note = block.empty ?: "(EMPTY)"
                        Text("   └─ $note", color = artistColor, fontSize = textSize * 0.88f)
                    }
                } else {
                    itemsIndexed(upNext, key = { i, item -> "u_${i}_${item.id}" }, contentType = { _, _ -> "row" }) { i, item ->
                        val branch = if (i == upNext.lastIndex) "   └─ " else "   ├─ "
                        val num = if (block.numbers) "${String.format("%02d", i + 1)} " else ""
                        SkinTreeTrackRow(
                            prefix = "$branch$num",
                            item = item,
                            active = false,
                            block = block,
                            titleColor = titleColor,
                            artistColor = artistColor,
                            accentColor = accentColor,
                            lineColor = lineColor,
                            bgColor = bgColor,
                            canMoveUp = block.reorder && i > 0,
                            canMoveDown = block.reorder && i < upNext.lastIndex,
                            canRemove = block.remove,
                            onPlay = { if (interactive()) onPlay(upStart + i) },
                            onMoveUp = { if (interactive() && i > 0) onMove(i, i - 1) },
                            onMoveDown = { if (interactive() && i < upNext.lastIndex) onMove(i, i + 1) },
                            onRemove = { if (interactive()) onRemove(upStart + i) },
                        )
                    }
                }
            }
        }
        return
    }

    val scroll = if (!preview) rememberScrollState() else null
    Column(
        verticalArrangement = Arrangement.spacedBy(block.gap),
        modifier = modifier
            .fillMaxWidth()
            .then(block.height?.let { Modifier.height(it) } ?: Modifier)
            .then(if (scroll != null) Modifier.verticalScroll(scroll) else Modifier),
    ) {
        if (history.isNotEmpty()) {
            Text(
                text = "├─ [${if (historyOpen) "-" else "+"}] HISTORY [${history.size}]/",
                color = artistColor,
                fontSize = textSize * 0.9f,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = block.collapsible) { historyOpen = !historyOpen }
                    .padding(vertical = 2.dp),
            )
            if (historyOpen) {
                history.forEachIndexed { i, item ->
                    val prefix = if (i == history.lastIndex) "│  └─ " else "│  ├─ "
                    SkinTreeTrackRow(
                        prefix = prefix,
                        item = item,
                        active = false,
                        block = block,
                        titleColor = artistColor,
                        artistColor = artistColor,
                        accentColor = accentColor,
                        lineColor = lineColor,
                        bgColor = bgColor,
                        canMoveUp = false,
                        canMoveDown = false,
                        canRemove = block.remove && !preview,
                        onPlay = { if (!preview && interactive()) onPlay(i) },
                        onMoveUp = {},
                        onMoveDown = {},
                        onRemove = { if (!preview && interactive()) onRemove(i) },
                    )
                }
            }
        }
        if (current != null) {
            Text(
                text = "${if (upNext.isNotEmpty()) "├─" else "└─"} [*] NOW_PLAYING/",
                color = accentColor,
                fontSize = textSize * 0.9f,
                fontWeight = FontWeight.Bold,
            )
            SkinTreeTrackRow(
                prefix = if (upNext.isNotEmpty()) "│  └─ " else "   └─ ",
                item = current,
                active = true,
                block = block,
                titleColor = titleColor,
                artistColor = artistColor,
                accentColor = accentColor,
                lineColor = lineColor,
                bgColor = bgColor,
                canMoveUp = false,
                canMoveDown = false,
                canRemove = false,
                onPlay = {},
                onMoveUp = {},
                onMoveDown = {},
                onRemove = {},
            )
        }
        Text(
            text = "└─ [${if (upNextOpen) "-" else "+"}] UP_NEXT [${upNext.size}]/",
            color = titleColor,
            fontSize = textSize * 0.9f,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = block.collapsible) { upNextOpen = !upNextOpen }
                .padding(vertical = 2.dp),
        )
        if (upNextOpen) {
            if (upNext.isEmpty()) {
                val note = block.empty ?: "(EMPTY)"
                Text("   └─ $note", color = artistColor, fontSize = textSize * 0.88f)
            } else {
                upNext.forEachIndexed { i, item ->
                    val branch = if (i == upNext.lastIndex) "   └─ " else "   ├─ "
                    val num = if (block.numbers) "${String.format("%02d", i + 1)} " else ""
                    SkinTreeTrackRow(
                        prefix = "$branch$num",
                        item = item,
                        active = false,
                        block = block,
                        titleColor = titleColor,
                        artistColor = artistColor,
                        accentColor = accentColor,
                        lineColor = lineColor,
                        bgColor = bgColor,
                        canMoveUp = block.reorder && !preview && i > 0,
                        canMoveDown = block.reorder && !preview && i < upNext.lastIndex,
                        canRemove = block.remove && !preview,
                        onPlay = { if (!preview && interactive()) onPlay(upStart + i) },
                        onMoveUp = { if (!preview && interactive() && i > 0) onMove(i, i - 1) },
                        onMoveDown = { if (!preview && interactive() && i < upNext.lastIndex) onMove(i, i + 1) },
                        onRemove = { if (!preview && interactive()) onRemove(upStart + i) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SkinTreeTrackRow(
    prefix: String,
    item: MusicTrack,
    active: Boolean,
    block: SkinBlock.QueueList,
    titleColor: Color,
    artistColor: Color,
    accentColor: Color,
    lineColor: Color,
    bgColor: Color,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    canRemove: Boolean,
    onPlay: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(if (active) accentColor else Color.Transparent)
            .clickable(enabled = !active && block.tap != QueueTap.None, onClick = onPlay)
            .padding(horizontal = 4.dp, vertical = 3.dp),
    ) {
        Text(
            text = prefix,
            color = if (active) bgColor else artistColor,
            fontSize = block.text.size * 0.82f,
            maxLines = 1,
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = if (block.text.upper) item.title.uppercase() else item.title,
                color = if (active) bgColor else titleColor,
                fontSize = block.text.size,
                fontWeight = if (active) FontWeight.Bold else block.text.weight,
                maxLines = block.text.lines,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.artists.isNotBlank()) {
                val dur = if (block.times && item.durationSec > 0L) " [${makeStyleTimeString(item.durationSec * 1000L)}]" else ""
                Text(
                    text = (if (block.text.upper) item.artists.uppercase() else item.artists) + dur,
                    color = if (active) bgColor.copy(alpha = 0.8f) else artistColor,
                    fontSize = block.text.size * 0.82f,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (canMoveUp) SkinTreeChip("^", titleColor, lineColor, onMoveUp)
        if (canMoveDown) SkinTreeChip("v", titleColor, lineColor, onMoveDown)
        if (canRemove) SkinTreeChip("x", artistColor, lineColor, onRemove)
    }
}

@Composable
private fun SkinTreeChip(
    label: String,
    color: Color,
    lineColor: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .border(1.dp, lineColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 5.dp, vertical = 2.dp),
    ) {
        Text(label, color = color, fontSize = 11.sp, maxLines = 1)
    }
}

private val PreviewQueueTracks = listOf(
    MusicTrack(id = "preview-0", title = "Now Playing", artists = "iTune", album = "", thumbnailUrl = null, durationSec = 214L),
    MusicTrack(id = "preview-1", title = "Midnight Walk", artists = "Luna Tape", album = "", thumbnailUrl = null, durationSec = 198L),
    MusicTrack(id = "preview-2", title = "Rain on Glass", artists = "Soft Static", album = "", thumbnailUrl = null, durationSec = 242L),
    MusicTrack(id = "preview-3", title = "Late Train", artists = "Koto", album = "", thumbnailUrl = null, durationSec = 185L),
)
