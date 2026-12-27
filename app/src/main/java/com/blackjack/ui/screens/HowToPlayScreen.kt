package com.blackjack.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blackjack.engine.DoubleRule
import com.blackjack.engine.STARTING_BANKROLL
import com.blackjack.ui.BlackjackViewModel
import com.blackjack.ui.components.Page
import com.blackjack.ui.components.SectionTitle
import com.blackjack.ui.components.chips
import com.blackjack.ui.theme.LocalTableColors

/** The rules and payouts, written from the table rules currently selected in Settings. */
@Composable
fun HowToPlayScreen(vm: BlackjackViewModel, onBack: () -> Unit) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val r = s.rules
    val bj = r.blackjackPayout
    val decks = if (r.decks == 1) "a single deck" else "${r.decks} decks"

    Page("How to play", onBack) {
        SectionTitle("The goal")
        Para(
            "Beat the dealer by finishing closer to 21 without going over. Number cards count their value, " +
                "J, Q and K count 10, and an Ace counts 11 unless that would put you over 21, then it counts 1. " +
                "A hand with an Ace counted as 11 is \"soft\" (A-6 is Soft 17): it can't bust on the next card."
        )
        SectionTitle("A round")
        Para(
            "Tap chips to build a bet between ${chips(r.minBet)} and ${chips(r.maxBet)}, then Deal. You and the " +
                "dealer get two cards each; one dealer card stays face down. When the dealer shows an Ace or a " +
                "ten-value card they check for blackjack first, and if they have it the round ends at once."
        )
        SectionTitle("Your moves")
        Para("Hit: take another card. Stand: keep your total.")
        Para(
            "Double: double your bet, take exactly one more card and stand. Allowed on " +
                (if (r.doubleRule == DoubleRule.ANY_TWO) "any first two cards" else "a first-two-card total of 9, 10 or 11") +
                (if (r.doubleAfterSplit) ", including after a split." else ", but not after a split.")
        )
        Para(
            "Split: when your first two cards are a pair, add a second bet and play them as two hands, up to " +
                "${r.maxHands} hands. " +
                (if (r.splitUnlikeTens) "Any two ten-value cards count as a pair (K-Q). " else "Ten-value cards must match exactly (K-K). ") +
                "Split Aces get one card each, can't be hit or split again, and 21 on them pays 1:1, not blackjack."
        )
        if (r.lateSurrender) {
            Para("Surrender: on your first two cards (after the dealer has checked for blackjack), give up the hand and get half your bet back.")
        }
        SectionTitle("The dealer")
        Para(
            "The dealer must hit 16 or less and stand on 17 or more. " +
                (if (r.dealerHitsSoft17) "This table: the dealer hits soft 17." else "This table: the dealer stands on soft 17.")
        )
        SectionTitle("Payouts")
        Para(
            "Win: 1:1. Blackjack (an Ace and a ten-value card as your first two cards): ${bj.label}. " +
                "Push (same total as the dealer): your bet comes back. Bust or lose: you lose the bet. " +
                "Odd amounts are rounded down to whole chips (a 25 bet pays ${bj.winnings(25)} on blackjack)."
        )
        Para(
            "Insurance: when the dealer shows an Ace you can bet half your stake that they have blackjack. " +
                "It pays 2:1. If you have blackjack yourself you're offered even money instead: a guaranteed 1:1 now."
        )
        SectionTitle("The shoe")
        Para(
            "Cards come from $decks, reshuffled once about ${(r.penetration * 100).toInt()}% of the shoe has been " +
                "dealt (the cut card). The indicator at the top right shows the cards left and the cut card."
        )
        SectionTitle("Practice tools")
        Para(
            "Strategy hints show the basic-strategy move for your hand under these rules. Trainer mode grades " +
                "every decision and keeps an accuracy score in Stats. The Hi-Lo count shows the running count " +
                "(2–6 are +1, 7–9 are 0, tens and Aces are −1) and the true count (running count per deck left). " +
                "The hints use the multi-deck chart for every deck count; one- and two-deck play has a few small differences."
        )
        SectionTitle("Chips")
        Para(
            "Pick a chip set in Settings (Low, Standard, High roller or VIP); each brings table limits to match. " +
                "You start with ${chips(STARTING_BANKROLL)} chips. If you run out, you get a free refill to " +
                "${chips(STARTING_BANKROLL)}; Stats counts how many you've taken. Your chips and any hand in progress " +
                "are saved after every move."
        )
    }
}

@Composable
private fun Para(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = LocalTableColors.current.onFelt)
}
