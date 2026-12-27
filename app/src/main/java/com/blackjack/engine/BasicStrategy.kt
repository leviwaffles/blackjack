package com.blackjack.engine

/**
 * Multi-deck basic strategy (late surrender, peek), with the standard H17 and no-DAS adjustments.
 *
 * Every table row lists the move against dealer upcards 2, 3, 4, 5, 6, 7, 8, 9, 10, A.
 * Codes: H hit, S stand, D double (else hit), Ds double (else stand), P split,
 * Ph split if double-after-split is allowed (else hit), Rh / Rs / Rp surrender (else hit / stand / split).
 *
 * The same chart is used for one and two decks; the single-deck refinements are small and are
 * listed as a known simplification in the How to Play screen.
 */
object BasicStrategy {

    private fun row(s: String): List<String> = s.trim().split(Regex("\\s+")).also { require(it.size == 10) }

    // Hard totals 5–17 (≤8 always hit, ≥17 always stand unless overridden).
    private val hardS17: Map<Int, List<String>> = mapOf(
        9 to row("H  D  D  D  D  H  H  H  H  H"),
        10 to row("D  D  D  D  D  D  D  D  H  H"),
        11 to row("D  D  D  D  D  D  D  D  D  H"),
        12 to row("H  H  S  S  S  H  H  H  H  H"),
        13 to row("S  S  S  S  S  H  H  H  H  H"),
        14 to row("S  S  S  S  S  H  H  H  H  H"),
        15 to row("S  S  S  S  S  H  H  H  Rh H"),
        16 to row("S  S  S  S  S  H  H  Rh Rh Rh"),
        17 to row("S  S  S  S  S  S  S  S  S  S"),
    )

    // Soft totals by the non-Ace card: A2 = soft 13 … A9 = soft 20.
    private val softS17: Map<Int, List<String>> = mapOf(
        13 to row("H  H  H  D  D  H  H  H  H  H"),
        14 to row("H  H  H  D  D  H  H  H  H  H"),
        15 to row("H  H  D  D  D  H  H  H  H  H"),
        16 to row("H  H  D  D  D  H  H  H  H  H"),
        17 to row("H  D  D  D  D  H  H  H  H  H"),
        18 to row("S  Ds Ds Ds Ds S  S  H  H  H"),
        19 to row("S  S  S  S  S  S  S  S  S  S"),
        20 to row("S  S  S  S  S  S  S  S  S  S"),
    )

    // Pairs by the rank's point value (Ace = 1, any ten-value = 10).
    private val pairsS17: Map<Int, List<String>> = mapOf(
        1 to row("P  P  P  P  P  P  P  P  P  P"),
        2 to row("Ph Ph P  P  P  P  H  H  H  H"),
        3 to row("Ph Ph P  P  P  P  H  H  H  H"),
        4 to row("H  H  H  Ph Ph H  H  H  H  H"),
        5 to row("D  D  D  D  D  D  D  D  H  H"),
        6 to row("Ph P  P  P  P  H  H  H  H  H"),
        7 to row("P  P  P  P  P  P  H  H  H  H"),
        8 to row("P  P  P  P  P  P  P  P  P  P"),
        9 to row("P  P  P  P  P  S  P  P  S  S"),
        10 to row("S  S  S  S  S  S  S  S  S  S"),
    )

    /** H17 differences, keyed by (table, total, column). Column 9 is the dealer Ace. */
    private val hardH17 = mapOf(11 to mapOf(9 to "D"), 15 to mapOf(9 to "Rh"), 17 to mapOf(9 to "Rs"))
    private val softH17 = mapOf(18 to mapOf(0 to "Ds"), 19 to mapOf(4 to "Ds"))
    private val pairsH17 = mapOf(8 to mapOf(9 to "Rp"))

    private fun column(up: Card): Int = if (up.rank.isAce) 9 else up.rank.points - 2

    /** The chart code for this hand, before checking which moves are actually allowed. */
    internal fun code(hand: Hand, up: Card, rules: GameRules, usePairTable: Boolean): String {
        val col = column(up)
        val h17 = rules.dealerHitsSoft17
        val v = hand.value
        if (usePairTable) {
            val p = hand.cards[0].rank.points
            return (if (h17) pairsH17[p]?.get(col) else null) ?: pairsS17.getValue(p)[col]
        }
        if (v.isSoft && v.total in 13..20) {
            return (if (h17) softH17[v.total]?.get(col) else null) ?: softS17.getValue(v.total)[col]
        }
        if (v.isSoft) return if (v.total >= 21) "S" else "H" // soft 12 (A,A unsplit) hits
        val t = v.total
        if (t <= 8) return "H"
        if (t >= 18) return "S"
        return (if (h17) hardH17[t]?.get(col) else null) ?: hardS17.getValue(t)[col]
    }

    /**
     * The basic-strategy move for the active hand, chosen among [legal] moves.
     * Returns null when there is nothing to decide.
     */
    fun recommend(hand: Hand, up: Card, rules: GameRules, legal: Set<PlayerAction>): PlayerAction? {
        if (legal.isEmpty()) return null
        val isPair = hand.cards.size == 2 && hand.cards[0].rank.points == hand.cards[1].rank.points
        if (isPair && PlayerAction.SPLIT in legal) {
            val c = code(hand, up, rules, usePairTable = true)
            val split = when (c) {
                "P" -> true
                "Ph" -> rules.doubleAfterSplit
                "Rp" -> PlayerAction.SURRENDER !in legal
                else -> false
            }
            if (c == "Rp" && PlayerAction.SURRENDER in legal) return PlayerAction.SURRENDER
            if (split) return PlayerAction.SPLIT
        }
        // Not splitting: play the pair as its total.
        val c = code(hand, up, rules, usePairTable = false)
        return resolve(c, legal)
    }

    private fun resolve(code: String, legal: Set<PlayerAction>): PlayerAction = when (code) {
        "H" -> PlayerAction.HIT
        "S" -> PlayerAction.STAND
        "D" -> if (PlayerAction.DOUBLE in legal) PlayerAction.DOUBLE else PlayerAction.HIT
        "Ds" -> if (PlayerAction.DOUBLE in legal) PlayerAction.DOUBLE else PlayerAction.STAND
        "Rh" -> if (PlayerAction.SURRENDER in legal) PlayerAction.SURRENDER else PlayerAction.HIT
        "Rs" -> if (PlayerAction.SURRENDER in legal) PlayerAction.SURRENDER else PlayerAction.STAND
        "Rp", "P", "Ph" -> PlayerAction.HIT // split not available: only reached for unsplittable pairs
        else -> error("Unknown strategy code $code")
    }

    /** Basic strategy never takes insurance or even money. */
    const val TAKE_INSURANCE = false
}
