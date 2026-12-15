package com.uniphora.gradescoop.ui.debug

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.Process
import android.provider.Settings
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.uniphora.gradescoop.BuildConfig
import com.uniphora.gradescoop.GradeScoopApp
import com.uniphora.gradescoop.R
import com.uniphora.gradescoop.domain.engine.GpaEngine
import com.uniphora.gradescoop.domain.model.UserProfile
import com.uniphora.gradescoop.icon.LauncherIcon
import com.uniphora.gradescoop.icon.LauncherIconResolver
import com.uniphora.gradescoop.ui.mascot.GrayGreetingSplash
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DebugPanel(
    profile: UserProfile,
    courseCount: Int,
    assessmentCount: Int,
    semesterCount: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showSplashPreview by remember { mutableStateOf(false) }
    var showCopyConfirm by remember { mutableStateOf(false) }
    var pendingIconOverride by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val app = context.applicationContext as GradeScoopApp
    val icons = app.launcherIcons
    var iconOverride by remember { mutableStateOf(icons.getOverride()) }
    var activeIcon by remember { mutableStateOf(icons.currentEnabled()) }
    val config = LocalConfiguration.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val report = remember(profile, courseCount, assessmentCount, semesterCount, config, iconOverride, activeIcon) {
        buildDebugReport(context, profile, courseCount, assessmentCount, semesterCount, iconOverride, activeIcon)
    }

    fun requestIconOverride(value: String) {
        if (value == iconOverride) return
        pendingIconOverride = value
    }

    fun confirmIconOverrideAndRestart(value: String) {
        pendingIconOverride = null
        scope.launch {
            val cgpa = withContext(Dispatchers.IO) {
                val bundle = app.container.repository.academicBundleFlow.first()
                GpaEngine.fullMetrics(
                    courses = bundle.courses,
                    assessmentsByCourse = bundle.assessmentsByCourse,
                    thresholds = bundle.thresholds,
                    semesters = bundle.semesters,
                    currentYear = bundle.profile.currentYearOfStudy,
                    alreadyEarnedCredits = 0.0
                ).cgpa
            }
            icons.setOverride(value)
            icons.sync(cgpa)
            // Must apply + exit; PackageManager alias changes kill the process mid-UI otherwise.
            icons.applyPendingComponents()
            (context as? Activity)?.finishAffinity()
            Process.killProcess(Process.myPid())
        }
    }

    if (showSplashPreview) {
        GrayGreetingSplash(
            onFinished = { showSplashPreview = false },
            autoPlay = true
        )
        return
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.debug_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                OutlinedButton(
                    onClick = { showCopyConfirm = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.debug_copy))
                }
            }
            item { HorizontalDivider() }
            report.sections.forEach { section ->
                item {
                    Text(section.title, style = MaterialTheme.typography.titleMedium)
                }
                section.lines.forEach { line ->
                    item { MonoLine(line) }
                }
                item { HorizontalDivider() }
            }
            item {
                Text(stringResource(R.string.debug_launcher_icon), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.debug_launcher_icon_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Active: ${stringResource(activeIcon.labelRes)} · Override: " +
                        if (iconOverride == LauncherIcon.OVERRIDE_AUTO) {
                            stringResource(R.string.launcher_icon_auto)
                        } else {
                            stringResource(
                                LauncherIcon.fromPref(iconOverride)?.labelRes
                                    ?: R.string.launcher_icon_auto
                            )
                        },
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 4.dp, bottom = 6.dp)
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = iconOverride == LauncherIcon.OVERRIDE_AUTO,
                        onClick = { requestIconOverride(LauncherIcon.OVERRIDE_AUTO) },
                        label = { Text(stringResource(R.string.launcher_icon_auto)) }
                    )
                    LauncherIcon.entries.forEach { icon ->
                        FilterChip(
                            selected = iconOverride == icon.prefValue,
                            onClick = { requestIconOverride(icon.prefValue) },
                            label = { Text(stringResource(icon.labelRes)) }
                        )
                    }
                }
            }
            item { HorizontalDivider() }
            item {
                Text(stringResource(R.string.debug_actions), style = MaterialTheme.typography.titleMedium)
                OutlinedButton(
                    onClick = { showSplashPreview = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.debug_animation_preview)) }
                OutlinedButton(
                    onClick = { (context as? android.app.Activity)?.recreate() },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.debug_recreate_activity)) }
            }
        }
    }

    if (showCopyConfirm) {
        AlertDialog(
            onDismissRequest = { showCopyConfirm = false },
            title = { Text(stringResource(R.string.debug_copy_confirm_title)) },
            text = { Text(stringResource(R.string.debug_copy_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showCopyConfirm = false
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("GradeScoop debug", report.plainText))
                    scope.launch {
                        snackbar.showSnackbar(context.getString(R.string.debug_copied))
                    }
                }) { Text(stringResource(R.string.debug_copy)) }
            },
            dismissButton = {
                TextButton(onClick = { showCopyConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    pendingIconOverride?.let { value ->
        AlertDialog(
            onDismissRequest = { pendingIconOverride = null },
            title = { Text(stringResource(R.string.debug_launcher_icon_restart_title)) },
            text = { Text(stringResource(R.string.debug_launcher_icon_restart_body)) },
            confirmButton = {
                TextButton(onClick = { confirmIconOverrideAndRestart(value) }) {
                    Text(stringResource(R.string.debug_launcher_icon_restart_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingIconOverride = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun MonoLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        modifier = Modifier.padding(vertical = 1.dp)
    )
}

private data class DebugSection(val title: String, val lines: List<String>)
private data class DebugReport(val sections: List<DebugSection>, val plainText: String)

private fun perm(context: Context, name: String): String {
    val granted = ContextCompat.checkSelfPermission(context, name) == PackageManager.PERMISSION_GRANTED
    return "${name.substringAfterLast('.')} = ${if (granted) "granted" else "denied"}"
}

private fun buildDebugReport(
    context: Context,
    profile: UserProfile,
    courseCount: Int,
    assessmentCount: Int,
    semesterCount: Int,
    iconOverride: String = LauncherIcon.OVERRIDE_AUTO,
    activeIcon: LauncherIcon = LauncherIcon.DEFAULT
): DebugReport {
    val config = context.resources.configuration
    val metrics = context.resources.displayMetrics
    val locales = AppCompatDelegate.getApplicationLocales()
    val localeTag = if (locales.isEmpty) "system" else locales.toLanguageTags()
    val now = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).apply {
        timeZone = TimeZone.getDefault()
    }.format(Date())
    val pm = context.packageManager
    val pkgInfo = runCatching {
        if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, 0)
        }
    }.getOrNull()

    val sections = listOf(
        DebugSection(
            "App",
            listOf(
                "versionName = ${BuildConfig.VERSION_NAME}",
                "applicationId = ${BuildConfig.APPLICATION_ID}",
                "buildType = ${BuildConfig.BUILD_TYPE}",
                "debuggable = ${BuildConfig.DEBUG}",
                "firstInstall = ${pkgInfo?.firstInstallTime ?: "?"}",
                "lastUpdate = ${pkgInfo?.lastUpdateTime ?: "?"}",
                "targetSdk = ${context.applicationInfo.targetSdkVersion}",
                "minSdk = ${context.applicationInfo.minSdkVersion}",
                "dataDir = ${context.applicationInfo.dataDir != null}",
                "locale(app) = $localeTag",
                "locale(config) = ${config.locales.toLanguageTags()}",
                "nightMode = ${AppCompatDelegate.getDefaultNightMode()}",
                "now = $now",
                "launcherOverride = $iconOverride",
                "launcherActive = ${activeIcon.prefValue}",
                "launcherAutoWouldBe = ${LauncherIconResolver.resolve(cgpa = null).prefValue}"
            )
        ),
        DebugSection(
            "Device",
            listOf(
                "manufacturer = ${Build.MANUFACTURER}",
                "brand = ${Build.BRAND}",
                "model = ${Build.MODEL}",
                "device = ${Build.DEVICE}",
                "product = ${Build.PRODUCT}",
                "hardware = ${Build.HARDWARE}",
                "board = ${Build.BOARD}",
                "sdk = ${Build.VERSION.SDK_INT}",
                "release = ${Build.VERSION.RELEASE}",
                "securityPatch = ${Build.VERSION.SECURITY_PATCH}",
                "codename = ${Build.VERSION.CODENAME}",
                "incremental = ${Build.VERSION.INCREMENTAL}",
                "abis = ${Build.SUPPORTED_ABIS.joinToString()}",
                "isEmulator = ${isLikelyEmulator()}"
            )
        ),
        DebugSection(
            "Display",
            listOf(
                "screen = ${config.screenWidthDp}×${config.screenHeightDp} dp",
                "px = ${metrics.widthPixels}×${metrics.heightPixels}",
                "density = ${metrics.density}",
                "densityDpi = ${metrics.densityDpi}",
                "scaledDensity = ${metrics.scaledDensity}",
                "fontScale = ${config.fontScale}",
                "orientation = ${config.orientation}",
                "uiMode = ${config.uiMode}",
                "smallestWidthDp = ${config.smallestScreenWidthDp}"
            )
        ),
        DebugSection(
            "Permissions",
            buildList {
                add(perm(context, Manifest.permission.POST_NOTIFICATIONS))
                add(perm(context, Manifest.permission.READ_MEDIA_IMAGES))
                add(perm(context, Manifest.permission.READ_EXTERNAL_STORAGE))
                add(perm(context, Manifest.permission.SCHEDULE_EXACT_ALARM))
                add(perm(context, Manifest.permission.RECEIVE_BOOT_COMPLETED))
                add(perm(context, Manifest.permission.VIBRATE))
                add(perm(context, Manifest.permission.INTERNET))
                add(perm(context, Manifest.permission.WAKE_LOCK))
                if (Build.VERSION.SDK_INT >= 31) {
                    add("canScheduleExactAlarms = ${context.getSystemService(android.app.AlarmManager::class.java)?.canScheduleExactAlarms()}")
                }
                add("notificationsEnabled = ${areNotificationsEnabled(context)}")
            }
        ),
        DebugSection(
            "Runtime",
            listOf(
                "processors = ${Runtime.getRuntime().availableProcessors()}",
                "maxMemoryMb = ${Runtime.getRuntime().maxMemory() / (1024 * 1024)}",
                "totalMemoryMb = ${Runtime.getRuntime().totalMemory() / (1024 * 1024)}",
                "freeMemoryMb = ${Runtime.getRuntime().freeMemory() / (1024 * 1024)}",
                "androidIdPresent = ${!Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID).isNullOrBlank()}",
                "externalStorageState = ${Environment.getExternalStorageState()}",
                "timezone = ${TimeZone.getDefault().id}"
            )
        ),
        DebugSection(
            "Local snapshot",
            listOf(
                "onboardingDone = ${profile.hasCompletedOnboarding}",
                "year = ${profile.currentYearOfStudy}",
                "semesterLabel = ${profile.currentSemesterLabel}",
                "scale = ${profile.gradingScaleId}",
                "summerEnabled = ${profile.summerSemesterEnabled}",
                "dynamicColor = ${profile.useDynamicColor}",
                "homeCountry = ${profile.homeCountryCode}",
                "courses = $courseCount",
                "assessments = $assessmentCount",
                "semesters = $semesterCount",
                "hasDashboardHeroImage = ${profile.dashboardHeroImagePath.isNotBlank()}",
                "hasProjectorHeroImage = ${profile.projectorHeroImagePath.isNotBlank()}",
                "hasAccentHex = ${profile.accentColorHex.isNotBlank()}",
                "hasCardHex = ${profile.cardColorHex.isNotBlank()}"
            )
        )
    )

    val plain = buildString {
        appendLine("GradeScoop debug report")
        appendLine("generated = $now")
        appendLine()
        sections.forEach { section ->
            appendLine("## ${section.title}")
            section.lines.forEach { appendLine(it) }
            appendLine()
        }
    }
    return DebugReport(sections, plain)
}

private fun areNotificationsEnabled(context: Context): Boolean {
    return try {
        androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
    } catch (_: Exception) {
        false
    }
}

private fun isLikelyEmulator(): Boolean {
    return Build.FINGERPRINT.startsWith("generic") ||
        Build.FINGERPRINT.contains("emulator", ignoreCase = true) ||
        Build.MODEL.contains("Emulator", ignoreCase = true) ||
        Build.MANUFACTURER.contains("Genymotion", ignoreCase = true) ||
        Build.PRODUCT.contains("sdk", ignoreCase = true)
}
