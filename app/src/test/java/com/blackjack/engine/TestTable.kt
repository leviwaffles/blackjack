package com.blackjack.engine

import kotlin.random.Random

fun cards(vararg codes: String): List<Card> = codes.map(Card::parse)

fun hand(vararg codes: String, bet: Int = 100, fromSplit: Boolean = false) =
    Hand(cards(*codes), bet, fromSplit = fromSplit)

val engine = BlackjackEngine(Random(42))

/**
 * A table dealt from a stacked shoe. Opening deal order is player, dealer up, player, dealer hole,
 * so `dealt("10S", "7H", "9C", "KD")` gives the player 10-9 against a dealer 7 with a King in the hole.
 * Extra codes are the cards drawn after that, in order.
 */
fun dealt(vararg codes: String, rules: GameRules = GameRules(), bankroll: Int = 1000, bet: Int = 100): GameState {
    var s = GameState(rules = rules, shoe = Shoe.stacked(cards(*codes)), bankroll = bankroll - bet, betChips = listOf(bet))
    s = engine.deal(s)
    repeat(4) { s = engine.dealStep(s) }
    return s
}

/** Runs the dealer and settles, from DealerTurn or Settlement. */
fun finish(state: GameState): GameState {
    var s = state
    while (s.phase == Phase.DealerTurn) s = engine.dealerStep(s)
    return engine.settle(s)
}

fun GameState.act(vararg actions: PlayerAction): GameState =
    actions.fold(this) { s, a -> engine.act(s, a) }
