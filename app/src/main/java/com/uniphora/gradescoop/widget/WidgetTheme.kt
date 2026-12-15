package com.uniphora.gradescoop.widget

import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Box
import androidx.glance.material3.ColorProviders
import com.uniphora.gradescoop.ui.theme.DarkColors
import com.uniphora.gradescoop.ui.theme.LightColors

@Composable
fun GradeScoopWidgetTheme(content: @Composable () -> Unit) {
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

@Composable
fun WidgetSurface(
    modifier: GlanceModifier = GlanceModifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .appWidgetBackground()
            .cornerRadius(28.dp)
            .background(GlanceTheme.colors.surface)
    ) {
        content()
    }
}
