package com.uniphora.gradescoop.ui.settings

import com.uniphora.gradescoop.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.clickable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class CreditEntry(
    val name: String,
    val detail: String
)

private val openSourceCredits = listOf(
    CreditEntry("AndroidX Core / Lifecycle / Activity", "Apache License 2.0"),
    CreditEntry("Jetpack Compose & Material 3", "Apache License 2.0"),
    CreditEntry("Navigation Compose", "Apache License 2.0"),
    CreditEntry("Room", "Apache License 2.0"),
    CreditEntry("DataStore Preferences", "Apache License 2.0"),
    CreditEntry("WorkManager", "Apache License 2.0"),
    CreditEntry("Glance AppWidget", "Apache License 2.0"),
    CreditEntry("Kotlin Coroutines", "Apache License 2.0"),
    CreditEntry("Kotlinx Serialization", "Apache License 2.0"),
    CreditEntry("Material Components (Android)", "Apache License 2.0"),
    CreditEntry("Tesseract4Android", "Apache License 2.0 — OCR"),
    CreditEntry("Tesseract OCR engine", "Apache License 2.0")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreditsScreen(onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.label_credits)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(stringResource(R.string.label_supported_by), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(
                    stringResource(R.string.label_project_uniphora),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable {
                        uriHandler.openUri("https://www.uniphora.com/pearl/gradescoop")
                    }
                )
                Text(
                    "GradeScoop is built with Project Uniphora.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
            item {
                Text(stringResource(R.string.label_open_source), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            items(openSourceCredits) { entry ->
                Column(Modifier.fillMaxWidth()) {
                    Text(entry.name, fontWeight = FontWeight.Medium)
                    Text(
                        entry.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item { HorizontalDivider(Modifier.padding(vertical = 12.dp)) }
            item {
                Text(
                    "GradeScoop’s name is inspired by Gradescope, a platform operated by Turnitin. " +
                        "GradeScoop is in no way affiliated with or endorsed by Gradescope or Turnitin.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 24.dp)
                )
            }
        }
    }
}
