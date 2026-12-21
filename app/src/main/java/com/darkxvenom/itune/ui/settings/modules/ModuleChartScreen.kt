// one of the store's charts on a page of its own

package com.darkxvenom.itune.ui.settings.modules

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.R
import com.darkxvenom.itune.modules.browser.FeedKind
import com.darkxvenom.itune.modules.browser.FeedModule
import com.darkxvenom.itune.modules.browser.FeedResult
import com.darkxvenom.itune.modules.browser.StoreChart
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily

private val ChartMaxWidth = 640.dp

@Composable
internal fun ModuleChartScreen(
    chart: StoreChart,
    store: FeedResult.Modules?,
    added: AddedModules,
    fetching: String?,
    kind: FeedKind? = null,
    onOpen: (FeedModule) -> Unit,
    onAction: (FeedModule) -> Unit,
    onBack: () -> Unit,
) {
    val list = remember(store, chart, kind) {
        store?.chartList(chart).orEmpty().let { all -> if (kind == null) all else all.filter { it.kind == kind } }
    }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val rows = remember(list) { list.withIndex().toList() }

    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = ChartMaxWidth),
            contentPadding = PaddingValues(top = statusTop + 68.dp, bottom = 140.dp),
        ) {
            item(key = "head", contentType = "head") {
                Text(
                    kind?.let { stringResource(R.string.module_store_chart_in, stringResource(chart.label), stringResource(it.storeLabel)) } ?: stringResource(chart.label),
                    color = Color.White, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.Black, fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-1).sp,
                    modifier = Modifier.padding(horizontal = StorePadding).padding(bottom = 18.dp),
                )
            }
            if (store != null && list.isEmpty()) {
                item(key = "empty", contentType = "note") {
                    BrowserNote(null, stringResource(R.string.module_chart_empty), Modifier.padding(horizontal = StorePadding))
                }
            }
            items(rows, key = { "row-${it.value.id}" }, contentType = { "ranked" }) { (index, module) ->
                Row(
                    Modifier.padding(horizontal = StorePadding, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RankNumber(index + 1)
                    BrowserRowCard(module, actionFor(module, added), fetching == module.id, onOpen, onAction, Modifier.weight(1f))
                }
            }
        }
        BackButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart))
    }
}

internal fun FeedResult.Modules.chartList(chart: StoreChart): List<FeedModule> = when (chart) {
    StoreChart.TopPicks -> this.chart
    StoreChart.Popular -> popular
    StoreChart.Trending -> trending
    StoreChart.Favourited -> favourited
    StoreChart.Newest -> newest
    else -> collections[chart].orEmpty()
}

@Composable
private fun RankNumber(place: Int, width: Dp = 38.dp) {
    Text(
        place.toString(),
        color = when (place) {
            1 -> Color(0xFFF2D14B)
            2 -> Color(0xFFE3E3E8)
            3 -> Color(0xFFE6A26B)
            else -> Color.White.copy(alpha = 0.35f)
        },
        fontFamily = LocalAppFontFamily.current,
        fontWeight = FontWeight.Black,
        fontSize = if (place <= 3) 30.sp else 24.sp,
        letterSpacing = (-1).sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.width(width),
    )
}

internal val StoreChart.label: Int
    get() = when (this) {
        StoreChart.TopPicks -> R.string.module_store_best
        StoreChart.Popular -> R.string.module_store_popular
        StoreChart.MustHave -> R.string.module_store_must_have
        StoreChart.HiRes -> R.string.module_store_hi_res
        StoreChart.Minigames -> R.string.module_store_minigame
        StoreChart.Trending -> R.string.module_store_trending
        StoreChart.Favourited -> R.string.module_store_favourited
        StoreChart.Newest -> R.string.module_store_newest
    }

internal val FeedKind.storeLabel: Int
    get() = when (this) {
        FeedKind.Look -> R.string.module_store_kind_look
        FeedKind.Player -> R.string.module_store_kind_player
        FeedKind.Source -> R.string.module_store_kind_source
        FeedKind.Other -> R.string.module_store_kind_other
    }

internal val StoreChart.blurb: Int
    get() = when (this) {
        StoreChart.TopPicks -> R.string.module_chart_top_picks_blurb
        StoreChart.Popular -> R.string.module_chart_popular_blurb
        StoreChart.MustHave -> R.string.module_chart_must_have_blurb
        StoreChart.HiRes -> R.string.module_chart_hi_res_blurb
        StoreChart.Minigames -> R.string.module_chart_minigames_blurb
        StoreChart.Trending -> R.string.module_chart_trending_blurb
        StoreChart.Favourited -> R.string.module_chart_favourited_blurb
        StoreChart.Newest -> R.string.module_chart_newest_blurb
    }

internal val StoreChart.tint: Color
    get() = when (this) {
        StoreChart.TopPicks -> Color(0xFFFFFFFF)
        StoreChart.Popular -> Color(0xFFFF8AD8)
        StoreChart.MustHave -> Color(0xFF69F0AE)
        StoreChart.HiRes -> Color(0xFF7CB8FF)
        StoreChart.Minigames -> Color(0xFFF2D14B)
        StoreChart.Trending -> Color(0xFFFF9F43)
        StoreChart.Favourited -> Color(0xFFFF6B8B)
        StoreChart.Newest -> Color(0xFF5AE4D0)
    }
