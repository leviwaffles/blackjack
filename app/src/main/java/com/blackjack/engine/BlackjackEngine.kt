package com.blackjack.engine

import kotlin.random.Random

class IllegalActionException(message: String) : IllegalStateException(message)

/**
 * The rules of the game as pure functions: every call takes a [GameState] and returns a new one.
 * The only side effect is shuffling, which uses the injected [random] so tests are repeatable.
 *
 * A round runs Betting → Dealing (one [dealStep] per card) → InsuranceOffer (dealer shows an Ace)
 * → PlayerTurn(i) → DealerTurn (one [dealerStep] per card) → Settlement → RoundOver.
 * Anything not legal in the current state throws [IllegalActionException].
 */
class BlackjackEngine(private val random: Random = Random.Default) {

    fun newGame(rules: GameRules = GameRules(), bankroll: Int = STARTING_BANKROLL): GameState =
        GameState(rules = rules, shoe = freshShoe(rules), bankroll = bankroll)

    private fun freshShoe(rules: GameRules, exclude: List<Card> = emptyList()) =
        Shoe.shuffled(rules.decks, rules.penetration, random, exclude)

    // ---------------------------------------------------------------- betting

    fun canAddChip(s: GameState, value: Int): Boolean =
        s.phase == Phase.Betting && value in s.rules.chipSet.values &&
            s.bankroll >= value && s.pendingBet + value <= s.rules.maxBet

    fun addChip(s: GameState, value: Int): GameState {
        ensure(canAddChip(s, value)) { "Can't add a $value chip" }
        return s.copy(bankroll = s.bankroll - value, betChips = s.betChips + value)
    }

    fun canRemoveChip(s: GameState): Boolean = s.phase == Phase.Betting && s.betChips.isNotEmpty()

    fun removeLastChip(s: GameState): GameState {
        ensure(canRemoveChip(s)) { "No chip to remove" }
        return s.copy(bankroll = s.bankroll + s.betChips.last(), betChips = s.betChips.dropLast(1))
    }

    fun clearBet(s: GameState): GameState {
        ensure(s.phase == Phase.Betting) { "Not betting" }
        return s.copy(bankroll = s.bankroll + s.pendingBet, betChips = emptyList())
    }

    fun canRebet(s: GameState, multiplier: Int = 1): Boolean {
        if (s.phase != Phase.Betting || s.lastBetChips.isEmpty()) return false
        val amount = s.lastBet * multiplier
        return amount in s.rules.minBet..s.rules.maxBet && amount <= s.bankroll + s.pendingBet
    }

    /** Replaces the current bet with the previous one, or [multiplier] times it. */
    fun rebet(s: GameState, multiplier: Int = 1): GameState {
        ensure(canRebet(s, multiplier)) { "Can't rebet x$multiplier" }
        val cleared = clearBet(s)
        val chips = List(multiplier) { s.lastBetChips }.flatten()
        return cleared.copy(bankroll = cleared.bankroll - chips.sum(), betChips = chips)
    }

    fun canDeal(s: GameState): Boolean =
        s.phase == Phase.Betting && s.pendingBet in s.rules.minBet..s.rules.maxBet

    /** Out of chips: nothing on the table and not enough in the rack for a minimum bet. */
    fun isBroke(s: GameState): Boolean =
        s.phase == Phase.Betting && s.betChips.isEmpty() && s.bankroll < s.rules.minBet

    fun refill(s: GameState): GameState {
        ensure(isBroke(s)) { "Refill is only for an empty rack" }
        return s.copy(bankroll = STARTING_BANKROLL)
    }

    /**
     * Applies new table rules. Only between rounds; a change of decks or penetration brings a
     * fresh shoe, and a bet over the new limit goes back to the rack.
     */
    fun withRules(s: GameState, rules: GameRules): GameState {
        ensure(s.phase == Phase.Betting) { "Rules change only between rounds" }
        if (rules == s.rules) return s
        var next = s.copy(rules = rules)
        if (rules.decks != s.rules.decks || rules.penetration != s.rules.penetration) {
            next = next.copy(shoe = freshShoe(rules), runningCount = 0, justShuffled = true)
        }
        if (next.pendingBet > rules.maxBet) next = clearBet(next)
        return next
    }

    // ---------------------------------------------------------------- dealing

