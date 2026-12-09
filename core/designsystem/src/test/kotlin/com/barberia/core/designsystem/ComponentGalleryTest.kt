package com.barberia.core.designsystem

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.barberia.core.designsystem.gallery.ComponentGallery
import com.barberia.core.designsystem.theme.BarberPalette
import com.barberia.core.uitesting.assertAccessible
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** R-3: la pantalla de componentes (solo debug) muestra todo en los 6 temas, y todo es accesible en cada uno. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class ComponentGalleryTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `cada tema se elige con su chip y todos los componentes pasan las revisiones de accesibilidad`() {
        compose.setContent { ComponentGallery() }
        BarberPalette.entries.forEach { p ->
            compose.onNodeWithTag("gallery").performScrollToNode(hasText(p.name))
            compose.onNodeWithText(p.name).performClick()
            compose.onNodeWithTag("gallery-palette").assertIsDisplayed()
            compose.onNodeWithText("Tema: ${p.name}").assertIsDisplayed()
            compose.assertAccessible()
        }
    }

    @Test fun `estan los componentes del sistema de diseno`() {
        compose.setContent { ComponentGallery() }
        listOf("Botones", "Campos", "Avisos", "Selección", "Recibo").forEach {
            compose.onNodeWithTag("gallery").performScrollToNode(hasText(it))
            compose.onNodeWithText(it).assertIsDisplayed()
        }
    }
}
