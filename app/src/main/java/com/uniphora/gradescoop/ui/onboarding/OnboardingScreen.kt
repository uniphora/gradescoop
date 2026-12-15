package com.uniphora.gradescoop.ui.onboarding

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.zIndex
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uniphora.gradescoop.GradeScoopApp
import com.uniphora.gradescoop.R
import com.uniphora.gradescoop.data.media.ImageBeautyScorer
import com.uniphora.gradescoop.domain.model.CountryCatalog
import com.uniphora.gradescoop.domain.model.HkCampuses
import com.uniphora.gradescoop.ui.components.AddCourseDialog
import com.uniphora.gradescoop.ui.components.CountryPickerSheet
import com.uniphora.gradescoop.ui.gallery.rememberPhotoChooseHandler
import com.uniphora.gradescoop.ui.mascot.GrayCompanionCard
import com.uniphora.gradescoop.ui.mascot.GrayGreetingSplash
import com.uniphora.gradescoop.ui.mascot.GrayTipLeading
import java.io.File

private const val STEP_COUNT = 6
private const val LAST_STEP = STEP_COUNT - 1

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    onFinished: () -> Unit,
    onOpenCourseTour: (courseId: Long) -> Unit
) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    // Survives locale-driven Activity recreate so Gray splash does not replay.
    var showGreeting by rememberSaveable { mutableStateOf(true) }
    var showAddCourse by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val chooseCampusPhoto = rememberPhotoChooseHandler(
        galleryTitle = context.getString(R.string.label_campus_photo_gallery),
        onSavedPath = { path ->
            viewModel.update { it.copy(campusHeroImagePath = path) }
        }
    )

    Box(Modifier.fillMaxSize()) {
        Scaffold { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 20.dp)
                    .padding(top = 8.dp, bottom = 16.dp)
            ) {
                LinearProgressIndicator(
                    progress = { (state.step + 1) / STEP_COUNT.toFloat() },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))

                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    GrayGuide(
                        line = when {
                            state.step == LAST_STEP && state.checklistCourseDone ->
                                stringResource(R.string.onboarding_gray_checklist_next)
                            state.step == 0 ->
                                stringResource(R.string.onboarding_gray_name_lang)
                            else -> grayLineForStep(state.step)
                        }
                    )
                    Spacer(Modifier.height(16.dp))
                    when (state.step) {
                        0 -> StepName(state, viewModel)
                        1 -> StepUniversity(state, viewModel, onPickCampusPhoto = chooseCampusPhoto)
                        2 -> StepYearSemester(state, viewModel)
                        3 -> StepCredits(state, viewModel)
                        4 -> StepGrading(state, viewModel)
                        else -> StepChecklist(
                            state = state,
                            vm = viewModel,
                            onOpenCourseTour = onOpenCourseTour,
                            onRequestCreateCourse = { showAddCourse = true }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when {
                        state.step == 0 -> {
                            TextButton(
                                onClick = { viewModel.skip(onFinished) },
                                enabled = !state.busy
                            ) { Text(stringResource(R.string.onboarding_skip)) }
                        }
                        state.step < LAST_STEP -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                OutlinedButton(
                                    onClick = viewModel::back,
                                    enabled = !state.busy
                                ) { Text(stringResource(R.string.action_back)) }
                                TextButton(
                                    onClick = { viewModel.skip(onFinished) },
                                    enabled = !state.busy
                                ) { Text(stringResource(R.string.onboarding_skip)) }
                            }
                        }
                        else -> {
                            OutlinedButton(
                                onClick = viewModel::back,
                                enabled = !state.busy && !state.checklistCourseDone
                            ) { Text(stringResource(R.string.action_back)) }
                        }
                    }

                    when {
                        state.step < LAST_STEP -> {
                            Button(
                                onClick = viewModel::next,
                                enabled = !state.busy
                            ) { Text(stringResource(R.string.action_next)) }
                        }
                        !state.checklistCourseDone -> {
                            Button(
                                onClick = { showAddCourse = true },
                                enabled = !state.busy
                            ) { Text(stringResource(R.string.onboarding_start_course)) }
                        }
                        else -> {
                            Button(
                                onClick = { viewModel.openCreatedCourseForWeights(onOpenCourseTour) },
                                enabled = !state.busy
                            ) { Text(stringResource(R.string.onboarding_open_assessments)) }
                        }
                    }
                }
            }
        }

        if (showGreeting) {
            GrayGreetingSplash(
                onFinished = { showGreeting = false },
                autoPlay = true,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(2f)
            )
        }
    }

    if (showAddCourse) {
        AddCourseDialog(
            defaultCredits = state.defaultCredits.toDoubleOrNull() ?: 6.0,
            onDismiss = { showAddCourse = false },
            onSave = { code, title, credits ->
                showAddCourse = false
                viewModel.createFirstCourse(code, title, credits)
            }
        )
    }
}

