package com.uniphora.gradescoop.ui.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ShareStyle { POSTER, SPLIT_BAND, TYPE_LEDGE }

enum class ShareAspect(val width: Int, val height: Int, val label: String) {
    SQUARE(1080, 1080, "Square"),
    STORY(1080, 1920, "IG Story")
}

data class ShareTheme(
    val id: String,
    val label: String,
    val background: Int,
    val onBackground: Int,
    val accent: Int,
    val muted: Int,
    val surface: Int
)

object ShareCards {

    val themes: List<ShareTheme> = listOf(
        ShareTheme("ink", "Ink", 0xFF0E1116.toInt(), 0xFFF4F1EA.toInt(), 0xFFFF6B3D.toInt(), 0xFF9AA3B2.toInt(), 0xFF1A1F27.toInt()),
        ShareTheme("chalk", "Chalk", 0xFFF3EFE6.toInt(), 0xFF171717.toInt(), 0xFF0F6E56.toInt(), 0xFF6B655C.toInt(), 0xFFE7E1D4.toInt()),
        ShareTheme("volt", "Volt", 0xFF11140F.toInt(), 0xFFE8FF6A.toInt(), 0xFFE8FF6A.toInt(), 0xFF8A9470.toInt(), 0xFF1C2218.toInt()),
        ShareTheme("tide", "Tide", 0xFF071820.toInt(), 0xFFE8F4F8.toInt(), 0xFF3AD0C8.toInt(), 0xFF7A99A6.toInt(), 0xFF0E2A35.toInt()),
        ShareTheme("bloom", "Bloom", 0xFFFFF5F0.toInt(), 0xFF2A1215.toInt(), 0xFFD7263D.toInt(), 0xFF8C5A5F.toInt(), 0xFFF7E4DE.toInt()),
        ShareTheme("cobalt", "Cobalt", 0xFF0A1630.toInt(), 0xFFEAF0FF.toInt(), 0xFF5B8CFF.toInt(), 0xFF8FA0C4.toInt(), 0xFF132246.toInt()),
        ShareTheme("sand", "Sand", 0xFFFAF3E8.toInt(), 0xFF2B2118.toInt(), 0xFFC47A2C.toInt(), 0xFF8A7460.toInt(), 0xFFF0E4D2.toInt()),
        ShareTheme("noir", "Noir", 0xFF080808.toInt(), 0xFFF2F2F2.toInt(), 0xFFFFFFFF.toInt(), 0xFF888888.toInt(), 0xFF161616.toInt())
    )

    data class SharePayload(
        val eyebrow: String,
        val title: String,
        val metricLabel: String,
        val metricValue: String,
        val lines: List<String> = emptyList(),
        val titleIsHeroMetric: Boolean = false
    )

    data class RenderOptions(
        val style: ShareStyle = ShareStyle.POSTER,
        val theme: ShareTheme = themes.first(),
        val aspect: ShareAspect = ShareAspect.STORY,
        val useBackgroundImage: Boolean = false,
        val backgroundImagePath: String? = null
    )

    fun render(payload: SharePayload, options: RenderOptions): Bitmap {
        val w = options.aspect.width
        val h = options.aspect.height
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val image = options.backgroundImagePath
            ?.takeIf { options.useBackgroundImage && it.isNotBlank() }
            ?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }

        if (image != null) {
            drawBitmapCover(canvas, image, w, h)
            canvas.drawColor(0xB0000000.toInt())
        } else {
            canvas.drawColor(options.theme.background)
            drawNoiseWash(canvas, w, h, options.theme.surface)
        }

        val ink = if (image != null) 0xFFFFFFFF.toInt() else options.theme.onBackground
        val muted = if (image != null) 0xFFD0D0D0.toInt() else options.theme.muted
        val accent = if (image != null) 0xFFFFFFFF.toInt() else options.theme.accent
        val surface = if (image != null) 0x28FFFFFF else options.theme.surface
        val story = options.aspect == ShareAspect.STORY

