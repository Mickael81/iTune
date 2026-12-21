// a module's options: its choices and fields as lists to pick from, lines to type in, switches and sliders

package com.darkxvenom.itune.ui.settings.modules

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkxvenom.itune.R
import com.darkxvenom.itune.modules.FieldKind
import com.darkxvenom.itune.modules.FieldRange
import com.darkxvenom.itune.modules.ModuleEntry
import com.darkxvenom.itune.modules.ModuleField
import com.darkxvenom.itune.modules.StreamOption
import com.darkxvenom.itune.ui.theme.LocalAppFontFamily
import kotlin.math.roundToInt

private val RowShape = RoundedCornerShape(22.dp)

@Composable
internal fun ModuleOptions(
    entry: ModuleEntry,
    onPick: (choice: String, option: String) -> Unit,
    onField: (field: String, value: String) -> Unit,
) {
    val choices = entry.choices.filter { it.options.isNotEmpty() }
    val skinFields = remember(entry.skin) {
        val skin = entry.skin ?: return@remember emptyList()
        val existingIds = entry.fields.mapTo(HashSet()) { it.id }
        buildList {
            if ("coverCornerDp" !in existingIds) add(ModuleField("coverCornerDp", "Cover Corner Radius", FieldKind.Text, skin.coverCornerDp.toString(), range = FieldRange(0f, 48f, 1f, "dp")))
            if ("coverShape" !in existingIds) add(ModuleField("coverShape", "Cover Shape", FieldKind.Select, skin.coverShape, options = listOf(StreamOption("Rounded", "Rounded"), StreamOption("Edge", "Edge to Edge"), StreamOption("Circle", "Circle"), StreamOption("Square", "Square"))))
            if ("useCoverAmbient" !in existingIds) add(ModuleField("useCoverAmbient", "Cover Ambient Glow", FieldKind.Toggle, skin.useCoverAmbient.toString()))
            if ("useCanvasArtwork" !in existingIds) add(ModuleField("useCanvasArtwork", "Canvas Animated Artwork", FieldKind.Toggle, skin.useCanvasArtwork.toString()))
            if ("showLyricsStrip" !in existingIds) add(ModuleField("showLyricsStrip", "Live Lyrics Strip", FieldKind.Toggle, skin.showLyricsStrip.toString()))
            if ("showQualityBadge" !in existingIds) add(ModuleField("showQualityBadge", "Audio Quality Badge", FieldKind.Toggle, skin.showQualityBadge.toString()))
            if ("showVolumeSlider" !in existingIds) add(ModuleField("showVolumeSlider", "Volume Slider", FieldKind.Toggle, skin.showVolumeSlider.toString()))
            if ("frostedControls" !in existingIds) add(ModuleField("frostedControls", "Frosted Glass Controls", FieldKind.Toggle, skin.frostedControls.toString()))
            if ("centerAlignInfo" !in existingIds) add(ModuleField("centerAlignInfo", "Center Song Title & Artist", FieldKind.Toggle, skin.centerAlignInfo.toString()))
            if ("navBarHeightDp" !in existingIds) add(ModuleField("navBarHeightDp", "Nav Bar Height", FieldKind.Text, skin.navBarHeightDp.toString(), range = FieldRange(44f, 72f, 1f, "dp")))
            if ("navBarShowLabels" !in existingIds) add(ModuleField("navBarShowLabels", "Nav Bar Labels", FieldKind.Toggle, skin.navBarShowLabels.toString()))
        }
    }
    val allFields = entry.fields + skinFields
    if (choices.isEmpty() && allFields.isEmpty()) return

    PageSectionTitle(stringResource(R.string.module_options))
    choices.forEach { choice ->
        val picked = entry.picks[choice.id]?.takeIf { p -> choice.options.any { it.id == p } } ?: choice.options.first().id
        FieldLabel(choice.label)
        OptionList(choice.options, picked) { onPick(choice.id, it) }
        Spacer(Modifier.height(16.dp))
    }
    allFields.forEach { field ->
        val value = entry.values[field.id] ?: field.default
        val range = field.range
        if (range != null) {
            SliderField(field, value, range) { onField(field.id, it) }
            if (field.description.isNotBlank()) {
                Text(field.description, fontFamily = LocalAppFontFamily.current, fontSize = 12.sp, lineHeight = 17.sp, color = PageSoftText, modifier = Modifier.padding(top = 6.dp, start = 6.dp))
            }
            Spacer(Modifier.height(16.dp))
            return@forEach
        }
        when (field.kind) {
            FieldKind.Toggle -> ToggleField(field, value.equals("true", ignoreCase = true)) { onField(field.id, it.toString()) }
            FieldKind.Select -> {
                FieldLabel(field.label)
                OptionList(field.options, value.ifBlank { field.options.firstOrNull()?.id.orEmpty() }) { onField(field.id, it) }
            }
            FieldKind.Text -> {
                FieldLabel(field.label)
                ModuleTextField(field, value) { onField(field.id, it) }
            }
        }
        if (field.description.isNotBlank() && field.kind != FieldKind.Toggle) {
            Text(field.description, fontFamily = LocalAppFontFamily.current, fontSize = 12.sp, lineHeight = 17.sp, color = PageSoftText, modifier = Modifier.padding(top = 6.dp, start = 6.dp))
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White,
        modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
    )
}

@Composable
private fun OptionList(options: List<StreamOption>, picked: String, onPick: (String) -> Unit) {
    val fontFamily = LocalAppFontFamily.current
    Column(Modifier.fillMaxWidth().clip(RowShape).background(PageCardColor)) {
        options.forEachIndexed { index, option ->
            val on = option.id == picked
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPick(option.id) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(option.label, fontFamily = fontFamily, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, fontSize = 15.sp, color = Color.White)
                    if (option.description.isNotBlank()) {
                        Text(option.description, fontFamily = fontFamily, fontSize = 12.sp, color = PageSoftText)
                    }
                }
                if (on) {
                    Spacer(Modifier.width(10.dp))
                    Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
            if (index < options.lastIndex) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(0.6.dp).background(Color.White.copy(alpha = 0.08f)))
            }
        }
    }
}

