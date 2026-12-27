package com.blackjack.engine

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt
import kotlin.random.Random

/** An immutable shoe: [cards] in deal order, [position] is the next card to deal. */
@Serializable
data class Shoe(
    val cards: List<Card>,
    val position: Int = 0,
    /** Once [position] reaches this index the shoe is reshuffled before the next round. */
    val cutIndex: Int,
    val decks: Int,
) {
    val size: Int get() = cards.size
    val remaining: Int get() = cards.size - position
    val needsReshuffle: Boolean get() = position >= cutIndex
    val cardsUntilCut: Int get() = (cutIndex - position).coerceAtLeast(0)

    fun draw(): Pair<Card, Shoe> {
        check(remaining > 0) { "Shoe is empty" }
        return cards[position] to copy(position = position + 1)
    }

    companion object {
        fun orderedDecks(decks: Int): List<Card> =
            List(decks) { Suit.entries.flatMap { s -> Rank.entries.map { r -> Card(r, s) } } }.flatten()

        /**
         * A freshly shuffled shoe. [exclude] removes cards that are still on the table, so a
         * mid-round reshuffle never puts a duplicate card into play.
         */
        fun shuffled(decks: Int, penetration: Double, random: Random, exclude: List<Card> = emptyList()): Shoe {
            val pool = orderedDecks(decks).toMutableList()
            exclude.forEach { pool.remove(it) }
            val cards = pool.shuffled(random)
            val cut = (cards.size * penetration).roundToInt().coerceIn(1, cards.size)
            return Shoe(cards, 0, cut, decks)
        }

        /** A shoe dealt in exactly this order (for tests); the cut card sits at the end. */
        fun stacked(cards: List<Card>, decks: Int = 1): Shoe = Shoe(cards, 0, cards.size, decks)
    }
}
