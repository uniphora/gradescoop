package com.uniphora.gradescoop.ui.settings

import android.content.Intent
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uniphora.gradescoop.BuildConfig
import com.uniphora.gradescoop.GradeScoopApp
import com.uniphora.gradescoop.R
import com.uniphora.gradescoop.data.ocr.ModelDownloadState
import com.uniphora.gradescoop.domain.model.CountryCatalog
import com.uniphora.gradescoop.domain.model.ThemeMode
import com.uniphora.gradescoop.domain.model.UserProfile
import com.uniphora.gradescoop.ui.components.ColorOnlyPicker
import com.uniphora.gradescoop.ui.components.CountryPickerSheet
import com.uniphora.gradescoop.ui.components.HeroAppearanceEditor
import com.uniphora.gradescoop.ui.debug.DebugPanel
import com.uniphora.gradescoop.ui.debug.GraySeaEasterEgg
import com.uniphora.gradescoop.ui.util.NumericInputs

private data class DegreeDraft(
    val userName: String,
    val degreeTitle: String,
    val summerSemesterEnabled: Boolean,
    val targetGraduationCgpa: Double,
    val honoursLabel: String,
    val gradingScaleId: String
) {
    companion object {
        fun from(p: UserProfile) = DegreeDraft(
            userName = p.userName,
            degreeTitle = p.degreeTitle,
            summerSemesterEnabled = p.summerSemesterEnabled,
            targetGraduationCgpa = p.targetGraduationCgpa,
            honoursLabel = p.honoursLabel,
            gradingScaleId = p.gradingScaleId
        )
    }
}

private data class CreditsDraft(
    val totalDegreeCredits: Double,
    val defaultCourseCredits: Double,
    val alreadyEarnedCredits: Double
) {
    companion object {
        fun from(p: UserProfile) = CreditsDraft(
            totalDegreeCredits = p.totalDegreeCredits,
            defaultCourseCredits = p.defaultCourseCredits,
            alreadyEarnedCredits = p.alreadyEarnedCredits
        )
    }
}

