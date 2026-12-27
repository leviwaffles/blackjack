package com.blackjack.data

import com.blackjack.engine.GameRules
import com.blackjack.engine.HandOutcome
import com.blackjack.engine.HandResult
import kotlinx.serialization.Serializable

enum class DealSpeed(val label: String, val cardMillis: Long) {
    SLOW("Slow", 650),
    NORMAL("Normal", 400),
    FAST("Fast", 180),
    INSTANT("Instant", 0),
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light"),
}

enum class TableStyle(val label: String) {
    CLASSIC("Classic"),
    OCEAN("Ocean"),
    CRIMSON("Crimson"),
    MIDNIGHT("Midnight"),
    ROYAL("Royal"),
}

@Serializable
data class Settings(
    val rules: GameRules = GameRules(),
    val speed: DealSpeed = DealSpeed.NORMAL,
    val haptics: Boolean = true,
    val sound: Boolean = false,
    val hints: Boolean = false,
    val trainer: Boolean = false,
    val showCount: Boolean = false,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val tableStyle: TableStyle = TableStyle.CLASSIC,
)

@Serializable
data class Stats(
    val handsPlayed: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val pushes: Int = 0,
    val blackjacks: Int = 0,
    val surrenders: Int = 0,
    val biggestWin: Int = 0,
    val biggestBankroll: Int = 1000,
    /** Positive: rounds won in a row; negative: rounds lost in a row. */
    val currentStreak: Int = 0,
    val bestWinStreak: Int = 0,
    val worstLossStreak: Int = 0,
    val refills: Int = 0,
    val trainerDecisions: Int = 0,
    val trainerCorrect: Int = 0,
) {
    fun pct(n: Int): Double = if (handsPlayed == 0) 0.0 else n * 100.0 / handsPlayed
    val trainerAccuracy: Double get() = if (trainerDecisions == 0) 0.0 else trainerCorrect * 100.0 / trainerDecisions

    /** Folds one finished round into the totals. Streaks count rounds by their net result. */
    fun record(results: List<HandResult>, roundNet: Int, bankrollAfter: Int): Stats {
        var s = this
        for (r in results) {
            s = s.copy(handsPlayed = s.handsPlayed + 1)
            s = when (r.outcome) {
                HandOutcome.WIN, HandOutcome.EVEN_MONEY -> s.copy(wins = s.wins + 1)
                HandOutcome.BLACKJACK -> s.copy(wins = s.wins + 1, blackjacks = s.blackjacks + 1)
                HandOutcome.PUSH -> s.copy(pushes = s.pushes + 1)
                HandOutcome.LOSE, HandOutcome.BUST -> s.copy(losses = s.losses + 1)
                HandOutcome.SURRENDER -> s.copy(losses = s.losses + 1, surrenders = s.surrenders + 1)
            }
        }
        val streak = when {
            roundNet > 0 -> if (s.currentStreak > 0) s.currentStreak + 1 else 1
            roundNet < 0 -> if (s.currentStreak < 0) s.currentStreak - 1 else -1
            else -> s.currentStreak
        }
        return s.copy(
            biggestWin = maxOf(s.biggestWin, roundNet),
            biggestBankroll = maxOf(s.biggestBankroll, bankrollAfter),
            currentStreak = streak,
            bestWinStreak = maxOf(s.bestWinStreak, streak),
            worstLossStreak = maxOf(s.worstLossStreak, -streak),
        )
    }
}
