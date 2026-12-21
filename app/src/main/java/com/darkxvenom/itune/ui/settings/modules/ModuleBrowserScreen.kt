// the module store: its own header, rankings under an ambient glow, updates row, best in rows, search-by tiles, then every module under a search field and sticky category chips, each card sliding over to its previews

package com.darkxvenom.itune.ui.settings.modules

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.darkxvenom.itune.R
import com.darkxvenom.itune.modules.ModuleEntry
import com.darkxvenom.itune.modules.browser.FeedInstall
import com.darkxvenom.itune.modules.browser.FeedKind
import com.darkxvenom.itune.modules.browser.FeedModule
import com.darkxvenom.itune.modules.browser.FeedResult
import com.darkxvenom.itune.modules.browser.PackItem
import com.darkxvenom.itune.modules.browser.StoreChart
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily

private val StoreMaxWidth = 1100.dp
private val FeaturedPeek = 72.dp
private val FeaturedGap = 17.dp
private val FeaturedMaxWidth = 420.dp
private val GlowHeight = 420.dp
private val BestKinds = listOf(FeedKind.Source, FeedKind.Look)
private const val RankingRatio = 0.9f
private val RankingShade = Brush.verticalGradient(0f to Color.Transparent, 0.45f to Color.Black.copy(alpha = 0.15f), 1f to Color.Black.copy(alpha = 0.82f))
private val GlowShade = Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.65f), 0.5f to Color.Black.copy(alpha = 0.86f), 1f to Color.Black)

@Composable
internal fun ModuleBrowserScreen(
    page: FeedResult?,
    fetching: String?,
    entries: List<ModuleEntry>,
    catalogUrls: List<String>,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onOpenStoreItem: (FeedModule) -> Unit,
    onOpenRanking: (StoreChart) -> Unit,
    onOpenManager: () -> Unit,
    onOpenAdd: () -> Unit,
    onOpenUpdates: (List<PendingUpdate>) -> Unit,
    onAction: (FeedModule) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    val added = remember(entries) { addedModules(entries) }
    val list = rememberLazyListState()
    val picks = rememberLazyListState()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val pageWidth = min(LocalConfiguration.current.screenWidthDp.dp, StoreMaxWidth)
    val columns = when {
        pageWidth >= 900.dp -> 3
        pageWidth >= 600.dp -> 2
        else -> 1
    }
    val store = page as? FeedResult.Modules
    val favouritesChip = stringResource(R.string.module_store_favourites)
    val rows = remember(store, query, category, columns, favouritesChip) {
        store?.modules?.matching(query, category, favouritesChip).orEmpty().chunked(columns)
    }
    val chips = remember(store, favouritesChip) {
        val categories = store?.categories.orEmpty()
        if (store?.modules?.any { it.favourite } == true) listOf(favouritesChip) + categories else categories
    }
    val rankings = remember(store) { store?.let(::storeRankings).orEmpty() }
    val pending = remember(store, entries, added) { pendingUpdates(store?.modules.orEmpty(), entries, added) }
    val featuredWidth = min(pageWidth - StorePadding - FeaturedPeek, FeaturedMaxWidth)
    val halfPick = with(LocalDensity.current) { ((featuredWidth + FeaturedGap) / 2).toPx() }
    val focused by remember(picks, halfPick) {
        derivedStateOf { picks.firstVisibleItemIndex + if (picks.firstVisibleItemScrollOffset > halfPick) 1 else 0 }
    }
    val glow = rankings.getOrNull(focused)?.leader?.let { it.banner ?: it.icon }
    val bestRows = BestKinds.count { !store?.best?.get(it).isNullOrEmpty() }
    val chipsIndex = 1 + (if (rankings.isEmpty()) 0 else 1) + (if (pending.isEmpty()) 0 else 1) + bestRows + 1 + 1
    val veil = rememberVeil(list)

    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.TopCenter) {
        if (store != null) TopPicksGlow(glow, list)
        Box(Modifier.fillMaxSize().widthIn(max = StoreMaxWidth)) {
            LazyColumn(
                state = list,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = storeContentTop(statusTop), bottom = 140.dp),
            ) {
                item(key = "store-title", contentType = "store-title") {
                    StoreTitle(
                        onBack = onBack,
                        onOpenManager = onOpenManager,
                        onAddModule = onOpenAdd,
                    )
                }
                when (val current = page) {
                    null -> items(3, key = { "bone$it" }, contentType = { "bone" }) {
                        BrowserBoneCard(Modifier.padding(horizontal = StorePadding, vertical = 7.dp))
                    }
                    is FeedResult.Modules -> storeItems(
                        store = current,
                        rows = rows,
                        columns = columns,
                        rankings = rankings,
                        picks = picks,
                        featuredWidth = featuredWidth,
                        pending = pending,
                        onUpdates = { onOpenUpdates(pending) },
                        onChart = onOpenRanking,
                        added = added,
                        fetching = fetching,
                        onOpen = onOpenStoreItem,
                        onAction = onAction,
                        query = query,
                        onQuery = { query = it },
                        slideWidth = pageWidth,
                    )
                    FeedResult.Empty -> {
                        if (pending.isNotEmpty()) {
                            item(key = "updates-empty", contentType = "updates") {
                                UpdatesRow(pending, onClick = { onOpenUpdates(pending) }, modifier = Modifier.padding(horizontal = StorePadding, vertical = 8.dp))
                            }
                        }
                        item(key = "empty-store", contentType = "note") {
                            BrowserNote(
                                title = stringResource(R.string.modules_catalog_empty_title),
                                body = stringResource(R.string.modules_catalog_empty_body) +
                                    if (catalogUrls.isNotEmpty()) "\n\nLoaded URLs: ${catalogUrls.size}" else "",
                                modifier = Modifier.padding(horizontal = StorePadding),
                                primary = stringResource(R.string.modules_catalog_add_cta),
                                onPrimary = onOpenAdd,
                                secondary = stringResource(R.string.modules_catalog_manage_cta),
                                onSecondary = onOpenManager,
                            )
                        }
                        item(key = "open-mode-info", contentType = "note") {
                            BrowserNote(
                                title = stringResource(R.string.modules_rules_heading),
                                body = listOf(
                                    stringResource(R.string.modules_rule_1),
                                    stringResource(R.string.modules_rule_2),
                                    stringResource(R.string.modules_rule_3),
                                    stringResource(R.string.modules_rule_4),
                                    "",
                                    stringResource(R.string.modules_catalog_private_note),
                                ).joinToString("\n"),
                                modifier = Modifier.padding(horizontal = StorePadding),
                            )
                        }
                    }
                    FeedResult.Offline -> item(key = "offline", contentType = "note") {
                        BrowserNote(
                            title = null,
                            body = stringResource(R.string.module_browser_offline),
                            modifier = Modifier.padding(horizontal = StorePadding),
                            primary = stringResource(R.string.module_browser_try_again),
                            onPrimary = onRetry,
                            secondary = stringResource(R.string.modules_catalog_add_cta),
                            onSecondary = onOpenAdd,
                        )
                    }
                }
            }
            StoreChrome(
                statusTop = statusTop,
                list = list,
                chipsIndex = chipsIndex,
                veil = veil,
                showStore = store != null,
                categories = chips,
                category = category,
                onCategory = { category = it },
            )
        }
    }
}

