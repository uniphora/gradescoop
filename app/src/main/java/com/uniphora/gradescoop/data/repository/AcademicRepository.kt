package com.uniphora.gradescoop.data.repository

import androidx.room.withTransaction
import com.uniphora.gradescoop.data.local.db.GradeScoopDatabase
import com.uniphora.gradescoop.data.local.datastore.UserPreferencesDataStore
import com.uniphora.gradescoop.data.mapper.toDomain
import com.uniphora.gradescoop.data.mapper.toEntity
import com.uniphora.gradescoop.domain.engine.AssessmentNesting
import com.uniphora.gradescoop.domain.grading.GradingScalePresets
import com.uniphora.gradescoop.domain.model.Assessment
import com.uniphora.gradescoop.domain.model.Course
import com.uniphora.gradescoop.domain.model.GradeThreshold
import com.uniphora.gradescoop.domain.model.Semester
import com.uniphora.gradescoop.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class AcademicRepository(
    private val db: GradeScoopDatabase,
    private val preferences: UserPreferencesDataStore
) {
    private val semesterDao = db.semesterDao()
    private val courseDao = db.courseDao()
    private val assessmentDao = db.assessmentDao()
    private val thresholdDao = db.gradeThresholdDao()

    val profileFlow: Flow<UserProfile> = preferences.profileFlow
    val semestersFlow: Flow<List<Semester>> = semesterDao.observeAll().map { list ->
        list.map { it.toDomain() }
            .sortedWith(com.uniphora.gradescoop.domain.model.SemesterChronology.comparator())
    }
    val coursesFlow: Flow<List<Course>> = courseDao.observeAll().map { list -> list.map { it.toDomain() } }
    val assessmentsFlow: Flow<List<Assessment>> = assessmentDao.observeAll().map { list -> list.map { it.toDomain() } }
    val thresholdsFlow: Flow<List<GradeThreshold>> = thresholdDao.observeAll().map { list -> list.map { it.toDomain() } }

    val academicBundleFlow = combine(
        profileFlow,
        semestersFlow,
        coursesFlow,
        assessmentsFlow,
        thresholdsFlow
    ) { profile, semesters, courses, assessments, thresholds ->
        AcademicBundle(profile, semesters, courses, assessments, thresholds)
    }

    fun observeSemester(semesterId: Long): Flow<Semester?> =
        semesterDao.observeById(semesterId).map { it?.toDomain() }

    fun observeCoursesBySemester(semesterId: Long): Flow<List<Course>> =
        courseDao.observeBySemester(semesterId).map { list -> list.map { it.toDomain() } }

    fun observeCourse(courseId: Long): Flow<Course?> =
        courseDao.observeById(courseId).map { it?.toDomain() }

    fun observeAssessments(courseId: Long): Flow<List<Assessment>> =
        assessmentDao.observeByCourse(courseId).map { list -> list.map { it.toDomain() } }

    suspend fun saveProfile(profile: UserProfile) = preferences.save(profile)

    suspend fun updateProfile(transform: (UserProfile) -> UserProfile) = preferences.update(transform)

    suspend fun setGradingScale(scaleId: String) {
        preferences.update { it.copy(gradingScaleId = scaleId) }
        db.withTransaction {
            thresholdDao.deleteAll()
            thresholdDao.insertAll(GradingScalePresets.entitiesFor(scaleId))
        }
    }

    suspend fun saveThresholds(thresholds: List<GradeThreshold>) {
        db.withTransaction {
            thresholdDao.deleteAll()
            thresholdDao.insertAll(thresholds.map { it.toEntity() })
        }
    }

    /**
     * Insert or update a semester.
     * Existing rows are UPDATEd — never REPLACE — so child courses/assessments stay intact.
     */
    suspend fun upsertSemester(semester: Semester): Long = db.withTransaction {
        if (semester.isCurrent) semesterDao.clearCurrent()
        val entity = semester.toEntity()
        if (semester.id == 0L) {
            semesterDao.insert(entity)
        } else {
            semesterDao.update(entity)
            semester.id
        }
    }

    /**
     * Marks the current semester complete and opens the next Sem / academic year,
     * updating the user profile year + semester label to match.
     *
     * @param forceSummer when true, advances Sem 2 → Summer even if summer is disabled in prefs.
     *                    when false/null, uses [UserProfile.summerSemesterEnabled] (default off).
     */
    suspend fun advanceToNextSemester(forceSummer: Boolean? = null): Semester {
        val semesters = semesterDao.getAll().map { it.toDomain() }
        val current = semesters.firstOrNull { it.isCurrent }
        val snapshot = preferences.current()
        val includeSummer = forceSummer ?: snapshot.summerSemesterEnabled
        val plan = nextFreeSemesterPlan(
            startingFrom = current,
            profileSemesterLabel = snapshot.currentSemesterLabel,
            profileYear = snapshot.currentYearOfStudy,
            existingCount = semesters.size,
            includeSummerAfterSem2 = includeSummer,
            occupied = semesters
        )
        return applySemesterPlan(plan)
    }

    /** One-shot: insert Summer after the current Sem 2 without enabling it permanently. */
    suspend fun addSummerSemester(): Semester {
        val semesters = semesterDao.getAll().map { it.toDomain() }
        val current = semesters.firstOrNull { it.isCurrent }
        val snapshot = preferences.current()
        val label = com.uniphora.gradescoop.domain.engine.GpaEngine.detectSemesterLabel(
            current,
            snapshot.currentSemesterLabel
        )
        require(label == "Sem 2") { "Summer can only be added after Sem 2" }
        var plan = com.uniphora.gradescoop.domain.engine.GpaEngine.planSummerSemester(
            current = current,
            profileYear = snapshot.currentYearOfStudy,
            existingCount = semesters.size
        )
        if (com.uniphora.gradescoop.domain.model.SemesterChronology.isSlotTaken(
                semesters,
                plan.yearOfStudy,
                plan.semesterLabel
            )
        ) {
            // Summer slot already exists — open the next free semester instead.
            plan = nextFreeSemesterPlan(
                startingFrom = current,
                profileSemesterLabel = snapshot.currentSemesterLabel,
                profileYear = snapshot.currentYearOfStudy,
                existingCount = semesters.size,
                includeSummerAfterSem2 = false,
                occupied = semesters
            )
        }
        return applySemesterPlan(plan)
    }

    private fun nextFreeSemesterPlan(
        startingFrom: Semester?,
        profileSemesterLabel: String,
        profileYear: Int,
        existingCount: Int,
        includeSummerAfterSem2: Boolean,
        occupied: List<Semester>
    ): com.uniphora.gradescoop.domain.engine.GpaEngine.NextSemesterPlan {
        var cursor = startingFrom
        var labelHint = profileSemesterLabel
        var yearHint = profileYear
        repeat(24) {
            val plan = com.uniphora.gradescoop.domain.engine.GpaEngine.planNextSemester(
                current = cursor,
                profileSemesterLabel = labelHint,
                profileYear = yearHint,
                existingCount = existingCount,
                includeSummerAfterSem2 = includeSummerAfterSem2
            )
            if (!com.uniphora.gradescoop.domain.model.SemesterChronology.isSlotTaken(
                    occupied,
                    plan.yearOfStudy,
                    plan.semesterLabel
                )
            ) {
                return plan
            }
            cursor = Semester(
                name = plan.name,
                yearOfStudy = plan.yearOfStudy,
                academicYear = plan.academicYear,
                orderIndex = plan.orderIndex,
                isCurrent = false
            )
            labelHint = plan.semesterLabel
            yearHint = plan.yearOfStudy
        }
        return com.uniphora.gradescoop.domain.engine.GpaEngine.planNextSemester(
            current = startingFrom,
            profileSemesterLabel = profileSemesterLabel,
            profileYear = profileYear,
            existingCount = existingCount,
            includeSummerAfterSem2 = includeSummerAfterSem2
        )
    }

    private suspend fun applySemesterPlan(
        plan: com.uniphora.gradescoop.domain.engine.GpaEngine.NextSemesterPlan
    ): Semester {
        // clearCurrent is an UPDATE (isCurrent=0), not a delete — past courses stay.
        val newId = db.withTransaction {
            semesterDao.clearCurrent()
            semesterDao.insert(
                Semester(
                    name = plan.name,
                    yearOfStudy = plan.yearOfStudy,
                    academicYear = plan.academicYear,
                    orderIndex = plan.orderIndex,
                    isCurrent = true
                ).toEntity()
            )
        }
        preferences.update {
            it.copy(
                currentYearOfStudy = plan.yearOfStudy,
                currentSemesterLabel = plan.semesterLabel
            )
        }
        return Semester(
            id = newId,
            name = plan.name,
            yearOfStudy = plan.yearOfStudy,
            academicYear = plan.academicYear,
            orderIndex = plan.orderIndex,
            isCurrent = true
        )
    }

    suspend fun deleteSemester(id: Long) = semesterDao.delete(id)

    /**
     * Edit year / term / academic year / study period for a semester, optionally making it current.
     */
    suspend fun updateSemesterBasics(
        semesterId: Long,
        yearOfStudy: Int,
        termLabel: String,
        academicYear: String,
        setAsCurrent: Boolean,
        studyPeriodStartMillis: Long? = null,
        studyPeriodEndMillis: Long? = null
    ) {
        val existing = semesterDao.getById(semesterId)?.toDomain() ?: return
        val year = com.uniphora.gradescoop.domain.model.YearOfStudy.normalize(yearOfStudy)
        val term = com.uniphora.gradescoop.domain.model.SemesterChronology.normalizeTermLabel(termLabel)
        val peers = semesterDao.getAll().map { it.toDomain() }
        require(
            !com.uniphora.gradescoop.domain.model.SemesterChronology.isSlotTaken(
                peers,
                year,
                term,
                excludingId = semesterId
            )
        ) { "A semester for this year and term already exists" }
        val ayRaw = academicYear.trim().ifBlank {
            existing.academicYear.ifBlank { com.uniphora.gradescoop.domain.engine.GpaEngine.guessAcademicYear() }
        }
        require(com.uniphora.gradescoop.domain.model.AcademicYear.isValid(ayRaw)) {
            "Academic year must look like 2025-26"
        }
        val updated = existing.copy(
            name = com.uniphora.gradescoop.domain.model.SemesterChronology.formatName(year, term),
            yearOfStudy = year,
            academicYear = ayRaw,
            orderIndex = com.uniphora.gradescoop.domain.model.SemesterChronology.chronIndex(year, term),
            isCurrent = setAsCurrent,
            studyPeriodStartMillis = studyPeriodStartMillis,
            studyPeriodEndMillis = studyPeriodEndMillis
        )
        upsertSemester(updated)
        if (setAsCurrent) {
            preferences.update {
                it.copy(
                    currentYearOfStudy = year,
                    currentSemesterLabel = term
                )
            }
        }
    }

    /** Preview the default next semester (+1 term; Summer only if enabled in prefs). */
    suspend fun previewNextSemesterPlan(): com.uniphora.gradescoop.domain.engine.GpaEngine.NextSemesterPlan {
        val semesters = semesterDao.getAll().map { it.toDomain() }
        val current = semesters.firstOrNull { it.isCurrent }
        val snapshot = preferences.current()
        return nextFreeSemesterPlan(
            startingFrom = current,
            profileSemesterLabel = snapshot.currentSemesterLabel,
            profileYear = snapshot.currentYearOfStudy,
            existingCount = semesters.size,
            includeSummerAfterSem2 = snapshot.summerSemesterEnabled,
            occupied = semesters
        )
    }

    /**
     * Create a new semester from dialog values and optionally set it current
     * (clears other current flags when [setAsCurrent] is true).
     */
    suspend fun createSemesterBasics(
        yearOfStudy: Int,
        termLabel: String,
        academicYear: String,
        setAsCurrent: Boolean,
        studyPeriodStartMillis: Long? = null,
        studyPeriodEndMillis: Long? = null
    ): Semester {
        val year = com.uniphora.gradescoop.domain.model.YearOfStudy.normalize(yearOfStudy)
        val term = com.uniphora.gradescoop.domain.model.SemesterChronology.normalizeTermLabel(termLabel)
        val peers = semesterDao.getAll().map { it.toDomain() }
        require(
            !com.uniphora.gradescoop.domain.model.SemesterChronology.isSlotTaken(peers, year, term)
        ) { "A semester for this year and term already exists" }
        val ay = academicYear.trim().ifBlank {
            com.uniphora.gradescoop.domain.engine.GpaEngine.guessAcademicYear()
        }
        require(com.uniphora.gradescoop.domain.model.AcademicYear.isValid(ay)) {
            "Academic year must look like 2025-26"
        }
        val draft = Semester(
            name = com.uniphora.gradescoop.domain.model.SemesterChronology.formatName(year, term),
            yearOfStudy = year,
            academicYear = ay,
            orderIndex = com.uniphora.gradescoop.domain.model.SemesterChronology.chronIndex(year, term),
            isCurrent = setAsCurrent,
            studyPeriodStartMillis = studyPeriodStartMillis,
            studyPeriodEndMillis = studyPeriodEndMillis
        )
        val newId = db.withTransaction {
            if (setAsCurrent) semesterDao.clearCurrent()
            semesterDao.insert(draft.toEntity())
        }
        if (setAsCurrent) {
            preferences.update {
                it.copy(
                    currentYearOfStudy = year,
                    currentSemesterLabel = term
                )
            }
        }
        return draft.copy(id = newId)
    }

    /**
     * Insert or update a course.
     * Existing rows are UPDATEd — never REPLACE — so child assessments stay intact.
     */
    suspend fun upsertCourse(course: Course): Long {
        val entity = course.toEntity()
        return if (course.id == 0L) {
            courseDao.insert(entity)
        } else {
            courseDao.update(entity)
            course.id
        }
    }

    suspend fun deleteCourse(id: Long) = courseDao.delete(id)

    /** Insert or update an assessment without delete+reinsert. */
    suspend fun upsertAssessment(assessment: Assessment): Long {
        val entity = assessment.toEntity()
        return if (assessment.id == 0L) {
            assessmentDao.insert(entity)
        } else {
            assessmentDao.update(entity)
            assessment.id
        }
    }

    suspend fun deleteAssessment(id: Long) {
        val target = assessmentDao.getById(id) ?: return
        val siblings = assessmentDao.getByCourse(target.courseId).map { it.toDomain() }
        val doomed = AssessmentNesting.descendantIds(id, siblings) + id
        doomed.forEach { assessmentDao.delete(it) }
    }

    suspend fun clearAssessmentScores(courseId: Long) {
        assessmentDao.getByCourse(courseId).forEach { entity ->
            assessmentDao.update(entity.copy(earnedScore = null))
        }
    }

    suspend fun clearAssessments(courseId: Long) = assessmentDao.deleteByCourse(courseId)

    suspend fun getAssessment(id: Long): Assessment? = assessmentDao.getById(id)?.toDomain()

    suspend fun getCourse(id: Long): Course? = courseDao.getById(id)?.toDomain()

    suspend fun getCurrentSemester(): Semester? = semesterDao.getCurrent()?.toDomain()

    suspend fun getUpcomingAssessments(now: Long = System.currentTimeMillis()): List<Assessment> =
        assessmentDao.getUpcoming(now).map { it.toDomain() }

    suspend fun clearAllAcademicData() {
        db.withTransaction {
            assessmentDao.deleteAll()
            courseDao.deleteAll()
            semesterDao.deleteAll()
        }
    }

    suspend fun resetApp() {
        clearAllAcademicData()
        preferences.clear()
        db.withTransaction {
            thresholdDao.deleteAll()
            thresholdDao.insertAll(GradingScalePresets.scale43())
        }
    }

    suspend fun replaceAll(
        semesters: List<Semester>,
        courses: List<Course>,
        assessments: List<Assessment>,
        thresholds: List<GradeThreshold>,
        profile: UserProfile
    ) {
        db.withTransaction {
            assessmentDao.deleteAll()
            courseDao.deleteAll()
            semesterDao.deleteAll()
            thresholdDao.deleteAll()
            val semesterIdMap = mutableMapOf<Long, Long>()
            semesters.sortedBy { it.orderIndex }.forEach { s ->
                val oldId = s.id
                val newId = semesterDao.insert(s.copy(id = 0).toEntity())
                semesterIdMap[oldId] = newId
            }
            val courseIdMap = mutableMapOf<Long, Long>()
            courses.forEach { c ->
                val mappedSemester = semesterIdMap[c.semesterId] ?: error("Missing semester mapping for course ${c.code}")
                val oldId = c.id
                val newId = courseDao.insert(c.copy(id = 0, semesterId = mappedSemester).toEntity())
                courseIdMap[oldId] = newId
            }
            assessments.forEach { a ->
                val mappedCourse = courseIdMap[a.courseId] ?: error("Missing course mapping for assessment ${a.name}")
                assessmentDao.insert(a.copy(id = 0, courseId = mappedCourse).toEntity())
            }
            thresholdDao.insertAll(thresholds.map { it.toEntity(0) })
        }
        preferences.save(profile)
    }
}

data class AcademicBundle(
    val profile: UserProfile,
    val semesters: List<Semester>,
    val courses: List<Course>,
    val assessments: List<Assessment>,
    val thresholds: List<GradeThreshold>
) {
    val assessmentsByCourse: Map<Long, List<Assessment>>
        get() = assessments.groupBy { it.courseId }
}
