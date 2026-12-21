// settings → module manager: the store card, a tile per kind of module, and a way to add more

package com.darkxvenom.itune.ui.settings.modules

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.R
import com.darkxvenom.itune.modules.InstalledPackInfo
import com.darkxvenom.itune.modules.ModuleCategories
import com.darkxvenom.itune.modules.ModuleCategory
import com.darkxvenom.itune.modules.ModuleEntry
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily

private val HubTileColor = Color(0xFF1A1A1D)

private val HubShelves = listOf(
    ModuleCategory.Looks, ModuleCategory.Sources, ModuleCategory.Packs,
    ModuleCategory.Integrations, ModuleCategory.AudioFx, ModuleCategory.Minigames,
)

@Composable
internal fun ModulesScreen(
    entries: List<ModuleEntry>,
    packs: List<InstalledPackInfo>,
    onOpenStore: () -> Unit,
    onOpenCategory: (ModuleCategory) -> Unit,
    onAddModule: () -> Unit,
    onBack: () -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    val counts = remember(entries, packs) {
        val byCategory = entries.groupingBy { ModuleCategories.of(it).onHub() }.eachCount()
        byCategory + (ModuleCategory.Packs to packs.size)
    }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val columns = when {
            maxWidth >= 900.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 1000.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = top + 12.dp, bottom = bottom + 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF1F1F23)).clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.back_content_desc), tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Text(
                stringResource(R.string.module_manager_title),
                fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 44.sp, lineHeight = 46.sp,
                letterSpacing = (-0.03).em, color = Color.White,
                modifier = Modifier.padding(top = 10.dp, bottom = 8.dp),
            )
            WideHubCard(
                title = stringResource(R.string.settings_module_store),
                leading = {
                    Box(
                        Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFFFA2D48), Color(0xFFFF6B8B)))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Storefront, null, tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                },
                onClick = onOpenStore,
            )
            HubShelves.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { category ->
                        ShelfTile(
                            category = category,
                            count = counts[category] ?: 0,
                            onClick = { onOpenCategory(category) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.Center) {
                Row(
                    Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF232327))
                        .clickable(onClick = onAddModule)
                        .padding(horizontal = 20.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("+", fontFamily = fontFamily, fontSize = 16.sp, color = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.module_manager_add), fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color.White)
                }
            }
            Text(
                stringResource(R.string.module_manager_make_one),
                fontFamily = fontFamily, fontSize = 12.sp, color = Color(0xFF8A8A8E),
                modifier = Modifier.align(Alignment.CenterHorizontally).clip(CircleShape).clickable(onClick = onAddModule).padding(10.dp),
            )
        }
    }
}

@Composable
private fun WideHubCard(title: String, leading: @Composable () -> Unit, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 82.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(HubTileColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(62.dp), contentAlignment = Alignment.Center) { leading() }
        Spacer(Modifier.width(16.dp))
        Text(title, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.Bold, fontSize = 23.sp, letterSpacing = (-0.02).em, color = Color.White)
    }
}

@Composable
private fun ShelfTile(category: ModuleCategory, count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .heightIn(min = 78.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(HubTileColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(category.icon(), null, tint = category.tint, modifier = Modifier.size(30.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(stringResource(category.label), fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 18.sp, color = Color.White, maxLines = 2)
            Text(pluralStringResource(R.plurals.module_manager_count, count, count), fontFamily = LocalAppFontFamily.current, fontSize = 11.sp, color = Color(0xFF8A8A8E))
        }
    }
}

private fun ModuleCategory.icon(): ImageVector = when (this) {
    ModuleCategory.Looks -> Icons.Rounded.AutoAwesome
    ModuleCategory.Sources -> Icons.Rounded.Power
    ModuleCategory.Packs -> Icons.Rounded.Inventory2
    ModuleCategory.Integrations -> Icons.Rounded.Sync
    ModuleCategory.AudioFx -> Icons.Rounded.GraphicEq
    ModuleCategory.Minigames -> Icons.Rounded.SportsEsports
    else -> Icons.Rounded.Extension
}

private val ModuleCategory.tint: Color
    get() = if (this == ModuleCategory.Looks) Color(0xFFF2D14B) else Color.White
