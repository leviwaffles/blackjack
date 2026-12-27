package com.blackjack.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.blackjack.ui.components.ActionColors
import com.blackjack.ui.components.Celebration
import com.blackjack.ui.components.FeltPrint
import com.blackjack.ui.components.tableArcs
import androidx.compose.ui.draw.drawBehind
import com.blackjack.ui.components.GameButton
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blackjack.engine.Card
import com.blackjack.engine.GameState
import com.blackjack.engine.Hand
import com.blackjack.engine.HandOutcome
import com.blackjack.engine.HandResult
import com.blackjack.engine.Phase
import com.blackjack.engine.PlayerAction
import com.blackjack.engine.handValue
import com.blackjack.engine.totalLabel
import com.blackjack.ui.BlackjackViewModel
import com.blackjack.ui.TableUi
import com.blackjack.ui.components.BackButton
import com.blackjack.ui.components.Chip
import com.blackjack.ui.components.ChipStack
import com.blackjack.ui.components.FeltBackground
import com.blackjack.ui.components.PlayingCard
import com.blackjack.ui.components.ShoeGlyph
import com.blackjack.ui.components.chips
import com.blackjack.ui.components.chipsFor
import com.blackjack.ui.components.signed
import com.blackjack.ui.theme.LocalMotionMillis
import com.blackjack.ui.theme.LocalReduceMotion
import com.blackjack.ui.theme.LocalTableColors
import com.blackjack.ui.theme.TableColors
import java.util.Locale

@Composable
fun TableScreen(vm: BlackjackViewModel, onBack: () -> Unit) {
    val ui = vm.ui.collectAsStateWithLifecycle().value
    FeltBackground {
        if (ui == null) return@FeltBackground
        BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding()) {
            val landscape = maxWidth > maxHeight && maxWidth >= 560.dp
            val screenHeight = maxHeight
            if (landscape) {
                Row(Modifier.fillMaxSize()) {
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        TopBar(ui, onBack)
                        TableArea(ui, vm, Modifier.weight(1f))
                    }
                    Controls(ui, vm, Modifier.width(340.dp).fillMaxHeight(), landscape = true)
                }
            } else if (maxHeight < 600.dp) {
                // Short screens (small phones, split screen): scroll the whole table instead of squeezing it.
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    TopBar(ui, onBack)
                    TableArea(ui, vm, Modifier.height(maxOf(screenHeight - 260.dp, 400.dp)))
                    Controls(ui, vm, Modifier.fillMaxWidth(), landscape = false, scrollable = false)
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    TopBar(ui, onBack)
                    TableArea(ui, vm, Modifier.weight(1f))
                    Controls(ui, vm, Modifier.fillMaxWidth(), landscape = false)
                }
            }
        }
        val g = ui.game
        if (g.phase == Phase.RoundOver && g.roundNet > 0) {
            Celebration(big = g.results.any { it.outcome == HandOutcome.BLACKJACK }, seed = g.round)
        }
        Dialogs(ui, vm, onBack)
    }
}

// ------------------------------------------------------------ top bar

@Composable
private fun TopBar(ui: TableUi, onBack: () -> Unit) {
    val c = LocalTableColors.current
    val g = ui.game
    val reduce = LocalReduceMotion.current
    val bankroll by animateIntAsState(g.bankroll, tween(if (reduce) 0 else 600), label = "bankroll")
    // The bankroll briefly swells and tints green when chips come in at the end of a round, red when lost.
    val pulse = remember { Animatable(0f) }
    var pulseColor by remember { mutableStateOf(c.win) }
    val settledNet = if (g.phase == Phase.RoundOver) g.roundNet else 0
    LaunchedEffect(g.round, g.phase == Phase.RoundOver) {
        if (!reduce && settledNet != 0) {
            pulseColor = if (settledNet > 0) c.win else c.lose
            pulse.snapTo(1f)
            pulse.animateTo(0f, tween(900))
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BackButton(onBack)
        Column(
            Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) { contentDescription = "Bankroll ${g.bankroll} chips" }
                .testTag("bankroll"),
        ) {
            Text("CHIPS", style = MaterialTheme.typography.labelSmall, color = c.onFeltMuted)
            Text(
                chips(bankroll),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = androidx.compose.ui.graphics.lerp(c.onFelt, pulseColor, pulse.value),
                modifier = Modifier.graphicsLayer {
                    val s = 1f + 0.14f * pulse.value
                    scaleX = s; scaleY = s
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                },
            )
        }
        if (ui.settings.showCount) {
            Column(
                Modifier.padding(end = 12.dp).semantics(mergeDescendants = true) {
                    contentDescription = "Running count ${g.runningCount}, true count ${String.format(Locale.US, "%.1f", g.trueCount)}"
                },
                horizontalAlignment = Alignment.End,
            ) {
                Text("RC ${signedCount(g.runningCount)}", style = MaterialTheme.typography.labelLarge, color = c.accent)
                Text("TC ${String.format(Locale.US, "%+.1f", g.trueCount)}", style = MaterialTheme.typography.labelSmall, color = c.onFeltMuted)
            }
        }
        ShoeIndicator(g, Modifier.padding(end = 12.dp))
    }
}

