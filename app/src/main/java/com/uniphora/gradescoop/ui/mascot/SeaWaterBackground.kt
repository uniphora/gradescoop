package com.uniphora.gradescoop.ui.mascot

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val SeaGradient = listOf(
    Color(0xFF87CEEB),
    Color(0xFF2E8BC0),
    Color(0xFF145A72),
    Color(0xFF0B3A4A)
)

/**
 * Seamless underwater backdrop. Uses continuous elapsed time (no Restart loop),
 * so caustics and bubbles never hitch at a period boundary.
 */
@Composable
fun SeaWaterBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit = {}
) {
    var seconds by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { frame ->
                seconds = ((frame - start) / 1_000_000_000.0).toFloat()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(SeaGradient))
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val t = seconds

            // Soft caustic blobs — pure sin/cos of continuous time (seamless)
            for (i in 0 until 7) {
                val speed = 0.11f + i * 0.017f
                val cx = w * (0.5f + 0.42f * sin(t * speed + i * 1.7f))
                val cy = h * (0.38f + 0.18f * cos(t * (speed * 0.85f) + i * 0.9f))
                drawCircle(
                    color = Color.White.copy(alpha = 0.055f + (i % 3) * 0.01f),
                    radius = w * (0.10f + (i % 4) * 0.015f),
                    center = Offset(cx, cy)
                )
            }

            // Bubbles: continuous rise with soft fade in/out so wraps never hard-cut.
            for (i in 0 until 14) {
                val rise = 0.10f + (i % 5) * 0.016f
                val phase = t * rise + i * 0.173f
                val frac = phase - kotlin.math.floor(phase.toDouble()).toFloat()
                // Drift with continuous sin (no X wrap jump)
                val bx = w * (0.08f + 0.84f * ((i * 0.13f) % 1f) + 0.04f * sin(t * 0.35f + i))
                val by = h * (1.08f - frac * 1.20f)
                val alpha = when {
                    frac < 0.08f -> (frac / 0.08f) * 0.26f
                    frac > 0.88f -> ((1f - frac) / 0.12f) * 0.26f
                    else -> 0.26f
                }
                if (alpha <= 0.01f) continue
                drawCircle(
                    color = Color.White.copy(alpha = alpha.coerceIn(0f, 0.28f)),
                    radius = 3.5f + (i % 4) * 2.2f,
                    center = Offset(bx, by)
                )
            }

            // Gentle surface shimmer band
            val shimmerY = h * (0.12f + 0.02f * sin(t * 0.7f))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(w * 0.5f, shimmerY),
                    radius = w * 0.55f
                ),
                radius = w * 0.55f,
                center = Offset(w * 0.5f, shimmerY)
            )
        }
        content()
    }
}

private fun Float.mod(m: Float): Float {
    val r = this % m
    return if (r < 0) r + m else r
}

@Suppress("unused")
private val PiF = PI.toFloat()
