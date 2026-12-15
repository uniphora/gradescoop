package com.uniphora.gradescoop.data.backup

import com.uniphora.gradescoop.domain.model.Assessment
import com.uniphora.gradescoop.domain.model.Course
import com.uniphora.gradescoop.domain.model.GradeThreshold
import com.uniphora.gradescoop.domain.model.Semester
import com.uniphora.gradescoop.domain.model.UserProfile
import kotlinx.serialization.Serializable

@Serializable
data class BackupPayload(
    val version: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val profile: BackupProfile,
    val thresholds: List<BackupThreshold>,
    val semesters: List<BackupSemester>,
    val courses: List<BackupCourse>,
    val assessments: List<BackupAssessment>
)

@Serializable
data class BackupProfile(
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
    val summerSemesterEnabled: Boolean = false,
    val hasCompletedOnboarding: Boolean = true,
    val homeCountryCode: String = "HK",
    val homeUniversityName: String = "The University of Hong Kong",
    val useDynamicColor: Boolean = false,
    val themeMode: String = "system",
    val accentColorHex: String = "",
    val cardColorHex: String = "",
    val dashboardHeroColorHex: String = "",
    val dashboardHeroImagePath: String = "",
    val projectorHeroColorHex: String = "",
    val projectorHeroImagePath: String = ""
)

@Serializable
data class BackupThreshold(
    val letter: String,
    val minPercent: Double,
    val gradePoints: Double,
    val sortOrder: Int,
    val isPassing: Boolean = true,
    val countsTowardGpa: Boolean = true
)

@Serializable
data class BackupSemester(
    val id: Long,
    val name: String,
    val yearOfStudy: Int,
    val academicYear: String,
    val orderIndex: Int,
    val isCurrent: Boolean,
    val studyPeriodStartMillis: Long? = null,
    val studyPeriodEndMillis: Long? = null,
    val studiedAbroad: Boolean = false,
    val abroadCountryCode: String? = null,
    val abroadUniversityName: String? = null,
    val heroBackgroundColorHex: String? = null,
    val heroBackgroundImagePath: String? = null
)

@Serializable
data class BackupCourse(
    val id: Long,
    val semesterId: Long,
    val code: String,
    val title: String,
    val credits: Double,
    val category: String,
    val gradingType: String,
    val targetLetterGrade: String,
    val finalOverrideLetterGrade: String? = null,
    val isExcludedFromGpa: Boolean = false,
    val customThresholds: List<BackupThreshold>? = null,
    val heroBackgroundColorHex: String? = null,
    val heroBackgroundImagePath: String? = null
)

@Serializable
data class BackupAssessment(
    val id: Long,
    val courseId: Long,
    val parentId: Long? = null,
    val name: String,
    val type: String,
    val weightPercent: Double,
    val earnedScore: Double? = null,
    val maxScore: Double = 100.0,
    val scheduledDateMillis: Long? = null,
    val reminderEnabled: Boolean = false,
    val reminderOffsetHours: Int = 2,
    val notes: String = "",
    val sortOrder: Int = 0
)

fun UserProfile.toBackup() = BackupProfile(
    userName = userName,
    degreeTitle = degreeTitle,
    currentYearOfStudy = currentYearOfStudy,
    currentSemesterLabel = currentSemesterLabel,
    totalDegreeCredits = totalDegreeCredits,
    defaultCourseCredits = defaultCourseCredits,
    alreadyEarnedCredits = alreadyEarnedCredits,
    targetGraduationCgpa = targetGraduationCgpa,
    honoursLabel = honoursLabel,
    gradingScaleId = gradingScaleId,
    summerSemesterEnabled = summerSemesterEnabled,
    hasCompletedOnboarding = hasCompletedOnboarding,
    homeCountryCode = homeCountryCode,
    homeUniversityName = homeUniversityName,
    useDynamicColor = false,
    themeMode = themeMode,
    accentColorHex = accentColorHex,
    cardColorHex = cardColorHex,
    dashboardHeroColorHex = dashboardHeroColorHex,
    dashboardHeroImagePath = dashboardHeroImagePath,
    projectorHeroColorHex = projectorHeroColorHex,
    projectorHeroImagePath = projectorHeroImagePath
)