private fun signedCount(n: Int) = if (n > 0) "+$n" else n.toString()

@Composable
private fun ShoeIndicator(g: GameState, modifier: Modifier = Modifier) {
    val c = LocalTableColors.current
    val shoe = g.shoe
    val note = when {
        shoe.needsReshuffle && g.phase == Phase.RoundOver -> "Shuffle next hand"
        shoe.needsReshuffle -> "Cut card out"
        g.justShuffled && g.phase == Phase.Betting -> "New shoe"
        else -> null
    }
    Row(
        modifier.semantics(mergeDescendants = true) {
            contentDescription = "Shoe: ${shoe.remaining} of ${shoe.size} cards left" + (note?.let { ". $it" } ?: "")
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(horizontalAlignment = Alignment.End) {
            Text("${shoe.remaining}/${shoe.size}", style = MaterialTheme.typography.labelLarge, color = c.onFelt)
            // Progress bar with a mark where the cut card sits.
            Box(Modifier.width(72.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.feltLine)) {
                val used = shoe.position.toFloat() / shoe.size
                val cut = shoe.cutIndex.toFloat() / shoe.size
                Box(Modifier.fillMaxHeight().fillMaxWidth(used).background(if (shoe.needsReshuffle) c.accent else c.onFeltMuted))
                Box(Modifier.fillMaxHeight().width(2.dp).graphicsLayer { translationX = 72.dp.toPx() * cut - 1.dp.toPx() }.background(c.lose))
            }
            if (note != null) Text(note, style = MaterialTheme.typography.labelSmall, color = c.accent)
        }
        Spacer(Modifier.width(8.dp))
        ShoeGlyph(Modifier.width(22.dp))
    }
}

// ------------------------------------------------------------ table

@Composable
private fun TableArea(ui: TableUi, vm: BlackjackViewModel, modifier: Modifier) {
    val g = ui.game
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val handCount = g.hands.size.coerceAtLeast(1)
        // Two rows of cards (dealer + player) plus about 210dp of labels, chips and banners.
        val byHeight = (maxHeight - 210.dp) / 2.9f
        val byWidth = when (handCount) {
            1 -> maxWidth / 4.2f
            2 -> maxWidth / 6.5f
            else -> maxWidth / (handCount * 2.9f)
        }
        val cardW = minOf(byHeight, byWidth, 80.dp).coerceAtLeast(40.dp)
        val dealerW = minOf(byHeight, maxWidth / 4.2f, 80.dp).coerceAtLeast(44.dp)
        FeltPrint()
        // Key on the round so new rounds animate their deal, but a rotation or restore does not.
        key(g.round) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                DealerArea(g, dealerW)
                TableRules(g)
                StatusLine(ui)
                PlayerArea(ui, vm, cardW)
            }
        }
    }
}

