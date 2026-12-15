package com.uniphora.gradescoop.domain.engine

import com.uniphora.gradescoop.domain.grading.GradingScalePresets
import com.uniphora.gradescoop.domain.model.Assessment
import com.uniphora.gradescoop.domain.model.AssessmentType
import com.uniphora.gradescoop.domain.model.Course
import com.uniphora.gradescoop.domain.model.CourseCategory
import com.uniphora.gradescoop.domain.model.GradingType
import com.uniphora.gradescoop.domain.model.Semester
import com.uniphora.gradescoop.domain.model.SpecialGrades
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GpaEngineTest {

    private val thresholds = GradingScalePresets.toDomain(GradingScalePresets.scale43())

    @Test
    fun letterForPercent_mapsAMinus() {
        val letter = GpaEngine.letterForPercent(82.0, thresholds)?.letter
        assertEquals("A-", letter)
    }

    @Test
    fun passFail_doesNotSkewGpa() {
        val semesters = listOf(Semester(1, "Y1S1", 1, "2025-26", 0, true))
        val courses = listOf(
            Course(1, 1, "COMP1001", "Core", 6.0, CourseCategory.CORE, targetLetterGrade = "A", finalOverrideLetterGrade = "A"),
            Course(
                2, 1, "CCST9001", "PassFail", 6.0, CourseCategory.COMMON_CORE,
                gradingType = GradingType.PASS_FAIL,
                targetLetterGrade = "P",
                finalOverrideLetterGrade = SpecialGrades.PASS
            )
        )
        val metrics = GpaEngine.fullMetrics(
            courses = courses,
            assessmentsByCourse = emptyMap(),
            thresholds = thresholds,
            semesters = semesters,
            currentYear = 1
        )
        assertEquals(4.0, metrics.cgpa!!, 0.001)
        assertEquals(12.0, metrics.earnedCredits, 0.001)
        assertEquals(6.0, metrics.gpaCredits, 0.001)
    }

    @Test
    fun partialWeights_whatINeed_computesRemainingAverage() {
        val course = Course(1, 1, "COMP2119", "DSA", 6.0, targetLetterGrade = "A-")
        val assessments = listOf(
            Assessment(1, 1, "Quiz", AssessmentType.QUIZ, 20.0, earnedScore = 90.0),
            Assessment(2, 1, "Midterm", AssessmentType.EXAM, 30.0, earnedScore = 80.0),
            Assessment(3, 1, "Final", AssessmentType.EXAM, 50.0)
        )
        val snap = GpaEngine.courseSnapshot(course, assessments, thresholds)
        // graded contribution = 90*0.2 + 80*0.3 = 18+24 = 42; need 80 for A-
        // remaining weight 50 => need (80-42)/50*100 = 76%
        assertNotNull(snap.whatINeedPercent)
        assertEquals(76.0, snap.whatINeedPercent!!, 0.2)
        assertFalse(snap.targetLockedIn)
        assertFalse(snap.targetImpossible)
    }

    @Test
    fun whatIfIsolation_doesNotMutateRealScores() {
        val real = listOf(
            Assessment(1, 1, "Quiz", AssessmentType.QUIZ, 50.0, earnedScore = 70.0),
            Assessment(2, 1, "Final", AssessmentType.EXAM, 50.0)
        )
        val hypo = GpaEngine.applyWhatIfScores(real, mapOf(2L to 95.0))
        assertNull(real[1].earnedScore)
        assertEquals(95.0, hypo[1].earnedScore)
        assertEquals(70.0, real[0].earnedScore)
    }

    @Test
    fun reversePlanner_computesRequiredAverage() {
        val needed = GpaEngine.reversePlanner(
            currentCgpa = 3.2,
            gpaCreditsSoFar = 60.0,
            targetCgpa = 3.6,
            remainingCredits = 60.0
        )
        // total quality needed = 3.6*120 = 432; current = 3.2*60 = 192; need 240/60 = 4.0
        assertEquals(4.0, needed!!, 0.001)
    }

    @Test
    fun underAllocatedWeights_whenFullyGraded_projectedEqualsBanked() {
        val assessments = listOf(
            Assessment(1, 1, "A1", AssessmentType.ASSIGNMENT, 20.0, earnedScore = 100.0),
            Assessment(2, 1, "A2", AssessmentType.ASSIGNMENT, 20.0, earnedScore = 80.0)
        )
        val course = Course(1, 1, "X", "X", 6.0, targetLetterGrade = "A")
        val snap = GpaEngine.courseSnapshot(course, assessments, thresholds)
        // Both graded: banked = 36, no remaining → projected = 36
        assertEquals(36.0, snap.pointsBankedPercent!!, 0.01)
        assertEquals(36.0, snap.projectedPercent!!, 0.01)
        assertEquals(90.0, snap.currentAveragePercent!!, 0.01)
        assertTrue(snap.allocatedWeight < 100.0)
    }

    @Test
    fun projectedGrade_extrapolatesRemainingAtCurrentAverage_notBankedPoints() {
        val course = Course(1, 1, "COMP2119", "DSA", 6.0, targetLetterGrade = "A-")
        val assessments = listOf(
            Assessment(1, 1, "Quiz", AssessmentType.QUIZ, 20.0, earnedScore = 90.0),
            Assessment(2, 1, "Midterm", AssessmentType.EXAM, 30.0, earnedScore = 80.0),
            Assessment(3, 1, "Final", AssessmentType.EXAM, 50.0)
        )
        val snap = GpaEngine.courseSnapshot(course, assessments, thresholds)
        // Graded avg = 84%, banked = 42. Projection assumes remaining 50% also at 84% → 84%
        assertEquals(84.0, snap.currentAveragePercent!!, 0.2)
        assertEquals(42.0, snap.pointsBankedPercent!!, 0.2)
        assertEquals(84.0, snap.projectedPercent!!, 0.2)
        assertEquals("A-", snap.projectedLetter)
        // Must NOT map banked 42% → D/F as the "projected" letter
        assertFalse(snap.projectedLetter == "F" || snap.projectedLetter == "D")
    }

    @Test
    fun planNextSemester_sem1ToSem2_sameYear() {
        val current = Semester(1, "Year 1 Sem 1", 1, "2025-26", 0, true)
        val plan = GpaEngine.planNextSemester(current, "Sem 1", 1, 1)
        assertEquals(1, plan.yearOfStudy)
        assertEquals("Sem 2", plan.semesterLabel)
        assertEquals("2025-26", plan.academicYear)
    }

    @Test
    fun planNextSemester_sem2AdvancesYearBeyondChipRange() {
        val y6 = Semester(1, "Year 6 Sem 2", 6, "2030-31", 0, true)
        val plan = GpaEngine.planNextSemester(y6, "Sem 2", 6, 12, includeSummerAfterSem2 = false)
        assertEquals(7, plan.yearOfStudy)
        assertEquals("Sem 1", plan.semesterLabel)
        assertTrue(plan.name.contains("Year 7"))
    }

    @Test
    fun planNextSemester_sem2ToSummerWhenEnabled() {
        val current = Semester(1, "Year 2 Sem 2", 2, "2026-27", 3, true)
        val plan = GpaEngine.planNextSemester(
            current, "Sem 2", 2, 4, includeSummerAfterSem2 = true
        )
        assertEquals(2, plan.yearOfStudy)
        assertEquals("Summer", plan.semesterLabel)
        assertEquals("2026-27", plan.academicYear)
    }

    @Test
    fun planNextSemester_summerToNextYearSem1() {
        val current = Semester(1, "Year 2 Summer", 2, "2026-27", 4, true)
        val plan = GpaEngine.planNextSemester(current, "Summer", 2, 5)
        assertEquals(3, plan.yearOfStudy)
        assertEquals("Sem 1", plan.semesterLabel)
        assertEquals("2027-28", plan.academicYear)
    }

    @Test
    fun planSummerSemester_staysSameYear() {
        val current = Semester(1, "Year 1 Sem 2", 1, "2025-26", 1, true)
        val plan = GpaEngine.planSummerSemester(current, 1, 2)
        assertEquals("Summer", plan.semesterLabel)
        assertEquals(1, plan.yearOfStudy)
        assertEquals("2025-26", plan.academicYear)
    }
}
