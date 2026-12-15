package com.uniphora.gradescoop.ui.course

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uniphora.gradescoop.R
import com.uniphora.gradescoop.domain.grading.CourseScaleCodec
import com.uniphora.gradescoop.domain.model.Assessment
import com.uniphora.gradescoop.domain.model.AssessmentType
import com.uniphora.gradescoop.domain.model.Course
import com.uniphora.gradescoop.domain.model.CourseCategory
import com.uniphora.gradescoop.domain.model.GradeThreshold
import com.uniphora.gradescoop.domain.model.GradingType
import com.uniphora.gradescoop.domain.model.SpecialGrades
import com.uniphora.gradescoop.ui.components.HeroAppearanceEditor
import com.uniphora.gradescoop.ui.components.HeroPanel
import com.uniphora.gradescoop.ui.components.MetricTile
import com.uniphora.gradescoop.ui.components.SectionTitle
import com.uniphora.gradescoop.ui.components.ShareExportSheet
import com.uniphora.gradescoop.ui.components.StatusPill
import com.uniphora.gradescoop.ui.components.WeightBar
import com.uniphora.gradescoop.ui.components.tabular
import com.uniphora.gradescoop.ui.util.ShareCards
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseDetailScreen(
    viewModel: CourseViewModel,
    initialAssessmentId: Long?,
    openScoreDialog: Boolean,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val tourStep by viewModel.onboardingTourStep.collectAsStateWithLifecycle()
    val course = state.course
    val mode = state.mode
    val snap = if (mode == CourseMode.WHAT_IF) state.whatIfSnapshot else state.snapshot
    var editing by remember { mutableStateOf<Assessment?>(null) }
    var scoreTarget by remember { mutableStateOf<Assessment?>(null) }
    var pendingReplace by remember { mutableStateOf<Pair<Long, Double>?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmClearScores by remember { mutableStateOf(false) }
    var confirmClearAssessments by remember { mutableStateOf(false) }
    var showShare by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(initialAssessmentId, openScoreDialog, state.assessments) {
        if (openScoreDialog && initialAssessmentId != null) {
            scoreTarget = state.assessments.find { it.id == initialAssessmentId }
            viewModel.setMode(CourseMode.LOG)
        }
    }

    LaunchedEffect(tourStep) {
        when (tourStep) {
            1 -> viewModel.setMode(CourseMode.EDIT)
            3 -> viewModel.setMode(CourseMode.WHAT_IF)
            5 -> { /* finish dialog */ }
        }
    }

    LaunchedEffect(tourStep, mode, course?.id, course?.gradingType, course?.finalOverrideLetterGrade) {
        if (tourStep != 1 || mode != CourseMode.EDIT || course == null) return@LaunchedEffect
        delay(400)
        // Scroll toward assessments / add button area
        var index = 1 // hero
        if (course.finalOverrideLetterGrade == null) index += 2
        index += 1 // identity editor
        if (course.gradingType == GradingType.LETTER) index += 1
        index += 1 // assessments title (+ weight bar item may shift; aim near end)
        listState.animateScrollToItem(index.coerceAtLeast(0))
    }

    LaunchedEffect(tourStep, state.assessments.size) {
        if (tourStep == 1 && state.assessments.isNotEmpty()) {
            viewModel.setOnboardingTourStep(2)
        }
    }

    LaunchedEffect(tourStep, mode) {
        if (tourStep == 2 && mode == CourseMode.WHAT_IF) {
            viewModel.setOnboardingTourStep(3)
        }
        if (tourStep == 4 && mode == CourseMode.LOG) {
            viewModel.setOnboardingTourStep(5)
        }
    }

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .padding(end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        Text(
                            course?.code ?: "Course",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            when (mode) {
                                CourseMode.LOG -> "Log"
                                CourseMode.EDIT -> "Edit"
                                CourseMode.WHAT_IF -> "What-If"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        IconButton(onClick = { showShare = true }) {
                            Icon(Icons.Default.Share, contentDescription = "Share")
                        }
                        Box(
                            Modifier.then(
                                if (tourStep == 2 || tourStep == 4) {
                                    Modifier.border(
                                        width = 3.dp,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        shape = MaterialTheme.shapes.medium
                                    )
                                } else {
                                    Modifier
                                }
                            )
                        ) {
                            IconButton(onClick = {
                                menuOpen = true
                            }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "More")
                            }
                            DropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                                offset = DpOffset(0.dp, 0.dp)
                            ) {
                                CourseMode.entries.forEach { entry ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                when (entry) {
                                                    CourseMode.LOG -> "Log mode"
                                                    CourseMode.EDIT -> "Edit mode"
                                                    CourseMode.WHAT_IF -> "What-If mode"
                                                }
                                            )
                                        },
                                        leadingIcon = {
                                            if (mode == entry) Icon(Icons.Default.Check, null)
                                        },
                                        onClick = {
                                            viewModel.setMode(entry)
                                            menuOpen = false
                                            when {
                                                tourStep == 2 && entry == CourseMode.WHAT_IF ->
                                                    viewModel.setOnboardingTourStep(3)
                                                tourStep == 4 && entry == CourseMode.LOG ->
                                                    viewModel.setOnboardingTourStep(5)
                                            }
                                        }
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.label_clear_scores)) },
                                    onClick = {
                                        menuOpen = false
                                        confirmClearScores = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.label_clear_assessments)) },
                                    onClick = {
                                        menuOpen = false
                                        confirmClearAssessments = true
                                    }
                                )
                            }
                        }
                    }
                    if (!course?.title.isNullOrBlank()) {
                        Text(
                            course.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                        )
                    }
                }
            }
        },
    ) { padding ->
        if (course == null || snap == null) {
            Text(stringResource(R.string.label_loading), modifier = Modifier.padding(padding).padding(20.dp))
            return@Scaffold
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                val isFinal = course.finalOverrideLetterGrade != null
                HeroPanel(
                    colorHex = course.heroBackgroundColorHex,
                    imagePath = course.heroBackgroundImagePath
                ) {
                    val onHero = LocalContentColor.current
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column {
                            Text(
                                stringResource(
                                    if (isFinal) R.string.final_letter else R.string.projected_letter
                                ).uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                color = onHero.copy(alpha = 0.8f)
                            )
                            Text(
                                snap.projectedLetter?.let { SpecialGrades.displayLabel(it).ifBlank { it } } ?: "—",
                                style = MaterialTheme.typography.displayLarge,
                                fontWeight = FontWeight.Bold,
                                color = onHero
                            )
                            if (!isFinal) {
                                Text(
                                    snap.projectedPercent?.let { "${it.tabular(1)}%" } ?: "—",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = onHero
                                )
                            }
                        }
                        StatusPill(
                            text = if (isFinal) {
                                stringResource(R.string.course_done)
                            } else {
                                "Target ${SpecialGrades.displayLabel(course.targetLetterGrade).ifBlank { course.targetLetterGrade }}"
                            },
                            emphasize = isFinal || snap.targetLockedIn
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        buildString {
                            append("${course.credits} cr · ${course.category.storageKey}")
                            if (course.isExcludedFromGpa) append(" · Excluded from GPA")
                        },
                        color = onHero.copy(alpha = 0.85f)
                    )
                }
            }

            if (course.finalOverrideLetterGrade == null) {
                item {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            label = stringResource(R.string.current_average),
                            value = snap.currentAveragePercent?.let { "${it.tabular(1)}%" } ?: "—",
                            supporting = "${snap.gradedWeight.tabular(0)}% graded",
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = stringResource(R.string.points_banked),
                            value = snap.pointsBankedPercent?.let { it.tabular(1) } ?: "—",
                            supporting = snap.pointsBankedPercent?.let { banked ->
                                val letter = when (course.gradingType) {
                                    GradingType.PASS_FAIL -> when {
                                        banked >= 80.0 -> SpecialGrades.displayLabel(SpecialGrades.DISTINCTION)
                                        banked >= 50.0 -> SpecialGrades.displayLabel(SpecialGrades.PASS)
                                        else -> SpecialGrades.displayLabel(SpecialGrades.FAIL)
                                    }
                                    else -> com.uniphora.gradescoop.domain.engine.GpaEngine
                                        .letterForPercent(banked, state.effectiveThresholds)
                                        ?.letter
                                        ?: "—"
                                }
                                "of 100 ($letter)"
                            } ?: "of 100",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = when {
                            snap.targetLockedIn -> MaterialTheme.colorScheme.primaryContainer
                            snap.targetImpossible -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.secondaryContainer
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            com.uniphora.gradescoop.ui.mascot.GrayTipLeading()
                            Text(
                                whatINeedMessageComposable(course, snap),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            if (mode == CourseMode.EDIT) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CourseIdentityEditor(
                                course = course,
                                onSave = viewModel::updateIdentity
                            )
                            Text(stringResource(R.string.label_category), style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CourseCategory.entries.forEach { cat ->
                                    FilterChip(
                                        selected = course.category == cat,
                                        onClick = { viewModel.setCategory(cat) },
                                        label = { Text(cat.storageKey) }
                                    )
                                }
                            }
                            Text(stringResource(R.string.label_grading), style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                GradingType.entries.forEach { type ->
                                    FilterChip(
                                        selected = course.gradingType == type,
                                        onClick = { viewModel.setGradingType(type) },
                                        label = { Text(type.storageKey) }
                                    )
                                }
                            }
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(stringResource(R.string.label_exclude_gpa), style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "Credits still count toward degree progress",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = course.isExcludedFromGpa,
                                    onCheckedChange = viewModel::setExcludedFromGpa
                                )
                            }
                            Text(stringResource(R.string.label_target), style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (course.gradingType == GradingType.PASS_FAIL) {
                                    SpecialGrades.passFailOutcomes.forEach { outcome ->
                                        FilterChip(
                                            selected = course.targetLetterGrade == outcome,
                                            onClick = { viewModel.setTargetLetter(outcome) },
                                            label = { Text(SpecialGrades.displayLabel(outcome)) }
                                        )
                                    }
                                } else {
                                    state.effectiveThresholds.forEach { t ->
                                        FilterChip(
                                            selected = course.targetLetterGrade == t.letter,
                                            onClick = { viewModel.setTargetLetter(t.letter) },
                                            label = { Text(t.letter) }
                                        )
                                    }
                                }
                            }
                            Text(stringResource(R.string.label_final_grade), style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = course.finalOverrideLetterGrade == null,
                                    onClick = { viewModel.setFinalOverride(null) },
                                    label = { Text(stringResource(R.string.label_in_progress)) }
                                )
                                if (course.gradingType == GradingType.PASS_FAIL) {
                                    SpecialGrades.passFailOutcomes.forEach { outcome ->
                                        FilterChip(
                                            selected = course.finalOverrideLetterGrade == outcome,
                                            onClick = { viewModel.setFinalOverride(outcome) },
                                            label = { Text(SpecialGrades.displayLabel(outcome)) }
                                        )
                                    }
                                } else {
                                    state.effectiveThresholds.forEach { t ->
                                        FilterChip(
                                            selected = course.finalOverrideLetterGrade == t.letter,
                                            onClick = { viewModel.setFinalOverride(t.letter) },
                                            label = { Text(t.letter) }
                                        )
                                    }
                                    listOf(
                                        SpecialGrades.PASS,
                                        SpecialGrades.IN_PROGRESS,
                                        SpecialGrades.EXEMPT,
                                        SpecialGrades.AUDIT
                                    ).forEach { special ->
                                        FilterChip(
                                            selected = course.finalOverrideLetterGrade == special,
                                            onClick = { viewModel.setFinalOverride(special) },
                                            label = { Text(SpecialGrades.displayLabel(special)) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (course.gradingType == GradingType.LETTER) {
                    item {
                        GradeScaleEditor(
                            usingCustom = course.customThresholds != null,
                            thresholds = state.effectiveThresholds,
                            onEnableCustom = viewModel::enableCustomScale,
                            onResetDefault = viewModel::resetScaleToDefault,
                            onChange = viewModel::updateCustomThresholds
                        )
                    }
                }
            }

            if (mode == CourseMode.WHAT_IF) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = viewModel::resetWhatIf) {
                            Text(stringResource(R.string.action_reset))
                        }
                        Button(onClick = viewModel::applyWhatIfToReal) {
                            Text(stringResource(R.string.action_apply_real))
                        }
                    }
                }
            }

            item { SectionTitle(stringResource(R.string.label_assessments)) }

            if (mode == CourseMode.EDIT) {
                item {
                    WeightBar(allocated = snap.allocatedWeight)
                }
            }

            item {
                AssessmentTreeSection(
                    assessments = state.assessments,
                    mode = mode,
                    whatIfScores = state.whatIfScores,
                    whatIfPinnedIds = state.whatIfPinnedIds,
                    highlightAddAssessment = tourStep == 1 && state.assessments.isEmpty(),
                    highlightFirstSlider = tourStep == 3,
                    onLog = { scoreTarget = it },
                    onEdit = { editing = it },
                    onDelete = viewModel::deleteAssessment,
                    onAddChild = { parentId ->
                        val siblings = state.assessments.count { it.parentId == parentId }
                        val parent = parentId?.let { id -> state.assessments.find { it.id == id } }
                        editing = Assessment(
                            courseId = course.id,
                            parentId = parentId,
                            name = "",
                            type = parent?.type ?: AssessmentType.ASSIGNMENT,
                            weightPercent = 0.0,
                            maxScore = 100.0,
                            sortOrder = siblings
                        )
                    },
                    onWhatIfChange = { id, score -> viewModel.setWhatIfScore(id, score) },
                    onWhatIfChangeFinished = {
                        if (tourStep == 3) viewModel.setOnboardingTourStep(4)
                    },
                    onEvenlySplit = viewModel::evenlySplitChildren
                )
            }

            if (mode == CourseMode.EDIT) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        HeroAppearanceEditor(
                            colorHex = course.heroBackgroundColorHex.orEmpty(),
                            imagePath = course.heroBackgroundImagePath.orEmpty(),
                            onColorChange = { viewModel.setHeroAppearance(it, course.heroBackgroundImagePath) },
                            onImageChange = { viewModel.setHeroAppearance(course.heroBackgroundColorHex, it) },
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
        }
    }

    scoreTarget?.let { assessment ->
        var scoreText by remember(assessment.id) {
            mutableStateOf(assessment.earnedScore?.toString().orEmpty())
        }
        AlertDialog(
            onDismissRequest = { scoreTarget = null },
            title = { Text(assessment.name.ifBlank { stringResource(R.string.label_log_score) }) },
            text = {
                OutlinedTextField(
                    value = scoreText,
                    onValueChange = {
                        scoreText = com.uniphora.gradescoop.ui.util.NumericInputs.decimal(
                            it,
                            maxIntegerDigits = 5,
                            maxFractionDigits = 2
                        )
                    },
                    label = { Text(stringResource(R.string.label_score)) },
                    placeholder = { Text(stringResource(R.string.label_score_out_of, assessment.maxScore.tabular(0))) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val earned = scoreText.toDoubleOrNull()
                    when (
                        val result = viewModel.logScore(assessment.id, earned, forceReplace = false)
                    ) {
                        is ScoreApplyResult.NeedsConfirm -> {
                            pendingReplace = result.assessmentId to result.targetPercent
                            scoreTarget = null
                        }
                        ScoreApplyResult.Applied -> scoreTarget = null
                    }
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = { scoreTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    pendingReplace?.let { (assessmentId, targetPercent) ->
        AlertDialog(
            onDismissRequest = { pendingReplace = null },
            title = { Text(stringResource(R.string.label_update_subs_title)) },
            text = {
                Text(
                    "All sub-assessments already have scores. " +
                        "Replace them so they average ${"%.1f".format(targetPercent)}%, or keep them and reject this change?"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (mode == CourseMode.WHAT_IF) {
                        viewModel.setWhatIfParentPercent(assessmentId, targetPercent, forceReplace = true)
                    } else {
                        val parent = state.assessments.find { it.id == assessmentId }
                        val earned = parent?.let { targetPercent / 100.0 * it.maxScore }
                        viewModel.logScore(assessmentId, earned, forceReplace = true)
                    }
                    pendingReplace = null
                }) { Text(stringResource(R.string.label_update_subs)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingReplace = null }) { Text(stringResource(R.string.label_reject)) }
            }
        )
    }

    editing?.let { assessment ->
        val parentType = assessment.parentId?.let { pid ->
            state.assessments.find { it.id == pid }?.type
        }
        AssessmentEditorDialog(
            assessment = assessment,
            parentType = parentType,
            onDismiss = { editing = null },
            onSave = {
                viewModel.saveAssessment(it)
                editing = null
            }
        )
    }

    if (confirmClearScores) {
        AlertDialog(
            onDismissRequest = { confirmClearScores = false },
            title = { Text(stringResource(R.string.label_clear_scores_title)) },
            text = { Text(stringResource(R.string.label_clear_scores_body)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearScores()
                    confirmClearScores = false
                }) { Text(stringResource(R.string.label_clear)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearScores = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (confirmClearAssessments) {
        AlertDialog(
            onDismissRequest = { confirmClearAssessments = false },
            title = { Text(stringResource(R.string.label_clear_assessments_title)) },
            text = { Text(stringResource(R.string.label_clear_assessments_body)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearAssessments()
                    confirmClearAssessments = false
                }) { Text(stringResource(R.string.label_clear)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAssessments = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showShare) {
        val shareCourse = state.course
        val shareSnap = if (state.mode == CourseMode.WHAT_IF) state.whatIfSnapshot else state.snapshot
        if (shareCourse != null && shareSnap != null) {
            val isFinal = shareCourse.finalOverrideLetterGrade != null
            val letter = shareSnap.projectedLetter?.let { SpecialGrades.displayLabel(it).ifBlank { it } } ?: "—"
            ShareExportSheet(
                title = "Share course",
                subject = "${shareCourse.code} · $letter",
                fileName = "gradescoop_course.png",
                payload = ShareCards.SharePayload(
                    eyebrow = shareCourse.code,
                    title = shareCourse.title.ifBlank { shareCourse.code },
                    metricLabel = if (isFinal) "Final" else "Projected",
                    metricValue = letter,
                    lines = listOfNotNull(
                        shareSnap.projectedPercent?.let { "${it.tabular(1)}%" },
                        "${shareCourse.credits.tabular(0)} cr · ${shareCourse.category.storageKey}",
                        shareSnap.pointsBankedPercent?.let { "Banked ${it.tabular(1)} / 100" }
                    )
                ),
                backgroundImagePath = shareCourse.heroBackgroundImagePath,
                onDismiss = { showShare = false }
            )
        }
    }

    // Tips only — real controls are highlighted with a border (no fake clones).
    if (tourStep == 1 && state.assessments.isEmpty()) {
        TourTipCard(
            title = stringResource(R.string.onboarding_add_assessment_tip),
            body = null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 16.dp, end = 16.dp, bottom = 56.dp)
                .zIndex(8f)
        )
    }

    if (tourStep == 2 && !menuOpen) {
        TourTipCard(
            title = stringResource(R.string.onboarding_what_if_tip),
            body = stringResource(R.string.onboarding_what_if_tip_body),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 56.dp, end = 12.dp)
                .zIndex(8f)
        )
    }

    if (tourStep == 3) {
        TourTipCard(
            title = stringResource(R.string.onboarding_slider_tip),
            body = stringResource(R.string.onboarding_slider_tip_body),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 16.dp, end = 16.dp, bottom = 56.dp)
                .zIndex(8f)
        )
    }

    if (tourStep == 4 && !menuOpen) {
        TourTipCard(
            title = stringResource(R.string.onboarding_log_mode_tip),
            body = stringResource(R.string.onboarding_log_mode_tip_body),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 56.dp, end = 12.dp)
                .zIndex(8f)
        )
    }

    if (tourStep == 5) {
        AlertDialog(
            onDismissRequest = { viewModel.setOnboardingTourStep(0) },
            icon = { com.uniphora.gradescoop.ui.mascot.GrayTipLeading() },
            title = { Text(stringResource(R.string.onboarding_explore_title)) },
            text = { Text(stringResource(R.string.onboarding_explore_body)) },
            confirmButton = {
                TextButton(onClick = { viewModel.setOnboardingTourStep(0) }) {
                    Text(stringResource(R.string.onboarding_got_it))
                }
            }
        )
    }

    } // Box
}

@Composable
private fun CourseIdentityEditor(
    course: Course,
    onSave: (String, String) -> Unit
) {
    var code by remember(course.id, course.code) { mutableStateOf(course.code) }
    var title by remember(course.id, course.title) { mutableStateOf(course.title) }
    val dirty = code.trim().uppercase() != course.code || title.trim() != course.title
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                label = { Text(stringResource(R.string.label_code)) },
                modifier = Modifier.weight(0.4f),
                singleLine = true
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.label_name)) },
                modifier = Modifier.weight(0.6f),
                singleLine = true
            )
        }
        if (dirty) {
            Button(
                onClick = { onSave(code, title) },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.action_save)) }
        }
    }
}

