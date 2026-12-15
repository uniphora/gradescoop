package com.uniphora.gradescoop.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class WidgetUpdater(private val context: Context) {
    fun refreshAll() {
        CoroutineScope(Dispatchers.IO).launch {
            CgpaCheerleaderWidget().updateAll(context)
            SemesterCoachWidget().updateAll(context)
        }
    }
}
