package com.uniphora.gradescoop.ui.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uniphora.gradescoop.data.media.DeviceImage
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Right-edge fast scroller for the Recent photo grid.
 * While dragging, shows a year/month bubble:
 *   2026
 *   DEC
 */
@Composable
fun GalleryFastScroller(
    gridState: LazyGridState,
    recentImages: List<DeviceImage>,
    /** Lazy grid index of the first Recent photo item. */
    recentFirstGridIndex: Int,
    modifier: Modifier = Modifier
) {
    if (recentImages.size < 12) return

    val scope = rememberCoroutineScope()
    var thumbFraction by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var bubbleLabel by remember { mutableStateOf<Pair<String, String>?>(null) }

    LaunchedEffect(gridState, recentImages.size, recentFirstGridIndex) {
        snapshotFlow {
            val info = gridState.layoutInfo
            val visible = info.visibleItemsInfo
            val firstRecentVisible = visible
                .map { it.index - recentFirstGridIndex }
                .firstOrNull { it >= 0 }
                ?: 0
            firstRecentVisible.coerceIn(0, (recentImages.size - 1).coerceAtLeast(0))
        }
            .distinctUntilChanged()
            .collect { recentIdx ->
                if (!dragging && recentImages.isNotEmpty()) {
                    thumbFraction = recentIdx.toFloat() / (recentImages.size - 1).coerceAtLeast(1)
                }
            }
    }

    fun scrollToFraction(fraction: Float) {
        val f = fraction.coerceIn(0f, 1f)
        thumbFraction = f
        val idx = (f * (recentImages.size - 1)).roundToInt().coerceIn(0, recentImages.lastIndex)
        val img = recentImages[idx]
        bubbleLabel = yearMonthLabel(img)
        scope.launch {
            gridState.scrollToItem(recentFirstGridIndex + idx)
        }
    }

    BoxWithConstraints(modifier.fillMaxHeight().width(52.dp)) {
        val density = LocalDensity.current
        val trackHeight = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val thumbH = 48.dp
        val thumbHpx = with(density) { thumbH.toPx() }
        val travel = (trackHeight - thumbHpx).coerceAtLeast(1f)
        val thumbY = thumbFraction * travel

        Box(
            Modifier
                .fillMaxSize()
                .padding(vertical = 8.dp)
                .pointerInput(recentImages.size, recentFirstGridIndex) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            val f = ((offset.y - thumbHpx / 2f) / travel).coerceIn(0f, 1f)
                            scrollToFraction(f)
                        },
                        onDragEnd = {
                            dragging = false
                            bubbleLabel = null
                        },
                        onDragCancel = {
                            dragging = false
                            bubbleLabel = null
                        },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            val y = change.position.y
                            val f = ((y - thumbHpx / 2f) / travel).coerceIn(0f, 1f)
                            scrollToFraction(f)
                        }
                    )
                }
        ) {
            // Track
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
                    .width(4.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            )

            // Thumb
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 3.dp)
                    .offset { IntOffset(0, thumbY.roundToInt()) }
                    .size(width = 10.dp, height = thumbH)
                    .clip(RoundedCornerShape(5.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = if (dragging) 1f else 0.75f))
            )

            // Year / month bubble
            if (dragging) {
                bubbleLabel?.let { (year, month) ->
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 22.dp)
                            .offset { IntOffset(0, (thumbY - 8f).roundToInt().coerceAtLeast(0)) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.inverseSurface,
                        tonalElevation = 4.dp,
                        shadowElevation = 4.dp
                    ) {
                        Column(
                            Modifier
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .width(48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                year,
                                color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.75f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(48.dp)
                            )
                            Text(
                                month,
                                color = MaterialTheme.colorScheme.inverseOnSurface,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.width(48.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun yearMonthLabel(image: DeviceImage): Pair<String, String> {
    val ms = when {
        image.sortKeyMs > 0L -> image.sortKeyMs
        image.dateAddedSec > 0L -> image.dateAddedSec * 1000L
        else -> System.currentTimeMillis()
    }
    val cal = Calendar.getInstance().apply { timeInMillis = ms }
    val year = cal.get(Calendar.YEAR).toString()
    val month = cal.getDisplayName(Calendar.MONTH, Calendar.SHORT, Locale.US)
        ?.uppercase(Locale.US)
        ?.take(3)
        ?: "JAN"
    return year to month
}
