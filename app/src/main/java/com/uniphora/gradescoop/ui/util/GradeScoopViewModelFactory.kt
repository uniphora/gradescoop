package com.uniphora.gradescoop.ui.util

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.uniphora.gradescoop.di.AppContainer
import com.uniphora.gradescoop.ui.course.CourseViewModel
import com.uniphora.gradescoop.ui.dashboard.DashboardViewModel
import com.uniphora.gradescoop.ui.onboarding.OnboardingViewModel
import com.uniphora.gradescoop.ui.projector.ProjectorViewModel
import com.uniphora.gradescoop.ui.semester.SemesterViewModel
import com.uniphora.gradescoop.ui.settings.SettingsViewModel

class GradeScoopViewModelFactory(
    private val container: AppContainer,
    private val courseId: Long? = null,
    private val semesterId: Long? = null
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(DashboardViewModel::class.java) ->
                DashboardViewModel(
                    container.repository,
                    container.widgetUpdater,
                    container.appContext
                ) as T
            modelClass.isAssignableFrom(OnboardingViewModel::class.java) ->
                OnboardingViewModel(container.repository) as T
            modelClass.isAssignableFrom(ProjectorViewModel::class.java) ->
                ProjectorViewModel(container.repository) as T
            modelClass.isAssignableFrom(SettingsViewModel::class.java) ->
                SettingsViewModel(
                    container.repository,
                    container.backupManager,
                    container.tesseractScanner,
                    container.widgetUpdater
                ) as T
            modelClass.isAssignableFrom(CourseViewModel::class.java) ->
                CourseViewModel(
                    courseId = requireNotNull(courseId),
                    repository = container.repository,
                    reminderScheduler = container.reminderScheduler,
                    widgetUpdater = container.widgetUpdater,
                    whatIfSessionStore = container.whatIfSessionStore
                ) as T
            modelClass.isAssignableFrom(SemesterViewModel::class.java) ->
                SemesterViewModel(
                    semesterId = requireNotNull(semesterId),
                    repository = container.repository,
                    widgetUpdater = container.widgetUpdater
                ) as T
            else -> throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
        }
    }
}
