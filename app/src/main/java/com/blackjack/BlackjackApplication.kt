package com.blackjack

import android.app.Application
import com.blackjack.data.BankrollRepository
import com.blackjack.data.DataStoreBankrollRepository
import com.blackjack.data.DataStoreSettingsRepository
import com.blackjack.data.DataStoreStatsRepository
import com.blackjack.data.SettingsRepository
import com.blackjack.data.StatsRepository

class BlackjackApplication : Application() {
    val settingsRepository: SettingsRepository by lazy { DataStoreSettingsRepository(this) }
    val statsRepository: StatsRepository by lazy { DataStoreStatsRepository(this) }
    val bankrollRepository: BankrollRepository by lazy { DataStoreBankrollRepository(this) }
}
