// the module store's pieces: section titles, top pick card with banner cut into grey, horizontal preview-sliding module card, row card, updates row, pills, loading bones, and search-by tiles

package com.darkxvenom.itune.ui.settings.modules

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.darkxvenom.itune.R
import com.darkxvenom.itune.modules.ModuleFlairs
import com.darkxvenom.itune.modules.browser.FeedModule
import com.darkxvenom.itune.modules.browser.FeedResult
import com.darkxvenom.itune.modules.browser.StoreChart
import com.darkxvenom.itune.modules.browser.isAiTag
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily

internal val BrowserCard = Color(0xFF292929)
internal val BrowserChipOn = Color(0xFF525252)
internal val BrowserSoft = Color.White.copy(alpha = 0.55f)
private val BrowserRaised = Color(0xFF3E3E3E)
private val BrowserBone = Color(0xFF4A4A4A)
private val BrowserPill = Color(0xFF5C5C5C)
private val BrowserPillQuiet = Color(0xFF3A3A3A)

internal val CardRadius = 16.dp
private val CardShape = RoundedCornerShape(CardRadius)
private val PillHeight = 20.dp

private const val FeaturedBannerRatio = 1.04f
private val FeaturedFoot = 87.dp
private val SlideGap = 8.dp
private const val PreviewRatio = 9f / 16f
private const val ListBannerRatio = 2f

private val BannerCut = 30.dp
private val BannerCutBrush = Brush.verticalGradient(0f to Color.Transparent, 0.4f to BrowserCard.copy(alpha = 0.55f), 1f to BrowserCard)

/** what a module's button says */
enum class BrowserAction { Add, Update, Added, Locked, Open, View }

@Composable
internal fun BrowserSectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        color = Color.White,
        fontFamily = LocalAppFontFamily.current,
        fontWeight = FontWeight.Black,
        fontSize = 30.sp,
        letterSpacing = (-0.8).sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/** a top pick: its banner cut into the card's grey, then its icon, name, maker and get button */
@Composable
internal fun FeaturedCard(
    module: FeedModule,
    action: BrowserAction,
    fetching: Boolean,
    onOpen: (FeedModule) -> Unit,
    onAction: (FeedModule) -> Unit,
    modifier: Modifier = Modifier,
    trend: Boolean = false,
    kindLine: Boolean = false,
    bannerRatio: Float = FeaturedBannerRatio,
) {
    Column(
        modifier
            .clip(CardShape)
            .background(BrowserCard)
            .clickable { onOpen(module) },
    ) {
        BannerArt(module.banner ?: module.icon, bannerRatio)
        ModuleRow(
            module, action, fetching, onAction, getLabel = true, detail = false, trend = trend, kindLine = kindLine,
            modifier = Modifier.padding(start = 13.dp, end = 19.dp, top = 12.dp, bottom = 26.dp),
        )
    }
}

/** a module's full width card with its previews after it in one row */
@Composable
internal fun ModuleSlide(
    module: FeedModule,
    action: BrowserAction,
    fetching: Boolean,
    onOpen: (FeedModule) -> Unit,
    onAction: (FeedModule) -> Unit,
    screenWidth: Dp,
    modifier: Modifier = Modifier,
    trend: Boolean = false,
) {
    val cardWidth = screenWidth - StorePadding * 2
    val height = cardWidth / ListBannerRatio + FeaturedFoot
    val row = rememberLazyListState()
    val description = stringResource(R.string.module_store_preview, module.name)
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        state = row,
        flingBehavior = rememberSnapFlingBehavior(row, SnapPosition.Start),
        contentPadding = PaddingValues(horizontal = StorePadding),
        horizontalArrangement = Arrangement.spacedBy(SlideGap),
        userScrollEnabled = module.previews.isNotEmpty(),
    ) {
        item(key = "card", contentType = "card") {
            FeaturedCard(module, action, fetching, onOpen, onAction, Modifier.width(cardWidth).height(height), trend = trend, kindLine = true, bannerRatio = ListBannerRatio)
        }
        items(module.previews, key = { it }, contentType = { "preview" }) { picture ->
            AsyncImage(
                model = storeArtModel(picture),
                contentDescription = description,
                contentScale = ContentScale.Crop,
                modifier = Modifier.height(height).width(height * PreviewRatio).clip(CardShape).background(BrowserBone),
            )
        }
    }
}

