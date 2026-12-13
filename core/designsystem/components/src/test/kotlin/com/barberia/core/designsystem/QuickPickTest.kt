package com.barberia.core.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import com.barberia.core.designsystem.component.BarberSwipeToHide
import com.barberia.core.designsystem.component.BarberTimeField
import com.barberia.core.designsystem.theme.BarberTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** SWP-1 y HORA-1: quitar filas deslizando y elegir la hora con dos toques. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class QuickPickTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `HORA-2 tocar el campo abre las ruedas ahi mismo y tocar una hora o minuto guarda`() {
        var value by mutableStateOf("09:00")
        compose.setContent { BarberTheme { BarberTimeField("Abre", value, { value = it }) } }
        compose.onNodeWithText("9:00 a.m.").performClick()
        compose.onAllNodes(isDialog()).assertCountEquals(0) // sin ventana encima
        compose.onNodeWithText("10").performClick()
        compose.waitForIdle()
        assertEquals("10:00", value)
        compose.onNodeWithText(":10").performClick()
        compose.waitForIdle()
        assertEquals("10:10", value)
    }

    @Test fun `HORA-2 girar la rueda de la hora cambia la hora`() {
        var value by mutableStateOf("09:00")
        compose.setContent { BarberTheme { BarberTimeField("Abre", value, { value = it }) } }
        compose.onNodeWithText("9:00 a.m.").performClick() // HORA-12: se ve a 12 horas; se guarda «09:00»
        compose.onNodeWithTag("wheel-hour").performTouchInput { swipeUp() }
        compose.waitForIdle()
        assertTrue(value != "09:00" && value.endsWith(":00"))
    }

    @Test fun `MOD-1 los atajos ponen la hora de un toque`() {
        var value by mutableStateOf("08:35")
        compose.setContent { BarberTheme { BarberTimeField("Abre", value, { value = it }, shortcuts = listOf("09:00", "10:00")) } }
        compose.onNodeWithText("8:35 a.m.").performClick()
        compose.onNodeWithText("10:00 a.m.").performClick()
        compose.waitForIdle()
        assertEquals("10:00", value)
    }

    @Test fun `HORA-12 la rueda de a m y p m pasa la misma hora a la tarde`() {
        var value by mutableStateOf("09:30")
        compose.setContent { BarberTheme { BarberTimeField("Cierra", value, { value = it }) } }
        compose.onNodeWithText("9:30 a.m.").performClick()
        compose.onNodeWithTag("wheel-ampm").assertExists()
        compose.onNodeWithText("p.m.").performClick()
        compose.waitForIdle()
        assertEquals("21:30", value)
        compose.onNodeWithText("9:30 p.m.").assertExists()
    }

    @Test fun `HORA-2 tocar el campo otra vez cierra las ruedas`() {
        compose.setContent { BarberTheme { BarberTimeField("Abre", "09:00", {}) } }
        compose.onNodeWithText("9:00 a.m.").performClick()
        compose.onNodeWithTag("wheel-hour").assertExists()
        compose.onNodeWithText("Abre").performClick()
        compose.onNodeWithTag("wheel-hour").assertDoesNotExist()
    }

    @Test fun `SWP-2 sin deslizar no se ve el fondo rojo detras de la fila`() {
        compose.setContent { BarberTheme { BarberSwipeToHide("Apagar", onHide = {}) { Text("Corte") } } }
        compose.onNodeWithText("Apagar").assertDoesNotExist()
    }

    @Test fun `SWP-1 deslizar la fila a la izquierda la quita`() {
        var hidden = 0
        compose.setContent {
            BarberTheme {
                Column {
                    BarberSwipeToHide("Apagar", onHide = {
                        hidden++
                    }, modifier = Modifier.fillMaxWidth().testTag("row")) { Text("Corte", Modifier.fillMaxWidth()) }
                }
            }
        }
        compose.onNodeWithTag("row").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(1, hidden)
    }
}
