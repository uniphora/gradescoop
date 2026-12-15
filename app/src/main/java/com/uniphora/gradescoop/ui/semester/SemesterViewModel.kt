package com.uniphora.gradescoop.ui.semester

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uniphora.gradescoop.data.repository.AcademicRepository
import com.uniphora.gradescoop.domain.engine.GpaEngine
import com.uniphora.gradescoop.domain.model.CountryCatalog
import com.uniphora.gradescoop.domain.model.Course
import com.uniphora.gradescoop.domain.model.CourseGradeSnapshot
import com.uniphora.gradescoop.domain.model.GpaSnapshot
import com.uniphora.gradescoop.domain.model.Semester
import com.uniphora.gradescoop.domain.model.UserProfile
import com.uniphora.gradescoop.widget.WidgetUpdater
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SemesterUiState(
    val profile: UserProfile = UserProfile(),
    val semester: Semester? = null,
    val courses: List<CourseGradeSnapshot> = emptyList(),
    val metrics: GpaSnapshot = GpaSnapshot(null, null, null, null, 0.0, 0.0, 0.0),
    val locationLine: String = "",
    /** Other semesters — used to disable duplicate year+term slots when editing. */
    val peerSemesters: List<Semester> = emptyList()
)

class SemesterViewModel(
    private val semesterId: Long,
    private val repository: AcademicRepository,
    private val widgetUpdater: WidgetUpdater
) : ViewModel() {

    val uiState: StateFlow<SemesterUiState> = combine(
        repository.observeSemester(semesterId),
        repository.observeCoursesBySemester(semesterId),
        repository.academicBundleFlow
    ) { semester, courses, bundle ->
        val snaps = courses.sortedBy { it.code }.map { course ->
            GpaEngine.courseSnapshot(
                course,
                bundle.assessmentsByCourse[course.id].orEmpty(),
                bundle.thresholds
            )
        }
        val metrics = GpaEngine.computeGpa(
            courses = courses,
            assessmentsByCourse = bundle.assessmentsByCourse,
            thresholds = bundle.thresholds,
            semesterFilter = setOf(semesterId),
            semesters = bundle.semesters
        )
        val location = when {
            semester?.studiedAbroad == true -> {
                val flag = CountryCatalog.flag(semester.abroadCountryCode)
                val uni = semester.abroadUniversityName?.takeIf { it.isNotBlank() }
                    ?: bundle.profile.homeUniversityName
                listOfNotNull(flag.takeIf { it.isNotBlank() }, uni, "Exchange").joinToString(" · ")
            }
            else -> {
                val flag = CountryCatalog.flag(bundle.profile.homeCountryCode)
                listOfNotNull(flag.takeIf { it.isNotBlank() }, bundle.profile.homeUniversityName)
                    .joinToString(" · ")
            }
        }
        SemesterUiState(
            profile = bundle.profile,
            semester = semester,
            courses = snaps,
            metrics = metrics,
            locationLine = location,
            peerSemesters = bundle.semesters.filter { it.id != semesterId }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SemesterUiState())

    fun updateSemester(transform: (Semester) -> Semester) {
        viewModelScope.launch {
            val current = uiState.value.semester ?: return@launch
            repository.upsertSemester(transform(current))
            widgetUpdater.refreshAll()
        }
    }

    fun saveSemesterBasics(
        yearOfStudy: Int,
        termLabel: String,
        academicYear: String,
        setAsCurrent: Boolean,
        studyPeriodStartMillis: Long? = null,
        studyPeriodEndMillis: Long? = null
    ) {
        viewModelScope.launch {
            runCatching {
                repository.updateSemesterBasics(
                    semesterId = semesterId,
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

    fun addCourse(code: String, title: String, credits: Double) {
        viewModelScope.launch {
            val clean = code.trim().uppercase()
            if (clean.isBlank()) return@launch
            repository.upsertCourse(
                Course(
                    semesterId = semesterId,
                    code = clean,
                    title = title.trim().ifBlank { clean },
                    credits = credits.takeIf { it > 0 } ?: uiState.value.profile.defaultCourseCredits
                )
            )
            widgetUpdater.refreshAll()
        }
    }
}