    fun deal(s: GameState): GameState {
        ensure(canDeal(s)) { "Can't deal" }
        var next = s.copy(
            phase = Phase.Dealing,
            hands = listOf(Hand(bet = s.pendingBet)),
            dealer = emptyList(),
            lastBetChips = s.betChips,
            betChips = emptyList(),
            holeRevealed = false,
            insuranceBet = 0,
            evenMoney = false,
            results = emptyList(),
            insuranceNet = 0,
            justShuffled = false,
            round = s.round + 1,
        )
        if (next.shoe.needsReshuffle) next = next.copy(shoe = freshShoe(s.rules), runningCount = 0, justShuffled = true)
        return next
    }

    /** Deals the next of the four opening cards: player, dealer up, player, dealer hole. */
    fun dealStep(s: GameState): GameState {
        ensure(s.phase == Phase.Dealing) { "Not dealing" }
        val dealt = s.hands[0].cards.size + s.dealer.size
        return when (dealt) {
            0, 2 -> drawTo(s, 0)
            1 -> drawToDealer(s, faceUp = true)
            3 -> afterDeal(drawToDealer(s, faceUp = false))
            else -> throw IllegalActionException("Opening deal already complete")
        }
    }

    private fun afterDeal(s: GameState): GameState {
        val up = s.dealerUp!!
        return when {
            up.rank.isAce -> s.copy(phase = Phase.InsuranceOffer)
            up.rank.isTenValue -> peek(s)
            // The dealer can't have blackjack, so a player natural is paid at once.
            s.hands[0].isNatural -> toSettlement(s)
            else -> s.copy(phase = Phase.PlayerTurn(0))
        }
    }

    /** Dealer checks the hole card for blackjack (upcard Ace or ten-value). */
    private fun peek(s: GameState): GameState = when {
        s.dealerNatural -> toSettlement(s)
        s.hands[0].isNatural -> toSettlement(s)
        else -> s.copy(phase = Phase.PlayerTurn(0))
    }

    // ---------------------------------------------------------------- insurance

    /** True when the insurance prompt is really an even-money offer (player has blackjack). */
    fun isEvenMoneyOffer(s: GameState): Boolean = s.phase == Phase.InsuranceOffer && s.hands[0].isNatural

    fun insuranceCost(s: GameState): Int = s.hands.firstOrNull()?.bet?.div(2) ?: 0

    fun canTakeInsurance(s: GameState): Boolean = s.phase == Phase.InsuranceOffer &&
        (isEvenMoneyOffer(s) || (insuranceCost(s) in 1..s.bankroll))

    /** Takes or declines insurance (or even money, when the player has blackjack), then peeks. */
    fun resolveInsurance(s: GameState, take: Boolean): GameState {
        ensure(s.phase == Phase.InsuranceOffer) { "No insurance offer" }
        if (take) ensure(canTakeInsurance(s)) { "Can't afford insurance" }
        if (isEvenMoneyOffer(s)) {
            return if (take) toSettlement(s.copy(evenMoney = true)) else peek(s)
        }
        if (!take) return peek(s)
        val cost = insuranceCost(s)
        return peek(s.copy(bankroll = s.bankroll - cost, insuranceBet = cost))
    }

    // ---------------------------------------------------------------- player turn

    fun legalActions(s: GameState): Set<PlayerAction> {
        val i = s.activeHandIndex ?: return emptySet()
        val hand = s.hands[i]
        if (hand.finished) return emptySet()
        val actions = mutableSetOf(PlayerAction.HIT, PlayerAction.STAND)
        val twoCards = hand.cards.size == 2
        val affordable = s.bankroll >= hand.bet

        val doubleTotalOk = s.rules.doubleRule == DoubleRule.ANY_TWO || hand.value.total in 9..11
        if (twoCards && affordable && doubleTotalOk && (!hand.fromSplit || s.rules.doubleAfterSplit)) {
            actions += PlayerAction.DOUBLE
        }
        if (twoCards && affordable && !hand.splitAces && s.hands.size < s.rules.maxHands && isSplittablePair(hand, s.rules)) {
            actions += PlayerAction.SPLIT
        }
        if (s.rules.lateSurrender && twoCards && s.hands.size == 1 && !hand.fromSplit) {
            actions += PlayerAction.SURRENDER
        }
        return actions
    }

