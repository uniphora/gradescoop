package com.uniphora.gradescoop.data.local.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Additive-only migrations so updates never wipe academic data.
 * Never use REPLACE on parent rows; never drop tables here.
 */
object Migrations {
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE semesters ADD COLUMN heroBackgroundColorHex TEXT")
            db.execSQL("ALTER TABLE semesters ADD COLUMN heroBackgroundImagePath TEXT")
            db.execSQL("ALTER TABLE courses ADD COLUMN heroBackgroundColorHex TEXT")
            db.execSQL("ALTER TABLE courses ADD COLUMN heroBackgroundImagePath TEXT")
        }
    }

    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE assessments ADD COLUMN parentId INTEGER")
            db.execSQL("ALTER TABLE assessments ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
        }
    }
}
