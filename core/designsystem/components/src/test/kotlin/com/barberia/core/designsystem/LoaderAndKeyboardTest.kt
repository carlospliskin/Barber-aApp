package com.barberia.core.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.barberia.core.designsystem.component.BarberFormDialog
import com.barberia.core.designsystem.component.BarberLoader
import com.barberia.core.designsystem.component.BarberTextField
import com.barberia.core.designsystem.component.hideKeyboardOnTapOutside
import com.barberia.core.designsystem.theme.BarberTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** LOAD-1: loader de la marca al guardar. KB-1: tocar fuera de un campo oculta el teclado. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class LoaderAndKeyboardTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `el loader de la marca se anuncia como cargando`() {
        compose.setContent { BarberTheme { BarberLoader() } }
        compose.onNodeWithContentDescription("Cargando").assertExists()
    }

    @Test fun `al guardar el formulario muestra el loader y no deja guardar otra vez`() {
        compose.setContent {
            BarberTheme {
                BarberFormDialog("Servicio", {}, "Guardar", {}, saving = true) { Text("Corte") }
            }
        }
        compose.onNodeWithText("Guardando…").assertExists()
        compose.onNodeWithText("Guardar").assertIsNotEnabled()
    }

    @Test fun `tocar fuera del campo oculta el teclado (quita el foco)`() {
        // Como en un teléfono: pantalla táctil (Robolectric arranca en modo teclado y ahí Android devuelve el foco).
        InstrumentationRegistry.getInstrumentation().setInTouchMode(true)
        compose.setContent {
            BarberTheme {
                var name by remember { mutableStateOf("") }
                Column(Modifier.fillMaxSize().hideKeyboardOnTapOutside().padding(16.dp)) {
                    BarberTextField(value = name, onValueChange = { name = it }, label = "Nombre")
                    Text("Fondo de la pantalla", Modifier.padding(top = 200.dp))
                }
            }
        }
        compose.onNodeWithText("Nombre").performClick().assertIsFocused()
        compose.onNodeWithText("Fondo de la pantalla").performClick()
        compose.onNodeWithText("Nombre").assertIsNotFocused()
    }
}
