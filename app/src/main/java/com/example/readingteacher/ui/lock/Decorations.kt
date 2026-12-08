package com.example.readingteacher.ui.lock

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.example.readingteacher.ui.theme.KidColors
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private fun Random.between(from: Float, to: Float) = from + nextFloat() * (to - from)

private class Bubble(val x: Float, val phase: Float, val radiusDp: Float, val cycles: Int, val wobblePhase: Float)

/** Soft white bubbles slowly floating up in the background. */
@Composable
fun FloatingBubbles(modifier: Modifier = Modifier) {
    val bubbles = remember {
        List(14) {
            Bubble(
                x = Random.nextFloat(),
                phase = Random.nextFloat(),
                radiusDp = Random.between(12f, 48f),
                cycles = Random.nextInt(1, 4),
                wobblePhase = Random.between(0f, 2 * PI.toFloat()),
            )
        }
    }
    val time = rememberInfiniteTransition(label = "bubbles").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(40_000, easing = LinearEasing)),
        label = "bubbleTime",
    )
    Canvas(modifier) {
        bubbles.forEach { bubble ->
            val radius = bubble.radiusDp.dp.toPx()
            // An integer number of cycles keeps the motion seamless when the animation restarts.
            val progress = (bubble.phase + time.value * bubble.cycles) % 1f
            val y = size.height + radius - progress * (size.height + 2 * radius)
            val x = bubble.x * size.width + sin(progress * 4 * PI.toFloat() + bubble.wobblePhase) * 20.dp.toPx()
            drawCircle(Color.White.copy(alpha = 0.18f), radius, Offset(x, y))
        }
    }
}

private class ConfettiPiece(
    val startX: Float,
    val velocityX: Float,
    val velocityY: Float,
    val widthDp: Float,
    val heightDp: Float,
    val rotation: Float,
    val spin: Float,
    val color: Color,
)

/** A one-shot burst of confetti that flies up from the middle and falls down. */
@Composable
fun Confetti(modifier: Modifier = Modifier) {
    val pieces = remember {
        List(140) {
            ConfettiPiece(
                startX = Random.between(0.4f, 0.6f),
                velocityX = Random.between(-0.7f, 0.7f),
                velocityY = Random.between(-1.3f, -0.4f),
                widthDp = Random.between(8f, 16f),
                heightDp = Random.between(5f, 10f),
                rotation = Random.between(0f, 360f),
                spin = Random.between(-720f, 720f),
                color = KidColors.Rainbow.random(),
            )
        }
    }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(2_500, easing = LinearEasing)) }

    Canvas(modifier) {
        val t = progress.value
        val alpha = if (t < 0.7f) 1f else (1f - t) / 0.3f
        pieces.forEach { piece ->
            val x = size.width * (piece.startX + piece.velocityX * t)
            val y = size.height * (0.4f + piece.velocityY * t + 2f * t * t)
            val w = piece.widthDp.dp.toPx()
            val h = piece.heightDp.dp.toPx()
            rotate(piece.rotation + piece.spin * t, pivot = Offset(x, y)) {
                drawRect(piece.color, topLeft = Offset(x - w / 2, y - h / 2), size = Size(w, h), alpha = alpha)
            }
        }
    }
}
