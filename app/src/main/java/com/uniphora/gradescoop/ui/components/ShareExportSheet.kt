package com.uniphora.gradescoop.ui.components

import com.uniphora.gradescoop.R

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.uniphora.gradescoop.data.media.ImageBeautyScorer
import com.uniphora.gradescoop.ui.gallery.rememberPhotoChooseHandler
import com.uniphora.gradescoop.ui.util.ShareAspect
import com.uniphora.gradescoop.ui.util.ShareCards
import com.uniphora.gradescoop.ui.util.ShareStyle
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareExportSheet(
    title: String,
    subject: String,
    fileName: String,
    payload: ShareCards.SharePayload,
    backgroundImagePath: String? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var style by remember { mutableStateOf(ShareStyle.POSTER) }
    var theme by remember { mutableStateOf(ShareCards.themes.first()) }
    var aspect by remember { mutableStateOf(ShareAspect.STORY) }
    var useImage by remember { mutableStateOf(false) }
    /** One-time override for this share session only — not saved to profile/course. */
    var oneTimeImagePath by remember { mutableStateOf<String?>(null) }

    val chooseShareImage = rememberPhotoChooseHandler(
        galleryTitle = "Share background",
        onSavedPath = { path ->
            oneTimeImagePath = path
            useImage = true
        }
    )

    val effectiveImagePath = oneTimeImagePath ?: backgroundImagePath
    val hasImage = !effectiveImagePath.isNullOrBlank()
    val maxSheetHeight = (LocalConfiguration.current.screenHeightDp * 0.78f).dp

    val options = remember(style, theme, aspect, useImage, effectiveImagePath) {
        ShareCards.RenderOptions(
            style = style,
            theme = theme,
            aspect = aspect,
            useBackgroundImage = useImage && hasImage,
            backgroundImagePath = effectiveImagePath
        )
    }
    val preview: Bitmap = remember(payload, options) { ShareCards.render(payload, options) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = preview.asImageBitmap(),
                    contentDescription = "Preview",
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .aspectRatio(aspect.width / aspect.height.toFloat())
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Fit
                )
            }

            Text(stringResource(R.string.label_layout), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = style == ShareStyle.POSTER,
                    onClick = { style = ShareStyle.POSTER },
                    label = { Text(stringResource(R.string.label_poster)) }
                )
                FilterChip(
                    selected = style == ShareStyle.SPLIT_BAND,
                    onClick = { style = ShareStyle.SPLIT_BAND },
                    label = { Text(stringResource(R.string.label_split_band)) }
                )
                FilterChip(
                    selected = style == ShareStyle.TYPE_LEDGE,
                    onClick = { style = ShareStyle.TYPE_LEDGE },
                    label = { Text(stringResource(R.string.label_type_ledge)) }
                )
            }

            HorizontalDivider()

            Text(stringResource(R.string.label_color_theme), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ShareCards.themes.forEach { item ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(item.accent))
                                .then(
                                    if (theme.id == item.id) {
                                        Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else Modifier
                                )
                                .clickable { theme = item }
                        )
                        Text(item.label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }

            HorizontalDivider()

            Text(stringResource(R.string.label_ratio), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = aspect == ShareAspect.SQUARE,
                    onClick = { aspect = ShareAspect.SQUARE },
                    label = { Text(stringResource(R.string.label_square)) }
                )
                FilterChip(
                    selected = aspect == ShareAspect.STORY,
                    onClick = { aspect = ShareAspect.STORY },
                    label = { Text(stringResource(R.string.label_story)) }
                )
            }

            HorizontalDivider()

            Text(stringResource(R.string.label_background_image), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                stringResource(R.string.label_pick_share_photo),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (hasImage && useImage) {
                val thumb = remember(effectiveImagePath) {
                    effectiveImagePath?.let { path ->
                        runCatching { BitmapFactory.decodeFile(File(path).absolutePath) }.getOrNull()
                    }
                }
                thumb?.let {
                    Image(
                        bitmap = it.asImageBitmap(),
                        contentDescription = "Share background",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(ImageBeautyScorer.HERO_ASPECT)
                            .clip(RoundedCornerShape(14.dp))
                    )
                }
            }

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(stringResource(R.string.label_use_bg_image), fontWeight = FontWeight.Medium)
                    Text(
                        when {
                            oneTimeImagePath != null -> "Custom photo for this share"
                            !backgroundImagePath.isNullOrBlank() -> "From this screen’s appearance"
                            else -> "No image selected yet"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = useImage && hasImage,
                    onCheckedChange = { checked ->
                        if (checked && !hasImage) {
                            chooseShareImage()
                        } else {
                            useImage = checked
                        }
                    }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = chooseShareImage,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (hasImage) "Change image" else "Pick image")
                }
                if (oneTimeImagePath != null) {
                    TextButton(
                        onClick = {
                            oneTimeImagePath = null
                            useImage = !backgroundImagePath.isNullOrBlank() && useImage
                        }
                    ) { Text(stringResource(R.string.label_clear)) }
                }
            }

            Button(
                onClick = {
                    ShareCards.shareBitmap(context, ShareCards.render(payload, options), fileName, subject)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Share, null, Modifier.padding(end = 8.dp))
                Text(stringResource(R.string.label_export_share))
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
