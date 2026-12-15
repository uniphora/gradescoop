package com.uniphora.gradescoop.data.mapper

import com.uniphora.gradescoop.data.local.db.entity.AssessmentEntity
import com.uniphora.gradescoop.data.local.db.entity.CourseEntity
import com.uniphora.gradescoop.data.local.db.entity.GradeThresholdEntity
import com.uniphora.gradescoop.data.local.db.entity.SemesterEntity
import com.uniphora.gradescoop.domain.grading.CourseScaleCodec
import com.uniphora.gradescoop.domain.model.Assessment
import com.uniphora.gradescoop.domain.model.AssessmentType
import com.uniphora.gradescoop.domain.model.Course
import com.uniphora.gradescoop.domain.model.CourseCategory
import com.uniphora.gradescoop.domain.model.GradeThreshold
import com.uniphora.gradescoop.domain.model.GradingType
import com.uniphora.gradescoop.domain.model.Semester

fun SemesterEntity.toDomain() = Semester(
    id = id,
    name = name,
    yearOfStudy = yearOfStudy,
    academicYear = academicYear,
    orderIndex = orderIndex,
    isCurrent = isCurrent,
    studyPeriodStartMillis = studyPeriodStartMillis,
    studyPeriodEndMillis = studyPeriodEndMillis,
    studiedAbroad = studiedAbroad,
    abroadCountryCode = abroadCountryCode,
    abroadUniversityName = abroadUniversityName,
    heroBackgroundColorHex = heroBackgroundColorHex,
    heroBackgroundImagePath = heroBackgroundImagePath
)

fun Semester.toEntity() = SemesterEntity(
    id = id,
    name = name,
    yearOfStudy = yearOfStudy,
    academicYear = academicYear,
    orderIndex = orderIndex,
    isCurrent = isCurrent,
    studyPeriodStartMillis = studyPeriodStartMillis,
    studyPeriodEndMillis = studyPeriodEndMillis,
    studiedAbroad = studiedAbroad,
    abroadCountryCode = abroadCountryCode,
    abroadUniversityName = abroadUniversityName,
    heroBackgroundColorHex = heroBackgroundColorHex,
    heroBackgroundImagePath = heroBackgroundImagePath
)

fun CourseEntity.toDomain() = Course(
    id = id,
    semesterId = semesterId,
    code = code,
    title = title,
    credits = credits,
    category = CourseCategory.from(category),
    gradingType = GradingType.from(gradingType),
    targetLetterGrade = targetLetterGrade,
    finalOverrideLetterGrade = finalOverrideLetterGrade,
    isExcludedFromGpa = isExcludedFromGpa,
    customThresholds = CourseScaleCodec.decode(customThresholdsJson),
    heroBackgroundColorHex = heroBackgroundColorHex,
    heroBackgroundImagePath = heroBackgroundImagePath
)

fun Course.toEntity() = CourseEntity(
    id = id,
    semesterId = semesterId,
    code = code,
    title = title,
    credits = credits,
    category = category.storageKey,
    gradingType = gradingType.storageKey,
    targetLetterGrade = targetLetterGrade,
    finalOverrideLetterGrade = finalOverrideLetterGrade,
    isExcludedFromGpa = isExcludedFromGpa,
    customThresholdsJson = customThresholds?.let { CourseScaleCodec.encode(it) },
    heroBackgroundColorHex = heroBackgroundColorHex,
    heroBackgroundImagePath = heroBackgroundImagePath
)

fun AssessmentEntity.toDomain() = Assessment(
    id = id,
    courseId = courseId,
    parentId = parentId,
    name = name,
    type = AssessmentType.from(type),
    weightPercent = weightPercent,
    earnedScore = earnedScore,
    maxScore = maxScore,
    scheduledDateMillis = scheduledDateMillis,
    reminderEnabled = reminderEnabled,
    reminderOffsetHours = reminderOffsetHours,
    notes = notes,
    sortOrder = sortOrder
)

fun Assessment.toEntity() = AssessmentEntity(
    id = id,
    courseId = courseId,
    parentId = parentId,
    name = name,
    type = type.storageKey,
    weightPercent = weightPercent,
    earnedScore = earnedScore,
    maxScore = maxScore,
    scheduledDateMillis = scheduledDateMillis,
    reminderEnabled = reminderEnabled,
    reminderOffsetHours = reminderOffsetHours,
    notes = notes,
    sortOrder = sortOrder
)

fun GradeThresholdEntity.toDomain() = GradeThreshold(
    letter = letter,
    minPercent = minPercent,
    gradePoints = gradePoints,
    sortOrder = sortOrder,
    isPassing = isPassing,
    countsTowardGpa = countsTowardGpa
)

fun GradeThreshold.toEntity(id: Long = 0) = GradeThresholdEntity(
    id = id,
    letter = letter,
    minPercent = minPercent,
    gradePoints = gradePoints,
    sortOrder = sortOrder,
    isPassing = isPassing,
    countsTowardGpa = countsTowardGpa
)
