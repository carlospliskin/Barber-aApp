package com.barberia.feature.booking.presentation.client

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.core.uitesting.assertAccessible
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** JOIN-1: «Encuentra tu barbería» con un solo camino a la vista; la invitación del barbero, aparte. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class JoinScreenTest {
    @get:Rule val compose = createComposeRule()

    private fun show(code: String = "") = compose.setContent {
        BarberTheme { ClientHomeScreen(ClientHomeState(loading = false, code = code), {}, {}, {}) }
    }

    @Test fun `el cliente ve escanear y su codigo, no el formulario de invitacion`() {
        show()
        compose.onNodeWithText("Escanear QR").assertIsDisplayed()
        compose.onNodeWithText("Código de la barbería").assertIsDisplayed()
        compose.onNodeWithText("Código de invitación").assertDoesNotExist()
        compose.onNode(hasText("¿Eres barbero?", substring = true) and hasClickAction()).assertExists()
        compose.assertAccessible()
    }

    @Test fun `entrar se activa hasta que hay codigo`() {
        show()
        compose.onNode(hasText("Entrar") and hasClickAction()).assertIsNotEnabled()
    }

    @Test fun `con codigo se puede entrar`() {
        show(code = "ABC234")
        compose.onNode(hasText("Entrar") and hasClickAction()).assertIsEnabled()
    }
}
