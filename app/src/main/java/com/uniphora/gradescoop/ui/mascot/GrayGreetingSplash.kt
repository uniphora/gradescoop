package com.uniphora.gradescoop.ui.mascot

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.uniphora.gradescoop.R
import kotlinx.coroutines.delay

/**
 * Onboarding greeting: water + Gray are the first frame (no rise-in).
 * Onboarding is composed underneath; when the wash-away starts it is already visible.
 */
@Composable
fun GrayGreetingSplash(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    autoPlay: Boolean = true
) {
    var showSkip by remember { mutableStateOf(true) }
    var finished by remember { mutableStateOf(false) }
    // Water is fully covering from frame 0 — no blank → rise reveal.
    val waterWash = remember { Animatable(0f) }
    val contentAlpha = remember { Animatable(1f) }
    var pose by remember { mutableStateOf(GrayGreetingPose.Idle) }

    LaunchedEffect(autoPlay) {
        if (!autoPlay) return@LaunchedEffect
        delay(180)

        // Greeting: bigger limb motions, smoothed by GrayTurtle's animateFloatAsState
        suspend fun hold(p: GrayGreetingPose, ms: Int) {
            pose = p
            delay(ms.toLong())
        }
        hold(GrayGreetingPose(frontHi = 32f, frontLo = -22f), 420)
        hold(GrayGreetingPose(frontHi = -18f, frontLo = 28f, rear = 14f), 400)
        hold(GrayGreetingPose(frontHi = 24f, frontLo = -14f, aft = -18f, rear = -10f), 380)
        hold(GrayGreetingPose(frontHi = 10f, frontLo = 12f, rear = 8f, aft = 8f, head = 20f), 360)
        hold(GrayGreetingPose(head = -14f, frontHi = 16f, frontLo = -6f), 340)
        hold(GrayGreetingPose(head = 18f, frontHi = 26f, frontLo = -10f, rear = 10f), 400)
        hold(GrayGreetingPose(head = 6f, frontHi = 8f, frontLo = 6f, rear = 4f, aft = 4f), 320)
        pose = GrayGreetingPose.Idle
        delay(420)

        showSkip = false
        contentAlpha.animateTo(0f, tween(400))
        // Wash away — onboarding underneath is already composed and visible.
        waterWash.animateTo(1f, tween(1000, easing = FastOutSlowInEasing))
        finished = true
        onFinished()
    }

    if (finished) return

    Box(modifier = modifier.fillMaxSize()) {
        SeaWaterBackground(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val wash = waterWash.value
                    translationY = size.height * wash
                    alpha = (1f - wash * 0.15f).coerceIn(0f, 1f)
                }
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(24.dp)
                .graphicsLayer { alpha = contentAlpha.value }
        ) {
            GrayTurtle(
                size = 200.dp,
                palette = GrayPalette.Sea,
                interactive = false,
                idle = false,
                greeting = pose
            )
            Text(
                text = stringResource(R.string.gray_greeting_hi),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.gray_greeting_body),
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.9f),
                textAlign = TextAlign.Center
            )
        }

        if (showSkip) {
            Text(
                text = stringResource(R.string.action_skip_greeting),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.45f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 28.dp)
                    .graphicsLayer { alpha = contentAlpha.value }
                    .clickable {
                        showSkip = false
                        finished = true
                        onFinished()
                    }
                    .padding(8.dp)
            )
        }
    }
}
