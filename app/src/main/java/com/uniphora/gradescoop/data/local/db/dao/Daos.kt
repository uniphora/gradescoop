package com.uniphora.gradescoop.data.local.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.uniphora.gradescoop.data.local.db.entity.AssessmentEntity
import com.uniphora.gradescoop.data.local.db.entity.CourseEntity
import com.uniphora.gradescoop.data.local.db.entity.GradeThresholdEntity
import com.uniphora.gradescoop.data.local.db.entity.SemesterEntity
import kotlinx.coroutines.flow.Flow

/**
 * NOTE: Never use OnConflictStrategy.REPLACE on semester/course rows.
 * REPLACE deletes then inserts, and FK CASCADE would wipe child courses/assessments.
 */
@Dao
interface SemesterDao {
    @Query("SELECT * FROM semesters ORDER BY orderIndex ASC")
    fun observeAll(): Flow<List<SemesterEntity>>

    @Query("SELECT * FROM semesters ORDER BY orderIndex ASC")
    suspend fun getAll(): List<SemesterEntity>

    @Query("SELECT * FROM semesters WHERE id = :id")
    fun observeById(id: Long): Flow<SemesterEntity?>

    @Query("SELECT * FROM semesters WHERE id = :id")
    suspend fun getById(id: Long): SemesterEntity?

    @Query("SELECT * FROM semesters WHERE isCurrent = 1 LIMIT 1")
    fun observeCurrent(): Flow<SemesterEntity?>

    @Query("SELECT * FROM semesters WHERE isCurrent = 1 LIMIT 1")
    suspend fun getCurrent(): SemesterEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(semester: SemesterEntity): Long

    @Update
    suspend fun update(semester: SemesterEntity)

    @Query("UPDATE semesters SET isCurrent = 0")
    suspend fun clearCurrent()

    @Query("DELETE FROM semesters WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM semesters")
    suspend fun deleteAll()
}

@Dao
interface CourseDao {
    @Query("SELECT * FROM courses ORDER BY code ASC")
    fun observeAll(): Flow<List<CourseEntity>>

    @Query("SELECT * FROM courses")
    suspend fun getAll(): List<CourseEntity>

    @Query("SELECT * FROM courses WHERE id = :id")
    fun observeById(id: Long): Flow<CourseEntity?>

    @Query("SELECT * FROM courses WHERE id = :id")
    suspend fun getById(id: Long): CourseEntity?

    @Query("SELECT * FROM courses WHERE semesterId = :semesterId ORDER BY code ASC")
    fun observeBySemester(semesterId: Long): Flow<List<CourseEntity>>

    @Query("SELECT * FROM courses WHERE semesterId = :semesterId ORDER BY code ASC")
    suspend fun getBySemester(semesterId: Long): List<CourseEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(course: CourseEntity): Long

    @Update
    suspend fun update(course: CourseEntity)

    @Query("DELETE FROM courses WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM courses")
    suspend fun deleteAll()
}

@Dao
interface AssessmentDao {
    @Query("SELECT * FROM assessments")
    fun observeAll(): Flow<List<AssessmentEntity>>

    @Query("SELECT * FROM assessments")
    suspend fun getAll(): List<AssessmentEntity>

    @Query("SELECT * FROM assessments WHERE courseId = :courseId ORDER BY sortOrder ASC, id ASC")
    fun observeByCourse(courseId: Long): Flow<List<AssessmentEntity>>

    @Query("SELECT * FROM assessments WHERE courseId = :courseId ORDER BY sortOrder ASC, id ASC")
    suspend fun getByCourse(courseId: Long): List<AssessmentEntity>

    @Query("SELECT * FROM assessments WHERE id = :id")
    suspend fun getById(id: Long): AssessmentEntity?

    @Query(
        """
        SELECT * FROM assessments
        WHERE scheduledDateMillis IS NOT NULL
        ORDER BY scheduledDateMillis ASC
        """
    )
    fun observeScheduled(): Flow<List<AssessmentEntity>>

    @Query(
        """
        SELECT * FROM assessments
        WHERE scheduledDateMillis IS NOT NULL AND scheduledDateMillis >= :now
        ORDER BY scheduledDateMillis ASC
        """
    )
    suspend fun getUpcoming(now: Long): List<AssessmentEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(assessment: AssessmentEntity): Long

    @Update
    suspend fun update(assessment: AssessmentEntity)

    @Query("DELETE FROM assessments WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM assessments WHERE courseId = :courseId")
    suspend fun deleteByCourse(courseId: Long)

    @Query("DELETE FROM assessments")
    suspend fun deleteAll()
}

@Dao
interface GradeThresholdDao {
    @Query("SELECT * FROM grade_thresholds ORDER BY sortOrder ASC")
    fun observeAll(): Flow<List<GradeThresholdEntity>>

    @Query("SELECT * FROM grade_thresholds ORDER BY sortOrder ASC")
    suspend fun getAll(): List<GradeThresholdEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(thresholds: List<GradeThresholdEntity>)

    @Query("DELETE FROM grade_thresholds")
    suspend fun deleteAll()
}
