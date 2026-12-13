package com.barberia.feature.game.domain

import com.barberia.feature.game.domain.testing.FakeBestScoreStore
import kotlin.random.Random
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** GAME-1: memorama de cortes (docs/JUEGO.md). */
class MemoryGameTest {
    // 16 categorías con 3 cortes cada una; los de la misma categoría se parecen (low/mid/high).
    private val pool = (1..16).flatMap { c -> (1..3).map { n -> CardFace("c${c}_$n", "Corte $c.$n", "cat$c") } }

    private fun game(level: MemoryLevel = MemoryLevel.EASY, seed: Int = 1) =
        MemoryGame.deal(level, PickCards.pick(level, pool, Random(seed)), Random(seed))

    /** Índices de las dos cartas de cada par. */
    private fun MemoryGame.pairs() = cards.indices.groupBy { cards[it].face.id }.values.toList()

    @Test fun `reparte los pares del nivel, cada carta dos veces, boca abajo`() {
        for (level in MemoryLevel.entries) {
            val g = game(level)
            assertEquals(level.pairs * 2, g.cards.size)
            assertTrue(g.cards.groupBy { it.face.id }.values.all { it.size == 2 })
            assertTrue(g.cards.none { it.faceUp || it.matched })
        }
        assertEquals(3 to 4, MemoryLevel.EASY.columns to MemoryLevel.EASY.rows)
        assertEquals(4 to 4, MemoryLevel.NORMAL.columns to MemoryLevel.NORMAL.rows)
        assertEquals(4 to 5, MemoryLevel.HARD.columns to MemoryLevel.HARD.rows)
    }

    @Test fun `en Facil y Normal no salen dos parecidos, en Dificil si puede`() {
        repeat(30) { seed ->
            for (level in listOf(MemoryLevel.EASY, MemoryLevel.NORMAL)) {
                val faces = PickCards.pick(level, pool, Random(seed))
                assertEquals(level.pairs, faces.size)
                assertEquals(level.pairs, faces.map { it.category }.toSet().size)
            }
            assertEquals(10, PickCards.pick(MemoryLevel.HARD, pool, Random(seed)).map { it.id }.toSet().size)
        }
        // Difícil busca parecidos: alguna partida trae dos de la misma categoría.
        assertTrue(
            (0 until 30).any { s ->
                PickCards.pick(MemoryLevel.HARD, pool, Random(s)).groupBy { it.category }.any { it.value.size > 1 }
            }
        )
    }

    @Test fun `el par queda encontrado y uno distinto se ve hasta ocultarlo`() {
        val g = game()
        val (a, b) = g.pairs()
        val found = g.flip(a[0]).flip(a[1])
        assertTrue(found.cards[a[0]].matched && found.cards[a[1]].matched)
        assertEquals(1, found.moves)
        assertFalse(found.blocked)
        assertEquals(a[0], found.lastMatch?.first)

        val wrong = found.flip(a[0]).flip(b[0]).flip(g.pairs()[2][0]) // la encontrada no cuenta
        assertEquals(listOf(b[0], g.pairs()[2][0]), wrong.showing)
        assertTrue(wrong.blocked)
        assertEquals(2, wrong.moves)
        val hidden = wrong.hide()
        assertFalse(hidden.cards[b[0]].faceUp)
        assertFalse(hidden.blocked)
    }

    @Test fun `con dos distintas a la vista los toques no hacen nada, ni voltear la misma dos veces`() {
        val g = game()
        val (a, b, c) = g.pairs()
        val once = g.flip(a[0])
        assertSame(once, once.flip(a[0]))
        val blocked = once.flip(b[0])
        assertSame(blocked, blocked.flip(c[0]))
        assertEquals(1, blocked.moves)
    }

    @Test fun `termina con el ultimo par`() {
        var g = game(MemoryLevel.NORMAL)
        g.pairs().forEach { (x, y) ->
            assertFalse(g.finished)
            g = g.flip(x).flip(y)
        }
        assertTrue(g.finished)
        assertEquals(8, g.moves)
    }

    @Test fun `estrellas segun movimientos, en proporcion al nivel`() {
        assertEquals(3, MemoryLevel.EASY.stars(9))
        assertEquals(2, MemoryLevel.EASY.stars(10))
        assertEquals(2, MemoryLevel.EASY.stars(13))
        assertEquals(1, MemoryLevel.EASY.stars(14))
        assertEquals(3, MemoryLevel.NORMAL.stars(12))
        assertEquals(2, MemoryLevel.NORMAL.stars(18))
        assertEquals(1, MemoryLevel.NORMAL.stars(19))
        assertEquals(3, MemoryLevel.HARD.stars(15))
        assertEquals(2, MemoryLevel.HARD.stars(22))
        assertEquals(1, MemoryLevel.HARD.stars(23))
    }

    @Test fun `el record solo se guarda si mejora - menos movimientos, y si empatan menos tiempo`() = runTest {
        val store = FakeBestScoreStore()
        val save = SaveScoreUseCase(store)
        assertTrue(save(MemoryLevel.EASY, MemoryScore(12, 50_000)))
        assertFalse(save(MemoryLevel.EASY, MemoryScore(13, 10_000)))
        assertFalse(save(MemoryLevel.EASY, MemoryScore(12, 50_000)))
        assertTrue(save(MemoryLevel.EASY, MemoryScore(12, 40_000)))
        assertTrue(save(MemoryLevel.EASY, MemoryScore(9, 90_000)))
        assertEquals(MemoryScore(9, 90_000), store.best(MemoryLevel.EASY))
        assertNull(store.best(MemoryLevel.HARD)) // cada nivel su récord
        assertTrue(save(MemoryLevel.HARD, MemoryScore(30, 1)))
    }
}
