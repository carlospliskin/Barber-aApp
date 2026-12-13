package com.barberia.feature.game.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.barberia.feature.game.domain.BestScoreStore
import com.barberia.feature.game.domain.MemoryLevel
import com.barberia.feature.game.domain.MemoryScore
import kotlinx.coroutines.flow.first
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

private val Context.gamePrefs by preferencesDataStore(name = "game_prefs")

/** GAME-1: el récord por nivel, solo en el teléfono (se pierde al desinstalar; 0 lecturas). */
internal class DataStoreBestScoreStore(private val context: Context) : BestScoreStore {
    private fun moves(l: MemoryLevel) = intPreferencesKey("memory_${l.name}_moves")
    private fun millis(l: MemoryLevel) = longPreferencesKey("memory_${l.name}_millis")

    override suspend fun best(level: MemoryLevel): MemoryScore? {
        val p = context.gamePrefs.data.first()
        val m = p[moves(level)] ?: return null
        return MemoryScore(m, p[millis(level)] ?: 0L)
    }

    override suspend fun save(level: MemoryLevel, score: MemoryScore) {
        context.gamePrefs.edit {
            it[moves(level)] = score.moves
            it[millis(level)] = score.millis
        }
    }
}

val gameDataModule = module {
    single<BestScoreStore> { DataStoreBestScoreStore(androidContext()) }
}
