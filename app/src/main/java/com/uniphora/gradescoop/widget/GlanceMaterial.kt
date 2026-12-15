package com.uniphora.gradescoop.widget

import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.glance.GlanceTheme
import androidx.glance.material3.ColorProviders
import com.uniphora.gradescoop.ui.theme.DarkColors
import com.uniphora.gradescoop.ui.theme.LightColors
import java.util.Calendar

@Composable
fun GradeScoopGlanceTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colors = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ColorProviders(
            light = dynamicLightColorScheme(context),
            dark = dynamicDarkColorScheme(context)
        )
    } else {
        ColorProviders(light = LightColors, dark = DarkColors)
    }
    GlanceTheme(colors = colors, content = content)
}

/** Short lines that stay off the dashboard cheer copy, and change by day. */
fun widgetCheer(cgpa: Double?, target: Double, honours: String): String {
    val day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
    val lines = when {
        cgpa == null -> listOf(
            "First logged grade starts this.",
            "CGPA is empty until a score lands.",
            "Open a course and log one result."
        )
        cgpa >= target -> listOf(
            "$honours is covered.",
            "Target ${"%.2f".format(target)} is already met.",
            "Holding above the goal."
        )
        target - cgpa <= 0.15 -> listOf(
            "${"%.2f".format(target - cgpa)} under ${"%.2f".format(target)}.",
            "One strong term can close the gap.",
            "Target is close. Don't give the points back."
        )
        else -> listOf(
            "Goal ${"%.2f".format(target)}. Gap ${"%.2f".format(target - cgpa)}.",
            "Still climbing toward ${"%.2f".format(target)}.",
            "Each semester moves the average."
        )
    }
    return lines[day % lines.size]
}
