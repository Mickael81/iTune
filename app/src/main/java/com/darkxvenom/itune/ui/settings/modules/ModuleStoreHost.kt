// navigation host connecting Module Store, Store Detail, Rankings, Charts, Module Manager, Category Shelves, Module Detail, Updates Sheet, and Add Module Sheet

package com.darkxvenom.itune.ui.settings.modules

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.darkxvenom.itune.R
import com.darkxvenom.itune.modules.LinkCheck
import com.darkxvenom.itune.modules.ModuleCategory
import com.darkxvenom.itune.modules.ModuleManager
import com.darkxvenom.itune.modules.browser.FeedInstall
import com.darkxvenom.itune.modules.browser.FeedKind
import com.darkxvenom.itune.modules.browser.FeedModule
import com.darkxvenom.itune.modules.browser.FeedResult
import com.darkxvenom.itune.modules.browser.PackItem
import com.darkxvenom.itune.modules.browser.StoreChart
import kotlinx.coroutines.launch

sealed interface ModuleRoute {
    data object Browser : ModuleRoute
    data class StoreDetail(val postId: String) : ModuleRoute
    data class Ranking(val chart: StoreChart) : ModuleRoute
    data class Chart(val chart: StoreChart, val kind: FeedKind? = null) : ModuleRoute
    data object Manager : ModuleRoute
    data class Category(val category: ModuleCategory) : ModuleRoute
    data class ModuleDetail(val id: String) : ModuleRoute
    data class ModulePage(val moduleId: String, val pageId: String) : ModuleRoute
}

