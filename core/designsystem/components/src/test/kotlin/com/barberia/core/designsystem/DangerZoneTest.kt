package com.barberia.core.designsystem

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.barberia.core.designsystem.component.BarberDangerZone
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.core.uitesting.assertAccessible
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** DEL-1: «Eliminar cuenta» va aparte, al fondo y con su aviso, para no confundirlo con «Cerrar sesión». */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class DangerZoneTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `la zona de peligro dice que no se deshace y su boton avisa`() {
        var taps = 0
        compose.setContent {
            BarberTheme { BarberDangerZone("Zona de peligro", "No se puede deshacer.", "Eliminar mi cuenta", { taps++ }) }
        }
        compose.onNodeWithText("ZONA DE PELIGRO").assertExists()
        compose.onNodeWithText("No se puede deshacer.").assertExists()
        compose.onNodeWithText("Eliminar mi cuenta").assertHasClickAction().performClick()
        assertEquals(1, taps)
        compose.assertAccessible()
    }
}
