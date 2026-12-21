// Takeover screen wrapper allowing enabled look modules to replace Home, Browse, Library, Search, or Settings
// with an always-accessible Original / safety toggle strip so users can never be locked out.

package com.darkxvenom.itune.ui.settings.modules

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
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
import com.darkxvenom.itune.modules.ModuleEntry
import com.darkxvenom.itune.modules.ModuleManager
import com.darkxvenom.itune.modules.skin.ActiveSkin
import com.darkxvenom.itune.modules.skin.Takeover
import com.darkxvenom.itune.ui.player.SFProDisplay
import com.darkxvenom.itune.ui.player.styles.LocalModuleStyle

internal val AllowedTakeovers = setOf(
    "home", "browse", "explore", "new", "search", "search_input", "library",
    "library/songs", "library/playlists", "library/albums", "library/artists",
    "settings_hub", "itune_settings", "settings",
)

internal object TakeoverSession {
    val restored = mutableStateMapOf<String, Boolean>()
    fun isRestored(screen: String) = restored[screen] == true
    fun toggleOriginal(screen: String) {
        restored[screen] = !(restored[screen] ?: false)
    }
}

internal fun pickTakeover(screenKey: String): Takeover? {
    val normalized = screenKey.lowercase()
    val candidates = when (normalized) {
        "explore", "browse", "new" -> listOf("explore", "browse")
        "search", "search_input" -> listOf("search", "search_input")
        "settings_hub", "itune_settings", "settings" -> listOf("settings_hub", "itune_settings", "settings")
        else -> listOf(normalized)
    }
    val all = candidates.flatMap { ActiveSkin.takeovers[it].orEmpty() }
    if (all.isEmpty()) return null
    val activeStyle = ActiveSkin.style
    return activeStyle?.let { s -> all.firstOrNull { it.skin.moduleId == s.skin.moduleId } } ?: all.first()
}

@Composable
fun ModuleTakeoverHost(
    screenKey: String,
    subject: PageSubject = PageSubject.None,
    onBack: (() -> Unit)? = null,
    onNavigateRoute: (String) -> Unit = {},
    originalContent: @Composable () -> Unit,
) {
    val takeover = remember(screenKey, ActiveSkin.takeovers, ActiveSkin.style) { pickTakeover(screenKey) }
    val showOriginal = TakeoverSession.isRestored(screenKey)
    if (takeover == null || showOriginal) {
        Box(Modifier.fillMaxSize()) {
            originalContent()
            if (takeover != null && showOriginal) {
                OriginalToggleFloatingChip(
                    label = "Module",
                    onClick = { TakeoverSession.toggleOriginal(screenKey) },
                    modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 8.dp, end = 14.dp),
                )
            }
        }
        return
    }

    val context = LocalContext.current
    val entries by ModuleManager.entries.collectAsState()
    val entry: ModuleEntry = entries.firstOrNull { it.id == takeover.skin.moduleId } ?: run {
        originalContent()
        return
    }
    val isSettingsTakeover = screenKey in setOf("settings_hub", "itune_settings", "settings")

    Column(Modifier.fillMaxSize()) {
        if (isSettingsTakeover) {
            ModuleSafetyBanner(
                moduleName = entry.name,
                onOriginal = { TakeoverSession.toggleOriginal(screenKey) },
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            ModulePage(
                page = takeover.page,
                entry = entry,
                skin = takeover.skin,
                onField = { k, v -> ModuleManager.setField(context, entry.id, k, v) },
                subject = subject,
                onOriginal = { TakeoverSession.toggleOriginal(screenKey) },
                onBack = onBack,
                onNavigateRoute = onNavigateRoute,
            )
            if (!isSettingsTakeover) {
                OriginalToggleFloatingChip(
                    label = "Original",
                    onClick = { TakeoverSession.toggleOriginal(screenKey) },
                    modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 8.dp, end = 14.dp),
                )
            }
        }
    }
}

@Composable
private fun ModuleSafetyBanner(moduleName: String, onOriginal: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF191922))
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Icon(Icons.Rounded.Shield, null, tint = Color(0xFF64B5F6), modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.module_settings_takeover_banner, moduleName),
            color = Color.White.copy(alpha = 0.85f),
            fontFamily = SFProDisplay,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.14f))
                .clickable(onClick = onOriginal)
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Text(
                text = "Original",
                color = Color.White,
                fontFamily = SFProDisplay,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.5.sp,
            )
        }
    }
}

@Composable
private fun OriginalToggleFloatingChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.56f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            color = Color.White,
            fontFamily = SFProDisplay,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.5.sp,
        )
    }
}