private fun LazyListScope.storeItems(
    store: FeedResult.Modules,
    rows: List<List<FeedModule>>,
    columns: Int,
    rankings: List<StoreRanking>,
    picks: LazyListState,
    featuredWidth: Dp,
    pending: List<PendingUpdate>,
    onUpdates: () -> Unit,
    onChart: (StoreChart) -> Unit,
    added: AddedModules,
    fetching: String?,
    onOpen: (FeedModule) -> Unit,
    onAction: (FeedModule) -> Unit,
    query: String,
    onQuery: (String) -> Unit,
    slideWidth: Dp,
) {
    if (rankings.isNotEmpty()) {
        item(key = "rankings", contentType = "rankings") {
            RankingPager(rankings, picks, featuredWidth, onOpen = onChart)
        }
    }
    if (pending.isNotEmpty()) {
        item(key = "updates", contentType = "updates") {
            UpdatesRow(pending, onClick = onUpdates, modifier = Modifier.padding(start = StorePadding, end = StorePadding, bottom = 26.dp))
        }
    }
    for (kind in BestKinds) {
        val best = store.best[kind].orEmpty()
        if (best.isEmpty()) continue
        item(key = "best-${kind.name}", contentType = "best") {
            BestIn(kind, best, added, fetching, onOpen, onAction)
        }
    }
    item(key = "search-by", contentType = "search-by") {
        Column(Modifier.padding(start = StorePadding, end = StorePadding, bottom = 26.dp)) {
            BrowserSectionTitle(stringResource(R.string.module_store_search_by), Modifier.padding(bottom = 14.dp))
            SearchByTiles(store, onChart)
        }
    }
    item(key = CategoriesKey, contentType = "title") {
        Column(Modifier.fillMaxWidth().padding(horizontal = StorePadding)) {
            BrowserSectionTitle(stringResource(R.string.module_store_all))
            Spacer(Modifier.height(14.dp))
            StoreSearchField(query, onQuery)
            Spacer(Modifier.height(14.dp))
        }
    }
    item(key = ChipsKey, contentType = "chips") { Spacer(Modifier.height(StoreChipsHeight + 18.dp)) }
    if (rows.isEmpty()) {
        item(key = "nothing", contentType = "note") { BrowserNote(null, stringResource(R.string.module_browser_nothing), Modifier.padding(horizontal = StorePadding)) }
    }
    if (columns == 1) {
        items(rows, key = { "row-${it.first().id}" }, contentType = { "slide" }) { row ->
            val module = row.first()
            ModuleSlide(module, actionFor(module, added), fetching == module.id, onOpen, onAction, screenWidth = slideWidth, modifier = Modifier.padding(vertical = 7.dp))
        }
        return
    }
    items(rows, key = { "row-${it.first().id}" }, contentType = { "row" }) { row ->
        Row(Modifier.padding(horizontal = StorePadding, vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            row.forEach { module ->
                BrowserModuleCard(module, actionFor(module, added), fetching == module.id, onOpen, onAction, Modifier.weight(1f))
            }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun RankingPager(rankings: List<StoreRanking>, state: LazyListState, cardWidth: Dp, onOpen: (StoreChart) -> Unit) {
    LazyRow(
        state = state,
        flingBehavior = rememberSnapFlingBehavior(state, SnapPosition.Start),
        contentPadding = PaddingValues(start = StorePadding, end = StorePadding, bottom = 27.dp),
        horizontalArrangement = Arrangement.spacedBy(FeaturedGap),
    ) {
        items(rankings, key = { it.chart.wire }, contentType = { "ranking" }) { ranking ->
            RankingCard(ranking, Modifier.width(cardWidth), onClick = { onOpen(ranking.chart) })
        }
    }
}

@Composable
private fun RankingCard(ranking: StoreRanking, modifier: Modifier, onClick: () -> Unit) {
    val fontFamily = LocalAppFontFamily.current
    Box(modifier.aspectRatio(RankingRatio).clip(RoundedCornerShape(24.dp)).background(BrowserCard).clickable(onClick = onClick)) {
        val art = ranking.leader.banner ?: ranking.leader.icon
        if (!art.isNullOrBlank()) {
            AsyncImage(
                model = storeArtModel(art),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(Modifier.fillMaxSize().background(RankingShade))
        Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
            Text(
                stringResource(ranking.chart.label),
                color = Color.White, fontFamily = fontFamily, fontWeight = FontWeight.Black, fontSize = 34.sp, lineHeight = 36.sp, letterSpacing = (-1).sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(ranking.chart.blurb),
                color = Color.White.copy(alpha = 0.8f), fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 17.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BestIn(kind: FeedKind, modules: List<FeedModule>, added: AddedModules, fetching: String?, onOpen: (FeedModule) -> Unit, onAction: (FeedModule) -> Unit) {
    Column(Modifier.padding(start = StorePadding, end = StorePadding, bottom = 24.dp)) {
        Text(
            stringResource(R.string.module_store_best_in, stringResource(kind.storeLabel)),
            color = Color.White, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.Bold, fontSize = 20.sp, letterSpacing = (-0.5).sp,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            modules.forEach { module -> BrowserRowCard(module, actionFor(module, added), fetching == module.id, onOpen, onAction) }
        }
    }
}

internal class StoreRanking(val chart: StoreChart, val leader: FeedModule)

internal fun storeRankings(store: FeedResult.Modules): List<StoreRanking> =
    listOf(StoreChart.Trending, StoreChart.Favourited, StoreChart.Popular, StoreChart.TopPicks, StoreChart.MustHave, StoreChart.Newest)
        .mapNotNull { chart -> store.chartList(chart).firstOrNull()?.let { StoreRanking(chart, it) } }

@Composable
private fun TopPicksGlow(banner: String?, list: LazyListState) {
    Crossfade(
        targetState = banner,
        animationSpec = tween(700),
        label = "glow",
        modifier = Modifier
            .fillMaxWidth()
            .height(GlowHeight)
            .graphicsLayer {
                val reach = GlowHeight.toPx()
                val scrolled = if (list.firstVisibleItemIndex == 0) list.firstVisibleItemScrollOffset.toFloat() else reach
                alpha = (1f - scrolled / reach).coerceIn(0f, 1f)
                translationY = -scrolled * 0.5f
            },
    ) { picture ->
        if (picture == null) return@Crossfade
        AsyncImage(
            model = storeArtModel(picture),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().blur(48.dp).drawWithContent {
                drawContent()
                drawRect(GlowShade)
            },
        )
    }
}

internal fun List<FeedModule>.matching(query: String, category: String?, favouritesChip: String): List<FeedModule> {
    val needle = query.trim().lowercase()
    return filter { module ->
        val catOk = when {
            category == null -> true
            category == favouritesChip -> module.favourite
            else -> module.tags.any { it.equals(category, ignoreCase = true) } ||
                module.category?.equals(category, ignoreCase = true) == true
        }
        val queryOk = needle.isEmpty() ||
            module.name.lowercase().contains(needle) ||
            module.blurb.lowercase().contains(needle) ||
            module.author?.lowercase()?.contains(needle) == true ||
            module.tags.any { it.lowercase().contains(needle) }
        catOk && queryOk
    }
}

internal class AddedModules(
    val versions: Map<String, String>,
    val installedAt: Map<String, Long>,
    val updatable: Set<String>,
    val linkEntries: Map<String, String>,
) {
    fun entryFor(module: FeedModule): String? = when (module.install) {
        FeedInstall.Web, FeedInstall.Pack -> null
        FeedInstall.Link -> linkEntry(module.link) ?: zipEntry(module.moduleId ?: module.id)
        FeedInstall.Zip -> zipEntry(module.moduleId ?: module.id)
    }

    fun entryFor(item: PackItem): String? = if (item.isLink) linkEntry(item.link) ?: zipEntry(item.moduleId ?: item.id) else zipEntry(item.moduleId ?: item.id)

    private fun linkEntry(link: String?): String? = link?.let { linkEntries[linkKey(it)] }

    private fun zipEntry(moduleId: String?): String? =
        moduleId?.let { id -> listOf(id, "local." + id.lowercase().replace(UnsafeIdChars, "-")).firstOrNull { it in versions } }
}

private val UnsafeIdChars = Regex("[^a-z0-9._-]")

internal fun addedModules(entries: List<ModuleEntry>) = AddedModules(
    versions = entries.associate { it.id to it.version },
    installedAt = entries.associate { it.id to it.installedAt },
    updatable = entries.filter { it.update != null }.map { it.id }.toSet(),
    linkEntries = entries.mapNotNull { entry -> entry.source?.link?.let { linkKey(it) to entry.id } }.toMap(),
)

private fun linkKey(link: String): String {
    val bare = link.trim().lowercase().substringAfter("://").removePrefix("www.").trimEnd('/')
    return if (bare.startsWith("github.com/")) bare.split('/').take(3).joinToString("/") else bare
}

internal fun actionFor(module: FeedModule, added: AddedModules): BrowserAction {
    if (module.locked) return BrowserAction.Locked
    return when (module.install) {
        FeedInstall.Web -> BrowserAction.Open
        FeedInstall.Pack -> BrowserAction.View
        FeedInstall.Link -> linkedAction(added.entryFor(module), added)
        FeedInstall.Zip -> zipAction(added.entryFor(module), module.version, module.updated, added)
    }
}

internal fun actionFor(module: FeedModule, item: PackItem, added: AddedModules): BrowserAction {
    if (module.locked) return BrowserAction.Locked
    val entry = added.entryFor(item)
    return if (item.isLink) linkedAction(entry, added) else zipAction(entry, item.version, module.updated, added)
}

private fun linkedAction(entry: String?, added: AddedModules): BrowserAction = when {
    entry == null -> BrowserAction.Add
    entry in added.updatable -> BrowserAction.Update
    else -> BrowserAction.Added
}

private fun zipAction(entry: String?, version: String?, updated: Long?, added: AddedModules): BrowserAction {
    entry ?: return BrowserAction.Add
    val newerZip = updated != null && updated > (added.installedAt[entry] ?: Long.MAX_VALUE)
    val installed = added.versions[entry]
    val newerVersion = version != null && !installed.isNullOrBlank() && version != installed
    return if (newerZip || newerVersion) BrowserAction.Update else BrowserAction.Added
}

internal fun android.content.Context.openExternalUrl(url: String) {
    if (url.isBlank()) return
    runCatching {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure {
        Toast.makeText(this, "Could not open link", Toast.LENGTH_SHORT).show()
    }
}
