package com.uniphora.gradescoop.ui.debug

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.uniphora.gradescoop.R
import com.uniphora.gradescoop.ui.mascot.GrayPalette
import com.uniphora.gradescoop.ui.mascot.GrayTurtle
import com.uniphora.gradescoop.ui.mascot.SeaWaterBackground

private const val SecretTapWindowMs = 3_200L
private const val SecretTapCount = 5

/** Hidden sea home for Gray. Tap Gray 5× within a few seconds to open debug. */
@Composable
fun GraySeaEasterEgg(
    onBack: () -> Unit,
    onOpenDebug: () -> Unit,
    modifier: Modifier = Modifier
) {
    var taps by remember { mutableIntStateOf(0) }
    var windowStart by remember { mutableLongStateOf(0L) }

    SeaWaterBackground(modifier = modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 28.dp)
            ) {
                GrayTurtle(
                    size = 180.dp,
                    palette = GrayPalette.Sea,
                    interactive = true,
                    idle = true,
                    onTap = {
                        val now = System.currentTimeMillis()
                        if (taps == 0 || now - windowStart > SecretTapWindowMs) {
                            taps = 1
                            windowStart = now
                        } else {
                            taps++
                        }
                        if (taps >= SecretTapCount) {
                            taps = 0
                            windowStart = 0L
                            onOpenDebug()
                        }
                    }
                )
                Text(
                    text = stringResource(R.string.sea_egg_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.sea_egg_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.82f),
                    textAlign = TextAlign.Center
                )
            }

            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .statusBarsPadding()
                    .align(Alignment.TopStart)
                    .padding(8.dp)
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = Color.White
                )
            }
        }
    }
}
