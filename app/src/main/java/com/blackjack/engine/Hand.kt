package com.blackjack.engine

import kotlinx.serialization.Serializable

/** A blackjack total. [isSoft] means an Ace is currently counted as 11. */
data class HandValue(val total: Int, val isSoft: Boolean) {
    val isBust: Boolean get() = total > 21
}

/** Aces count as 11 unless that would bust; at most one Ace can ever be the soft 11. */
fun handValue(cards: List<Card>): HandValue {
    val hard = cards.sumOf { it.rank.points }
    return if (cards.any { it.rank.isAce } && hard + 10 <= 21) HandValue(hard + 10, true)
    else HandValue(hard, false)
}

fun isNatural(cards: List<Card>): Boolean = cards.size == 2 && handValue(cards).total == 21

/** "Soft 17", "17", "Bust 23", "Blackjack". */
fun totalLabel(cards: List<Card>, natural: Boolean): String {
    if (cards.isEmpty()) return ""
    val v = handValue(cards)
    return when {
        natural -> "Blackjack"
        v.isBust -> "Bust ${v.total}"
        v.isSoft && v.total < 21 -> "Soft ${v.total}"
        else -> v.total.toString()
    }
}

@Serializable
data class Hand(
    val cards: List<Card> = emptyList(),
    val bet: Int,
    val doubled: Boolean = false,
    val fromSplit: Boolean = false,
    /** Created by splitting Aces: one card only, no hit, no re-split, 21 pays 1:1. */
    val splitAces: Boolean = false,
    val surrendered: Boolean = false,
    val finished: Boolean = false,
) {
    val value: HandValue get() = handValue(cards)
    val isBust: Boolean get() = value.isBust

    /** A natural only counts on the original two cards, never after a split. */
    val isNatural: Boolean get() = !fromSplit && isNatural(cards)

    val label: String get() = totalLabel(cards, isNatural)
}
