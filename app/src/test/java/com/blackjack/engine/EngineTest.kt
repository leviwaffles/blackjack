package com.blackjack.engine

import com.blackjack.engine.PlayerAction.DOUBLE
import com.blackjack.engine.PlayerAction.HIT
import com.blackjack.engine.PlayerAction.SPLIT
import com.blackjack.engine.PlayerAction.STAND
import com.blackjack.engine.PlayerAction.SURRENDER
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineTest {

    private val h17 = GameRules(dealerHitsSoft17 = true)
    private val sixToFive = GameRules(blackjackPayout = BlackjackPayout.SIX_TO_FIVE)

    private fun outcomes(s: GameState) = s.results.map { it.outcome }

    // ------------------------------------------------------------ betting

    @Test fun `chips move from rack to bet and back`() {
        var s = engine.newGame()
        s = engine.addChip(s, 25)
        s = engine.addChip(s, 100)
        assertEquals(125, s.pendingBet)
        assertEquals(875, s.bankroll)
        s = engine.removeLastChip(s)
        assertEquals(25, s.pendingBet)
        assertEquals(975, s.bankroll)
        s = engine.clearBet(s)
        assertEquals(0, s.pendingBet)
        assertEquals(1000, s.bankroll)
    }

    @Test fun `bets respect table limits and bankroll`() {
        var s = engine.newGame(GameRules(minBet = 25, maxBet = 1000))
        assertFalse(engine.canDeal(s.copy(bankroll = 995, betChips = listOf(5))))
        repeat(2) { s = engine.addChip(s, 500) }
        assertFalse(engine.canAddChip(s, 5)) // over the max and the rack is empty
        assertTrue(engine.canDeal(s))
        val poor = engine.newGame().copy(bankroll = 20)
        assertFalse(engine.canAddChip(poor, 25))
        assertThrows(IllegalActionException::class.java) { engine.addChip(poor, 25) }
    }

    @Test fun `only chips from the active chip set can be bet`() {
        val standard = engine.newGame()
        assertTrue(engine.canAddChip(standard, 5))
        assertFalse(engine.canAddChip(standard, 1))
        assertFalse(engine.canAddChip(standard, 1000))
        val vip = engine.newGame(GameRules().withChipSet(ChipSet.VIP), bankroll = 200_000)
        assertFalse(engine.canAddChip(vip, 500))
        var s = engine.addChip(vip, 100_000)
        assertFalse(engine.canAddChip(s, 1_000)) // 101,000 would pass the 100,000 max
        assertTrue(engine.canDeal(s))
        s = engine.removeLastChip(s)
        assertFalse(engine.canDeal(s))
        s = engine.addChip(engine.addChip(s, 25_000), 5_000)
        assertEquals(30_000, s.pendingBet)
    }

    @Test fun `each chip set brings matching table limits`() {
        for (set in ChipSet.entries) {
            val r = GameRules().withChipSet(set)
            assertEquals(4, set.values.size)
            assertEquals(set.values.first(), r.minBet)
            assertTrue(r.maxBet >= set.values.last())
            assertTrue(r.minBet in GameRules.MIN_BET_OPTIONS)
            assertTrue(r.maxBet in GameRules.MAX_BET_OPTIONS)
        }
    }

    @Test fun `switching chip sets between rounds returns a bet over the new max`() {
        val s = engine.addChip(engine.addChip(engine.newGame(GameRules().withChipSet(ChipSet.STANDARD)), 500), 500)
        val low = engine.withRules(s, s.rules.withChipSet(ChipSet.LOW))
        assertEquals(0, low.pendingBet)
        assertEquals(1000, low.bankroll)
    }

    @Test fun `rebet and rebet x2 reuse the last bet`() {
        var s = finish(dealt("10S", "7H", "9C", "KD").act(STAND))
        s = engine.nextRound(s)
        assertTrue(engine.canRebet(s))
        val again = engine.rebet(s)
        assertEquals(100, again.pendingBet)
        val doubled = engine.rebet(s, 2)
        assertEquals(200, doubled.pendingBet)
        assertEquals(s.bankroll - 200, doubled.bankroll)
        val poor = s.copy(bankroll = 150)
        assertTrue(engine.canRebet(poor))
        assertFalse(engine.canRebet(poor, 2))
    }

    @Test fun `broke only when the rack can't cover the minimum`() {
        val s = engine.newGame().copy(bankroll = 0)
        assertTrue(engine.isBroke(s))
        assertEquals(STARTING_BANKROLL, engine.refill(s).bankroll)
        assertFalse(engine.isBroke(engine.newGame()))
        assertThrows(IllegalActionException::class.java) { engine.refill(engine.newGame()) }
    }

    // ------------------------------------------------------------ dealing and basic payouts

    @Test fun `opening deal alternates player and dealer with the hole card hidden`() {
        val s = dealt("10S", "7H", "9C", "KD")
        assertEquals(cards("10S", "9C"), s.hands[0].cards)
        assertEquals(cards("7H", "KD"), s.dealer)
        assertFalse(s.holeRevealed)
        assertEquals(cards("7H"), s.visibleDealer)
        assertEquals(Phase.PlayerTurn(0), s.phase)
    }

    @Test fun `win pays 1 to 1`() {
        val s = finish(dealt("10S", "7H", "9C", "KD").act(STAND))
        assertEquals(listOf(HandOutcome.WIN), outcomes(s))
        assertEquals(100, s.roundNet)
        assertEquals(1100, s.bankroll)
    }

    @Test fun `push returns the bet`() {
        val s = finish(dealt("10S", "7H", "7C", "KD").act(STAND))
        assertEquals(listOf(HandOutcome.PUSH), outcomes(s))
        assertEquals(1000, s.bankroll)
    }

    @Test fun `loss takes the bet`() {
        val s = finish(dealt("10S", "8H", "7C", "KD").act(STAND))
        assertEquals(listOf(HandOutcome.LOSE), outcomes(s))
        assertEquals(900, s.bankroll)
    }

    @Test fun `bust loses even if the dealer busts later, and the dealer doesn't draw`() {
        var s = dealt("10S", "6H", "6C", "10D", "KC", "9S")
        s = s.act(HIT)
        assertEquals(Phase.Settlement, s.phase)
        assertTrue(s.holeRevealed)
        s = engine.settle(s)
        assertEquals(listOf(HandOutcome.BUST), outcomes(s))
        assertEquals(cards("6H", "10D"), s.dealer)
        assertEquals(900, s.bankroll)
    }

    @Test fun `dealer bust pays every live hand`() {
        val s = finish(dealt("10S", "6H", "2C", "10D", "KC").act(STAND))
        assertEquals(listOf(HandOutcome.WIN), outcomes(s))
        assertEquals(1100, s.bankroll)
    }

    @Test fun `blackjack pays 3 to 2`() {
        val s = dealt("AS", "7H", "KC", "9D")
        assertEquals(Phase.Settlement, s.phase)
        val done = engine.settle(s)
        assertEquals(listOf(HandResult(HandOutcome.BLACKJACK, 150)), done.results)
        assertEquals(1150, done.bankroll)
    }

    @Test fun `blackjack 3 to 2 rounds odd bets down`() {
        val s = engine.settle(dealt("AS", "7H", "KC", "9D", bet = 25))
        assertEquals(37, s.results[0].net) // 37.5 rounded down
        assertEquals(1000 + 37, s.bankroll)
    }

    @Test fun `blackjack 6 to 5 with rounding`() {
        val s = engine.settle(dealt("AS", "7H", "KC", "9D", rules = sixToFive, bet = 100))
        assertEquals(120, s.results[0].net)
        val odd = engine.settle(dealt("AS", "7H", "KC", "9D", rules = sixToFive, bet = 25))
        assertEquals(30, odd.results[0].net)
        val odd2 = engine.settle(dealt("AS", "7H", "KC", "9D", rules = sixToFive, bet = 15))
        assertEquals(18, odd2.results[0].net)
        val odd3 = engine.settle(dealt("AS", "7H", "KC", "9D", rules = sixToFive, bet = 5))
        assertEquals(6, odd3.results[0].net)
        val round = engine.settle(dealt("AS", "7H", "KC", "9D", rules = sixToFive, bet = 10))
        assertEquals(12, round.results[0].net)
        assertEquals(37, BlackjackPayout.THREE_TO_TWO.winnings(25))
        assertEquals(7, BlackjackPayout.THREE_TO_TWO.winnings(5))
        assertEquals(8, BlackjackPayout.SIX_TO_FIVE.winnings(7))
    }

    @Test fun `21 from three cards is not blackjack and pays 1 to 1`() {
        val s = finish(dealt("7S", "10H", "7C", "8D", "7D").act(HIT))
        assertEquals(listOf(HandResult(HandOutcome.WIN, 100)), s.results)
    }

    @Test fun `player auto stands on 21`() {
        val s = dealt("7S", "10H", "7C", "8D", "7D").act(HIT)
        assertEquals(Phase.DealerTurn, s.phase)
    }

    // ------------------------------------------------------------ dealer play

    @Test fun `dealer stands on soft 17 under S17`() {
        val s = finish(dealt("10S", "6D", "8C", "AH", "5C").act(STAND))
        assertEquals(cards("6D", "AH"), s.dealer)
        assertEquals(listOf(HandOutcome.WIN), outcomes(s))
    }

    @Test fun `dealer hits soft 17 under H17`() {
        val s = finish(dealt("10S", "6D", "8C", "AH", "4C", rules = h17).act(STAND))
        assertEquals(cards("6D", "AH", "4C"), s.dealer)
        assertEquals(listOf(HandOutcome.LOSE), outcomes(s)) // dealer 21
    }

    @Test fun `dealer stands on hard 17 under both rules`() {
        for (rules in listOf(GameRules(), h17)) {
            val s = finish(dealt("10S", "10H", "8C", "7D", "4C", rules = rules).act(STAND))
            assertEquals(cards("10H", "7D"), s.dealer)
        }
    }

    @Test fun `dealer keeps drawing below 17 and soft hands become hard`() {
        // A,5 = soft 16 → hit 10 = hard 16 → hit 2 = 18.
        val s = finish(dealt("10S", "5D", "9C", "AH", "10C", "2S").act(STAND))
        assertEquals(cards("5D", "AH", "10C", "2S"), s.dealer)
        assertEquals(listOf(HandOutcome.WIN), outcomes(s))
    }

    @Test fun `dealer step order reveals the hole card first`() {
        var s = dealt("10S", "9H", "9C", "5D", "3C").act(STAND)
        assertEquals(Phase.DealerTurn, s.phase)
        s = engine.dealerStep(s)
        assertTrue(s.holeRevealed)
        assertEquals(2, s.dealer.size)
        s = engine.dealerStep(s)
        assertEquals(3, s.dealer.size)
        s = engine.dealerStep(s)
        assertEquals(Phase.Settlement, s.phase)
    }

    // ------------------------------------------------------------ peek, insurance, even money

    @Test fun `dealer ten up peeks and ends the round on blackjack`() {
        val s = dealt("10S", "KH", "9C", "AD")
        assertEquals(Phase.Settlement, s.phase)
        assertTrue(s.holeRevealed)
        val done = engine.settle(s)
        assertEquals(listOf(HandOutcome.LOSE), outcomes(done))
        assertEquals(900, done.bankroll)
    }

    @Test fun `dealer ten up without blackjack lets the player act`() {
        val s = dealt("10S", "KH", "9C", "8D")
        assertEquals(Phase.PlayerTurn(0), s.phase)
        assertFalse(s.holeRevealed)
    }

    @Test fun `no peek for low upcards`() {
        val s = dealt("10S", "6H", "9C", "AD")
        assertEquals(Phase.PlayerTurn(0), s.phase)
    }

    @Test fun `ace up offers insurance`() {
        val s = dealt("10S", "AH", "9C", "8D")
        assertEquals(Phase.InsuranceOffer, s.phase)
        assertFalse(engine.isEvenMoneyOffer(s))
        assertEquals(50, engine.insuranceCost(s))
        assertTrue(engine.legalActions(s).isEmpty())
    }

    @Test fun `insurance pays 2 to 1 when dealer has blackjack`() {
        var s = dealt("10S", "AH", "9C", "KD")
        s = engine.resolveInsurance(s, take = true)
        assertEquals(Phase.Settlement, s.phase)
        s = engine.settle(s)
        assertEquals(100, s.insuranceNet)
        assertEquals(listOf(HandOutcome.LOSE), outcomes(s))
        assertEquals(0, s.roundNet) // insurance exactly covers the lost hand
        assertEquals(1000, s.bankroll)
    }

    @Test fun `insurance is lost when dealer has no blackjack and play continues`() {
        var s = dealt("10S", "AH", "9C", "7D")
        s = engine.resolveInsurance(s, take = true)
        assertEquals(850, s.bankroll)
        assertEquals(Phase.PlayerTurn(0), s.phase)
        s = finish(s.act(STAND))
        assertEquals(-50, s.insuranceNet)
        assertEquals(listOf(HandOutcome.WIN), outcomes(s)) // 19 vs 18
        assertEquals(1050, s.bankroll)
    }

    @Test fun `declining insurance against blackjack loses only the hand`() {
        val s = engine.settle(engine.resolveInsurance(dealt("10S", "AH", "9C", "KD"), take = false))
        assertEquals(0, s.insuranceNet)
        assertEquals(900, s.bankroll)
    }

    @Test fun `insurance rounds odd bets down and needs the chips`() {
        val s = dealt("10S", "AH", "9C", "7D", bet = 25)
        assertEquals(12, engine.insuranceCost(s))
        assertFalse(engine.canTakeInsurance(s.copy(bankroll = 10)))
        assertThrows(IllegalActionException::class.java) { engine.resolveInsurance(s.copy(bankroll = 10), take = true) }
    }

    @Test fun `even money pays 1 to 1 regardless of the hole card`() {
        val s = dealt("AS", "AH", "KC", "KD")
        assertTrue(engine.isEvenMoneyOffer(s))
        assertTrue(engine.canTakeInsurance(s.copy(bankroll = 0))) // even money costs nothing
        val done = engine.settle(engine.resolveInsurance(s, take = true))
        assertEquals(listOf(HandResult(HandOutcome.EVEN_MONEY, 100)), done.results)
        assertEquals(1100, done.bankroll)
    }

    @Test fun `declined even money pushes against dealer blackjack`() {
        val done = engine.settle(engine.resolveInsurance(dealt("AS", "AH", "KC", "KD"), take = false))
        assertEquals(listOf(HandOutcome.PUSH), outcomes(done))
        assertEquals(1000, done.bankroll)
    }

    @Test fun `declined even money pays 3 to 2 when dealer has no blackjack`() {
        val done = engine.settle(engine.resolveInsurance(dealt("AS", "AH", "KC", "7D"), take = false))
        assertEquals(listOf(HandResult(HandOutcome.BLACKJACK, 150)), done.results)
    }

    // ------------------------------------------------------------ surrender

    @Test fun `late surrender returns half the bet`() {
        val s = finish(dealt("10S", "10H", "6C", "7D").act(SURRENDER))
        assertEquals(listOf(HandResult(HandOutcome.SURRENDER, -50)), s.results)
        assertEquals(950, s.bankroll)
        assertEquals(cards("10H", "7D"), s.dealer) // dealer doesn't draw
    }

    @Test fun `surrender of an odd bet rounds the refund down`() {
        val s = finish(dealt("10S", "10H", "6C", "7D", bet = 25).act(SURRENDER))
        assertEquals(-13, s.results[0].net) // 12 back from 25
    }

    @Test fun `surrender is first decision only and can be switched off`() {
        val s = dealt("10S", "9H", "3C", "7D", "2S")
        assertTrue(SURRENDER in engine.legalActions(s))
        assertFalse(SURRENDER in engine.legalActions(s.act(HIT)))
        val off = dealt("10S", "9H", "6C", "7D", rules = GameRules(lateSurrender = false))
        assertFalse(SURRENDER in engine.legalActions(off))
    }

    // ------------------------------------------------------------ doubling

    @Test fun `double takes exactly one card and doubles the stake`() {
        var s = dealt("6S", "6H", "5C", "10D", "10C", "9S")
        s = s.act(DOUBLE)
        assertEquals(3, s.hands[0].cards.size)
        assertEquals(200, s.hands[0].bet)
        assertEquals(Phase.DealerTurn, s.phase)
        s = finish(s)
        assertEquals(listOf(HandResult(HandOutcome.WIN, 200)), s.results) // 21 vs dealer bust
        assertEquals(1200, s.bankroll)
    }

    @Test fun `double needs two cards and enough chips`() {
        val s = dealt("6S", "9H", "5C", "10D", "2C")
        assertTrue(DOUBLE in engine.legalActions(s))
        assertFalse(DOUBLE in engine.legalActions(s.act(HIT)))
        assertFalse(DOUBLE in engine.legalActions(s.copy(bankroll = 99)))
    }

    @Test fun `nine to eleven rule limits doubling`() {
        val rules = GameRules(doubleRule = DoubleRule.NINE_TO_ELEVEN)
        assertTrue(DOUBLE in engine.legalActions(dealt("6S", "9H", "5C", "10D", rules = rules)))
        assertFalse(DOUBLE in engine.legalActions(dealt("6S", "9H", "6C", "10D", rules = rules)))
        assertFalse(DOUBLE in engine.legalActions(dealt("AS", "9H", "6C", "10D", rules = rules))) // soft 17
        assertTrue(DOUBLE in engine.legalActions(dealt("AS", "9H", "6C", "10D")))
    }

    // ------------------------------------------------------------ splitting

    @Test fun `split makes two hands that are played in order`() {
        // 8,8 vs 6. First hand draws 3 then 10 (21 auto-stands); second hand draws K and stands.
        var s = dealt("8S", "6H", "8C", "10D", "3C", "10S", "KC", "5D")
        s = s.act(SPLIT)
        assertEquals(2, s.hands.size)
        assertEquals(800, s.bankroll)
        assertEquals(cards("8S", "3C"), s.hands[0].cards)
        assertEquals(cards("8C"), s.hands[1].cards) // second card comes when it's played
        assertEquals(Phase.PlayerTurn(0), s.phase)
        s = s.act(HIT)
        assertEquals(Phase.PlayerTurn(1), s.phase)
        assertEquals(cards("8C", "KC"), s.hands[1].cards)
        s = finish(s.act(STAND))
        assertEquals(cards("6H", "10D", "5D"), s.dealer) // dealer 21
        assertEquals(listOf(HandOutcome.PUSH, HandOutcome.LOSE), outcomes(s))
    }

    @Test fun `resplit up to four hands`() {
        var s = dealt("8S", "6H", "8C", "10D", "8D", "8H", "2C", "3C", "4C", "5C", "10C")
        s = s.act(SPLIT) // hand 0 = 8,8 again
        assertTrue(SPLIT in engine.legalActions(s))
        s = s.act(SPLIT) // hands: [8,8] [8] [8C]
        assertEquals(3, s.hands.size)
        assertEquals(cards("8S", "8H"), s.hands[0].cards)
        s = s.act(SPLIT) // fourth hand
        assertEquals(4, s.hands.size)
        assertEquals(600, s.bankroll)
        assertFalse(SPLIT in engine.legalActions(s)) // max hands reached
        assertEquals(400, s.hands.sumOf { it.bet })
        assertEquals(s.hands.size, s.hands.count { it.fromSplit })
    }

    @Test fun `double after split allowed by default and can be disabled`() {
        val s = dealt("8S", "6H", "8C", "10D", "3C").act(SPLIT)
        assertTrue(DOUBLE in engine.legalActions(s))
        val noDas = dealt("8S", "6H", "8C", "10D", "3C", rules = GameRules(doubleAfterSplit = false)).act(SPLIT)
        assertFalse(DOUBLE in engine.legalActions(noDas))
    }

    @Test fun `no surrender after split`() {
        val s = dealt("8S", "6H", "8C", "10D", "3C").act(SPLIT)
        assertFalse(SURRENDER in engine.legalActions(s))
    }

    @Test fun `split aces get one card each and cannot hit or resplit`() {
        var s = dealt("AS", "6H", "AC", "10D", "AD", "KS")
        s = s.act(SPLIT)
        assertEquals(cards("AS", "AD"), s.hands[0].cards)
        assertEquals(cards("AC", "KS"), s.hands[1].cards)
        assertTrue(s.hands.all { it.splitAces && it.finished })
        assertEquals(Phase.DealerTurn, s.phase) // no player decisions at all
    }

    @Test fun `21 on split aces pays 1 to 1 not blackjack`() {
        val s = finish(dealt("AS", "6H", "AC", "10D", "KD", "QS", "4C").act(SPLIT))
        // Dealer 6,10 draws 4 = 20; both hands 21.
        assertEquals(listOf(HandResult(HandOutcome.WIN, 100), HandResult(HandOutcome.WIN, 100)), s.results)
    }

    @Test fun `unlike tens split only when allowed`() {
        val s = dealt("KS", "6H", "QC", "10D")
        assertTrue(SPLIT in engine.legalActions(s))
        val off = dealt("KS", "6H", "QC", "10D", rules = GameRules(splitUnlikeTens = false))
        assertFalse(SPLIT in engine.legalActions(off))
        val same = dealt("KS", "6H", "KC", "10D", rules = GameRules(splitUnlikeTens = false))
        assertTrue(SPLIT in engine.legalActions(same))
    }

    @Test fun `split needs chips for the second bet`() {
        val s = dealt("8S", "6H", "8C", "10D").copy(bankroll = 50)
        assertFalse(SPLIT in engine.legalActions(s))
    }

    @Test fun `21 after split is not blackjack`() {
        val s = finish(dealt("KS", "6H", "KC", "10D", "AS", "9C", "2D").act(SPLIT, STAND))
        // Hand 1: K,A = 21 (auto finished). Hand 2: K,9 stood. Dealer 6,10,2 = 18.
        assertEquals(HandResult(HandOutcome.WIN, 100), s.results[0])
        assertEquals(HandResult(HandOutcome.WIN, 100), s.results[1])
    }

    // ------------------------------------------------------------ legality guard

    @Test fun `illegal moves throw in every phase`() {
        val betting = engine.newGame()
        assertThrows(IllegalActionException::class.java) { engine.act(betting, HIT) }
        assertThrows(IllegalActionException::class.java) { engine.deal(betting) }
        assertThrows(IllegalActionException::class.java) { engine.settle(betting) }
        val playing = dealt("10S", "7H", "9C", "KD")
        assertThrows(IllegalActionException::class.java) { engine.act(playing, SPLIT) }
        assertThrows(IllegalActionException::class.java) { engine.addChip(playing, 5) }
        assertThrows(IllegalActionException::class.java) { engine.dealerStep(playing) }
        assertThrows(IllegalActionException::class.java) { engine.nextRound(playing) }
        assertThrows(IllegalActionException::class.java) { engine.withRules(playing, h17) }
        val over = finish(playing.act(STAND))
        assertTrue(engine.legalActions(over).isEmpty())
        assertThrows(IllegalActionException::class.java) { engine.act(over, STAND) }
    }

    @Test fun `random play never breaks chip conservation`() {
        val e = BlackjackEngine(kotlin.random.Random(99))
        var s = e.newGame()
        repeat(2000) { round ->
            if (e.isBroke(s)) s = e.refill(s)
            val before = s.chipsOwned
            s = e.addChip(s, if (s.bankroll >= 100) 100 else 5)
            s = e.deal(s)
            while (s.phase == Phase.Dealing) s = e.dealStep(s)
            if (s.phase == Phase.InsuranceOffer) s = e.resolveInsurance(s, take = round % 2 == 0 && e.canTakeInsurance(s))
            while (s.phase is Phase.PlayerTurn) {
                val legal = e.legalActions(s).toList()
                s = e.act(s, legal[(round * 31 + s.hands.size) % legal.size])
                assertEquals(before, s.chipsOwned)
            }
            while (s.phase == Phase.DealerTurn) s = e.dealerStep(s)
            s = e.settle(s)
            assertEquals(before + s.roundNet, s.bankroll)
            s = e.nextRound(s)
        }
    }

    @Test fun `running count tracks visible cards and the hole card on reveal`() {
        var s = dealt("10S", "5H", "9C", "2D") // seen: 10(-1), 5(+1), 9(0); hole 2 hidden
        assertEquals(0, s.runningCount)
        s = engine.dealerStep(s.act(STAND))
        assertTrue(s.holeRevealed)
        assertEquals(1, s.runningCount) // the hole 2 is counted once it's shown
    }

    @Test fun `rule changes apply between rounds and new decks bring a new shoe`() {
        val s = engine.addChip(engine.newGame(), 100)
        val changed = engine.withRules(s, GameRules(decks = 2, maxBet = 1000))
        assertEquals(104, changed.shoe.size)
        assertEquals(100, changed.pendingBet)
        val lowMax = engine.withRules(engine.addChip(engine.addChip(engine.newGame(), 500), 500), GameRules(maxBet = 500))
        assertEquals(0, lowMax.pendingBet)
        assertEquals(1000, lowMax.bankroll)
    }
}
