package com.blackjack.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blackjack.ui.theme.Cinzel
import com.blackjack.ui.theme.LocalReduceMotion

/** Colours for the table's action buttons, so each move is recognisable at a glance. */
object ActionColors {
    val Stand = Color(0xFFD64541)
    val Hit = Color(0xFF27AE60)
    val Double = Color(0xFFE5A823)
    val Split = Color(0xFF2F80ED)
    val Surrender = Color(0xFF7C8A93)
}

/**
 * A glossy filled button: a vertical gradient of [color], a soft shadow, and a springy squash
 * when pressed. Disabled buttons fade out. [outline] draws a ring (used for strategy hints).
 */
@Composable
fun GameButton(
    text: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    outline: Color? = null,
    textStyle: TextStyle = TextStyle(fontFamily = Cinzel, fontSize = 16.sp, fontWeight = FontWeight.Bold),
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reduce = LocalReduceMotion.current
    val scale by animateFloatAsState(
        if (pressed && !reduce) 0.94f else 1f,
        spring(dampingRatio = 0.45f, stiffness = 600f),
        label = "press",
    )
    val shape = RoundedCornerShape(18.dp)
    val ink = if (color.luminance() > 0.45f) Color(0xFF231A00) else Color.White
    val top = lerp(color, Color.White, 0.18f)
    val bottom = lerp(color, Color.Black, 0.22f)
    Box(
        modifier
            .graphicsLayer {
                scaleX = scale; scaleY = scale
                alpha = if (enabled) 1f else 0.32f
            }
            .shadow(if (enabled) 6.dp else 0.dp, shape, ambientColor = color, spotColor = color)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(top, bottom)))
            .then(if (outline != null) Modifier.border(3.dp, outline, shape) else Modifier)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // A soft highlight across the top half for a bit of shine.
        Box(
            Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.2f), 0.5f to Color.Transparent)),
        )
        Text(text, style = textStyle, color = ink, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible, modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp))
    }
}
