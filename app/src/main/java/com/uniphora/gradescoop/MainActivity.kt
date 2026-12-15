package com.uniphora.gradescoop

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uniphora.gradescoop.domain.model.ThemeMode
import com.uniphora.gradescoop.ui.GradeScoopRoot
import com.uniphora.gradescoop.ui.theme.GradeScoopTheme

/** AppCompatActivity so [AppCompatDelegate.setApplicationLocales] recreates cleanly. */
class MainActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_COURSE_ID = "extra_course_id"
        const val EXTRA_ASSESSMENT_ID = "extra_assessment_id"
        const val EXTRA_OPEN_SCORE_DIALOG = "extra_open_score_dialog"
    }

    private var deepLinkCourseId by mutableStateOf<Long?>(null)
    private var deepLinkAssessmentId by mutableStateOf<Long?>(null)
    private var openScoreDialog by mutableStateOf(false)

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* no-op */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()
        consumeDeepLink(intent)

        val app = application as GradeScoopApp
        setContent {
            val profile by app.container.preferences.profileFlow.collectAsStateWithLifecycle(
                initialValue = com.uniphora.gradescoop.domain.model.UserProfile()
            )
            val darkTheme = when (profile.resolvedThemeMode()) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            GradeScoopTheme(
                darkTheme = darkTheme,
                useDynamicColor = false,
                accentColorHex = profile.accentColorHex,
                cardColorHex = profile.cardColorHex
            ) {
                GradeScoopRoot(
                    container = app.container,
                    deepLinkCourseId = deepLinkCourseId,
                    deepLinkAssessmentId = deepLinkAssessmentId,
                    openScoreDialog = openScoreDialog,
                    onDeepLinkConsumed = {
                        deepLinkCourseId = null
                        deepLinkAssessmentId = null
                        openScoreDialog = false
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeDeepLink(intent)
    }

    private fun consumeDeepLink(intent: Intent?) {
        if (intent == null) return
        val data = intent.data
        val courseFromUri = data?.lastPathSegment?.toLongOrNull()
        val courseFromExtra = intent.getLongExtra(EXTRA_COURSE_ID, -1L).takeIf { it > 0 }
        deepLinkCourseId = courseFromUri ?: courseFromExtra
        deepLinkAssessmentId = intent.getLongExtra(EXTRA_ASSESSMENT_ID, -1L).takeIf { it > 0 }
            ?: data?.getQueryParameter("assessment")?.toLongOrNull()
        openScoreDialog = intent.getBooleanExtra(EXTRA_OPEN_SCORE_DIALOG, false) ||
            deepLinkAssessmentId != null
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
