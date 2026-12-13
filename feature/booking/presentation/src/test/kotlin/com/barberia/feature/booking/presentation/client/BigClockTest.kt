package com.barberia.feature.booking.presentation.client

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.barberia.core.designsystem.theme.BarberTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * SMALL-1: en un teléfono de 360 dp con letra al 130 % la hora de la cita no cabía: en Inicio se cortaba («3:05 p.r»)
 * y en Mis citas se partía en dos renglones. Ahora baja de tamaño y se ve completa en uno.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xhdpi")
class BigClockTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `la hora completa cabe en un renglon en el hueco de la tarjeta`() {
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale = 1.3f)) {
                // El hueco que deja la tarjeta: 360 − márgenes − fecha − dibujo del corte.
                BarberTheme { Box(Modifier.width(150.dp)) { BigClock(12 * 60 + 5 + 3 * 60) } }
            }
        }
        val out = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText("3:05", substring = true).fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action?.invoke(out)
        val l = out.first()
        assertEquals(1, l.lineCount)
        assertFalse(l.hasVisualOverflow)
        assertEquals("3:05 p.m.", l.layoutInput.text.text)
    }
}
