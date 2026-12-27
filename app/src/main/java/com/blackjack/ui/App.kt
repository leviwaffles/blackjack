package com.blackjack.ui

import android.provider.Settings as SystemSettings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blackjack.data.DealSpeed
import com.blackjack.ui.screens.HomeScreen
import com.blackjack.ui.screens.HowToPlayScreen
import com.blackjack.ui.screens.SettingsScreen
import com.blackjack.ui.screens.StatsScreen
import com.blackjack.ui.screens.TableScreen
import com.blackjack.ui.theme.BlackjackTheme

enum class Screen { HOME, TABLE, STATS, SETTINGS, HELP }

@Composable
fun BlackjackApp(vm: BlackjackViewModel, startScreen: Screen = Screen.HOME) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var screen by rememberSaveable { mutableStateOf(startScreen) }

    val context = LocalContext.current
    // System "Remove animations" (animator duration scale 0) turns all motion off.
    val systemNoAnimations = remember {
        SystemSettings.Global.getFloat(context.contentResolver, SystemSettings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val reduceMotion = systemNoAnimations || settings.speed == DealSpeed.INSTANT
    val motionMillis = when (settings.speed) {
        DealSpeed.SLOW -> 480
        DealSpeed.NORMAL -> 320
        DealSpeed.FAST -> 170
        DealSpeed.INSTANT -> 0
    }

    GameFeedback(vm)

    BlackjackTheme(settings.theme, settings.tableStyle, reduceMotion, motionMillis) {
        BackHandler(enabled = screen != Screen.HOME) { screen = Screen.HOME }
        AnimatedContent(
            targetState = screen,
            transitionSpec = {
                val d = if (reduceMotion) 0 else 220
                fadeIn(tween(d)) togetherWith fadeOut(tween(d))
            },
            label = "screen",
        ) { s ->
            val home = { screen = Screen.HOME }
            when (s) {
                Screen.HOME -> HomeScreen(
                    vm,
                    onPlay = { screen = Screen.TABLE },
                    onStats = { screen = Screen.STATS },
                    onSettings = { screen = Screen.SETTINGS },
                    onHelp = { screen = Screen.HELP },
                )
                Screen.TABLE -> TableScreen(vm, onBack = home)
                Screen.STATS -> StatsScreen(vm, onBack = home)
                Screen.SETTINGS -> SettingsScreen(vm, onBack = home)
                Screen.HELP -> HowToPlayScreen(vm, onBack = home)
            }
        }
    }
}

/** Plays haptics and sounds for game events, as enabled in Settings. */
@Composable
private fun GameFeedback(vm: BlackjackViewModel) {
    val view = LocalView.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val current by rememberUpdatedState(settings)
    val sounds = remember { SoundEffects() }
    DisposableEffect(Unit) { onDispose { sounds.release() } }
    LaunchedEffect(vm) {
        vm.events.collect { e ->
            if (current.haptics) Haptics.play(view, e)
            if (current.sound) sounds.play(e)
        }
    }
}
