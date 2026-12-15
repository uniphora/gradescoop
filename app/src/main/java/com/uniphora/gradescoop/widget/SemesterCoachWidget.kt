package com.uniphora.gradescoop.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.glance.appwidget.action.actionStartActivity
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
import java.util.concurrent.TimeUnit

class SemesterCoachWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as GradeScoopApp
        val bundle = app.container.repository.academicBundleFlow.first()
        val current = bundle.semesters.firstOrNull { it.isCurrent }
        val currentCourses = bundle.courses.filter { it.semesterId == current?.id }
        val metrics = GpaEngine.fullMetrics(
            courses = bundle.courses,
            assessmentsByCourse = bundle.assessmentsByCourse,
            thresholds = bundle.thresholds,
            semesters = bundle.semesters,
            currentYear = bundle.profile.currentYearOfStudy,
            alreadyEarnedCredits = 0.0
        )
        val taken = bundle.profile.alreadyEarnedCredits + bundle.courses.sumOf { it.credits }
        val remaining = (bundle.profile.totalDegreeCredits - taken).coerceAtLeast(0.0)
        val needAvg = GpaEngine.reversePlanner(
            currentCgpa = metrics.cgpa,
            gpaCreditsSoFar = metrics.gpaCredits,
            targetCgpa = bundle.profile.targetGraduationCgpa,
            remainingCredits = remaining
        )
        val sgpaText = metrics.sgpa?.let { "%.2f".format(it) } ?: "—"
        val needText = when {
            remaining <= 0.0 -> context.getString(R.string.widget_need_filled)
            needAvg == null -> context.getString(R.string.widget_need_set_target)
            needAvg > 4.3 -> context.getString(
                R.string.widget_need_stretch,
                "%.2f".format(needAvg)
            )
            needAvg <= 0.0 -> context.getString(R.string.widget_need_secured)
            else -> context.getString(
                R.string.widget_need_avg,
                "%.2f".format(needAvg),
                remaining.toInt()
            )
        }

        val now = System.currentTimeMillis()
        val upcoming = bundle.assessments
            .filter { it.scheduledDateMillis != null && it.scheduledDateMillis!! >= now }
            .minByOrNull { it.scheduledDateMillis!! }
        val upcomingCourse = upcoming?.let { a -> bundle.courses.find { it.id == a.courseId } }
        val days = upcoming?.scheduledDateMillis?.let {
            ((it - now) / TimeUnit.DAYS.toMillis(1)).toInt().coerceAtLeast(0)
        }
        val nudge = if (upcoming != null && upcomingCourse != null && days != null) {
            context.getString(
                R.string.widget_next_assessment,
                upcomingCourse.code,
                upcoming.name,
                days
            )
        } else {
            context.getString(R.string.widget_no_upcoming)
        }

        val courseLines = currentCourses.take(3).map { course ->
            val snap = GpaEngine.courseSnapshot(
                course,
                bundle.assessmentsByCourse[course.id].orEmpty(),
                bundle.thresholds
            )
            val letter = snap.projectedLetter ?: "—"
            val pct = snap.projectedPercent?.let { "%.0f%%".format(it) } ?: "—"
            Triple(course.id, course.code, "$letter · $pct")
        }

        val title = current?.name ?: context.getString(R.string.label_semester)

        provideContent {
            GradeScoopWidgetTheme {
                Scaffold(
                    backgroundColor = GlanceTheme.colors.widgetBackground,
                    titleBar = {
                        TitleBar(
                            startIcon = ImageProvider(R.drawable.ic_gray_mascot),
                            title = title,
                            iconColor = GlanceTheme.colors.primary,
                            textColor = GlanceTheme.colors.onSurface
                        )
                    },
                    content = {
                        Column(
                            modifier = GlanceModifier
                                .fillMaxSize()
                                .padding(horizontal = 4.dp)
                                .clickable(actionStartActivity<MainActivity>())
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = GlanceModifier.defaultWeight()) {
                                    Text(
                                        text = context.getString(R.string.sgpa),
                                        style = TextStyle(
                                            color = GlanceTheme.colors.onSurfaceVariant,
                                            fontSize = 11.sp
                                        )
                                    )
                                    Text(
                                        text = sgpaText,
                                        style = TextStyle(
                                            color = GlanceTheme.colors.onSurface,
                                            fontSize = 28.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                                Image(
                                    provider = ImageProvider(R.drawable.ic_gray_mascot),
                                    contentDescription = context.getString(R.string.gray_name),
                                    modifier = GlanceModifier.size(36.dp),
                                    contentScale = ContentScale.Fit,
                                    colorFilter = ColorFilter.tint(GlanceTheme.colors.primary)
                                )
                            }
                            Spacer(GlanceModifier.height(6.dp))
                            Text(
                                text = needText,
                                style = TextStyle(
                                    color = GlanceTheme.colors.primary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 2
                            )
                            Spacer(GlanceModifier.height(8.dp))
                            courseLines.forEach { (courseId, code, detail) ->
                                val intent = Intent(context, MainActivity::class.java).apply {
                                    data = Uri.parse("gradescoop://course/$courseId")
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                }
                                Row(
                                    modifier = GlanceModifier
                                        .fillMaxWidth()
                                        .clickable(actionStartActivity(intent))
                                        .padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = code,
                                        style = TextStyle(
                                            color = GlanceTheme.colors.onSurface,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        modifier = GlanceModifier.defaultWeight(),
                                        maxLines = 1
                                    )
                                    Text(
                                        text = detail,
                                        style = TextStyle(
                                            color = GlanceTheme.colors.onSurfaceVariant,
                                            fontSize = 12.sp
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                            Spacer(GlanceModifier.height(8.dp))
                            Text(
                                text = nudge,
                                style = TextStyle(
                                    color = GlanceTheme.colors.onSurfaceVariant,
                                    fontSize = 11.sp
                                ),
                                maxLines = 2
                            )
                        }
                    }
                )
            }
        }
    }
}

class SemesterCoachWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SemesterCoachWidget()
}
