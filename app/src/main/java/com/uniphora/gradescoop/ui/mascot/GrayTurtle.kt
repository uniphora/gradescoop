package com.uniphora.gradescoop.ui.mascot

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin

enum class GrayLimb { Rear, Aft, FrontLo, FrontHi, Head }

data class GrayPalette(
    val body: Color,
    val gap: Color,
    val eye: Color = gap
) {
    companion object {
        val Mono = GrayPalette(body = Color(0xFF1A5C48), gap = Color(0xFFF2F7F4))
        val OnGreen = GrayPalette(body = Color.White, gap = Color(0xFF2F9E6A), eye = Color(0xFF2F9E6A))
        val Sea = GrayPalette(body = Color(0xFFE8FFF4), gap = Color(0xFF145A72), eye = Color(0xFF145A72))
    }
}

data class GrayGreetingPose(
    val rear: Float = 0f,
    val aft: Float = 0f,
    val frontLo: Float = 0f,
    val frontHi: Float = 0f,
    val head: Float = 0f
) {
    companion object {
        val Idle = GrayGreetingPose()
    }
}

/**
 * Interactive Gray / 靚龜 mascot.
 * Limbs + head animate on idle and react to taps.
 */
@Composable
fun GrayTurtle(
    modifier: Modifier = Modifier,
    size: Dp = 120.dp,
    palette: GrayPalette = GrayPalette.Mono,
    interactive: Boolean = true,
    idle: Boolean = true,
    greeting: GrayGreetingPose = GrayGreetingPose.Idle,
    onTap: (() -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    val tapBoost = remember { Animatable(0f) }
    val poseSpec = tween<Float>(420, easing = FastOutSlowInEasing)
    val rearAnim by animateFloatAsState(greeting.rear, poseSpec, label = "rear")
    val aftAnim by animateFloatAsState(greeting.aft, poseSpec, label = "aft")
    val frontLoAnim by animateFloatAsState(greeting.frontLo, poseSpec, label = "frontLo")
    val frontHiAnim by animateFloatAsState(greeting.frontHi, poseSpec, label = "frontHi")
    val headAnim by animateFloatAsState(greeting.head, poseSpec, label = "head")

    val infinite = rememberInfiniteTransition(label = "gray-idle")
    val idleWave by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "idle-wave"
    )

    fun limbIdle(limb: GrayLimb): Float {
        if (!idle) return 0f
        val phase = when (limb) {
            GrayLimb.Rear -> 0.0
            GrayLimb.Aft -> 0.9
            GrayLimb.FrontLo -> 1.8
            GrayLimb.FrontHi -> 2.5
            GrayLimb.Head -> 3.4
        }
        return (sin((idleWave * Math.PI * 2) + phase) * 4.5).toFloat()
    }

    Canvas(
        modifier = modifier
            .size(size)
            .aspectRatio(1f)
            .then(
                if (interactive || onTap != null) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures {
                            onTap?.invoke()
                            if (interactive) {
                                scope.launch {
                                    tapBoost.snapTo(1f)
                                    tapBoost.animateTo(0f, tween(520, easing = FastOutSlowInEasing))
                                }
                            }
                        }
                    }
                } else Modifier
            )
    ) {
        val boost = tapBoost.value
        val bob = if (idle) sin(idleWave * Math.PI * 2).toFloat() * (this.size.minDimension / 108f) * 1.4f else 0f
        drawGrayMark(
            palette = palette,
            rearDeg = limbIdle(GrayLimb.Rear) + rearAnim + boost * 10f,
            aftDeg = limbIdle(GrayLimb.Aft) + aftAnim + boost * -8f,
            frontLoDeg = limbIdle(GrayLimb.FrontLo) + frontLoAnim + boost * 12f,
            frontHiDeg = limbIdle(GrayLimb.FrontHi) + frontHiAnim + boost * -10f,
            headDeg = limbIdle(GrayLimb.Head) + headAnim + boost * 6f,
            bobY = bob
        )
    }
}