/** a module as one plain row in a rounded card, for the store's best in lists */
@Composable
internal fun BrowserRowCard(
    module: FeedModule,
    action: BrowserAction,
    fetching: Boolean,
    onOpen: (FeedModule) -> Unit,
    onAction: (FeedModule) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(BrowserCard)
            .clickable { onOpen(module) },
    ) {
        ModuleRow(module, action, fetching, onAction, getLabel = true, detail = false, kindLine = true, modifier = Modifier.padding(start = 12.dp, end = 16.dp, top = 9.dp, bottom = 9.dp))
    }
}

/** one module in the grid list */
@Composable
internal fun BrowserModuleCard(
    module: FeedModule,
    action: BrowserAction,
    fetching: Boolean,
    onOpen: (FeedModule) -> Unit,
    onAction: (FeedModule) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(BrowserCard)
            .clickable { onOpen(module) },
    ) {
        module.banner?.let { BannerArt(it, ListBannerRatio) }
        ModuleRow(
            module, action, fetching, onAction, getLabel = false, detail = true,
            modifier = Modifier.padding(start = 13.dp, end = 18.dp, top = if (module.banner != null) 4.dp else 10.dp, bottom = 10.dp),
        )
    }
}

@Composable
private fun BannerArt(picture: String?, ratio: Float) {
    Box(Modifier.fillMaxWidth().aspectRatio(ratio).background(BrowserBone)) {
        if (!picture.isNullOrBlank()) {
            AsyncImage(model = storeArtModel(picture), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(BannerCut).background(BannerCutBrush))
    }
}

@Composable
private fun ModuleRow(
    module: FeedModule,
    action: BrowserAction,
    fetching: Boolean,
    onAction: (FeedModule) -> Unit,
    getLabel: Boolean,
    detail: Boolean,
    modifier: Modifier,
    trend: Boolean = false,
    kindLine: Boolean = false,
) {
    val fontFamily = LocalAppFontFamily.current
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ModuleLogo(module.moduleId ?: module.id, module.name, size = 49, art = module.icon, corner = 0.23f)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(module.name, color = Color.White, fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = (-0.3).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val type = if (trend || kindLine) stringResource(module.kind.storeLabel) else null
            val by = module.author?.let { if (type != null) it else stringResource(R.string.module_browser_by, it) }
            val downloads = if (type == null) module.downloads.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.module_browser_downloads, it, compactCount(it)) } else null
            val line = listOfNotNull(type, by, downloads).joinToString(if (type != null) " - " else " · ")
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (trend && module.weekly != module.lastWeek) TrendArrow(up = module.weekly > module.lastWeek)
                if (line.isNotEmpty()) {
                    Text(line, color = BrowserSoft, fontFamily = fontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (detail && module.tags.isNotEmpty()) {
                FlairRow(remember(module.tags) { ModuleFlairs.ofTags(module.tags.filterNot(::isAiTag).take(2)) }, Modifier.padding(top = 4.dp), small = true)
            }
        }
        Spacer(Modifier.width(6.dp))
        CardPill(action, fetching, getLabel) { onAction(module) }
    }
}

@Composable
private fun TrendArrow(up: Boolean) {
    Icon(
        Icons.AutoMirrored.Rounded.TrendingUp,
        contentDescription = stringResource(if (up) R.string.module_store_trend_up else R.string.module_store_trend_down),
        tint = if (up) TrendUp else TrendDown,
        modifier = Modifier.padding(end = 4.dp).size(14.dp).graphicsLayer { if (!up) scaleY = -1f },
    )
}

private val TrendUp = Color(0xFF30D158)
private val TrendDown = Color(0xFFFF5A5A)

