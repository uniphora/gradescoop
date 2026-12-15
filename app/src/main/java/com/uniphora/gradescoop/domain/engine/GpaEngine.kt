package com.uniphora.gradescoop.domain.engine

import com.uniphora.gradescoop.domain.grading.CourseScaleCodec
import com.uniphora.gradescoop.domain.model.Assessment
import com.uniphora.gradescoop.domain.model.Course
import com.uniphora.gradescoop.domain.model.CourseCategory
import com.uniphora.gradescoop.domain.model.CourseGradeSnapshot
import com.uniphora.gradescoop.domain.model.GradeThreshold
import com.uniphora.gradescoop.domain.model.GpaSnapshot
import com.uniphora.gradescoop.domain.model.GradingType
import com.uniphora.gradescoop.domain.model.Semester
import com.uniphora.gradescoop.domain.model.SpecialGrades
import com.uniphora.gradescoop.domain.model.YearOfStudy
import kotlin.math.max
import kotlin.math.min

object GpaEngine {

    fun letterForPercent(percent: Double, thresholds: List<GradeThreshold>): GradeThreshold? {
        return thresholds
            .filter { it.countsTowardGpa || it.letter.equals("F", true) }
            .sortedByDescending { it.minPercent }
            .firstOrNull { percent >= it.minPercent }
    }

    fun pointsForLetter(letter: String?, thresholds: List<GradeThreshold>): Double? {
        if (letter.isNullOrBlank()) return null
        if (SpecialGrades.isNonGpa(letter)) return null
        return thresholds.find { it.letter.equals(letter, ignoreCase = true) }?.gradePoints
    }

    fun minPercentForLetter(letter: String, thresholds: List<GradeThreshold>): Double? {
        return thresholds.find { it.letter.equals(letter, ignoreCase = true) }?.minPercent
    }

    /**
     * Running course percentage over graded weight only (normalized).
     * Ungraded weight is excluded from the denominator.
     */
    fun runningPercent(assessments: List<Assessment>): Double? {
        val graded = assessments.filter { it.earnedScore != null }
        if (graded.isEmpty()) return null
        val weightSum = graded.sumOf { it.weightPercent }
        if (weightSum <= 0.0) return null
        val weighted = graded.sumOf { a ->
            val pct = a.percentScore ?: 0.0
            pct * a.weightPercent
        }
        return weighted / weightSum
    }

    fun allocatedWeight(assessments: List<Assessment>): Double =
        assessments.sumOf { it.weightPercent }

    fun gradedWeight(assessments: List<Assessment>): Double =
        assessments.filter { it.earnedScore != null }.sumOf { it.weightPercent }

    fun remainingWeight(assessments: List<Assessment>): Double =
        assessments.filter { it.earnedScore == null }.sumOf { it.weightPercent }

    /**
     * Minimum average % needed on remaining (ungraded) weight to hit target letter.
     * Uses absolute course contribution: graded contribution + remaining*needed >= targetMin.
     * If allocated weight != 100, calculations still use absolute weight shares / 100.
     */
    fun whatINeed(
        assessments: List<Assessment>,
        targetLetter: String,
        thresholds: List<GradeThreshold>
    ): Triple<Double?, Boolean, Boolean> {
        val targetMin = minPercentForLetter(targetLetter, thresholds) ?: return Triple(null, false, false)
        val rem = remainingWeight(assessments)
        val graded = assessments.filter { it.earnedScore != null }
        val gradedContribution = graded.sumOf { (it.percentScore ?: 0.0) * it.weightPercent / 100.0 }
        // Interpret course percent as sum(weight% * score%) / 100 when weights aim for 100
        val totalWeight = max(allocatedWeight(assessments), 100.0)
        val currentCoursePercent = gradedContribution * (100.0 / totalWeight) * (totalWeight / 100.0)
        // More precise: course % = sum(pct * weight) / totalWeight * (if we normalize) OR sum(pct*weight/100)
        val coursePctSoFar = graded.sumOf { (it.percentScore ?: 0.0) * it.weightPercent } / 100.0

        if (rem <= 0.0) {
            // No graded work yet (e.g. empty course / zero weights) — not "impossible".
            if (graded.isEmpty()) return Triple(null, false, false)
            val locked = coursePctSoFar >= targetMin
            return Triple(null, locked, !locked)
        }

        val neededContribution = targetMin - coursePctSoFar
        val neededAvg = (neededContribution / rem) * 100.0
        val lockedIn = neededAvg <= 0.0
        val impossible = neededAvg > 100.0
        return Triple(neededAvg.coerceIn(0.0, 999.0), lockedIn, impossible)
    }

