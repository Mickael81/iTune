// the cards near the top of a module's page: its switch, where it's from, covered look note, update card, and pill button

package com.darkxvenom.itune.ui.settings.modules

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.R
import com.darkxvenom.itune.modules.ModuleEntry
import com.darkxvenom.itune.modules.ModuleFeature
import com.darkxvenom.itune.modules.ModuleOrigin
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import java.text.DateFormat
import java.util.Date

internal val PageCardColor = Color.White.copy(alpha = 0.10f)
internal val PageCardShape = RoundedCornerShape(22.dp)
internal val PageSoftText = Color.White.copy(alpha = 0.62f)

@Composable
internal fun PageCard(modifier: Modifier = Modifier, padding: Int = 16, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(PageCardShape)
            .background(PageCardColor)
            .padding(padding.dp),
        content = content,
    )
}

@Composable
internal fun EnableCard(entry: ModuleEntry, onChange: (Boolean) -> Unit) {
    val fontFamily = LocalAppFontFamily.current
    val on = entry.enabled
    val what = buildList {
        if (entry.adds(ModuleFeature.AudioSource)) add(stringResource(R.string.module_use_songs, entry.name))
        if (entry.adds(ModuleFeature.Lyrics)) add(stringResource(R.string.module_use_lyrics))
        if (entry.adds(ModuleFeature.Metadata)) add(stringResource(R.string.module_use_metadata))
        if (entry.adds(ModuleFeature.Look)) add(stringResource(R.string.module_use_look))
        if (entry.adds(ModuleFeature.AudioProcessor)) add(stringResource(R.string.module_use_audio))
        if (entry.adds(ModuleFeature.Integration)) add(stringResource(R.string.module_use_integration, entry.name))
    }
    PageCard(padding = 14) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable { onChange(!on) },
        ) {
            Box(
                Modifier.size(24.dp).clip(CircleShape).background(Color.White.copy(alpha = if (on) 0.9f else 0.35f)),
                contentAlignment = Alignment.Center,
            ) {
                if (on) Icon(Icons.Rounded.Check, null, tint = Color.Black, modifier = Modifier.size(15.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(
                stringResource(R.string.module_enable), fontFamily = fontFamily, fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp, color = Color.White, modifier = Modifier.weight(1f),
            )
            Switch(checked = on, onCheckedChange = onChange)
        }
        val detail = what.joinToString(" ")
        if (detail.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(detail, fontFamily = fontFamily, fontSize = 12.sp, lineHeight = 17.sp, color = PageSoftText)
        }
    }
}

@Composable
internal fun InfoCard(entry: ModuleEntry, onRaise: () -> Unit) {
    val added = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(entry.addedAt))
    val source = when (val origin = entry.origin) {
        ModuleOrigin.BuiltIn -> stringResource(R.string.module_info_built_in)
        is ModuleOrigin.Web -> origin.base.substringAfter("://")
        is ModuleOrigin.File -> origin.fileName
        is ModuleOrigin.Pack -> {
            val trust = when {
                origin.preinstalled -> R.string.modules_pack_preinstalled
                origin.official -> R.string.modules_pack_verified
                else -> R.string.modules_pack_community
            }
            "${origin.packName} (${stringResource(trust)})"
        }
    }
    PageCard(padding = 18) {
        Text(stringResource(R.string.module_info), fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, color = PageSoftText)
        Spacer(Modifier.height(6.dp))
        InfoLine(stringResource(R.string.module_info_added), added)
        InfoLine(stringResource(R.string.module_info_source), source)
        InfoLine(stringResource(R.string.module_info_version), entry.version)
        entry.author?.takeIf { it.isNotBlank() }?.let { InfoLine(stringResource(R.string.module_info_author), it) }
        InfoLine(stringResource(R.string.module_info_status), moduleStatus(entry))
        CoveredNote(entry, onRaise)
    }
}

@Composable
private fun CoveredNote(entry: ModuleEntry, onRaise: () -> Unit) {
    val above = entry.coveredBy?.takeIf { entry.active } ?: return
    Spacer(Modifier.height(8.dp))
    Text(stringResource(R.string.module_look_covered, above), fontFamily = LocalAppFontFamily.current, fontSize = 12.sp, lineHeight = 17.sp, color = PageSoftText)
    Spacer(Modifier.height(10.dp))
    PillButton(text = stringResource(R.string.module_look_raise), filled = true, onClick = onRaise)
}

@Composable
private fun InfoLine(label: String, value: String) {
    val fontFamily = LocalAppFontFamily.current
    Row(Modifier.padding(vertical = 2.dp)) {
        Text("$label ", fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
        Text(value, fontFamily = fontFamily, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = Color.White.copy(alpha = 0.8f))
    }
}

@Composable
internal fun PillButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    filled: Boolean = false,
    busy: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(23.dp))
            .background(if (filled && enabled) Color.White else PageCardColor)
            .clickable(enabled = enabled && !busy, onClick = onClick)
            .padding(horizontal = 16.dp),
    ) {
        val ink = when {
            !enabled -> Color.White.copy(alpha = 0.35f)
            filled -> Color.Black
            else -> Color.White
        }
        if (busy) {
            CircularProgressIndicator(color = ink, strokeWidth = 2.dp, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(8.dp))
        } else if (icon != null) {
            Icon(icon, null, tint = ink, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = ink, maxLines = 1)
    }
}

@Composable
internal fun PageSectionTitle(text: String, subtitle: String? = null) {
    val fontFamily = LocalAppFontFamily.current
    Spacer(Modifier.height(26.dp))
    Text(text, fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, letterSpacing = (-0.4).sp, color = Color.White)
    subtitle?.let {
        Spacer(Modifier.height(2.dp))
        Text(it, fontFamily = fontFamily, fontSize = 12.sp, lineHeight = 17.sp, color = PageSoftText)
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
internal fun UpdateCard(entry: ModuleEntry, updating: Boolean, checking: Boolean, onUpdate: () -> Unit, onCheck: () -> Unit) {
    val source = entry.source ?: return
    val update = entry.update
    val checked = entry.checkedAt?.let { DateUtils.getRelativeTimeSpanString(it).toString() }
    val headline = when {
        update?.version != null -> stringResource(R.string.module_update_ready, update.version)
        update != null -> stringResource(R.string.module_update_ready_unnamed)
        checked != null -> stringResource(R.string.module_update_none, checked)
        else -> stringResource(R.string.module_update_never)
    }
    Spacer(Modifier.height(10.dp))
    PageCard(padding = 16) {
        Text(stringResource(R.string.module_update_title), fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, color = PageSoftText)
        Spacer(Modifier.height(6.dp))
        Text(headline, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp, color = Color.White)
        Spacer(Modifier.height(2.dp))
        Text(stringResource(R.string.module_update_from, source.label), fontFamily = LocalAppFontFamily.current, fontSize = 12.sp, color = PageSoftText)
        Spacer(Modifier.height(12.dp))
        if (update != null) {
            PillButton(
                text = when {
                    updating -> stringResource(R.string.module_updating)
                    update.version != null -> stringResource(R.string.module_update_to, update.version)
                    else -> stringResource(R.string.module_update_now)
                },
                icon = Icons.Rounded.Download,
                filled = true,
                busy = updating,
                onClick = onUpdate,
            )
        } else {
            PillButton(
                text = stringResource(if (checking) R.string.module_checking else R.string.module_update_check),
                icon = Icons.Rounded.Refresh,
                busy = checking,
                onClick = onCheck,
            )
        }
    }
}
