package com.uniphora.gradescoop

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.uniphora.gradescoop.di.AppContainer
import com.uniphora.gradescoop.domain.engine.GpaEngine
import com.uniphora.gradescoop.icon.LauncherIconController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class GradeScoopApp : Application() {
    lateinit var container: AppContainer
        private set

    lateinit var launcherIcons: LauncherIconController
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        launcherIcons = LauncherIconController(this)
        // Apply any scheduled icon change before activities attach.
        launcherIcons.applyPendingComponents()
        container.reminderScheduler.ensureChannel()
        appScope.launch {
            val thresholds = container.database.gradeThresholdDao().getAll()
            if (thresholds.isEmpty()) {
                container.repository.setGradingScale("4.3")
            }
            container.repository.academicBundleFlow
                .map { bundle ->
                    val metrics = GpaEngine.fullMetrics(
                        courses = bundle.courses,
                        assessmentsByCourse = bundle.assessmentsByCourse,
                        thresholds = bundle.thresholds,
                        semesters = bundle.semesters,
                        currentYear = bundle.profile.currentYearOfStudy,
                        alreadyEarnedCredits = 0.0
                    )
                    Triple(
                        bundle.profile.hasCompletedOnboarding,
                        bundle.courses.size + bundle.assessments.size,
                        metrics.cgpa
                    )
                }
                .distinctUntilChanged()
                .collect { (_, _, cgpa) ->
                    container.widgetUpdater.refreshAll()
                    launcherIcons.sync(cgpa)
                }
        }
    }

    /**
     * Per-app language. Prefer tags that match resource folders (`en`, `zh-HK`, `ko`, `ja`).
     * AppCompat recreates activities; we also nudge the foreground activity if needed.
     */
    fun setAppLocales(languageTag: String) {
        val normalized = when {
            languageTag.isBlank() -> ""
            languageTag.startsWith("zh", ignoreCase = true) -> "zh-HK"
            languageTag.startsWith("ko", ignoreCase = true) -> "ko"
            languageTag.startsWith("ja", ignoreCase = true) -> "ja"
            else -> "en"
        }
        val locales = if (normalized.isBlank()) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(normalized)
        }
        AppCompatDelegate.setApplicationLocales(locales)
    }
}
