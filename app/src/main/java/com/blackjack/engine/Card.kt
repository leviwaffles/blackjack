package com.blackjack.engine

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

enum class Suit(val symbol: String, val code: Char, val displayName: String, val isRed: Boolean) {
    SPADES("♠", 'S', "Spades", false),
    HEARTS("♥", 'H', "Hearts", true),
    DIAMONDS("♦", 'D', "Diamonds", true),
    CLUBS("♣", 'C', "Clubs", false),
}

enum class Rank(val label: String, val displayName: String, val points: Int) {
    ACE("A", "Ace", 1),
    TWO("2", "Two", 2),
    THREE("3", "Three", 3),
    FOUR("4", "Four", 4),
    FIVE("5", "Five", 5),
    SIX("6", "Six", 6),
    SEVEN("7", "Seven", 7),
    EIGHT("8", "Eight", 8),
    NINE("9", "Nine", 9),
    TEN("10", "Ten", 10),
    JACK("J", "Jack", 10),
    QUEEN("Q", "Queen", 10),
    KING("K", "King", 10);

    val isAce: Boolean get() = this == ACE
    val isTenValue: Boolean get() = points == 10

    /** Hi-Lo count tag: 2–6 are +1, 7–9 are 0, tens and Aces are −1. */
    val hiLo: Int
        get() = when (points) {
            in 2..6 -> 1
            in 7..9 -> 0
            else -> -1
        }
}

/** One playing card. Serialized compactly as rank label + suit code, e.g. "10H" or "AS". */
@Serializable(with = CardSerializer::class)
data class Card(val rank: Rank, val suit: Suit) {
    val description: String get() = "${rank.displayName} of ${suit.displayName}"
    val code: String get() = "${rank.label}${suit.code}"
    override fun toString(): String = "${rank.label}${suit.symbol}"

    companion object {
        fun parse(code: String): Card {
            val suit = Suit.entries.first { it.code == code.last() }
            val rank = Rank.entries.first { it.label == code.dropLast(1) }
            return Card(rank, suit)
        }
    }
}

object CardSerializer : KSerializer<Card> {
    override val descriptor = PrimitiveSerialDescriptor("com.blackjack.Card", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: Card) = encoder.encodeString(value.code)
    override fun deserialize(decoder: Decoder): Card = Card.parse(decoder.decodeString())
}
