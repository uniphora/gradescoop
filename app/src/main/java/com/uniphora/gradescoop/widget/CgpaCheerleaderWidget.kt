package com.uniphora.gradescoop.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.components.Scaffold
import androidx.glance.appwidget.components.TitleBar
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.uniphora.gradescoop.GradeScoopApp
import com.uniphora.gradescoop.MainActivity
import com.uniphora.gradescoop.R
import com.uniphora.gradescoop.domain.engine.GpaEngine
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.random.Random

class CgpaCheerleaderWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as GradeScoopApp
        val bundle = app.container.repository.academicBundleFlow.first()
        val taken = bundle.profile.alreadyEarnedCredits + bundle.courses.sumOf { it.credits }
        val metrics = GpaEngine.fullMetrics(
            courses = bundle.courses,
            assessmentsByCourse = bundle.assessmentsByCourse,
            thresholds = bundle.thresholds,
            semesters = bundle.semesters,
            currentYear = bundle.profile.currentYearOfStudy,
            alreadyEarnedCredits = 0.0
        )
        val cgpaText = metrics.cgpa?.let { "%.2f".format(it) } ?: "—"
        val target = bundle.profile.targetGraduationCgpa
        val creditsText = context.getString(
            R.string.widget_credits_short,
            taken.toInt(),
            bundle.profile.totalDegreeCredits.toInt()
        )
        val cheer = widgetCheerLine(
            context = context,
            cgpa = metrics.cgpa,
            target = target,
            honoursLabel = bundle.profile.honoursLabel,
            userName = bundle.profile.userName
        )
        val progress = when {
            metrics.cgpa == null || target <= 0 -> 0f
            else -> (metrics.cgpa / target).toFloat().coerceIn(0f, 1f)
        }
        val targetLine = context.getString(
            R.string.widget_target_line,
            "%.2f".format(target),
            creditsText
        )

        provideContent {
            GradeScoopWidgetTheme {
                Scaffold(
                    backgroundColor = GlanceTheme.colors.widgetBackground,
                    titleBar = {
                        TitleBar(
                            startIcon = ImageProvider(R.drawable.ic_gray_mascot),
                            title = context.getString(R.string.cgpa),
                            iconColor = GlanceTheme.colors.primary,
                            textColor = GlanceTheme.colors.onSurface
                        )
                    },
                    content = {
                        Column(
                            modifier = GlanceModifier
                                .fillMaxSize()
                                .padding(horizontal = 4.dp)
                                .clickable(actionStartActivity<MainActivity>()),
                            verticalAlignment = Alignment.Top
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = GlanceModifier.defaultWeight()) {
                                    Text(
                                        text = cgpaText,
                                        style = TextStyle(
                                            color = GlanceTheme.colors.onSurface,
                                            fontSize = 34.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Text(
                                        text = targetLine,
                                        style = TextStyle(
                                            color = GlanceTheme.colors.onSurfaceVariant,
                                            fontSize = 12.sp
                                        ),
                                        maxLines = 1
                                    )
                                }
                                Image(
                                    provider = ImageProvider(R.drawable.ic_gray_mascot),
                                    contentDescription = context.getString(R.string.gray_name),
                                    modifier = GlanceModifier.size(40.dp),
                                    contentScale = ContentScale.Fit,
                                    colorFilter = ColorFilter.tint(GlanceTheme.colors.primary)
                                )
                            }
                            Spacer(GlanceModifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = progress,
                                modifier = GlanceModifier.fillMaxWidth().height(6.dp),
                                color = GlanceTheme.colors.primary,
                                backgroundColor = GlanceTheme.colors.secondaryContainer
                            )
                            Spacer(GlanceModifier.height(10.dp))
                            Text(
                                text = cheer,
                                style = TextStyle(
                                    color = GlanceTheme.colors.onSurfaceVariant,
                                    fontSize = 12.sp
                                ),
                                maxLines = 3
                            )
                        }
                    }
                )
            }
        }
    }
}

internal fun widgetCheerLine(
    context: Context,
    cgpa: Double?,
    target: Double,
    honoursLabel: String,
    userName: String
): String {
    val name = userName.trim().takeIf { it.isNotEmpty() }
    val prefix = name?.let { context.getString(R.string.widget_name_prefix, it) }.orEmpty()
    val seed = System.currentTimeMillis() / (1000L * 60L * 30L)
    val pick = { options: List<String> -> options[Random(seed).nextInt(options.size)] }
    val res = context.resources

    return when {
        cgpa == null -> prefix + pick(
            listOf(
                res.getString(R.string.widget_cheer_no_cgpa_1),
                res.getString(R.string.widget_cheer_no_cgpa_2),
                res.getString(R.string.widget_cheer_no_cgpa_3)
            )
        )
        cgpa >= target -> prefix + pick(
            listOf(
                res.getString(R.string.widget_cheer_met_1, "%.2f".format(target), honoursLabel),
                res.getString(R.string.widget_cheer_met_2, honoursLabel),
                res.getString(R.string.widget_cheer_met_3)
            )
        )
        abs(target - cgpa) <= 0.05 -> prefix + pick(
            listOf(
                res.getString(R.string.widget_cheer_close_1, "%.2f".format(target)),
                res.getString(
                    R.string.widget_cheer_close_2,
                    "%.2f".format(target - cgpa),
                    honoursLabel
                ),
                res.getString(R.string.widget_cheer_close_3)
            )
        )
        target - cgpa <= 0.2 -> prefix + pick(
            listOf(
                res.getString(
                    R.string.widget_cheer_near_1,
                    "%.2f".format(target - cgpa),
                    honoursLabel
                ),
                res.getString(R.string.widget_cheer_near_2, "%.2f".format(target)),
                res.getString(R.string.widget_cheer_near_3)
            )
        )
        else -> prefix + pick(
            listOf(
                res.getString(R.string.widget_cheer_far_1, honoursLabel),
                res.getString(R.string.widget_cheer_far_2, "%.2f".format(target - cgpa)),
                res.getString(R.string.widget_cheer_far_3, "%.2f".format(target))
            )
        )
    }
}

class CgpaCheerleaderWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CgpaCheerleaderWidget()
}