@Composable
private fun DealerArea(g: GameState, cardW: Dp) {
    val c = LocalTableColors.current
    val visible = g.visibleDealer
    val label = when (visible.size) {
        0 -> ""
        1 -> handValue(visible).total.toString() // just the upcard: "11", not "Soft 11"
        else -> totalLabel(visible, natural = g.holeRevealed && g.dealerNatural)
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (label.isEmpty()) "DEALER" else "DEALER · $label",
            style = MaterialTheme.typography.labelLarge,
            color = c.onFeltMuted,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("dealerTotal"),
        )
        Spacer(Modifier.height(6.dp))
        CardRow(
            cards = g.dealer,
            faceUp = { i -> i != 1 || g.holeRevealed },
            cardW = cardW,
            slideFrom = DpOffset(cardW * 2.2f, -cardW * 0.6f),
            minHeight = true,
        )
    }
}

@Composable
private fun TableRules(g: GameState) {
    val c = LocalTableColors.current
    val r = g.rules
    Text(
        "BLACKJACK PAYS ${r.blackjackPayout.label.replace(":", " TO ")}\n" +
            "DEALER ${if (r.dealerHitsSoft17) "HITS" else "STANDS ON"} SOFT 17 · INSURANCE PAYS 2 TO 1",
        style = MaterialTheme.typography.labelSmall,
        color = c.onFeltMuted.copy(alpha = 0.75f),
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind { tableArcs(c.accent) }
            .padding(top = 6.dp, bottom = 24.dp),
    )
}

/** Cards overlapped left to right. New cards (dealt after this composable appeared) slide in from the shoe. */
@Composable
private fun CardRow(
    cards: List<Card>,
    faceUp: (Int) -> Boolean,
    cardW: Dp,
    slideFrom: DpOffset,
    minHeight: Boolean = false,
) {
    val initial = remember { cards.size }
    val step = cardW * 0.42f
    val width = if (cards.isEmpty()) cardW else cardW + step * (cards.size - 1)
    Box(Modifier.width(width).heightIn(min = if (minHeight) cardW / 0.7f else 0.dp)) {
        cards.forEachIndexed { i, card ->
            key(i) {
                PlayingCard(
                    card = card,
                    faceUp = faceUp(i),
                    width = cardW,
                    modifier = Modifier.graphicsLayer { translationX = (step * i).toPx() },
                    slideFrom = if (i >= initial) slideFrom - DpOffset(step * i, 0.dp) else null,
                )
            }
        }
    }
}

private operator fun DpOffset.minus(o: DpOffset) = DpOffset(x - o.x, y - o.y)

@Composable
private fun StatusLine(ui: TableUi) {
    val c = LocalTableColors.current
    val g = ui.game
    val fb = ui.feedback
    val (text, color) = when {
        fb != null && !fb.correct && g.phase !is Phase.Betting ->
            "Trainer: basic strategy says ${fb.recommended}" to c.lose
        fb != null && fb.correct && g.phase !is Phase.Betting -> "Trainer: ${fb.chosen} ✓ correct" to c.win
        ui.hint != null -> "Hint: ${ui.hint.label}" to c.accent
        g.phase == Phase.InsuranceOffer && ui.settings.hints ->
            "Hint: decline ${if (ui.isEvenMoneyOffer) "even money" else "insurance"}" to c.accent
        g.phase == Phase.Betting && g.justShuffled -> "Fresh shoe shuffled" to c.onFeltMuted
        g.phase == Phase.Betting -> "Place your bet · ${chips(g.rules.minBet)}–${chips(g.rules.maxBet)}" to c.onFeltMuted
        g.phase == Phase.Dealing -> "Dealing…" to c.onFeltMuted
        g.phase == Phase.DealerTurn -> "Dealer plays…" to c.onFeltMuted
        g.phase == Phase.RoundOver && g.insuranceBet > 0 -> "Insurance ${signed(g.insuranceNet)}" to
            (if (g.insuranceNet > 0) c.win else c.lose)
        g.phase is Phase.PlayerTurn && g.hands.size > 1 ->
            "Playing hand ${g.activeHandIndex!! + 1} of ${g.hands.size}" to c.onFeltMuted
        else -> "" to c.onFeltMuted
    }
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = color,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .heightIn(min = 22.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag("status"),
    )
}