    /**
     * Absolute points earned so far on a 100-point course scale.
     * Ungraded components contribute 0 here (this is NOT the projected grade).
     */
    fun pointsBanked(assessments: List<Assessment>): Double? {
        val graded = assessments.filter { it.earnedScore != null }
        if (graded.isEmpty()) return null
        return graded.sumOf { (it.percentScore ?: 0.0) * it.weightPercent } / 100.0
    }

    /**
     * Project final course % by assuming remaining weight is scored at the current graded average.
     * Example: 50% of weight graded at 84% average → projected course ≈ 84% (not 42%).
     */
    fun projectedCoursePercent(assessments: List<Assessment>): Double? {
        val avg = runningPercent(assessments) ?: return null
        val rem = remainingWeight(assessments)
        val banked = pointsBanked(assessments) ?: 0.0
        return if (rem <= 0.0) banked else banked + avg * (rem / 100.0)
    }

    fun courseSnapshot(
        course: Course,
        assessments: List<Assessment>,
        thresholds: List<GradeThreshold>
    ): CourseGradeSnapshot {
        val scale = CourseScaleCodec.resolve(course, thresholds)
        // Nested criteria resolve into root components before course math.
        val flat = AssessmentNesting.flattenForCourse(assessments)
        val allocated = allocatedWeight(flat)
        val graded = gradedWeight(flat)
        val remaining = remainingWeight(flat)

        val currentAvg: Double?
        val banked: Double?
        val projected: Double?

        if (course.finalOverrideLetterGrade != null) {
            val locked = minPercentForLetter(course.finalOverrideLetterGrade, scale)
            currentAvg = locked
            banked = locked
            projected = locked
        } else {
            currentAvg = runningPercent(flat)
            banked = pointsBanked(flat)
            projected = when {
                currentAvg == null -> null
                remaining <= 0.0 -> banked ?: currentAvg
                else -> (banked ?: 0.0) + currentAvg * (remaining / 100.0)
            }
        }

        val projectedLetter = when {
            course.finalOverrideLetterGrade != null -> course.finalOverrideLetterGrade
            course.gradingType == GradingType.PASS_FAIL -> {
                projected?.let {
                    when {
                        it >= 80.0 -> SpecialGrades.DISTINCTION
                        it >= 50.0 -> SpecialGrades.PASS
                        else -> SpecialGrades.FAIL
                    }
                }
            }
            projected != null -> letterForPercent(projected, scale)?.letter
            else -> null
        }

        val projectedPoints = pointsForLetter(projectedLetter, scale)
        val (need, locked, impossible) = whatINeed(flat, course.targetLetterGrade, scale)

        // English fallback for tests / non-UI callers. UI localizes via WhatINeedCopy.
        val message = when {
            course.finalOverrideLetterGrade != null ->
                "Course complete. Final grade: ${course.finalOverrideLetterGrade}."
            locked ->
                "Target ${course.targetLetterGrade} is already secured. Nice work!"
            currentAvg == null ->
                "Log your first score to get started."
            impossible ->
                "Even 100% on remaining items won't reach ${course.targetLetterGrade}. Consider adjusting your target."
            need != null ->
                "Score ${"%.1f".format(need)}% across remaining to reach ${course.targetLetterGrade}. You can close that gap!"
            else ->
                "Projected ${projectedLetter ?: "—"} if you keep averaging ${"%.1f".format(currentAvg)}%. Stay steady!"
        }

        return CourseGradeSnapshot(
            course = course,
            assessments = assessments,
            allocatedWeight = allocated,
            gradedWeight = graded,
            remainingWeight = remaining,
            currentAveragePercent = currentAvg,
            pointsBankedPercent = banked,
            projectedPercent = projected,
            projectedLetter = projectedLetter,
            projectedPoints = projectedPoints,
            whatINeedPercent = need,
            whatINeedMessage = message,
            targetLockedIn = locked,
            targetImpossible = impossible
        )
    }

    data class NextSemesterPlan(
        val yearOfStudy: Int,
        val semesterLabel: String,
        val academicYear: String,
        val name: String,
        val orderIndex: Int
    )

    fun detectSemesterLabel(current: Semester?, profileSemesterLabel: String): String {
        val name = current?.name.orEmpty()
        return when {
            name.contains("Summer", ignoreCase = true) -> "Summer"
            name.contains("Sem 2") -> "Sem 2"
            name.contains("Sem 1") -> "Sem 1"
            profileSemesterLabel.contains("Summer", ignoreCase = true) -> "Summer"
            profileSemesterLabel.contains("2") -> "Sem 2"
            else -> "Sem 1"
        }
    }

