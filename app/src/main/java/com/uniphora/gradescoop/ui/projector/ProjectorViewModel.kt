package com.uniphora.gradescoop.ui.projector

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uniphora.gradescoop.data.repository.AcademicRepository
import com.uniphora.gradescoop.domain.engine.GpaEngine
import com.uniphora.gradescoop.domain.grading.CourseScaleCodec
import com.uniphora.gradescoop.domain.model.Course
import com.uniphora.gradescoop.domain.model.CourseGradeSnapshot
import com.uniphora.gradescoop.domain.model.GpaSnapshot
import com.uniphora.gradescoop.domain.model.GradingType
import com.uniphora.gradescoop.domain.model.SpecialGrades
import com.uniphora.gradescoop.domain.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProjectorCourseRow(
    val course: Course,
    val snapshot: CourseGradeSnapshot,
    val selectedLetter: String?,
    val baselineLetter: String?,
    /** Letters available for this course from its grade chart / pass-fail settings. */
    val letterOptions: List<String>
)

data class ProjectorUiState(
    val profile: UserProfile = UserProfile(),
    val rows: List<ProjectorCourseRow> = emptyList(),
    val letters: Map<Long, String> = emptyMap(),
    val projected: GpaSnapshot = GpaSnapshot(null, null, null, null, 0.0, 0.0, 0.0),
    val real: GpaSnapshot = GpaSnapshot(null, null, null, null, 0.0, 0.0, 0.0),
    val deltaCgpa: Double? = null,
    val requiredRemainingSgpa: Double? = null,
    val remainingCredits: Double = 0.0,
    val expectedSgpa: Float = 3.7f,
    val maxSgpa: Float = 4.3f,
    val activePicks: Int = 0
)

class ProjectorViewModel(
    private val repository: AcademicRepository
) : ViewModel() {

    private val hypoLetters = MutableStateFlow<Map<Long, String>>(emptyMap())
    private val expectedSgpa = MutableStateFlow<Float?>(null)

    val uiState: StateFlow<ProjectorUiState> = combine(
        repository.academicBundleFlow,
        hypoLetters,
        expectedSgpa
    ) { bundle, letters, expectedOverride ->
        val real = GpaEngine.fullMetrics(
            courses = bundle.courses,
            assessmentsByCourse = bundle.assessmentsByCourse,
            thresholds = bundle.thresholds,
            semesters = bundle.semesters,
            currentYear = bundle.profile.currentYearOfStudy,
            alreadyEarnedCredits = 0.0
        )
        val projected = GpaEngine.fullMetrics(
            courses = bundle.courses,
            assessmentsByCourse = bundle.assessmentsByCourse,
            thresholds = bundle.thresholds,
            semesters = bundle.semesters,
            currentYear = bundle.profile.currentYearOfStudy,
            alreadyEarnedCredits = 0.0,
            hypotheticalLetters = letters
        )

        val takenCredits = bundle.profile.alreadyEarnedCredits + bundle.courses.sumOf { it.credits }
        val remaining = (bundle.profile.totalDegreeCredits - takenCredits).coerceAtLeast(0.0)
        val required = GpaEngine.reversePlanner(
            currentCgpa = real.cgpa,
            gpaCreditsSoFar = real.gpaCredits,
            targetCgpa = bundle.profile.targetGraduationCgpa,
            remainingCredits = remaining
        )
        val maxSgpa = CourseScaleCodec.maxGradePoints(bundle.thresholds).toFloat().coerceAtLeast(4f)
        val expected = (expectedOverride ?: required?.toFloat()?.coerceIn(0f, maxSgpa) ?: 3.7f)
            .coerceIn(0f, maxSgpa)

        val blended = if (remaining > 0 && projected.gpaCredits + remaining > 0) {
            val q = projected.qualityPoints + expected * remaining
            val c = projected.gpaCredits + remaining
            projected.copy(cgpa = q / c, earnedCredits = projected.earnedCredits + remaining)
        } else projected

        val currentId = bundle.semesters.firstOrNull { it.isCurrent }?.id
        val inProgress = bundle.courses
            .filter { it.finalOverrideLetterGrade == null }
            .sortedWith(
                compareByDescending<Course> { it.semesterId == currentId }
                    .thenBy { it.code }
            )

        val rows = inProgress.map { course ->
            val snap = GpaEngine.courseSnapshot(
                course,
                bundle.assessmentsByCourse[course.id].orEmpty(),
                bundle.thresholds
            )
            val scale = CourseScaleCodec.resolve(course, bundle.thresholds)
            val letterOptions = when (course.gradingType) {
                GradingType.PASS_FAIL -> SpecialGrades.passFailOutcomes
                GradingType.LETTER -> scale
                    .sortedByDescending { it.minPercent }
                    .map { it.letter } + listOf(
                    SpecialGrades.PASS,
                    SpecialGrades.IN_PROGRESS,
                    SpecialGrades.EXEMPT
                )
            }
            ProjectorCourseRow(
                course = course,
                snapshot = snap,
                selectedLetter = letters[course.id],
                baselineLetter = snap.projectedLetter,
                letterOptions = letterOptions.distinct()
            )
        }

        val delta = when {
            blended.cgpa == null || real.cgpa == null -> null
            else -> blended.cgpa - real.cgpa
        }

        ProjectorUiState(
            profile = bundle.profile,
            rows = rows,
            letters = letters,
            projected = blended,
            real = real,
            deltaCgpa = delta,
            requiredRemainingSgpa = required,
            remainingCredits = remaining,
            expectedSgpa = expected,
            maxSgpa = maxSgpa,
            activePicks = letters.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProjectorUiState())

    fun setLetter(courseId: Long, letter: String) {
        hypoLetters.update { current ->
            if (current[courseId] == letter) current - courseId else current + (courseId to letter)
        }
    }

    fun clearAll() {
        hypoLetters.value = emptyMap()
    }

    fun setExpectedSgpa(value: Float) {
        expectedSgpa.value = value
    }

    fun saveAppearance(transform: (UserProfile) -> UserProfile) {
        viewModelScope.launch {
            repository.updateProfile(transform)
        }
    }
}