@Composable
private fun PlayerArea(ui: TableUi, vm: BlackjackViewModel, cardW: Dp) {
    val g = ui.game
    if (g.phase == Phase.Betting) {
        BetCircle(ui, vm)
        return
    }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Bottom,
    ) {
        g.hands.forEachIndexed { i, hand ->
            key(i) {
                HandView(
                    hand = hand,
                    index = i,
                    count = g.hands.size,
                    active = g.activeHandIndex == i,
                    result = g.results.getOrNull(i),
                    cardW = cardW,
                )
            }
        }
    }
}

@Composable
private fun BetCircle(ui: TableUi, vm: BlackjackViewModel) {
    val c = LocalTableColors.current
    val g = ui.game
    val bet = g.pendingBet
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(bottom = 8.dp)) {
        Box(
            Modifier
                .size(132.dp)
                .clip(CircleShape)
                .border(2.dp, c.onFeltMuted.copy(alpha = 0.6f), CircleShape)
                .clickable(enabled = ui.canRemoveChip, role = Role.Button, onClickLabel = "Remove last chip") { vm.removeChip() }
                .semantics {
                    contentDescription = if (bet == 0) "Bet spot, empty" else "Bet ${chips(bet)}. Tap to remove the last chip"
                }
                .testTag("betSpot"),
            contentAlignment = Alignment.Center,
        ) {
            if (bet == 0) {
                Text("BET", style = MaterialTheme.typography.titleMedium, color = c.onFeltMuted)
            } else {
                ChipStack(g.betChips, 52.dp, enterFromY = 220.dp, maxVisible = 10)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            if (bet == 0) "Tap chips to bet" else "Bet ${chips(bet)}",
            style = MaterialTheme.typography.titleMedium,
            color = c.onFelt,
            modifier = Modifier.testTag("betAmount"),
        )
    }
}

@Composable
private fun HandView(hand: Hand, index: Int, count: Int, active: Boolean, result: HandResult?, cardW: Dp) {
    val c = LocalTableColors.current
    val reduce = LocalReduceMotion.current
    val millis = LocalMotionMillis.current
    val shape = RoundedCornerShape(12.dp)
    val stateText = buildString {
        if (count > 1) append("Hand ${index + 1} of $count. ")
        append(hand.label.ifEmpty { "No cards" })
        append(". Bet ${hand.bet}")
        if (hand.doubled) append(", doubled")
        if (active) append(". Your turn")
        if (result != null) append(". ${result.outcome.label} ${signed(result.net)}")
    }
    // The hand being played glows gently.
    val glow = if (active && !reduce) {
        rememberInfiniteTransition(label = "glow").animateFloat(
            0.35f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "glowAlpha",
        ).value
    } else 1f
    Column(
        Modifier
            .clip(shape)
            .then(if (active) Modifier.border(BorderStroke(2.5.dp, c.accent.copy(alpha = glow)), shape) else Modifier)
            .background(if (active) c.accent.copy(alpha = 0.06f + 0.08f * glow) else Color.Transparent)
            .padding(8.dp)
            .semantics(mergeDescendants = true) { stateDescription = stateText }
            .testTag("hand$index"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            hand.label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (hand.isBust) c.lose else c.onFelt,
            modifier = Modifier.testTag("handTotal$index"),
        )
        Spacer(Modifier.height(4.dp))
        CardRow(
            cards = hand.cards,
            faceUp = { true },
            cardW = cardW,
            slideFrom = DpOffset(cardW * 2.2f, -cardW * 3.2f),
            minHeight = true,
        )
        Spacer(Modifier.height(6.dp))
        // Stake, then payout chips sliding in from the dealer, or the stake sliding away on a loss.
        val lost = result != null && result.net < 0
        val away by animateFloatAsState(if (lost) 1f else 0f, tween(if (reduce) 0 else millis * 2), label = "lost")
        val density = LocalDensity.current
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            ChipStack(
                chipsFor(hand.bet),
                22.dp,
                Modifier.graphicsLayer {
                    translationY = -with(density) { 140.dp.toPx() } * away
                    alpha = 1f - away
                },
                maxVisible = 6,
            )
            if (result != null && result.net > 0) {
                ChipStack(chipsFor(result.net), 22.dp, enterFromY = (-200).dp, maxVisible = 6)
            }
            Text(
                chips(hand.bet) + if (hand.doubled) " ×2" else "",
                style = MaterialTheme.typography.labelLarge,
                color = c.onFeltMuted,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
        AnimatedVisibility(
            result != null,
            enter = if (reduce) fadeIn(tween(0)) else scaleIn(spring(dampingRatio = 0.4f, stiffness = 380f), initialScale = 0.3f) + fadeIn(tween(millis)),
        ) {
            if (result != null) ResultBanner(result, Modifier.padding(top = 6.dp).testTag("result$index"))
        }
    }
}

fun outcomeColor(o: HandOutcome, c: TableColors): Color = when (o) {
    HandOutcome.WIN, HandOutcome.BLACKJACK, HandOutcome.EVEN_MONEY -> c.win
    HandOutcome.PUSH -> c.push
    HandOutcome.LOSE, HandOutcome.BUST, HandOutcome.SURRENDER -> c.lose
}

@Composable
private fun ResultBanner(result: HandResult, modifier: Modifier = Modifier) {
    val c = LocalTableColors.current
    val color = outcomeColor(result.outcome, c)
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.18f))
            .border(1.dp, color, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(result.outcome.label.uppercase(), color = color, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(Modifier.width(8.dp))
        Text(signed(result.net), color = color, fontSize = 13.sp)
    }
}

