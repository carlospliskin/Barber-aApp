package com.barberia.core.designsystem

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.barberia.core.designsystem.component.BarberFailureDialog
import com.barberia.core.designsystem.component.BarberLoadingDialog
import com.barberia.core.designsystem.theme.BarberTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** NET-2: el error de cualquier pantalla sale en un modal; «Entendido» lo cierra y uno nuevo vuelve a salir. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class FailureDialogTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `sale el error, Entendido lo cierra y el siguiente error vuelve a salir`() {
        var failure: String? by mutableStateOf("Sin conexión")
        var dismissed = 0
        compose.setContent { BarberTheme { BarberFailureDialog(failure, onDismiss = { dismissed++ }) { it } } }
        compose.onNodeWithText("Sin conexión").assertIsDisplayed()
        compose.onNodeWithText("Entendido").performClick()
        compose.onNodeWithText("Sin conexión").assertDoesNotExist()
        assertEquals(1, dismissed)

        failure = null // la siguiente acción limpia el error…
        compose.waitForIdle()
        failure = "Sin conexión" // …y vuelve a fallar igual
        compose.onNodeWithText("Sin conexión").assertIsDisplayed()
    }

    @Test fun `sin error no hay modal`() {
        compose.setContent { BarberTheme { BarberFailureDialog<String>(null) { it } } }
        compose.onNodeWithText("Entendido").assertDoesNotExist()
    }

    @Test fun `NET-2 una accion de la pantalla (cancelar la cita) muestra el loader encima de todo`() {
        compose.setContent { BarberTheme { BarberLoadingDialog(visible = true, message = "Cancelando tu cita…") } }
        compose.onNodeWithText("Cancelando tu cita…").assertIsDisplayed()
    }
}
