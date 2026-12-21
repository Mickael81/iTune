// one module's page: its banner and icon, switch, info, update check, options, and remove button

package com.darkxvenom.itune.ui.settings.modules

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.darkxvenom.itune.R
import com.darkxvenom.itune.modules.LinkCheck
import com.darkxvenom.itune.modules.ModuleEntry
import com.darkxvenom.itune.modules.ModuleFlairs
import com.darkxvenom.itune.modules.ModuleManager
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import kotlinx.coroutines.launch

private val BannerHeight = 260.dp

@Composable
internal fun ModuleScreen(
    entry: ModuleEntry?,
    updating: Boolean,
    checking: Boolean,
    onBack: () -> Unit,
    onRemoved: () -> Unit,
    onOpenPage: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fontFamily = LocalAppFontFamily.current

    Box(Modifier.fillMaxSize().background(Color(0xFF0A0A0D))) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            if (entry == null) {
                Spacer(Modifier.height(BannerHeight))
                return@Column
            }
            ModuleBanner(entry.banner, entry.icon)
            Column(Modifier.padding(horizontal = 20.dp)) {
                ModuleHeader(entry)
                Spacer(Modifier.height(20.dp))
                Box(Modifier.fillMaxWidth().padding(horizontal = 4.dp).height(1.dp).background(Color.White.copy(alpha = 0.2f)))
                Spacer(Modifier.height(20.dp))
                EnableCard(entry) { turningOn ->
                    ModuleManager.setEnabled(context, entry.id, turningOn)
                }
                Spacer(Modifier.height(10.dp))
                InfoCard(entry, onRaise = { ModuleManager.raise(context, entry.id) })
                UpdateCard(
                    entry = entry,
                    updating = updating,
                    checking = checking,
                    onUpdate = {
                        scope.launch {
                            val res = ModuleManager.update(context, entry.id)
                            val msg = if (res is LinkCheck.Ready) context.getString(R.string.module_updated, entry.name)
                            else context.getString(R.string.module_update_failed, entry.name, (res as? LinkCheck.Failed)?.message.orEmpty())
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    },
                    onCheck = { scope.launch { ModuleManager.checkUpdate(context, entry.id) } },
                )
                ModuleOptions(
                    entry = entry,
                    onPick = { choice, option -> ModuleManager.setPick(context, entry.id, choice, option) },
                    onField = { field, value -> ModuleManager.setField(context, entry.id, field, value) },
                    onOpenPage = onOpenPage,
                )
                if (entry.removable) {
                    Spacer(Modifier.height(18.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0x33FF453A), RoundedCornerShape(22.dp))
                            .clickable {
                                ModuleManager.remove(context, entry.id)
                                onRemoved()
                            }
                            .padding(horizontal = 18.dp, vertical = 15.dp),
                    ) {
                        Icon(Icons.Rounded.Delete, null, tint = Color(0xFFFF8A80), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.module_remove), fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Color(0xFFFF8A80))
                    }
                }
                Spacer(Modifier.height(100.dp))
            }
        }
        BackButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart))
    }
}

@Composable
internal fun ModuleBanner(banner: String?, icon: String?) {
    val fade = Brush.verticalGradient(0f to Color.Black, 0.55f to Color.Black, 1f to Color.Transparent)
    Box(
        Modifier
            .fillMaxWidth()
            .height(BannerHeight)
            .background(Color(0xFF1A1A22))
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(fade, blendMode = BlendMode.DstIn)
            },
    ) {
        when {
            !banner.isNullOrBlank() -> AsyncImage(
                model = artModel(banner), contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            !icon.isNullOrBlank() -> AsyncImage(
                model = artModel(icon), contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.55f }.blur(44.dp),
            )
        }
    }
}

@Composable
private fun ModuleHeader(entry: ModuleEntry) {
    val fontFamily = LocalAppFontFamily.current
    Column(Modifier.pullUp(78.dp)) {
        ModuleLogo(entry.id, entry.name, size = 92, art = entry.icon, corner = 0.22f)
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                entry.name, fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 32.sp,
                letterSpacing = (-1).sp, lineHeight = 36.sp, color = Color.White, modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(12.dp))
            StatusDot(statusColor(entry), size = 18.dp)
        }
        Spacer(Modifier.height(6.dp))
        FlairRow(remember(entry) { ModuleFlairs.of(entry) })
        if (entry.description.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                entry.description, fontFamily = fontFamily, fontWeight = FontWeight.Medium, fontSize = 15.sp,
                lineHeight = 20.sp, color = Color.White.copy(alpha = 0.90f), maxLines = 3, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(8.dp))
        FeatureChips(entry.adds)
    }
}
