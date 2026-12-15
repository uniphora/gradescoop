package com.uniphora.gradescoop.ui.course

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uniphora.gradescoop.data.local.WhatIfSessionStore
import com.uniphora.gradescoop.data.repository.AcademicRepository
import com.uniphora.gradescoop.domain.engine.AssessmentNesting
import com.uniphora.gradescoop.domain.engine.GpaEngine
import com.uniphora.gradescoop.domain.grading.CourseScaleCodec
import com.uniphora.gradescoop.domain.model.Assessment
import com.uniphora.gradescoop.domain.model.AssessmentType
import com.uniphora.gradescoop.domain.model.Course
import com.uniphora.gradescoop.domain.model.CourseCategory
import com.uniphora.gradescoop.domain.model.CourseGradeSnapshot
import com.uniphora.gradescoop.domain.model.GradeThreshold
import com.uniphora.gradescoop.domain.model.GradingType
import com.uniphora.gradescoop.domain.model.SpecialGrades
import com.uniphora.gradescoop.notification.ReminderScheduler
import com.uniphora.gradescoop.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Menu order: Log → What-If → Edit. */
enum class CourseMode { LOG, WHAT_IF, EDIT }

data class CourseUiState(
    val course: Course? = null,
    val assessments: List<Assessment> = emptyList(),
    val globalThresholds: List<GradeThreshold> = emptyList(),
    val effectiveThresholds: List<GradeThreshold> = emptyList(),
    val snapshot: CourseGradeSnapshot? = null,
    val mode: CourseMode = CourseMode.LOG,
    val whatIfScores: Map<Long, Double?> = emptyMap(),
    /** Assessment ids whose score came from Log (pinned in What-If). */
    val whatIfPinnedIds: Set<Long> = emptySet(),
    val whatIfSnapshot: CourseGradeSnapshot? = null
)

/** Result of logging/editing a score that may need a confirm dialog. */
sealed class ScoreApplyResult {
    data object Applied : ScoreApplyResult()
    data class NeedsConfirm(val assessmentId: Long, val targetPercent: Double) : ScoreApplyResult()
}