@Composable
private fun ToggleField(field: ModuleField, checked: Boolean, onChange: (Boolean) -> Unit) {
    PageCard(padding = 14) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) },
        ) {
            Column(Modifier.weight(1f)) {
                Text(field.label, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Color.White)
                if (field.description.isNotBlank()) {
                    Text(field.description, fontFamily = LocalAppFontFamily.current, fontSize = 12.sp, color = PageSoftText)
                }
            }
            Spacer(Modifier.width(12.dp))
            Switch(checked = checked, onCheckedChange = onChange)
        }
    }
}

@Composable
private fun SliderField(field: ModuleField, rawValue: String, range: FieldRange, onChange: (String) -> Unit) {
    val parsed = rawValue.toFloatOrNull()?.coerceIn(range.min, range.max) ?: range.min
    var localVal by remember(field.id, parsed) { mutableFloatStateOf(parsed) }
    PageCard(padding = 14) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(field.label, fontFamily = LocalAppFontFamily.current, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color.White, modifier = Modifier.weight(1f))
            Text(
                if (range.step >= 1f) "${localVal.roundToInt()}${range.suffix}" else "${"%.1f".format(localVal)}${range.suffix}",
                fontFamily = LocalAppFontFamily.current, fontSize = 13.sp, color = PageSoftText,
            )
        }
        Slider(
            value = localVal,
            onValueChange = { localVal = it },
            onValueChangeFinished = {
                val out = if (range.step >= 1f) localVal.roundToInt().toString() else localVal.toString()
                onChange(out)
            },
            valueRange = range.min..range.max,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White,
                inactiveTrackColor = Color.White.copy(alpha = 0.22f),
            ),
        )
    }
}

@Composable
private fun ModuleTextField(field: ModuleField, value: String, onSave: (String) -> Unit) {
    var draft by remember(field.id, value) { mutableStateOf(value) }
    val focusManager = LocalFocusManager.current
    val fontFamily = LocalAppFontFamily.current
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RowShape)
            .background(PageCardColor)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        if (draft.isEmpty()) {
            Text(stringResource(R.string.module_field_hint), color = PageSoftText, fontFamily = fontFamily, fontSize = 15.sp)
        }
        BasicTextField(
            value = draft,
            onValueChange = {
                draft = it
                onSave(it)
            },
            singleLine = true,
            cursorBrush = SolidColor(Color.White),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            textStyle = TextStyle(color = Color.White, fontFamily = fontFamily, fontSize = 15.sp),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
