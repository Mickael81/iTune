// In-player bottom sheet allowing users to customize the active module skin's own declared options.

package com.darkxvenom.itune.ui.player.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.R
import com.darkxvenom.itune.modules.ModuleManager
import com.darkxvenom.itune.modules.skin.ActiveSkin
import com.darkxvenom.itune.modules.skin.ModuleStyle
import com.darkxvenom.itune.ui.player.SFProDisplay
import com.darkxvenom.itune.ui.settings.modules.ModuleOptions

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkinCustomiseSheet(
    onDismiss: () -> Unit,
    targetStyle: ModuleStyle? = null,
) {
    val style = targetStyle ?: ActiveSkin.style
    val skin = style?.skin
    val customise = style?.player?.customise
    val context = LocalContext.current
    val entries by ModuleManager.entries.collectAsState()
    val entry = skin?.let { s -> entries.firstOrNull { it.id == s.moduleId } }
    val fields = if (customise != null && entry != null) {
        customise.keys.mapNotNull { key -> entry.fields.firstOrNull { it.id == key } }
    } else {
        entry?.fields.orEmpty()
    }
    val name = style?.label ?: skin?.moduleName.orEmpty()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Black,
        contentColor = Color.White,
        scrimColor = Color.Black.copy(alpha = 0.72f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.34f)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 24.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = customise?.title ?: stringResource(R.string.skin_customise_title),
                        color = Color.White,
                        fontFamily = SFProDisplay,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (entry == null || fields.isEmpty()) stringResource(R.string.skin_customise_empty) else stringResource(R.string.skin_customise_body, name),
                        color = Color(0xFF98989F),
                        fontFamily = SFProDisplay,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1C1C1E))
                        .border(0.5.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                        .clickable { onDismiss() },
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                }
            }
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)
            if (entry != null && fields.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "OPTIONS",
                    color = Color(0xFF8E8E93),
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 0.6.sp,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF121214))
                        .border(0.6.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                ) {
                    ModuleOptions(
                        entry = entry.copy(fields = fields),
                        onPick = { choice, option -> ModuleManager.setPick(context, entry.id, choice, option) },
                        onField = { field, value -> ModuleManager.setField(context, entry.id, field, value) },
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1C1C1E))
                    .border(0.6.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                    .clickable { onDismiss() },
            ) {
                Text(
                    text = "Done",
                    color = Color.White,
                    fontFamily = SFProDisplay,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                )
            }
        }
    }
}
