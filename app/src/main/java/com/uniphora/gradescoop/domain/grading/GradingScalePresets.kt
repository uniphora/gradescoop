package com.uniphora.gradescoop.domain.grading

import com.uniphora.gradescoop.data.local.db.entity.GradeThresholdEntity
import com.uniphora.gradescoop.domain.model.GradeThreshold

object GradingScalePresets {
    fun scale43(): List<GradeThresholdEntity> = listOf(
        GradeThresholdEntity(letter = "A+", minPercent = 90.0, gradePoints = 4.3, sortOrder = 0),
        GradeThresholdEntity(letter = "A", minPercent = 85.0, gradePoints = 4.0, sortOrder = 1),
        GradeThresholdEntity(letter = "A-", minPercent = 80.0, gradePoints = 3.7, sortOrder = 2),
        GradeThresholdEntity(letter = "B+", minPercent = 75.0, gradePoints = 3.3, sortOrder = 3),
        GradeThresholdEntity(letter = "B", minPercent = 70.0, gradePoints = 3.0, sortOrder = 4),
        GradeThresholdEntity(letter = "B-", minPercent = 65.0, gradePoints = 2.7, sortOrder = 5),
        GradeThresholdEntity(letter = "C+", minPercent = 60.0, gradePoints = 2.3, sortOrder = 6),
        GradeThresholdEntity(letter = "C", minPercent = 55.0, gradePoints = 2.0, sortOrder = 7),
        GradeThresholdEntity(letter = "C-", minPercent = 50.0, gradePoints = 1.7, sortOrder = 8),
        GradeThresholdEntity(letter = "D+", minPercent = 45.0, gradePoints = 1.3, sortOrder = 9),
        GradeThresholdEntity(letter = "D", minPercent = 40.0, gradePoints = 1.0, sortOrder = 10),
        GradeThresholdEntity(letter = "F", minPercent = 0.0, gradePoints = 0.0, sortOrder = 11, isPassing = false)
    )

    fun scale40(): List<GradeThresholdEntity> = listOf(
        GradeThresholdEntity(letter = "A+", minPercent = 97.0, gradePoints = 4.0, sortOrder = 0),
        GradeThresholdEntity(letter = "A", minPercent = 93.0, gradePoints = 4.0, sortOrder = 1),
        GradeThresholdEntity(letter = "A-", minPercent = 90.0, gradePoints = 3.7, sortOrder = 2),
        GradeThresholdEntity(letter = "B+", minPercent = 87.0, gradePoints = 3.3, sortOrder = 3),
        GradeThresholdEntity(letter = "B", minPercent = 83.0, gradePoints = 3.0, sortOrder = 4),
        GradeThresholdEntity(letter = "B-", minPercent = 80.0, gradePoints = 2.7, sortOrder = 5),
        GradeThresholdEntity(letter = "C+", minPercent = 77.0, gradePoints = 2.3, sortOrder = 6),
        GradeThresholdEntity(letter = "C", minPercent = 73.0, gradePoints = 2.0, sortOrder = 7),
        GradeThresholdEntity(letter = "C-", minPercent = 70.0, gradePoints = 1.7, sortOrder = 8),
        GradeThresholdEntity(letter = "D+", minPercent = 67.0, gradePoints = 1.3, sortOrder = 9),
        GradeThresholdEntity(letter = "D", minPercent = 60.0, gradePoints = 1.0, sortOrder = 10),
        GradeThresholdEntity(letter = "F", minPercent = 0.0, gradePoints = 0.0, sortOrder = 11, isPassing = false)
    )

    fun entitiesFor(scaleId: String): List<GradeThresholdEntity> =
        if (scaleId == "4.0") scale40() else scale43()

    fun toDomain(entities: List<GradeThresholdEntity>): List<GradeThreshold> =
        entities.map {
            GradeThreshold(
                letter = it.letter,
                minPercent = it.minPercent,
                gradePoints = it.gradePoints,
                sortOrder = it.sortOrder,
                isPassing = it.isPassing,
                countsTowardGpa = it.countsTowardGpa
            )
        }
}
