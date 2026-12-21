// one shelf of the module manager: that category's modules (or packs) in one clean list, filtered by subcategory, sorted, prioritized, or removed

package com.darkxvenom.itune.ui.settings.modules

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.R
import com.darkxvenom.itune.modules.InstalledPackInfo
import com.darkxvenom.itune.modules.ModuleCategories
import com.darkxvenom.itune.modules.ModuleCategory
import com.darkxvenom.itune.modules.ModuleEntry
import com.darkxvenom.itune.modules.ModuleFlairs
import com.darkxvenom.itune.modules.ModuleOrigin
import com.darkxvenom.itune.modules.ModuleSubcategory
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily

private enum class ShelfSort { Yours, Name, Recent, Updates }
private const val AllRows = "all"

@Composable
internal fun ModuleCategoryScreen(
    category: ModuleCategory,
    entries: List<ModuleEntry>,
    packs: List<InstalledPackInfo>,
    onOpenEntry: (ModuleEntry) -> Unit,
    onToggleEntry: (ModuleEntry, Boolean) -> Unit,
    onRaiseEntry: (ModuleEntry) -> Unit,
    onRemoveEntry: (ModuleEntry) -> Unit,
    onTogglePack: (InstalledPackInfo, Boolean) -> Unit,
    onRemovePack: (InstalledPackInfo, Boolean) -> Unit,
    onAddModule: () -> Unit,
    onBack: () -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    var sort by rememberSaveable { mutableStateOf(ShelfSort.Yours) }
    var row by rememberSaveable(category) { mutableStateOf<String?>(null) }
    var removing by remember { mutableStateOf<ModuleEntry?>(null) }
    var removingPack by remember { mutableStateOf<InstalledPackInfo?>(null) }

    val shelf = remember(entries, category) { entries.filter { ModuleCategories.of(it).onHub() == category } }
    val rowsMap = remember(shelf) { shelf.mapNotNull { e -> ModuleCategories.subOf(e)?.let { e.id to it } }.toMap() }
    val rowChoices = remember(rowsMap) { ModuleSubcategory.of(category).filter { it in rowsMap.values } }
    val picked = rowChoices.firstOrNull { it.wire == row }
    val sorted = remember(shelf, sort, rowsMap, picked) {
        val inRow = if (picked == null) shelf else shelf.filter { rowsMap[it.id] == picked }
        when (sort) {
            ShelfSort.Yours -> inRow
            ShelfSort.Name -> inRow.sortedBy { it.name.lowercase() }
            ShelfSort.Recent -> inRow.sortedByDescending { it.installedAt }
            ShelfSort.Updates -> inRow.sortedByDescending { it.update != null }
        }
    }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = top + 68.dp, bottom = 120.dp, start = 20.dp, end = 20.dp),
        ) {
            Text(
                stringResource(category.label),
                fontFamily = fontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 36.sp,
                letterSpacing = (-1).sp,
                color = Color.White,
                modifier = Modifier.padding(bottom = 14.dp),
            )
            if (category == ModuleCategory.Packs) {
                if (packs.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        packs.forEach { pack ->
                            val providers = entries.filter { (it.origin as? ModuleOrigin.Pack)?.packId == pack.packId }
                            InstalledPackCard(
                                pack = pack,
                                on = providers.any { it.enabled },
                                onToggle = { onTogglePack(pack, it) },
                                onRemove = { removingPack = pack },
                            )
                            providers.forEach { entry ->
                                Row(
                                    Modifier.fillMaxWidth().padding(start = 22.dp).clip(RoundedCornerShape(12.dp)).clickable { onOpenEntry(entry) }.padding(vertical = 6.dp, horizontal = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ModuleLogo(entry.id, entry.name, size = 28, art = entry.icon)
                                    Spacer(Modifier.width(10.dp))
                                    Text(entry.name, fontFamily = fontFamily, fontSize = 14.sp, color = Color.White, modifier = Modifier.weight(1f))
                                    FlairRow(ModuleFlairs.of(entry).take(1), small = true)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                DashedSlot(stringResource(R.string.modules_import_pack), onClick = onAddModule, compact = packs.isNotEmpty())
            } else {
                if (rowChoices.size > 1) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ShelfChip(stringResource(R.string.module_sub_all), picked == null) { row = null }
                        rowChoices.forEach { sub ->
                            ShelfChip(stringResource(sub.label), picked == sub) { row = sub.wire.takeIf { it != AllRows } }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                if (shelf.size > 1) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ShelfChip(stringResource(R.string.shelf_sort_yours), sort == ShelfSort.Yours) { sort = ShelfSort.Yours }
                        ShelfChip(stringResource(R.string.shelf_sort_name), sort == ShelfSort.Name) { sort = ShelfSort.Name }
                        ShelfChip(stringResource(R.string.shelf_sort_recent), sort == ShelfSort.Recent) { sort = ShelfSort.Recent }
                        ShelfChip(stringResource(R.string.shelf_sort_updates), sort == ShelfSort.Updates) { sort = ShelfSort.Updates }
                    }
                    Spacer(Modifier.height(14.dp))
                }
                if (shelf.isEmpty()) {
                    DashedSlot(stringResource(R.string.shelf_empty), onClick = onAddModule)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        sorted.forEachIndexed { idx, entry ->
                            ShelfEntryCard(
                                entry = entry,
                                showRaise = idx > 0 && category == ModuleCategory.Looks && sort == ShelfSort.Yours,
                                onOpen = { onOpenEntry(entry) },
                                onToggle = { onToggleEntry(entry, it) },
                                onRaise = { onRaiseEntry(entry) },
                                onRemove = { removing = entry },
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    DashedSlot(stringResource(R.string.modules_add_more), onClick = onAddModule, compact = true)
                }
            }
        }
        BackButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart))
    }

    removing?.let { entry ->
        AlertDialog(
            onDismissRequest = { removing = null },
            containerColor = Color(0xFF1C1C1E),
            title = { Text(stringResource(R.string.module_remove_title, entry.name), color = Color.White, fontFamily = fontFamily, fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.module_remove_body), color = PageSoftText, fontFamily = fontFamily) },
            confirmButton = {
                TextButton(onClick = { onRemoveEntry(entry); removing = null }) {
                    Text(stringResource(R.string.module_remove_short), color = Color(0xFFFF8A80))
                }
            },
            dismissButton = {
                TextButton(onClick = { removing = null }) { Text(stringResource(R.string.modules_cancel), color = Color.White) }
            },
        )
    }

    removingPack?.let { pack ->
        val addedCount = entries.count { (it.origin as? ModuleOrigin.Pack)?.packId == pack.packId }
        var withModules by remember(pack.packId) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { removingPack = null },
            containerColor = Color(0xFF1C1C1E),
            title = { Text(stringResource(R.string.module_remove_title, pack.name), color = Color.White, fontFamily = fontFamily, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(stringResource(R.string.module_remove_body), color = PageSoftText, fontFamily = fontFamily)
                    if (addedCount > 0) {
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(pluralStringResource(R.plurals.modules_pack_remove_modules, addedCount, addedCount), color = Color.White, fontFamily = fontFamily, modifier = Modifier.weight(1f))
                            Switch(checked = withModules, onCheckedChange = { withModules = it })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onRemovePack(pack, withModules); removingPack = null }) {
                    Text(stringResource(R.string.module_remove_short), color = Color(0xFFFF8A80))
                }
            },
            dismissButton = {
                TextButton(onClick = { removingPack = null }) { Text(stringResource(R.string.modules_cancel), color = Color.White) }
            },
        )
    }
}

