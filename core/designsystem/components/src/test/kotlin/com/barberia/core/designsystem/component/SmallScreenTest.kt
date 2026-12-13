package com.barberia.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.barberia.core.designsystem.theme.BarberTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * SMALL-1: teléfono chico (5", 360 × 640 dp) con la letra grande que traen muchos Xiaomi y Honor (130 %). Las etiquetas
 * de la barra de abajo y de las tarjetas de números caben en un renglón: ni se pegan, ni se cortan con «…», ni se
 * parten a media palabra («Canjead / os»).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xhdpi")
class SmallScreenTest {
    @get:Rule val compose = createComposeRule()

    private fun show(content: @Composable () -> Unit) = compose.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale = 1.3f)) { BarberTheme { content() } }
    }

    private fun SemanticsNodeInteraction.layout(): TextLayoutResult {
        val out = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(out)
        return out.first()
    }

    private fun assertOneLine(text: String) {
        val l = compose.onNodeWithText(text).layout()
        assertEquals("«$text» en un renglón", 1, l.lineCount)
        assertFalse("«$text» sin «…»", l.isLineEllipsized(0))
        assertFalse("«$text» cabe completo", l.hasVisualOverflow)
    }

    @Test fun `la barra del duenio cabe con letra grande`() {
        val tabs = listOf("Hoy", "Agenda", "Catálogo", "Clientes", "Más")
        show { BarberNavBar(tabs.map { BarberNavItem(it, Icons.Filled.Home) }, 0, {}) }
        tabs.forEach(::assertOneLine)
    }

    @Test fun `la barra del cliente cabe con letra grande`() {
        val tabs = listOf("Inicio", "Reservar", "Mis citas", "Premios", "Perfil")
        show { BarberNavBar(tabs.map { BarberNavItem(it, Icons.Filled.Home) }, 0, {}) }
        tabs.forEach(::assertOneLine)
    }

    @Test fun `tres tarjetas de numeros por renglon no parten la etiqueta`() {
        show {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BarberMetricCard("Visitas", "0", Modifier.weight(1f), compact = true)
                BarberMetricCard("Canjeados", "0", Modifier.weight(1f), compact = true)
                BarberMetricCard("Por cobrar", "$1,500", Modifier.weight(1f), compact = true)
            }
        }
        listOf("Visitas", "Canjeados", "Por cobrar", "$1,500").forEach(::assertOneLine)
    }

    // Visto en el A33 (letra 115 %): «Cambiar de modo (dueño / cliente)» bajaba a un renglón que el alto fijo cortaba.
    @Test fun `los botones de alto fijo no cortan el texto con letra grande`() {
        show {
            androidx.compose.foundation.layout.Column {
                BarberOutlinedButton("Cambiar de modo (dueño / cliente)", onClick = {})
                BarberButton("Reservar con el barbero que quieras", onClick = {})
                BarberDangerButton("Eliminar la cuenta y todos mis datos", onClick = {})
            }
        }
        assertOneLine("Cambiar de modo (dueño / cliente)")
        assertOneLine("Reservar con el barbero que quieras")
        assertOneLine("Eliminar la cuenta y todos mis datos")
    }

    @Test fun `la cabecera baja la campanita y el codigo cuando el ancho no alcanza`() {
        // 360 dp − márgenes = 328 dp de tarjeta.
        assertTrue(headerIsNarrow(328.dp, fontScale = 1.3f)) // Xiaomi/Honor chico con letra grande
        assertTrue(headerIsNarrow(328.dp, fontScale = 1f)) // teléfono de 360 dp con letra normal
        assertFalse(headerIsNarrow(379.dp, fontScale = 1f)) // 411 dp (Pixel, Galaxy S) con letra normal
        assertTrue(headerIsNarrow(379.dp, fontScale = 1.3f)) // el mismo con letra grande
    }
}
