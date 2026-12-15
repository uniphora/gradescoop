package com.uniphora.gradescoop.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uniphora.gradescoop.R
import com.uniphora.gradescoop.domain.engine.GpaEngine
import com.uniphora.gradescoop.domain.model.CourseGradeSnapshot
import com.uniphora.gradescoop.domain.model.Semester
import com.uniphora.gradescoop.domain.model.YearOfStudy
import com.uniphora.gradescoop.ui.components.HeroPanel
import com.uniphora.gradescoop.ui.components.MetricTile
import com.uniphora.gradescoop.ui.components.SectionTitle
import com.uniphora.gradescoop.ui.components.SemesterBasicsDialog
import com.uniphora.gradescoop.ui.components.SemesterBasicsDraft
import com.uniphora.gradescoop.ui.components.StatusPill
import com.uniphora.gradescoop.ui.components.tabular
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onOpenCourse: (Long) -> Unit,
    onOpenSemester: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val profile = state.profile
    val metrics = state.metrics
    var expandedPastIds by remember { mutableStateOf(setOf<Long>()) }
    var addSemesterId by remember { mutableStateOf<Long?>(null) }
    var showNewSemester by remember { mutableStateOf(false) }
    var newSemesterDraft by remember { mutableStateOf<SemesterBasicsDraft?>(null) }

    LaunchedEffect(showNewSemester) {
        if (!showNewSemester) {
            newSemesterDraft = null
            return@LaunchedEffect
        }
        val plan = runCatching { viewModel.previewNextSemesterPlan() }.getOrNull()
            ?: GpaEngine.planNextSemester(
                current = state.currentSemester,
                profileSemesterLabel = profile.currentSemesterLabel,
                profileYear = profile.currentYearOfStudy,
                existingCount = state.semesters.size,
                includeSummerAfterSem2 = profile.summerSemesterEnabled
            )
        newSemesterDraft = SemesterBasicsDraft(
            yearOfStudy = plan.yearOfStudy,
            termLabel = plan.semesterLabel,
            academicYear = plan.academicYear,
            setAsCurrent = true,
            studyPeriodStartMillis = null,
            studyPeriodEndMillis = null
        )
    }

    val creditProgress = if (profile.totalDegreeCredits > 0) {
        (state.takenCredits / profile.totalDegreeCredits).toFloat().coerceIn(0f, 1f)
    } else 0f
    val goalProgress = when {
        metrics.cgpa == null || profile.targetGraduationCgpa <= 0 -> 0f
        else -> (metrics.cgpa / profile.targetGraduationCgpa).toFloat().coerceIn(0f, 1f)
    }

    val currentSemesters = state.semesters.filter { it.isCurrent }
    val pastSemesters = state.semesters.filter { !it.isCurrent }

    // Parent home Scaffold already owns the bottom nav — do not re-apply
    // navigationBars insets here (that creates a blank strip above the bar).
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.app_name), fontWeight = FontWeight.Bold)
                        Text(
                            text = listOfNotNull(
                                profile.degreeTitle.takeIf { it.isNotBlank() },
                                state.currentSemester?.name
                            ).joinToString(" · ").ifBlank { stringResource(R.string.app_name) },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                com.uniphora.gradescoop.ui.mascot.GrayCompanionCard(
                    lines = state.grayLines,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                HeroPanel(
                    colorHex = profile.dashboardHeroColorHex,
                    imagePath = profile.dashboardHeroImagePath
                ) {
                    val onHero = LocalContentColor.current
                    Text(
                        text = stringResource(R.string.cgpa).uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = onHero.copy(alpha = 0.8f)
                    )
                    Text(
                        text = metrics.cgpa?.tabular() ?: "—",
                        style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = onHero
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(
                            R.string.dashboard_hero_credits,
                            state.takenCredits.tabular(0),
                            profile.totalDegreeCredits.tabular(0),
                            state.remainingCredits.tabular(0),
                            YearOfStudy.label(profile.currentYearOfStudy)
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = onHero
                    )
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { creditProgress },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = onHero.copy(alpha = 0.2f)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "${stringResource(R.string.target_cgpa)} ${profile.targetGraduationCgpa.tabular()} · ${profile.honoursLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = onHero.copy(alpha = 0.85f)
                    )
                    LinearProgressIndicator(
                        progress = { goalProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        color = MaterialTheme.colorScheme.tertiary,
                        trackColor = onHero.copy(alpha = 0.2f)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricTile(
                        label = stringResource(R.string.sgpa),
                        value = metrics.sgpa?.tabular() ?: "—",
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = stringResource(R.string.year_gpa),
                        value = metrics.yearGpa?.tabular() ?: "—",
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = stringResource(R.string.major_gpa),
                        value = metrics.majorGpa?.tabular() ?: "—",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (state.upcoming.isNotEmpty()) {
                item { SectionTitle(stringResource(R.string.upcoming)) }
                items(state.upcoming, key = { it.second.id }) { (course, assessment) ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenCourse(course.id) },
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Row(
                            Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Event,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                            Column(Modifier.weight(1f)) {
                                Text("${course.code} · ${assessment.name}", fontWeight = FontWeight.SemiBold)
                                val date = assessment.scheduledDateMillis?.let {
                                    SimpleDateFormat("EEE, MMM d · HH:mm", Locale.getDefault()).format(Date(it))
                                }.orEmpty()
                                Text(date, style = MaterialTheme.typography.bodySmall)
                            }
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item { SectionTitle("Current") }
            items(currentSemesters, key = { "cur-${it.id}" }) { semester ->
                SemesterBlock(
                    semester = semester,
                    courses = state.coursesBySemester[semester.id].orEmpty(),
                    expanded = true,
                    showExpandToggle = false,
                    onToggle = {},
                    onOpenSemester = { onOpenSemester(semester.id) },
                    onOpenCourse = onOpenCourse,
                    onAddCourse = { addSemesterId = semester.id }
                )
            }

            if (pastSemesters.isNotEmpty()) {
                item { SectionTitle("Past semesters") }
                items(pastSemesters, key = { "past-${it.id}" }) { semester ->
                    val expanded = semester.id in expandedPastIds
                    SemesterBlock(
                        semester = semester,
                        courses = state.coursesBySemester[semester.id].orEmpty(),
                        expanded = expanded,
                        showExpandToggle = true,
                        onToggle = {
                            expandedPastIds = if (expanded) {
                                expandedPastIds - semester.id
                            } else {
                                expandedPastIds + semester.id
                            }
                        },
                        onOpenSemester = { onOpenSemester(semester.id) },
                        onOpenCourse = onOpenCourse,
                        onAddCourse = { addSemesterId = semester.id }
                    )
                }
            }

            item {
                OutlinedButton(
                    onClick = { showNewSemester = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text(stringResource(R.string.label_new_semester))
                }
            }
        }
    }

    addSemesterId?.let { semesterId ->
        com.uniphora.gradescoop.ui.components.AddCourseDialog(
            defaultCredits = profile.defaultCourseCredits,
            onDismiss = { addSemesterId = null },
            onSave = { code, title, credits ->
                viewModel.addCourse(semesterId, code, title, credits)
                addSemesterId = null
            }
        )
    }

    if (showNewSemester) {
        newSemesterDraft?.let { draft ->
            SemesterBasicsDialog(
                title = stringResource(R.string.label_new_semester),
                initial = draft,
                peerSemesters = state.semesters,
                excludingSemesterId = null,
                showSetAsCurrent = true,
                confirmLabel = stringResource(R.string.action_add),
                onDismiss = { showNewSemester = false },
                onSave = { saved ->
                    viewModel.createSemester(
                        yearOfStudy = saved.yearOfStudy,
                        termLabel = saved.termLabel,
                        academicYear = saved.academicYear,
                        setAsCurrent = saved.setAsCurrent,
                        studyPeriodStartMillis = saved.studyPeriodStartMillis,
                        studyPeriodEndMillis = saved.studyPeriodEndMillis
                    )
                    showNewSemester = false
                }
            )
        }
    }
}

@Composable
private fun SemesterBlock(
    semester: Semester,
    courses: List<CourseGradeSnapshot>,
    expanded: Boolean,
    showExpandToggle: Boolean,
    onToggle: () -> Unit,
    onOpenSemester: () -> Unit,
    onOpenCourse: (Long) -> Unit,
    onAddCourse: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = if (semester.isCurrent) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        }
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenSemester)
                ) {
                    Text(semester.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${semester.academicYear} · ${courses.sumOf { it.course.credits }.tabular(0)} cr · ${courses.size} courses",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (semester.isCurrent) {
                    StatusPill("Current", emphasize = true)
                }
                IconButton(onClick = onOpenSemester) {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Open semester"
                    )
                }
                if (showExpandToggle) {
                    IconButton(onClick = onToggle) {
                        Icon(
                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (expanded) "Collapse" else "Expand"
                        )
                    }
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column {
                    Spacer(Modifier.height(10.dp))
                    if (courses.isEmpty()) {
                        Text(stringResource(R.string.no_courses))
                    } else {
                        courses.forEach { snap ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenCourse(snap.course.id) }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(snap.course.code, fontWeight = FontWeight.SemiBold)
                                    Text(snap.course.title, style = MaterialTheme.typography.bodySmall)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = snap.course.finalOverrideLetterGrade
                                            ?: snap.projectedLetter
                                            ?: "—",
                                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = when {
                                            snap.course.finalOverrideLetterGrade != null -> "${snap.course.credits.tabular(0)} cr"
                                            snap.projectedPercent != null -> "${snap.projectedPercent.tabular(0)}%"
                                            else -> "${snap.course.credits.tabular(0)} cr"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (expanded) {
                TextButton(onClick = onAddCourse) { Text(stringResource(R.string.label_add_course)) }
            }
        }
    }
}
