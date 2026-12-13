package com.barberia.feature.game.data

import androidx.test.core.app.ApplicationProvider
import com.barberia.feature.game.domain.MemoryLevel
import com.barberia.feature.game.domain.MemoryScore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** GAME-1: el récord se guarda por nivel en el teléfono. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DataStoreBestScoreStoreTest {
    @Test fun `guarda y lee el record de cada nivel`() = runTest {
        val store = DataStoreBestScoreStore(ApplicationProvider.getApplicationContext())
        assertNull(store.best(MemoryLevel.NORMAL))
        store.save(MemoryLevel.NORMAL, MemoryScore(11, 48_000))
        assertEquals(MemoryScore(11, 48_000), store.best(MemoryLevel.NORMAL))
        assertNull(store.best(MemoryLevel.EASY))
    }
}