// ------------------------------------------------------------ controls

@Composable
private fun Controls(ui: TableUi, vm: BlackjackViewModel, modifier: Modifier, landscape: Boolean, scrollable: Boolean = true) {
    val c = LocalTableColors.current
    val shape = if (landscape) RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp) else RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    Box(
        modifier
            .clip(shape)
            .background(c.panel.copy(alpha = if (c.isDark) 0.85f else 0.95f))
            .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth()) {
            when (ui.game.phase) {
                Phase.Betting -> BettingControls(ui, vm)
                Phase.RoundOver -> RoundOverControls(ui, vm)
                else -> ActionControls(ui, vm)
            }
        }
    }
}

@Composable
private fun BettingControls(ui: TableUi, vm: BlackjackViewModel) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        ui.chipEnabled.keys.forEach { v ->
            Chip(
                value = v,
                size = 60.dp,
                enabled = ui.chipEnabled[v] == true,
                onClick = { vm.addChip(v) },
                modifier = Modifier.testTag("chip$v"),
            )
        }
    }
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = vm::clearBet, enabled = ui.canRemoveChip, modifier = Modifier.weight(1f).heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 6.dp)) {
            Text("Clear", maxLines = 1)
        }
        OutlinedButton(onClick = { vm.rebet(1) }, enabled = ui.canRebet, modifier = Modifier.weight(1f).heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 6.dp)) {
            Text("Rebet", maxLines = 1)
        }
        OutlinedButton(
            onClick = { vm.rebet(2) },
            enabled = ui.canRebetDouble,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics { contentDescription = "Rebet times two" },
            contentPadding = PaddingValues(horizontal = 6.dp),
        ) {
            Text("Rebet×2", maxLines = 1, fontSize = 13.sp)
        }
    }
    Spacer(Modifier.height(8.dp))
    GameButton(
        text = if (ui.game.pendingBet > 0) "Deal · ${chips(ui.game.pendingBet)}" else "Deal",
        color = LocalTableColors.current.accent,
        onClick = vm::deal,
        enabled = ui.canDeal,
        textStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        modifier = Modifier.fillMaxWidth().height(58.dp).testTag("deal"),
    )
}

