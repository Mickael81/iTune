// the module store's floating layer: brand header, search field, sticky category chips, and progressive top veil

package com.darkxvenom.itune.ui.settings.modules

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.R
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily

internal val StorePadding = 20.dp
internal val StoreChipsHeight = 32.dp
private val StoreStuckGap = 10.dp
private val StoreSearchHeight = 46.dp
private val StoreBlurTail = 30.dp

internal const val CategoriesKey = "categories"
internal const val ChipsKey = "chips"

internal fun storeContentTop(statusTop: Dp): Dp = statusTop + 16.dp
private fun stuckChipsTop(statusTop: Dp): Dp = statusTop + StoreStuckGap

private fun LazyListState.topOf(key: Any): Int? {
    val info = layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.key == key } ?: return null
    return item.offset - info.viewportStartOffset
}

private fun LazyListState.scrolledPast(index: Int): Boolean =
    layoutInfo.visibleItemsInfo.firstOrNull()?.let { it.index > index } ?: false

@Composable
internal fun rememberVeil(list: LazyListState): State<Float> {
    val scrolled by remember(list) { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0 } }
    return animateFloatAsState(if (scrolled) 1f else 0f, tween(300, easing = FastOutSlowInEasing), label = "veil")
}

@Composable
internal fun StoreChrome(
    statusTop: Dp,
    list: LazyListState,
    chipsIndex: Int,
    veil: State<Float>,
    showStore: Boolean,
    categories: List<String>,
    category: String?,
    onCategory: (String?) -> Unit,
) {
    if (!showStore) return
    val density = LocalDensity.current
    Box(Modifier.fillMaxSize()) {
        StoreVeil(veil, height = stuckChipsTop(statusTop) + StoreChipsHeight + StoreBlurTail)
        val stuckPx = with(density) { stuckChipsTop(statusTop).roundToPx() }
        StoreChips(
            categories = categories,
            selected = category,
            onSelect = onCategory,
            modifier = Modifier.layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minHeight = 0))
                layout(placeable.width, placeable.height) {
                    val slot = list.topOf(ChipsKey)
                    val y = when {
                        list.scrolledPast(chipsIndex) -> stuckPx
                        slot != null -> maxOf(slot, stuckPx)
                        else -> constraints.maxHeight
                    }
                    placeable.place(0, y)
                }
            },
        )
    }
}

/** the store's own header: brand mark over a big "Store", with back, manage and add pills */
@Composable
internal fun StoreTitle(
    onBack: () -> Unit,
    onOpenManager: () -> Unit,
    onAddModule: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fontFamily = LocalAppFontFamily.current
    Column(modifier.fillMaxWidth().padding(horizontal = StorePadding).padding(bottom = 22.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(Color(0xFF1F1F23)).clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.back_content_desc), tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier
                        .height(38.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1F1F23))
                        .clickable(onClick = onOpenManager)
                        .padding(horizontal = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.GridView, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.module_store_manage_chip), color = Color.White, fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                Box(
                    Modifier.size(38.dp).clip(CircleShape).background(Color.White).clickable(onClick = onAddModule),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Add, stringResource(R.string.module_manager_add), tint = Color.Black, modifier = Modifier.size(20.dp))
                }
            }
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Image(
                    painter = painterResource(R.drawable.ic_itune_waves),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(Color.White),
                    modifier = Modifier.size(32.dp),
                )
                Text(
                    stringResource(R.string.module_store_title),
                    color = Color.White, fontFamily = fontFamily, fontWeight = FontWeight.Black, fontSize = 44.sp, lineHeight = 46.sp, letterSpacing = (-1.6).sp,
                )
            }
        }
    }
}

@Composable
internal fun StoreSearchField(query: String, onQuery: (String) -> Unit, modifier: Modifier = Modifier) {
    val focusManager = LocalFocusManager.current
    val fontFamily = LocalAppFontFamily.current
    Row(
        modifier = modifier.fillMaxWidth().height(StoreSearchHeight).clip(RoundedCornerShape(StoreSearchHeight / 2)).background(BrowserCard).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = BrowserSoft, modifier = Modifier.size(20.dp))
        Box(Modifier.weight(1f).padding(start = 10.dp), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(stringResource(R.string.module_browser_search), color = BrowserSoft, fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1)
            }
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                cursorBrush = SolidColor(Color.White),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                textStyle = TextStyle(color = Color.White, fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                Icons.Rounded.Close, stringResource(R.string.module_store_close_search), tint = Color.White,
                modifier = Modifier.size(22.dp).clip(CircleShape).clickable { onQuery("") },
            )
        }
    }
}

@Composable
private fun StoreVeil(veil: State<Float>, height: Dp) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer { alpha = veil.value }
            .drawWithCache {
                val scrim = Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.94f), 0.55f to Color.Black.copy(alpha = 0.72f), 1f to Color.Transparent)
                onDrawBehind { drawRect(scrim) }
            },
    )
}

@Composable
private fun StoreChips(categories: List<String>, selected: String?, onSelect: (String?) -> Unit, modifier: Modifier) {
    val scroll = rememberScrollState()
    Row(
        modifier.fillMaxWidth().height(StoreChipsHeight).horizontalScroll(scroll).padding(horizontal = StorePadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StoreChip(stringResource(R.string.module_browser_all), selected == null) { onSelect(null) }
        categories.forEach { name -> StoreChip(name, selected == name) { onSelect(name) } }
    }
}

@Composable
private fun StoreChip(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(StoreChipsHeight)
            .clip(RoundedCornerShape(StoreChipsHeight / 2))
            .background(if (on) BrowserChipOn else BrowserCard)
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (on) Color.White else BrowserSoft, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
    }
}
