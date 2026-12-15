package com.uniphora.gradescoop.ui.semester

import com.uniphora.gradescoop.R

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uniphora.gradescoop.domain.model.CountryCatalog
import com.uniphora.gradescoop.domain.model.SemesterChronology
import com.uniphora.gradescoop.domain.model.SpecialGrades
import com.uniphora.gradescoop.ui.components.AddCourseDialog
import com.uniphora.gradescoop.ui.components.CountryPickerSheet
import com.uniphora.gradescoop.ui.components.HeroAppearanceEditor
import com.uniphora.gradescoop.ui.components.HeroPanel
import com.uniphora.gradescoop.ui.components.MetricTile
import com.uniphora.gradescoop.ui.components.SectionTitle
import com.uniphora.gradescoop.ui.components.ShareExportSheet
import com.uniphora.gradescoop.ui.components.StatusPill
import com.uniphora.gradescoop.ui.components.tabular
import com.uniphora.gradescoop.ui.util.ShareCards
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SemesterScreen(
    viewModel: SemesterViewModel,
    onBack: () -> Unit,
    onOpenCourse: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semester = state.semester
    var menuOpen by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var showAbroad by remember { mutableStateOf(false) }
    var showShare by remember { mutableStateOf(false) }
    var showHeroLook by remember { mutableStateOf(false) }
    var showEditBasics by remember { mutableStateOf(false) }
    var pickCountry by remember { mutableStateOf(false) }

    val periodFmt = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }

    data class SemShare(
        val semesterName: String,
        val academicYear: String,
        val sgpa: String,
        val credits: String,
        val courseCount: Int,
        val locationLine: String,
        val periodLine: String?
    )

    fun semesterShareData(): SemShare? {
        val s = state.semester ?: return null
        val period = listOfNotNull(
            s.studyPeriodStartMillis?.let { periodFmt.format(Date(it)) },
            s.studyPeriodEndMillis?.let { periodFmt.format(Date(it)) }
        ).takeIf { it.isNotEmpty() }?.joinToString(" – ")
        return SemShare(
            semesterName = s.name,
            academicYear = s.academicYear,
            sgpa = state.metrics.cgpa?.tabular() ?: "—",
            credits = "${state.courses.sumOf { it.course.credits }.tabular(0)} cr",
            courseCount = state.courses.size,
            locationLine = state.locationLine,
            periodLine = period
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(semester?.name ?: "Semester", fontWeight = FontWeight.Bold)
                        Text(
                            semester?.academicYear.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showShare = true }) {
                        Icon(Icons.Default.Share, contentDescription = "Share")
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.label_edit_semester)) },
                                leadingIcon = { Icon(Icons.Default.Edit, null) },
                                onClick = {
                                    menuOpen = false
                                    showEditBasics = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.label_exchange_abroad)) },
                                leadingIcon = { Icon(Icons.Default.Flight, null) },
                                onClick = {
                                    menuOpen = false
                                    showAbroad = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.label_hero_look)) },
                                leadingIcon = { Icon(Icons.Default.Palette, null) },
                                onClick = {
                                    menuOpen = false
                                    showHeroLook = true
                                }
                            )
                        }
                    }
                }
            )
        },
    ) { padding ->
        if (semester == null) {
            Text(stringResource(R.string.label_loading), modifier = Modifier.padding(padding).padding(20.dp))
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                HeroPanel(
                    colorHex = semester.heroBackgroundColorHex,
                    imagePath = semester.heroBackgroundImagePath
                ) {
                    val onHero = LocalContentColor.current
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column {
                            Text(
                                "SGPA",
                                style = MaterialTheme.typography.labelLarge,
                                color = onHero.copy(alpha = 0.8f)
                            )
                            Text(
                                state.metrics.cgpa?.tabular() ?: "—",
                                style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = onHero
                            )
                        }
                        if (semester.isCurrent) StatusPill("Current", emphasize = true)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        state.locationLine,
                        color = onHero.copy(alpha = 0.9f)
                    )
                    val period = listOfNotNull(
                        semester.studyPeriodStartMillis?.let { periodFmt.format(Date(it)) },
                        semester.studyPeriodEndMillis?.let { periodFmt.format(Date(it)) }
                    )
                    if (period.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            period.joinToString(" – "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = onHero.copy(alpha = 0.75f)
                        )
                    }
                }
            }

            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        label = "Credits",
                        value = state.courses.sumOf { it.course.credits }.tabular(0),
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Courses",
                        value = state.courses.size.toString(),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item { SectionTitle("Courses") }

            items(state.courses, key = { it.course.id }) { snap ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenCourse(snap.course.id) },
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Row(
                        Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(snap.course.code, fontWeight = FontWeight.SemiBold)
                            Text(snap.course.title, style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${snap.course.category.storageKey}" +
                                    if (snap.course.isExcludedFromGpa) " · Excluded" else "",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            val letter = snap.course.finalOverrideLetterGrade
                                ?: snap.projectedLetter
                            Text(
                                letter?.let { SpecialGrades.displayLabel(it).ifBlank { it } } ?: "—",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                snap.projectedPercent?.let { "${it.tabular(0)}%" }
                                    ?: "${snap.course.credits.tabular(0)} cr",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { showAdd = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text(stringResource(R.string.label_add_course))
                }
            }
        }
    }

    if (showEditBasics && semester != null) {
        com.uniphora.gradescoop.ui.components.SemesterBasicsDialog(
            title = stringResource(R.string.label_edit_semester),
            initial = com.uniphora.gradescoop.ui.components.SemesterBasicsDraft(
                yearOfStudy = semester.yearOfStudy,
                termLabel = SemesterChronology.detectTermLabel(semester),
                academicYear = semester.academicYear.ifBlank {
                    com.uniphora.gradescoop.domain.engine.GpaEngine.guessAcademicYear()
                },
                setAsCurrent = semester.isCurrent,
                studyPeriodStartMillis = semester.studyPeriodStartMillis,
                studyPeriodEndMillis = semester.studyPeriodEndMillis
            ),
            peerSemesters = state.peerSemesters,
            excludingSemesterId = semester.id,
            onDismiss = { showEditBasics = false },
            onSave = { draft ->
                viewModel.saveSemesterBasics(
                    yearOfStudy = draft.yearOfStudy,
                    termLabel = draft.termLabel,
                    academicYear = draft.academicYear,
                    setAsCurrent = draft.setAsCurrent,
                    studyPeriodStartMillis = draft.studyPeriodStartMillis,
                    studyPeriodEndMillis = draft.studyPeriodEndMillis
                )
                showEditBasics = false
            }
        )
    }

    if (showHeroLook && semester != null) {
        AlertDialog(
            onDismissRequest = { showHeroLook = false },
            title = { Text(stringResource(R.string.label_hero_look)) },
            text = {
                HeroAppearanceEditor(
                    title = semester.name,
                    colorHex = semester.heroBackgroundColorHex.orEmpty(),
                    imagePath = semester.heroBackgroundImagePath.orEmpty(),
                    onColorChange = {
                        viewModel.updateSemester { s ->
                            s.copy(heroBackgroundColorHex = it.trim().ifBlank { null })
                        }
                    },
                    onImageChange = {
                        viewModel.updateSemester { s ->
                            s.copy(heroBackgroundImagePath = it.trim().ifBlank { null })
                        }
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { showHeroLook = false }) { Text(stringResource(R.string.label_done)) }
            }
        )
    }

    if (showAdd) {
        AddCourseDialog(
            defaultCredits = state.profile.defaultCourseCredits,
            onDismiss = { showAdd = false },
            onSave = { code, title, credits ->
                viewModel.addCourse(code, title, credits)
                showAdd = false
            }
        )
    }

    if (showShare) {
        semesterShareData()?.let { data ->
            ShareExportSheet(
                title = "Share semester",
                subject = "Semester · ${data.semesterName}",
                fileName = "gradescoop_semester.png",
                payload = ShareCards.SharePayload(
                    eyebrow = data.academicYear,
                    title = data.semesterName,
                    metricLabel = "SGPA",
                    metricValue = data.sgpa,
                    lines = listOfNotNull(
                        data.locationLine.takeIf { it.isNotBlank() },
                        data.periodLine,
                        "${data.credits} · ${data.courseCount} courses"
                    )
                ),
                backgroundImagePath = semester?.heroBackgroundImagePath,
                onDismiss = { showShare = false }
            )
        }
    }

    if (showAbroad && semester != null) {
        var abroad by remember(semester.id) { mutableStateOf(semester.studiedAbroad) }
        var country by remember(semester.id) {
            mutableStateOf(semester.abroadCountryCode ?: state.profile.homeCountryCode)
        }
        var uni by remember(semester.id) {
            mutableStateOf(
                semester.abroadUniversityName
                    ?: if (semester.studiedAbroad) "" else state.profile.homeUniversityName
            )
        }
        AlertDialog(
            onDismissRequest = { showAbroad = false },
            title = { Text(stringResource(R.string.label_exchange_campus)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.label_studied_abroad), Modifier.weight(1f))
                        Switch(checked = abroad, onCheckedChange = { abroad = it })
                    }
                    if (abroad) {
                        Text(stringResource(R.string.label_country), style = MaterialTheme.typography.labelLarge)
                        OutlinedButton(
                            onClick = { pickCountry = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(CountryCatalog.label(country).ifBlank { "Choose country" })
                        }
                        OutlinedTextField(
                            value = uni,
                            onValueChange = { uni = it },
                            label = { Text(stringResource(R.string.label_university)) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateSemester {
                        it.copy(
                            studiedAbroad = abroad,
                            abroadCountryCode = if (abroad) country else null,
                            abroadUniversityName = if (abroad) uni.trim().ifBlank { null } else null
                        )
                    }
                    showAbroad = false
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { showAbroad = false }) { Text(stringResource(R.string.action_cancel)) } }
        )

        // Keep country draft in sync when picker selects while dialog open
        if (pickCountry) {
            CountryPickerSheet(
                selectedCode = country,
                onSelect = { country = it },
                onDismiss = { pickCountry = false }
            )
        }
    }

}