@Composable
private fun CardPill(action: BrowserAction, fetching: Boolean, getLabel: Boolean, onClick: () -> Unit) {
    val label = when (action) {
        BrowserAction.Add -> if (getLabel) R.string.module_browser_get else R.string.module_browser_add
        BrowserAction.Update -> R.string.module_browser_update
        BrowserAction.Added -> R.string.module_browser_added
        BrowserAction.Locked -> R.string.module_browser_locked
        BrowserAction.Open -> R.string.module_browser_open
        BrowserAction.View -> R.string.module_browser_view
    }
    val (fill, ink) = when (action) {
        BrowserAction.Update -> Color.White to Color.Black
        BrowserAction.Added, BrowserAction.Locked -> BrowserPillQuiet to BrowserSoft
        else -> BrowserPill to Color.White.copy(alpha = 0.85f)
    }
    Box(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = !fetching && action != BrowserAction.Added, onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
    ) {
        Box(
            Modifier.height(PillHeight).widthIn(min = 49.dp).clip(RoundedCornerShape(PillHeight / 2)).background(fill).padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (fetching) {
                CircularProgressIndicator(color = ink, strokeWidth = 1.5.dp, modifier = Modifier.size(11.dp))
            } else {
                Text(stringResource(label), color = ink, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1)
            }
        }
    }
}

/** "N module updates available", with the first two stacked at the end */
@Composable
internal fun UpdatesRow(pending: List<PendingUpdate>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .height(65.dp)
            .clip(CardShape)
            .background(BrowserRaised)
            .clickable(onClick = onClick)
            .padding(start = 23.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Sync, null, tint = Color.White, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(18.dp))
        Text(
            pluralStringResource(R.plurals.module_updates_available, pending.size, pending.size),
            color = Color.White, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.Bold, fontSize = 17.sp, letterSpacing = (-0.6).sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        Box(Modifier.size(width = 46.dp, height = 43.dp)) {
            pending.getOrNull(1)?.let { UpdateLogo(it, 35, Modifier) }
            pending.firstOrNull()?.let { first ->
                UpdateLogo(first, 35, if (pending.size > 1) Modifier.offset(x = 11.dp, y = 8.dp) else Modifier.align(Alignment.Center))
            }
        }
    }
}

@Composable
internal fun UpdateLogo(update: PendingUpdate, size: Int, modifier: Modifier) {
    Box(modifier) {
        ModuleLogo(update.logoId, update.name, size = size, art = update.icon, corner = 0.23f)
    }
}

@Composable
internal fun BrowserBoneCard(modifier: Modifier = Modifier, pulseAlpha: Float = 0.85f) {
    val boneColor = BrowserBone.copy(alpha = pulseAlpha)
    Row(modifier.fillMaxWidth().height(70.dp).clip(CardShape).background(BrowserCard).padding(start = 13.dp, end = 22.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(49.dp).clip(RoundedCornerShape(11.dp)).background(boneColor))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.width(104.dp).height(12.dp).clip(RoundedCornerShape(6.dp)).background(boneColor))
            Box(Modifier.width(68.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(boneColor))
            Box(Modifier.width(44.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(boneColor))
        }
        Box(Modifier.width(49.dp).height(PillHeight).clip(RoundedCornerShape(PillHeight / 2)).background(BrowserPill.copy(alpha = pulseAlpha)))
    }
}