    fun isSplittablePair(hand: Hand, rules: GameRules): Boolean {
        if (hand.cards.size != 2) return false
        val (a, b) = hand.cards
        return a.rank == b.rank || (rules.splitUnlikeTens && a.rank.isTenValue && b.rank.isTenValue)
    }

    fun act(s: GameState, action: PlayerAction): GameState {
        ensure(action in legalActions(s)) { "$action is not legal now" }
        val i = s.activeHandIndex!!
        val hand = s.hands[i]
        return when (action) {
            PlayerAction.HIT -> {
                val next = drawTo(s, i)
                val h = next.hands[i]
                if (h.isBust || h.value.total == 21) advance(next.updateHand(i) { it.copy(finished = true) }) else next
            }
            PlayerAction.STAND -> advance(s.updateHand(i) { it.copy(finished = true) })
            PlayerAction.DOUBLE -> {
                val raised = s.copy(bankroll = s.bankroll - hand.bet)
                    .updateHand(i) { it.copy(bet = it.bet * 2, doubled = true) }
                advance(drawTo(raised, i).updateHand(i) { it.copy(finished = true) })
            }
            PlayerAction.SURRENDER -> advance(s.updateHand(i) { it.copy(surrendered = true, finished = true) })
            PlayerAction.SPLIT -> split(s, i)
        }
    }

    private fun split(s: GameState, i: Int): GameState {
        val hand = s.hands[i]
        val aces = hand.cards[0].rank.isAce
        val first = Hand(listOf(hand.cards[0]), hand.bet, fromSplit = true, splitAces = aces)
        val second = Hand(listOf(hand.cards[1]), hand.bet, fromSplit = true, splitAces = aces)
        var next = s.copy(
            bankroll = s.bankroll - hand.bet,
            hands = s.hands.take(i) + first + second + s.hands.drop(i + 1),
        )
        if (aces) {
            // One card to each Ace and both hands are done.
            next = drawTo(drawTo(next, i), i + 1)
                .updateHand(i) { it.copy(finished = true) }
                .updateHand(i + 1) { it.copy(finished = true) }
            return advance(next)
        }
        next = drawTo(next, i)
        if (next.hands[i].value.total == 21) next = next.updateHand(i) { it.copy(finished = true) }
        return advance(next)
    }

    /**
     * Moves play to the first unfinished hand, giving a split hand its second card when it
     * becomes active. With no hands left to play it hands over to the dealer, or straight to
     * settlement if every hand busted or surrendered.
     */
    private fun advance(s: GameState): GameState {
        var next = s
        while (true) {
            val j = next.hands.indexOfFirst { !it.finished }
            if (j < 0) break
            if (next.hands[j].cards.size == 1) {
                next = drawTo(next, j)
                val h = next.hands[j]
                if (h.value.total == 21 || h.splitAces) {
                    next = next.updateHand(j) { it.copy(finished = true) }
                    continue
                }
            }
            return next.copy(phase = Phase.PlayerTurn(j))
        }
        val dealerHasWork = next.hands.any { !it.isBust && !it.surrendered }
        return if (dealerHasWork) next.copy(phase = Phase.DealerTurn) else toSettlement(next)
    }

    // ---------------------------------------------------------------- dealer turn

    fun dealerShouldHit(cards: List<Card>, rules: GameRules): Boolean {
        val v = handValue(cards)
        return v.total < 17 || (v.total == 17 && v.isSoft && rules.dealerHitsSoft17)
    }

    /** One dealer move: reveal the hole card, draw one card, or stand (→ Settlement). */
    fun dealerStep(s: GameState): GameState {
        ensure(s.phase == Phase.DealerTurn) { "Not the dealer's turn" }
        return when {
            !s.holeRevealed -> reveal(s)
            dealerShouldHit(s.dealer, s.rules) -> drawToDealer(s, faceUp = true)
            else -> s.copy(phase = Phase.Settlement)
        }
    }

    // ---------------------------------------------------------------- settlement

    /** Pays every hand and the insurance bet, and ends the round. */
    fun settle(s: GameState): GameState {
        ensure(s.phase == Phase.Settlement) { "Nothing to settle" }
        val dealerTotal = handValue(s.dealer).total
        val dealerNatural = s.dealerNatural
        var returned = 0
        val results = s.hands.map { hand ->
            val (result, back) = settleHand(hand, s, dealerTotal, dealerNatural)
            returned += back
            result
        }
        var insuranceNet = 0
        if (s.insuranceBet > 0) {
            if (dealerNatural) {
                insuranceNet = 2 * s.insuranceBet
                returned += 3 * s.insuranceBet
            } else {
                insuranceNet = -s.insuranceBet
            }
        }
        return s.copy(
            phase = Phase.RoundOver,
            bankroll = s.bankroll + returned,
            results = results,
            insuranceNet = insuranceNet,
        )
    }

