package com.uniphora.gradescoop.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.uniphora.gradescoop.R
import com.uniphora.gradescoop.domain.engine.GpaEngine
import com.uniphora.gradescoop.domain.model.AcademicYear
import com.uniphora.gradescoop.domain.model.Semester
import com.uniphora.gradescoop.domain.model.SemesterChronology
import com.uniphora.gradescoop.domain.model.YearOfStudy
import com.uniphora.gradescoop.ui.util.NumericInputs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SemesterBasicsDraft(
    val yearOfStudy: Int,
    val termLabel: String,
    val academicYear: String,
    val setAsCurrent: Boolean,
    val studyPeriodStartMillis: Long? = null,
    val studyPeriodEndMillis: Long? = null
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SemesterBasicsDialog(
    title: String,
    initial: SemesterBasicsDraft,
    peerSemesters: List<Semester>,
    excludingSemesterId: Long? = null,
    showSetAsCurrent: Boolean = true,
    confirmLabel: String = stringResource(R.string.action_save),
    onDismiss: () -> Unit,
    onSave: (SemesterBasicsDraft) -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }

    var year by remember { mutableIntStateOf(YearOfStudy.normalize(initial.yearOfStudy)) }
    var term by remember {
        mutableStateOf(SemesterChronology.normalizeTermLabel(initial.termLabel))
    }
    var academicYear by remember {
        mutableStateOf(
            initial.academicYear.ifBlank { GpaEngine.guessAcademicYear() }
        )
    }
    var setAsCurrent by remember { mutableStateOf(initial.setAsCurrent) }
    var startMillis by remember { mutableStateOf(initial.studyPeriodStartMillis) }
    var endMillis by remember { mutableStateOf(initial.studyPeriodEndMillis) }

    var baselineYear by remember { mutableIntStateOf(YearOfStudy.normalize(initial.yearOfStudy)) }
    var baselineTerm by remember {
        mutableStateOf(SemesterChronology.normalizeTermLabel(initial.termLabel))
    }
    var yearMenuOpen by remember { mutableStateOf(false) }
    var moreYearMode by remember {
        mutableStateOf(YearOfStudy.isCustomYear(initial.yearOfStudy))
    }
    var customYearText by remember {
        mutableStateOf(
            if (YearOfStudy.isCustomYear(initial.yearOfStudy)) {
                YearOfStudy.normalize(initial.yearOfStudy).toString()
            } else {
                YearOfStudy.CUSTOM_MIN.toString()
            }
        )
    }
    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }

    val takenTerms = remember(peerSemesters, year, excludingSemesterId) {
        SemesterChronology.takenTermsForYear(peerSemesters, year, excludingSemesterId)
    }

    fun firstFreeTerm(forYear: Int, preferred: String): String {
        val taken = SemesterChronology.takenTermsForYear(peerSemesters, forYear, excludingSemesterId)
        if (preferred !in taken) return preferred
        return SemesterChronology.termStorageLabels.firstOrNull { it !in taken } ?: preferred
    }

    fun applyYearOrTerm(nextYear: Int, nextTerm: String) {
        val resolvedYear = YearOfStudy.normalize(nextYear)
        val resolvedTerm = firstFreeTerm(resolvedYear, nextTerm)
        academicYear = SemesterChronology.academicYearAfterMove(
            fromYear = baselineYear,
            fromTerm = baselineTerm,
            fromAcademicYear = academicYear,
            toYear = resolvedYear,
            toTerm = resolvedTerm
        )
        year = resolvedYear
        term = resolvedTerm
        baselineYear = resolvedYear
        baselineTerm = resolvedTerm
        moreYearMode = YearOfStudy.isCustomYear(resolvedYear)
        if (moreYearMode) customYearText = resolvedYear.toString()
    }

    val termChoices = listOf(
        SemesterChronology.TERM_SEM1 to stringResource(R.string.label_first_semester),
        SemesterChronology.TERM_SEM2 to stringResource(R.string.label_second_semester),
        SemesterChronology.TERM_SUMMER to stringResource(R.string.label_summer_semester)
    )
    val slotFree = term !in takenTerms
    val academicYearValid = AcademicYear.isValid(academicYear)
    val yearMenuLabel = stringResource(R.string.label_year_n, year)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    stringResource(R.string.label_year_of_study),
                    style = MaterialTheme.typography.titleSmall
                )
                ExposedDropdownMenuBox(
                    expanded = yearMenuOpen,
                    onExpandedChange = { yearMenuOpen = it }
                ) {
                    OutlinedTextField(
                        value = yearMenuLabel,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = yearMenuOpen) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = yearMenuOpen,
                        onDismissRequest = { yearMenuOpen = false }
                    ) {
                        YearOfStudy.chipYears.forEach { y ->
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.label_year_n, y)) },
                                onClick = {
                                    yearMenuOpen = false
                                    moreYearMode = false
                                    applyYearOrTerm(y, term)
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.label_more)) },
                            onClick = {
                                yearMenuOpen = false
                                moreYearMode = true
                                val next = customYearText.toIntOrNull()
                                    ?.coerceAtLeast(YearOfStudy.CUSTOM_MIN)
                                    ?: YearOfStudy.CUSTOM_MIN
                                customYearText = next.toString()
                                applyYearOrTerm(next, term)
                            }
                        )
                    }
                }
                if (moreYearMode) {
                    OutlinedTextField(
                        value = customYearText,
                        onValueChange = { raw ->
                            val digits = NumericInputs.digits(raw, maxLen = 2)
                            customYearText = digits
                            digits.toIntOrNull()
                                ?.takeIf { it >= YearOfStudy.CUSTOM_MIN }
                                ?.let { applyYearOrTerm(it, term) }
                        },
                        label = { Text(stringResource(R.string.label_year_custom_number)) },
                        supportingText = { Text(stringResource(R.string.label_year_custom_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(
                    stringResource(R.string.label_semester),
                    style = MaterialTheme.typography.titleSmall
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    termChoices.forEach { (storage, label) ->
                        val taken = storage in takenTerms
                        FilterChip(
                            selected = term == storage,
                            onClick = { if (!taken) applyYearOrTerm(year, storage) },
                            enabled = !taken,
                            label = { Text(label) }
                        )
                    }
                }
                if (takenTerms.isNotEmpty()) {
                    Text(
                        stringResource(R.string.label_term_taken),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = academicYear,
                    onValueChange = { academicYear = AcademicYear.filterInput(it) },
                    label = { Text(stringResource(R.string.label_academic_year)) },
                    placeholder = { Text(stringResource(R.string.label_academic_year_hint)) },
                    supportingText = {
                        Text(
                            if (academicYearValid || academicYear.isEmpty()) {
                                stringResource(R.string.label_academic_year_format)
                            } else {
                                stringResource(R.string.label_academic_year_invalid)
                            }
                        )
                    },
                    isError = academicYear.isNotEmpty() && !academicYearValid,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    stringResource(R.string.label_study_period),
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val dateFieldColors = OutlinedTextFieldDefaults.colors(
                        disabledTextColor = MaterialTheme.colorScheme.onSurface,
                        disabledBorderColor = MaterialTheme.colorScheme.outline,
                        disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        disabledPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = startMillis?.let { dateFmt.format(Date(it)) }.orEmpty(),
                            onValueChange = {},
                            enabled = false,
                            singleLine = true,
                            label = { Text(stringResource(R.string.label_study_period_start)) },
                            placeholder = { Text(stringResource(R.string.label_pick_date)) },
                            trailingIcon = {
                                Icon(Icons.Default.DateRange, contentDescription = null)
                            },
                            colors = dateFieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Box(
                            Modifier
                                .matchParentSize()
                                .clickable { pickStart = true }
                        )
                    }
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = endMillis?.let { dateFmt.format(Date(it)) }.orEmpty(),
                            onValueChange = {},
                            enabled = false,
                            singleLine = true,
                            label = { Text(stringResource(R.string.label_study_period_end)) },
                            placeholder = { Text(stringResource(R.string.label_pick_date)) },
                            trailingIcon = {
                                Icon(Icons.Default.DateRange, contentDescription = null)
                            },
                            colors = dateFieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Box(
                            Modifier
                                .matchParentSize()
                                .clickable { pickEnd = true }
                        )
                    }
                }

                if (showSetAsCurrent) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.label_set_as_current), Modifier.weight(1f))
                        Switch(checked = setAsCurrent, onCheckedChange = { setAsCurrent = it })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = slotFree && academicYearValid,
                onClick = {
                    onSave(
                        SemesterBasicsDraft(
                            yearOfStudy = year,
                            termLabel = term,
                            academicYear = academicYear.trim(),
                            setAsCurrent = setAsCurrent,
                            studyPeriodStartMillis = startMillis,
                            studyPeriodEndMillis = endMillis
                        )
                    )
                }
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )

    if (pickStart) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = startMillis)
        DatePickerDialog(
            onDismissRequest = { pickStart = false },
            confirmButton = {
                TextButton(onClick = {
                    startMillis = dateState.selectedDateMillis
                    pickStart = false
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    startMillis = null
                    pickStart = false
                }) { Text(stringResource(R.string.label_clear)) }
            }
        ) { DatePicker(state = dateState) }
    }

    if (pickEnd) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = endMillis)
        DatePickerDialog(
            onDismissRequest = { pickEnd = false },
            confirmButton = {
                TextButton(onClick = {
                    endMillis = dateState.selectedDateMillis
                    pickEnd = false
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    endMillis = null
                    pickEnd = false
                }) { Text(stringResource(R.string.label_clear)) }
            }
        ) { DatePicker(state = dateState) }
    }
}
