package com.uniphora.gradescoop.domain.model

enum class CourseCategory(val storageKey: String) {
    CORE("Core"),
    MAJOR_ELECTIVE("Major Elective"),
    COMMON_CORE("Common Core"),
    FREE_ELECTIVE("Free Elective");

    companion object {
        fun from(value: String): CourseCategory =
            entries.find { it.storageKey.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: CORE
    }
}

enum class GradingType(val storageKey: String) {
    LETTER("Letter"),
    PASS_FAIL("Pass/Fail");

    companion object {
        fun from(value: String): GradingType =
            entries.find { it.storageKey.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: LETTER
    }
}

enum class AssessmentType(val storageKey: String) {
    EXAM("Exam"),
    QUIZ("Quiz"),
    ASSIGNMENT("Assignment"),
    PROJECT("Project"),
    PARTICIPATION("Participation"),
    LAB("Lab");

    companion object {
        fun from(value: String): AssessmentType =
            entries.find { it.storageKey.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: ASSIGNMENT
    }
}

/** Non-GPA statuses that still may count credits. */
object SpecialGrades {
    const val DISTINCTION = "DM"
    const val PASS = "P"
    const val FAIL = "F"
    const val IN_PROGRESS = "IP"
    const val EXEMPT = "EX"
    const val AUDIT = "AU"

    /** Pass/Fail (or Distinction/Pass/Fail) outcomes shown in course editors. */
    val passFailOutcomes: List<String> = listOf(DISTINCTION, PASS, FAIL)

    fun displayLabel(letter: String?): String = when (letter?.uppercase()) {
        DISTINCTION -> "Distinction"
        PASS -> "Pass"
        FAIL -> "Fail"
        IN_PROGRESS -> "In progress"
        EXEMPT -> "Exempt"
        AUDIT -> "Audit"
        else -> letter.orEmpty()
    }

    fun isNonGpa(letter: String?): Boolean {
        if (letter.isNullOrBlank()) return false
        return letter.uppercase() in setOf(DISTINCTION, PASS, FAIL, IN_PROGRESS, EXEMPT, AUDIT)
    }

    fun earnsCredits(letter: String?): Boolean {
        if (letter.isNullOrBlank()) return false
        return letter.uppercase() in setOf(DISTINCTION, PASS, EXEMPT)
    }
}

data class UserProfile(
    val userName: String = "",
    val degreeTitle: String = "",
    val currentYearOfStudy: Int = 1,
    val currentSemesterLabel: String = "Sem 1",
    val totalDegreeCredits: Double = 240.0,
    val defaultCourseCredits: Double = 6.0,
    val alreadyEarnedCredits: Double = 0.0,
    val targetGraduationCgpa: Double = 3.60,
    val honoursLabel: String = "First Class",
    val gradingScaleId: String = "4.3",
    /** When true, advancing from Sem 2 opens Summer before the next academic year. Default off. */
    val summerSemesterEnabled: Boolean = false,
    val hasCompletedOnboarding: Boolean = false,
    /**
     * Guided first-run tour after profile onboarding.
     * 0 = done/none, 1 = add assessments, 2 = mode-menu tip, 3 = explore CTA.
     */
    val onboardingTourStep: Int = 0,
    /** Default home campus for non-abroad semesters / share cards. */
    val homeCountryCode: String = "HK",
    val homeUniversityName: String = "The University of Hong Kong",
    /**
     * Legacy Material You wallpaper colors. Ignored in UI/theme; kept for backup compat.
     * Brand Light/Dark + optional accent are used instead.
     */
    val useDynamicColor: Boolean = false,
    /** Light / Dark / Follow system. Default follows device. */
    val themeMode: String = ThemeMode.SYSTEM.storageKey,
    val accentColorHex: String = "",
    val cardColorHex: String = "",
    val dashboardHeroColorHex: String = "",
    val dashboardHeroImagePath: String = "",
    val projectorHeroColorHex: String = "",
    val projectorHeroImagePath: String = ""
) {
    fun resolvedThemeMode(): ThemeMode = ThemeMode.fromStorage(themeMode)
}

data class GradeThreshold(
    val letter: String,
    val minPercent: Double,
    val gradePoints: Double,
    val sortOrder: Int,
    val isPassing: Boolean = true,
    val countsTowardGpa: Boolean = true
)

data class Semester(
    val id: Long = 0,
    val name: String,
    val yearOfStudy: Int,
    val academicYear: String,
    val orderIndex: Int,
    val isCurrent: Boolean = false,
    val studyPeriodStartMillis: Long? = null,
    val studyPeriodEndMillis: Long? = null,
    val studiedAbroad: Boolean = false,
    val abroadCountryCode: String? = null,
    val abroadUniversityName: String? = null,
    val heroBackgroundColorHex: String? = null,
    val heroBackgroundImagePath: String? = null
)

data class Course(
    val id: Long = 0,
    val semesterId: Long,
    val code: String,
    val title: String,
    val credits: Double,
    val category: CourseCategory = CourseCategory.CORE,
    val gradingType: GradingType = GradingType.LETTER,
    val targetLetterGrade: String = "A-",
    val finalOverrideLetterGrade: String? = null,
    val isExcludedFromGpa: Boolean = false,
    /** Null = use app/global default chart for the selected grading scale. */
    val customThresholds: List<GradeThreshold>? = null,
    val heroBackgroundColorHex: String? = null,
    val heroBackgroundImagePath: String? = null
)

data class Assessment(
    val id: Long = 0,
    val courseId: Long,
    /** Null = top-level course component. Nested depth is capped at 5. */
    val parentId: Long? = null,
    val name: String,
    val type: AssessmentType = AssessmentType.ASSIGNMENT,
    /** Course weight for roots; relative-to-parent weight for nested items. */
    val weightPercent: Double,
    val earnedScore: Double? = null,
    val maxScore: Double = 100.0,
    val scheduledDateMillis: Long? = null,
    val reminderEnabled: Boolean = false,
    val reminderOffsetHours: Int = 2,
    val notes: String = "",
    val sortOrder: Int = 0
) {
    val percentScore: Double?
        get() = earnedScore?.let { if (maxScore > 0) (it / maxScore) * 100.0 else null }
}

data class CourseGradeSnapshot(
    val course: Course,
    val assessments: List<Assessment>,
    val allocatedWeight: Double,
    val gradedWeight: Double,
    val remainingWeight: Double,
    /** Weighted average across graded components only (e.g. 84%). */
    val currentAveragePercent: Double?,
    /** Absolute points banked so far on a 100-point course scale (ungraded = 0 contribution). */
    val pointsBankedPercent: Double?,
    /**
     * True course projection: assumes remaining weight continues at [currentAveragePercent].
     * Equals the final course % when everything is graded.
     */
    val projectedPercent: Double?,
    val projectedLetter: String?,
    val projectedPoints: Double?,
    val whatINeedPercent: Double?,
    val whatINeedMessage: String,
    val targetLockedIn: Boolean,
    val targetImpossible: Boolean
) {
    /** @deprecated Prefer [currentAveragePercent] or [projectedPercent]. Kept as alias for UI migration. */
    val runningPercent: Double? get() = projectedPercent
}

data class GpaSnapshot(
    val cgpa: Double?,
    val sgpa: Double?,
    val yearGpa: Double?,
    val majorGpa: Double?,
    val earnedCredits: Double,
    val gpaCredits: Double,
    val qualityPoints: Double
)

data class UpcomingAssessment(
    val assessment: Assessment,
    val course: Course,
    val semesterName: String
)