@Composable
fun ModuleStoreHost(
    initialRoute: ModuleRoute = ModuleRoute.Browser,
    onExit: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        ModuleManager.ensureInit(context)
        ModuleManager.loadStore(context, fresh = false)
    }

    val stack = remember(initialRoute) { mutableStateListOf(initialRoute) }
    val page by ModuleManager.feed.collectAsState()
    val entries by ModuleManager.entries.collectAsState()
    val packs by ModuleManager.installedPacks.collectAsState()
    val fetching by ModuleManager.fetching.collectAsState()
    val updating by ModuleManager.updating.collectAsState()
    val checkingUpdate by ModuleManager.checkingUpdate.collectAsState()
    val catalogUrls by ModuleManager.catalogUrls.collectAsState()

    var showAddSheet by remember { mutableStateOf(false) }
    var updatesSheetItems by remember { mutableStateOf<List<PendingUpdate>?>(null) }

    val current = stack.lastOrNull() ?: initialRoute

    fun pop() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex) else onExit()
    }

    fun push(route: ModuleRoute) {
        if (stack.lastOrNull() != route) stack.add(route)
    }

    val handleStoreAction: (FeedModule) -> Unit = { module ->
        when {
            module.install == FeedInstall.Web -> context.openExternalUrl(module.link ?: module.postUrl)
            module.install == FeedInstall.Pack -> push(ModuleRoute.StoreDetail(module.id))
            else -> scope.launch {
                val res = ModuleManager.fetchStoreModule(context, module)
                when (res) {
                    is LinkCheck.Ready -> {
                        val id = ModuleManager.install(context, res)
                        if (id != null) {
                            Toast.makeText(context, "Installed ${module.name}", Toast.LENGTH_SHORT).show()
                            if (!res.isCatalog) push(ModuleRoute.ModuleDetail(id))
                        } else {
                            Toast.makeText(context, context.getString(R.string.module_browser_fetch_failed, module.name), Toast.LENGTH_LONG).show()
                        }
                    }
                    is LinkCheck.Failed -> Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val handlePackItemAction: (FeedModule, PackItem) -> Unit = { module, item ->
        scope.launch {
            val res = ModuleManager.fetchPackItem(context, module, item)
            when (res) {
                is LinkCheck.Ready -> {
                    val id = ModuleManager.install(context, res)
                    if (id != null) {
                        Toast.makeText(context, "Installed ${item.name}", Toast.LENGTH_SHORT).show()
                        push(ModuleRoute.ModuleDetail(id))
                    } else {
                        Toast.makeText(context, context.getString(R.string.module_browser_fetch_failed, item.name), Toast.LENGTH_LONG).show()
                    }
                }
                is LinkCheck.Failed -> Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    BackHandler { pop() }

    val store = page as? FeedResult.Modules
    val added = remember(entries) { addedModules(entries) }

    AnimatedContent(
        targetState = current,
        transitionSpec = {
            (fadeIn(tween(180)) + slideInHorizontally(tween(220)) { it / 12 }) togetherWith
                (fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { -it / 16 })
        },
        label = "moduleRoute",
    ) { route ->
        when (route) {
            ModuleRoute.Browser -> ModuleBrowserScreen(
                page = page,
                fetching = fetching,
                entries = entries,
                catalogUrls = catalogUrls,
                onBack = ::pop,
                onRetry = { scope.launch { ModuleManager.loadStore(context, fresh = true) } },
                onOpenStoreItem = { push(ModuleRoute.StoreDetail(it.id)) },
                onOpenRanking = { push(ModuleRoute.Ranking(it)) },
                onOpenManager = { push(ModuleRoute.Manager) },
                onOpenAdd = { showAddSheet = true },
                onOpenUpdates = { updatesSheetItems = it },
                onAction = handleStoreAction,
            )
            is ModuleRoute.StoreDetail -> {
                val mod = store?.modules?.firstOrNull { it.id == route.postId }
                ModuleStoreScreen(
                    module = mod,
                    fetching = fetching,
                    entries = entries,
                    onAction = handleStoreAction,
                    onAddPackItem = handlePackItemAction,
                    onRemoveEntry = { entryId -> ModuleManager.remove(context, entryId) },
                    onFavourite = { m -> ModuleManager.toggleFavourite(context, m) },
                    onBack = ::pop,
                )
            }
            is ModuleRoute.Ranking -> ModuleRankingScreen(
                chart = route.chart,
                store = store,
                added = added,
                fetching = fetching,
                onOpen = { push(ModuleRoute.StoreDetail(it.id)) },
                onAction = handleStoreAction,
                onViewRank = { chart, kind -> push(ModuleRoute.Chart(chart, kind)) },
                onBack = ::pop,
            )
            is ModuleRoute.Chart -> ModuleChartScreen(
                chart = route.chart,
                store = store,
                added = added,
                fetching = fetching,
                kind = route.kind,
                onOpen = { push(ModuleRoute.StoreDetail(it.id)) },
                onAction = handleStoreAction,
                onBack = ::pop,
            )
            ModuleRoute.Manager -> ModulesScreen(
                entries = entries,
                packs = packs,
                onOpenStore = { push(ModuleRoute.Browser) },
                onOpenCategory = { push(ModuleRoute.Category(it)) },
                onAddModule = { showAddSheet = true },
                onBack = ::pop,
            )
            is ModuleRoute.Category -> ModuleCategoryScreen(
                category = route.category,
                entries = entries,
                packs = packs,
                onOpenEntry = { push(ModuleRoute.ModuleDetail(it.id)) },
                onToggleEntry = { entry, on -> ModuleManager.setEnabled(context, entry.id, on) },
                onRaiseEntry = { entry -> ModuleManager.raise(context, entry.id) },
                onRemoveEntry = { entry -> ModuleManager.remove(context, entry.id) },
                onTogglePack = { pack, on -> ModuleManager.setPackEnabled(context, pack.packId, on) },
                onRemovePack = { pack, withMods -> ModuleManager.removePack(context, pack.packId, withMods) },
                onAddModule = { showAddSheet = true },
                onBack = ::pop,
            )
            is ModuleRoute.ModuleDetail -> {
                val entry = entries.firstOrNull { it.id == route.id }
                ModuleScreen(
                    entry = entry,
                    updating = updating == route.id,
                    checking = checkingUpdate == route.id,
                    onBack = ::pop,
                    onRemoved = ::pop,
                    onOpenPage = { pageId -> push(ModuleRoute.ModulePage(route.id, pageId)) },
                )
            }
            is ModuleRoute.ModulePage -> {
                ModulePageOverlayDialog(
                    moduleId = route.moduleId,
                    pageId = route.pageId,
                    onNavigateRoute = { r ->
                        if (r.startsWith("module_page/")) {
                            val parts = r.removePrefix("module_page/").split("/", limit = 2)
                            if (parts.size == 2) push(ModuleRoute.ModulePage(android.net.Uri.decode(parts[0]), android.net.Uri.decode(parts[1])))
                        } else {
                            com.darkxvenom.itune.ui.player.styles.ModuleRouteRouter.open(r)
                        }
                    },
                    onDismiss = ::pop,
                )
            }
        }
    }

    if (showAddSheet) {
        FindModulesSheet(
            catalogUrls = catalogUrls,
            onOpenStore = if (current != ModuleRoute.Browser) ({ push(ModuleRoute.Browser) }) else null,
            onAdded = { id, isCatalog ->
                if (isCatalog) {
                    if (current != ModuleRoute.Browser) push(ModuleRoute.Browser)
                } else {
                    push(ModuleRoute.ModuleDetail(id))
                }
            },
            onDismiss = { showAddSheet = false },
        )
    }

    updatesSheetItems?.let { list ->
        ModuleUpdatesSheet(
            pending = list,
            entries = entries,
            updating = updating,
            fetching = fetching,
            onDismiss = { updatesSheetItems = null },
        )
    }
}
