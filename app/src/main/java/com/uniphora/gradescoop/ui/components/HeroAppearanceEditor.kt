package com.uniphora.gradescoop.ui.components

import com.uniphora.gradescoop.R

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.uniphora.gradescoop.data.local.HeroImageStore
import com.uniphora.gradescoop.ui.gallery.rememberPhotoChooseHandler
import com.uniphora.gradescoop.ui.util.parseHexColor
import kotlin.math.roundToInt

private val PresetColors = listOf(
    "#5B6C5D", "#2F6FED", "#C45C26", "#7A5AF8",
    "#2F7A45", "#E25B3A", "#4B5E78", "#1A1A1A"
)

fun Color.toHexRgb(): String = "#%06X".format(toArgb() and 0xFFFFFF)

private fun Color.mix(other: Color, amount: Float): Color {
    val t = amount.coerceIn(0f, 1f)
    return Color(
        red = red + (other.red - red) * t,
        green = green + (other.green - green) * t,
        blue = blue + (other.blue - blue) * t,
        alpha = alpha
    )
}

/** Soft gradient from [base] that stays in a luminance band so hero text stays readable. */
fun heroGradientBrush(base: Color?): Brush {
    if (base == null) {
        // Match the solid default hero fill (option F).
        return Brush.verticalGradient(
            listOf(
                com.uniphora.gradescoop.ui.theme.DefaultHeroBackground,
                com.uniphora.gradescoop.ui.theme.DefaultHeroBackground
            )
        )
    }
    return if (base.luminance() < 0.55f) {
        // White text: every stop stays dark enough for contrast
        val mid = if (base.luminance() > 0.38f) base.mix(Color.Black, 0.22f) else base
        val top = mid.mix(Color.White, 0.14f).let { c ->
            if (c.luminance() > 0.36f) c.mix(Color.Black, 0.3f) else c
        }
        val bottom = mid.mix(Color.Black, 0.32f)
        Brush.verticalGradient(listOf(top, mid, bottom))
    } else {
        // Dark text: every stop stays light enough for contrast
        val mid = if (base.luminance() < 0.68f) base.mix(Color.White, 0.22f) else base
        val top = mid.mix(Color.White, 0.2f)
        val bottom = mid.mix(Color.Black, 0.08f).let { c ->
            if (c.luminance() < 0.62f) c.mix(Color.White, 0.35f) else c
        }
        Brush.verticalGradient(listOf(top, mid, bottom))
    }
}

@Composable
fun HeroAppearanceEditor(
    title: String = "Hero card look",
    colorHex: String,
    imagePath: String,
    onColorChange: (String) -> Unit,
    onImageChange: (String) -> Unit,
    showImagePicker: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val store = remember { HeroImageStore(context) }
    var showColorDialog by remember { mutableStateOf(false) }
    val previewColor = parseHexColor(colorHex)

    val choosePhoto = rememberPhotoChooseHandler(
        galleryTitle = "Hero image",
        onSavedPath = { path ->
            store.deleteIfOwned(imagePath.takeIf { it.isNotBlank() })
            onImageChange(path)
        }
    )

    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold)

        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { showColorDialog = true }
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier
                    .size(width = 72.dp, height = 40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(heroGradientBrush(previewColor))
            )
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.label_color), fontWeight = FontWeight.Medium)
                Text(
                    if (colorHex.isBlank()) stringResource(R.string.label_default_color) else colorHex.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(stringResource(R.string.label_edit), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }

        if (showImagePicker) {
            OutlinedButton(
                onClick = choosePhoto,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (imagePath.isBlank()) "Choose gallery image" else "Replace gallery image")
            }
            if (imagePath.isNotBlank()) {
                Text(stringResource(R.string.label_image_saved), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = {
                    store.deleteIfOwned(imagePath)
                    onImageChange("")
                }) { Text(stringResource(R.string.label_remove_image)) }
            }
        }
    }

    if (showColorDialog) {
        ColorPickerDialog(
            colorHex = colorHex,
            onColorChange = onColorChange,
            onDismiss = { showColorDialog = false },
            allowClear = true
        )
    }
}

@Composable
fun ColorOnlyPicker(
    label: String,
    colorHex: String,
    onColorChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var open by remember { mutableStateOf(false) }
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { open = true }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, fontWeight = FontWeight.Medium)
            Text(
                colorHex.ifBlank { "Default" },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(heroGradientBrush(parseHexColor(colorHex)))
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
        )
    }
    if (open) {
        ColorPickerDialog(
            colorHex = colorHex,
            onColorChange = onColorChange,
            onDismiss = { open = false },
            allowClear = true,
            title = label
        )
    }
}

