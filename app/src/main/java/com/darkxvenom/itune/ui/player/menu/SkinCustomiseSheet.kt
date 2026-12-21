// In-player bottom sheet allowing users to customize the active module skin's own declared options.

package com.darkxvenom.itune.ui.player.menu

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.R
import com.darkxvenom.itune.modules.ModuleManager
import com.darkxvenom.itune.modules.skin.ActiveSkin
import com.darkxvenom.itune.modules.skin.ModuleStyle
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
        containerColor = Color(0xFF16161A),
        contentColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 24.dp),
        ) {
            Text(
                text = customise?.title ?: stringResource(R.string.skin_customise_title),
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (entry == null || fields.isEmpty()) stringResource(R.string.skin_customise_empty) else stringResource(R.string.skin_customise_body, name),
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
            Spacer(Modifier.height(18.dp))
            if (entry != null && fields.isNotEmpty()) {
                ModuleOptions(
                    entry = entry.copy(fields = fields),
                    onPick = { choice, option -> ModuleManager.setPick(context, entry.id, choice, option) },
                    onField = { field, value -> ModuleManager.setField(context, entry.id, field, value) },
                )
            }
        }
    }
}
