package com.barberia.core.designsystem

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.barberia.core.designsystem.component.BarberButton
import com.barberia.core.designsystem.tap.ONE_TAP_WINDOW_MILLIS
import com.barberia.core.designsystem.tap.TextButton
import com.barberia.core.designsystem.theme.BarberTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** TAP-1: un toque = una acción. El doble toque rápido en un botón no repite la acción. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class OneTapTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `doble toque en Olvide mi contrasena solo cuenta una vez`() {
        var taps = 0
        compose.setContent { BarberTheme { TextButton(onClick = { taps++ }) { Text("Olvidé mi contraseña") } } }
        compose.onNodeWithText("Olvidé mi contraseña").performClick().performClick()
        assertEquals(1, taps)
    }

    @Test fun `el boton principal tampoco repite y pasado el momento vuelve a responder`() {
        var taps = 0
        compose.setContent { BarberTheme { BarberButton("Reservar", { taps++ }) } }
        compose.onNodeWithText("Reservar").performClick().performClick()
        assertEquals(1, taps)
        Thread.sleep(ONE_TAP_WINDOW_MILLIS + 50)
        compose.onNodeWithText("Reservar").performClick()
        assertEquals(2, taps)
    }
}
