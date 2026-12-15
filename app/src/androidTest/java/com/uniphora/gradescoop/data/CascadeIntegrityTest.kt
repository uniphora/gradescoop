package com.uniphora.gradescoop.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.uniphora.gradescoop.data.local.db.GradeScoopDatabase
import com.uniphora.gradescoop.data.local.db.entity.AssessmentEntity
import com.uniphora.gradescoop.data.local.db.entity.CourseEntity
import com.uniphora.gradescoop.data.local.db.entity.SemesterEntity
import com.uniphora.gradescoop.data.local.datastore.UserPreferencesDataStore
import com.uniphora.gradescoop.data.repository.AcademicRepository
import com.uniphora.gradescoop.domain.model.Assessment
import com.uniphora.gradescoop.domain.model.AssessmentType
import com.uniphora.gradescoop.domain.model.Course
import com.uniphora.gradescoop.domain.model.CourseCategory
import com.uniphora.gradescoop.domain.model.Semester
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CascadeIntegrityTest {

    private lateinit var db: GradeScoopDatabase
    private lateinit var repository: AcademicRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GradeScoopDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = AcademicRepository(db, UserPreferencesDataStore(context))
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun updatingCourseTargetKeepsAssessments() = runBlocking {
        val semId = repository.upsertSemester(
            Semester(name = "Y1S1", yearOfStudy = 1, academicYear = "2025-26", orderIndex = 0, isCurrent = true)
        )
        val courseId = repository.upsertCourse(
            Course(semesterId = semId, code = "CS101", title = "Intro", credits = 3.0, targetLetterGrade = "B+")
        )
        repository.upsertAssessment(
            Assessment(courseId = courseId, name = "Midterm", type = AssessmentType.EXAM, weightPercent = 40.0, earnedScore = 30.0)
        )
        repository.upsertAssessment(
            Assessment(courseId = courseId, name = "Final", type = AssessmentType.EXAM, weightPercent = 60.0)
        )

        repository.upsertCourse(
            Course(
                id = courseId,
                semesterId = semId,
                code = "CS101",
                title = "Intro",
                credits = 3.0,
                category = CourseCategory.CORE,
                targetLetterGrade = "A"
            )
        )

        assertEquals(2, db.assessmentDao().getByCourse(courseId).size)
        assertEquals("A", db.courseDao().getById(courseId)!!.targetLetterGrade)
    }

    @Test
    fun updatingSemesterFlagsKeepsCoursesAndAssessments() = runBlocking {
        val semId = repository.upsertSemester(
            Semester(name = "Y1S1", yearOfStudy = 1, academicYear = "2025-26", orderIndex = 0, isCurrent = true)
        )
        val courseId = repository.upsertCourse(
            Course(semesterId = semId, code = "CS101", title = "Intro", credits = 3.0)
        )
        repository.upsertAssessment(
            Assessment(courseId = courseId, name = "Quiz", weightPercent = 10.0, earnedScore = 9.0)
        )

        repository.upsertSemester(
            Semester(
                id = semId,
                name = "Year 1 Sem 1",
                yearOfStudy = 1,
                academicYear = "2025-26",
                orderIndex = 0,
                isCurrent = false
            )
        )

        assertEquals(1, db.courseDao().getBySemester(semId).size)
        assertEquals(1, db.assessmentDao().getByCourse(courseId).size)
    }

    @Test
    fun advanceSemesterPreservesPastAssessments() = runBlocking {
        val semId = repository.upsertSemester(
            Semester(name = "Year 1 Sem 1", yearOfStudy = 1, academicYear = "2025-26", orderIndex = 0, isCurrent = true)
        )
        val courseId = repository.upsertCourse(
            Course(semesterId = semId, code = "CS101", title = "Intro", credits = 3.0, finalOverrideLetterGrade = "A")
        )
        repository.upsertAssessment(
            Assessment(courseId = courseId, name = "Final", weightPercent = 100.0, earnedScore = 90.0)
        )

        val next = repository.advanceToNextSemester(forceSummer = false)

        assertTrue(next.id != semId)
        assertEquals(false, db.semesterDao().getById(semId)!!.isCurrent)
        assertEquals(true, db.semesterDao().getById(next.id)!!.isCurrent)
        assertEquals(1, db.courseDao().getBySemester(semId).size)
        assertEquals(1, db.assessmentDao().getByCourse(courseId).size)
        assertEquals(0, db.courseDao().getBySemester(next.id).size)
    }

    @Test
    fun updatingAssessmentScoreKeepsRowId() = runBlocking {
        val semId = db.semesterDao().insert(
            SemesterEntity(name = "S", yearOfStudy = 1, academicYear = "2025-26", orderIndex = 0, isCurrent = true)
        )
        val courseId = db.courseDao().insert(
            CourseEntity(
                semesterId = semId,
                code = "CS",
                title = "T",
                credits = 3.0,
                category = "Core",
                gradingType = "Letter",
                targetLetterGrade = "A"
            )
        )
        val assessmentId = db.assessmentDao().insert(
            AssessmentEntity(
                courseId = courseId,
                name = "Quiz",
                type = "Quiz",
                weightPercent = 20.0,
                earnedScore = null,
                maxScore = 20.0
            )
        )

        repository.upsertAssessment(
            Assessment(
                id = assessmentId,
                courseId = courseId,
                name = "Quiz",
                type = AssessmentType.QUIZ,
                weightPercent = 20.0,
                earnedScore = 18.0,
                maxScore = 20.0
            )
        )

        val rows = db.assessmentDao().getByCourse(courseId)
        assertEquals(1, rows.size)
        assertEquals(assessmentId, rows.first().id)
        assertEquals(18.0, rows.first().earnedScore!!, 0.001)
    }
}
