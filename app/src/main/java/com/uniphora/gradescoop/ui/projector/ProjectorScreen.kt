package com.uniphora.gradescoop.ui.projector

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
import com.uniphora.gradescoop.ui.components.HeroPanel
import com.uniphora.gradescoop.ui.components.SectionTitle
import com.uniphora.gradescoop.ui.components.ShareExportSheet
import com.uniphora.gradescoop.ui.components.StatusPill
import com.uniphora.gradescoop.ui.components.tabular
import com.uniphora.gradescoop.ui.util.ShareCards
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectorScreen(viewModel: ProjectorViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showShare by remember { mutableStateOf(false) }

    fun deltaLabel(delta: Double?): String? {
        delta ?: return null
        return when {
            abs(delta) < 0.005 -> "0.00"
            delta > 0 -> "+${delta.tabular(2)}"
            else -> delta.tabular(2)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tab_projector), fontWeight = FontWeight.Bold) },
                actions = {
                    if (state.activePicks > 0) {
                        TextButton(onClick = viewModel::clearAll) {
                            Text(stringResource(R.string.clear_what_if))
                        }
                    }
                    IconButton(onClick = { showShare = true }) {
                        Icon(Icons.Default.Share, contentDescription = "Share")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                HeroPanel(
                    colorHex = state.profile.projectorHeroColorHex,
                    imagePath = state.profile.projectorHeroImagePath
                ) {
                    val onHero = LocalContentColor.current
                    Text(
                        "Projected CGPA".uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = onHero.copy(alpha = 0.8f)
                    )
                    Text(
                        state.projected.cgpa?.tabular() ?: "—",
                        style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = onHero
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Current ${state.real.cgpa?.tabular() ?: "—"}",
                            color = onHero
                        )
                        deltaLabel(state.deltaCgpa)?.let { label ->
                            StatusPill(text = label, emphasize = (state.deltaCgpa ?: 0.0) >= 0)
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.reverse_planner_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            state.requiredRemainingSgpa?.tabular(2) ?: "—",
                            style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            "avg SGPA needed on ${state.remainingCredits.tabular(0)} remaining cr · " +
                                "target ${state.profile.targetGraduationCgpa.tabular()}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            item {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.label_remaining_credits), fontWeight = FontWeight.SemiBold)
                            Text(
                                state.remainingCredits.tabular(0),
                                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.label_expected_sgpa), fontWeight = FontWeight.SemiBold)
                            Text(
                                state.expectedSgpa.toDouble().tabular(2),
                                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Slider(
                            value = state.expectedSgpa,
                            onValueChange = viewModel::setExpectedSgpa,
                            valueRange = 0f..state.maxSgpa
                        )
                    }
                }
            }

            item { SectionTitle("In-progress") }

            if (state.rows.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.no_courses),
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }

            items(state.rows, key = { it.course.id }) { row ->
                val effective = row.selectedLetter ?: row.baselineLetter
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = if (row.selectedLetter != null) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${row.course.code} · ${row.course.title}",
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "${row.course.credits} cr · target ${row.course.targetLetterGrade}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    effective ?: "—",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    row.snapshot.projectedPercent?.let { "${it.tabular(0)}%" } ?: "—",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            row.letterOptions.forEach { letter ->
                                FilterChip(
                                    selected = row.selectedLetter == letter,
                                    onClick = { viewModel.setLetter(row.course.id, letter) },
                                    label = {
                                        Text(
                                            com.uniphora.gradescoop.domain.model.SpecialGrades
                                                .displayLabel(letter)
                                                .ifBlank { letter }
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

        }
    }

    if (showShare) {
        val projected = state.projected.cgpa?.tabular() ?: "—"
        ShareExportSheet(
            title = "Share projection",
            subject = "Projected CGPA $projected",
            fileName = "gradescoop_projector.png",
            payload = ShareCards.SharePayload(
                eyebrow = "Projected CGPA",
                title = projected,
                metricLabel = "Current",
                metricValue = state.real.cgpa?.tabular() ?: "—",
                lines = listOfNotNull(
                    deltaLabel(state.deltaCgpa)?.let { "Δ $it" },
                    state.requiredRemainingSgpa?.let {
                        "Need avg ${it.tabular(2)} on ${state.remainingCredits.tabular(0)} cr"
                    }
                ),
                titleIsHeroMetric = true
            ),
            backgroundImagePath = state.profile.projectorHeroImagePath.takeIf { it.isNotBlank() },
            onDismiss = { showShare = false }
        )
    }
}