    /**
     * Default advance path:
     * Sem 1 → Sem 2 → (optional Summer if [includeSummerAfterSem2]) → next Year Sem 1.
     * Summer is off by default; pass true to insert it after Sem 2.
     */
    fun planNextSemester(
        current: Semester?,
        profileSemesterLabel: String,
        profileYear: Int,
        existingCount: Int,
        includeSummerAfterSem2: Boolean = false
    ): NextSemesterPlan {
        val label = detectSemesterLabel(current, profileSemesterLabel)
        val year = current?.yearOfStudy ?: profileYear
        val academicYear = current?.academicYear ?: guessAcademicYear()

        val (nextYearRaw, nextLabel, nextAcademic) = when (label) {
            "Sem 1" -> Triple(year, "Sem 2", academicYear)
            "Sem 2" -> if (includeSummerAfterSem2) {
                Triple(year, "Summer", academicYear)
            } else {
                Triple(year + 1, "Sem 1", bumpAcademicYear(academicYear))
            }
            "Summer" -> Triple(year + 1, "Sem 1", bumpAcademicYear(academicYear))
            else -> Triple(year + 1, "Sem 1", bumpAcademicYear(academicYear))
        }
        val nextYear = YearOfStudy.normalize(nextYearRaw)
        return NextSemesterPlan(
            yearOfStudy = nextYear,
            semesterLabel = nextLabel,
            academicYear = nextAcademic,
            name = com.uniphora.gradescoop.domain.model.SemesterChronology.formatName(nextYear, nextLabel),
            orderIndex = com.uniphora.gradescoop.domain.model.SemesterChronology.chronIndex(
                nextYear,
                nextLabel
            ).coerceAtLeast(existingCount)
        )
    }

    /** Explicit Summer insert after Sem 2 (same year / academic year). */
    fun planSummerSemester(
        current: Semester?,
        profileYear: Int,
        existingCount: Int
    ): NextSemesterPlan {
        val year = YearOfStudy.normalize(current?.yearOfStudy ?: profileYear)
        val academicYear = current?.academicYear ?: guessAcademicYear()
        return NextSemesterPlan(
            yearOfStudy = year,
            semesterLabel = "Summer",
            academicYear = academicYear,
            name = com.uniphora.gradescoop.domain.model.SemesterChronology.formatName(year, "Summer"),
            orderIndex = com.uniphora.gradescoop.domain.model.SemesterChronology.chronIndex(
                year,
                "Summer"
            ).coerceAtLeast(existingCount)
        )
    }

    fun guessAcademicYear(): String {
        val cal = java.util.Calendar.getInstance()
        val y = cal.get(java.util.Calendar.YEAR)
        val month = cal.get(java.util.Calendar.MONTH) + 1
        val start = if (month >= 8) y else y - 1
        return com.uniphora.gradescoop.domain.model.AcademicYear.format(start)
    }

    fun bumpAcademicYear(academicYear: String): String {
        val parts = academicYear.split("-")
        val start = parts.getOrNull(0)?.toIntOrNull() ?: return guessAcademicYear()
        // 2026-27 → 2027-28
        return com.uniphora.gradescoop.domain.model.AcademicYear.format(start + 1)
    }

    data class CourseContribution(
        val course: Course,
        val letter: String?,
        val points: Double?,
        val includeInGpa: Boolean,
        val earnsCredit: Boolean
    )

    fun resolveCourseContribution(
        course: Course,
        assessments: List<Assessment>,
        thresholds: List<GradeThreshold>,
        hypotheticalLetter: String? = null
    ): CourseContribution {
        val scale = CourseScaleCodec.resolve(course, thresholds)
        val letter = hypotheticalLetter
            ?: course.finalOverrideLetterGrade
            ?: courseSnapshot(course, assessments, thresholds).projectedLetter

        val excluded = course.isExcludedFromGpa ||
            SpecialGrades.isNonGpa(letter) ||
            course.gradingType == GradingType.PASS_FAIL

        val points = if (excluded) null else pointsForLetter(letter, scale)

        val earns = when {
            letter == null -> false
            SpecialGrades.earnsCredits(letter) -> true
            letter.equals(SpecialGrades.FAIL, true) -> false
            letter.equals(SpecialGrades.IN_PROGRESS, true) -> false
            letter.equals(SpecialGrades.AUDIT, true) -> false
            points != null -> true
            course.gradingType == GradingType.PASS_FAIL &&
                (letter.equals(SpecialGrades.PASS, true) || letter.equals(SpecialGrades.DISTINCTION, true)) -> true
            else -> letter != null && !letter.equals(SpecialGrades.FAIL, true)
        }

        return CourseContribution(
            course = course,
            letter = letter,
            points = points,
            includeInGpa = points != null && !course.isExcludedFromGpa,
            earnsCredit = earns || (points != null)
        )
    }

