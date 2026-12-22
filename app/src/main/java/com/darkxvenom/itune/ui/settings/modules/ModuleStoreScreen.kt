// a module's store page: bleeding hero banner, icon, name, author, favourite/share, circular Get/Update/Remove button, facts bar, pack items, about card, and tall screenshots carousel

package com.darkxvenom.itune.ui.settings.modules

import android.content.Intent
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.darkxvenom.itune.R
import com.darkxvenom.itune.modules.ModuleEntry
import com.darkxvenom.itune.modules.ModuleFlairs
import com.darkxvenom.itune.modules.browser.FeedAi
import com.darkxvenom.itune.modules.browser.FeedInstall
import com.darkxvenom.itune.modules.browser.FeedModule
import com.darkxvenom.itune.modules.browser.PackItem
import com.darkxvenom.itune.modules.browser.isAiTag
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val StoreBannerHeight = 330.dp
private val HeaderOverlap = 118.dp
private val StorePageMaxWidth = 760.dp
private val PageCard = Color.White.copy(alpha = 0.14f)
private val PageInk = Color.White.copy(alpha = 0.90f)
private val PageSoft = Color.White.copy(alpha = 0.62f)
private val CardShape = RoundedCornerShape(26.dp)
private val PreviewShape = RoundedCornerShape(26.dp)
private val RemoveFill = Color(0x33FF453A)
private val RemoveInk = Color(0xFFFF8A80)
private val FavouriteRed = Color(0xFFFF5A7A)
private val DayMonthYear = SimpleDateFormat("dd - MM - yy", Locale.ROOT)

@Composable
internal fun ModuleStoreScreen(
    module: FeedModule?,
    fetching: String?,
    entries: List<ModuleEntry>,
    onAction: (FeedModule) -> Unit,
    onAddPackItem: (FeedModule, PackItem) -> Unit,
    onRemoveEntry: (String) -> Unit,
    onFavourite: (FeedModule) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val added = remember(entries) { addedModules(entries) }
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    val scroll = rememberScrollState()
    var removing by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(Color(0xFF0A0A0D))) {
        val column = Modifier.widthIn(max = StorePageMaxWidth).fillMaxWidth().padding(horizontal = 24.dp)
        Column(Modifier.fillMaxSize().verticalScroll(scroll), horizontalAlignment = Alignment.CenterHorizontally) {
            StoreBannerArt(module?.banner ?: module?.icon)
            if (module == null) {
                Text(stringResource(R.string.module_store_gone), color = PageSoft, fontFamily = LocalAppFontFamily.current, fontSize = 15.sp, modifier = column.padding(top = 24.dp))
                return@Column
            }
            val action = actionFor(module, added)
            val entry = added.entryFor(module)
            Column(column.pullUp(HeaderOverlap)) {
                StoreHeader(
                    module = module,
                    action = action,
                    fetching = fetching == module.id,
                    onAction = { onAction(module) },
                    onRemove = { removing = true },
                    onFavourite = { onFavourite(module) },
                    onShare = { context.shareModule(module) },
                )
                Spacer(Modifier.height(22.dp))
                StoreFacts(module)
                if (action == BrowserAction.Update) {
                    Spacer(Modifier.height(22.dp))
                    UpdateNotice(module, installed = entry?.let { added.versions[it] }, fetching = fetching == module.id) { onAction(module) }
                }
                if (module.install == FeedInstall.Pack && module.pack.isNotEmpty()) {
                    Spacer(Modifier.height(24.dp))
                    PackList(module, added, fetching) { item -> onAddPackItem(module, item) }
                }
                Spacer(Modifier.height(if (action == BrowserAction.Update) 14.dp else 26.dp))
                AboutCard(module)
            }
            if (removing && entry != null) {
                AlertDialog(
                    onDismissRequest = { removing = false },
                    containerColor = Color.Black,
                    title = { Text(stringResource(R.string.module_remove_title, module.name), color = Color.White, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.Bold) },
                    text = { Text(stringResource(R.string.module_remove_body), color = PageSoft, fontFamily = LocalAppFontFamily.current) },
                    confirmButton = {
                        TextButton(onClick = { onRemoveEntry(entry); removing = false }) {
                            Text(stringResource(R.string.module_remove_short), color = RemoveInk)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { removing = false }) {
                            Text(stringResource(R.string.modules_cancel), color = Color.White)
                        }
                    },
                )
            }
            if (module.previews.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                StorePreviews(module, column, wide)
            }
            if (module.postUrl.isNotBlank()) {
                Spacer(Modifier.height(22.dp))
                Box(column) {
                    Box(
                        Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(26.dp)).background(PageCard).clickable { context.openExternalUrl(module.postUrl) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.module_store_open_source), color = PageInk, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    }
                }
            }
            Spacer(Modifier.height(100.dp))
        }
        BackButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart))
    }
}

