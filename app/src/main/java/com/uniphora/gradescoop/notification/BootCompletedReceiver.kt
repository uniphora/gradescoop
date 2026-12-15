package com.uniphora.gradescoop.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.uniphora.gradescoop.GradeScoopApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as GradeScoopApp
                val bundle = app.container.repository.academicBundleFlow.first()
                val courseMap = bundle.courses.associateBy { it.id }
                bundle.assessments
                    .filter { it.reminderEnabled && it.scheduledDateMillis != null }
                    .forEach { assessment ->
                        val course = courseMap[assessment.courseId] ?: return@forEach
                        app.container.reminderScheduler.schedule(course, assessment)
                    }
                val metrics = com.uniphora.gradescoop.domain.engine.GpaEngine.fullMetrics(
                    courses = bundle.courses,
                    assessmentsByCourse = bundle.assessmentsByCourse,
                    thresholds = bundle.thresholds,
                    semesters = bundle.semesters,
                    currentYear = bundle.profile.currentYearOfStudy,
                    alreadyEarnedCredits = 0.0
                )
                app.launcherIcons.sync(metrics.cgpa)
                app.launcherIcons.applyPendingComponents()
            } finally {
                pending.finish()
            }
        }
    }
}