        when (options.style) {
            ShareStyle.POSTER -> drawTicketPoster(canvas, w, h, payload, ink, muted, accent, surface, story)
            ShareStyle.SPLIT_BAND -> drawRailSplit(canvas, w, h, payload, ink, muted, accent, options.theme, story, image != null)
            ShareStyle.TYPE_LEDGE -> drawStackLedge(canvas, w, h, payload, ink, muted, accent, surface, story)
        }
        return bmp
    }

    fun shareBitmap(context: Context, bitmap: Bitmap, fileName: String, subject: String) {
        val dir = File(context.cacheDir, "shares").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, subject).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Dense “grade ticket”: brand rail, huge metric, tight meta stack. */
    private fun drawTicketPoster(
        canvas: Canvas, w: Int, h: Int, p: SharePayload,
        ink: Int, muted: Int, accent: Int, surface: Int, story: Boolean
    ) {
        val pad = w * 0.08f
        val topGap = if (story) h * 0.12f else h * 0.055f
        var y = topGap

        // Accent slash
        val slash = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawRect(0f, 0f, w * 0.018f, h.toFloat(), slash)

        drawBrandWordmark(canvas, pad, y + w * 0.03f, w * 0.036f, accent)
        y += if (story) h * 0.08f else h * 0.07f

        drawFittedText(
            canvas, p.eyebrow.uppercase(Locale.US), pad, y,
            maxWidth = w - pad * 2f, maxSize = w * 0.028f, minSize = w * 0.018f,
            bold = true, color = muted, letterSpacing = 0.12f
        )
        y += if (story) h * 0.045f else h * 0.038f

        val hero = if (p.titleIsHeroMetric) p.title else p.metricValue
        val heroSize = fitTextSize(hero, w - pad * 2f, if (story) w * 0.28f else w * 0.24f, w * 0.12f, true)
        canvas.drawText(hero, pad, y + heroSize * 0.85f, paint(heroSize, true, ink).apply {
            letterSpacing = -0.04f
        })
        y += heroSize * (if (story) 1.15f else 1.02f)

        // Tight rule
        canvas.drawRect(pad, y, pad + w * 0.12f, y + 6f, slash)
        y += if (story) h * 0.04f else h * 0.028f

        val title = if (p.titleIsHeroMetric) "${p.metricLabel}  ·  ${p.metricValue}" else p.title
        y += drawMultiline(
            canvas, title, pad, y, w - pad * 2f,
            maxSize = w * 0.048f, minSize = w * 0.032f, bold = true, color = ink,
            lineSpacingMult = 0.92f, maxLines = 3
        )
        y += if (story) h * 0.02f else h * 0.012f

        if (!p.titleIsHeroMetric) {
            y += drawFittedText(
                canvas, p.metricLabel, pad, y,
                maxWidth = w - pad * 2f, maxSize = w * 0.03f, minSize = w * 0.022f,
                bold = false, color = muted
            )
            y += if (story) h * 0.028f else h * 0.018f
        }

        // Meta slab
        val slabTop = y
        val lineH = if (story) h * 0.038f else h * 0.034f
        val slabH = (p.lines.size.coerceAtLeast(1) * lineH) + (if (story) h * 0.04f else h * 0.028f)
        val slabPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surface }
        canvas.drawRoundRect(RectF(pad, slabTop, w - pad, slabTop + slabH), 28f, 28f, slabPaint)
        var ly = slabTop + (if (story) h * 0.028f else h * 0.022f)
        p.lines.forEach { line ->
            ly += drawFittedText(
                canvas, line, pad + w * 0.035f, ly,
                maxWidth = w - pad * 2f - w * 0.07f, maxSize = w * 0.032f, minSize = w * 0.022f,
                bold = false, color = ink
            )
            ly += if (story) h * 0.01f else h * 0.006f
        }

        canvas.drawText(dateLine(), pad, h - pad * 0.75f, paint(w * 0.022f, false, muted))
    }

    /** Vertical accent rail + dense right column. */
    private fun drawRailSplit(
        canvas: Canvas, w: Int, h: Int, p: SharePayload,
        ink: Int, muted: Int, accent: Int, theme: ShareTheme, story: Boolean, onPhoto: Boolean
    ) {
        val band = w * 0.11f
        canvas.drawRect(0f, 0f, band, h.toFloat(), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (onPhoto) 0x66FFFFFF else accent
        })
        canvas.save()
        canvas.rotate(-90f, band * 0.52f, h * 0.78f)
        drawBrandWordmark(
            canvas, band * 0.52f, h * 0.78f, w * 0.03f,
            if (onPhoto) 0xFF111111.toInt() else theme.background
        )
        canvas.restore()

        val x = band + w * 0.06f
        val maxW = w - x - w * 0.07f
        var y = if (story) h * 0.16f else h * 0.1f

        y += drawFittedText(canvas, p.eyebrow.uppercase(Locale.US), x, y, maxW, w * 0.026f, w * 0.018f, true, muted, 0.1f)
        y += if (story) h * 0.04f else h * 0.028f

        val hero = if (p.titleIsHeroMetric) p.title else p.metricValue
        val heroSize = fitTextSize(hero, maxW, if (story) w * 0.22f else w * 0.18f, w * 0.1f, true)
        canvas.drawText(hero, x, y + heroSize * 0.85f, paint(heroSize, true, ink).apply { letterSpacing = -0.035f })
        y += heroSize * (if (story) 1.2f else 1.05f)

        val title = if (p.titleIsHeroMetric) p.metricLabel else p.title
        y += drawMultiline(canvas, title, x, y, maxW, w * 0.046f, w * 0.03f, true, ink, 0.9f, 3)
        y += if (story) h * 0.03f else h * 0.018f

        if (!p.titleIsHeroMetric) {
            y += drawFittedText(canvas, "${p.metricLabel}  ${p.metricValue}", x, y, maxW, w * 0.03f, w * 0.022f, false, muted)
            y += if (story) h * 0.03f else h * 0.02f
        }
        p.lines.forEach {
            y += drawFittedText(canvas, it, x, y, maxW, w * 0.03f, w * 0.022f, false, muted)
            y += if (story) h * 0.018f else h * 0.012f
        }
        canvas.drawText(dateLine(), x, h * 0.93f, paint(w * 0.02f, false, muted))
    }

    /** Oversize metric sitting on a hard ledge block — editorial stack. */
    private fun drawStackLedge(
        canvas: Canvas, w: Int, h: Int, p: SharePayload,
        ink: Int, muted: Int, accent: Int, surface: Int, story: Boolean
    ) {
        val pad = w * 0.08f
        var y = if (story) h * 0.11f else h * 0.06f
        drawBrandWordmark(canvas, pad, y + w * 0.028f, w * 0.032f, accent)
        y += if (story) h * 0.09f else h * 0.075f

        val hero = if (p.titleIsHeroMetric) p.title else p.metricValue
        val heroSize = fitTextSize(hero, w - pad * 2f, if (story) w * 0.26f else w * 0.22f, w * 0.11f, true)
        canvas.drawText(hero, pad, y + heroSize * 0.82f, paint(heroSize, true, ink).apply { letterSpacing = -0.045f })
        y += heroSize * (if (story) 1.05f else 0.95f)

        val ledgeTop = y
        val ledgeH = if (story) h * 0.2f else h * 0.18f
        canvas.drawRoundRect(
            RectF(pad * 0.45f, ledgeTop, w - pad * 0.45f, ledgeTop + ledgeH),
            36f, 36f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surface }
        )
        canvas.drawRoundRect(
            RectF(pad * 0.45f, ledgeTop, pad * 0.45f + 16f, ledgeTop + ledgeH),
            10f, 10f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        )

        var ly = ledgeTop + (if (story) h * 0.045f else h * 0.04f)
        val ledgeText = if (p.titleIsHeroMetric) p.eyebrow else p.title
        ly += drawMultiline(
            canvas, ledgeText, pad + w * 0.04f, ly, w - pad * 2.2f,
            w * 0.04f, w * 0.028f, true, ink, 0.9f, 2
        )
        ly += if (story) h * 0.015f else h * 0.01f
        drawFittedText(
            canvas,
            if (p.titleIsHeroMetric) "${p.metricLabel} ${p.metricValue}" else p.metricLabel,
            pad + w * 0.04f, ly, w - pad * 2.2f, w * 0.028f, w * 0.02f, false, muted
        )

        y = ledgeTop + ledgeH + (if (story) h * 0.05f else h * 0.035f)
        p.lines.forEach {
            y += drawFittedText(canvas, it, pad, y, w - pad * 2f, w * 0.03f, w * 0.022f, false, muted)
            y += if (story) h * 0.018f else h * 0.012f
        }
        canvas.drawText(dateLine(), pad, h - pad * 0.7f, paint(w * 0.02f, false, muted))
    }

    private fun drawNoiseWash(canvas: Canvas, w: Int, h: Int, color: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                color, 0x00FFFFFF, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h * 0.45f, paint)
    }

    private fun drawBitmapCover(canvas: Canvas, bitmap: Bitmap, dstW: Int, dstH: Int) {
        val srcW = bitmap.width.toFloat()
        val srcH = bitmap.height.toFloat()
        if (srcW <= 0f || srcH <= 0f) return
        val scale = maxOf(dstW / srcW, dstH / srcH)
        val srcCropW = dstW / scale
        val srcCropH = dstH / scale
        val srcLeft = ((srcW - srcCropW) / 2f).coerceAtLeast(0f)
        val srcTop = ((srcH - srcCropH) / 2f).coerceAtLeast(0f)
        val src = Rect(
            srcLeft.toInt(),
            srcTop.toInt(),
            (srcLeft + srcCropW).toInt().coerceAtMost(bitmap.width),
            (srcTop + srcCropH).toInt().coerceAtMost(bitmap.height)
        )
        canvas.drawBitmap(bitmap, src, Rect(0, 0, dstW, dstH), null)
    }

    private fun dateLine(): String =
        SimpleDateFormat("yyyy · MMM d", Locale.getDefault()).format(Date())

    private fun drawBrandWordmark(canvas: Canvas, x: Float, baseline: Float, textSize: Float, color: Int) {
        val mark = textSize * 1.45f
        drawTurtleMark(canvas, x, baseline - textSize * 0.92f, mark, color)
        canvas.drawText("GradeScoop", x + mark * 1.12f, baseline, paint(textSize, true, color))
    }

    private fun drawTurtleMark(canvas: Canvas, left: Float, top: Float, size: Float, color: Int) {
        val cx = left + size * 0.48f
        val cy = top + size * 0.55f
        val s = size * 0.0115f
        val layer = canvas.saveLayer(left - 2f, top - 2f, left + size + 2f, top + size + 2f, null)
        canvas.translate(cx, cy)
        canvas.rotate(-36f)
        canvas.scale(s, s)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }
        fun oval(ox: Float, oy: Float, rx: Float, ry: Float, rot: Float) {
            canvas.save()
            canvas.rotate(rot, ox, oy)
            canvas.drawOval(RectF(ox - rx, oy - ry, ox + rx, oy + ry), fill)
            canvas.restore()
        }
        oval(-28f, -2f, 11.5f, 7.2f, -28f)
        oval(-10f, 20f, 9.5f, 6.5f, -40f)
        oval(10f, 18f, 10.5f, 6.8f, 35f)
        oval(20f, 6f, 9.0f, 6.0f, 55f)
        canvas.drawOval(RectF(-22f, -18f, 22f, 18f), fill)
        val head = Path().apply {
            moveTo(15.5f, -8.5f)
            cubicTo(17f, -20f, 32f, -26f, 43.5f, -16.5f)
            cubicTo(51f, -9.5f, 47.5f, 1.5f, 36.5f, 2.5f)
            cubicTo(27f, 3.2f, 17.5f, -1.5f, 15.5f, -7f)
            cubicTo(15f, -7.8f, 15.2f, -8.3f, 15.5f, -8.5f)
            close()
        }
        canvas.drawPath(head, fill)
        val punch = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
        }
        canvas.drawCircle(37.5f, -12.5f, 2.3f, punch)
        val xStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.8f
            strokeCap = Paint.Cap.ROUND
            xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
        }
        canvas.drawLine(0f, -11f, 0f, 11f, xStroke)
        canvas.drawLine(-12f, 0f, 12f, 0f, xStroke)
        canvas.restoreToCount(layer)
    }

    private fun paint(size: Float, bold: Boolean, color: Int, letterSpacing: Float = 0f) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
            this.letterSpacing = letterSpacing
            isSubpixelText = true
        }

    private fun fitTextSize(
        text: String,
        maxWidth: Float,
        maxSize: Float,
        minSize: Float,
        bold: Boolean
    ): Float {
        var lo = minSize
        var hi = maxSize
        var best = minSize
        repeat(14) {
            val mid = (lo + hi) / 2f
            val width = paint(mid, bold, 0).measureText(text)
            if (width <= maxWidth) {
                best = mid
                lo = mid
            } else {
                hi = mid
            }
        }
        return best
    }

    /** Draws single-line fitted text; returns approximate advance height used. */
    private fun drawFittedText(
        canvas: Canvas,
        text: String,
        x: Float,
        baseline: Float,
        maxWidth: Float,
        maxSize: Float,
        minSize: Float,
        bold: Boolean,
        color: Int,
        letterSpacing: Float = 0f
    ): Float {
        val size = fitTextSize(text, maxWidth, maxSize, minSize, bold)
        val p = paint(size, bold, color, letterSpacing)
        canvas.drawText(text, x, baseline + size * 0.15f, p)
        return size * 1.05f
    }

    /** Multiline with shrink-to-fit; returns height consumed. */
    private fun drawMultiline(
        canvas: Canvas,
        text: String,
        x: Float,
        top: Float,
        maxWidth: Float,
        maxSize: Float,
        minSize: Float,
        bold: Boolean,
        color: Int,
        lineSpacingMult: Float,
        maxLines: Int
    ): Float {
        var size = maxSize
        var layout: StaticLayout
        while (true) {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size
                this.color = color
                typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
            }
            layout = StaticLayout.Builder.obtain(text, 0, text.length, tp, maxWidth.toInt().coerceAtLeast(1))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, lineSpacingMult)
                .setIncludePad(false)
                .setMaxLines(maxLines)
                .build()
            if (size <= minSize || layout.lineCount <= maxLines && !layout.getEllipsisCount(layout.lineCount - 1).let { it > 0 && size > minSize }) {
                // Prefer shrinking until content fits without ellipsis when possible
                val overflow = (0 until layout.lineCount).any { layout.getEllipsisCount(it) > 0 }
                if (!overflow || size <= minSize + 0.5f) break
            }
            size = (size * 0.92f).coerceAtLeast(minSize)
            if (size == minSize) break
        }
        canvas.save()
        canvas.translate(x, top)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }
}
