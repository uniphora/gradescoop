package com.uniphora.gradescoop.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * On-device ranking for hero/campus-friendly photos (no network / ML).
 *
 * ## How a “good” photo is chosen
 * 1. **Metadata pre-rank** — prefer higher resolution, landscape/wide frames, and newer shots;
 *    drop tiny / extreme-portrait screenshot-like sizes.
 * 2. **Pixel score** on a small decode of the best candidates:
 *    - **Sharpness** — mean gradient energy (edges), so blurry shots lose
 *    - **Exposure** — mid-tone mean + penalties for crushed blacks / blown highlights
 *    - **Contrast** — luminance spread (flat grey images lose)
 *    - **Colorfulness** — average chroma (muted UI screenshots lose; campus color wins)
 *    - **Wide-aspect bonus** — closer to a banner/hero shape scores higher
 *    - **Center punch** — a little extra weight when the middle third has stronger edges
 * 3. Top results become the expanded “Suggested” strip above the gallery.
 */
object ImageBeautyScorer {

    /** Width / height used by dashboard & course heroes (wide card). */
    const val HERO_ASPECT = 2.35f

    suspend fun recommend(
        context: Context,
        images: List<DeviceImage>,
        count: Int = 6
    ): List<DeviceImage> = withContext(Dispatchers.Default) {
        if (images.isEmpty()) return@withContext emptyList()

        val nowSec = System.currentTimeMillis() / 1000L
        val preRanked = images
            .asSequence()
            .filter { passesMetadataGate(it) }
            .map { it to metadataScore(it, nowSec) }
            .sortedByDescending { it.second }
            .map { it.first }
            .take(36)
            .toList()

        if (preRanked.isEmpty()) {
            return@withContext images.take(count.coerceAtLeast(1))
        }

        preRanked
            .map { img -> img to pixelScore(context, img, nowSec) }
            .sortedByDescending { it.second }
            .map { it.first }
            .distinctBy { it.id }
            .take(count.coerceIn(3, 8))
    }

    private fun passesMetadataGate(image: DeviceImage): Boolean {
        val w = image.width
        val h = image.height
        if (w > 0 && h > 0) {
            val minSide = min(w, h)
            val maxSide = max(w, h)
            if (minSide < 240) return false
            if (w * h < 180_000) return false // ~ below ~500x360
            val aspect = w.toFloat() / h
            // Extreme tall phone screenshots / chat dumps
            if (aspect < 0.48f && maxSide > 1600) return false
        }
        return true
    }

    private fun metadataScore(image: DeviceImage, nowSec: Long): Double {
        val w = image.width.coerceAtLeast(1)
        val h = image.height.coerceAtLeast(1)
        val mp = (w.toDouble() * h) / 1_000_000.0
        val resolution = (ln(1.0 + mp) / ln(13.0)).coerceIn(0.0, 1.0) // ~12MP → 1

        val aspect = w.toFloat() / h
        val landscape = when {
            aspect >= 1.2f -> 1.0
            aspect >= 0.95f -> 0.55
            aspect >= 0.7f -> 0.25
            else -> 0.05
        }
        val heroFit = 1.0 - min(1.0, abs(ln((aspect / HERO_ASPECT).toDouble())) / 2.2)

        val ageDays = ((nowSec - image.dateAddedSec).coerceAtLeast(0) / 86_400.0)
        val recency = (1.0 / (1.0 + ageDays / 45.0)).coerceIn(0.15, 1.0)

        return 0.38 * resolution + 0.28 * landscape + 0.18 * heroFit + 0.16 * recency
    }