private data class CampusDraft(
    val homeCountryCode: String,
    val homeUniversityName: String
) {
    companion object {
        fun from(p: UserProfile) = CampusDraft(
            homeCountryCode = p.homeCountryCode,
            homeUniversityName = p.homeUniversityName
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onResetToOnboarding: () -> Unit
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
    val ocrHits by viewModel.ocrHits.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    var degreeDraft by remember { mutableStateOf(DegreeDraft.from(profile)) }
    var creditsDraft by remember { mutableStateOf(CreditsDraft.from(profile)) }
    var campusDraft by remember { mutableStateOf(CampusDraft.from(profile)) }
    var degreeDirty by remember { mutableStateOf(false) }
    var creditsDirty by remember { mutableStateOf(false) }
    var campusDirty by remember { mutableStateOf(false) }

    LaunchedEffect(
        profile.userName,
        profile.degreeTitle,
        profile.summerSemesterEnabled,
        profile.targetGraduationCgpa,
        profile.honoursLabel,
        profile.gradingScaleId
    ) {
        if (!degreeDirty) degreeDraft = DegreeDraft.from(profile)
    }
    LaunchedEffect(
        profile.totalDegreeCredits,
        profile.defaultCourseCredits,
        profile.alreadyEarnedCredits
    ) {
        if (!creditsDirty) creditsDraft = CreditsDraft.from(profile)
    }
    LaunchedEffect(profile.homeCountryCode, profile.homeUniversityName) {
        if (!campusDirty) campusDraft = CampusDraft.from(profile)
    }

    var menuOpen by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showCredits by remember { mutableStateOf(false) }
    var showOcrDownload by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var pickHomeCountry by remember { mutableStateOf(false) }
    var showSeaEgg by remember { mutableStateOf(false) }
    var showDebug by remember { mutableStateOf(false) }
    var versionTapCount by remember { mutableIntStateOf(0) }
    var versionTapWindowStart by remember { mutableStateOf(0L) }

    if (showDebug) {
        val bundle by viewModel.bundle.collectAsStateWithLifecycle()
        DebugPanel(
            profile = profile,
            courseCount = bundle?.courses?.size ?: 0,
            assessmentCount = bundle?.assessments?.size ?: 0,
            semesterCount = bundle?.semesters?.size ?: 0,
            onBack = { showDebug = false }
        )
        return
    }

    if (showSeaEgg) {
        GraySeaEasterEgg(
            onBack = { showSeaEgg = false },
            onOpenDebug = { showDebug = true }
        )
        return
    }

    if (showCredits) {
        CreditsScreen(onBack = { showCredits = false })
        return
    }

    var degreeExpanded by remember { mutableStateOf(true) }
    var defaultsExpanded by remember { mutableStateOf(true) }
    var appearanceExpanded by remember { mutableStateOf(true) }
    var campusExpanded by remember { mutableStateOf(true) }
    var backupExpanded by remember { mutableStateOf(true) }
    var languageMenuExpanded by remember { mutableStateOf(false) }

    val appLocales = AppCompatDelegate.getApplicationLocales()
    val selectedLang = when {
        appLocales.isEmpty -> ""
        appLocales.toLanguageTags().startsWith("zh", ignoreCase = true) -> "zh-HK"
        appLocales.toLanguageTags().startsWith("ko", ignoreCase = true) -> "ko"
        appLocales.toLanguageTags().startsWith("ja", ignoreCase = true) -> "ja"
        else -> "en"
    }
    val selectedLangLabel = when (selectedLang) {
        "en" -> stringResource(R.string.settings_language_en)
        "zh-HK" -> stringResource(R.string.settings_language_zh)
        "ko" -> stringResource(R.string.settings_language_ko)
        "ja" -> stringResource(R.string.settings_language_ja)
        else -> stringResource(R.string.settings_language_system)
    }

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            viewModel.consumeMessage()
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? -> uri?.let(viewModel::exportJson) }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? -> uri?.let(viewModel::exportCsv) }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? -> uri?.let(viewModel::importJson) }

    val pickImageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val bitmap = if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
        viewModel.scanBitmap(bitmap.copy(bitmap.config ?: android.graphics.Bitmap.Config.ARGB_8888, true))
    }

    fun startScanFlow() {
        if (viewModel.isOcrReady()) pickImageLauncher.launch("image/*")
        else showOcrDownload = true
    }

    fun openUrl(url: String) {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    fun saveDegree() {
        val next = profile.copy(
            userName = degreeDraft.userName,
            degreeTitle = degreeDraft.degreeTitle,
            summerSemesterEnabled = degreeDraft.summerSemesterEnabled,
            targetGraduationCgpa = degreeDraft.targetGraduationCgpa,
            honoursLabel = degreeDraft.honoursLabel,
            gradingScaleId = degreeDraft.gradingScaleId,
            hasCompletedOnboarding = true
        )
        viewModel.saveProfile(next)
        if (degreeDraft.gradingScaleId != profile.gradingScaleId) {
            viewModel.setScale(degreeDraft.gradingScaleId)
        }
        degreeDirty = false
    }

    fun saveCredits() {
        viewModel.saveProfile(
            profile.copy(
                totalDegreeCredits = creditsDraft.totalDegreeCredits,
                defaultCourseCredits = creditsDraft.defaultCourseCredits,
                alreadyEarnedCredits = creditsDraft.alreadyEarnedCredits,
                hasCompletedOnboarding = true
            )
        )
        creditsDirty = false
    }

    fun saveCampus() {
        viewModel.saveProfile(
            profile.copy(
                homeCountryCode = campusDraft.homeCountryCode,
                homeUniversityName = campusDraft.homeUniversityName,
                hasCompletedOnboarding = true
            )
        )
        campusDirty = false
    }

    fun applyAppearance(transform: (UserProfile) -> UserProfile) {
        viewModel.applyProfile(transform(profile).copy(hasCompletedOnboarding = true))
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tab_settings)) },
                actions = {
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.label_about)) },
                                leadingIcon = { Icon(Icons.Default.Info, null) },
                                onClick = {
                                    menuOpen = false
                                    showAbout = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.label_contact)) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, null) },
                                onClick = {
                                    menuOpen = false
                                    openUrl("https://www.uniphora.com/contact")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.label_reset_data)) },
                                leadingIcon = { Icon(Icons.Default.RestartAlt, null) },
                                onClick = {
                                    menuOpen = false
                                    showResetConfirm = true
                                }
                            )
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                SettingsSection(
                    title = stringResource(R.string.settings_section_degree),
                    icon = { Icon(Icons.Default.School, null, tint = MaterialTheme.colorScheme.primary) },
                    expanded = degreeExpanded,
                    onToggle = { degreeExpanded = !degreeExpanded },
                    headerAction = {
                        TextButton(
                            onClick = ::saveDegree,
                            enabled = degreeDirty && !busy
                        ) { Text(stringResource(R.string.action_save)) }
                    }
                ) {
                    OutlinedTextField(
                        value = degreeDraft.userName,
                        onValueChange = {
                            degreeDraft = degreeDraft.copy(userName = it)
                            degreeDirty = true
                        },
                        label = { Text(stringResource(R.string.label_name)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = degreeDraft.degreeTitle,
                        onValueChange = {
                            degreeDraft = degreeDraft.copy(degreeTitle = it)
                            degreeDirty = true
                        },
                        label = { Text(stringResource(R.string.label_degree)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(stringResource(R.string.summer_pref_title), fontWeight = FontWeight.Medium)
                            Text(
                                stringResource(R.string.summer_pref_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = degreeDraft.summerSemesterEnabled,
                            onCheckedChange = {
                                degreeDraft = degreeDraft.copy(summerSemesterEnabled = it)
                                degreeDirty = true
                            }
                        )
                    }
                    OutlinedTextField(
                        value = degreeDraft.targetGraduationCgpa.toString(),
                        onValueChange = {
                            NumericInputs.toDoubleOrNull(
                                NumericInputs.decimal(it, maxIntegerDigits = 1, maxFractionDigits = 2)
                            )?.let { v ->
                                degreeDraft = degreeDraft.copy(targetGraduationCgpa = v)
                                degreeDirty = true
                            }
                        },
                        label = { Text(stringResource(R.string.target_cgpa)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = degreeDraft.honoursLabel,
                        onValueChange = {
                            degreeDraft = degreeDraft.copy(honoursLabel = it)
                            degreeDirty = true
                        },
                        label = { Text(stringResource(R.string.label_honours)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(stringResource(R.string.label_grading_scale))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = degreeDraft.gradingScaleId == "4.3",
                            onClick = {
                                degreeDraft = degreeDraft.copy(gradingScaleId = "4.3")
                                degreeDirty = true
                            },
                            label = { Text("4.3") }
                        )
                        FilterChip(
                            selected = degreeDraft.gradingScaleId == "4.0",
                            onClick = {
                                degreeDraft = degreeDraft.copy(gradingScaleId = "4.0")
                                degreeDirty = true
                            },
                            label = { Text("4.0") }
                        )
                    }
                }
            }

            item {
                SettingsSection(
                    title = stringResource(R.string.settings_section_credits),
                    expanded = defaultsExpanded,
                    onToggle = { defaultsExpanded = !defaultsExpanded },
                    headerAction = {
                        TextButton(
                            onClick = ::saveCredits,
                            enabled = creditsDirty && !busy
                        ) { Text(stringResource(R.string.action_save)) }
                    }
                ) {
                    OutlinedTextField(
                        value = creditsDraft.totalDegreeCredits.toString(),
                        onValueChange = {
                            NumericInputs.toDoubleOrNull(
                                NumericInputs.decimal(it, maxIntegerDigits = 4, maxFractionDigits = 1)
                            )?.let { v ->
                                creditsDraft = creditsDraft.copy(totalDegreeCredits = v)
                                creditsDirty = true
                            }
                        },
                        label = { Text(stringResource(R.string.label_total_degree_credits)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = creditsDraft.defaultCourseCredits.toString(),
                        onValueChange = {
                            NumericInputs.toDoubleOrNull(
                                NumericInputs.decimal(it, maxIntegerDigits = 3, maxFractionDigits = 1)
                            )?.let { v ->
                                creditsDraft = creditsDraft.copy(defaultCourseCredits = v)
                                creditsDirty = true
                            }
                        },
                        label = { Text(stringResource(R.string.label_default_course_credits)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = creditsDraft.alreadyEarnedCredits.toString(),
                        onValueChange = {
                            NumericInputs.toDoubleOrNull(
                                NumericInputs.decimal(it, maxIntegerDigits = 4, maxFractionDigits = 1)
                            )?.let { v ->
                                creditsDraft = creditsDraft.copy(alreadyEarnedCredits = v)
                                creditsDirty = true
                            }
                        },
                        label = { Text(stringResource(R.string.label_transfer_credits)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                SettingsSection(
                    title = stringResource(R.string.label_appearance),
                    expanded = appearanceExpanded,
                    onToggle = { appearanceExpanded = !appearanceExpanded }
                ) {
                    Text(
                        stringResource(R.string.settings_language),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        stringResource(R.string.settings_language_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ExposedDropdownMenuBox(
                        expanded = languageMenuExpanded,
                        onExpandedChange = { languageMenuExpanded = it },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = selectedLangLabel,
                            onValueChange = {},
                            readOnly = true,
                            singleLine = true,
                            label = { Text(stringResource(R.string.settings_language)) },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = languageMenuExpanded)
                            },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = languageMenuExpanded,
                            onDismissRequest = { languageMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.settings_language_system)) },
                                onClick = {
                                    languageMenuExpanded = false
                                    (context.applicationContext as GradeScoopApp).setAppLocales("")
                                    (context as? android.app.Activity)?.recreate()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.settings_language_en)) },
                                onClick = {
                                    languageMenuExpanded = false
                                    (context.applicationContext as GradeScoopApp).setAppLocales("en")
                                    (context as? android.app.Activity)?.recreate()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.settings_language_zh)) },
                                onClick = {
                                    languageMenuExpanded = false
                                    (context.applicationContext as GradeScoopApp).setAppLocales("zh-HK")
                                    (context as? android.app.Activity)?.recreate()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.settings_language_ko)) },
                                onClick = {
                                    languageMenuExpanded = false
                                    (context.applicationContext as GradeScoopApp).setAppLocales("ko")
                                    (context as? android.app.Activity)?.recreate()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.settings_language_ja)) },
                                onClick = {
                                    languageMenuExpanded = false
                                    (context.applicationContext as GradeScoopApp).setAppLocales("ja")
                                    (context as? android.app.Activity)?.recreate()
                                }
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Text(
                        stringResource(R.string.label_theme_mode),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        stringResource(R.string.label_theme_mode_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ThemeMode.SYSTEM to stringResource(R.string.label_theme_system),
                            ThemeMode.LIGHT to stringResource(R.string.label_theme_light),
                            ThemeMode.DARK to stringResource(R.string.label_theme_dark)
                        ).forEach { (mode, label) ->
                            FilterChip(
                                selected = profile.resolvedThemeMode() == mode,
                                onClick = {
                                    applyAppearance { it.copy(themeMode = mode.storageKey) }
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                    ColorOnlyPicker(
                        label = stringResource(R.string.label_accent_color),
                        colorHex = profile.accentColorHex,
                        onColorChange = { hex -> applyAppearance { it.copy(accentColorHex = hex) } }
                    )
                    ColorOnlyPicker(
                        label = stringResource(R.string.label_card_background),
                        colorHex = profile.cardColorHex,
                        onColorChange = { hex -> applyAppearance { it.copy(cardColorHex = hex) } }
                    )
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    HeroAppearanceEditor(
                        title = stringResource(R.string.label_dashboard_hero),
                        colorHex = profile.dashboardHeroColorHex,
                        imagePath = profile.dashboardHeroImagePath,
                        onColorChange = { hex -> applyAppearance { it.copy(dashboardHeroColorHex = hex) } },
                        onImageChange = { path -> applyAppearance { it.copy(dashboardHeroImagePath = path) } }
                    )
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    HeroAppearanceEditor(
                        title = stringResource(R.string.label_projector_hero),
                        colorHex = profile.projectorHeroColorHex,
                        imagePath = profile.projectorHeroImagePath,
                        onColorChange = { hex -> applyAppearance { it.copy(projectorHeroColorHex = hex) } },
                        onImageChange = { path -> applyAppearance { it.copy(projectorHeroImagePath = path) } }
                    )
                }
            }

            item {
                SettingsSection(
                    title = stringResource(R.string.settings_section_campus),
                    expanded = campusExpanded,
                    onToggle = { campusExpanded = !campusExpanded },
                    headerAction = {
                        TextButton(
                            onClick = ::saveCampus,
                            enabled = campusDirty && !busy
                        ) { Text(stringResource(R.string.action_save)) }
                    }
                ) {
                    Text(
                        stringResource(R.string.label_home_uni_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { pickHomeCountry = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            CountryCatalog.label(campusDraft.homeCountryCode)
                                .ifBlank { stringResource(R.string.label_choose_country) }
                        )
                    }
                    OutlinedTextField(
                        value = campusDraft.homeUniversityName,
                        onValueChange = {
                            campusDraft = campusDraft.copy(homeUniversityName = it)
                            campusDirty = true
                        },
                        label = { Text(stringResource(R.string.label_university)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            }

            item {
                SettingsSection(
                    title = stringResource(R.string.settings_section_backup),
                    expanded = backupExpanded,
                    onToggle = { backupExpanded = !backupExpanded }
                ) {
                    OutlinedButton(
                        onClick = { exportJsonLauncher.launch(viewModel.suggestedJsonName()) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                        Text(stringResource(R.string.export_json))
                    }
                    OutlinedButton(
                        onClick = { importJsonLauncher.launch(arrayOf("application/json", "text/*")) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.import_json)) }
                    OutlinedButton(
                        onClick = { exportCsvLauncher.launch(viewModel.suggestedCsvName()) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.export_csv)) }
                    OutlinedButton(
                        onClick = ::startScanFlow,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy
                    ) {
                        Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                        Text(stringResource(R.string.scan_transcript))
                    }
                    when (val ds = downloadState) {
                        is ModelDownloadState.Downloading -> {
                            Text(stringResource(R.string.label_ocr_downloading))
                            LinearProgressIndicator(
                                progress = { ds.progress },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        is ModelDownloadState.Error -> Text(ds.message, color = MaterialTheme.colorScheme.error)
                        else -> Unit
                    }
                }
            }
        }
    }

    if (pickHomeCountry) {
        CountryPickerSheet(
            selectedCode = campusDraft.homeCountryCode,
            onSelect = {
                campusDraft = campusDraft.copy(homeCountryCode = it)
                campusDirty = true
            },
            onDismiss = { pickHomeCountry = false }
        )
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = {
                showAbout = false
                versionTapCount = 0
            },
            icon = { Icon(Icons.Default.Info, contentDescription = null) },
            title = { Text(stringResource(R.string.label_about)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "GradeScoop ${BuildConfig.VERSION_NAME}",
                        modifier = Modifier.clickable {
                            val now = System.currentTimeMillis()
                            if (versionTapCount == 0 || now - versionTapWindowStart > 3_200L) {
                                versionTapCount = 1
                                versionTapWindowStart = now
                            } else {
                                versionTapCount++
                            }
                            if (versionTapCount >= 5) {
                                versionTapCount = 0
                                versionTapWindowStart = 0L
                                showAbout = false
                                showSeaEgg = true
                            }
                        },
                        fontWeight = FontWeight.Medium
                    )
                    Text(stringResource(R.string.label_about_body))
                    TextButton(
                        onClick = { openUrl("https://www.uniphora.com/pearl/gradescoop") },
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Text(stringResource(R.string.label_project_uniphora))
                    }
                    TextButton(
                        onClick = { openUrl("https://github.com/uniphora/gradescoop") }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Text(stringResource(R.string.label_github))
                    }
                    OutlinedButton(
                        onClick = {
                            showAbout = false
                            showCredits = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.label_credits)) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showAbout = false
                    versionTapCount = 0
                }) { Text(stringResource(R.string.label_ok)) }
            }
        )
    }

    if (showOcrDownload) {
        AlertDialog(
            onDismissRequest = { showOcrDownload = false },
            title = { Text(stringResource(R.string.ocr_download_title)) },
            text = { Text(stringResource(R.string.ocr_download_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showOcrDownload = false
                    viewModel.downloadOcrModel { pickImageLauncher.launch("image/*") }
                }) { Text(stringResource(R.string.ocr_download_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showOcrDownload = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (ocrHits.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = viewModel::clearOcrHits,
            title = { Text(stringResource(R.string.label_review_ocr)) },
            text = {
                Column {
                    ocrHits.forEach { hit ->
                        Text("${hit.code} · ${hit.credits ?: "?"} cr · ${hit.letterGrade ?: "?"}")
                        Spacer(Modifier.height(4.dp))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.saveOcrHits(ocrHits) }) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::clearOcrHits) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(stringResource(R.string.label_reset_data_title)) },
            text = { Text(stringResource(R.string.label_reset_data_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showResetConfirm = false
                    viewModel.resetApp(onResetToOnboarding)
                }) { Text(stringResource(R.string.action_reset)) }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    icon: (@Composable () -> Unit)? = null,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onToggle),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (icon != null) {
                        Box(Modifier.padding(end = 8.dp)) { icon() }
                    }
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Collapse" else "Expand"
                    )
                }
                if (headerAction != null) {
                    Box(Modifier.padding(start = 4.dp)) { headerAction() }
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = { content() })
            }
        }
    }
}
