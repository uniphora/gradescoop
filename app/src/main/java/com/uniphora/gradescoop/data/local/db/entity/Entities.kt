package com.uniphora.gradescoop.data.local.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "semesters")
data class SemesterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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

@Entity(
    tableName = "courses",
    foreignKeys = [
        ForeignKey(
            entity = SemesterEntity::class,
            parentColumns = ["id"],
            childColumns = ["semesterId"],
            // Parent row REPLACE/delete cascades here — never REPLACE existing semesters.
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("semesterId")]
)
data class CourseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val semesterId: Long,
    val code: String,
    val title: String,
    val credits: Double,
    val category: String,
    val gradingType: String,
    val targetLetterGrade: String,
    val finalOverrideLetterGrade: String? = null,
    val isExcludedFromGpa: Boolean = false,
    /** JSON array of thresholds; null means use global scale. */
    val customThresholdsJson: String? = null,
    val heroBackgroundColorHex: String? = null,
    val heroBackgroundImagePath: String? = null
)

@Entity(
    tableName = "assessments",
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            // Parent row REPLACE/delete cascades here — never REPLACE existing courses.
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("courseId")]
)
data class AssessmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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

@Entity(tableName = "grade_thresholds")
data class GradeThresholdEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val letter: String,
    val minPercent: Double,
    val gradePoints: Double,
    val sortOrder: Int,
    val isPassing: Boolean = true,
    val countsTowardGpa: Boolean = true
)
