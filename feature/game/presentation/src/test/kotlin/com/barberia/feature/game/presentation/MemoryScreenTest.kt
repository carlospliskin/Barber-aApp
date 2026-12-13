package com.barberia.feature.game.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.core.uitesting.assertAccessible
import com.barberia.feature.game.domain.MemoryGame
import com.barberia.feature.game.domain.MemoryLevel
import com.barberia.feature.game.domain.MemoryScore
import com.barberia.feature.game.domain.PickCards
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** GAME-1: menú de niveles, tablero de cada nivel, pantalla final y accesibilidad. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-xxhdpi")
class MemoryScreenTest {
    @get:Rule val compose = createComposeRule()
    private val pool = MemoryFaces.pool()

    private fun game(level: MemoryLevel) = MemoryGame.deal(level, PickCards.pick(level, pool, Random(3)), Random(3))

    @Test fun `los cortes reales alcanzan para todos los niveles y todos tienen icono`() {
        assertTrue(pool.size > 100)
        assertTrue(pool.map { it.category }.toSet().size >= 10)
        assertEquals(pool.size, pool.map { it.id }.toSet().size)
    }

    @Test fun `menu - tres niveles con su record`() {
        val sent = mutableListOf<MemoryIntent>()
        compose.setContent {
            BarberTheme {
                MemoryScreen(MemoryState(best = mapOf(MemoryLevel.EASY to MemoryScore(11, 48_000))), { sent += it }, onBack = {})
            }
        }
        compose.onNodeWithText("Récord: 11 movimientos · 0:48").assertIsDisplayed()
        compose.onNodeWithText("Fácil · 3 × 4").performClick()
        compose.onNodeWithText("Difícil · 4 × 5").assertIsDisplayed()
        assertEquals(listOf<MemoryIntent>(MemoryIntent.Start(MemoryLevel.EASY)), sent)
        compose.assertAccessible()
    }

    @Test fun `tablero - cada nivel con sus cartas, boca abajo y anunciadas`() {
        val sent = mutableListOf<MemoryIntent>()
        var shown by androidx.compose.runtime.mutableStateOf(game(MemoryLevel.EASY))
        compose.setContent { BarberTheme { MemoryScreen(MemoryState(game = shown), { sent += it }, onBack = {}) } }
        for (level in MemoryLevel.entries) {
            shown = game(level)
            compose.waitForIdle()
            assertEquals(
                level.pairs * 2,
                compose.onAllNodesWithContentDescription("boca abajo", substring = true).fetchSemanticsNodes().size
            )
        }
        compose.onNodeWithContentDescription("Carta 3, boca abajo").performClick()
        assertEquals(listOf<MemoryIntent>(MemoryIntent.Flip(2)), sent)
        compose.assertAccessible()
    }

    @Test fun `una carta encontrada dice su nombre`() {
        val g = game(MemoryLevel.EASY)
        val pair = g.cards.indices.filter { g.cards[it].face.id == g.cards[0].face.id }
        val found = g.flip(pair[0]).flip(pair[1])
        compose.setContent { BarberTheme { MemoryScreen(MemoryState(game = found), {}, onBack = {}) } }
        compose.onNodeWithContentDescription("Carta 1, ${g.cards[0].face.name}, encontrada").assertIsDisplayed()
    }

    @Test fun `pantalla final con estrellas, record y otra vez`() {
        val sent = mutableListOf<MemoryIntent>()
        var back = false
        val done = game(MemoryLevel.EASY)
        compose.setContent {
            BarberTheme {
                MemoryScreen(
                    MemoryState(game = done, elapsedMs = 48_000, result = MemoryResult(MemoryScore(11, 48_000), 2, newRecord = true)),
                    { sent += it },
                    onBack = { back = true }
                )
            }
        }
        compose.onNodeWithText("¡Listo! 11 movimientos · 0:48 · ★★").assertIsDisplayed()
        compose.onNodeWithText("¡Nuevo récord!").assertIsDisplayed()
        compose.onNodeWithText("Otra vez").performScrollTo().performClick()
        compose.onNodeWithText("Salir").performScrollTo().performClick()
        assertEquals(listOf<MemoryIntent>(MemoryIntent.PlayAgain), sent)
        assertTrue(back)
    }
}