@Composable
private fun GradeScaleEditor(
    usingCustom: Boolean,
    thresholds: List<GradeThreshold>,
    onEnableCustom: () -> Unit,
    onResetDefault: () -> Unit,
    onChange: (List<GradeThreshold>) -> Unit
) {
    val scaleLabel = if (CourseScaleCodec.maxGradePoints(thresholds) >= 4.25) "4.3" else "4.0"
    val chartSubtitle = if (usingCustom) {
        stringResource(R.string.label_custom_chart)
    } else {
        stringResource(R.string.label_default_chart_scale, scaleLabel)
    }
    var draftMins by remember(usingCustom, thresholds) {
        mutableStateOf(thresholds.map { it.minPercent.tabular(0) })
    }
    var draftPts by remember(usingCustom, thresholds) {
        mutableStateOf(thresholds.map { it.gradePoints.tabular(1) })
    }

    var expanded by remember { mutableStateOf(false) }

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.label_grade_chart), fontWeight = FontWeight.SemiBold)
                    Text(
                        chartSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (usingCustom) {
                    TextButton(onClick = onResetDefault) { Text(stringResource(R.string.action_reset)) }
                } else {
                    TextButton(onClick = onEnableCustom) { Text(stringResource(R.string.label_customize)) }
                }
            }

            Row(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.label_letter), Modifier.weight(0.7f), style = MaterialTheme.typography.labelMedium)
                Text(stringResource(R.string.label_min_pct), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                Text(stringResource(R.string.label_gpa_points), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
            }

            thresholds.forEachIndexed { index, row ->
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(row.letter, Modifier.weight(0.7f), fontWeight = FontWeight.SemiBold)
                    if (usingCustom) {
                        OutlinedTextField(
                            value = draftMins.getOrElse(index) { row.minPercent.tabular(0) },
                            onValueChange = { value ->
                                val filtered = com.uniphora.gradescoop.ui.util.NumericInputs.decimal(
                                    value,
                                    maxIntegerDigits = 3,
                                    maxFractionDigits = 1
                                )
                                draftMins = draftMins.toMutableList().also {
                                    if (index < it.size) it[index] = filtered else it.add(filtered)
                                }
                            },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                            )
                        )
                        OutlinedTextField(
                            value = draftPts.getOrElse(index) { row.gradePoints.tabular(1) },
                            onValueChange = { value ->
                                val filtered = com.uniphora.gradescoop.ui.util.NumericInputs.decimal(
                                    value,
                                    maxIntegerDigits = 1,
                                    maxFractionDigits = 2
                                )
                                draftPts = draftPts.toMutableList().also {
                                    if (index < it.size) it[index] = filtered else it.add(filtered)
                                }
                            },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                            )
                        )
                    } else {
                        Text(row.minPercent.tabular(0), Modifier.weight(1f))
                        Text(row.gradePoints.tabular(1), Modifier.weight(1f))
                    }
                }
            }

            if (usingCustom) {
                Button(
                    onClick = {
                        val updated = thresholds.mapIndexed { index, row ->
                            row.copy(
                                minPercent = draftMins.getOrNull(index)?.toDoubleOrNull() ?: row.minPercent,
                                gradePoints = draftPts.getOrNull(index)?.toDoubleOrNull() ?: row.gradePoints
                            )
                        }
                        onChange(updated)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.label_save_grade_chart))
                }
            }
                }
            }
        }
    }
}


