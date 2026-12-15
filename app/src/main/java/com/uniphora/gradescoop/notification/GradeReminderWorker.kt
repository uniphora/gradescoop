package com.uniphora.gradescoop.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.uniphora.gradescoop.GradeScoopApp

class GradeReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        const val KEY_ASSESSMENT_ID = "assessment_id"
        const val KEY_COURSE_ID = "course_id"
        const val KEY_COURSE_CODE = "course_code"
        const val KEY_ASSESSMENT_NAME = "assessment_name"
    }

    override suspend fun doWork(): Result {
        val assessmentId = inputData.getLong(KEY_ASSESSMENT_ID, -1L)
        val courseId = inputData.getLong(KEY_COURSE_ID, -1L)
        val courseCode = inputData.getString(KEY_COURSE_CODE).orEmpty()
        val assessmentName = inputData.getString(KEY_ASSESSMENT_NAME).orEmpty()
        if (assessmentId < 0 || courseId < 0) return Result.failure()

        val app = applicationContext as GradeScoopApp
        app.container.reminderScheduler.showGradeReminder(
            courseId = courseId,
            assessmentId = assessmentId,
            courseCode = courseCode,
            assessmentName = assessmentName
        )
        return Result.success()
    }
}
