package com.uniphora.gradescoop.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.uniphora.gradescoop.GradeScoopApp

class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val assessmentId = intent.getLongExtra(GradeReminderWorker.KEY_ASSESSMENT_ID, -1L)
        val courseId = intent.getLongExtra(GradeReminderWorker.KEY_COURSE_ID, -1L)
        val courseCode = intent.getStringExtra(GradeReminderWorker.KEY_COURSE_CODE).orEmpty()
        val assessmentName = intent.getStringExtra(GradeReminderWorker.KEY_ASSESSMENT_NAME).orEmpty()
        if (assessmentId < 0 || courseId < 0) return
        val app = context.applicationContext as GradeScoopApp
        app.container.reminderScheduler.showGradeReminder(
            courseId, assessmentId, courseCode, assessmentName
        )
    }
}