@Composable
private fun StoreBannerArt(picture: String?) {
    val fade = Brush.verticalGradient(0f to Color.Black, 0.6f to Color.Black, 1f to Color.Transparent)
    Box(
        Modifier
            .fillMaxWidth()
            .height(StoreBannerHeight)
            .background(Color(0xFF1A1A22))
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(fade, blendMode = BlendMode.DstIn)
            },
    ) {
        if (!picture.isNullOrBlank()) {
            AsyncImage(model = storeArtModel(picture), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun StoreHeader(
    module: FeedModule,
    action: BrowserAction,
    fetching: Boolean,
    onAction: () -> Unit,
    onRemove: () -> Unit,
    onFavourite: () -> Unit,
    onShare: () -> Unit,
) {
    val fontFamily = LocalAppFontFamily.current
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ModuleLogo(module.moduleId ?: module.id, module.name, size = 96, art = module.icon, corner = 0.26f)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    module.name, color = Color.White, fontFamily = fontFamily, fontWeight = FontWeight.Bold,
                    fontSize = 26.sp, lineHeight = 30.sp, letterSpacing = (-0.8).sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                module.author?.let {
                    Spacer(Modifier.height(2.dp))
                    Text(stringResource(R.string.module_browser_by, it), color = PageSoft, fontFamily = fontFamily, fontWeight = FontWeight.Medium, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (action != BrowserAction.View) {
                GetButton(
                    action = action,
                    fetching = fetching,
                    onClick = if (action == BrowserAction.Added) onRemove else onAction,
                    modifier = Modifier.weight(1f),
                )
            }
            RoundAction(
                icon = if (module.favourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                tint = if (module.favourite) FavouriteRed else Color.White,
                label = stringResource(if (module.favourite) R.string.module_store_unfavourite else R.string.module_store_favourite),
                count = module.favourites,
                onClick = onFavourite,
            )
            RoundAction(icon = Icons.Rounded.Share, tint = Color.White, label = stringResource(R.string.module_store_share), onClick = onShare)
        }
    }
}

@Composable
private fun RoundAction(icon: ImageVector, tint: Color, label: String, onClick: () -> Unit, count: Int = 0) {
    Row(
        Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(PageCard)
            .clickable(onClickLabel = label, onClick = onClick)
            .padding(horizontal = if (count > 0) 12.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
        if (count > 0) {
            Spacer(Modifier.width(6.dp))
            Text(compactCount(count), color = PageInk, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        }
    }
}

private fun android.content.Context.shareModule(module: FeedModule) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "${module.name} ${module.postUrl}".trim())
    runCatching { startActivity(Intent.createChooser(send, module.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@Composable
private fun UpdateNotice(module: FeedModule, installed: String?, fetching: Boolean, onUpdate: () -> Unit) {
    val fontFamily = LocalAppFontFamily.current
    Row(
        Modifier.fillMaxWidth().clip(CardShape).background(PageCard).padding(start = 20.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Update, null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.module_store_update_title), color = Color.White, fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            val known = installed?.takeIf { it.isNotBlank() }
            val detail = if (known != null && module.version != null && known != module.version) {
                stringResource(R.string.module_store_update_versions, known, module.version)
            } else {
                stringResource(R.string.module_store_update_newer)
            }
            Text(detail, color = PageSoft, fontFamily = fontFamily, fontSize = 13.sp, lineHeight = 17.sp)
        }
        Spacer(Modifier.width(10.dp))
        ActionPill(BrowserAction.Update, fetching, onClick = onUpdate)
    }
}

@Composable
private fun GetButton(action: BrowserAction, fetching: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val (icon, label) = when (action) {
        BrowserAction.Add -> Icons.Rounded.Download to R.string.module_browser_install
        BrowserAction.Update -> Icons.Rounded.Update to R.string.module_browser_update
        BrowserAction.Added -> Icons.Rounded.Delete to R.string.module_remove
        BrowserAction.Locked -> Icons.Rounded.Lock to R.string.module_browser_locked
        BrowserAction.Open -> Icons.Rounded.Language to R.string.module_browser_open
        BrowserAction.View -> Icons.Rounded.Download to R.string.module_browser_view
    }
    val (fill, ink) = when (action) {
        BrowserAction.Added -> RemoveFill to RemoveInk
        BrowserAction.Locked -> PageCard to Color.White
        else -> Color.White to Color.Black
    }
    Row(
        modifier
            .height(38.dp)
            .clip(RoundedCornerShape(19.dp))
            .background(fill)
            .clickable(enabled = !fetching, onClick = onClick)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (fetching) {
            CircularProgressIndicator(color = ink, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
        } else {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
            Text(
                stringResource(label),
                color = ink,
                fontFamily = LocalAppFontFamily.current,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun StoreFacts(module: FeedModule) {
    val context = LocalContext.current
    val size = remember(module.size) { module.size?.let { Formatter.formatShortFileSize(context, it) } }
    val date = remember(module.updated) { module.updated?.let { DayMonthYear.format(Date(it)) } }
    val install = stringResource(
        when (module.install) {
            FeedInstall.Zip -> R.string.module_store_install_zip
            FeedInstall.Link -> R.string.module_store_install_link
            FeedInstall.Web -> R.string.module_store_install_web
            FeedInstall.Pack -> R.string.module_store_install_pack
        },
    )
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val flairs = remember(module.tags) { module.tags.filterNot(::isAiTag) }
        if (flairs.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                ModuleFlairs.ofTags(flairs.take(2)).forEach { flair -> FlairPill(flair, small = true) }
            }
            FactLine()
        }
        if (module.ai != FeedAi.None) {
            Column {
                Text(stringResource(R.string.module_store_note).uppercase(), color = PageSoft, fontFamily = LocalAppFontFamily.current, fontSize = 10.sp)
                Text(
                    stringResource(if (module.ai == FeedAi.Full) R.string.module_store_ai_full else R.string.module_store_ai_contains).uppercase(),
                    color = PageInk, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 16.sp,
                    modifier = Modifier.widthIn(max = 150.dp),
                )
            }
            FactLine()
        }
        size?.let { BigFact(it); FactLine() }
        BigFact(install)
        date?.let { FactLine(); DateFact(it) }
    }
}

@Composable
private fun FactLine() {
    Box(Modifier.padding(horizontal = 14.dp).width(1.5.dp).fillMaxHeight().background(PageSoft))
}

@Composable
private fun BigFact(text: String) {
    Text(text, color = PageInk, fontFamily = LocalAppFontFamily.current, fontSize = 26.sp, letterSpacing = (-0.8).sp, maxLines = 1)
}

@Composable
private fun DateFact(date: String) {
    Column {
        Text(stringResource(R.string.module_store_updated), color = PageSoft, fontFamily = LocalAppFontFamily.current, fontSize = 10.sp)
        Text(date, color = PageInk, fontFamily = LocalAppFontFamily.current, fontSize = 17.sp, maxLines = 1)
    }
}

@Composable
private fun PackList(module: FeedModule, added: AddedModules, fetching: String?, onAdd: (PackItem) -> Unit) {
    Text(stringResource(R.string.module_store_pack_title), color = Color.White, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.Bold, fontSize = 21.sp, letterSpacing = (-0.5).sp)
    Spacer(Modifier.height(12.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        module.pack.forEach { item ->
            PackRow(item, actionFor(module, item, added), fetching == "${module.id}:${item.id}") { onAdd(item) }
        }
    }
}

@Composable
private fun PackRow(item: PackItem, action: BrowserAction, fetching: Boolean, onAction: () -> Unit) {
    val context = LocalContext.current
    val detail = if (item.isLink) {
        stringResource(R.string.module_store_pack_link)
    } else {
        remember(item) { listOfNotNull(item.version, item.size?.let { Formatter.formatShortFileSize(context, it) }).joinToString(" · ") }
    }
    Row(Modifier.fillMaxWidth().clip(CardShape).background(PageCard).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        ModuleLogo(item.moduleId ?: item.id, item.name, size = 52, art = item.icon, corner = 0.28f)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.name, color = Color.White, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail.isNotBlank()) Text(detail, color = PageSoft, fontFamily = LocalAppFontFamily.current, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(10.dp))
        ActionPill(action, fetching, onClick = onAction)
    }
}

@Composable
private fun AboutCard(module: FeedModule) {
    Column(Modifier.fillMaxWidth().clip(CardShape).background(PageCard).padding(horizontal = 22.dp, vertical = 18.dp)) {
        Text(stringResource(R.string.module_store_about), color = Color.White, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.Bold, fontSize = 21.sp, letterSpacing = (-0.5).sp)
        Spacer(Modifier.height(6.dp))
        if (module.description.isNotBlank()) {
            Text(module.blurb.ifBlank { module.description }, color = PageInk, fontFamily = LocalAppFontFamily.current, fontSize = 14.sp, lineHeight = 20.sp)
        } else {
            Text(stringResource(R.string.module_store_no_about), color = PageSoft, fontFamily = LocalAppFontFamily.current, fontSize = 14.sp)
        }
    }
}

@Composable
private fun StorePreviews(module: FeedModule, column: Modifier, wide: Boolean) {
    val width: Dp = if (wide) 220.dp else 170.dp
    Text(stringResource(R.string.module_store_previews), color = Color.White, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.Bold, fontSize = 21.sp, letterSpacing = (-0.5).sp, modifier = column)
    Spacer(Modifier.height(12.dp))
    val description = stringResource(R.string.module_store_preview, module.name)
    val row = rememberLazyListState()
    LazyRow(
        Modifier.widthIn(max = StorePageMaxWidth).fillMaxWidth(),
        state = row,
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(module.previews, key = { it }, contentType = { "preview" }) { picture ->
            val isBannerPreview = picture.contains("_banner", ignoreCase = true)
            AsyncImage(
                model = storeArtModel(picture),
                contentDescription = description,
                contentScale = ContentScale.Crop,
                modifier = if (isBannerPreview) {
                    Modifier.width(if (wide) 320.dp else 280.dp).aspectRatio(16f / 9f).clip(PreviewShape).background(PageCard)
                } else {
                    Modifier.width(width).height(width * 1.9f).clip(PreviewShape).background(PageCard)
                },
            )
        }
    }
}

internal fun Modifier.pullUp(by: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val lift = by.roundToPx()
    layout(placeable.width, (placeable.height - lift).coerceAtLeast(0)) { placeable.place(0, -lift) }
}