fun BackupProfile.toDomain() = UserProfile(
    userName = userName,
    degreeTitle = degreeTitle,
    currentYearOfStudy = currentYearOfStudy,
    currentSemesterLabel = currentSemesterLabel,
    totalDegreeCredits = totalDegreeCredits,
    defaultCourseCredits = defaultCourseCredits,
    alreadyEarnedCredits = alreadyEarnedCredits,
    targetGraduationCgpa = targetGraduationCgpa,
    honoursLabel = honoursLabel,
    gradingScaleId = gradingScaleId,
    summerSemesterEnabled = summerSemesterEnabled,
    hasCompletedOnboarding = hasCompletedOnboarding,
    homeCountryCode = homeCountryCode,
    homeUniversityName = homeUniversityName,
    useDynamicColor = false,
    themeMode = themeMode,
    accentColorHex = accentColorHex,
    cardColorHex = cardColorHex,
    dashboardHeroColorHex = dashboardHeroColorHex,
    dashboardHeroImagePath = dashboardHeroImagePath,
    projectorHeroColorHex = projectorHeroColorHex,
    projectorHeroImagePath = projectorHeroImagePath
)

fun GradeThreshold.toBackup() = BackupThreshold(letter, minPercent, gradePoints, sortOrder, isPassing, countsTowardGpa)
fun BackupThreshold.toDomain() = GradeThreshold(letter, minPercent, gradePoints, sortOrder, isPassing, countsTowardGpa)

fun Semester.toBackup() = BackupSemester(
    id, name, yearOfStudy, academicYear, orderIndex, isCurrent,
    studyPeriodStartMillis, studyPeriodEndMillis, studiedAbroad, abroadCountryCode, abroadUniversityName,
    heroBackgroundColorHex, heroBackgroundImagePath
)

fun BackupSemester.toDomain() = Semester(
    id, name, yearOfStudy, academicYear, orderIndex, isCurrent,
    studyPeriodStartMillis, studyPeriodEndMillis, studiedAbroad, abroadCountryCode, abroadUniversityName,
    heroBackgroundColorHex, heroBackgroundImagePath
)

fun Course.toBackup() = BackupCourse(
    id, semesterId, code, title, credits, category.storageKey, gradingType.storageKey,
    targetLetterGrade, finalOverrideLetterGrade, isExcludedFromGpa,
    customThresholds = customThresholds?.map { it.toBackup() },
    heroBackgroundColorHex = heroBackgroundColorHex,
    heroBackgroundImagePath = heroBackgroundImagePath
)

fun BackupCourse.toDomain() = Course(
    id, semesterId, code, title, credits,
    com.uniphora.gradescoop.domain.model.CourseCategory.from(category),
    com.uniphora.gradescoop.domain.model.GradingType.from(gradingType),
    targetLetterGrade, finalOverrideLetterGrade, isExcludedFromGpa,
    customThresholds = customThresholds?.map { it.toDomain() },
    heroBackgroundColorHex = heroBackgroundColorHex,
    heroBackgroundImagePath = heroBackgroundImagePath
)

fun Assessment.toBackup() = BackupAssessment(
    id, courseId, parentId, name, type.storageKey, weightPercent, earnedScore, maxScore,
    scheduledDateMillis, reminderEnabled, reminderOffsetHours, notes, sortOrder
)

fun BackupAssessment.toDomain() = Assessment(
    id = id,
    courseId = courseId,
    parentId = parentId,
    name = name,
    type = com.uniphora.gradescoop.domain.model.AssessmentType.from(type),
    weightPercent = weightPercent,
    earnedScore = earnedScore,
    maxScore = maxScore,
    scheduledDateMillis = scheduledDateMillis,
    reminderEnabled = reminderEnabled,
    reminderOffsetHours = reminderOffsetHours,
    notes = notes,
    sortOrder = sortOrder
)