@Composable
private fun grayLineForStep(step: Int): String = when (step) {
    0 -> stringResource(R.string.onboarding_gray_name_lang)
    1 -> stringResource(R.string.onboarding_gray_uni)
    2 -> stringResource(R.string.onboarding_gray_year)
    3 -> stringResource(R.string.onboarding_gray_credits)
    4 -> stringResource(R.string.onboarding_gray_grading)
    else -> stringResource(R.string.onboarding_gray_checklist)
}

@Composable
private fun GrayGuide(line: String) {
    GrayCompanionCard(lines = listOf(line))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StepName(
    state: OnboardingUiState,
    vm: OnboardingViewModel
) {
    Text(stringResource(R.string.onboarding_welcome_title), style = MaterialTheme.typography.headlineMedium)
    Text(
        stringResource(R.string.label_what_call_you),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(16.dp))
    OutlinedTextField(
        value = state.userName,
        onValueChange = { vm.update { s -> s.copy(userName = it) } },
        label = { Text(stringResource(R.string.label_nickname)) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = state.degreeTitle,
        onValueChange = { vm.update { s -> s.copy(degreeTitle = it) } },
        label = { Text(stringResource(R.string.label_degree_optional)) },
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(16.dp))
    val context = LocalContext.current
    var langMenuOpen by remember { mutableStateOf(false) }
    val langOptions = listOf(
        "en" to stringResource(R.string.settings_language_en),
        "zh-HK" to stringResource(R.string.settings_language_zh),
        "ko" to stringResource(R.string.settings_language_ko),
        "ja" to stringResource(R.string.settings_language_ja)
    )
    val selectedLabel = langOptions.firstOrNull { it.first == state.languageTag }?.second
        ?: stringResource(R.string.settings_language_en)
    ExposedDropdownMenuBox(
        expanded = langMenuOpen,
        onExpandedChange = { langMenuOpen = it }
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(stringResource(R.string.settings_language)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = langMenuOpen) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(
            expanded = langMenuOpen,
            onDismissRequest = { langMenuOpen = false }
        ) {
            langOptions.forEach { (tag, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        vm.update { it.copy(languageTag = tag) }
                        (context.applicationContext as GradeScoopApp).setAppLocales(tag)
                        langMenuOpen = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StepUniversity(
    state: OnboardingUiState,
    vm: OnboardingViewModel,
    onPickCampusPhoto: () -> Unit
) {
    var campusMenuOpen by remember { mutableStateOf(false) }
    var pickCountry by remember { mutableStateOf(false) }

    Text(stringResource(R.string.label_your_university), style = MaterialTheme.typography.headlineMedium)
    Text(
        stringResource(R.string.label_pick_campus_hint),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(16.dp))

    ExposedDropdownMenuBox(
        expanded = campusMenuOpen,
        onExpandedChange = { campusMenuOpen = it }
    ) {
        OutlinedTextField(
            value = state.homeCampusSelection,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.label_university)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = campusMenuOpen) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(
            expanded = campusMenuOpen,
            onDismissRequest = { campusMenuOpen = false }
        ) {
            HkCampuses.dropdownOptions.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        vm.update { s ->
                            if (option == HkCampuses.OTHER) {
                                s.copy(homeCampusSelection = option)
                            } else {
                                s.copy(
                                    homeCampusSelection = option,
                                    homeCountryCode = "HK",
                                    homeCampusCustom = ""
                                )
                            }
                        }
                        campusMenuOpen = false
                    }
                )
            }
        }
    }

    if (state.homeCampusSelection == HkCampuses.OTHER) {
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.label_country), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = { pickCountry = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                CountryCatalog.label(state.homeCountryCode)
                    .ifBlank { stringResource(R.string.label_choose_country) }
            )
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = state.homeCampusCustom,
            onValueChange = { vm.update { s -> s.copy(homeCampusCustom = it) } },
            label = { Text(stringResource(R.string.label_university_name)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
    }

    Spacer(Modifier.height(20.dp))
    Text(stringResource(R.string.label_campus_photo), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(4.dp))
    Text(
        stringResource(R.string.label_campus_photo_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(8.dp))
    if (state.campusHeroImagePath.isNotBlank()) {
        val preview = remember(state.campusHeroImagePath) {
            runCatching { BitmapFactory.decodeFile(File(state.campusHeroImagePath).absolutePath) }.getOrNull()
        }
        preview?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = stringResource(R.string.label_campus_photo_gallery),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(ImageBeautyScorer.HERO_ASPECT)
                    .clip(RoundedCornerShape(16.dp))
            )
            Spacer(Modifier.height(8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onPickCampusPhoto, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.label_change_photo))
            }
            TextButton(onClick = { vm.update { it.copy(campusHeroImagePath = "") } }) {
                Text(stringResource(R.string.label_remove))
            }
        }
    } else {
        OutlinedButton(onClick = onPickCampusPhoto, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.label_choose_campus_photo))
        }
    }

    if (pickCountry) {
        CountryPickerSheet(
            selectedCode = state.homeCountryCode,
            onSelect = {
                vm.update { s -> s.copy(homeCountryCode = it) }
                pickCountry = false
            },
            onDismiss = { pickCountry = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepYearSemester(
    state: OnboardingUiState,
    vm: OnboardingViewModel
) {
    Text(stringResource(R.string.label_year_semester), style = MaterialTheme.typography.headlineMedium)
    Text(
        stringResource(R.string.label_where_in_degree),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(16.dp))
    com.uniphora.gradescoop.ui.components.YearOfStudyPicker(
        year = state.yearOfStudy,
        onYearChange = { y -> vm.update { s -> s.copy(yearOfStudy = y) } },
        title = stringResource(R.string.label_year_of_study)
    )
    Spacer(Modifier.height(16.dp))
    Text(stringResource(R.string.label_semester), style = MaterialTheme.typography.titleSmall)
    Spacer(Modifier.height(8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            "Sem 1" to stringResource(R.string.label_first_semester),
            "Sem 2" to stringResource(R.string.label_second_semester),
            "Summer" to stringResource(R.string.label_summer_semester)
        ).forEach { (storage, label) ->
            FilterChip(
                selected = state.semesterLabel == storage,
                onClick = { vm.update { s -> s.copy(semesterLabel = storage) } },
                label = { Text(label) }
            )
        }
    }
}

@Composable
private fun StepCredits(state: OnboardingUiState, vm: OnboardingViewModel) {
    Text(stringResource(R.string.onboarding_credits_title), style = MaterialTheme.typography.headlineMedium)
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(
        value = state.totalCredits,
        onValueChange = {
            vm.update { s ->
                s.copy(
                    totalCredits = com.uniphora.gradescoop.ui.util.NumericInputs.decimal(
                        it,
                        maxIntegerDigits = 4,
                        maxFractionDigits = 1
                    )
                )
            }
        },
        label = { Text(stringResource(R.string.label_total_credits_grad)) },
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
        ),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = state.defaultCredits,
        onValueChange = {
            vm.update { s ->
                s.copy(
                    defaultCredits = com.uniphora.gradescoop.ui.util.NumericInputs.decimal(
                        it,
                        maxIntegerDigits = 3,
                        maxFractionDigits = 1
                    )
                )
            }
        },
        label = { Text(stringResource(R.string.label_default_course_credits)) },
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
        ),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = state.alreadyEarned,
        onValueChange = {
            vm.update { s ->
                s.copy(
                    alreadyEarned = com.uniphora.gradescoop.ui.util.NumericInputs.decimal(
                        it,
                        maxIntegerDigits = 4,
                        maxFractionDigits = 1
                    )
                )
            }
        },
        label = { Text(stringResource(R.string.label_transfer_optional)) },
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepGrading(state: OnboardingUiState, vm: OnboardingViewModel) {
    Text(stringResource(R.string.onboarding_grading_title), style = MaterialTheme.typography.headlineMedium)
    Spacer(Modifier.height(12.dp))
    Text(stringResource(R.string.label_grading_scale))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = state.scaleId == "4.3",
            onClick = { vm.update { s -> s.copy(scaleId = "4.3") } },
            label = { Text(stringResource(R.string.label_scale_43)) }
        )
        FilterChip(
            selected = state.scaleId == "4.0",
            onClick = {
                vm.update { s ->
                    val capped = s.targetCgpa.toDoubleOrNull()?.coerceAtMost(4.0)
                    s.copy(
                        scaleId = "4.0",
                        targetCgpa = capped?.let { "%.2f".format(it) } ?: s.targetCgpa
                    )
                }
            },
            label = { Text(stringResource(R.string.label_scale_40)) }
        )
    }
    Spacer(Modifier.height(12.dp))
    val maxCgpa = if (state.scaleId == "4.0") 4.0f else 4.3f
    val targetValue = (state.targetCgpa.toFloatOrNull() ?: 3.6f).coerceIn(1f, maxCgpa)
    OutlinedTextField(
        value = state.targetCgpa,
        onValueChange = { raw ->
            vm.update { s ->
                s.copy(
                    targetCgpa = com.uniphora.gradescoop.ui.util.NumericInputs.decimal(
                        raw,
                        maxIntegerDigits = 1,
                        maxFractionDigits = 2
                    )
                )
            }
        },
        label = { Text(stringResource(R.string.target_cgpa)) },
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
        ),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(4.dp))
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("1.0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Slider(
            value = targetValue,
            onValueChange = { v ->
                vm.update { s ->
                    s.copy(
                        targetCgpa = "%.2f".format(v.coerceIn(1f, maxCgpa)),
                        honoursLabel = ""
                    )
                }
            },
            valueRange = 1f..maxCgpa,
            modifier = Modifier.weight(1f)
        )
        Text(
            "%.1f".format(maxCgpa),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Spacer(Modifier.height(8.dp))
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FilterChip(
            selected = state.honoursLabel == "First Class",
            onClick = { vm.setTargetPreset(3.60, "First Class") },
            label = {
                Text(
                    "3.60 1st",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            modifier = Modifier.weight(1f)
        )
        FilterChip(
            selected = state.honoursLabel == "Dean's List",
            onClick = { vm.setTargetPreset(3.30, "Dean's List") },
            label = {
                Text(
                    "3.30 Dean",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            modifier = Modifier.weight(1f)
        )
        FilterChip(
            selected = state.honoursLabel == "Second Upper",
            onClick = { vm.setTargetPreset(3.00, "Second Upper") },
            label = {
                Text(
                    "3.00 2:1",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StepChecklist(
    state: OnboardingUiState,
    vm: OnboardingViewModel,
    onOpenCourseTour: (Long) -> Unit,
    onRequestCreateCourse: () -> Unit
) {
    Text(stringResource(R.string.onboarding_courses_title), style = MaterialTheme.typography.headlineMedium)
    Spacer(Modifier.height(8.dp))
    Text(
        stringResource(R.string.onboarding_checklist_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(20.dp))

    ChecklistRow(
        index = 1,
        done = state.checklistCourseDone,
        title = stringResource(R.string.onboarding_check_course),
        hint = stringResource(R.string.onboarding_check_course_hint),
        enabled = !state.checklistCourseDone,
        onClick = onRequestCreateCourse
    )
    Spacer(Modifier.height(12.dp))
    ChecklistRow(
        index = 2,
        done = state.checklistWeightsStarted,
        title = stringResource(R.string.onboarding_check_weights),
        hint = stringResource(R.string.onboarding_check_weights_hint),
        enabled = state.checklistCourseDone && !state.checklistWeightsStarted,
        onClick = { vm.openCreatedCourseForWeights(onOpenCourseTour) }
    )
    Spacer(Modifier.height(12.dp))
    ChecklistRow(
        index = 3,
        done = false,
        title = stringResource(R.string.onboarding_check_explore),
        hint = stringResource(R.string.onboarding_check_explore_hint),
        enabled = false,
        onClick = {}
    )
}

@Composable
private fun ChecklistRow(
    index: Int,
    done: Boolean,
    title: String,
    hint: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = when {
            done -> MaterialTheme.colorScheme.primaryContainer
            enabled -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> MaterialTheme.colorScheme.surfaceContainerLowest
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                modifier = Modifier.size(36.dp)
            ) {
                if (done) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(8.dp)
                    )
                } else {
                    Text(
                        "$index",
                        modifier = Modifier.padding(10.dp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(
                    hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (enabled && !done) {
                GrayTipLeading()
            }
        }
    }
}
