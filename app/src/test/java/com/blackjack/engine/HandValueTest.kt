package com.blackjack.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HandValueTest {

    @Test fun `hard totals add face values`() {
        assertEquals(HandValue(19, false), handValue(cards("10S", "9H")))
        assertEquals(HandValue(20, false), handValue(cards("KS", "QH")))
    }

    @Test fun `ace counts eleven when it fits`() {
        assertEquals(HandValue(17, true), handValue(cards("AS", "6H")))
        assertEquals(HandValue(21, true), handValue(cards("AS", "KH")))
    }

    @Test fun `soft hand turns hard instead of busting`() {
        // A-6 is soft 17; hitting a 10 makes it hard 17, not 27.
        assertEquals(HandValue(17, false), handValue(cards("AS", "6H", "10D")))
        assertEquals(HandValue(12, false), handValue(cards("AS", "6H", "5D")))
    }

    @Test fun `multiple aces only one can be eleven`() {
        assertEquals(HandValue(12, true), handValue(cards("AS", "AH")))
        assertEquals(HandValue(13, true), handValue(cards("AS", "AH", "AD")))
        assertEquals(HandValue(14, true), handValue(cards("AS", "AH", "AD", "AC")))
        assertEquals(HandValue(21, true), handValue(cards("AS", "AH", "9D")))
        assertEquals(HandValue(12, false), handValue(cards("AS", "AH", "10D")))
        assertEquals(HandValue(21, false), handValue(cards("AS", "AH", "9D", "10C")))
    }

    @Test fun `soft to hard transition across several hits`() {
        val steps = listOf("AS", "2H", "3D", "9C", "5S").runningFold(emptyList<String>()) { acc, c -> acc + c }.drop(2)
        val values = steps.map { handValue(cards(*it.toTypedArray())) }
        assertEquals(
            listOf(HandValue(13, true), HandValue(16, true), HandValue(15, false), HandValue(20, false)),
            values,
        )
    }

    @Test fun `bust above 21`() {
        assertTrue(handValue(cards("10S", "9H", "5D")).isBust)
        assertFalse(handValue(cards("10S", "AH", "KD")).isBust)
    }

    @Test fun `labels show soft totals and blackjack`() {
        assertEquals("Soft 17", hand("AS", "6H").label)
        assertEquals("17", hand("10S", "7H").label)
        assertEquals("21", hand("AS", "6H", "4D").label)
        assertEquals("Blackjack", hand("AS", "KH").label)
        assertEquals("Bust 24", hand("10S", "4H", "KD").label)
    }

    @Test fun `natural only on first two unsplit cards`() {
        assertTrue(hand("AS", "KH").isNatural)
        assertFalse(hand("7S", "7H", "7D").isNatural) // 21 from three cards
        assertFalse(hand("AS", "KH", fromSplit = true).isNatural) // 21 on a split hand
    }
}
