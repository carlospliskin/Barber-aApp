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

    private fun check(name: String, fg: Color, bg: Color, min: Double = 4.5) {
        val c = contrast(fg, bg)
        assertTrue("$name: contraste ${"%.2f".format(c)} < $min", c >= min)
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

    /** Q5: los pares que faltaban (texto gris en tarjetas, chips y cajas de color, bordes de campos). */
    @Test fun `Q5 texto secundario, contenedores y bordes se leen en todos los temas`() {
        val failures = mutableListOf<String>()
        fun check(name: String, fg: Color, bg: Color, min: Double = 4.5) {
            val c = contrast(fg, bg)
            if (c < min) failures += "$name ${"%.2f".format(c)} < $min"
        }
        BarberPalette.entries.forEach { p ->
            val s = p.colorScheme
            check("$p texto secundario/tarjeta", s.onSurfaceVariant, s.surface)
            check("$p texto secundario/fondo", s.onSurfaceVariant, s.background)
            check("$p acento/tarjeta", s.primary, s.surface)
            check("$p caja de acento", s.onPrimaryContainer, s.primaryContainer)
            check("$p caja secundaria", s.onSecondaryContainer, s.secondaryContainer)
            check("$p boton secundario", s.onSecondary, s.secondary)
            check("$p texto sobre error", s.onError, s.error)
            // WCAG 1.4.11: bordes de campos y controles, 3:1
            check("$p borde/fondo", s.outline, s.background, min = 3.0)
            check("$p borde/tarjeta", s.outline, s.surface, min = 3.0)
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test fun `solo Poste clasico es claro (iconos oscuros en la barra de estado)`() {
        assertEquals(listOf(BarberPalette.POLE_CLASSIC), BarberPalette.entries.filterNot { it.isDark })
    }

    /** El rojo es solo para borrar o lo que no se deshace. Los avisos usan ámbar (tertiary), que se lee y no es rojo. */
    @Test fun `el aviso se lee, no es rojo y es distinto del error`() {
        BarberPalette.entries.forEach { p ->
            val s = p.colorScheme
            check("$p aviso/fondo", s.tertiary, s.background)
            check("$p aviso/tarjeta", s.tertiary, s.surface)
            check("$p texto/caja de aviso", s.onTertiaryContainer, s.tertiaryContainer)
            val hue = hue(s.tertiary)
            assertTrue("$p aviso con tono ${"%.0f".format(hue)}°: debe ser ámbar (30–60°)", hue in 30f..60f)
        }
    }

    private fun hue(c: Color): Float {
        val hsv = FloatArray(3)
        val max = maxOf(c.red, c.green, c.blue)
        val min = minOf(c.red, c.green, c.blue)
        val d = max - min
        if (d == 0f) return 0f
        hsv[0] = when (max) {
            c.red -> 60 * (((c.green - c.blue) / d) % 6)
            c.green -> 60 * (((c.blue - c.red) / d) + 2)
            else -> 60 * (((c.red - c.green) / d) + 4)
        }
        return (hsv[0] + 360) % 360
    }
}
