// the module store's updates sheet: waiting updates with Update per row and Update All

package com.darkxvenom.itune.ui.settings.modules

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.R
import com.darkxvenom.itune.modules.LinkCheck
import com.darkxvenom.itune.modules.ModuleEntry
import com.darkxvenom.itune.modules.ModuleManager
import com.darkxvenom.itune.modules.browser.FeedInstall
import com.darkxvenom.itune.modules.browser.FeedModule
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import kotlinx.coroutines.launch

private val BrowserDone = Color(0xFF3A3A3A)
private val SheetBg = Color(0xFF18181B)
private val SheetRowBg = Color(0xFF242428)

internal class PendingUpdate(
    val key: String,
    val name: String,
    val logoId: String,
    val icon: String?,
    val from: String?,
    val to: String?,
    val entry: ModuleEntry?,
    val post: FeedModule?,
) {
    val inPlace: Boolean get() = post == null && entry != null
}

internal fun pendingUpdates(store: List<FeedModule>, entries: List<ModuleEntry>, added: AddedModules): List<PendingUpdate> {
    val out = LinkedHashMap<String, PendingUpdate>()
    for (entry in entries) {
        val update = entry.update ?: continue
        out[entry.id] = PendingUpdate(entry.id, entry.name, entry.id, entry.icon, entry.version, update.version, entry, null)
    }
    val byId = entries.associateBy { it.id }
    for (module in store) {
        if (module.install != FeedInstall.Zip || actionFor(module, added) != BrowserAction.Update) continue
        val id = added.entryFor(module) ?: continue
        if (id in out) continue
        val entry = byId[id]
        out[id] = PendingUpdate(id, module.name, module.moduleId ?: module.id, module.icon, entry?.version, module.version, entry, module)
    }
    return out.values.toList()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ModuleUpdatesSheet(
    pending: List<PendingUpdate>,
    entries: List<ModuleEntry>,
    updating: String?,
    fetching: String?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fontFamily = LocalAppFontFamily.current
    val shown = remember { mutableStateListOf<PendingUpdate>() }
    LaunchedEffect(pending) {
        pending.forEach { update -> if (shown.none { it.key == update.key }) shown.add(update) }
    }
    val waitingKeys = remember(pending) { pending.mapTo(HashSet()) { it.key } }
    fun done(update: PendingUpdate) = entries.isNotEmpty() && update.key !in waitingKeys
    var runningAll by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SheetBg,
        contentColor = Color.White,
    ) {
        val left = shown.count { !done(it) }
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
            Text(
                if (left > 0) pluralStringResource(R.plurals.module_updates_available, left, left) else stringResource(R.string.module_updates_done),
                color = Color.White, fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = (-0.6).sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.module_updates_body), color = BrowserSoft, fontFamily = fontFamily, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                shown.forEach { update ->
                    val post = update.post
                    UpdateSheetRow(
                        update = update,
                        done = done(update),
                        busy = (runningAll && update.inPlace) || updating == update.entry?.id || (post != null && fetching == post.id),
                        onUpdate = {
                            val entry = update.entry
                            scope.launch {
                                when {
                                    post != null -> {
                                        val check = ModuleManager.fetchStoreModule(context, post)
                                        if (check is LinkCheck.Ready) {
                                            ModuleManager.install(context, check)
                                            Toast.makeText(context, context.getString(R.string.module_updated, post.name), Toast.LENGTH_SHORT).show()
                                        } else if (check is LinkCheck.Failed) {
                                            Toast.makeText(context, check.message, Toast.LENGTH_LONG).show()
                                        }
                                    }
                                    entry != null -> {
                                        val res = ModuleManager.update(context, entry.id)
                                        val msg = if (res is LinkCheck.Ready) context.getString(R.string.module_updated, entry.name)
                                        else context.getString(R.string.module_update_failed, entry.name, (res as? LinkCheck.Failed)?.message.orEmpty())
                                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        },
                    )
                }
            }
            if (shown.count { it.inPlace && !done(it) } >= 2) {
                Spacer(Modifier.height(16.dp))
                PillButton(
                    text = stringResource(R.string.module_updates_all),
                    filled = true,
                    enabled = !runningAll,
                    onClick = {
                        val waiting = shown.filter { it.inPlace && !done(it) }.mapNotNull { it.entry }
                        if (runningAll || waiting.isEmpty()) return@PillButton
                        runningAll = true
                        scope.launch {
                            val failed = waiting.count { ModuleManager.update(context, it.id) !is LinkCheck.Ready }
                            runningAll = false
                            val msg = if (failed == 0) R.string.module_updates_done else R.string.module_updates_some_failed
                            Toast.makeText(context, context.getString(msg), Toast.LENGTH_LONG).show()
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun UpdateSheetRow(update: PendingUpdate, done: Boolean, busy: Boolean, onUpdate: () -> Unit) {
    val fontFamily = LocalAppFontFamily.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SheetRowBg).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UpdateLogo(update, 42, Modifier)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(update.name, color = Color.White, fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val from = update.from?.takeIf { it.isNotBlank() }
            val to = update.to?.takeIf { it.isNotBlank() }
            val detail = if (from != null && to != null && from != to) {
                stringResource(R.string.module_store_update_versions, from, to)
            } else {
                stringResource(R.string.module_updates_newer)
            }
            Text(detail, color = BrowserSoft, fontFamily = fontFamily, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .height(30.dp)
                .widthIn(min = 72.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(if (done) BrowserDone else Color.White)
                .clickable(enabled = !busy && !done, onClick = onUpdate)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (busy) {
                CircularProgressIndicator(color = Color.Black, strokeWidth = 1.5.dp, modifier = Modifier.size(13.dp))
            } else {
                Text(
                    stringResource(if (done) R.string.module_updates_row_done else R.string.module_update),
                    color = if (done) BrowserSoft else Color.Black, fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1,
                )
            }
        }
    }
}
