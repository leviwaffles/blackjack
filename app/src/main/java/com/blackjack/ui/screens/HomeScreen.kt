package com.blackjack.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blackjack.engine.Card
import com.blackjack.engine.Phase
import com.blackjack.engine.Rank
import com.blackjack.engine.Suit
import com.blackjack.ui.BlackjackViewModel
import com.blackjack.ui.components.Chip
import com.blackjack.ui.components.FeltBackground
import com.blackjack.ui.components.FloatingSuits
import com.blackjack.ui.components.GameButton
import com.blackjack.ui.components.PlayingCard
import com.blackjack.ui.components.chips
import com.blackjack.ui.theme.LocalReduceMotion
import com.blackjack.ui.theme.Cinzel
import com.blackjack.ui.theme.LocalTableColors

@Composable
fun HomeScreen(
    vm: BlackjackViewModel,
    onPlay: () -> Unit,
    onStats: () -> Unit,
    onSettings: () -> Unit,
    onHelp: () -> Unit,
) {
    val c = LocalTableColors.current
    val reduce = LocalReduceMotion.current
    val ui = vm.ui.collectAsStateWithLifecycle().value
    val g = ui?.game
    val inRound = g != null && g.phase != Phase.Betting && g.phase != Phase.RoundOver
    // Gentle bobbing of the two hero cards, out of step with each other.
    val bob = if (reduce) 0f else rememberInfiniteTransition(label = "bob").animateFloat(
        -1f, 1f, infiniteRepeatable(tween(2600), RepeatMode.Reverse), label = "bobValue",
    ).value
    val gold = Brush.verticalGradient(listOf(lerp(c.accent, Color.White, 0.45f), c.accent, lerp(c.accent, Color.Black, 0.25f)))

    FeltBackground {
        FloatingSuits()
        Box(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
            Column(
                Modifier.widthIn(max = 420.dp).fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    Modifier.height(150.dp).semantics(mergeDescendants = true) { contentDescription = "Ace of spades and King of hearts" },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayingCard(
                        Card(Rank.ACE, Suit.SPADES), true, 80.dp,
                        Modifier.graphicsLayer { rotationZ = -10f + bob * 2f; translationX = 16f; translationY = bob * 8f },
                    )
                    PlayingCard(
                        Card(Rank.KING, Suit.HEARTS), true, 80.dp,
                        Modifier.graphicsLayer { rotationZ = 10f - bob * 2f; translationX = -16f; translationY = -bob * 8f },
                    )
                }
                Text(
                    "BLACKJACK",
                    style = TextStyle(brush = gold, fontFamily = Cinzel, fontSize = 40.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp),
                    modifier = Modifier.semantics { heading() },
                )
                Text("· TWENTY-ONE ·", style = MaterialTheme.typography.labelLarge, color = c.onFeltMuted, letterSpacing = 4.sp)
                Spacer(Modifier.height(4.dp))
                // The rack you'll play with, fanned out.
                if (g != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy((-10).dp), verticalAlignment = Alignment.CenterVertically) {
                        g.rules.chipSet.values.forEachIndexed { i, v ->
                            Chip(v, 40.dp, Modifier.graphicsLayer { translationY = (if (i % 2 == 0) -4f else 4f) * (1 + bob) })
                        }
                    }
                }
                Text(
                    if (g == null) " " else "${chips(g.chipsOwned)} chips",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = c.accent,
                )
                Spacer(Modifier.height(8.dp))
                GameButton(
                    text = if (inRound) "Resume hand" else "Play",
                    color = c.accent,
                    onClick = onPlay,
                    enabled = g != null,
                    textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.fillMaxWidth().height(60.dp).testTag("play"),
                )
                HomeButton("Stats", onStats)
                HomeButton("Settings", onSettings)
                HomeButton("How to play", onHelp)
            }
        }
    }
}

@Composable
private fun HomeButton(label: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth().height(52.dp)) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = LocalTableColors.current.onFelt)
    }
}
