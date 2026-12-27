package com.blackjack.engine

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/** The table is saved as JSON after every move so a round survives the app being killed. */
class SerializationTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test fun `mid-round state round trips`() {
        val states = listOf(
            engine.newGame(),
            dealt("10S", "7H", "9C", "KD"),
            dealt("10S", "AH", "9C", "8D"),
            dealt("8S", "6H", "8C", "10D", "3C").act(PlayerAction.SPLIT),
            finish(dealt("10S", "7H", "9C", "KD").act(PlayerAction.STAND)),
        )
        for (s in states) {
            val text = json.encodeToString(GameState.serializer(), s)
            assertEquals(s, json.decodeFromString(GameState.serializer(), text))
        }
    }

    @Test fun `a restored round plays on normally`() {
        val s = dealt("10S", "7H", "9C", "KD")
        val restored = json.decodeFromString(GameState.serializer(), json.encodeToString(GameState.serializer(), s))
        val done = finish(restored.act(PlayerAction.STAND))
        assertEquals(1100, done.bankroll)
    }
}
