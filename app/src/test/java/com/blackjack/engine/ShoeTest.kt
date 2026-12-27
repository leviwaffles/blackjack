package com.blackjack.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ShoeTest {

    @Test fun `each deck count holds exactly that many copies of every card`() {
        for (decks in GameRules.DECK_OPTIONS) {
            val shoe = Shoe.shuffled(decks, 0.75, Random(decks))
            assertEquals(52 * decks, shoe.size)
            shoe.cards.groupingBy { it }.eachCount().values.forEach { assertEquals(decks, it) }
        }
    }

    @Test fun `same seed gives same order, different seed differs`() {
        val a = Shoe.shuffled(6, 0.75, Random(7))
        val b = Shoe.shuffled(6, 0.75, Random(7))
        val c = Shoe.shuffled(6, 0.75, Random(8))
        assertEquals(a, b)
        assertNotEquals(a.cards, c.cards)
    }

    @Test fun `cut card sits at 75 percent`() {
        val shoe = Shoe.shuffled(6, 0.75, Random(1))
        assertEquals(234, shoe.cutIndex)
        var s = shoe
        repeat(233) { s = s.draw().second }
        assertFalse(s.needsReshuffle)
        s = s.draw().second
        assertTrue(s.needsReshuffle)
    }

    @Test fun `reshuffle happens between rounds once the cut card is out`() {
        val e = BlackjackEngine(Random(3))
        var s = e.newGame(GameRules(decks = 1))
        var reshuffles = 0
        repeat(200) {
            if (e.isBroke(s)) s = e.refill(s)
            s = e.addChip(s, 5)
            s = e.deal(s)
            while (s.phase == Phase.Dealing) s = e.dealStep(s)
            if (s.phase == Phase.InsuranceOffer) s = e.resolveInsurance(s, take = false)
            while (s.phase is Phase.PlayerTurn) s = e.act(s, PlayerAction.STAND)
            while (s.phase == Phase.DealerTurn) s = e.dealerStep(s)
            s = e.settle(s)
            val before = s.shoe
            s = e.nextRound(s)
            if (before.needsReshuffle) {
                reshuffles++
                assertTrue(s.justShuffled)
                assertEquals(0, s.shoe.position)
                assertEquals(0, s.runningCount)
            } else {
                assertEquals(before, s.shoe)
            }
        }
        assertTrue(reshuffles > 10)
    }

    @Test fun `no more copies of a card in play than there are decks`() {
        // Within one shoe (between shuffles) no card appears more often than the deck count.
        val e = BlackjackEngine(Random(11))
        var s = e.newGame(GameRules(decks = 2))
        val seen = mutableMapOf<Card, Int>()
        repeat(300) {
            if (e.isBroke(s)) s = e.refill(s)
            s = e.addChip(s, 5)
            s = e.deal(s)
            while (s.phase == Phase.Dealing) s = e.dealStep(s)
            if (s.phase == Phase.InsuranceOffer) s = e.resolveInsurance(s, take = false)
            while (s.phase is Phase.PlayerTurn) {
                val legal = e.legalActions(s)
                s = e.act(s, if (PlayerAction.SPLIT in legal) PlayerAction.SPLIT else PlayerAction.HIT)
            }
            while (s.phase == Phase.DealerTurn) s = e.dealerStep(s)
            s = e.settle(s)
            (s.dealer + s.hands.flatMap { it.cards }).forEach { seen[it] = (seen[it] ?: 0) + 1 }
            seen.values.forEach { assertTrue("card over-dealt", it <= 2) }
            s = e.nextRound(s)
            if (s.justShuffled) seen.clear()
        }
    }

    @Test fun `empty shoe mid round reshuffles without duplicating cards on the table`() {
        // Opening four cards and nothing else: the first hit has to come from a fresh shoe.
        var s = dealt("8S", "7H", "8D", "10C", rules = GameRules(decks = 1))
        assertEquals(0, s.shoe.remaining)
        s = s.act(PlayerAction.HIT)
        val onTable = s.dealer + s.hands.flatMap { it.cards }
        val pool = onTable + s.shoe.cards.drop(s.shoe.position)
        // The new shoe leaves out the four cards on the table, so table + shoe is exactly one deck.
        assertEquals(48, s.shoe.size)
        assertEquals(52, pool.size)
        assertEquals(Shoe.orderedDecks(1).toSet(), pool.toSet())
    }

    @Test fun `card codes round trip`() {
        Shoe.orderedDecks(1).forEach { assertEquals(it, Card.parse(it.code)) }
    }
}
