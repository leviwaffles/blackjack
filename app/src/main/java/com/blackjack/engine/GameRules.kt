package com.blackjack.engine

import kotlinx.serialization.Serializable

enum class BlackjackPayout(val numerator: Int, val denominator: Int, val label: String) {
    THREE_TO_TWO(3, 2, "3:2"),
    SIX_TO_FIVE(6, 5, "6:5");

    /** Winnings on a natural, rounded down to whole chips. */
    fun winnings(bet: Int): Int = bet * numerator / denominator
}

enum class DoubleRule(val label: String) {
    ANY_TWO("Any two cards"),
    NINE_TO_ELEVEN("9–11 only"),
}

/**
 * The four chip denominations on the rack. Each set comes with table limits that suit it;
 * picking a set in Settings applies them (they can still be changed afterwards).
 */
enum class ChipSet(val label: String, val values: List<Int>, val minBet: Int, val maxBet: Int) {
    LOW("Low", listOf(1, 5, 25, 100), 1, 500),
    STANDARD("Standard", listOf(5, 25, 100, 500), 5, 1_000),
    HIGH("High roller", listOf(100, 500, 1_000, 5_000), 100, 25_000),
    VIP("VIP", listOf(1_000, 5_000, 25_000, 100_000), 1_000, 100_000);

    companion object {
        /** Every denomination in any set, smallest first. */
        val ALL_VALUES: List<Int> = entries.flatMap { it.values }.distinct().sorted()
    }
}

@Serializable
data class GameRules(
    val decks: Int = 6,
    /** Fraction of the shoe dealt before the cut card comes out. */
    val penetration: Double = 0.75,
    val dealerHitsSoft17: Boolean = false,
    val blackjackPayout: BlackjackPayout = BlackjackPayout.THREE_TO_TWO,
    val doubleRule: DoubleRule = DoubleRule.ANY_TWO,
    val doubleAfterSplit: Boolean = true,
    val maxHands: Int = 4,
    val splitUnlikeTens: Boolean = true,
    val lateSurrender: Boolean = true,
    val minBet: Int = 5,
    val maxBet: Int = 1000,
    val chipSet: ChipSet = ChipSet.STANDARD,
) {
    /** Switches the rack to [set] and adopts that set's table limits. */
    fun withChipSet(set: ChipSet): GameRules = copy(chipSet = set, minBet = set.minBet, maxBet = set.maxBet)

    companion object {
        val DECK_OPTIONS = listOf(1, 2, 4, 6, 8)
        val MIN_BET_OPTIONS = listOf(1, 5, 25, 100, 1_000)
        val MAX_BET_OPTIONS = listOf(500, 1_000, 5_000, 25_000, 100_000)
    }
}
