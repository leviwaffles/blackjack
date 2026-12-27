package com.blackjack.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.blackjack.BlackjackApplication
import com.blackjack.data.BankrollRepository
import com.blackjack.data.DealSpeed
import com.blackjack.data.Settings
import com.blackjack.data.SettingsRepository
import com.blackjack.data.Stats
import com.blackjack.data.StatsRepository
import com.blackjack.engine.BasicStrategy
import com.blackjack.engine.BlackjackEngine
import com.blackjack.engine.GameState
import com.blackjack.engine.HandOutcome
import com.blackjack.engine.IllegalActionException
import com.blackjack.engine.Phase
import com.blackjack.engine.PlayerAction
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Things the UI plays a haptic or a sound for. */
enum class GameEvent { CARD, FLIP, CHIP, SHUFFLE, WIN, BLACKJACK, LOSE, PUSH }

/** What the trainer says about the player's last decision. */
data class TrainerFeedback(val correct: Boolean, val chosen: String, val recommended: String)

/** Everything the table screen draws, derived from the game state and settings. */
data class TableUi(
    val game: GameState,
    val settings: Settings,
    val legal: Set<PlayerAction>,
    /** Basic-strategy move for the active hand when hints are on. */
    val hint: PlayerAction?,
    val feedback: TrainerFeedback?,
    val chipEnabled: Map<Int, Boolean>,
    val canRemoveChip: Boolean,
    val canDeal: Boolean,
    val canRebet: Boolean,
    val canRebetDouble: Boolean,
    val canRebetAndDeal: Boolean,
    val isBroke: Boolean,
    val isEvenMoneyOffer: Boolean,
    val insuranceCost: Int,
    val canTakeInsurance: Boolean,
)