    private fun pixelScore(context: Context, image: DeviceImage, nowSec: Long): Double {
        val bitmap = decodeSampled(context, image.uri, 128) ?: return metadataScore(image, nowSec) * 0.4
        try {
            val w = bitmap.width
            val h = bitmap.height
            if (w < 8 || h < 8) return -1.0

            val aspect = w.toFloat() / h
            val heroFit = 1.0 - min(1.0, abs(ln((aspect / HERO_ASPECT).toDouble())) / 2.0)
            val landscape = when {
                aspect >= 1.25f -> 1.0
                aspect >= 1.0f -> 0.7
                aspect >= 0.75f -> 0.35
                else -> 0.1
            }

            var sum = 0.0
            var sumSq = 0.0
            var satAcc = 0.0
            var crushed = 0
            var blown = 0
            var edgeAcc = 0.0
            var centerEdge = 0.0
            var n = 0
            var centerN = 0

            val stepX = max(1, w / 40)
            val stepY = max(1, h / 40)
            val x0 = w / 3
            val x1 = (2 * w) / 3
            val y0 = h / 3
            val y1 = (2 * h) / 3

            var y = 1
            while (y < h - 1) {
                var x = 1
                while (x < w - 1) {
                    val c = bitmap.getPixel(x, y)
                    val r = (c shr 16) and 0xFF
                    val g = (c shr 8) and 0xFF
                    val b = c and 0xFF
                    val lum = 0.2126 * r + 0.7152 * g + 0.0722 * b
                    sum += lum
                    sumSq += lum * lum
                    val mx = max(r, max(g, b)).toDouble()
                    val mn = min(r, min(g, b)).toDouble()
                    satAcc += if (mx > 0) (mx - mn) / mx else 0.0
                    if (lum < 18) crushed++
                    if (lum > 242) blown++

                    val left = luminance(bitmap.getPixel(x - 1, y))
                    val right = luminance(bitmap.getPixel(x + 1, y))
                    val up = luminance(bitmap.getPixel(x, y - 1))
                    val down = luminance(bitmap.getPixel(x, y + 1))
                    val gx = right - left
                    val gy = down - up
                    val edge = sqrt(gx * gx + gy * gy)
                    edgeAcc += edge

                    val inCenter = x in x0 until x1 && y in y0 until y1
                    if (inCenter) {
                        centerEdge += edge
                        centerN++
                    }

                    n++
                    x += stepX
                }
                y += stepY
            }
            if (n == 0) return -1.0

            val mean = sum / n
            val variance = (sumSq / n) - mean * mean
            val contrast = (sqrt(variance.coerceAtLeast(0.0)) / 64.0).coerceIn(0.0, 1.5)
            val sharpness = (edgeAcc / n / 90.0).coerceIn(0.0, 1.6)
            val exposureMid = (1.0 - abs(mean - 122.0) / 122.0).coerceIn(0.0, 1.0)
            val crushFrac = crushed.toDouble() / n
            val blowFrac = blown.toDouble() / n
            val exposure =
                (0.65 * exposureMid + 0.35 * (1.0 - (crushFrac + blowFrac).coerceIn(0.0, 1.0) * 2.2))
                    .coerceIn(0.0, 1.0)
            val colorfulness = (satAcc / n).coerceIn(0.0, 1.0)
            val centerPunch = if (centerN > 0) {
                ((centerEdge / centerN) / (edgeAcc / n).coerceAtLeast(1e-3)).coerceIn(0.6, 1.4) / 1.4
            } else {
                0.5
            }

            val ageDays = ((nowSec - image.dateAddedSec).coerceAtLeast(0) / 86_400.0)
            val recency = (1.0 / (1.0 + ageDays / 60.0)).coerceIn(0.2, 1.0)

            // Soft-reject near-uniform / screenshot greys
            val deadFlat = if (contrast < 0.12 && colorfulness < 0.08) 0.35 else 1.0

            return deadFlat * (
                0.28 * sharpness.coerceIn(0.0, 1.5) +
                    0.20 * exposure +
                    0.14 * contrast.coerceIn(0.0, 1.2) +
                    0.14 * colorfulness +
                    0.10 * landscape +
                    0.08 * heroFit.coerceIn(0.0, 1.0) +
                    0.04 * centerPunch +
                    0.02 * recency
                )
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    private fun luminance(color: Int): Double {
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    fun decodeSampled(context: Context, uri: Uri, maxSide: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            val largest = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            while (largest / sample > maxSide * 2) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        } catch (_: Exception) {
            null
        }
    }
}
