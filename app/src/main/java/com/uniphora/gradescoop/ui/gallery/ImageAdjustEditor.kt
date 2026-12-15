package com.uniphora.gradescoop.ui.gallery

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ColorMatrix as ComposeColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.uniphora.gradescoop.R

/**
 * Full-screen photo adjuster.
 *
 * Layout is intentionally split: a flexible preview pane (any aspect ratio via
 * [ContentScale.Fit]) and a separate controls column underneath. Done lives in
 * the top app bar so nothing important sits under the gesture/nav bar.
 */
@Composable
fun ImageAdjustEditorDialog(
    source: Bitmap,
    onCancel: () -> Unit,
    onDone: (Bitmap) -> Unit
) {
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = true
        )
    ) {
        Surface(
            Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            ImageAdjustEditorContent(
                source = source,
                onCancel = onCancel,
                onDone = onDone
            )
        }
    }
}

/** Prefer [ImageAdjustEditorDialog] when opening from a system picker. */
@Composable
fun ImageAdjustEditor(
    source: Bitmap,
    onCancel: () -> Unit,
    onDone: (Bitmap) -> Unit
) {
    ImageAdjustEditorContent(
        source = source,
        onCancel = onCancel,
        onDone = onDone
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImageAdjustEditorContent(
    source: Bitmap,
    onCancel: () -> Unit,
    onDone: (Bitmap) -> Unit
) {
    var working by remember(source) { mutableStateOf(source) }
    var light by remember { mutableFloatStateOf(0f) }
    var vivid by remember { mutableFloatStateOf(1f) }
    var warmth by remember { mutableFloatStateOf(0f) }

    val previewFilter = remember(light, vivid, warmth) {
        ColorFilter.colorMatrix(
            ComposeColorMatrix(buildAdjustMatrix(light, 1f + light * 0.15f, vivid, warmth).array)
        )
    }

    fun rotateWorking() {
        val matrix = Matrix().apply { postRotate(90f) }
        val rotated = Bitmap.createBitmap(working, 0, 0, working.width, working.height, matrix, true)
        if (working !== source && !working.isRecycled) working.recycle()
        working = rotated
    }

    fun commitDone() {
        onDone(
            exportAdjusted(
                source = working,
                brightness = light,
                contrast = 1f + light * 0.15f,
                saturation = vivid,
                warmth = warmth
            )
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        TopAppBar(
            title = {
                Text(stringResource(R.string.label_adjust_photo), fontWeight = FontWeight.SemiBold)
            },
            navigationIcon = {
                IconButton(onClick = onCancel) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back)
                    )
                }
            },
            actions = {
                IconButton(onClick = ::rotateWorking) {
                    Icon(
                        Icons.AutoMirrored.Filled.RotateRight,
                        contentDescription = stringResource(R.string.label_rotate)
                    )
                }
                TextButton(onClick = ::commitDone) {
                    Text(
                        stringResource(R.string.label_done),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            windowInsets = WindowInsets(0, 0, 0, 0),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        // Cap preview height so sliders + Reset/Done keep comfortable bottom room.
        Box(
            Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .heightIn(min = 160.dp, max = 260.dp)
                .padding(horizontal = 12.dp)
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = working.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = previewFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
            )
        }

        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 28.dp)
        ) {
            CompactSlider(
                label = stringResource(R.string.label_light),
                value = light,
                range = -0.4f..0.4f
            ) { light = it }
            CompactSlider(
                label = stringResource(R.string.label_vivid),
                value = vivid,
                range = 0.2f..1.8f
            ) { vivid = it }
            CompactSlider(
                label = stringResource(R.string.label_warmth),
                value = warmth,
                range = -0.35f..0.35f
            ) { warmth = it }

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        light = 0f
                        vivid = 1f
                        warmth = 0f
                    }
                ) { Text(stringResource(R.string.action_reset)) }

                Button(onClick = ::commitDone) {
                    Text(
                        stringResource(R.string.label_done),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .height(44.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(58.dp)
        )
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.weight(1f)
        )
    }
}

fun buildAdjustMatrix(
    brightness: Float,
    contrast: Float,
    saturation: Float,
    warmth: Float
): ColorMatrix {
    val matrix = ColorMatrix()
    matrix.setSaturation(saturation.coerceIn(0f, 2f))

    val contrastMatrix = ColorMatrix().apply {
        val c = contrast.coerceIn(0.5f, 2f)
        val t = (1f - c) / 2f * 255f
        set(
            floatArrayOf(
                c, 0f, 0f, 0f, t,
                0f, c, 0f, 0f, t,
                0f, 0f, c, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }
    matrix.postConcat(contrastMatrix)

    val b = brightness.coerceIn(-0.5f, 0.5f) * 255f
    val warm = warmth.coerceIn(-0.5f, 0.5f) * 40f
    matrix.postConcat(
        ColorMatrix(
            floatArrayOf(
                1f, 0f, 0f, 0f, b + warm,
                0f, 1f, 0f, 0f, b,
                0f, 0f, 1f, 0f, b - warm,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
    return matrix
}

fun exportAdjusted(
    source: Bitmap,
    brightness: Float,
    contrast: Float,
    saturation: Float,
    warmth: Float,
    maxSide: Int = 2048
): Bitmap {
    val scale = maxSide.toFloat() / maxOf(source.width, source.height).coerceAtLeast(1)
    val outW: Int
    val outH: Int
    val drawSource: Bitmap
    if (scale < 1f) {
        outW = (source.width * scale).toInt().coerceAtLeast(1)
        outH = (source.height * scale).toInt().coerceAtLeast(1)
        drawSource = Bitmap.createScaledBitmap(source, outW, outH, true)
    } else {
        outW = source.width
        outH = source.height
        drawSource = source
    }

    val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(
            buildAdjustMatrix(brightness, contrast, saturation, warmth)
        )
    }
    canvas.drawBitmap(drawSource, 0f, 0f, paint)
    if (drawSource !== source && !drawSource.isRecycled) drawSource.recycle()
    return out
}
