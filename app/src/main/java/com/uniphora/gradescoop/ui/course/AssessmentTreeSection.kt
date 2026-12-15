package com.uniphora.gradescoop.ui.course

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uniphora.gradescoop.R
import com.uniphora.gradescoop.domain.engine.AssessmentNesting
import com.uniphora.gradescoop.domain.model.Assessment
import com.uniphora.gradescoop.ui.components.tabular

/**
 * Indent under roots (→ L2) and again under L2 (→ L3).
 * From L4 onward width freezes (no further shrink).
 */
private fun childrenStartPadding(parentDepth: Int): Dp =
    if (parentDepth <= 2) 12.dp else 0.dp

@Composable
private fun Modifier.tourBorderHighlight(active: Boolean): Modifier {
    if (!active) return this
    val color = MaterialTheme.colorScheme.tertiary
    return this.border(width = 3.dp, color = color, shape = RoundedCornerShape(16.dp))
}

@Composable
fun AssessmentTreeSection(
    assessments: List<Assessment>,
    mode: CourseMode,
    whatIfScores: Map<Long, Double?>,
    whatIfPinnedIds: Set<Long>,
    onLog: (Assessment) -> Unit,
    onEdit: (Assessment) -> Unit,
    onDelete: (Long) -> Unit,
    onAddChild: (Long?) -> Unit,
    onWhatIfChange: (Long, Double?) -> Unit,
    onEvenlySplit: (Long) -> Unit,
    onWhatIfChangeFinished: ((Long) -> Unit)? = null,
    highlightAddAssessment: Boolean = false,
    highlightFirstSlider: Boolean = false,
    modifier: Modifier = Modifier
) {
    val roots = remember(assessments) { AssessmentNesting.roots(assessments) }
    val firstSliderId = remember(assessments, highlightFirstSlider) {
        if (!highlightFirstSlider) null
        else assessments.firstOrNull { a -> assessments.none { it.parentId == a.id } }?.id
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        roots.forEach { root ->
            AssessmentNode(
                node = root,
                assessments = assessments,
                depth = 1,
                mode = mode,
                whatIfScores = whatIfScores,
                whatIfPinnedIds = whatIfPinnedIds,
                highlightSliderId = firstSliderId,
                onLog = onLog,
                onEdit = onEdit,
                onDelete = onDelete,
                onAddChild = onAddChild,
                onWhatIfChange = onWhatIfChange,
                onWhatIfChangeFinished = onWhatIfChangeFinished,
                onEvenlySplit = onEvenlySplit
            )
        }
        if (mode == CourseMode.EDIT) {
            OutlinedButton(
                onClick = { onAddChild(null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .tourBorderHighlight(highlightAddAssessment)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                Text(stringResource(R.string.label_add_assessment))
            }
        }
    }
}

@Composable
private fun AssessmentNode(
    node: Assessment,
    assessments: List<Assessment>,
    depth: Int,
    mode: CourseMode,
    whatIfScores: Map<Long, Double?>,
    whatIfPinnedIds: Set<Long>,
    highlightSliderId: Long?,
    onLog: (Assessment) -> Unit,
    onEdit: (Assessment) -> Unit,
    onDelete: (Long) -> Unit,
    onAddChild: (Long?) -> Unit,
    onWhatIfChange: (Long, Double?) -> Unit,
    onWhatIfChangeFinished: ((Long) -> Unit)? = null,
    onEvenlySplit: (Long) -> Unit
) {
    val children = remember(assessments, node.id) { AssessmentNesting.childrenOf(assessments, node.id) }
    val hasChildren = children.isNotEmpty()
    var expanded by remember(node.id) { mutableStateOf(false) }
    val byParent = remember(assessments) { AssessmentNesting.byParent(assessments) }
    val isNested = node.parentId != null
    val weightWarning = remember(assessments, node.id) {
        AssessmentNesting.subtreeHasWeightWarning(node.id, assessments)
    }
    val childWeightSum = remember(assessments, node.id) {
        if (hasChildren) AssessmentNesting.childrenWeightSum(node.id, assessments) else 0.0
    }

    val displayScore = when {
        mode == CourseMode.WHAT_IF && !hasChildren && whatIfScores.containsKey(node.id) ->
            whatIfScores[node.id]
        hasChildren -> AssessmentNesting.resolvedPercent(node, byParent)?.let { it / 100.0 * node.maxScore }
        else -> node.earnedScore
    }
    val pinned = mode == CourseMode.WHAT_IF && node.id in whatIfPinnedIds

    val achievedPercent: Double? = when {
        mode == CourseMode.WHAT_IF && !hasChildren ->
            displayScore?.let { if (node.maxScore > 0) it / node.maxScore * 100.0 else null }
        hasChildren -> AssessmentNesting.resolvedPercent(node, byParent)
        else -> node.percentScore
    }

    val absoluteWeight = remember(assessments, node) {
        AssessmentNesting.absoluteCourseWeight(node, assessments)
    }

    // Subtle tone only — no borders. Deeper layers share the same width.
    val nestColor = when (depth) {
        1 -> MaterialTheme.colorScheme.surfaceContainer
        2 -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }

    // Children live *outside* the Surface so deeper layers don't shrink inside padding
    // (and never use negative padding — that crashed expand on layer 2+).
    Column(Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = nestColor,
            shadowElevation = 0.dp,
            tonalElevation = if (depth >= 2) 1.dp else 0.dp
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = if (hasChildren) {
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { expanded = !expanded }
                            } else {
                                Modifier.fillMaxWidth()
                            }
                        ) {
                            Text(
                                text = node.name.ifBlank { stringResource(R.string.label_untitled_assessment) },
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (hasChildren) {
                                Icon(
                                    if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (expanded) {
                                        stringResource(R.string.label_collapse)
                                    } else {
                                        stringResource(R.string.label_expand)
                                    },
                                    modifier = Modifier
                                        .padding(start = 2.dp)
                                        .size(22.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (weightWarning) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = stringResource(R.string.label_sub_weight_warning),
                                    modifier = Modifier
                                        .padding(start = 4.dp)
                                        .size(18.dp),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            if (!isNested) {
                                Icon(
                                    imageVector = node.type.listIcon(),
                                    contentDescription = node.type.listIconLabel(),
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                text = weightContributionLabel(
                                    relativeWeight = node.weightPercent,
                                    absoluteCourseWeight = absoluteWeight,
                                    parentCourseWeight = node.parentId?.let { pid ->
                                        assessments.find { it.id == pid }?.let { parent ->
                                            AssessmentNesting.absoluteCourseWeight(parent, assessments)
                                        }
                                    },
                                    nestDepth = depth,
                                    achievedPercent = achievedPercent,
                                    isNested = isNested
                                ),
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    when (mode) {
                        CourseMode.EDIT -> {
                            if (AssessmentNesting.canAddChild(node.id, assessments)) {
                                IconButton(onClick = { onAddChild(node.id) }) {
                                    Icon(
                                        Icons.Default.Add,
                                        contentDescription = stringResource(R.string.label_add_sub_assessment)
                                    )
                                }
                            }
                            IconButton(onClick = { onEdit(node) }) {
                                Icon(Icons.Default.Edit, contentDescription = null)
                            }
                            IconButton(onClick = { onDelete(node.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = null)
                            }
                        }
                        CourseMode.LOG -> {
                            Text(
                                text = displayScore?.let {
                                    "${it.tabular(1)} / ${node.maxScore.tabular(0)}"
                                } ?: "— / ${node.maxScore.tabular(0)}",
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                modifier = Modifier.padding(end = 4.dp)
                            )
                            IconButton(onClick = { onLog(node) }) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = if (node.earnedScore == null && displayScore == null) {
                                        stringResource(R.string.label_log_score)
                                    } else {
                                        stringResource(R.string.label_update_score)
                                    }
                                )
                            }
                        }
                        CourseMode.WHAT_IF -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (pinned) {
                                    Icon(
                                        Icons.Default.Lock,
                                        contentDescription = stringResource(R.string.label_pinned),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(end = 4.dp)
                                    )
                                }
                                Text(
                                    text = displayScore?.let {
                                        "${"%.1f".format(it)} / ${node.maxScore.tabular(0)}"
                                    } ?: "— / ${node.maxScore.tabular(0)}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
                                )
                            }
                        }
                    }
                }

                if (mode == CourseMode.WHAT_IF && !hasChildren && !pinned) {
                    val max = node.maxScore.toFloat().coerceAtLeast(1f)
                    val value = (displayScore ?: 0.0).toFloat().coerceIn(0f, max)
                    val highlight = highlightSliderId == node.id
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .tourBorderHighlight(highlight)
                            .padding(if (highlight) 6.dp else 0.dp)
                    ) {
                        Slider(
                            value = value,
                            onValueChange = { onWhatIfChange(node.id, it.toDouble()) },
                            onValueChangeFinished = { onWhatIfChangeFinished?.invoke(node.id) },
                            valueRange = 0f..max,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp)
                        )
                    }
                } else if (mode == CourseMode.EDIT) {
                    Text(
                        text = displayScore?.let {
                            "${it.tabular(1)} / ${node.maxScore.tabular(0)}"
                        } ?: "— / ${node.maxScore.tabular(0)}",
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum")
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = hasChildren && expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .padding(start = childrenStartPadding(depth)),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (mode == CourseMode.EDIT) {
                    SubWeightProgressRow(
                        allocated = childWeightSum,
                        showEvenSplit = true,
                        onEvenlySplit = { onEvenlySplit(node.id) }
                    )
                }
                children.forEach { child ->
                    AssessmentNode(
                        node = child,
                        assessments = assessments,
                        depth = depth + 1,
                        mode = mode,
                        whatIfScores = whatIfScores,
                        whatIfPinnedIds = whatIfPinnedIds,
                        highlightSliderId = highlightSliderId,
                        onLog = onLog,
                        onEdit = onEdit,
                        onDelete = onDelete,
                        onAddChild = onAddChild,
                        onWhatIfChange = onWhatIfChange,
                        onWhatIfChangeFinished = onWhatIfChangeFinished,
                        onEvenlySplit = onEvenlySplit
                    )
                }
            }
        }
    }
}

@Composable
private fun SubWeightProgressRow(
    allocated: Double,
    showEvenSplit: Boolean,
    onEvenlySplit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ok = AssessmentNesting.nearlyEqual(allocated, 100.0, 0.5)
    val progress = (allocated / 100.0).toFloat().coerceIn(0f, 1.25f)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.label_sub_weight_allocated, allocated.tabular(0)),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = when {
                        ok -> MaterialTheme.colorScheme.onSurfaceVariant
                        allocated > 100.5 -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.tertiary
                    }
                )
            }
            Spacer(Modifier.height(4.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction = progress.coerceAtMost(1f))
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            when {
                                ok -> MaterialTheme.colorScheme.primary
                                allocated > 100.5 -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.tertiary
                            }
                        )
                )
            }
        }
        if (showEvenSplit) {
            TextButton(onClick = onEvenlySplit) {
                Text(stringResource(R.string.label_evenly_split))
            }
        }
    }
}

