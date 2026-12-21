// Menu items contributed by active modules, integrated into the player menu dialog.

package com.darkxvenom.itune.ui.player.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.darkxvenom.itune.R
import com.darkxvenom.itune.backend.MusicTrack
import com.darkxvenom.itune.modules.skin.ActionTarget
import com.darkxvenom.itune.modules.skin.ActiveSkin
import com.darkxvenom.itune.modules.skin.ModuleMenu
import com.darkxvenom.itune.ui.player.styles.ModuleRouteRouter
import com.darkxvenom.itune.ui.player.styles.modulePageRoute
import com.darkxvenom.itune.ui.player.styles.openModuleTarget

@Composable
internal fun ModuleMenuRows(
    song: MusicTrack?,
    onDismiss: () -> Unit,
    onOpenRoute: ((String) -> Unit)? = { ModuleRouteRouter.open(it) },
    onCustomise: (() -> Unit)? = null,
) {
    val actions = ModuleMenu.actions
    val customise = ActiveSkin.style?.takeIf { it.player.customise != null && onCustomise != null }
    if (actions.isEmpty() && customise == null) return
    val context = LocalContext.current
    Spacer(Modifier.height(12.dp))
    if (customise != null && onCustomise != null) {
        val label = stringResource(R.string.skin_customise_row, customise.label)
        ModuleMenuRow(label, picture = null, enabled = true, isCustomise = true) {
            onDismiss()
            onCustomise()
        }
    }
    actions.forEachIndexed { index, item ->
        if (index > 0 || customise != null) Spacer(Modifier.height(8.dp))
        val enabled = song != null && (item.action.target is ActionTarget.Link || onOpenRoute != null)
        ModuleMenuRow(item.action.title, item.skin.resolve(item.action.icon), enabled, isCustomise = false) {
            val now = song ?: return@ModuleMenuRow
            onDismiss()
            openModuleTarget(
                context = context,
                target = item.action.target,
                song = now,
                moduleId = item.moduleId,
                openRoute = { route -> onOpenRoute?.invoke(route) ?: ModuleRouteRouter.open(route) },
                onOpenSheet = { _, pageId ->
                    if (pageId != null) ModuleRouteRouter.open(modulePageRoute(item.moduleId, pageId))
                },
            )
        }
    }
}

@Composable
private fun ModuleMenuRow(
    title: String,
    picture: Any?,
    enabled: Boolean,
    isCustomise: Boolean,
    onClick: () -> Unit,
) {
    val alpha = if (enabled) 1f else 0.35f
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        if (picture != null) {
            AsyncImage(
                model = picture,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)),
                alpha = alpha,
            )
        } else {
            Icon(
                imageVector = if (isCustomise) Icons.Rounded.Tune else Icons.Rounded.Extension,
                contentDescription = null,
                tint = Color.White.copy(alpha = alpha),
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Text(
            text = title,
            color = Color.White.copy(alpha = alpha),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}
