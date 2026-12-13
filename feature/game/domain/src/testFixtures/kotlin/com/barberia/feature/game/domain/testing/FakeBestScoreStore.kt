package com.barberia.feature.game.domain.testing

import com.barberia.feature.game.domain.BestScoreStore
import com.barberia.feature.game.domain.MemoryLevel
import com.barberia.feature.game.domain.MemoryScore

class FakeBestScoreStore : BestScoreStore {
    private val map = mutableMapOf<MemoryLevel, MemoryScore>()
    override suspend fun best(level: MemoryLevel): MemoryScore? = map[level]
    override suspend fun save(level: MemoryLevel, score: MemoryScore) {
        map[level] = score
    }
}