fun DrawScope.drawGrayMark(
    palette: GrayPalette,
    rearDeg: Float = 0f,
    aftDeg: Float = 0f,
    frontLoDeg: Float = 0f,
    frontHiDeg: Float = 0f,
    headDeg: Float = 0f,
    bobY: Float = 0f,
    diveDeg: Float = -36f,
    markScale: Float = 0.92f
) {
    val s = size.minDimension / 108f
    translate(size.width / 2f, size.height / 2f + bobY) {
        scale(s, s, pivot = Offset.Zero) {
            rotate(diveDeg, pivot = Offset.Zero) {
                scale(markScale, markScale, pivot = Offset.Zero) {
                    val stroke = Stroke(
                        width = 3.2f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )

                    fun flipper(cx: Float, cy: Float, rx: Float, ry: Float, baseRot: Float, wiggle: Float) {
                        // Pivot near shell attachment for a natural paddle swing
                        val pivot = Offset(cx * 0.25f, cy * 0.25f)
                        rotate(baseRot + wiggle, pivot = pivot) {
                            val topLeft = Offset(cx - rx, cy - ry)
                            val oval = Size(rx * 2, ry * 2)
                            drawOval(palette.body, topLeft = topLeft, size = oval)
                            drawOval(palette.gap, topLeft = topLeft, size = oval, style = stroke)
                        }
                    }

                    flipper(-28f, -2f, 11.5f, 7.2f, -28f, rearDeg)
                    flipper(-10f, 20f, 9.5f, 6.5f, -40f, aftDeg)
                    flipper(10f, 18f, 10.5f, 6.8f, 35f, frontLoDeg)
                    flipper(20f, 6f, 9f, 6f, 55f, frontHiDeg)

                    val shellTl = Offset(-22f, -18f)
                    val shellSz = Size(44f, 36f)
                    drawOval(palette.body, topLeft = shellTl, size = shellSz)
                    drawOval(palette.gap, topLeft = shellTl, size = shellSz, style = stroke)
                    drawLine(palette.gap, Offset(0f, -11f), Offset(0f, 11f), strokeWidth = 2.8f, cap = StrokeCap.Round)
                    drawLine(palette.gap, Offset(-12f, 0f), Offset(12f, 0f), strokeWidth = 2.8f, cap = StrokeCap.Round)

                    rotate(headDeg, pivot = Offset(18f, -6f)) {
                        val head = Path().apply {
                            moveTo(15.5f, -8.5f)
                            cubicTo(17f, -20f, 32f, -26f, 43.5f, -16.5f)
                            cubicTo(51f, -9.5f, 47.5f, 1.5f, 36.5f, 2.5f)
                            cubicTo(27f, 3.2f, 17.5f, -1.5f, 15.5f, -7f)
                            cubicTo(15f, -7.8f, 15.2f, -8.3f, 15.5f, -8.5f)
                            close()
                        }
                        drawPath(head, color = palette.body)
                        drawPath(head, color = palette.gap, style = stroke)
                        drawCircle(palette.eye, radius = 2.3f, center = Offset(37.5f, -12.5f))
                    }
                }
            }
        }
    }
}

/** Onboarding greeting: wave limbs then nod before handing off. */
@Composable
fun rememberGrayGreetingAnimation(
    playing: Boolean,
    onFinished: () -> Unit
): GrayGreetingPose {
    var pose by remember { mutableStateOf(GrayGreetingPose.Idle) }
    LaunchedEffect(playing) {
        if (!playing) {
            pose = GrayGreetingPose.Idle
            return@LaunchedEffect
        }
        delay(280)
        pose = GrayGreetingPose(frontHi = 22f, frontLo = -16f)
        delay(320)
        pose = GrayGreetingPose(frontHi = -10f, frontLo = 18f)
        delay(300)
        pose = GrayGreetingPose(frontHi = 16f, frontLo = -12f, rear = 12f, aft = -10f)
        delay(340)
        pose = GrayGreetingPose(head = 14f)
        delay(280)
        pose = GrayGreetingPose(head = -8f)
        delay(260)
        pose = GrayGreetingPose(head = 10f)
        delay(300)
        pose = GrayGreetingPose.Idle
        delay(420)
        onFinished()
    }
    return pose
}
