// a store ranking on its own page: hero leader at the top, then each type's top three with View Rank

package com.darkxvenom.itune.ui.settings.modules

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.darkxvenom.itune.R
import com.darkxvenom.itune.modules.browser.FeedKind
import com.darkxvenom.itune.modules.browser.FeedModule
import com.darkxvenom.itune.modules.browser.FeedResult
import com.darkxvenom.itune.modules.browser.StoreChart
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily

private val RankKinds = listOf(FeedKind.Look, FeedKind.Player, FeedKind.Source, FeedKind.Other)
private const val PerSection = 3
private val HeroHeight = 310.dp
private val HeroShade = Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.15f), 0.55f to Color.Black.copy(alpha = 0.45f), 1f to Color.Black)
private val SlideMaxWidth = 560.dp

@Composable
internal fun ModuleRankingScreen(
    chart: StoreChart,
    store: FeedResult.Modules?,
    added: AddedModules,
    fetching: String?,
    onOpen: (FeedModule) -> Unit,
    onAction: (FeedModule) -> Unit,
    onViewRank: (StoreChart, FeedKind) -> Unit,
    onBack: () -> Unit,
) {
    val ranking = remember(store, chart) { store?.chartList(chart).orEmpty() }
    val sections = remember(ranking) {
        RankKinds.map { kind -> kind to ranking.filter { it.kind == kind }.take(PerSection) }.filter { it.second.isNotEmpty() }
    }
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val slideWidth = min(LocalConfiguration.current.screenWidthDp.dp, SlideMaxWidth)
    val trend = chart == StoreChart.Trending

    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.TopCenter) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 140.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            item(key = "hero", contentType = "hero") { RankingHero(chart, ranking.firstOrNull(), statusTop) }
            if (store != null && sections.isEmpty()) {
                item(key = "nothing", contentType = "note") {
                    BrowserNote(
                        null,
                        stringResource(if (trend) R.string.module_store_trending_nothing else R.string.module_chart_empty),
                        Modifier.padding(horizontal = StorePadding),
                    )
                }
            }
            sections.forEach { (kind, list) ->
                item(key = "title-${kind.name}", contentType = "title") {
                    SectionTitle(chart, kind, Modifier.widthIn(max = slideWidth), onRank = { onViewRank(chart, kind) })
                }
                items(list, key = { "${kind.name}-${it.id}" }, contentType = { "slide" }) { module ->
                    ModuleSlide(
                        module, actionFor(module, added), fetching == module.id, onOpen, onAction,
                        screenWidth = slideWidth,
                        modifier = Modifier.widthIn(max = slideWidth).padding(bottom = 14.dp),
                        trend = trend,
                    )
                }
            }
        }
        BackButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart))
    }
}

@Composable
private fun RankingHero(chart: StoreChart, leader: FeedModule?, statusTop: Dp) {
    val fontFamily = LocalAppFontFamily.current
    Box(Modifier.fillMaxWidth().height(HeroHeight + statusTop).background(BrowserCard)) {
        val art = leader?.banner ?: leader?.icon
        if (!art.isNullOrBlank()) {
            AsyncImage(
                model = storeArtModel(art),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(Modifier.fillMaxSize().background(HeroShade))
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = StorePadding).padding(bottom = 18.dp)) {
            Text(
                stringResource(chart.label),
                color = Color.White, fontFamily = fontFamily, fontWeight = FontWeight.Black, fontSize = 40.sp, letterSpacing = (-1.2).sp,
            )
            Text(
                stringResource(chart.blurb),
                color = Color.White.copy(alpha = 0.85f), fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 19.sp,
                modifier = Modifier.widthIn(max = 340.dp),
            )
        }
    }
}

@Composable
private fun SectionTitle(chart: StoreChart, kind: FeedKind, modifier: Modifier, onRank: () -> Unit) {
    val fontFamily = LocalAppFontFamily.current
    Row(modifier.fillMaxWidth().padding(horizontal = StorePadding).padding(top = 24.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.module_store_chart_in, stringResource(chart.label), stringResource(kind.storeLabel)),
            color = Color.White, fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, letterSpacing = (-0.5).sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            stringResource(R.string.module_store_view_rank),
            color = Color.White.copy(alpha = 0.85f), fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp,
            modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(BrowserCard).clickable(onClick = onRank).padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}