    fun computeGpa(
        courses: List<Course>,
        assessmentsByCourse: Map<Long, List<Assessment>>,
        thresholds: List<GradeThreshold>,
        hypotheticalLetters: Map<Long, String> = emptyMap(),
        categoryFilter: Set<CourseCategory>? = null,
        semesterFilter: Set<Long>? = null,
        yearFilter: Int? = null,
        semesters: List<Semester> = emptyList()
    ): GpaSnapshot {
        val semesterYearMap = semesters.associate { it.id to it.yearOfStudy }
        var quality = 0.0
        var gpaCredits = 0.0
        var earned = 0.0

        courses.forEach { course ->
            if (semesterFilter != null && course.semesterId !in semesterFilter) return@forEach
            if (categoryFilter != null && course.category !in categoryFilter) return@forEach
            if (yearFilter != null && semesterYearMap[course.semesterId] != yearFilter) return@forEach

            val contrib = resolveCourseContribution(
                course = course,
                assessments = assessmentsByCourse[course.id].orEmpty(),
                thresholds = thresholds,
                hypotheticalLetter = hypotheticalLetters[course.id]
            )
            if (contrib.earnsCredit) {
                earned += course.credits
            }
            if (contrib.includeInGpa && contrib.points != null) {
                quality += contrib.points * course.credits
                gpaCredits += course.credits
            }
        }

        val gpa = if (gpaCredits > 0) quality / gpaCredits else null
        return GpaSnapshot(
            cgpa = gpa,
            sgpa = null,
            yearGpa = null,
            majorGpa = null,
            earnedCredits = earned,
            gpaCredits = gpaCredits,
            qualityPoints = quality
        )
    }

    fun fullMetrics(
        courses: List<Course>,
        assessmentsByCourse: Map<Long, List<Assessment>>,
        thresholds: List<GradeThreshold>,
        semesters: List<Semester>,
        currentYear: Int,
        alreadyEarnedCredits: Double = 0.0,
        hypotheticalLetters: Map<Long, String> = emptyMap()
    ): GpaSnapshot {
        val cgpaBase = computeGpa(courses, assessmentsByCourse, thresholds, hypotheticalLetters, semesters = semesters)
        val currentSem = semesters.firstOrNull { it.isCurrent }
        val sgpa = currentSem?.let {
            computeGpa(
                courses, assessmentsByCourse, thresholds, hypotheticalLetters,
                semesterFilter = setOf(it.id), semesters = semesters
            ).cgpa
        }
        val yearGpa = computeGpa(
            courses, assessmentsByCourse, thresholds, hypotheticalLetters,
            yearFilter = currentYear, semesters = semesters
        ).cgpa
        val majorGpa = computeGpa(
            courses, assessmentsByCourse, thresholds, hypotheticalLetters,
            categoryFilter = setOf(CourseCategory.CORE, CourseCategory.MAJOR_ELECTIVE),
            semesters = semesters
        ).cgpa

        return cgpaBase.copy(
            sgpa = sgpa,
            yearGpa = yearGpa,
            majorGpa = majorGpa,
            earnedCredits = cgpaBase.earnedCredits + alreadyEarnedCredits
        )
    }

    /** Average SGPA required across remaining credits to hit target CGPA. */
    fun reversePlanner(
        currentCgpa: Double?,
        gpaCreditsSoFar: Double,
        targetCgpa: Double,
        remainingCredits: Double
    ): Double? {
        if (remainingCredits <= 0) return currentCgpa
        val currentQuality = (currentCgpa ?: 0.0) * gpaCreditsSoFar
        val neededTotalQuality = targetCgpa * (gpaCreditsSoFar + remainingCredits)
        val neededRemainingQuality = neededTotalQuality - currentQuality
        return neededRemainingQuality / remainingCredits
    }

    fun applyWhatIfScores(
        real: List<Assessment>,
        overrides: Map<Long, Double?>
    ): List<Assessment> = real.map { a ->
        if (overrides.containsKey(a.id)) a.copy(earnedScore = overrides[a.id]) else a
    }

    fun cheerMessage(
        cgpa: Double?,
        target: Double,
        honoursLabel: String,
        year: Int,
        userName: String
    ): String {
        val nameBit = if (userName.isBlank()) "" else "${userName}, "
        val yearLabel = YearOfStudy.label(year)
        return when {
            cgpa == null -> "${nameBit}Strong start to Year $yearLabel! Keep building momentum."
            cgpa >= target -> "${nameBit}Crushing your $honoursLabel goal!"
            target - cgpa <= 0.1 ->
                "${nameBit}Only ${"%.2f".format(target - cgpa)} away from ${"%.2f".format(target)} — you've got this!"
            else -> "${nameBit}Steady climb toward $honoursLabel — every semester counts."
        }
    }

    fun clampPercent(value: Double): Double = min(100.0, max(0.0, value))
}