@Composable
private fun ActionControls(ui: TableUi, vm: BlackjackViewModel) {
    @Composable
    fun ActionButton(action: PlayerAction, color: Color, modifier: Modifier, big: Boolean) {
        val hinted = ui.hint == action
        val description = action.label + if (hinted) ", recommended" else ""
        GameButton(
            text = (if (hinted) "★ " else "") + action.label,
            color = color,
            onClick = { vm.act(action) },
            enabled = action in ui.legal,
            // The hint is a star plus a bright ring that contrasts with every button colour.
            outline = if (hinted) Color.White else null,
            textStyle = if (big) MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            else MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
            modifier = modifier.semantics { contentDescription = description }.testTag("action_${action.name}"),
        )
    }
    // Stand on the left, Hit on the right.
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ActionButton(PlayerAction.STAND, ActionColors.Stand, Modifier.weight(1f).height(58.dp), big = true)
        ActionButton(PlayerAction.HIT, ActionColors.Hit, Modifier.weight(1f).height(58.dp), big = true)
    }
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ActionButton(PlayerAction.DOUBLE, ActionColors.Double, Modifier.weight(1f).height(50.dp), big = false)
        ActionButton(PlayerAction.SPLIT, ActionColors.Split, Modifier.weight(1f).height(50.dp), big = false)
        ActionButton(PlayerAction.SURRENDER, ActionColors.Surrender, Modifier.weight(1.3f).height(50.dp), big = false)
    }
}

@Composable
private fun RoundOverControls(ui: TableUi, vm: BlackjackViewModel) {
    val c = LocalTableColors.current
    val net = ui.game.roundNet
    val (word, color) = when {
        net > 0 -> "You won" to c.win
        net < 0 -> "You lost" to c.lose
        else -> "Push" to c.push
    }
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }.testTag("roundResult"),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(word, style = MaterialTheme.typography.titleMedium, color = color)
        if (net != 0) {
            Spacer(Modifier.width(8.dp))
            Text(signed(net), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = color)
        }
    }
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = vm::nextRound, modifier = Modifier.weight(1f).height(56.dp).testTag("newBet")) {
            Text("New bet", maxLines = 1)
        }
        GameButton(
            text = "Rebet ${chips(ui.game.lastBet)}",
            color = c.accent,
            onClick = vm::rebetAndDeal,
            enabled = ui.canRebetAndDeal,
            textStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.weight(1f).height(56.dp).testTag("rebetDeal"),
        )
    }
}

// ------------------------------------------------------------ dialogs

@Composable
private fun Dialogs(ui: TableUi, vm: BlackjackViewModel, onBack: () -> Unit) {
    val g = ui.game
    if (g.phase == Phase.InsuranceOffer) {
        val even = ui.isEvenMoneyOffer
        AlertDialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
            title = { Text(if (even) "Even money?" else "Insurance?") },
            text = {
                Column {
                    Text(
                        if (even) {
                            "You have blackjack and the dealer shows an Ace. Take a sure 1:1 payout now " +
                                "(+${chips(g.hands[0].bet)}), or play on for ${g.rules.blackjackPayout.label} and risk a push."
                        } else {
                            "The dealer shows an Ace. Insurance costs ${chips(ui.insuranceCost)} and pays 2:1 " +
                                "if the dealer has blackjack."
                        }
                    )
                    if (!even && !ui.canTakeInsurance) {
                        Spacer(Modifier.height(8.dp))
                        Text("Not enough chips for insurance.", color = MaterialTheme.colorScheme.error)
                    }
                    if (ui.settings.hints) {
                        Spacer(Modifier.height(8.dp))
                        Text("Hint: basic strategy always declines.", color = MaterialTheme.colorScheme.primary)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.resolveInsurance(true) }, enabled = ui.canTakeInsurance, modifier = Modifier.testTag("takeInsurance")) {
                    Text(if (even) "Take even money" else "Insure ${chips(ui.insuranceCost)}")
                }
            },
            dismissButton = {
                TextButton(onClick = { vm.resolveInsurance(false) }, modifier = Modifier.testTag("declineInsurance")) {
                    Text(if (even) "No thanks" else "No insurance")
                }
            },
        )
    }
    if (ui.isBroke) {
        AlertDialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
            title = { Text("Out of chips") },
            text = {
                Text(
                    "You don't have enough for the ${chips(g.rules.minBet)} minimum. Take a free refill to " +
                        "${chips(com.blackjack.engine.STARTING_BANKROLL)} chips? Refills are counted in your stats."
                )
            },
            confirmButton = { TextButton(onClick = vm::refill, modifier = Modifier.testTag("refill")) { Text("Refill") } },
            dismissButton = { TextButton(onClick = onBack) { Text("Leave table") } },
        )
    }
}
