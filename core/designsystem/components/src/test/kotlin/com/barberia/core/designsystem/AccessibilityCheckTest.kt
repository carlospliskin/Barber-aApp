package com.barberia.core.designsystem

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.barberia.core.uitesting.assertAccessible
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Q5: el chequeo propio de accesibilidad detecta lo que debe. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AccessibilityCheckTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `un boton chico y sin nombre falla con los dos motivos`() {
        compose.setContent { Box(Modifier.size(20.dp).clickable { }) }
        val e = assertThrows(AssertionError::class.java) { compose.assertAccessible() }
        assertTrue(e.message, e.message!!.contains("no tiene nombre") && e.message!!.contains("mide 20×20"))
    }

    @Test fun `un boton de 48 dp con texto o descripcion pasa`() {
        compose.setContent {
            Column {
                Box(Modifier.size(48.dp).clickable { }) { Text("Ok") }
                Box(Modifier.size(56.dp).semantics { contentDescription = "Atrás" }.clickable { })
            }
        }
        compose.assertAccessible()
    }
}