class BlackjackViewModel(
    private val engine: BlackjackEngine,
    private val settingsRepo: SettingsRepository,
    private val statsRepo: StatsRepository,
    private val bankrollRepo: BankrollRepository,
) : ViewModel() {

    val settings: StateFlow<Settings> =
        settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())
    val stats: StateFlow<Stats> =
        statsRepo.stats.stateIn(viewModelScope, SharingStarted.Eagerly, Stats())

    private val game = MutableStateFlow<GameState?>(null)
    private val feedback = MutableStateFlow<TrainerFeedback?>(null)

    private val _events = MutableSharedFlow<GameEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<GameEvent> = _events

    val ui: StateFlow<TableUi?> = combine(game, settings, feedback) { g, s, f -> g?.let { buildUi(it, s, f) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private var autoJob: Job? = null

    init {
        viewModelScope.launch {
            val s = settingsRepo.settings.first()
            // Restore the saved table exactly as it was, including a round in progress.
            var g = bankrollRepo.load() ?: engine.newGame(s.rules)
            if (g.phase == Phase.Betting) g = engine.withRules(g, s.rules)
            game.value = g
            scheduleAuto()
            launch { game.filterNotNull().collect { bankrollRepo.save(it) } }
            launch { settingsRepo.settings.collect { applyRules(it) } }
        }
    }

    private fun buildUi(g: GameState, s: Settings, f: TrainerFeedback?): TableUi {
        val legal = engine.legalActions(g)
        val hand = g.activeHand
        val up = g.dealerUp
        val hint = if (s.hints && hand != null && up != null) BasicStrategy.recommend(hand, up, g.rules, legal) else null
        return TableUi(
            game = g,
            settings = s,
            legal = legal,
            hint = hint,
            feedback = if (s.trainer) f else null,
            chipEnabled = g.rules.chipSet.values.associateWith { engine.canAddChip(g, it) },
            canRemoveChip = engine.canRemoveChip(g),
            canDeal = engine.canDeal(g),
            canRebet = engine.canRebet(g),
            canRebetDouble = engine.canRebet(g, 2),
            canRebetAndDeal = g.phase == Phase.RoundOver && g.lastBet in g.rules.minBet..minOf(g.rules.maxBet, g.bankroll),
            isBroke = engine.isBroke(g),
            isEvenMoneyOffer = engine.isEvenMoneyOffer(g),
            insuranceCost = if (g.phase == Phase.InsuranceOffer) engine.insuranceCost(g) else 0,
            canTakeInsurance = engine.canTakeInsurance(g),
        )
    }

    // ------------------------------------------------------------ betting

    fun addChip(value: Int) {
        if (update { engine.addChip(it, value) }) _events.tryEmit(GameEvent.CHIP)
    }

    fun removeChip() {
        if (update { engine.removeLastChip(it) }) _events.tryEmit(GameEvent.CHIP)
    }

    fun clearBet() {
        update { engine.clearBet(it) }
    }

    fun rebet(multiplier: Int = 1) {
        if (update { engine.rebet(it, multiplier) }) _events.tryEmit(GameEvent.CHIP)
    }

    fun deal() {
        feedback.value = null
        update { engine.deal(it) }
    }

    /** From the results screen: clear the table, place the same bet again and deal. */
    fun rebetAndDeal() {
        feedback.value = null
        update { engine.deal(engine.rebet(startBetting(it))) }
    }

    fun nextRound() {
        feedback.value = null
        update { startBetting(it) }
    }

    private fun startBetting(g: GameState): GameState = engine.withRules(engine.nextRound(g), settings.value.rules)

    fun refill() {
        if (update { engine.refill(it) }) {
            viewModelScope.launch { statsRepo.update { it.copy(refills = it.refills + 1) } }
        }
    }

    // ------------------------------------------------------------ decisions

    fun act(action: PlayerAction) {
        val g = game.value ?: return
        if (action !in engine.legalActions(g)) return
        if (settings.value.trainer) {
            val rec = BasicStrategy.recommend(g.activeHand!!, g.dealerUp!!, g.rules, engine.legalActions(g))
            grade(action.label, rec?.label ?: action.label)
        }
        update { engine.act(it, action) }
    }

    fun resolveInsurance(take: Boolean) {
        val g = game.value ?: return
        if (g.phase != Phase.InsuranceOffer) return
        if (settings.value.trainer) {
            val what = if (engine.isEvenMoneyOffer(g)) "even money" else "insurance"
            grade(if (take) "Take $what" else "No $what", if (BasicStrategy.TAKE_INSURANCE) "Take $what" else "No $what")
        }
        update { engine.resolveInsurance(it, take) }
    }

    private fun grade(chosen: String, recommended: String) {
        val correct = chosen == recommended
        feedback.value = TrainerFeedback(correct, chosen, recommended)
        viewModelScope.launch {
            statsRepo.update {
                it.copy(trainerDecisions = it.trainerDecisions + 1, trainerCorrect = it.trainerCorrect + if (correct) 1 else 0)
            }
        }
    }

    // ------------------------------------------------------------ settings and stats

    fun updateSettings(transform: (Settings) -> Settings) {
        viewModelScope.launch { settingsRepo.update(transform) }
    }

    private fun applyRules(s: Settings) {
        val g = game.value ?: return
        if (g.phase == Phase.Betting && g.rules != s.rules) update { engine.withRules(it, s.rules) }
    }

    fun resetStats() {
        val owned = game.value?.chipsOwned ?: 0
        viewModelScope.launch { statsRepo.update { Stats(biggestBankroll = owned) } }
    }

    // ------------------------------------------------------------ automatic steps

    /** Applies [f] to the current state; illegal moves are ignored. Returns whether anything changed. */
    private fun update(f: (GameState) -> GameState): Boolean {
        val before = game.value ?: return false
        val after = try {
            f(before)
        } catch (_: IllegalActionException) {
            return false
        }
        game.value = after
        announce(before, after)
        scheduleAuto()
        return true
    }

    private fun announce(before: GameState, after: GameState) {
        val cardsBefore = before.dealer.size + before.hands.sumOf { it.cards.size }
        val cardsAfter = after.dealer.size + after.hands.sumOf { it.cards.size }
        if (after.round == before.round && cardsAfter > cardsBefore) _events.tryEmit(GameEvent.CARD)
        if (after.round != before.round && cardsAfter > 0) _events.tryEmit(GameEvent.CARD)
        if (!before.holeRevealed && after.holeRevealed) _events.tryEmit(GameEvent.FLIP)
        if (!before.justShuffled && after.justShuffled) _events.tryEmit(GameEvent.SHUFFLE)
        if (before.phase != Phase.RoundOver && after.phase == Phase.RoundOver) roundFinished(after)
    }

    private fun roundFinished(g: GameState) {
        val net = g.roundNet
        _events.tryEmit(
            when {
                g.results.any { it.outcome == HandOutcome.BLACKJACK } -> GameEvent.BLACKJACK
                net > 0 -> GameEvent.WIN
                net < 0 -> GameEvent.LOSE
                else -> GameEvent.PUSH
            }
        )
        viewModelScope.launch { statsRepo.update { it.record(g.results, net, g.bankroll) } }
    }

    /** Runs dealing, the dealer's play and settlement one paced step at a time. */
    private fun scheduleAuto() {
        if (autoJob?.isActive == true) return
        if (game.value?.phase.let { it != Phase.Dealing && it != Phase.DealerTurn && it != Phase.Settlement }) return
        autoJob = viewModelScope.launch {
            while (true) {
                val g = game.value ?: break
                val step: (GameState) -> GameState = when (g.phase) {
                    Phase.Dealing -> engine::dealStep
                    Phase.DealerTurn -> engine::dealerStep
                    Phase.Settlement -> engine::settle
                    else -> break
                }
                val pause = stepDelay(g)
                if (pause > 0) delay(pause)
                if (!update(step)) break
            }
        }
    }

    private fun stepDelay(g: GameState): Long {
        val card = settings.value.speed.cardMillis
        return when {
            settings.value.speed == DealSpeed.INSTANT -> 0
            g.phase == Phase.Settlement -> card + 150
            g.phase == Phase.Dealing && g.hands.firstOrNull()?.cards.isNullOrEmpty() && g.dealer.isEmpty() -> card / 2
            else -> card
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as BlackjackApplication
                BlackjackViewModel(BlackjackEngine(), app.settingsRepository, app.statsRepository, app.bankrollRepository)
            }
        }
    }
}
