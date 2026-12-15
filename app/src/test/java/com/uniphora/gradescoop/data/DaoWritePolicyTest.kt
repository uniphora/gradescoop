package com.uniphora.gradescoop.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards against reintroducing OnConflictStrategy.REPLACE on parent tables.
 * REPLACE deletes then inserts, and FK CASCADE would wipe children.
 */
class DaoWritePolicyTest {

    @Test
    fun semesterCourseAssessmentDaosMustNotUseReplace() {
        val daoFile = locate("app/src/main/java/com/uniphora/gradescoop/data/local/db/dao/Daos.kt")
        val text = daoFile.readText()

        assertTrue("SemesterDao should insert with ABORT", text.contains("OnConflictStrategy.ABORT"))
        assertFalse(
            "Daos must not use OnConflictStrategy.REPLACE (CASCADE wipe risk)",
            text.contains("OnConflictStrategy.REPLACE)")
        )
        assertTrue(text.contains("suspend fun update(semester: SemesterEntity)"))
        assertTrue(text.contains("suspend fun update(course: CourseEntity)"))
        assertTrue(text.contains("suspend fun update(assessment: AssessmentEntity)"))
    }

    @Test
    fun repositoryUpsertsMustUpdateExistingRows() {
        val repoFile = locate("app/src/main/java/com/uniphora/gradescoop/data/repository/AcademicRepository.kt")
        val text = repoFile.readText()

        assertTrue(text.contains("semesterDao.update(entity)"))
        assertTrue(text.contains("courseDao.update(entity)"))
        assertTrue(text.contains("assessmentDao.update(entity)"))
        assertFalse(text.contains("OnConflictStrategy.REPLACE"))
        assertTrue(
            "advance must clear current via UPDATE, not delete",
            text.contains("semesterDao.clearCurrent()")
        )
    }

    private fun locate(relativeUnderAppOrRoot: String): File {
        val bare = relativeUnderAppOrRoot.removePrefix("app/")
        val candidates = listOf(
            File(relativeUnderAppOrRoot),
            File(bare),
            File("app/$bare"),
            File("../$relativeUnderAppOrRoot"),
            File("../$bare")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not locate $relativeUnderAppOrRoot from ${File(".").absolutePath}")
    }
}

