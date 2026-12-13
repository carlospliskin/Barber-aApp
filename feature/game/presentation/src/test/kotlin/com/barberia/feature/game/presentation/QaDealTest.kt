package com.barberia.feature.game.presentation

import com.barberia.feature.game.domain.MemoryGame
import com.barberia.feature.game.domain.MemoryLevel
import com.barberia.feature.game.domain.PickCards
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * GAME-1: en debug/QA el memorama reparte con la semilla 7 (`GAME_SEED`). El flujo de Maestro
 * `e2e/flows/14_cliente_memorama.yaml` voltea estos pares: si esto cambia, actualizar el flujo.
 */
class QaDealTest {
    @Test fun `con la semilla de QA los pares de Facil quedan en espejo`() {
        val r = Random(7)
        val g = MemoryGame.deal(MemoryLevel.EASY, PickCards.pick(MemoryLevel.EASY, MemoryFaces.pool(), r), r)
        val pairs = g.cards.indices.groupBy { g.cards[it].face.id }.values.map { it.map { i -> i + 1 } }
        assertEquals(listOf(listOf(1, 12), listOf(2, 11), listOf(3, 10), listOf(4, 9), listOf(5, 8), listOf(6, 7)), pairs)
    }
}