@Composable
private fun ShelfChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .height(32.dp)
            .clip(CircleShape)
            .background(if (selected) Color.White else Color(0xFF1F1F23))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) Color.Black else Color.White.copy(alpha = 0.78f),
            fontFamily = LocalAppFontFamily.current,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun ShelfEntryCard(
    entry: ModuleEntry,
    showRaise: Boolean,
    onOpen: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onRaise: () -> Unit,
    onRemove: () -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(ModuleRowColor)
            .clickable(onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModuleLogo(entry.id, entry.name, size = 50, art = entry.icon, corner = 0.24f)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    entry.name,
                    color = Color.White,
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(8.dp))
                StatusDot(statusColor(entry), size = 8.dp)
            }
            Text(
                moduleOrigin(entry),
                color = PageSoftText,
                fontFamily = fontFamily,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val flairs = remember(entry) { ModuleFlairs.of(entry) }
            if (flairs.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                FlairRow(flairs, small = true)
            }
        }
        if (showRaise) {
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(Color(0xFF26262B)).clickable(onClick = onRaise),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.ArrowUpward, stringResource(R.string.module_look_raise), tint = Color.White, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(6.dp))
        }
        Switch(checked = entry.enabled, onCheckedChange = onToggle)
        if (entry.removable) {
            Spacer(Modifier.width(4.dp))
            Box(
                Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onRemove),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Delete, stringResource(R.string.module_remove_short), tint = Color(0xFFFF8A80), modifier = Modifier.size(18.dp))
            }
        }
    }
}
