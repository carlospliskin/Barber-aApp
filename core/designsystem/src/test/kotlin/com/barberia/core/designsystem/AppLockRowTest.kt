package com.barberia.core.designsystem

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.barberia.core.designsystem.component.AppLockRow
import com.barberia.core.designsystem.component.AppLockToggle
import com.barberia.core.designsystem.component.LocalAppLock
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.core.uitesting.assertAccessible
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** BIO-1: en Ajustes de cada perfil, un interruptor para bloquear la app con huella, cara o PIN. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class AppLockRowTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `el interruptor muestra el estado y avisa el cambio`() {
        var asked: Boolean? = null
        compose.setContent {
            BarberTheme {
                CompositionLocalProvider(LocalAppLock provides AppLockToggle(enabled = false) { asked = it }) { AppLockRow() }
            }
        }
        compose.onNodeWithText("Bloquear con huella").assertIsOff().performClick()
        assertEquals(true, asked)
        compose.assertAccessible()
    }

    @Test fun `encendido se ve encendido`() {
        compose.setContent {
            BarberTheme { CompositionLocalProvider(LocalAppLock provides AppLockToggle(enabled = true) {}) { AppLockRow() } }
        }
        compose.onNodeWithText("Bloquear con huella").assertIsOn()
    }

    @Test fun `si el telefono no tiene huella ni PIN no aparece`() {
        compose.setContent { BarberTheme { AppLockRow() } }
        compose.onNodeWithText("Bloquear con huella").assertDoesNotExist()
    }
}
