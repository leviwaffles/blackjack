package com.blackjack.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.blackjack.data.DealSpeed
import com.blackjack.data.InMemoryBankrollRepository
import com.blackjack.data.InMemorySettingsRepository
import com.blackjack.data.InMemoryStatsRepository
import com.blackjack.data.Settings
import com.blackjack.data.TableStyle
import com.blackjack.data.ThemeMode
import com.blackjack.engine.ChipSet
import com.blackjack.engine.GameRules
import androidx.compose.ui.test.performScrollTo
import com.blackjack.engine.BlackjackEngine
import com.blackjack.engine.GameState
import com.blackjack.engine.Shoe
import com.blackjack.engine.cards
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.random.Random

/**
 * Renders the main screens to PNGs for a visual check. Only runs with -Pscreenshots
 * (it's slow and writes files), e.g. `gradlew testDebugUnitTest -Pscreenshots --tests "*ScreenshotTest*"`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {

    @get:Rule val compose = createComposeRule()

    private val out = File(System.getProperty("screenshotDir") ?: "build/screenshots")

    private fun shot(name: String) {
        compose.waitForIdle()
        out.mkdirs()
        val bmp = compose.onRoot().captureToImage().asAndroidBitmap()
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun launch(saved: GameState, settings: Settings = Settings(), start: Screen = Screen.TABLE, speed: DealSpeed = DealSpeed.INSTANT) {
        val vm = BlackjackViewModel(
            BlackjackEngine(Random(5)),
            InMemorySettingsRepository(settings.copy(speed = speed, haptics = false)),
            InMemoryStatsRepository(),
            InMemoryBankrollRepository(saved),
        )
        compose.setContent { BlackjackApp(vm, startScreen = start) }
    }

    private val current = androidx.compose.runtime.mutableStateOf<BlackjackViewModel?>(null)

    /** Like [launch], but can be called repeatedly in one test (setContent only runs once). */
    private fun launchOnce(saved: GameState, settings: Settings) {
        val vm = BlackjackViewModel(
            BlackjackEngine(Random(5)),
            InMemorySettingsRepository(settings.copy(speed = DealSpeed.INSTANT, haptics = false)),
            InMemoryStatsRepository(),
            InMemoryBankrollRepository(saved),
        )
        val first = current.value == null
        current.value = vm
        if (first) compose.setContent { current.value?.let { androidx.compose.runtime.key(it) { BlackjackApp(it, startScreen = Screen.TABLE) } } }
        compose.waitForIdle()
    }

    private fun enabled() = assumeTrue(System.getProperty("screenshots") != null)

    @Test fun table() {
        enabled()
        val shoe = Shoe.stacked(cards("8S", "AH", "8C", "7D", "3C", "10S", "KC", "5D", "9H", "2S"))
        launch(GameState(shoe = shoe), Settings(hints = true, showCount = true, theme = ThemeMode.DARK))
        compose.onNodeWithTag("chip25").performClick()
        compose.onNodeWithTag("chip100").performClick()
        compose.onNodeWithTag("chip5").performClick()
        shot("1-betting")
        compose.onNodeWithTag("deal").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("declineInsurance").fetchSemanticsNodes().isNotEmpty() }
        shot("2-insurance")
        compose.onNodeWithTag("declineInsurance").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("action_SPLIT").performClick()
        shot("3-split")
        compose.onNodeWithTag("action_HIT").performClick()
        compose.onNodeWithTag("action_STAND").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("roundResult").fetchSemanticsNodes().isNotEmpty() }
        shot("4-results")
    }

    @Test fun lightTheme() {
        enabled()
        val shoe = Shoe.stacked(cards("AS", "7H", "KC", "9D"))
        launch(GameState(shoe = shoe), Settings(theme = ThemeMode.LIGHT))
        compose.onNodeWithTag("chip100").performClick()
        compose.onNodeWithTag("deal").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("roundResult").fetchSemanticsNodes().isNotEmpty() }
        shot("5-light-blackjack")
    }

    @Test fun home() {
        enabled()
        launch(BlackjackEngine(Random(1)).newGame(), Settings(theme = ThemeMode.DARK), Screen.HOME)
        shot("0-home")
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-xxhdpi")
    fun landscape() {
        enabled()
        val shoe = Shoe.stacked(cards("10S", "6H", "6C", "10D", "5C"))
        launch(GameState(shoe = shoe), Settings(theme = ThemeMode.DARK))
        compose.onNodeWithTag("chip100").performClick()
        compose.onNodeWithTag("deal").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("action_STAND").fetchSemanticsNodes().isNotEmpty() }
        shot("6-landscape")
    }

    @Test fun tableStyles() {
        enabled()
        val sets = listOf(ChipSet.LOW, ChipSet.HIGH, ChipSet.VIP, ChipSet.STANDARD)
        listOf(TableStyle.OCEAN, TableStyle.CRIMSON, TableStyle.ROYAL, TableStyle.MIDNIGHT).forEachIndexed { i, style ->
            val set = sets[i]
            val shoe = Shoe.stacked(cards("10S", "6H", "6C", "10D", "5C"))
            val rules = GameRules().withChipSet(set)
            launchOnce(GameState(rules = rules, shoe = shoe, bankroll = set.values.last() * 3), Settings(rules = rules, theme = ThemeMode.DARK, tableStyle = style, hints = true))
            compose.onNodeWithTag("chip${set.values[1]}").performClick()
            compose.onNodeWithTag("deal").performClick()
            compose.waitUntil(5_000) { compose.onAllNodesWithTag("action_STAND").fetchSemanticsNodes().isNotEmpty() }
            shot("7-style-${style.name.lowercase()}")
        }
    }

    @Test fun settingsPage() {
        enabled()
        launch(BlackjackEngine(Random(1)).newGame(), Settings(theme = ThemeMode.DARK, tableStyle = TableStyle.ROYAL), Screen.SETTINGS)
        compose.onNodeWithTag("chipSet_LOW").performScrollTo()
        shot("8-settings-chips")
        compose.onNodeWithTag("tableStyle_ROYAL").performScrollTo()
        shot("9-settings-styles")
    }

    @Test fun celebration() {
        enabled()
        val shoe = Shoe.stacked(cards("AS", "7H", "KC", "9D"))
        launch(GameState(shoe = shoe), Settings(theme = ThemeMode.DARK, tableStyle = TableStyle.OCEAN), speed = DealSpeed.FAST)
        compose.onNodeWithTag("chip100").performClick()
        compose.onNodeWithTag("deal").performClick()
        compose.waitUntil(8_000) { compose.onAllNodesWithTag("roundResult").fetchSemanticsNodes().isNotEmpty() }
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(450)
        val bmp = compose.onRoot().captureToImage().asAndroidBitmap()
        out.mkdirs()
        File(out, "10-celebration.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun celebrationOnly() {
        enabled()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            com.blackjack.ui.theme.BlackjackTheme(ThemeMode.DARK, TableStyle.ROYAL) {
                com.blackjack.ui.components.FeltBackground { com.blackjack.ui.components.Celebration(big = true, seed = 3) }
            }
        }
        compose.mainClock.advanceTimeBy(420)
        val bmp = compose.onRoot().captureToImage().asAndroidBitmap()
        out.mkdirs()
        File(out, "11-confetti.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