    /** Returns the hand's result and the chips that go back to the rack (stake included). */
    private fun settleHand(hand: Hand, s: GameState, dealerTotal: Int, dealerNatural: Boolean): Pair<HandResult, Int> {
        val bet = hand.bet
        return when {
            hand.surrendered -> {
                val back = bet / 2
                HandResult(HandOutcome.SURRENDER, back - bet) to back
            }
            hand.isNatural && s.evenMoney -> HandResult(HandOutcome.EVEN_MONEY, bet) to 2 * bet
            hand.isBust -> HandResult(HandOutcome.BUST, -bet) to 0
            hand.isNatural && dealerNatural -> HandResult(HandOutcome.PUSH, 0) to bet
            hand.isNatural -> {
                val win = s.rules.blackjackPayout.winnings(bet)
                HandResult(HandOutcome.BLACKJACK, win) to bet + win
            }
            dealerNatural -> HandResult(HandOutcome.LOSE, -bet) to 0
            dealerTotal > 21 || hand.value.total > dealerTotal -> HandResult(HandOutcome.WIN, bet) to 2 * bet
            hand.value.total == dealerTotal -> HandResult(HandOutcome.PUSH, 0) to bet
            else -> HandResult(HandOutcome.LOSE, -bet) to 0
        }
    }

    /** Clears the table for the next bet, reshuffling if the cut card came out. */
    fun nextRound(s: GameState): GameState {
        ensure(s.phase == Phase.RoundOver) { "Round isn't over" }
        val cleared = s.copy(
            phase = Phase.Betting,
            hands = emptyList(),
            dealer = emptyList(),
            holeRevealed = false,
            insuranceBet = 0,
            evenMoney = false,
            results = emptyList(),
            insuranceNet = 0,
            justShuffled = false,
        )
        return if (cleared.shoe.needsReshuffle) {
            cleared.copy(shoe = freshShoe(s.rules), runningCount = 0, justShuffled = true)
        } else cleared
    }

    // ---------------------------------------------------------------- helpers

    private fun toSettlement(s: GameState): GameState = reveal(s).copy(phase = Phase.Settlement)

    private fun reveal(s: GameState): GameState {
        if (s.holeRevealed || s.dealer.size < 2) return s.copy(holeRevealed = true)
        return s.copy(holeRevealed = true, runningCount = s.runningCount + s.dealer[1].rank.hiLo)
    }

    private fun drawTo(s: GameState, handIndex: Int): GameState {
        val (card, next) = drawCard(s)
        return next.copy(runningCount = next.runningCount + card.rank.hiLo)
            .updateHand(handIndex) { it.copy(cards = it.cards + card) }
    }

    private fun drawToDealer(s: GameState, faceUp: Boolean): GameState {
        val (card, next) = drawCard(s)
        val count = if (faceUp) next.runningCount + card.rank.hiLo else next.runningCount
        return next.copy(dealer = next.dealer + card, runningCount = count)
    }

    /**
     * Draws the next card. If the shoe runs dry mid-round (possible with one deck and many
     * splits) the discards are reshuffled, leaving out every card still on the table.
     */
    private fun drawCard(s: GameState): Pair<Card, GameState> {
        var state = s
        if (state.shoe.remaining == 0) {
            val onTable = state.dealer + state.hands.flatMap { it.cards }
            val visibleCount = state.hands.flatMap { it.cards }.sumOf { it.rank.hiLo } +
                state.visibleDealer.sumOf { it.rank.hiLo }
            state = state.copy(shoe = freshShoe(state.rules, onTable), runningCount = visibleCount, justShuffled = true)
        }
        val (card, shoe) = state.shoe.draw()
        return card to state.copy(shoe = shoe)
    }

    private fun GameState.updateHand(i: Int, f: (Hand) -> Hand): GameState =
        copy(hands = hands.mapIndexed { idx, h -> if (idx == i) f(h) else h })

    private inline fun ensure(condition: Boolean, message: () -> String) {
        if (!condition) throw IllegalActionException(message())
    }
}