class CourseViewModel(
    private val courseId: Long,
    private val repository: AcademicRepository,
    private val reminderScheduler: ReminderScheduler,
    private val widgetUpdater: WidgetUpdater,
    private val whatIfSessionStore: WhatIfSessionStore
) : ViewModel() {

    private val mode = MutableStateFlow(CourseMode.LOG)
    private val whatIfScores = MutableStateFlow<Map<Long, Double?>>(emptyMap())
    private val whatIfPinnedIds = MutableStateFlow<Set<Long>>(emptySet())

    val uiState: StateFlow<CourseUiState> = combine(
        repository.observeCourse(courseId),
        repository.observeAssessments(courseId),
        repository.thresholdsFlow,
        mode,
        whatIfScores
    ) { course, assessments, thresholds, currentMode, overrides ->
        val realSnap = course?.let { GpaEngine.courseSnapshot(it, assessments, thresholds) }
        val effective = course?.let { CourseScaleCodec.resolve(it, thresholds) } ?: thresholds
        val hypothetical = if (currentMode == CourseMode.WHAT_IF && course != null) {
            val adjusted = GpaEngine.applyWhatIfScores(assessments, overrides)
            GpaEngine.courseSnapshot(course, adjusted, thresholds)
        } else null
        CourseUiState(
            course = course,
            assessments = assessments,
            globalThresholds = thresholds,
            effectiveThresholds = effective,
            snapshot = realSnap,
            mode = currentMode,
            whatIfScores = overrides,
            whatIfPinnedIds = whatIfPinnedIds.value,
            whatIfSnapshot = hypothetical
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CourseUiState())

    val onboardingTourStep: StateFlow<Int> = repository.profileFlow
        .map { it.onboardingTourStep }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun setOnboardingTourStep(step: Int) {
        viewModelScope.launch {
            repository.updateProfile { it.copy(onboardingTourStep = step.coerceIn(0, 5)) }
        }
    }

    fun setMode(next: CourseMode) {
        if (mode.value == CourseMode.WHAT_IF && next != CourseMode.WHAT_IF) {
            persistWhatIfSession()
        }
        mode.value = next
        if (next == CourseMode.WHAT_IF) {
            restoreOrSeedWhatIf()
        } else {
            whatIfScores.value = emptyMap()
            whatIfPinnedIds.value = emptySet()
        }
    }

    private fun restoreOrSeedWhatIf() {
        val saved = whatIfSessionStore.load(courseId)
        if (saved != null && saved.scores.isNotEmpty()) {
            whatIfPinnedIds.value = saved.pinnedIds
            whatIfScores.value = saved.scores
        } else {
            seedWhatIf()
        }
    }

    private fun persistWhatIfSession() {
        whatIfSessionStore.save(courseId, whatIfScores.value, whatIfPinnedIds.value)
    }

    private fun seedWhatIf() {
        val state = uiState.value
        val assessments = state.assessments
        val need = state.snapshot?.whatINeedPercent
            ?: state.course?.let { course ->
                val scale = CourseScaleCodec.resolve(course, state.globalThresholds)
                val flat = AssessmentNesting.flattenForCourse(assessments)
                val min = GpaEngine.minPercentForLetter(course.targetLetterGrade, scale) ?: return@let null
                AssessmentNesting.goalNeededOnUngraded(flat, min)
            }
        val pinned = assessments
            .filter { AssessmentNesting.childrenOf(assessments, it.id).isEmpty() && it.earnedScore != null }
            .map { it.id }
            .toSet()
        whatIfPinnedIds.value = pinned
        whatIfScores.value = AssessmentNesting.seedWhatIfScores(assessments, need)
        persistWhatIfSession()
    }

    fun setWhatIfScore(assessmentId: Long, score: Double?) {
        if (assessmentId in whatIfPinnedIds.value) return
        whatIfScores.update { it + (assessmentId to score) }
        persistWhatIfSession()
    }

    /**
     * What-If edit on a parent with children: fill unset children, or request confirm if all set.
     */
    fun setWhatIfParentPercent(assessmentId: Long, targetPercent: Double, forceReplace: Boolean = false): ScoreApplyResult {
        val state = uiState.value
        val parent = state.assessments.find { it.id == assessmentId } ?: return ScoreApplyResult.Applied
        val kids = AssessmentNesting.childrenOf(state.assessments, parent.id)
        if (kids.isEmpty()) {
            if (assessmentId !in whatIfPinnedIds.value) {
                whatIfScores.update { it + (assessmentId to targetPercent / 100.0 * parent.maxScore) }
            }
            return ScoreApplyResult.Applied
        }
        val adjusted = GpaEngine.applyWhatIfScores(state.assessments, state.whatIfScores)
        val plan = AssessmentNesting.planFillChildren(parent, adjusted, targetPercent, replaceAllIfSet = forceReplace)
        if (plan.requiresConfirm && !forceReplace) {
            return ScoreApplyResult.NeedsConfirm(assessmentId, targetPercent)
        }
        whatIfScores.update { current ->
            current + plan.updates.associate { it.id to it.earnedScore }
        }
        persistWhatIfSession()
        return ScoreApplyResult.Applied
    }

    fun resetWhatIf() {
        whatIfSessionStore.clear(courseId)
        seedWhatIf()
    }

    fun applyWhatIfToReal() {
        viewModelScope.launch {
            val state = uiState.value
            val course = state.course ?: return@launch
            state.whatIfScores.forEach { (id, score) ->
                if (id in state.whatIfPinnedIds) return@forEach
                val assessment = state.assessments.find { it.id == id } ?: return@forEach
                val updated = assessment.copy(earnedScore = score)
                repository.upsertAssessment(updated)
                if (updated.reminderEnabled) reminderScheduler.schedule(course, updated)
            }
            whatIfSessionStore.clear(courseId)
            mode.value = CourseMode.LOG
            whatIfScores.value = emptyMap()
            whatIfPinnedIds.value = emptySet()
            widgetUpdater.refreshAll()
        }
    }

    fun saveAssessment(assessment: Assessment) {
        viewModelScope.launch {
            val course = uiState.value.course ?: return@launch
            val all = uiState.value.assessments
            // Nested items always inherit the parent's type.
            val resolvedType = assessment.parentId
                ?.let { pid -> all.find { it.id == pid }?.type }
                ?: assessment.type
            val toSave = assessment.copy(courseId = courseId, type = resolvedType)
            val id = repository.upsertAssessment(toSave)
            val saved = toSave.copy(id = if (assessment.id == 0L) id else assessment.id)
            // Keep every descendant type in sync with a top-level / parent change.
            if (assessment.parentId == null && assessment.id != 0L) {
                AssessmentNesting.descendantIds(saved.id, all).forEach { descId ->
                    val child = all.find { it.id == descId } ?: return@forEach
                    if (child.type != saved.type) {
                        repository.upsertAssessment(child.copy(type = saved.type))
                    }
                }
            }
            if (saved.reminderEnabled) reminderScheduler.schedule(course, saved)
            else reminderScheduler.cancel(saved.id)
            widgetUpdater.refreshAll()
        }
    }

    /**
     * Persist a logged score. When the node has children, unset children are auto-filled.
     * If every child is already set, returns [ScoreApplyResult.NeedsConfirm] unless [forceReplace].
     */
    fun logScore(assessmentId: Long, earned: Double?, forceReplace: Boolean = false): ScoreApplyResult {
        val state = uiState.value
        val assessment = state.assessments.find { it.id == assessmentId } ?: return ScoreApplyResult.Applied
        if (earned == null) {
            viewModelScope.launch {
                repository.upsertAssessment(assessment.copy(earnedScore = null))
                widgetUpdater.refreshAll()
            }
            return ScoreApplyResult.Applied
        }
        val targetPercent = if (assessment.maxScore > 0) (earned / assessment.maxScore) * 100.0 else 0.0
        val kids = AssessmentNesting.childrenOf(state.assessments, assessment.id)
        if (kids.isEmpty()) {
            viewModelScope.launch {
                val course = state.course ?: return@launch
                val updated = assessment.copy(earnedScore = earned)
                repository.upsertAssessment(updated)
                if (updated.reminderEnabled) reminderScheduler.schedule(course, updated)
                widgetUpdater.refreshAll()
            }
            return ScoreApplyResult.Applied
        }
        val plan = AssessmentNesting.planFillChildren(
            parent = assessment,
            all = state.assessments,
            targetPercent = targetPercent,
            replaceAllIfSet = forceReplace
        )
        if (plan.requiresConfirm && !forceReplace) {
            return ScoreApplyResult.NeedsConfirm(assessmentId, targetPercent)
        }
        viewModelScope.launch {
            val course = state.course ?: return@launch
            plan.updates.forEach { updated ->
                repository.upsertAssessment(updated)
                if (updated.reminderEnabled) reminderScheduler.schedule(course, updated)
            }
            widgetUpdater.refreshAll()
        }
        return ScoreApplyResult.Applied
    }

    fun deleteAssessment(id: Long) {
        viewModelScope.launch {
            val doomed = AssessmentNesting.descendantIds(id, uiState.value.assessments) + id
            doomed.forEach { reminderScheduler.cancel(it) }
            repository.deleteAssessment(id)
            widgetUpdater.refreshAll()
        }
    }

    /** Equal relative weights (sum 100%) for every direct child of [parentId]. */
    fun evenlySplitChildren(parentId: Long) {
        viewModelScope.launch {
            val updates = AssessmentNesting.evenlySplitChildren(parentId, uiState.value.assessments)
            updates.forEach { repository.upsertAssessment(it) }
            widgetUpdater.refreshAll()
        }
    }

    fun updateCourse(course: Course) {
        viewModelScope.launch {
            repository.upsertCourse(course)
            widgetUpdater.refreshAll()
        }
    }

    fun updateIdentity(code: String, title: String) {
        val course = uiState.value.course ?: return
        val nextCode = code.trim().uppercase().ifBlank { course.code }
        val nextTitle = title.trim().ifBlank { course.title }
        if (nextCode == course.code && nextTitle == course.title) return
        updateCourse(course.copy(code = nextCode, title = nextTitle))
    }

    fun setTargetLetter(letter: String) {
        val course = uiState.value.course ?: return
        updateCourse(course.copy(targetLetterGrade = letter))
    }

    fun setFinalOverride(letter: String?) {
        val course = uiState.value.course ?: return
        updateCourse(course.copy(finalOverrideLetterGrade = letter))
    }

    fun enableCustomScale() {
        val state = uiState.value
        val course = state.course ?: return
        if (course.customThresholds != null) return
        updateCourse(course.copy(customThresholds = state.effectiveThresholds.map { it.copy() }))
    }

    fun resetScaleToDefault() {
        val course = uiState.value.course ?: return
        updateCourse(course.copy(customThresholds = null))
    }

    fun updateCustomThresholds(thresholds: List<GradeThreshold>) {
        val course = uiState.value.course ?: return
        updateCourse(course.copy(customThresholds = thresholds.sortedByDescending { it.minPercent }))
    }

    fun addBlankAssessment(parentId: Long? = null) {
        val all = uiState.value.assessments
        if (parentId != null && !AssessmentNesting.canAddChild(parentId, all)) return
        val siblings = AssessmentNesting.childrenOf(all, parentId)
        val parentType = parentId?.let { id -> all.find { it.id == id }?.type }
        saveAssessment(
            Assessment(
                courseId = courseId,
                parentId = parentId,
                name = "",
                type = parentType ?: AssessmentType.ASSIGNMENT,
                weightPercent = 0.0,
                maxScore = 100.0,
                sortOrder = siblings.size
            )
        )
    }

    fun setCategory(category: CourseCategory) {
        val course = uiState.value.course ?: return
        updateCourse(course.copy(category = category))
    }

    fun setExcludedFromGpa(excluded: Boolean) {
        val course = uiState.value.course ?: return
        updateCourse(course.copy(isExcludedFromGpa = excluded))
    }

    fun setGradingType(type: GradingType) {
        val course = uiState.value.course ?: return
        when (type) {
            GradingType.PASS_FAIL -> updateCourse(
                course.copy(
                    gradingType = type,
                    targetLetterGrade = if (course.targetLetterGrade in SpecialGrades.passFailOutcomes) {
                        course.targetLetterGrade
                    } else {
                        SpecialGrades.PASS
                    },
                    finalOverrideLetterGrade = course.finalOverrideLetterGrade
                        ?.takeIf { it in SpecialGrades.passFailOutcomes }
                )
            )
            GradingType.LETTER -> updateCourse(
                course.copy(
                    gradingType = type,
                    targetLetterGrade = if (course.targetLetterGrade in SpecialGrades.passFailOutcomes) {
                        "A-"
                    } else {
                        course.targetLetterGrade
                    },
                    finalOverrideLetterGrade = course.finalOverrideLetterGrade
                        ?.takeUnless { it.equals(SpecialGrades.DISTINCTION, true) }
                )
            )
        }
    }

    fun clearScores() {
        viewModelScope.launch {
            repository.clearAssessmentScores(courseId)
            whatIfScores.value = emptyMap()
            whatIfPinnedIds.value = emptySet()
            widgetUpdater.refreshAll()
        }
    }

    fun clearAssessments() {
        viewModelScope.launch {
            uiState.value.assessments.forEach { reminderScheduler.cancel(it.id) }
            repository.clearAssessments(courseId)
            whatIfScores.value = emptyMap()
            whatIfPinnedIds.value = emptySet()
            widgetUpdater.refreshAll()
        }
    }

    fun setHeroAppearance(colorHex: String?, imagePath: String?) {
        val course = uiState.value.course ?: return
        updateCourse(
            course.copy(
                heroBackgroundColorHex = colorHex?.trim()?.ifBlank { null },
                heroBackgroundImagePath = imagePath?.trim()?.ifBlank { null }
            )
        )
    }
}
