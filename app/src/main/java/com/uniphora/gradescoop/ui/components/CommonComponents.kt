package com.uniphora.gradescoop.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.uniphora.gradescoop.R
import com.uniphora.gradescoop.ui.theme.DefaultHeroBackground
import com.uniphora.gradescoop.ui.theme.DefaultHeroOnBackground
import com.uniphora.gradescoop.ui.theme.LocalCardContainerColor
import com.uniphora.gradescoop.ui.util.parseHexColor
import java.io.File

fun Double.tabular(digits: Int = 2): String = "%.${digits}f".format(this)

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp)
    )
}

@Composable
fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    supporting: String? = null
) {
    val customCard = LocalCardContainerColor.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = if (customCard != Color.Unspecified) {
            customCard
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        tonalElevation = 0.dp
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 16.dp)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold
            )
            if (supporting != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun HeroPanel(
    modifier: Modifier = Modifier,
    colorHex: String? = null,
    imagePath: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val customColor = parseHexColor(colorHex)
    val bitmap = remember(imagePath) {
        imagePath?.takeIf { it.isNotBlank() }?.let { path ->
            runCatching {
                android.graphics.BitmapFactory.decodeFile(File(path).absolutePath)
            }.getOrNull()
        }
    }
    val customBrush = customColor?.let { heroGradientBrush(it) }
    val contentColor = when {
        bitmap != null -> Color.White
        customColor != null && customColor.luminance() < 0.55f -> Color.White
        customColor != null -> Color(0xFF1A1A1A)
        else -> DefaultHeroOnBackground
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .then(
                when {
                    bitmap != null -> Modifier
                    customBrush != null -> Modifier.background(customBrush)
                    else -> Modifier.background(DefaultHeroBackground)
                }
            )
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.45f))
            )
        }
        Column(
            Modifier.padding(20.dp),
            content = {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalContentColor provides contentColor
                ) {
                    content()
                }
            }
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    modifier: Modifier = Modifier,
    emphasize: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = if (emphasize) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        }
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge,
            color = if (emphasize) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSecondaryContainer
            },
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun WeightBar(
    allocated: Double,
    modifier: Modifier = Modifier
) {
    val progress = (allocated / 100.0).toFloat().coerceIn(0f, 1.2f)
    val ok = allocated in 99.5..100.5
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.weight_allocated, allocated),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
            )
            if (!ok) {
                StatusPill(
                    text = stringResource(
                        if (allocated < 100) R.string.weight_warning_under
                        else R.string.weight_warning_over
                    ),
                    emphasize = allocated > 100.5
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction = progress.coerceAtMost(1f))
                    .height(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        when {
                            ok -> MaterialTheme.colorScheme.primary
                            allocated > 100.5 -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.tertiary
                        }
                    )
            )
        }
    }
}