@Composable
private fun BoxScope.TourTipCard(
    title: String,
    body: String?,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
        shadowElevation = 12.dp,
        tonalElevation = 4.dp,
        modifier = modifier.widthIn(max = 320.dp)
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                com.uniphora.gradescoop.ui.mascot.GrayTipLeading()
                Text(
                    title,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            if (body != null) {
                Text(
                    body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f)
                )
            }
            if (onDismiss != null) {
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text(stringResource(R.string.onboarding_got_it))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AssessmentEditorDialog(
    assessment: Assessment,
    parentType: AssessmentType? = null,
    onDismiss: () -> Unit,
    onSave: (Assessment) -> Unit
) {
    val isNested = assessment.parentId != null
    val fresh = assessment.name.isBlank() && assessment.weightPercent == 0.0
    var name by remember { mutableStateOf(assessment.name) }
    var weight by remember { mutableStateOf(if (fresh) "" else assessment.weightPercent.toString()) }
    var maxScore by remember { mutableStateOf(if (fresh) "" else assessment.maxScore.toString()) }
    var type by remember {
        mutableStateOf(if (isNested) (parentType ?: assessment.type) else assessment.type)
    }
    var reminder by remember { mutableStateOf(assessment.reminderEnabled) }
    var offset by remember { mutableStateOf(assessment.reminderOffsetHours.toString()) }
    var scheduled by remember { mutableStateOf(assessment.scheduledDateMillis) }
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (isNested) R.string.label_edit_sub_assessment else R.string.label_edit_assessment
                )
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.label_name)) },
                    placeholder = { Text(stringResource(R.string.hint_assessment_name)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = weight,
                        onValueChange = {
                            weight = com.uniphora.gradescoop.ui.util.NumericInputs.decimal(
                                it,
                                maxIntegerDigits = 3,
                                maxFractionDigits = 2
                            )
                        },
                        label = {
                            Text(
                                stringResource(
                                    if (isNested) R.string.label_weight_of_parent
                                    else R.string.label_weight_pct
                                )
                            )
                        },
                        placeholder = { Text(stringResource(R.string.hint_weight)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                        )
                    )
                    OutlinedTextField(
                        value = maxScore,
                        onValueChange = {
                            maxScore = com.uniphora.gradescoop.ui.util.NumericInputs.decimal(
                                it,
                                maxIntegerDigits = 5,
                                maxFractionDigits = 2
                            )
                        },
                        label = { Text(stringResource(R.string.label_full_mark)) },
                        placeholder = { Text(stringResource(R.string.hint_full_mark)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                        )
                    )
                }
                if (!isNested) {
                    var typeMenuOpen by remember { mutableStateOf(false) }
                    // Icon sits beside the field (not as leadingIcon) so selected text isn't clipped.
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            type.listIcon(),
                            contentDescription = type.listIconLabel(),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                        ExposedDropdownMenuBox(
                            expanded = typeMenuOpen,
                            onExpandedChange = { typeMenuOpen = it },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = type.storageKey,
                                onValueChange = {},
                                readOnly = true,
                                singleLine = true,
                                label = { Text(stringResource(R.string.label_type)) },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeMenuOpen)
                                },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = typeMenuOpen,
                                onDismissRequest = { typeMenuOpen = false }
                            ) {
                                AssessmentType.entries.forEach { t ->
                                    DropdownMenuItem(
                                        text = { Text(t.storageKey) },
                                        leadingIcon = {
                                            Icon(t.listIcon(), contentDescription = null)
                                        },
                                        onClick = {
                                            type = t
                                            typeMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                OutlinedButton(onClick = { showDate = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(scheduled?.let { "Scheduled ✓" } ?: "Set date & time")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.label_remind_grade), modifier = Modifier.weight(1f))
                    Switch(checked = reminder, onCheckedChange = { reminder = it })
                }
                if (reminder) {
                    OutlinedTextField(
                        value = offset,
                        onValueChange = {
                            offset = com.uniphora.gradescoop.ui.util.NumericInputs.digits(it, maxLen = 3)
                        },
                        label = { Text(stringResource(R.string.label_reminder_offset)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                        )
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    assessment.copy(
                        name = name.trim(),
                        weightPercent = weight.toDoubleOrNull()
                            ?: assessment.weightPercent.takeIf { it > 0 }
                            ?: 10.0,
                        maxScore = maxScore.toDoubleOrNull()?.takeIf { it > 0 }
                            ?: assessment.maxScore.takeIf { it > 0 }
                            ?: 100.0,
                        type = if (isNested) (parentType ?: assessment.type) else type,
                        scheduledDateMillis = scheduled,
                        reminderEnabled = reminder,
                        reminderOffsetHours = offset.toIntOrNull() ?: 2
                    )
                )
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )

    if (showDate) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = scheduled ?: System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    scheduled = dateState.selectedDateMillis
                    showDate = false
                    showTime = true
                }) { Text(stringResource(R.string.label_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDate = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        ) { DatePicker(state = dateState) }
    }

    if (showTime) {
        val cal = Calendar.getInstance().apply { timeInMillis = scheduled ?: System.currentTimeMillis() }
        val timeState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE)
        )
        AlertDialog(
            onDismissRequest = { showTime = false },
            confirmButton = {
                TextButton(onClick = {
                    val base = Calendar.getInstance().apply {
                        timeInMillis = scheduled ?: System.currentTimeMillis()
                        set(Calendar.HOUR_OF_DAY, timeState.hour)
                        set(Calendar.MINUTE, timeState.minute)
                        set(Calendar.SECOND, 0)
                    }
                    scheduled = base.timeInMillis
                    showTime = false
                }) { Text(stringResource(R.string.label_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showTime = false }) { Text(stringResource(R.string.action_cancel)) }
            },
            text = { TimePicker(state = timeState) }
        )
    }
}
