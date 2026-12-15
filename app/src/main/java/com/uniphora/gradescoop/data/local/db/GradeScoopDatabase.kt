package com.uniphora.gradescoop.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.uniphora.gradescoop.data.local.db.dao.AssessmentDao
import com.uniphora.gradescoop.data.local.db.dao.CourseDao
import com.uniphora.gradescoop.data.local.db.dao.GradeThresholdDao
import com.uniphora.gradescoop.data.local.db.dao.SemesterDao
import com.uniphora.gradescoop.data.local.db.entity.AssessmentEntity
import com.uniphora.gradescoop.data.local.db.entity.CourseEntity
import com.uniphora.gradescoop.data.local.db.entity.GradeThresholdEntity
import com.uniphora.gradescoop.data.local.db.entity.SemesterEntity

@Database(
    entities = [
        SemesterEntity::class,
        CourseEntity::class,
        AssessmentEntity::class,
        GradeThresholdEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class GradeScoopDatabase : RoomDatabase() {
    abstract fun semesterDao(): SemesterDao
    abstract fun courseDao(): CourseDao
    abstract fun assessmentDao(): AssessmentDao
    abstract fun gradeThresholdDao(): GradeThresholdDao

    companion object {
        @Volatile
        private var INSTANCE: GradeScoopDatabase? = null

        fun getInstance(context: Context): GradeScoopDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GradeScoopDatabase::class.java,
                    "gradescoop.db"
                )
                    .addMigrations(Migrations.MIGRATION_3_4, Migrations.MIGRATION_4_5)
                    // Only wipe if somehow still on ancient schemas before v3; v3→v5 is additive.
                    .fallbackToDestructiveMigrationFrom(1, 2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
