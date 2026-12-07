package com.barberia.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.barberia.core.designsystem.theme.BarberPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** T1: cada tema se lee bien (WCAG AA: 4.5:1 en texto normal). */
class PaletteTest {
    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun check(name: String, fg: Color, bg: Color) {
        val c = contrast(fg, bg)
        assertTrue("$name: contraste ${"%.2f".format(c)} < 4.5", c >= 4.5)
    }

    @Test fun `hay seis temas y el primero es Obsidiana y oro`() {
        assertEquals(6, BarberPalette.entries.size)
        assertEquals(BarberPalette.OBSIDIAN, BarberPalette.entries.first())
    }

    @Test fun `texto sobre fondo, tarjeta y boton se lee en todos los temas`() {
        BarberPalette.entries.forEach { p ->
            val s = p.colorScheme
            check("$p texto/fondo", s.onBackground, s.background)
            check("$p texto/tarjeta", s.onSurface, s.surface)
            check("$p texto secundario/tarjeta", s.onSurfaceVariant, s.surfaceVariant)
            check("$p boton", s.onPrimary, s.primary)
            check("$p acento/fondo", s.primary, s.background)
            check("$p error/fondo", s.error, s.background)
        }
    }

    @Test fun `solo Poste clasico es claro (iconos oscuros en la barra de estado)`() {
        assertEquals(listOf(BarberPalette.POLE_CLASSIC), BarberPalette.entries.filterNot { it.isDark })
    }
}
