package com.blackjack.engine

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed interface Phase {
    @Serializable @SerialName("betting") data object Betting : Phase
    @Serializable @SerialName("dealing") data object Dealing : Phase
    @Serializable @SerialName("insurance") data object InsuranceOffer : Phase
    @Serializable @SerialName("player") data class PlayerTurn(val handIndex: Int) : Phase
    @Serializable @SerialName("dealer") data object DealerTurn : Phase
    @Serializable @SerialName("settlement") data object Settlement : Phase
    @Serializable @SerialName("over") data object RoundOver : Phase
}

enum class PlayerAction(val label: String) {
    HIT("Hit"),
    STAND("Stand"),
    DOUBLE("Double"),
    SPLIT("Split"),
    SURRENDER("Surrender"),
}

enum class HandOutcome(val label: String) {
    WIN("Win"),
    LOSE("Lose"),
    PUSH("Push"),
    BLACKJACK("Blackjack"),
    BUST("Bust"),
    SURRENDER("Surrender"),
    EVEN_MONEY("Even money"),
}

/** [net] is the chip change for the hand: +winnings, 0 for a push, −stake lost. */
@Serializable
data class HandResult(val outcome: HandOutcome, val net: Int)

const val STARTING_BANKROLL = 1000

@Serializable
data class GameState(
    val rules: GameRules = GameRules(),
    val shoe: Shoe,
    /** Chips in the player's rack. Bets are taken out of it as soon as they're placed. */
    val bankroll: Int = STARTING_BANKROLL,
    val phase: Phase = Phase.Betting,
    /** Chips placed for the next round, in the order they were placed. */
    val betChips: List<Int> = emptyList(),
    val lastBetChips: List<Int> = emptyList(),
    val hands: List<Hand> = emptyList(),
    val dealer: List<Card> = emptyList(),
    val holeRevealed: Boolean = false,
    val insuranceBet: Int = 0,
    val evenMoney: Boolean = false,
    val results: List<HandResult> = emptyList(),
    val insuranceNet: Int = 0,
    /** Hi-Lo running count of every card the player has seen since the last shuffle. */
    val runningCount: Int = 0,
    /** True from a reshuffle until the next round is dealt, so the UI can say so. */
    val justShuffled: Boolean = false,
    /** Counts rounds dealt; lets the UI tell a fresh deal from a restored one. */
    val round: Int = 0,
) {
    val pendingBet: Int get() = betChips.sum()
    val lastBet: Int get() = lastBetChips.sum()
    val dealerUp: Card? get() = dealer.firstOrNull()
    val activeHandIndex: Int? get() = (phase as? Phase.PlayerTurn)?.handIndex
    val activeHand: Hand? get() = activeHandIndex?.let { hands.getOrNull(it) }
    val roundNet: Int get() = results.sumOf { it.net } + insuranceNet
    val dealerNatural: Boolean get() = isNatural(dealer)

    /** Dealer cards the player can see (the hole card stays hidden until revealed). */
    val visibleDealer: List<Card> get() = if (holeRevealed) dealer else dealer.take(1)

    /** Chips the player owns in total: the rack plus everything on the table. */
    val chipsOwned: Int
        get() = bankroll + pendingBet + hands.sumOf { it.bet } + insuranceBet

    /** Hi-Lo true count: running count per deck still in the shoe. */
    val trueCount: Double
        get() = runningCount / (shoe.remaining / 52.0).coerceAtLeast(0.5)
}
