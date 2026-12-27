package com.blackjack.engine

import com.blackjack.engine.PlayerAction.DOUBLE
import com.blackjack.engine.PlayerAction.HIT
import com.blackjack.engine.PlayerAction.SPLIT
import com.blackjack.engine.PlayerAction.STAND
import com.blackjack.engine.PlayerAction.SURRENDER
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class BasicStrategyTest {

    private val s17 = GameRules()
    private val h17 = GameRules(dealerHitsSoft17 = true)
    private val noDas = GameRules(doubleAfterSplit = false)
    private val all = PlayerAction.entries.toSet()
    private val noSurrender = all - SURRENDER
    private val hitStand = setOf(HIT, STAND)

    private fun rec(hand: String, up: String, rules: GameRules = s17, legal: Set<PlayerAction> = all): PlayerAction? {
        val h = Hand(cards(*hand.split(",").toTypedArray()), 100)
        return BasicStrategy.recommend(h, Card.parse(up), rules, legal)
    }

    @Test fun `hard totals`() {
        assertEquals(HIT, rec("5S,3H", "6D"))
        assertEquals(DOUBLE, rec("5S,4H", "3D"))
        assertEquals(HIT, rec("5S,4H", "2D"))
        assertEquals(DOUBLE, rec("6S,4H", "9D"))
        assertEquals(HIT, rec("6S,4H", "10D"))
        assertEquals(HIT, rec("10S,2H", "2D"))
        assertEquals(STAND, rec("10S,2H", "4D"))
        assertEquals(STAND, rec("10S,6H", "6D"))
        assertEquals(HIT, rec("10S,6H", "7D"))
        assertEquals(STAND, rec("10S,8H", "AD", h17))
        assertEquals(STAND, rec("10S,QH", "AD", h17))
    }

    @Test fun `eleven against an ace depends on S17 or H17`() {
        assertEquals(DOUBLE, rec("6S,5H", "10D"))
        assertEquals(HIT, rec("6S,5H", "AD", s17))
        assertEquals(DOUBLE, rec("6S,5H", "AD", h17))
    }

    @Test fun `surrender spots with fallbacks`() {
        assertEquals(SURRENDER, rec("10S,6H", "10D"))
        assertEquals(HIT, rec("10S,6H", "10D", legal = noSurrender))
        assertEquals(SURRENDER, rec("10S,5H", "KD"))
        assertEquals(HIT, rec("10S,5H", "AD", s17))
        assertEquals(SURRENDER, rec("10S,5H", "AD", h17))
        assertEquals(STAND, rec("10S,7H", "AD", s17))
        assertEquals(SURRENDER, rec("10S,7H", "AD", h17))
        assertEquals(STAND, rec("10S,7H", "AD", h17, legal = noSurrender))
    }

    @Test fun `soft totals`() {
        assertEquals(HIT, rec("AS,2H", "4D"))
        assertEquals(DOUBLE, rec("AS,2H", "5D"))
        assertEquals(DOUBLE, rec("AS,6H", "3D"))
        assertEquals(STAND, rec("AS,7H", "2D", s17))
        assertEquals(DOUBLE, rec("AS,7H", "2D", h17))
        assertEquals(DOUBLE, rec("AS,7H", "6D"))
        assertEquals(STAND, rec("AS,7H", "8D"))
        assertEquals(HIT, rec("AS,7H", "9D"))
        assertEquals(STAND, rec("AS,8H", "6D", s17))
        assertEquals(DOUBLE, rec("AS,8H", "6D", h17))
        assertEquals(STAND, rec("AS,9H", "6D"))
    }

    @Test fun `double fallbacks when doubling isn't allowed`() {
        // Ds means stand when you can't double; D means hit.
        assertEquals(STAND, rec("AS,3H,4D", "4D", legal = hitStand)) // soft 18 three cards
        assertEquals(HIT, rec("2S,3H,6D", "6D", legal = hitStand)) // hard 11 three cards
    }

    @Test fun `pairs`() {
        assertEquals(SPLIT, rec("AS,AH", "AD"))
        assertEquals(STAND, rec("KS,QH", "6D"))
        assertEquals(STAND, rec("10S,10H", "5D"))
        assertEquals(SPLIT, rec("9S,9H", "8D"))
        assertEquals(STAND, rec("9S,9H", "7D"))
        assertEquals(STAND, rec("9S,9H", "AD"))
        assertEquals(SPLIT, rec("8S,8H", "10D"))
        assertEquals(SPLIT, rec("8S,8H", "AD", s17))
        assertEquals(SURRENDER, rec("8S,8H", "AD", h17))
        assertEquals(SPLIT, rec("8S,8H", "AD", h17, legal = noSurrender))
        assertEquals(SPLIT, rec("7S,7H", "7D"))
        assertEquals(HIT, rec("7S,7H", "8D"))
        assertEquals(DOUBLE, rec("5S,5H", "9D"))
        assertEquals(SPLIT, rec("6S,6H", "2D"))
        assertEquals(HIT, rec("6S,6H", "2D", noDas))
        assertEquals(SPLIT, rec("4S,4H", "5D"))
        assertEquals(HIT, rec("4S,4H", "5D", noDas))
        assertEquals(SPLIT, rec("2S,2H", "2D"))
        assertEquals(HIT, rec("2S,2H", "2D", noDas))
        assertEquals(SPLIT, rec("3S,3H", "7D"))
        assertEquals(HIT, rec("3S,3H", "8D"))
    }

    @Test fun `pairs fall back to totals when splitting isn't legal`() {
        val noSplit = all - SPLIT
        assertEquals(SURRENDER, rec("8S,8H", "10D", legal = noSplit))
        assertEquals(HIT, rec("8S,8H", "10D", legal = noSplit - SURRENDER))
        assertEquals(HIT, rec("AS,AH", "6D", legal = hitStand)) // soft 12
        assertEquals(STAND, rec("9S,9H", "8D", legal = noSplit))
    }

    @Test fun `nothing to recommend without legal moves`() {
        assertNull(rec("10S,7H", "6D", legal = emptySet()))
        assertFalse(BasicStrategy.TAKE_INSURANCE)
    }
}
