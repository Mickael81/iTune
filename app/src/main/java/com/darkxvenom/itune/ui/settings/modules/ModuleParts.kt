// the small pieces the modules list and a module's page share: its icon, what it adds, its status line and dot, and the dashed slot

package com.darkxvenom.itune.ui.settings.modules

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.darkxvenom.itune.R
import com.darkxvenom.itune.modules.ModuleEntry
import com.darkxvenom.itune.modules.ModuleFeature
import com.darkxvenom.itune.modules.ModuleOrigin
import com.darkxvenom.itune.ui.settings.audiolab.LabColors
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import java.io.File
import kotlin.math.abs

/** the darker card a module's row and the empty slots sit on */
internal val ModuleRowColor = Color(0xFF131314)

/** green on, grey off, amber when an update or check needs attention */
internal val StatusOn = Color(0xFF30D158)
internal val StatusOff = Color(0xFF5C5C63)
internal val StatusTrouble = Color(0xFFFFB340)

private val FallbackPalette = listOf(
    Color(0xFF7CB8FF), Color(0xFFFF8AD8), Color(0xFF69F0AE),
    Color(0xFFFF9F43), Color(0xFF5AE4D0), Color(0xFFF2D14B),
    Color(0xFFFF6B8B), Color(0xFFBF94FF),
)

internal fun artModel(art: String?): Any? {
    val raw = art?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (raw.startsWith("/")) {
        val file = runCatching { File(raw).canonicalFile }.getOrNull() ?: return null
        return if (file.exists()) file else null
    }
    return raw.takeIf {
        it.startsWith("http://") ||
            it.startsWith("https://") ||
            it.startsWith("file:///android_asset/")
    }
}

internal fun storeArtModel(art: String?): Any? = artModel(art)

/** the module's own icon, or its first letter on a colour of its own when it has none */
@Composable
internal fun ModuleLogo(
    id: String,
    name: String,
    size: Int = 46,
    art: String? = null,
    corner: Float = 0.26f,
) {
    val bgColor = FallbackPalette[abs(id.hashCode()) % FallbackPalette.size]
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size * corner).dp))
            .background(if (art != null) LabColors.Row else bgColor),
        contentAlignment = Alignment.Center,
    ) {
        if (art != null) {
            SubcomposeAsyncImage(
                model = artModel(art),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size.dp),
                error = { LetterMark(name, size) },
            )
        } else {
            LetterMark(name, size)
        }
    }
}

@Composable
private fun LetterMark(name: String, size: Int) {
    Box(Modifier.size(size.dp), contentAlignment = Alignment.Center) {
        Text(
            name.trim().take(1).uppercase().ifEmpty { "M" },
            fontFamily = LocalAppFontFamily.current,
            fontWeight = FontWeight.Bold,
            fontSize = (size * 0.44f).sp,
            color = Color.Black.copy(alpha = 0.72f),
        )
    }
}

/** what a module brings, as small pills: songs, lyrics, song info, a look */
@Composable
internal fun FeatureChips(adds: Set<ModuleFeature>, modifier: Modifier = Modifier) {
    if (adds.isEmpty()) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ModuleFeature.entries.filter { it in adds }.take(4).forEach { feature ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(LabColors.Chip)
                    .padding(start = 7.dp, end = 9.dp, top = 3.dp, bottom = 3.dp),
            ) {
                Icon(featureIcon(feature), null, tint = LabColors.Secondary, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(featureLabel(feature)), fontFamily = LocalAppFontFamily.current, fontSize = 11.sp, color = LabColors.Secondary)
            }
        }
    }
}

internal fun featureIcon(feature: ModuleFeature): ImageVector = when (feature) {
    ModuleFeature.AudioSource -> Icons.Rounded.MusicNote
    ModuleFeature.Lyrics -> Icons.Rounded.Lyrics
    ModuleFeature.Look -> Icons.Rounded.Palette
    ModuleFeature.Metadata -> Icons.Rounded.Info
    ModuleFeature.AudioProcessor -> Icons.Rounded.GraphicEq
    ModuleFeature.Catalog -> Icons.Rounded.Search
    ModuleFeature.Cover -> Icons.Rounded.Image
    ModuleFeature.Canvas -> Icons.Rounded.SlowMotionVideo
    ModuleFeature.Integration -> Icons.Rounded.Sync
}

internal fun featureLabel(feature: ModuleFeature): Int = when (feature) {
    ModuleFeature.AudioSource -> R.string.module_adds_songs
    ModuleFeature.Lyrics -> R.string.module_adds_lyrics
    ModuleFeature.Look -> R.string.module_adds_look
    ModuleFeature.Metadata -> R.string.module_adds_metadata
    ModuleFeature.AudioProcessor -> R.string.module_adds_audio
    ModuleFeature.Catalog -> R.string.module_adds_catalog
    ModuleFeature.Cover -> R.string.module_adds_cover
    ModuleFeature.Canvas -> R.string.module_adds_canvas
    ModuleFeature.Integration -> R.string.module_adds_integration
}

@Composable
internal fun moduleStatus(entry: ModuleEntry): String =
    stringResource(
        if (entry.enabled) R.string.module_status_on else R.string.module_status_off,
        entry.author ?: stringResource(R.string.flair_community),
    )

internal fun statusColor(entry: ModuleEntry): Color = when {
    entry.update != null -> StatusTrouble
    entry.enabled -> StatusOn
    else -> StatusOff
}

@Composable
internal fun moduleOrigin(entry: ModuleEntry): String = when (val origin = entry.origin) {
    is ModuleOrigin.Pack -> "${origin.packName} · v${entry.version}"
    ModuleOrigin.BuiltIn -> stringResource(R.string.module_origin_built_in, entry.version)
    is ModuleOrigin.Web -> stringResource(R.string.module_origin_web, entry.version)
    is ModuleOrigin.File -> stringResource(R.string.module_origin_file, entry.version)
}

@Composable
internal fun StatusDot(color: Color, size: Dp = 10.dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(color))
}

@Composable
internal fun DashedSlot(
    label: String,
    onClick: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val height = if (compact) 56.dp else 112.dp
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawRoundRect(
                color = Color.White.copy(alpha = 0.22f),
                cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx()),
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
                ),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Add, null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color.White.copy(alpha = 0.78f))
        }
    }
}

@Composable
internal fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(
        modifier = modifier
            .padding(top = top + 14.dp, start = 18.dp)
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.42f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            contentDescription = stringResource(R.string.back_content_desc),
            tint = Color.White,
            modifier = Modifier.size(24.dp),
        )
    }
}