@Composable
internal fun StoreLoadingPlaceholder(featuredWidth: Dp, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "store-loading-pulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(animation = tween(800), repeatMode = RepeatMode.Reverse),
        label = "store-pulse-alpha",
    )
    val fontFamily = LocalAppFontFamily.current
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .padding(horizontal = StorePadding)
                .padding(bottom = 16.dp)
                .clip(RoundedCornerShape(50))
                .background(BrowserCard)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
            Text(
                stringResource(R.string.module_store_loading),
                color = Color.White.copy(alpha = 0.9f),
                fontFamily = fontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
            )
        }
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState(), enabled = false)
                .padding(horizontal = StorePadding),
            horizontalArrangement = Arrangement.spacedBy(17.dp),
        ) {
            repeat(2) {
                Box(
                    Modifier
                        .width(featuredWidth)
                        .aspectRatio(0.92f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(BrowserCard),
                ) {
                    Column(Modifier.align(Alignment.BottomStart).padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.width(136.dp).height(24.dp).clip(RoundedCornerShape(8.dp)).background(BrowserBone.copy(alpha = pulseAlpha)))
                        Box(Modifier.width(188.dp).height(12.dp).clip(RoundedCornerShape(6.dp)).background(BrowserBone.copy(alpha = pulseAlpha)))
                    }
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Row(Modifier.padding(horizontal = StorePadding), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(2) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(82.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(BrowserCard),
                ) {
                    Box(
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                            .width(88.dp)
                            .height(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(BrowserBone.copy(alpha = pulseAlpha)),
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Box(
            Modifier
                .padding(horizontal = StorePadding)
                .width(148.dp)
                .height(20.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(BrowserBone.copy(alpha = pulseAlpha)),
        )
        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier.padding(horizontal = StorePadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            repeat(4) {
                BrowserBoneCard(pulseAlpha = pulseAlpha)
            }
        }
    }
}

@Composable
internal fun BrowserNote(
    title: String?,
    body: String,
    modifier: Modifier = Modifier,
    primary: String? = null,
    onPrimary: () -> Unit = {},
    secondary: String? = null,
    onSecondary: () -> Unit = {},
) {
    val fontFamily = LocalAppFontFamily.current
    Column(modifier.fillMaxWidth().padding(top = 20.dp).clip(CardShape).background(BrowserCard).padding(20.dp)) {
        title?.let {
            Text(it, color = Color.White, fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(Modifier.height(8.dp))
        }
        Text(body, color = BrowserSoft, fontFamily = fontFamily, fontSize = 14.sp, lineHeight = 20.sp)
        primary?.let {
            Spacer(Modifier.height(16.dp))
            PillButton(text = it, filled = true, onClick = onPrimary)
        }
        secondary?.let {
            Spacer(Modifier.height(8.dp))
            PillButton(text = it, onClick = onSecondary)
        }
    }
}

@Composable
internal fun ActionPill(action: BrowserAction, fetching: Boolean, getLabel: Boolean = false, onClick: () -> Unit) {
    val label = when (action) {
        BrowserAction.Add -> if (getLabel) R.string.module_browser_get else R.string.module_browser_add
        BrowserAction.Update -> R.string.module_browser_update
        BrowserAction.Added -> R.string.module_browser_added
        BrowserAction.Locked -> R.string.module_browser_locked
        BrowserAction.Open -> R.string.module_browser_open
        BrowserAction.View -> R.string.module_browser_view
    }
    Box(
        modifier = Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (action.isBright) Color.White else BrowserPill)
            .clickable(enabled = !fetching && action != BrowserAction.Added, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (fetching) {
            CircularProgressIndicator(color = Color.Black, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
        } else {
            val ink = if (action.isBright) Color.Black else Color.White.copy(alpha = 0.8f)
            Text(stringResource(label), color = ink, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}

private val BrowserAction.isBright get() = this == BrowserAction.Add || this == BrowserAction.Update || this == BrowserAction.Open || this == BrowserAction.View

@Composable
internal fun SearchByTiles(store: FeedResult.Modules, onOpen: (StoreChart) -> Unit, modifier: Modifier = Modifier) {
    val tiles = listOf(StoreChart.HiRes, StoreChart.Minigames)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { chart ->
                    val modules = remember(store, chart) { store.chartList(chart) }
                    SearchByTile(stringResource(chart.label), chart.tint, modules, onClick = { onOpen(chart) }, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SearchByTile(label: String, tint: Color, modules: List<FeedModule>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(82.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(BrowserCard)
            .clickable(onClick = onClick)
            .drawBehind {
                drawCircle(tint.copy(alpha = 0.72f), radius = size.height * 0.48f, center = Offset(size.height * 0.14f, size.height * 0.64f))
            }
            .padding(start = 52.dp, end = 14.dp, top = 10.dp, bottom = 12.dp),
        contentAlignment = Alignment.BottomEnd,
    ) {
        TileIcons(modules.take(3), Modifier.align(Alignment.TopEnd))
        Text(
            label,
            color = Color.White,
            fontFamily = LocalAppFontFamily.current,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            lineHeight = 18.sp,
            letterSpacing = (-0.3).sp,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TileIcons(modules: List<FeedModule>, modifier: Modifier = Modifier) {
    if (modules.isEmpty()) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
        modules.forEach { module ->
            Box(Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(BrowserCard).padding(1.5.dp)) {
                ModuleLogo(module.moduleId ?: module.id, module.name, size = 21, art = module.icon, corner = 0.28f)
            }
        }
    }
}

internal fun compactCount(n: Int): String = when {
    n < 1_000 -> n.toString()
    n < 1_000_000 -> String.format(java.util.Locale.getDefault(), "%.1fk", n / 1_000f).replace(Regex("[.,]0k$"), "k")
    else -> String.format(java.util.Locale.getDefault(), "%.1fM", n / 1_000_000f).replace(Regex("[.,]0M$"), "M")
}
