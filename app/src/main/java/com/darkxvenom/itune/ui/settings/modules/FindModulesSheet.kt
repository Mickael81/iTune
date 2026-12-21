// "add new module": add from file (.zip/.json/.js/.pack), add by link (open catalog JSON, GitHub repo, direct URL), browse store, confirm install — zero verification gates

package com.darkxvenom.itune.ui.settings.modules

import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.R
import com.darkxvenom.itune.modules.LinkCheck
import com.darkxvenom.itune.modules.ModuleManager
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import kotlinx.coroutines.launch

private val SheetBg = Color(0xFF161618)
private val TileBg = Color(0xFF232327)
private val ProblemColor = Color(0xFFFF8A80)

private sealed interface AddStep {
    data object Home : AddStep
    data object ByLink : AddStep
    data class Confirm(val ready: LinkCheck.Ready) : AddStep
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FindModulesSheet(
    catalogUrls: List<String>,
    onOpenStore: (() -> Unit)?,
    onAdded: (String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val fontFamily = LocalAppFontFamily.current

    var step by remember { mutableStateOf<AddStep>(AddStep.Home) }
    var linkDraft by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        problem = null
        val displayName = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
        scope.launch {
            val res = ModuleManager.inspectLocalUri(context, uri, displayName)
            busy = false
            when (res) {
                is LinkCheck.Ready -> step = AddStep.Confirm(res)
                is LinkCheck.Failed -> problem = res.message
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SheetBg,
        contentColor = Color.White,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
            AnimatedContent(
                targetState = step,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "addStep",
            ) { current ->
                when (current) {
                    AddStep.Home -> Column(Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.modules_add_new_title), fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp, letterSpacing = (-0.6).sp, color = Color.White)
                        Spacer(Modifier.height(16.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AddTile(Icons.Rounded.FolderZip, stringResource(R.string.modules_add_zip_tile), Modifier.weight(1f)) {
                                problem = null
                                filePicker.launch(arrayOf("*/*"))
                            }
                            AddTile(Icons.Rounded.Link, stringResource(R.string.modules_add_link_tile), Modifier.weight(1f)) {
                                problem = null
                                step = AddStep.ByLink
                            }
                        }
                        if (onOpenStore != null) {
                            Spacer(Modifier.height(12.dp))
                            PillButton(stringResource(R.string.modules_browse_store_tile), icon = Icons.Rounded.Storefront, onClick = {
                                onDismiss()
                                onOpenStore()
                            })
                        }
                        if (catalogUrls.isNotEmpty()) {
                            Spacer(Modifier.height(18.dp))
                            Text(stringResource(R.string.modules_catalog_title), fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PageSoftText)
                            Spacer(Modifier.height(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                catalogUrls.forEach { url ->
                                    Row(
                                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(TileBg).padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(url, color = Color.White.copy(alpha = 0.85f), fontFamily = fontFamily, fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(1f))
                                        Spacer(Modifier.width(8.dp))
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Remove catalog",
                                            tint = ProblemColor,
                                            modifier = Modifier.size(18.dp).clickable {
                                                scope.launch { ModuleManager.removeCatalogUrl(context, url) }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                        Text(stringResource(R.string.modules_rules_heading), fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            listOf(
                                stringResource(R.string.modules_rule_1),
                                stringResource(R.string.modules_rule_2),
                                stringResource(R.string.modules_rule_3),
                                stringResource(R.string.modules_rule_4),
                            ).joinToString("\n"),
                            fontFamily = fontFamily, fontSize = 12.sp, lineHeight = 18.sp, color = PageSoftText,
                        )
                    }

                    AddStep.ByLink -> Column(Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.modules_add_from_link), fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = Color.White)
                        Spacer(Modifier.height(6.dp))
                        Text(stringResource(R.string.modules_add_from_file_body), fontFamily = fontFamily, fontSize = 12.sp, lineHeight = 17.sp, color = PageSoftText)
                        Spacer(Modifier.height(14.dp))
                        Box(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(TileBg).padding(horizontal = 14.dp, vertical = 14.dp),
                        ) {
                            if (linkDraft.isEmpty()) {
                                Text(stringResource(R.string.modules_link_hint), color = PageSoftText, fontFamily = fontFamily, fontSize = 14.sp)
                            }
                            BasicTextField(
                                value = linkDraft,
                                onValueChange = { linkDraft = it; problem = null },
                                singleLine = true,
                                cursorBrush = SolidColor(Color.White),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { keyboard?.hide() }),
                                textStyle = TextStyle(color = Color.White, fontFamily = fontFamily, fontSize = 14.sp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        PillButton(
                            text = stringResource(if (busy) R.string.modules_link_checking else R.string.modules_link_check),
                            filled = true,
                            busy = busy,
                            enabled = linkDraft.isNotBlank() && !busy,
                            onClick = {
                                keyboard?.hide()
                                busy = true
                                problem = null
                                scope.launch {
                                    val res = ModuleManager.checkLink(context, linkDraft)
                                    busy = false
                                    when (res) {
                                        is LinkCheck.Ready -> step = AddStep.Confirm(res)
                                        is LinkCheck.Failed -> problem = res.message
                                    }
                                }
                            },
                        )
                        Spacer(Modifier.height(8.dp))
                        PillButton(stringResource(R.string.modules_go_back), onClick = { step = AddStep.Home; problem = null })
                    }

                    is AddStep.Confirm -> {
                        val ready = current.ready
                        Column(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ModuleLogo(ready.id, ready.name, size = 56, art = ready.icon, corner = 0.24f)
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(ready.name, fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Color.White)
                                    Text(
                                        listOfNotNull(ready.author, "v${ready.version}", ready.fromLabel).joinToString(" · "),
                                        fontFamily = fontFamily, fontSize = 12.sp, color = PageSoftText,
                                    )
                                }
                            }
                            if (ready.description.isNotBlank()) {
                                Spacer(Modifier.height(12.dp))
                                Text(ready.description, fontFamily = fontFamily, fontSize = 13.sp, lineHeight = 19.sp, color = Color.White.copy(alpha = 0.85f))
                            }
                            Spacer(Modifier.height(10.dp))
                            FeatureChips(ready.adds)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                stringResource(if (ready.isUpdate) R.string.modules_confirm_update else R.string.modules_confirm_add),
                                fontFamily = fontFamily, fontSize = 12.sp, lineHeight = 17.sp, color = PageSoftText,
                            )
                            Spacer(Modifier.height(16.dp))
                            PillButton(
                                text = stringResource(if (busy) R.string.modules_adding else R.string.modules_add, ready.name),
                                filled = true,
                                busy = busy,
                                onClick = {
                                    busy = true
                                    scope.launch {
                                        val installedId = ModuleManager.install(context, ready)
                                        busy = false
                                        if (installedId != null) {
                                            Toast.makeText(context, "Installed ${ready.name}", Toast.LENGTH_SHORT).show()
                                            onDismiss()
                                            onAdded(installedId, ready.isCatalog)
                                        } else {
                                            problem = "Could not install ${ready.name}"
                                        }
                                    }
                                },
                            )
                            Spacer(Modifier.height(8.dp))
                            PillButton(stringResource(R.string.modules_cancel), onClick = { step = AddStep.Home; problem = null })
                        }
                    }
                }
            }
            problem?.let { msg ->
                Spacer(Modifier.height(12.dp))
                Text(msg, color = ProblemColor, fontFamily = fontFamily, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
    }
}

@Composable
private fun AddTile(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .height(112.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(TileBg)
            .clickable(onClick = onClick)
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(30.dp))
        Spacer(Modifier.height(10.dp))
        Text(label, color = Color.White, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 17.sp, textAlign = TextAlign.Center)
    }
}
