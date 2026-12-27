package com.blackjack.data

import com.blackjack.engine.HandOutcome
import com.blackjack.engine.HandResult
import org.junit.Assert.assertEquals
import org.junit.Test

class StatsTest {

    private fun r(o: HandOutcome, net: Int) = HandResult(o, net)

    @Test fun `counts every hand including splits`() {
        val s = Stats().record(listOf(r(HandOutcome.WIN, 100), r(HandOutcome.BUST, -100), r(HandOutcome.PUSH, 0)), 0, 1000)
        assertEquals(3, s.handsPlayed)
        assertEquals(1, s.wins)
        assertEquals(1, s.losses)
        assertEquals(1, s.pushes)
        assertEquals(0, s.currentStreak) // net zero round doesn't move the streak
    }

    @Test fun `blackjacks surrenders and records`() {
        var s = Stats()
        s = s.record(listOf(r(HandOutcome.BLACKJACK, 150)), 150, 1150)
        s = s.record(listOf(r(HandOutcome.SURRENDER, -50)), -50, 1100)
        assertEquals(1, s.blackjacks)
        assertEquals(1, s.surrenders)
        assertEquals(150, s.biggestWin)
        assertEquals(1150, s.biggestBankroll)
        assertEquals(50.0, s.pct(s.wins), 0.001)
    }

    @Test fun `streaks`() {
        var s = Stats()
        repeat(3) { s = s.record(listOf(r(HandOutcome.WIN, 10)), 10, 1000) }
        assertEquals(3, s.currentStreak)
        s = s.record(listOf(r(HandOutcome.LOSE, -10)), -10, 1000)
        s = s.record(listOf(r(HandOutcome.LOSE, -10)), -10, 1000)
        assertEquals(-2, s.currentStreak)
        assertEquals(3, s.bestWinStreak)
        assertEquals(2, s.worstLossStreak)
        s = s.record(listOf(r(HandOutcome.WIN, 10)), 10, 1000)
        assertEquals(1, s.currentStreak)
    }
}
