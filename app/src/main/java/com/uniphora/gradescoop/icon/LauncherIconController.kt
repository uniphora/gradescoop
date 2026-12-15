package com.uniphora.gradescoop.icon

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.edit

/**
 * Launcher icon switching via activity-alias.
 *
 * Changing enabled launcher components while the app is in the foreground makes
 * Android tear down the process on many devices (even with DONT_KILL_APP). So:
 * - Runtime [sync] only records the desired icon.
 * - [applyPendingComponents] runs at cold start ([Application.onCreate]).
 * - Debug manual switches should warn, then call [applyPendingComponents] and restart.
 */
class LauncherIconController(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val pm = appContext.packageManager
    private val pkg = appContext.packageName

    fun getOverride(): String =
        prefs.getString(KEY_OVERRIDE, LauncherIcon.OVERRIDE_AUTO) ?: LauncherIcon.OVERRIDE_AUTO

    fun setOverride(value: String) {
        prefs.edit { putString(KEY_OVERRIDE, value) }
    }

    fun currentEnabled(): LauncherIcon {
        return LauncherIcon.entries.firstOrNull { icon ->
            val state = pm.getComponentEnabledSetting(component(icon))
            state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                (icon == LauncherIcon.DEFAULT &&
                    state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
        } ?: LauncherIcon.DEFAULT
    }

    fun pendingDesired(): LauncherIcon? =
        LauncherIcon.fromPref(prefs.getString(KEY_DESIRED, null))

    /** Record desired icon for the next cold-start apply. Does not touch PackageManager. */
    fun sync(cgpa: Double?) {
        val desired = LauncherIconResolver.resolveWithOverride(getOverride(), cgpa = cgpa)
        prefs.edit { putString(KEY_DESIRED, desired.prefValue) }
        Log.i(TAG, "scheduled launcher icon -> ${desired.prefValue}")
    }

    /**
     * Enable exactly one launcher alias. Safe during [Application.onCreate] /
     * immediately before process exit — not while the UI is interactive.
     */
    fun applyPendingComponents() {
        val desired = pendingDesired()
            ?: LauncherIconResolver.resolveWithOverride(getOverride(), cgpa = null)
        try {
            LauncherIcon.entries.forEach { icon ->
                val state = if (icon == desired) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                }
                pm.setComponentEnabledSetting(
                    component(icon),
                    state,
                    PackageManager.DONT_KILL_APP
                )
            }
            Log.i(TAG, "applied launcher icon -> ${desired.prefValue}")
        } catch (t: Throwable) {
            Log.w(TAG, "failed to apply launcher icon", t)
        }
    }

    private fun component(icon: LauncherIcon): ComponentName =
        ComponentName(pkg, "$pkg.${icon.aliasSuffix}")

    companion object {
        private const val TAG = "LauncherIcon"
        private const val PREFS = "launcher_icon"
        private const val KEY_OVERRIDE = "override"
        private const val KEY_DESIRED = "desired"
    }
}
