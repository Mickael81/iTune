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

package com.darkxvenom.itune.ui.settings.modules

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.darkxvenom.itune.data.library.SettingsStore
import com.darkxvenom.itune.data.modules.InstalledModuleRecord
import com.darkxvenom.itune.data.modules.ModuleKind
import com.darkxvenom.itune.data.modules.ModuleStoreRepository
import com.darkxvenom.itune.data.modules.StoreModuleItem
import com.darkxvenom.itune.ui.artist.haptics.Haptic
import com.darkxvenom.itune.ui.artist.haptics.rememberHaptics
import com.darkxvenom.itune.ui.player.SFProDisplay
import com.darkxvenom.itune.ui.settings.AppleGlassSwitch
import kotlinx.coroutines.launch

private val HubBg = Color(0xFF000000)
private val HubTile = Color(0xFF1A1A1F)
private val HubTileAlt = Color(0xFF232329)
private val HubSoft = Color(0xFF8E8E95)

private enum class ModulesSubPage {
    HUB,
    STORE,
    CATEGORY,
    DETAIL,
}

@Composable
fun ModulesHubScreen(
    hasMiniPlayer: Boolean = false,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        ModuleStoreRepository.ensureInit(context)
        ModuleStoreRepository.refreshCatalogs(context)
    }

    val settings by SettingsStore.state.collectAsStateWithLifecycle()
    val installed by ModuleStoreRepository.installed.collectAsState()
    val catalog by ModuleStoreRepository.catalog.collectAsState()
    val loading by ModuleStoreRepository.loading.collectAsState()
    val statusMsg by ModuleStoreRepository.statusMessage.collectAsState()
    val favourites by ModuleStoreRepository.favourites.collectAsState()

    var page by remember { mutableStateOf(ModulesSubPage.HUB) }
    var activeCategory by remember { mutableStateOf<ModuleKind?>(null) }
    var selectedStoreItem by remember { mutableStateOf<StoreModuleItem?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showCatalogDialog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var storeFilter by remember { mutableStateOf<String?>(null) }
    var installingId by remember { mutableStateOf<String?>(null) }

    val localPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val res = ModuleStoreRepository.installFromLocalUri(context, uri)
                res.onSuccess {
                    haptics.play(Haptic.Confirm)
                    Toast.makeText(context, "Installed ${it.name}", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    haptics.play(Haptic.Reject)
                    Toast.makeText(context, "Install failed: ${it.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    BackHandler {
        when (page) {
            ModulesSubPage.DETAIL -> page = ModulesSubPage.STORE
            ModulesSubPage.STORE, ModulesSubPage.CATEGORY -> page = ModulesSubPage.HUB
            ModulesSubPage.HUB -> onBack()
        }
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomSpace = navBottom + if (hasMiniPlayer) 180.dp else 96.dp

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(HubBg),
    ) {
        when (page) {
            ModulesSubPage.HUB -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 18.dp, end = 18.dp, top = statusTop + 12.dp, bottom = bottomSpace),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HubCircleBack {
                        haptics.play(Haptic.Tap)
                        onBack()
                    }
                    Text(
                        text = "Modules",
                        color = Color.White,
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.Bold,
                        fontSize = 40.sp,
                        letterSpacing = (-1.2).sp,
                        modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
                    )

                    // Wide Store Card
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                Brush.linearGradient(listOf(Color(0xFF282832), Color(0xFF1A1A20))),
                            )
                            .border(0.8.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
                            .clickable {
                                haptics.play(Haptic.Select)
                                page = ModulesSubPage.STORE
                            }
                            .padding(horizontal = 18.dp, vertical = 18.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.12f)),
                        ) {
                            Icon(Icons.Rounded.Storefront, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Module Store",
                                color = Color.White,
                                fontFamily = SFProDisplay,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                            )
                            Text(
                                text = if (catalog.isEmpty()) "Add open catalogs, GitHub repos, ZIPs, or scripts"
                                else "${catalog.size} modules available • No sign-in required",
                                color = HubSoft,
                                fontFamily = SFProDisplay,
                                fontSize = 12.5.sp,
                            )
                        }
                    }

                    // Category shelf grid
                    val shelves = listOf(
                        ModuleKind.LOOK to Icons.Rounded.Palette,
                        ModuleKind.PLAYER to Icons.Rounded.PlayCircleOutline,
                        ModuleKind.SOURCE to Icons.Rounded.Public,
                        ModuleKind.AUDIO_FX to Icons.Rounded.GraphicEq,
                        ModuleKind.LYRICS to Icons.Rounded.Lyrics,
                        ModuleKind.PACK to Icons.Rounded.Inventory2,
                    )
                    shelves.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            pair.forEach { (kind, icon) ->
                                val count = installed.count { it.kind == kind }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(HubTile)
                                        .clickable {
                                            haptics.play(Haptic.Tap)
                                            activeCategory = kind
                                            page = ModulesSubPage.CATEGORY
                                        }
                                        .padding(16.dp),
                                ) {
                                    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                                    Spacer(Modifier.height(14.dp))
                                    Text(
                                        text = kind.label,
                                        color = Color.White,
                                        fontFamily = SFProDisplay,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                    )
                                    Text(
                                        text = "$count installed",
                                        color = HubSoft,
                                        fontFamily = SFProDisplay,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable {
                                    haptics.play(Haptic.Tap)
                                    showAddDialog = true
                                },
                        ) {
                            Icon(Icons.Rounded.Add, null, tint = Color.Black, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add URL / Repo", color = Color.Black, fontFamily = SFProDisplay, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(CircleShape)
                                .background(HubTileAlt)
                                .clickable {
                                    haptics.play(Haptic.Tap)
                                    localPicker.launch(arrayOf("application/zip", "application/json", "application/octet-stream", "*/*"))
                                },
                        ) {
                            Icon(Icons.Rounded.FolderOpen, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import File", color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(HubTile)
                            .clickable {
                                haptics.play(Haptic.Tap)
                                showCatalogDialog = true
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Catalog Feeds", color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
                            Text("Configure open JSON module catalog URLs", color = HubSoft, fontFamily = SFProDisplay, fontSize = 12.sp)
                        }
                        Icon(Icons.Rounded.Refresh, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(20.dp))
                    }
                }
            }

            ModulesSubPage.STORE -> {
                val filtered = remember(catalog, searchQuery, storeFilter, favourites) {
                    catalog.filter { item ->
                        val catOk = when (storeFilter) {
                            null -> true
                            "Saved" -> item.id in favourites
                            else -> item.kind.label.equals(storeFilter, ignoreCase = true)
                        }
                        val q = searchQuery.trim()
                        val qOk = q.isBlank() ||
                            item.name.contains(q, true) ||
                            item.description.contains(q, true) ||
                            item.author.contains(q, true)
                        catOk && qOk
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(
                        top = statusTop + 12.dp,
                        bottom = bottomSpace,
                        start = 18.dp,
                        end = 18.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            HubCircleBack {
                                haptics.play(Haptic.Tap)
                                page = ModulesSubPage.HUB
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                HubCircleIcon(Icons.Rounded.Add) { showAddDialog = true }
                                HubCircleIcon(Icons.Rounded.Refresh) {
                                    scope.launch { ModuleStoreRepository.refreshCatalogs(context) }
                                }
                            }
                        }
                    }
                    item {
                        Text(
                            text = "Store",
                            color = Color.White,
                            fontFamily = SFProDisplay,
                            fontWeight = FontWeight.Black,
                            fontSize = 42.sp,
                            letterSpacing = (-1.4).sp,
                        )
                        Text(
                            text = "Open modules — install directly with no account or signature check.",
                            color = HubSoft,
                            fontFamily = SFProDisplay,
                            fontSize = 13.sp,
                        )
                    }
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(HubTile)
                                .padding(horizontal = 14.dp),
                        ) {
                            Icon(Icons.Rounded.Search, null, tint = HubSoft, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(color = Color.White, fontFamily = SFProDisplay, fontSize = 14.sp),
                                cursorBrush = SolidColor(Color.White),
                                modifier = Modifier.weight(1f),
                                decorationBox = { inner ->
                                    if (searchQuery.isEmpty()) {
                                        Text("Search modules, looks, sources...", color = HubSoft, fontFamily = SFProDisplay, fontSize = 14.sp)
                                    }
                                    inner()
                                },
                            )
                        }
                    }
                    item {
                        val chips = listOf<String?>(null, "Saved") + ModuleKind.entries.map { it.label }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        ) {
                            chips.forEach { label ->
                                val selected = storeFilter == label
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .height(32.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) Color.White else HubTile)
                                        .clickable {
                                            haptics.play(Haptic.Tick)
                                            storeFilter = label
                                        }
                                        .padding(horizontal = 14.dp),
                                ) {
                                    Text(
                                        text = label ?: "All",
                                        color = if (selected) Color.Black else Color.White,
                                        fontFamily = SFProDisplay,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.5.sp,
                                    )
                                }
                            }
                        }
                    }
                    if (loading) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                            }
                        }
                    } else if (filtered.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(HubTile)
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = statusMsg ?: if (catalog.isEmpty()) "No catalog feeds added yet" else "No matching modules",
                                    color = Color.White,
                                    fontFamily = SFProDisplay,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                )
                                Text(
                                    text = "Add any open JSON catalog URL, paste a GitHub repository/release link, or import a local ZIP / JSON skin directly.",
                                    color = HubSoft,
                                    fontFamily = SFProDisplay,
                                    fontSize = 13.sp,
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .height(36.dp)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                            .clickable { showAddDialog = true }
                                            .padding(horizontal = 16.dp),
                                    ) {
                                        Text("Add Link", color = Color.Black, fontFamily = SFProDisplay, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .height(36.dp)
                                            .clip(CircleShape)
                                            .background(HubTileAlt)
                                            .clickable { showCatalogDialog = true }
                                            .padding(horizontal = 16.dp),
                                    ) {
                                        Text("Catalog Feeds", color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { item ->
                            val isInstalled = installed.any { it.id == item.id }
                            StoreModuleCard(
                                item = item,
                                isInstalled = isInstalled,
                                isBusy = installingId == item.id,
                                onOpen = {
                                    selectedStoreItem = item
                                    page = ModulesSubPage.DETAIL
                                },
                                onInstall = {
                                    if (isInstalled) {
                                        haptics.play(Haptic.Tap)
                                        selectedStoreItem = item
                                        page = ModulesSubPage.DETAIL
                                    } else {
                                        scope.launch {
                                            installingId = item.id
                                            val res = ModuleStoreRepository.installFromStoreItem(context, item)
                                            installingId = null
                                            res.onSuccess {
                                                haptics.play(Haptic.Confirm)
                                                Toast.makeText(context, "Installed ${it.name}", Toast.LENGTH_SHORT).show()
                                            }.onFailure {
                                                haptics.play(Haptic.Reject)
                                                Toast.makeText(context, "Failed: ${it.message}", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }

            ModulesSubPage.CATEGORY -> {
                val kind = activeCategory ?: ModuleKind.LOOK
                val itemsInKind = installed.filter { it.kind == kind }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 18.dp, end = 18.dp, top = statusTop + 12.dp, bottom = bottomSpace),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HubCircleBack {
                        haptics.play(Haptic.Tap)
                        page = ModulesSubPage.HUB
                    }
                    Text(
                        text = kind.label,
                        color = Color.White,
                        fontFamily = SFProDisplay,
                        fontWeight = FontWeight.Bold,
                        fontSize = 36.sp,
                    )
                    if (itemsInKind.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(HubTile)
                                .padding(20.dp),
                        ) {
                            Text(
                                text = "No ${kind.label.lowercase()} modules installed yet. Add one from the Store, a URL, or a local file.",
                                color = HubSoft,
                                fontFamily = SFProDisplay,
                                fontSize = 13.5.sp,
                            )
                        }
                    } else {
                        itemsInKind.forEach { rec ->
                            InstalledModuleRow(
                                record = rec,
                                onToggle = { on ->
                                    haptics.play(if (on) Haptic.ToggleOn else Haptic.ToggleOff)
                                    ModuleStoreRepository.toggleModuleEnabled(context, rec.id, on)
                                },
                                onActivateSkin = rec.skin?.let { skin ->
                                    {
                                        haptics.play(Haptic.Select)
                                        ModuleStoreRepository.selectActiveSkin(context, skin.id)
                                        SettingsStore.setString(context, SettingsStore.KEY_PLAYER_STYLE, SettingsStore.PLAYER_STYLE_MODULE)
                                        Toast.makeText(context, "Activated ${skin.name}", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onRemove = {
                                    haptics.play(Haptic.Reject)
                                    ModuleStoreRepository.removeModule(context, rec.id)
                                },
                            )
                        }
                    }
                }
            }

            ModulesSubPage.DETAIL -> {
                val item = selectedStoreItem
                if (item == null) {
                    page = ModulesSubPage.STORE
                } else {
                    val isInstalled = installed.any { it.id == item.id }
                    val isFav = item.id in favourites
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = bottomSpace),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .background(Color(0xFF1C1C22)),
                        ) {
                            val hero = item.bannerUrl ?: item.iconUrl
                            if (!hero.isNullOrBlank()) {
                                AsyncImage(
                                    model = hero,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.2f), Color.Black))),
                            )
                            Box(Modifier.padding(start = 18.dp, top = statusTop + 12.dp)) {
                                HubCircleBack { page = ModulesSubPage.STORE }
                            }
                        }
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(item.name, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.Bold, fontSize = 26.sp)
                                    Text("${item.author} • v${item.version} • ${item.kind.label}", color = HubSoft, fontFamily = SFProDisplay, fontSize = 13.sp)
                                }
                                HubCircleIcon(if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder) {
                                    haptics.play(Haptic.Like)
                                    ModuleStoreRepository.toggleFavourite(context, item.id)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clip(CircleShape)
                                        .background(if (isInstalled) HubTileAlt else Color.White)
                                        .clickable {
                                            if (isInstalled) {
                                                ModuleStoreRepository.removeModule(context, item.id)
                                                Toast.makeText(context, "Removed ${item.name}", Toast.LENGTH_SHORT).show()
                                            } else {
                                                scope.launch {
                                                    installingId = item.id
                                                    val res = ModuleStoreRepository.installFromStoreItem(context, item)
                                                    installingId = null
                                                    res.onSuccess {
                                                        haptics.play(Haptic.Confirm)
                                                        Toast.makeText(context, "Installed ${it.name}", Toast.LENGTH_SHORT).show()
                                                    }.onFailure {
                                                        haptics.play(Haptic.Reject)
                                                        Toast.makeText(context, "Failed: ${it.message}", Toast.LENGTH_LONG).show()
                                                    }
                                                }
                                            }
                                        },
                                ) {
                                    Text(
                                        text = when {
                                            installingId == item.id -> "Installing..."
                                            isInstalled -> "Remove"
                                            else -> "Get"
                                        },
                                        color = if (isInstalled) Color(0xFFFF6961) else Color.Black,
                                        fontFamily = SFProDisplay,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                    )
                                }
                            }
                            if (item.description.isNotBlank()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(HubTile)
                                        .padding(16.dp),
                                ) {
                                    Text("About", color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Spacer(Modifier.height(6.dp))
                                    Text(item.description, color = Color.White.copy(alpha = 0.82f), fontFamily = SFProDisplay, fontSize = 13.5.sp, lineHeight = 19.sp)
                                }
                            }
                            if (item.previews.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(item.previews) { pic ->
                                        AsyncImage(
                                            model = pic,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(width = 170.dp, height = 300.dp)
                                                .clip(RoundedCornerShape(20.dp))
                                                .background(HubTile),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        UrlInputDialog(
            title = "Install Module from URL",
            hint = "Paste a GitHub repo, ZIP, JS source, or JSON skin URL",
            initialValue = "",
            confirmLabel = "Install",
            onDismiss = { showAddDialog = false },
            onConfirm = { url ->
                showAddDialog = false
                scope.launch {
                    val res = ModuleStoreRepository.installFromUrl(context, url)
                    res.onSuccess {
                        haptics.play(Haptic.Confirm)
                        Toast.makeText(context, "Installed ${it.name}", Toast.LENGTH_SHORT).show()
                    }.onFailure {
                        haptics.play(Haptic.Reject)
                        Toast.makeText(context, "Failed: ${it.message}", Toast.LENGTH_LONG).show()
                    }
                }
            },
        )
    }

    if (showCatalogDialog) {
        UrlInputDialog(
            title = "Open Catalog Feeds",
            hint = "One JSON catalog URL per line (empty to clear)",
            initialValue = settings.moduleCatalogUrls,
            confirmLabel = "Save & Refresh",
            multiline = true,
            onDismiss = { showCatalogDialog = false },
            onConfirm = { text ->
                showCatalogDialog = false
                SettingsStore.setString(context, SettingsStore.KEY_MODULE_CATALOG_URLS, text)
                scope.launch { ModuleStoreRepository.refreshCatalogs(context) }
            },
        )
    }
}

@Composable
private fun StoreModuleCard(
    item: StoreModuleItem,
    isInstalled: Boolean,
    isBusy: Boolean,
    onOpen: () -> Unit,
    onInstall: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(HubTile)
            .clickable(onClick = onOpen)
            .padding(14.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(HubTileAlt),
        ) {
            if (!item.iconUrl.isNullOrBlank()) {
                AsyncImage(
                    model = item.iconUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(Icons.Rounded.Extension, null, tint = Color.White, modifier = Modifier.size(24.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.name, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${item.author} • ${item.kind.label}", color = HubSoft, fontFamily = SFProDisplay, fontSize = 12.sp, maxLines = 1)
            if (item.description.isNotBlank()) {
                Text(item.description, color = Color.White.copy(alpha = 0.72f), fontFamily = SFProDisplay, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(10.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .height(32.dp)
                .clip(CircleShape)
                .background(if (isInstalled) HubTileAlt else Color.White)
                .clickable(enabled = !isBusy, onClick = onInstall)
                .padding(horizontal = 14.dp),
        ) {
            if (isBusy) {
                CircularProgressIndicator(color = Color.Black, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
            } else {
                Text(
                    text = if (isInstalled) "Open" else "Get",
                    color = if (isInstalled) Color.White else Color.Black,
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                )
            }
        }
    }
}

@Composable
private fun InstalledModuleRow(
    record: InstalledModuleRecord,
    onToggle: (Boolean) -> Unit,
    onActivateSkin: (() -> Unit)?,
    onRemove: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(HubTile)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(HubTileAlt),
            ) {
                if (!record.iconUrl.isNullOrBlank()) {
                    AsyncImage(model = record.iconUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(Icons.Rounded.Extension, null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(record.name, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                Text("${record.author} • v${record.version}", color = HubSoft, fontFamily = SFProDisplay, fontSize = 12.sp)
            }
            AppleGlassSwitch(checked = record.enabled, onCheckedChange = onToggle)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onActivateSkin != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .height(32.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(onClick = onActivateSkin)
                        .padding(horizontal = 14.dp),
                ) {
                    Text("Use Look", color = Color.Black, fontFamily = SFProDisplay, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(32.dp)
                    .clip(CircleShape)
                    .background(Color(0x33FF453A))
                    .clickable(onClick = onRemove)
                    .padding(horizontal = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, null, tint = Color(0xFFFF8A80), modifier = Modifier.size(15.dp))
                    Text("Remove", color = Color(0xFFFF8A80), fontFamily = SFProDisplay, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun HubCircleBack(onClick: () -> Unit) {
    HubCircleIcon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, onClick = onClick)
}

@Composable
private fun HubCircleIcon(icon: ImageVector, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(HubTileAlt)
            .clickable(onClick = onClick),
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun UrlInputDialog(
    title: String,
    hint: String,
    initialValue: String,
    confirmLabel: String,
    multiline: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by remember { mutableStateOf(initialValue) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF1C1C22))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(24.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = Color.White, fontFamily = SFProDisplay, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Icon(Icons.Rounded.Close, null, tint = HubSoft, modifier = Modifier.size(20.dp).clickable { onDismiss() })
            }
            Text(hint, color = HubSoft, fontFamily = SFProDisplay, fontSize = 12.5.sp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (multiline) 110.dp else 46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(HubTileAlt)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = { value = it },
                    singleLine = !multiline,
                    textStyle = TextStyle(color = Color.White, fontFamily = SFProDisplay, fontSize = 13.5.sp),
                    cursorBrush = SolidColor(Color.White),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .clickable { onConfirm(value.trim()) },
            ) {
                Text(confirmLabel, color = Color.Black, fontFamily = SFProDisplay, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}
