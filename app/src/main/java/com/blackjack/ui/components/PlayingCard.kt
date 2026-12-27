package com.blackjack.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blackjack.engine.Card
import com.blackjack.engine.Rank
import com.blackjack.ui.theme.LocalMotionMillis
import com.blackjack.ui.theme.LocalReduceMotion
import com.blackjack.ui.theme.LocalTableColors
import com.blackjack.ui.theme.Cinzel

private val CardShape = RoundedCornerShape(8.dp)

/**
 * A card drawn entirely in Compose. When [faceUp] changes the card flips over on its vertical axis.
 * With [slideFrom] set the card slides in from that offset (the shoe) the first time it appears.
 */
@Composable
fun PlayingCard(
    card: Card,
    faceUp: Boolean,
    width: Dp,
    modifier: Modifier = Modifier,
    slideFrom: DpOffset? = null,
) {
    val reduce = LocalReduceMotion.current
    val millis = LocalMotionMillis.current
    val flip by animateFloatAsState(
        targetValue = if (faceUp) 0f else 180f,
        animationSpec = if (reduce) tween(0) else tween(millis + 80, easing = FastOutSlowInEasing),
        label = "flip",
    )
    val slide = remember { Animatable(if (slideFrom != null && !reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        // A spring with a little overshoot so the card lands with a bounce; stiffer when dealing faster.
        if (slide.value > 0f) slide.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = 4.1e7f / (millis * millis).coerceAtLeast(1)))
    }
    val density = LocalDensity.current
    val description = if (faceUp) card.description else "Face-down card"

    Box(
        modifier
            .width(width)
            .aspectRatio(0.7f)
            .graphicsLayer {
                val p = slide.value
                if (slideFrom != null) {
                    translationX = with(density) { slideFrom.x.toPx() } * p
                    translationY = with(density) { slideFrom.y.toPx() } * p
                    rotationZ = 14f * p
                }
                rotationY = flip
                cameraDistance = 12f * density.density
            }
            .shadow(3.dp, CardShape)
            .semantics { contentDescription = description },
    ) {
        if (flip <= 90f) CardFace(card, width) else CardBack(Modifier.graphicsLayer { rotationY = 180f })
    }
}

@Composable
private fun CardFace(card: Card, width: Dp) {
    val colors = LocalTableColors.current
    val ink = if (card.suit.isRed) colors.suitRed else colors.suitBlack
    val corner = (width.value * 0.27f).sp
    val cornerSuit = (width.value * 0.2f).sp
    Box(
        Modifier
            .fillMaxSize()
            .clip(CardShape)
            .background(colors.cardFace)
            .border(1.dp, colors.cardEdge, CardShape),
    ) {
        CornerIndex(card, ink, corner, cornerSuit, Modifier.align(Alignment.TopStart))
        CornerIndex(card, ink, corner, cornerSuit, Modifier.align(Alignment.BottomEnd).rotate(180f))
        val center = card.rank in listOf(Rank.JACK, Rank.QUEEN, Rank.KING)
        if (center) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .fillMaxSize(0.5f)
                    .border(1.5.dp, ink.copy(alpha = 0.55f), RoundedCornerShape(4.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(card.suit.symbol, color = ink, fontSize = (width.value * 0.36f).sp)
            }
        } else {
            Text(
                card.suit.symbol,
                color = ink,
                fontSize = (width.value * if (card.rank == Rank.ACE) 0.6f else 0.46f).sp,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

@Composable
private fun CornerIndex(card: Card, ink: Color, size: androidx.compose.ui.unit.TextUnit, suitSize: androidx.compose.ui.unit.TextUnit, modifier: Modifier) {
    Column(modifier.padding(horizontal = 4.dp, vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            card.rank.label,
            color = ink,
            fontSize = size,
            lineHeight = size,
            fontWeight = FontWeight.Bold,
            fontFamily = Cinzel,
            letterSpacing = if (card.rank == Rank.TEN) (-1.5).sp else 0.sp,
        )
        Text(card.suit.symbol, color = ink, fontSize = suitSize, lineHeight = suitSize)
    }
}

@Composable
fun CardBack(modifier: Modifier = Modifier) {
    val colors = LocalTableColors.current
    Box(
        modifier
            .fillMaxSize()
            .clip(CardShape)
            .background(colors.cardBack)
            .border(1.dp, colors.cardEdge, CardShape),
    ) {
        Canvas(Modifier.fillMaxSize().padding(5.dp)) {
            val step = size.minDimension / 6f
            val line = colors.cardBackLine
            var x = -size.height
            while (x < size.width) {
                drawLine(line, Offset(x, 0f), Offset(x + size.height, size.height), strokeWidth = 1.5f)
                drawLine(line, Offset(x + size.height, 0f), Offset(x, size.height), strokeWidth = 1.5f)
                x += step
            }
            drawRoundRect(
                line,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f),
            )
        }
    }
}

/** A face-down stack used as the shoe in the corner of the table. */
@Composable
fun ShoeGlyph(modifier: Modifier = Modifier) {
    Box(modifier.aspectRatio(0.7f)) {
        repeat(3) { i ->
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationX = -i * 3f; translationY = i * 3f }
                    .clip(CardShape),
            ) { CardBack() }
        }
    }
}
