package com.barberia.core.designsystem

import androidx.compose.ui.test.junit4.createComposeRule
import com.barberia.core.designsystem.component.HairConfetti
import com.barberia.core.designsystem.component.hairConfettiRes
import com.barberia.core.designsystem.components.R
import com.barberia.core.designsystem.theme.BarberPalette
import com.barberia.core.designsystem.theme.BarberTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** CONF-1: la ráfaga de pelillos siempre termina y avisa una sola vez, aunque el Lottie no llegue a correr. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HairConfettiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `avisa que termino una sola vez`() {
        var finished = 0
        compose.mainClock.autoAdvance = false
        compose.setContent { BarberTheme { HairConfetti(onFinished = { finished++ }) } }
        compose.mainClock.advanceTimeBy(5_000)
        compose.waitForIdle()
        assertEquals(1, finished)
    }

    @Test fun `cada tema usa los pelillos que contrastan con su fondo`() {
        BarberPalette.entries.forEach { palette ->
            val expected = if (palette.isDark) R.raw.pelillos_rafaga_oscuro else R.raw.pelillos_rafaga
            assertEquals(palette.name, expected, hairConfettiRes(palette.colorScheme.background))
        }
    }
}
