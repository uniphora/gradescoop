package com.uniphora.gradescoop.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.uniphora.gradescoop.R
import com.uniphora.gradescoop.domain.model.YearOfStudy
import com.uniphora.gradescoop.ui.util.NumericInputs

/**
 * Year 1–6 as chips, plus More for Year 7+ with a number field (shown only when More is selected).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YearOfStudyPicker(
    year: Int,
    onYearChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null
) {
    val normalized = YearOfStudy.normalize(year)
    val moreSelected = YearOfStudy.isCustomYear(normalized)
    var customText by remember(moreSelected, normalized) {
        mutableStateOf(
            if (moreSelected) normalized.toString() else YearOfStudy.CUSTOM_MIN.toString()
        )
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (title != null) {
            Text(title, style = MaterialTheme.typography.titleSmall)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            YearOfStudy.chipYears.forEach { y ->
                FilterChip(
                    selected = !moreSelected && normalized == y,
                    onClick = { onYearChange(y) },
                    label = { Text(YearOfStudy.chipLabel(y)) }
                )
            }
            FilterChip(
                selected = moreSelected,
                onClick = {
                    val next = customText.toIntOrNull()?.coerceAtLeast(YearOfStudy.CUSTOM_MIN)
                        ?: YearOfStudy.CUSTOM_MIN
                    customText = next.toString()
                    onYearChange(next)
                },
                label = { Text(stringResource(R.string.label_more)) }
            )
        }
        if (moreSelected) {
            OutlinedTextField(
                value = customText,
                onValueChange = { raw ->
                    val digits = NumericInputs.digits(raw, maxLen = 2)
                    customText = digits
                    digits.toIntOrNull()?.takeIf { it >= YearOfStudy.CUSTOM_MIN }?.let(onYearChange)
                },
                label = { Text(stringResource(R.string.label_year_custom_number)) },
                supportingText = {
                    Text(stringResource(R.string.label_year_custom_hint))
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            )
        }
    }
}
