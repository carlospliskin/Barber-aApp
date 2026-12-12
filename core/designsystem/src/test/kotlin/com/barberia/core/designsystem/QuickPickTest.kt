package com.barberia.core.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.barberia.core.designsystem.component.BarberSwipeToHide
import com.barberia.core.designsystem.component.BarberTimeField
import com.barberia.core.designsystem.theme.BarberTheme
import org.junit.Assert.assertEquals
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

    @Test fun `HORA-1 la hora se elige tocando la hora y luego los minutos`() {
        var value = "09:00"
        compose.setContent { BarberTheme { BarberTimeField("Abre", value, { value = it }) } }
        compose.onNodeWithText("09:00").performClick()
        compose.onNodeWithText("10").performClick()
        compose.onNodeWithText(":30").performClick() // los minutos guardan y cierran
        assertEquals("10:30", value)
        compose.onNodeWithText(":30").assertDoesNotExist()
    }

    @Test fun `HORA-1 los minutos solos mantienen la hora que ya tenia`() {
        var value = "14:00"
        compose.setContent { BarberTheme { BarberTimeField("Cierra", value, { value = it }) } }
        compose.onNodeWithText("14:00").performClick()
        compose.onNodeWithText(":45").performClick()
        assertEquals("14:45", value)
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
