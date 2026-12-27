package com.blackjack.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blackjack.engine.ChipSet
import com.blackjack.ui.theme.LocalMotionMillis
import com.blackjack.ui.theme.LocalReduceMotion

/** Base colour, edge-spot colour and label colour for a chip, following common casino colours. */
data class ChipLook(val base: Color, val spots: Color, val text: Color)

fun chipLook(value: Int): ChipLook = when (value) {
    1 -> ChipLook(Color(0xFFF1F1EE), Color(0xFF1565C0), Color(0xFF1B1B1F))
    5 -> ChipLook(Color(0xFFC62828), Color.White, Color.White)
    25 -> ChipLook(Color(0xFF2E7D32), Color.White, Color.White)
    100 -> ChipLook(Color(0xFF202124), Color.White, Color.White)
    500 -> ChipLook(Color(0xFF6A1B9A), Color.White, Color.White)
    1_000 -> ChipLook(Color(0xFFF9A825), Color(0xFF4E342E), Color(0xFF2B1D00))
    5_000 -> ChipLook(Color(0xFF6D4C41), Color(0xFFFFE0B2), Color.White)
    25_000 -> ChipLook(Color(0xFF00838F), Color.White, Color.White)
    else -> ChipLook(Color(0xFFAD1457), Color(0xFFFFD54F), Color.White)
}

/** Short chip face label: 500, 1K, 25K, 100K. */
fun chipLabel(value: Int): String = if (value >= 1_000 && value % 1_000 == 0) "${value / 1_000}K" else value.toString()

/** Splits an amount into chips, largest first (used to draw payouts and stakes). */
fun chipsFor(amount: Int): List<Int> {
    var left = amount
    val out = mutableListOf<Int>()
    for (v in ChipSet.ALL_VALUES.sortedDescending()) while (left >= v) { out += v; left -= v }
    return out
}

@Composable
fun Chip(
    value: Int,
    size: Dp,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val look = chipLook(value)
    val base = look.base
    val label = chipLabel(value)
    // Rack chips hop when tapped.
    val reduce = LocalReduceMotion.current
    val hop = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val clickable = if (onClick != null) {
        Modifier
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button) {
                onClick()
                if (!reduce) scope.launch {
                    hop.snapTo(1f)
                    hop.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 500f))
                }
            }
            .semantics { contentDescription = "Add ${chips(value)} chip" }
    } else Modifier
    Box(
        modifier
            .graphicsLayer {
                translationY = -10.dp.toPx() * hop.value
                val s = 1f + 0.1f * hop.value
                scaleX = s; scaleY = s
            }
            .size(size)
            .alpha(if (enabled) 1f else 0.38f)
            .shadow(if (enabled) 3.dp else 0.dp, CircleShape)
            .then(clickable),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size)) {
            val r = this.size.minDimension / 2
            drawCircle(base, r)
            // Edge spots
            drawCircle(
                look.spots.copy(alpha = 0.9f), r * 0.86f,
                style = Stroke(width = r * 0.22f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(r * 0.34f, r * 0.42f))),
            )
            drawCircle(look.spots.copy(alpha = 0.95f), r * 0.6f, style = Stroke(width = r * 0.05f))
            drawCircle(base, r * 0.56f, center = Offset(r, r))
        }
        Text(
            label,
            color = look.text,
            fontSize = (size.value * when (label.length) { 1, 2 -> 0.3f; 3 -> 0.26f; else -> 0.22f }).sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * A short stack of chips. New chips drop in from [enterFromY] (the rack below) when they appear.
 * Shows at most [maxVisible] chips; the amount is labelled next to the stack by the caller.
 */
@Composable
fun ChipStack(
    chips: List<Int>,
    size: Dp,
    modifier: Modifier = Modifier,
    enterFromY: Dp = 0.dp,
    maxVisible: Int = 12,
) {
    val shown = chips.takeLast(maxVisible)
    val step = size * 0.12f
    Box(modifier.size(size, size + step * (maxVisible - 1)), contentAlignment = Alignment.BottomCenter) {
        val skipped = chips.size - shown.size
        shown.forEachIndexed { i, v ->
            androidx.compose.runtime.key(i + skipped) {
                AnimatedChip(v, size, Modifier.graphicsLayer { translationY = -(step * i).toPx() }, enterFromY)
            }
        }
    }
}

@Composable
private fun AnimatedChip(value: Int, size: Dp, modifier: Modifier, enterFromY: Dp) {
    val reduce = LocalReduceMotion.current
    val millis = LocalMotionMillis.current
    val p = remember { Animatable(if (reduce || enterFromY == 0.dp) 0f else 1f) }
    LaunchedEffect(Unit) { if (p.value > 0f) p.animateTo(0f, tween((millis * 0.8f).toInt(), easing = FastOutSlowInEasing)) }
    val density = LocalDensity.current
    Box(modifier.graphicsLayer {
        translationY += with(density) { enterFromY.toPx() } * p.value
        alpha = 1f - p.value * 0.5f
    }) {
        Chip(value, size)
    }
}
