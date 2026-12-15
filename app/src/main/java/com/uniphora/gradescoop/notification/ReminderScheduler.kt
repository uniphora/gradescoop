package com.uniphora.gradescoop.notification

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.uniphora.gradescoop.MainActivity
import com.uniphora.gradescoop.R
import com.uniphora.gradescoop.domain.model.Assessment
import com.uniphora.gradescoop.domain.model.Course
import java.util.concurrent.TimeUnit

class ReminderScheduler(private val context: Context) {

    companion object {
        const val CHANNEL_ID = "grade_reminders"
        const val WORK_PREFIX = "grade_reminder_"
    }

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
            }
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    fun schedule(course: Course, assessment: Assessment) {
        cancel(assessment.id)
        if (!assessment.reminderEnabled || assessment.scheduledDateMillis == null) return

        val triggerAt = assessment.scheduledDateMillis +
            TimeUnit.HOURS.toMillis(assessment.reminderOffsetHours.toLong())
        val delay = triggerAt - System.currentTimeMillis()
        if (delay <= 0) return

        val data = workDataOf(
            GradeReminderWorker.KEY_ASSESSMENT_ID to assessment.id,
            GradeReminderWorker.KEY_COURSE_ID to course.id,
            GradeReminderWorker.KEY_COURSE_CODE to course.code,
            GradeReminderWorker.KEY_ASSESSMENT_NAME to assessment.name
        )

        val request = OneTimeWorkRequestBuilder<GradeReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(data)
            .addTag(WORK_PREFIX + assessment.id)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_PREFIX + assessment.id,
            ExistingWorkPolicy.REPLACE,
            request
        )

        // Exact alarm fallback for tighter timing when permitted
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            putExtra(GradeReminderWorker.KEY_ASSESSMENT_ID, assessment.id)
            putExtra(GradeReminderWorker.KEY_COURSE_ID, course.id)
            putExtra(GradeReminderWorker.KEY_COURSE_CODE, course.code)
            putExtra(GradeReminderWorker.KEY_ASSESSMENT_NAME, assessment.name)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            assessment.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            } else {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            }
        } catch (_: SecurityException) {
            // WorkManager remains the primary path when exact alarms are denied
        }
    }

    fun cancel(assessmentId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_PREFIX + assessmentId)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderAlarmReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context,
            assessmentId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pending)
    }

    fun showGradeReminder(
        courseId: Long,
        assessmentId: Long,
        courseCode: String,
        assessmentName: String
    ) {
        ensureChannel()
        val deepLink = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_COURSE_ID, courseId)
            putExtra(MainActivity.EXTRA_ASSESSMENT_ID, assessmentId)
            putExtra(MainActivity.EXTRA_OPEN_SCORE_DIALOG, true)
            data = android.net.Uri.parse("gradescoop://course/$courseId?assessment=$assessmentId")
        }
        val contentPending = PendingIntent.getActivity(
            context,
            (courseId * 31 + assessmentId).toInt(),
            deepLink,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = context.getString(R.string.notification_title, courseCode, assessmentName)
        val text = context.getString(R.string.notification_body)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentPending)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(assessmentId.toInt(), notification)
    }
}
