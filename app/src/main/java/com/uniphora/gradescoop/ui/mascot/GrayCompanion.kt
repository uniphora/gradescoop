package com.uniphora.gradescoop.ui.mascot

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.uniphora.gradescoop.R
import kotlinx.coroutines.delay

/**
 * Compact homescreen companion: small Gray + rotating data-aware lines.
 * Speech text sits on the section background — no extra bubble fill.
 */
@Composable
fun GrayCompanionCard(
    lines: List<String>,
    modifier: Modifier = Modifier,
    onGrayTap: (() -> Unit)? = null
) {
    val fallback = stringResource(R.string.gray_line_fallback)
    val safeLines = lines.ifEmpty { listOf(fallback) }
    var index by remember(safeLines) { mutableIntStateOf(0) }
    // Bumped on manual tap so the auto-rotate delay restarts from a full cycle.
    var rotationEpoch by remember(safeLines) { mutableIntStateOf(0) }

    LaunchedEffect(safeLines, rotationEpoch) {
        while (true) {
            delay(3_000)
            index = (index + 1) % safeLines.size
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        GrayTurtle(
            size = 52.dp,
            palette = GrayPalette.Mono.copy(
                body = MaterialTheme.colorScheme.primary,
                gap = MaterialTheme.colorScheme.surface,
                eye = MaterialTheme.colorScheme.surface
            ),
            interactive = true,
            idle = true,
            onTap = {
                index = (index + 1) % safeLines.size
                rotationEpoch++
                onGrayTap?.invoke()
            }
        )
        AnimatedContent(
            targetState = safeLines[index % safeLines.size],
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "gray-speech",
            modifier = Modifier.weight(1f)
        ) { line ->
            Text(
                text = line,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Tiny idle Gray for inline tips (e.g. course “what I need” callouts). */
@Composable
fun GrayTipLeading(
    modifier: Modifier = Modifier
) {
    GrayTurtle(
        modifier = modifier,
        size = 28.dp,
        palette = GrayPalette.Mono.copy(
            body = MaterialTheme.colorScheme.primary,
            gap = MaterialTheme.colorScheme.surface,
            eye = MaterialTheme.colorScheme.surface
        ),
        interactive = false,
        idle = true
    )
}