@Composable
fun ColorPickerDialog(
    colorHex: String,
    onColorChange: (String) -> Unit,
    onDismiss: () -> Unit,
    allowClear: Boolean = true,
    title: String = "Pick a color"
) {
    val workingHex = colorHex.ifBlank { "#5B6C5D" }
    val seed = parseHexColor(workingHex) ?: Color(0xFF5B6C5D)
    val seedHsv = remember(workingHex) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(seed.toArgb(), it) }
    }
    var hue by remember(workingHex) { mutableFloatStateOf(seedHsv[0]) }
    var sat by remember(workingHex) { mutableFloatStateOf(seedHsv[1]) }
    var value by remember(workingHex) { mutableFloatStateOf(seedHsv[2]) }
    var draftHex by remember(colorHex) { mutableStateOf(colorHex) }

    fun commit(h: Float, s: Float, v: Float) {
        val hex = Color.hsv(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), v.coerceIn(0f, 1f)).toHexRgb()
        draftHex = hex
        onColorChange(hex)
    }

    val live = Color.hsv(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(heroGradientBrush(if (draftHex.isBlank()) null else live))
                )
                HueBar(
                    hue = hue,
                    onHueChange = { hue = it; commit(it, sat, value) },
                    modifier = Modifier.fillMaxWidth().height(28.dp)
                )
                SatValPanel(
                    hue = hue,
                    saturation = sat,
                    value = value,
                    onChange = { s, v -> sat = s; value = v; commit(hue, s, v) },
                    modifier = Modifier.fillMaxWidth().height(140.dp)
                )
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PresetColors.forEach { hex ->
                        val c = parseHexColor(hex) ?: return@forEach
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (draftHex.equals(hex, true)) 2.dp else 0.dp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    shape = CircleShape
                                )
                                .clickable {
                                    val arr = FloatArray(3)
                                    android.graphics.Color.colorToHSV(c.toArgb(), arr)
                                    hue = arr[0]; sat = arr[1]; value = arr[2]
                                    draftHex = hex
                                    onColorChange(hex)
                                }
                        )
                    }
                }
                Text(
                    if (draftHex.isBlank()) stringResource(R.string.label_using_default_color) else draftHex.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.label_done)) }
        },
        dismissButton = if (allowClear) {
            {
                TextButton(onClick = {
                    draftHex = ""
                    onColorChange("")
                    onDismiss()
                }) { Text(stringResource(R.string.label_default)) }
            }
        } else null
    )
}

@Composable
private fun HueBar(
    hue: Float,
    onHueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val colors = remember { (0..12).map { Color.hsv(it * 30f, 1f, 1f) } }
    val density = LocalDensity.current
    Box(
        modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Brush.horizontalGradient(colors))
            .onSizeChanged { size = it }
            .pointerInput(size) {
                fun update(x: Float) {
                    if (size.width > 0) onHueChange((x / size.width * 360f).coerceIn(0f, 360f))
                }
                detectTapGestures { update(it.x) }
            }
            .pointerInput(size) {
                detectDragGestures { change, _ ->
                    change.consume()
                    if (size.width > 0) {
                        onHueChange((change.position.x / size.width * 360f).coerceIn(0f, 360f))
                    }
                }
            }
    ) {
        val thumbX = with(density) {
            ((hue / 360f) * size.width - 8.dp.toPx()).roundToInt()
        }.coerceAtLeast(0)
        Box(
            Modifier
                .offset { IntOffset(thumbX, 0) }
                .align(Alignment.CenterStart)
                .size(16.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(2.dp, Color.Black.copy(alpha = 0.35f), CircleShape)
        )
    }
}

@Composable
private fun SatValPanel(
    hue: Float,
    saturation: Float,
    value: Float,
    onChange: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val hueColor = Color.hsv(hue.coerceIn(0f, 360f), 1f, 1f)
    val density = LocalDensity.current
    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.horizontalGradient(listOf(Color.White, hueColor)))
            .onSizeChanged { size = it }
            .pointerInput(size, hue) {
                fun update(x: Float, y: Float) {
                    if (size.width == 0 || size.height == 0) return
                    onChange(
                        (x / size.width).coerceIn(0f, 1f),
                        (1f - y / size.height).coerceIn(0f, 1f)
                    )
                }
                detectTapGestures { update(it.x, it.y) }
            }
            .pointerInput(size, hue) {
                detectDragGestures { change, _ ->
                    change.consume()
                    if (size.width == 0 || size.height == 0) return@detectDragGestures
                    onChange(
                        (change.position.x / size.width).coerceIn(0f, 1f),
                        (1f - change.position.y / size.height).coerceIn(0f, 1f)
                    )
                }
            }
    ) {
        Box(
            Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
        )
        val ox = with(density) { (saturation * size.width - 8.dp.toPx()).roundToInt() }.coerceAtLeast(0)
        val oy = with(density) { ((1f - value) * size.height - 8.dp.toPx()).roundToInt() }.coerceAtLeast(0)
        Box(
            Modifier
                .offset { IntOffset(ox, oy) }
                .size(16.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(2.dp, Color.Black.copy(alpha = 0.4f), CircleShape)
        )
    }
}
