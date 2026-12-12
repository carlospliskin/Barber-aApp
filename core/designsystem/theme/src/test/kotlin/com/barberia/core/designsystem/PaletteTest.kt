package com.barberia.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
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

    /** DS-1: mismo orden que el lienzo; las claves guardadas en Firestore no cambian, solo su aspecto. */
    @Test fun `hay seis temas en el orden del lienzo`() {
        assertEquals(
            listOf(
                BarberPalette.OBSIDIAN, // Obsidiana y oro
                BarberPalette.POLE_CLASSIC, // Poste clásico
                BarberPalette.WINE, // Rojo navaja
                BarberPalette.BRITISH_GREEN, // Petróleo y madera
                BarberPalette.POLE_NIGHT, // Azul noche
                BarberPalette.WHISKY // Concreto y nogal
            ),
            BarberPalette.entries
        )
    }

    /** DS-1: cada tema llena los 14 colores con nombre del lienzo «Sistema de diseño · Colores». */
    @Test fun `los colores con nombre son los del lienzo`() {
        fun hex(c: Color) = "#%06X".format(c.toArgb() and 0xFFFFFF)
        fun row(p: BarberPalette) = with(p.tokens) {
            listOf(
                fondo, superficie, linea, texto, texto2, acento, sobreAcento,
                acentoSuave, sobreAcentoSuave, exito, exitoSuave, sobreExitoSuave, peligro
            ).joinToString(" ") { hex(it) }
        }
        assertEquals(
            "#0A0A0B #16171A #26282D #F0F0F5 #A3A8B4 #DDAE6A #0A0A0B #2B2418 #EFD08E #3DD68C #13241A #A8E0BE #FF8A8A",
            row(BarberPalette.OBSIDIAN)
        )
        assertEquals(
            "#FAFAF7 #FFFFFF #E2E2DA #14213D #5A6275 #1E3A8A #FFFFFF #E4E9F6 #1E3A8A #1F7A4D #E3F2EA #14583A #B42318",
            row(BarberPalette.POLE_CLASSIC)
        )
        assertEquals(
            "#121212 #1C1C1C #2E2E2E #F5F2F0 #ABA6A3 #E85E63 #121212 #3A1517 #FFB3B5 #3DD68C #132A1D #A8E0BE #FFB27A",
            row(BarberPalette.WINE)
        )
        assertEquals(
            "#F5EFE6 #FFFFFF #E0D5C4 #10292B #556466 #0F5F5F #FFFFFF #DCEDEA #0B4747 #1F7A4D #E3F2EA #14583A #B42318",
            row(BarberPalette.BRITISH_GREEN)
        )
        assertEquals(
            "#0B1422 #132036 #24365A #EEF3FA #9FB0C8 #8EC5FF #0B1422 #16314F #BFE0FF #3DD68C #10291F #A8E0BE #FF8A8A",
            row(BarberPalette.POLE_NIGHT)
        )
        assertEquals(
            "#ECEBE8 #FAFAF8 #D3D0C9 #1A1A1A #57544F #7A4E2B #FFFFFF #EADBCB #5E3B1F #1F7A4D #E3F2EA #14583A #B42318",
            row(BarberPalette.WHISKY)
        )
        // Superficie 2 (pistas, segmentos, campos) queda entre Superficie y Línea: #1E1F23 en Obsidiana, como el lienzo.
        assertEquals("#1E1F23", hex(BarberPalette.OBSIDIAN.tokens.superficie2))
    }

    /** DS-1: Material toma sus colores de los 14 con nombre, así las pantallas que aún usan Material cambian solas. */
    @Test fun `el esquema de Material sale de los colores con nombre`() {
        BarberPalette.entries.forEach { p ->
            val t = p.tokens
            val s = p.colorScheme
            assertEquals("$p fondo", t.fondo, s.background)
            assertEquals("$p superficie", t.superficie, s.surface)
            assertEquals("$p superficie 2", t.superficie2, s.surfaceVariant)
            assertEquals("$p texto", t.texto, s.onSurface)
            assertEquals("$p texto 2", t.texto2, s.onSurfaceVariant)
            assertEquals("$p linea", t.linea, s.outlineVariant)
            assertEquals("$p acento", t.acento, s.primary)
            assertEquals("$p sobre acento", t.sobreAcento, s.onPrimary)
            assertEquals("$p acento suave", t.acentoSuave, s.primaryContainer)
            assertEquals("$p sobre acento suave", t.sobreAcentoSuave, s.onPrimaryContainer)
            assertEquals("$p peligro", t.peligro, s.error)
        }
    }

    /** DS-1: el aviso con «Deshacer» va invertido (caja del color del texto) y su acción se lee. */
    @Test fun `el aviso con deshacer va invertido y se lee`() {
        BarberPalette.entries.forEach { p ->
            val s = p.colorScheme
            assertEquals("$p caja invertida", p.tokens.texto, s.inverseSurface)
            assertEquals("$p texto invertido", p.tokens.fondo, s.inverseOnSurface)
            check("$p texto del aviso", s.inverseOnSurface, s.inverseSurface)
            check("$p deshacer", s.inversePrimary, s.inverseSurface)
        }
    }

    /** Las sobre-cajas de éxito se leen (estado «Abierto», «Confirmó»). */
    @Test fun `el exito se lee en su caja y sobre la tarjeta`() {
        BarberPalette.entries.forEach { p ->
            val t = p.tokens
            check("$p sobre exito suave", t.sobreExitoSuave, t.exitoSuave)
            check("$p exito/tarjeta", t.exito, t.superficie, min = 3.0)
            check("$p peligro en su caja", t.peligro, t.peligroSuave)
            check("$p sobre acento suave/superficie 2", t.texto2, t.superficie2)
        }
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
            // DS-1: las pantallas ponen texto del acento sobre tarjetas `surfaceVariant` y cajas del acento suave.
            check("$p acento/superficie 2", s.primary, s.surfaceVariant)
            check("$p acento/acento suave", s.primary, s.primaryContainer)
            check("$p aviso/superficie 2", s.tertiary, s.surfaceVariant)
            check("$p peligro/superficie 2", s.error, s.surfaceVariant)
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

    @Test fun `tres temas son claros (iconos oscuros en la barra de estado)`() {
        assertEquals(
            listOf(BarberPalette.POLE_CLASSIC, BarberPalette.BRITISH_GREEN, BarberPalette.WHISKY),
            BarberPalette.entries.filterNot { it.isDark }
        )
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
