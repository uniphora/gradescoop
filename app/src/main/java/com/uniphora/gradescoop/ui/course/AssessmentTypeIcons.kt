package com.uniphora.gradescoop.ui.course

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.School
import androidx.compose.ui.graphics.vector.ImageVector
import com.uniphora.gradescoop.domain.model.AssessmentType

fun AssessmentType.listIcon(): ImageVector = when (this) {
    AssessmentType.EXAM -> Icons.Default.School
    // Writing / study mark — not HelpOutline (reads as “info”) and not a pen.
    AssessmentType.QUIZ -> Icons.Filled.HistoryEdu
    AssessmentType.ASSIGNMENT -> Icons.AutoMirrored.Filled.Assignment
    // Layered deliverable — clearer than AccountTree for “project”.
    AssessmentType.PROJECT -> Icons.Filled.Layers
    AssessmentType.PARTICIPATION -> Icons.Default.Groups
    AssessmentType.LAB -> Icons.Default.Science
}

fun AssessmentType.listIconLabel(): String = storageKey
