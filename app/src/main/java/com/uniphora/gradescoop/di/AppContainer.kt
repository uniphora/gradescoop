package com.uniphora.gradescoop.di

import android.content.Context
import com.uniphora.gradescoop.data.backup.BackupManager
import com.uniphora.gradescoop.data.local.HeroImageStore
import com.uniphora.gradescoop.data.local.WhatIfSessionStore
import com.uniphora.gradescoop.data.local.datastore.UserPreferencesDataStore
import com.uniphora.gradescoop.data.local.db.GradeScoopDatabase
import com.uniphora.gradescoop.data.ocr.TesseractTranscriptScanner
import com.uniphora.gradescoop.data.repository.AcademicRepository
import com.uniphora.gradescoop.notification.ReminderScheduler
import com.uniphora.gradescoop.widget.WidgetUpdater

class AppContainer(context: Context) {
    val appContext = context.applicationContext

    val database: GradeScoopDatabase = GradeScoopDatabase.getInstance(appContext)
    val preferences = UserPreferencesDataStore(appContext)
    val repository = AcademicRepository(database, preferences)
    val backupManager = BackupManager(appContext, repository)
    val heroImageStore = HeroImageStore(appContext)
    val whatIfSessionStore = WhatIfSessionStore()
    val reminderScheduler = ReminderScheduler(appContext)
    val tesseractScanner = TesseractTranscriptScanner(appContext)
    val widgetUpdater = WidgetUpdater(appContext)
}
