package com.uniphora.gradescoop.ui.course

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.uniphora.gradescoop.R
import com.uniphora.gradescoop.domain.model.Course
import com.uniphora.gradescoop.domain.model.CourseGradeSnapshot
import com.uniphora.gradescoop.domain.model.SpecialGrades

/** Localized Gray tip under course progress. */
@Composable
fun whatINeedMessageComposable(course: Course, snap: CourseGradeSnapshot): String {
    val target = SpecialGrades.displayLabel(course.targetLetterGrade)
        .ifBlank { course.targetLetterGrade }
    val final = course.finalOverrideLetterGrade
    return when {
        final != null -> {
            val label = SpecialGrades.displayLabel(final).ifBlank { final }
            stringResource(R.string.need_msg_complete, label)
        }
        // No logged scores yet — never show "impossible" for a blank course.
        snap.currentAveragePercent == null && snap.pointsBankedPercent == null ->
            stringResource(R.string.need_msg_no_grades)
        snap.targetLockedIn ->
            stringResource(R.string.need_msg_locked, target)
        snap.targetImpossible ->
            stringResource(R.string.need_msg_impossible, target)
        snap.whatINeedPercent != null ->
            stringResource(
                R.string.need_msg_score_remaining,
                "%.1f".format(snap.whatINeedPercent),
                target
            )
        else -> {
            val letter = snap.projectedLetter ?: "—"
            val avg = "%.1f".format(snap.currentAveragePercent ?: 0.0)
            stringResource(R.string.need_msg_projected, letter, avg)
        }
    }
}
