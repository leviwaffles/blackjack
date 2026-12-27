package com.blackjack.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.blackjack.ui.theme.LocalReduceMotion
import com.blackjack.ui.theme.LocalTableColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private class Particle(
    val angle: Float,
    val speed: Float,
    val spin: Float,
    val size: Float,
    val color: Color,
    val shape: Int, // 0 confetti strip, 1 chip, 2 suit
    val suit: String,
)

/**
 * A one-shot burst of confetti, chips and suits from the middle of the screen. [big] (blackjack)
 * throws more pieces and higher. Draws nothing when animations are off.
 */
@Composable
fun Celebration(big: Boolean, seed: Int, modifier: Modifier = Modifier) {
    if (LocalReduceMotion.current) return
    val accent = LocalTableColors.current.accent
    val particles = remember(seed) {
        val rnd = Random(seed)
        val palette = listOf(accent, Color(0xFFC62828), Color(0xFF2E7D32), Color(0xFF6A1B9A), Color(0xFFF9A825), Color.White, Color(0xFF29B6F6))
        List(if (big) 90 else 50) {
            Particle(
                angle = (-PI / 2 + (rnd.nextFloat() - 0.5f) * PI * 0.9f).toFloat(),
                speed = 0.55f + rnd.nextFloat() * (if (big) 0.75f else 0.5f),
                spin = (rnd.nextFloat() - 0.5f) * 900f,
                size = 6f + rnd.nextFloat() * 10f,
                color = palette[rnd.nextInt(palette.size)],
                shape = rnd.nextInt(3),
                suit = listOf("♠", "♥", "♦", "♣")[rnd.nextInt(4)],
            )
        }
    }
    val t = remember(seed) { Animatable(0f) }
    LaunchedEffect(seed) { t.animateTo(1f, tween(if (big) 2200 else 1600, easing = LinearEasing)) }
    val measurer = rememberTextMeasurer()
    Canvas(modifier.fillMaxSize()) {
        val p = t.value
        if (p >= 1f) return@Canvas
        val origin = Offset(size.width / 2, size.height * 0.55f)
        val reach = size.height * 0.9f
        val gravity = size.height * 1.6f
        particles.forEach { q ->
            val time = p * 1.4f
            val x = origin.x + cos(q.angle) * q.speed * reach * time
            val y = origin.y + sin(q.angle) * q.speed * reach * time + gravity * time * time * 0.5f
            val alpha = (1f - p).coerceIn(0f, 1f)
            val s = q.size * density / 2.5f
            rotate(q.spin * p, Offset(x, y)) {
                when (q.shape) {
                    0 -> drawRect(q.color.copy(alpha = alpha), Offset(x - s, y - s / 3), Size(s * 2, s / 1.5f))
                    1 -> {
                        drawCircle(q.color.copy(alpha = alpha), s, Offset(x, y))
                        drawCircle(Color.White.copy(alpha = alpha * 0.8f), s * 0.7f, Offset(x, y), style = Stroke(s * 0.18f))
                    }
                    else -> drawText(
                        measurer, q.suit, Offset(x - s, y - s),
                        style = TextStyle(color = q.color.copy(alpha = alpha), fontSize = (q.size * 1.6f).sp),
                    )
                }
            }
        }
    }
}

/** Card suits drifting slowly upward behind the home screen. */
@Composable
fun FloatingSuits(modifier: Modifier = Modifier) {
    val c = LocalTableColors.current
    val reduce = LocalReduceMotion.current
    val measurer = rememberTextMeasurer()
    // No endless animation at all when motion is off (it would also keep tests from ever idling).
    val drift = if (reduce) 0f else rememberInfiniteTransition(label = "suits").animateFloat(
        0f, 1f, infiniteRepeatable(tween(24_000, easing = LinearEasing), RepeatMode.Restart), label = "drift",
    ).value
    val items = remember {
        val rnd = Random(7)
        List(18) { Triple(rnd.nextFloat(), rnd.nextFloat(), rnd.nextInt(4)) }
    }
    Canvas(modifier.fillMaxSize()) {
        items.forEachIndexed { i, (fx, fy, suit) ->
            val phase = drift
            val y = ((fy - phase * (0.6f + (i % 3) * 0.2f)) % 1f + 1f) % 1f
            val x = fx + sin((phase * 2 * PI + i).toFloat()) * 0.02f
            val sizeSp = 18 + (i % 4) * 10
            val color = if (suit == 1 || suit == 2) Color(0xFFC62828) else c.onFelt
            drawText(
                measurer, listOf("♠", "♥", "♦", "♣")[suit],
                Offset(x * size.width, y * size.height),
                style = TextStyle(color = color.copy(alpha = 0.07f + (i % 3) * 0.03f), fontSize = sizeSp.sp),
            )
        }
    }
}

/** A faint woven texture over the felt. */
@Composable
fun FeltPrint(modifier: Modifier = Modifier) {
    val c = LocalTableColors.current
    Canvas(modifier.fillMaxSize()) {
        val step = 9f * density
        val line = c.onFelt.copy(alpha = if (c.isDark) 0.025f else 0.035f)
        var x = -size.height
        while (x < size.width) {
            drawLine(line, Offset(x, 0f), Offset(x + size.height, size.height), strokeWidth = 1f)
            x += step
        }
    }
}

/**
 * The printed arcs of a blackjack table, drawn behind the rules text: a pair of gold lines curving
 * down through the band the text sits in, wider than the screen so only the middle shows.
 */
fun androidx.compose.ui.graphics.drawscope.DrawScope.tableArcs(color: Color) {
    val w = size.width
    val h = size.height
    val ellipseHeight = w * 0.5f
    listOf(0f to 0.4f, 1f to 0.2f).forEach { (i, alpha) ->
        // Lowest point sits just under the text; the second line runs a little below the first.
        val bottom = h - 6f * density + i * 7f * density
        drawArc(
            color.copy(alpha = alpha), startAngle = 15f, sweepAngle = 150f, useCenter = false,
            topLeft = Offset(-w * 0.4f, bottom - ellipseHeight), size = Size(w * 1.8f, ellipseHeight),
            style = Stroke(width = (2f - i) * density),
        )
    }
}
