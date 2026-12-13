package com.barberia.feature.game.presentation

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.feature.game.domain.MemoryGame
import com.barberia.feature.game.domain.MemoryLevel
import com.barberia.feature.game.domain.PickCards
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** SMALL-1: en un teléfono de 5" (360 × 640 dp) con letra grande, el tablero Difícil (4 × 5) cabe sin bajar. */
@RunWith(RobolectricTestRunner::class)
// 640 dp menos la barra de estado y la de navegación de 3 botones (Robolectric no las dibuja).
@Config(sdk = [36], qualifiers = "w360dp-h560dp-xhdpi")
class MemorySmallScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `las 20 cartas del dificil caben en la pantalla`() {
        val level = MemoryLevel.HARD
        val game = MemoryGame.deal(level, PickCards.pick(level, MemoryFaces.pool(), Random(3)), Random(3))
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale = 1.3f)) {
                BarberTheme { MemoryScreen(MemoryState(game = game), {}, onBack = {}) }
            }
        }
        val screen = compose.onRoot().fetchSemanticsNode().boundsInRoot.bottom
        // boundsInRoot viene recortado a lo visible: se usa la posición real.
        val last = compose.onNodeWithContentDescription("Carta 20, boca abajo").fetchSemanticsNode().let {
            it.positionInRoot.y +
                it.size.height
        }
        assertTrue("la última carta (abajo en $last) cabe en la pantalla ($screen)", last <= screen)
    }
}
