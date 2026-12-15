package com.uniphora.gradescoop.domain.grading

import com.uniphora.gradescoop.domain.model.Course
import com.uniphora.gradescoop.domain.model.GradeThreshold
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object CourseScaleCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(thresholds: List<GradeThreshold>): String =
        json.encodeToString(thresholds.map { it.toJson() })

    fun decode(raw: String?): List<GradeThreshold>? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            json.decodeFromString<List<ThresholdJson>>(raw).map { it.toDomain() }
                .takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    fun resolve(course: Course, global: List<GradeThreshold>): List<GradeThreshold> =
        course.customThresholds?.takeIf { it.isNotEmpty() } ?: global

    /** App default chart for the active grading scale (4.3 or 4.0). */
    fun defaultChart(scaleId: String = "4.3"): List<GradeThreshold> =
        GradingScalePresets.toDomain(GradingScalePresets.entitiesFor(scaleId))

    @Deprecated("Use defaultChart()", ReplaceWith("defaultChart()"))
    fun hkuDefaults(): List<GradeThreshold> = defaultChart("4.3")

    fun maxGradePoints(thresholds: List<GradeThreshold>): Double =
        thresholds.maxOfOrNull { it.gradePoints } ?: 4.3
}

@Serializable
data class ThresholdJson(
    val letter: String,
    val minPercent: Double,
    val gradePoints: Double,
    val sortOrder: Int,
    val isPassing: Boolean = true,
    val countsTowardGpa: Boolean = true
)

private fun GradeThreshold.toJson() = ThresholdJson(
    letter = letter,
    minPercent = minPercent,
    gradePoints = gradePoints,
    sortOrder = sortOrder,
    isPassing = isPassing,
    countsTowardGpa = countsTowardGpa
)

private fun ThresholdJson.toDomain() = GradeThreshold(
    letter = letter,
    minPercent = minPercent,
    gradePoints = gradePoints,
    sortOrder = sortOrder,
    isPassing = isPassing,
    countsTowardGpa = countsTowardGpa
)
