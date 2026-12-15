package com.uniphora.gradescoop.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uniphora.gradescoop.data.repository.AcademicRepository
import com.uniphora.gradescoop.domain.model.Course
import com.uniphora.gradescoop.domain.model.CourseCategory
import com.uniphora.gradescoop.domain.model.HkCampuses
import com.uniphora.gradescoop.domain.model.Semester
import com.uniphora.gradescoop.domain.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Step order:
 * 0 Name + language → 1 University → 2 Year + semester → 3 Credits → 4 Grading → 5 Checklist
 */
data class OnboardingUiState(
    val step: Int = 0,
    val languageTag: String = "en",
    val userName: String = "",
    val degreeTitle: String = "",
    val yearOfStudy: Int = 1,
    val semesterLabel: String = "Sem 1",
    val homeCampusSelection: String = HkCampuses.universities.first(),
    val homeCampusCustom: String = "",
    val homeCountryCode: String = "HK",
    val totalCredits: String = "240",
    val defaultCredits: String = "6.0",
    val alreadyEarned: String = "0",
    val scaleId: String = "4.3",
    val targetCgpa: String = "3.60",
    val honoursLabel: String = "First Class",
    /** App-private path for dashboard / campus hero image chosen in onboarding. */
    val campusHeroImagePath: String = "",
    val checklistCourseDone: Boolean = false,
    val checklistWeightsStarted: Boolean = false,
    val createdCourseId: Long? = null,
    val busy: Boolean = false,
    val error: String? = null
) {
    val resolvedHomeUniversity: String
        get() = if (homeCampusSelection == HkCampuses.OTHER) {
            homeCampusCustom.trim().ifBlank { "Other" }
        } else {
            homeCampusSelection
        }

    val resolvedHomeCountryCode: String
        get() = if (homeCampusSelection == HkCampuses.OTHER) {
            homeCountryCode.ifBlank { "HK" }
        } else {
            "HK"
        }
}

private const val LAST_STEP = 5

class OnboardingViewModel(
    private val repository: AcademicRepository
) : ViewModel() {

    private val _ui = MutableStateFlow(OnboardingUiState())
    val ui: StateFlow<OnboardingUiState> = _ui.asStateFlow()

    fun update(transform: (OnboardingUiState) -> OnboardingUiState) {
        _ui.update(transform)
    }

    fun next() = _ui.update { it.copy(step = (it.step + 1).coerceAtMost(LAST_STEP)) }
    fun back() = _ui.update { it.copy(step = (it.step - 1).coerceAtLeast(0)) }

    fun setTargetPreset(cgpa: Double, label: String) {
        _ui.update { it.copy(targetCgpa = "%.2f".format(cgpa), honoursLabel = label) }
    }

    /** Skip remaining wizard with profile defaults + empty current semester — no tour. */
    fun skip(onDone: () -> Unit) {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, error = null) }
            persistProfile(tourStep = 0, completed = true)
            ensureCurrentSemester()
            _ui.update { it.copy(busy = false) }
            onDone()
        }
    }

    /**
     * Finish profile steps without the checklist (legacy finish from grading).
     * Prefer [createFirstCourse] from the checklist.
     */
    fun finish(onDone: () -> Unit) {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, error = null) }
            persistProfile(tourStep = 0, completed = true)
            ensureCurrentSemester()
            _ui.update { it.copy(busy = false) }
            onDone()
        }
    }

    /**
     * Checklist step 1: create the first course, check the row, stay on the checklist.
     * Does not leave onboarding — step 2 opens the course tour.
     */
    fun createFirstCourse(
        code: String,
        title: String,
        credits: Double
    ) {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, error = null) }
            // Draft profile only — keep onboarding until weights tour starts.
            persistProfile(tourStep = 0, completed = false)
            val semesterId = ensureCurrentSemester()
            val state = _ui.value
            val courseId = repository.upsertCourse(
                Course(
                    semesterId = semesterId,
                    code = code.trim().uppercase(),
                    title = title.trim().ifBlank { code.trim() },
                    credits = credits,
                    category = CourseCategory.CORE,
                    targetLetterGrade = if (state.scaleId == "4.0") "A" else "A-"
                )
            )
            _ui.update {
                it.copy(
                    busy = false,
                    checklistCourseDone = true,
                    createdCourseId = courseId
                )
            }
        }
    }

    fun openCreatedCourseForWeights(onOpenCourse: (Long) -> Unit) {
        val id = _ui.value.createdCourseId ?: return
        viewModelScope.launch {
            _ui.update { it.copy(busy = true, checklistWeightsStarted = true) }
            persistProfile(tourStep = 1, completed = true)
            _ui.update { it.copy(busy = false) }
            onOpenCourse(id)
        }
    }

    private suspend fun persistProfile(tourStep: Int, completed: Boolean) {
        val state = _ui.value
        val profile = UserProfile(
            userName = state.userName.trim(),
            degreeTitle = state.degreeTitle.trim(),
            currentYearOfStudy = state.yearOfStudy,
            currentSemesterLabel = state.semesterLabel,
            totalDegreeCredits = state.totalCredits.toDoubleOrNull() ?: 240.0,
            defaultCourseCredits = state.defaultCredits.toDoubleOrNull() ?: 6.0,
            alreadyEarnedCredits = state.alreadyEarned.toDoubleOrNull() ?: 0.0,
            targetGraduationCgpa = state.targetCgpa.toDoubleOrNull() ?: 3.60,
            honoursLabel = state.honoursLabel,
            gradingScaleId = state.scaleId,
            hasCompletedOnboarding = completed,
            onboardingTourStep = tourStep,
            homeCountryCode = state.resolvedHomeCountryCode,
            homeUniversityName = state.resolvedHomeUniversity,
            dashboardHeroImagePath = state.campusHeroImagePath
        )
        repository.setGradingScale(state.scaleId)
        repository.saveProfile(profile)
    }

    private suspend fun ensureCurrentSemester(): Long {
        val state = _ui.value
        repository.getCurrentSemester()?.id?.let { return it }
        val year = com.uniphora.gradescoop.domain.model.YearOfStudy.normalize(state.yearOfStudy)
        val semName = "${com.uniphora.gradescoop.domain.model.YearOfStudy.displayName(year)} ${state.semesterLabel}"
        return repository.upsertSemester(
            Semester(
                name = semName,
                yearOfStudy = year,
                academicYear = "2025-26",
                orderIndex = 0,
                isCurrent = true
            )
        )
    }
}