/**
 * Roots: `40%` or `40% × 35.5% = 14.2%`.
 * First nest: `XX% × YY% × ZZ.Z% = banked%` (XX parent course weight, YY relative, ZZ score).
 * Deeper: `AA.A% × ZZ.Z% = banked%` (AA = absolute course weight product).
 */
private fun weightContributionLabel(
    relativeWeight: Double,
    absoluteCourseWeight: Double,
    parentCourseWeight: Double?,
    nestDepth: Int,
    achievedPercent: Double?,
    isNested: Boolean
): String {
    if (isNested) {
        val banked = achievedPercent?.let {
            (absoluteCourseWeight * it / 100.0).tabular(1)
        }
        val score = achievedPercent?.tabular(1)
        if (nestDepth <= 2) {
            val xx = (parentCourseWeight ?: relativeWeight).tabular(0)
            val yy = relativeWeight.tabular(0)
            return if (score == null) {
                "$xx% × $yy% = ${absoluteCourseWeight.tabular(0)}%"
            } else {
                "$xx% × $yy% × $score% = $banked%"
            }
        }
        val aa = absoluteCourseWeight.tabular(1)
        return if (score == null) {
            "$aa%"
        } else {
            "$aa% × $score% = $banked%"
        }
    }
    val weight = relativeWeight.tabular(0)
    if (achievedPercent == null) return "$weight%"
    val achieved = achievedPercent.tabular(1)
    val banked = (relativeWeight * achievedPercent / 100.0).tabular(1)
    return "$weight% × $achieved% = $banked%"
}
