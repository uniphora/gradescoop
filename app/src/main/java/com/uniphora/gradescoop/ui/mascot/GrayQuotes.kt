package com.uniphora.gradescoop.ui.mascot

import android.content.Context
import com.uniphora.gradescoop.R
import com.uniphora.gradescoop.domain.model.CourseGradeSnapshot
import com.uniphora.gradescoop.domain.model.GpaSnapshot
import com.uniphora.gradescoop.domain.model.UserProfile

/** Short, data-aware lines for Gray's speech bubble. */
object GrayQuotes {

    fun dashboardLines(
        context: Context,
        profile: UserProfile,
        metrics: GpaSnapshot,
        takenCredits: Double,
        remainingCredits: Double,
        currentCourseSnaps: List<CourseGradeSnapshot>,
        upcomingCount: Int
    ): List<String> {
        val res = context.resources
        val lines = mutableListOf<String>()
        lines += res.getString(R.string.gray_line_hello)

        val cgpa = metrics.cgpa
        val target = profile.targetGraduationCgpa
        val sgpa = metrics.sgpa

        if (cgpa != null) {
            lines += res.getString(R.string.gray_line_cgpa, "%.2f".format(cgpa))
            if (target > 0) {
                val gap = target - cgpa
                when {
                    gap <= 0 ->
                        lines += res.getString(R.string.gray_line_target_met, "%.2f".format(target))
                    gap <= 0.15 ->
                        lines += res.getString(R.string.gray_line_target_close, "%.2f".format(gap))
                    else ->
                        lines += res.getString(
                            R.string.gray_line_target_gap,
                            "%.2f".format(gap),
                            "%.2f".format(target)
                        )
                }
            }
        } else {
            lines += res.getString(R.string.gray_line_no_cgpa)
        }

        if (sgpa != null) {
            lines += res.getString(R.string.gray_line_sgpa, "%.2f".format(sgpa))
        }

        if (profile.totalDegreeCredits > 0) {
            val pct = (takenCredits / profile.totalDegreeCredits * 100).coerceIn(0.0, 100.0)
            lines += res.getString(R.string.gray_line_credits_pct, "%.0f".format(pct))
            if (remainingCredits > 0) {
                lines += res.getString(R.string.gray_line_credits_left, "%.0f".format(remainingCredits))
            }
        }

        val atRisk = currentCourseSnaps.filter { it.targetImpossible }
        val locked = currentCourseSnaps.filter { it.targetLockedIn }
        val needPush = currentCourseSnaps.mapNotNull { snap ->
            val need = snap.whatINeedPercent ?: return@mapNotNull null
            if (snap.targetLockedIn || snap.targetImpossible) return@mapNotNull null
            snap.course.code to need
        }.minByOrNull { it.second }

        if (locked.isNotEmpty()) {
            lines += res.getQuantityString(
                R.plurals.gray_line_on_target,
                locked.size,
                locked.size
            )
        }
        if (atRisk.isNotEmpty()) {
            lines += res.getString(R.string.gray_line_course_rethink, atRisk.first().course.code)
        }
        needPush?.let { (code, need) ->
            lines += res.getString(R.string.gray_line_course_need, code, "%.0f".format(need))
        }

        val projectedStrong = currentCourseSnaps.count {
            val p = it.projectedPoints ?: return@count false
            p >= 3.0
        }
        if (projectedStrong > 0) {
            lines += res.getQuantityString(
                R.plurals.gray_line_trending_b,
                projectedStrong,
                projectedStrong
            )
        }

        if (upcomingCount > 0) {
            lines += res.getQuantityString(
                R.plurals.gray_line_upcoming,
                upcomingCount,
                upcomingCount
            )
        }

        if (lines.size < 4) {
            lines += res.getString(R.string.gray_line_filler_1)
            lines += res.getString(R.string.gray_line_filler_2)
        }

        return lines.distinct().take(9)
    }
}
