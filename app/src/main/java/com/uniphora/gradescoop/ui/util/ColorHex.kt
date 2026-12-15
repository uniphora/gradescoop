package com.uniphora.gradescoop.ui.util

import androidx.compose.ui.graphics.Color

fun parseHexColor(hex: String?, fallback: Color? = null): Color? {
    val raw = hex?.trim().orEmpty()
    if (raw.isEmpty()) return fallback
    val cleaned = raw.removePrefix("#")
    return try {
        when (cleaned.length) {
            6 -> Color(android.graphics.Color.parseColor("#$cleaned"))
            8 -> Color(android.graphics.Color.parseColor("#$cleaned"))
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}

fun Color.toHexRgb(): String {
    val r = (red * 255).toInt().coerceIn(0, 255)
    val g = (green * 255).toInt().coerceIn(0, 255)
    val b = (blue * 255).toInt().coerceIn(0, 255)
    return "#%02X%02X%02X".format(r, g, b)
}
