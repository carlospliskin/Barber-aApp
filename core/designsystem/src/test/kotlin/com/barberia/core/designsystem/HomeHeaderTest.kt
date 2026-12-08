package com.barberia.core.designsystem

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import com.barberia.core.designsystem.component.BarberHomeHeader
import com.barberia.core.designsystem.theme.BarberTheme
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** HOME-5: el nombre de la barbería se ve completo aunque sea largo (sin «…»). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class HomeHeaderTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `un nombre largo cabe completo`() {
        val name = "Barbería Los Hermanos Hernández de Coyoacán"
        compose.setContent { BarberTheme { BarberHomeHeader(name, "Buenos días, Bruno", "Martes 8 de diciembre") } }
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(name).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
        assertFalse("el nombre se corta", layouts.first().hasVisualOverflow)
    }
}
