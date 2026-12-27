package com.blackjack.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.blackjack.engine.GameState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.json.Json

interface SettingsRepository {
    val settings: Flow<Settings>
    suspend fun update(transform: (Settings) -> Settings)
}

interface StatsRepository {
    val stats: Flow<Stats>
    suspend fun update(transform: (Stats) -> Stats)
}

/** The whole table — bankroll, shoe and any round in progress — saved after every move. */
interface BankrollRepository {
    suspend fun load(): GameState?
    suspend fun save(state: GameState)
}

private val Context.store: DataStore<Preferences> by preferencesDataStore(name = "blackjack")

private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = false
}

/** One JSON document per key; unreadable data (e.g. from an older version) falls back to defaults. */
private class JsonPref<T>(
    private val store: DataStore<Preferences>,
    name: String,
    private val serializer: KSerializer<T>,
    private val default: () -> T,
) {
    private val key = stringPreferencesKey(name)

    val flow: Flow<T> = store.data.map { prefs -> decode(prefs[key]) ?: default() }

    fun decode(text: String?): T? = text?.let { runCatching { json.decodeFromString(serializer, it) }.getOrNull() }

    suspend fun read(): T? = decode(store.data.first()[key])

    suspend fun write(value: T) {
        store.edit { it[key] = json.encodeToString(serializer, value) }
    }

    suspend fun update(transform: (T) -> T) {
        store.edit { prefs -> prefs[key] = json.encodeToString(serializer, transform(decode(prefs[key]) ?: default())) }
    }
}

class DataStoreSettingsRepository(context: Context) : SettingsRepository {
    private val pref = JsonPref(context.store, "settings", Settings.serializer()) { Settings() }
    override val settings: Flow<Settings> = pref.flow
    override suspend fun update(transform: (Settings) -> Settings) = pref.update(transform)
}

class DataStoreStatsRepository(context: Context) : StatsRepository {
    private val pref = JsonPref(context.store, "stats", Stats.serializer()) { Stats() }
    override val stats: Flow<Stats> = pref.flow
    override suspend fun update(transform: (Stats) -> Stats) = pref.update(transform)
}

class DataStoreBankrollRepository(context: Context) : BankrollRepository {
    private val pref = JsonPref<GameState?>(context.store, "table", GameState.serializer().nullable) { null }
    override suspend fun load(): GameState? = pref.read()
    override suspend fun save(state: GameState) = pref.write(state)
}

// ------------------------------------------------------------ in-memory versions for tests

class InMemorySettingsRepository(initial: Settings = Settings()) : SettingsRepository {
    private val state = MutableStateFlow(initial)
    override val settings: Flow<Settings> = state
    override suspend fun update(transform: (Settings) -> Settings) = state.update(transform)
}

class InMemoryStatsRepository(initial: Stats = Stats()) : StatsRepository {
    val state = MutableStateFlow(initial)
    override val stats: Flow<Stats> = state
    override suspend fun update(transform: (Stats) -> Stats) = state.update(transform)
}

class InMemoryBankrollRepository(var saved: GameState? = null) : BankrollRepository {
    override suspend fun load(): GameState? = saved
    override suspend fun save(state: GameState) {
        saved = state
    }
}
