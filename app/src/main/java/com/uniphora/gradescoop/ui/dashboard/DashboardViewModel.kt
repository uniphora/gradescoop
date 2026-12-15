package com.uniphora.gradescoop.ui.dashboard

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uniphora.gradescoop.data.repository.AcademicRepository
import com.uniphora.gradescoop.domain.engine.GpaEngine
import com.uniphora.gradescoop.domain.model.Assessment
import com.uniphora.gradescoop.domain.model.Course
import com.uniphora.gradescoop.domain.model.CourseGradeSnapshot
import com.uniphora.gradescoop.domain.model.GpaSnapshot
import com.uniphora.gradescoop.domain.model.Semester
import com.uniphora.gradescoop.domain.model.UserProfile
import com.uniphora.gradescoop.widget.WidgetUpdater
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardUiState(
    val profile: UserProfile = UserProfile(),
    val metrics: GpaSnapshot = GpaSnapshot(null, null, null, null, 0.0, 0.0, 0.0),
    val semesters: List<Semester> = emptyList(),
    val currentSemester: Semester? = null,
    /** All courses keyed by semester, with live grade snapshots. */
    val coursesBySemester: Map<Long, List<CourseGradeSnapshot>> = emptyMap(),
    val takenCredits: Double = 0.0,
    val remainingCredits: Double = 0.0,
    val upcoming: List<Pair<Course, Assessment>> = emptyList(),
    /** Short data-aware lines for Gray's bubble (not the old cheer StatusPill). */
    val grayLines: List<String> = emptyList()
)

class DashboardViewModel(
    private val repository: AcademicRepository,
    private val widgetUpdater: WidgetUpdater,
    private val appContext: Context
) : ViewModel() {

    val profile: StateFlow<UserProfile> = repository.profileFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserProfile())

    val uiState: StateFlow<DashboardUiState> = repository.academicBundleFlow
        .map { bundle ->
            val metrics = GpaEngine.fullMetrics(
                courses = bundle.courses,
                assessmentsByCourse = bundle.assessmentsByCourse,
                thresholds = bundle.thresholds,
                semesters = bundle.semesters,
                currentYear = bundle.profile.currentYearOfStudy,
                alreadyEarnedCredits = 0.0
            )
            val takenCredits = bundle.profile.alreadyEarnedCredits +
                bundle.courses.sumOf { it.credits }
            val remainingCredits =
                (bundle.profile.totalDegreeCredits - takenCredits).coerceAtLeast(0.0)

            val current = bundle.semesters.firstOrNull { it.isCurrent }
            val coursesBySemester = bundle.courses
                .groupBy { it.semesterId }
                .mapValues { (_, courses) ->
                    courses
                        .sortedBy { it.code }
                        .map { course ->
                            GpaEngine.courseSnapshot(
                                course,
                                bundle.assessmentsByCourse[course.id].orEmpty(),
                                bundle.thresholds
                            )
                        }
                }
            val now = System.currentTimeMillis()
            val upcoming = bundle.assessments
                .filter { it.scheduledDateMillis != null && it.scheduledDateMillis!! >= now }
                .sortedBy { it.scheduledDateMillis }
                .mapNotNull { a ->
                    val course = bundle.courses.find { it.id == a.courseId } ?: return@mapNotNull null
                    course to a
                }
                .take(5)
            val currentSnaps = current?.let { coursesBySemester[it.id] }.orEmpty()
            val grayLines = com.uniphora.gradescoop.ui.mascot.GrayQuotes.dashboardLines(
                context = appContext,
                profile = bundle.profile,
                metrics = metrics,
                takenCredits = takenCredits,
                remainingCredits = remainingCredits,
                currentCourseSnaps = currentSnaps,
                upcomingCount = upcoming.size
            )
            DashboardUiState(
                profile = bundle.profile,
                metrics = metrics.copy(earnedCredits = takenCredits),
                semesters = bundle.semesters,
                currentSemester = current,
                coursesBySemester = coursesBySemester,
                takenCredits = takenCredits,
                remainingCredits = remainingCredits,
                upcoming = upcoming,
                grayLines = grayLines
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState())

    fun addCourse(semesterId: Long, code: String, title: String, credits: Double) {
        val cleanCode = code.trim().uppercase()
        if (cleanCode.isBlank() || semesterId == 0L) return
        viewModelScope.launch {
            repository.upsertCourse(
                Course(
                    semesterId = semesterId,
                    code = cleanCode,
                    title = title.trim().ifBlank { cleanCode },
                    credits = credits.takeIf { it > 0 } ?: uiState.value.profile.defaultCourseCredits
                )
            )
            widgetUpdater.refreshAll()
        }
    }

    /** Default next-semester plan for the New semester dialog (+1; Summer only if pref on). */
    suspend fun previewNextSemesterPlan() = repository.previewNextSemesterPlan()

    fun createSemester(
        yearOfStudy: Int,
        termLabel: String,
        academicYear: String,
        setAsCurrent: Boolean,
        studyPeriodStartMillis: Long?,
        studyPeriodEndMillis: Long?
    ) {
        viewModelScope.launch {
            runCatching {
                repository.createSemesterBasics(
                    yearOfStudy = yearOfStudy,
                    termLabel = termLabel,
                    academicYear = academicYear,
                    setAsCurrent = setAsCurrent,
                    studyPeriodStartMillis = studyPeriodStartMillis,
                    studyPeriodEndMillis = studyPeriodEndMillis
                )
            }
            widgetUpdater.refreshAll()
        }
    }

    fun saveAppearance(profile: UserProfile) {
        viewModelScope.launch {
            repository.saveProfile(profile)
            widgetUpdater.refreshAll()
        }
    }
}
