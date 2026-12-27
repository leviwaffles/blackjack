package com.blackjack.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.blackjack.data.DealSpeed
import com.blackjack.data.InMemoryBankrollRepository
import com.blackjack.data.InMemorySettingsRepository
import com.blackjack.data.InMemoryStatsRepository
import com.blackjack.data.Settings
import com.blackjack.engine.BlackjackEngine
import com.blackjack.engine.GameState
import com.blackjack.engine.Phase
import com.blackjack.engine.Shoe
import com.blackjack.engine.cards
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class TableUiTest {

    @get:Rule val compose = createComposeRule()

    private val stats = InMemoryStatsRepository()
    private lateinit var table: InMemoryBankrollRepository

    private fun launch(saved: GameState? = null, rules: com.blackjack.engine.GameRules = com.blackjack.engine.GameRules()): BlackjackViewModel {
        table = InMemoryBankrollRepository(saved)
        val vm = BlackjackViewModel(
            BlackjackEngine(Random(1)),
            InMemorySettingsRepository(Settings(rules = rules, speed = DealSpeed.INSTANT, haptics = false)),
            stats,
            table,
        )
        compose.setContent { BlackjackApp(vm, startScreen = Screen.TABLE) }
        compose.waitForIdle()
        return vm
    }

    @Test fun bettingWithChips() {
        launch()
        compose.onNodeWithContentDescription("Bankroll 1000 chips").assertExists()
        compose.onNodeWithTag("deal").assertIsNotEnabled()

        compose.onNodeWithTag("chip25").performClick()
        compose.onNodeWithTag("chip25").performClick()
        compose.onNodeWithTag("chip100").performClick()
        compose.onNodeWithTag("betAmount").assertTextEquals("Bet 150")
        compose.onNodeWithContentDescription("Bankroll 850 chips").assertExists()
        compose.onNodeWithTag("deal").assertIsEnabled()

        // Tapping the stack takes the last chip back.
        compose.onNodeWithTag("betSpot").performClick()
        compose.onNodeWithTag("betAmount").assertTextEquals("Bet 50")

        compose.onNodeWithText("Clear").performClick()
        compose.onNodeWithTag("betAmount").assertTextEquals("Tap chips to bet")
        compose.onNodeWithContentDescription("Bankroll 1000 chips").assertExists()
    }

    @Test fun chipsYouCantAffordAreDisabled() {
        val engine = BlackjackEngine(Random(2))
        launch(engine.newGame().copy(bankroll = 120))
        compose.onNodeWithTag("chip500").assertIsNotEnabled()
        compose.onNodeWithTag("chip100").assertIsEnabled()
        compose.onNodeWithTag("chip100").performClick()
        compose.onNodeWithTag("chip25").assertIsNotEnabled() // 20 left
        compose.onNodeWithTag("chip5").assertIsEnabled()
    }

    @Test fun fullRoundPlayedToAWin() {
        // Player 10-9 against dealer 7 with a King in the hole: stand and win.
        val shoe = Shoe.stacked(cards("10S", "7H", "9C", "KD", "2C", "3D", "4H", "5S"))
        launch(GameState(shoe = shoe))

        compose.onNodeWithTag("chip25").performClick()
        compose.onNodeWithTag("deal").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("action_STAND").fetchSemanticsNodes().isNotEmpty() }

        compose.onNodeWithTag("handTotal0", useUnmergedTree = true).assertTextEquals("19")
        compose.onNodeWithTag("action_SPLIT").assertIsNotEnabled()
        compose.onNodeWithTag("action_DOUBLE").assertIsEnabled()
        compose.onNodeWithTag("action_STAND").performClick()

        compose.waitUntil(5_000) { compose.onAllNodesWithTag("result0", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("WIN", useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription("Bankroll 1025 chips").assertExists()
        compose.onNodeWithTag("dealerTotal", useUnmergedTree = true).assertTextEquals("DEALER · 17")
        assertEquals(1, stats.state.value.handsPlayed)
        assertEquals(1, stats.state.value.wins)
        assertEquals(1025, table.saved!!.bankroll)

        // Next round: the bet button offers the same 25 again.
        compose.onNodeWithTag("newBet").performClick()
        compose.onNodeWithText("Rebet").performClick()
        compose.onNodeWithTag("betAmount").assertTextEquals("Bet 25")
    }

    @Test fun insuranceOfferIsAModal() {
        // Dealer shows an Ace: the insurance dialog appears and declining continues the hand.
        val shoe = Shoe.stacked(cards("10S", "AH", "9C", "7D", "2C", "3D"))
        launch(GameState(shoe = shoe))
        compose.onNodeWithTag("chip100").performClick()
        compose.onNodeWithTag("deal").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Insurance?").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("takeInsurance").assertIsEnabled()
        compose.onNodeWithTag("declineInsurance").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("action_HIT").assertIsEnabled()
        compose.onNodeWithTag("action_SURRENDER").assertIsEnabled()
    }

    @Test fun restoresARoundInProgress() {
        // As if the app was killed mid-hand: the saved round comes back exactly where it was.
        val engine = BlackjackEngine(Random(3))
        var s = GameState(shoe = Shoe.stacked(cards("10S", "7H", "9C", "KD", "2C")), bankroll = 900, betChips = listOf(100))
        s = engine.deal(s)
        repeat(4) { s = engine.dealStep(s) }
        val vm = launch(s)
        assertEquals(Phase.PlayerTurn(0), vm.ui.value!!.game.phase)
        compose.onNodeWithContentDescription("Bankroll 900 chips").assertExists()
        compose.onNodeWithTag("action_STAND").performClick()
        compose.waitForIdle()
        assertEquals(Phase.RoundOver, vm.ui.value!!.game.phase)
        assertEquals(1100, vm.ui.value!!.game.bankroll)
    }

    @Test
    @Config(qualifiers = "w320dp-h470dp")
    fun smallScreenStillPlays() {
        val shoe = Shoe.stacked(cards("10S", "7H", "9C", "KD", "2C", "3D"))
        launch(GameState(shoe = shoe))
        compose.onNodeWithTag("chip5").performScrollTo().performClick()
        compose.onNodeWithTag("betAmount").assertTextEquals("Bet 5")
        compose.onNodeWithTag("deal").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("action_STAND").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("action_STAND").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("roundResult").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Bankroll 1005 chips").assertExists()
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp")
    fun landscapeStillPlays() {
        val shoe = Shoe.stacked(cards("10S", "7H", "9C", "KD", "2C", "3D"))
        launch(GameState(shoe = shoe))
        compose.onNodeWithTag("chip100").performClick()
        compose.onNodeWithTag("deal").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("action_STAND").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("action_STAND").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("roundResult").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Bankroll 1100 chips").assertExists()
    }

    @Test fun highRollerRackShowsItsFourChips() {
        val engine = BlackjackEngine(Random(6))
        val rules = com.blackjack.engine.GameRules().withChipSet(com.blackjack.engine.ChipSet.HIGH)
        launch(engine.newGame(rules, bankroll = 3_000), rules)
        compose.onNodeWithTag("chip5").assertDoesNotExist()
        compose.onNodeWithTag("chip100").assertIsEnabled()
        compose.onNodeWithTag("chip1000").assertIsEnabled()
        compose.onNodeWithTag("chip5000").assertIsNotEnabled() // can't afford
        compose.onNodeWithTag("chip1000").performClick()
        compose.onNodeWithTag("chip1000").performClick()
        compose.onNodeWithTag("betAmount").assertTextEquals("Bet 2,000")
        compose.onNodeWithTag("deal").assertIsEnabled()
    }

    @Test fun standIsLeftOfHit() {
        val shoe = Shoe.stacked(cards("10S", "7H", "6C", "KD", "2C", "3D"))
        launch(GameState(shoe = shoe))
        compose.onNodeWithTag("chip25").performClick()
        compose.onNodeWithTag("deal").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("action_STAND").fetchSemanticsNodes().isNotEmpty() }
        val stand = compose.onNodeWithTag("action_STAND").fetchSemanticsNode().boundsInRoot
        val hit = compose.onNodeWithTag("action_HIT").fetchSemanticsNode().boundsInRoot
        assertTrue(stand.right <= hit.left)
    }

    @Test fun brokeDialogOffersARefill() {
        val engine = BlackjackEngine(Random(4))
        launch(engine.newGame().copy(bankroll = 0))
        compose.onNodeWithText("Out of chips").assertExists()
        compose.onNodeWithTag("refill").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Bankroll 1000 chips").assertExists()
        assertEquals(1, stats.state.value.refills)
    }
}
