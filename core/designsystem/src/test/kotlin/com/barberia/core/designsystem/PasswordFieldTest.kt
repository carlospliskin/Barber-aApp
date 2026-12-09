package com.barberia.core.designsystem

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import com.barberia.core.designsystem.component.BarberTextField
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.core.uitesting.assertAccessible
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** PASS-1: la contraseña lleva un ojito para verla mientras se escribe. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class PasswordFieldTest {
    @get:Rule val compose = createComposeRule()

    /** Lo que de verdad se dibuja en el campo (con la máscara aplicada o sin ella). */
    private fun drawn(): String {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText("Contraseña").fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.first().layoutInput.text.text
    }

    @Test fun `el ojito muestra y vuelve a ocultar la contrasena`() {
        compose.setContent {
            BarberTheme {
                var text by remember { mutableStateOf("Secreta1!") }
                BarberTextField(text, { text = it }, "Contraseña", isPassword = true)
            }
        }
        assertNotEquals("Secreta1!", drawn())
        compose.onNodeWithContentDescription("Mostrar contraseña").performClick()
        assertEquals("Secreta1!", drawn())
        compose.onNodeWithContentDescription("Ocultar contraseña").performClick()
        assertNotEquals("Secreta1!", drawn())
        compose.assertAccessible()
    }

    @Test fun `un campo normal no lleva ojito`() {
        compose.setContent { BarberTheme { BarberTextField("ana@x.mx", {}, "Email") } }
        compose.onNodeWithContentDescription("Mostrar contraseña").assertDoesNotExist()
    }
}
