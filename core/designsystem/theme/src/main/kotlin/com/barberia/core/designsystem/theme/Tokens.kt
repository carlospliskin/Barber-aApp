package com.barberia.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

/**
 * DS-1: los 14 colores con nombre del lienzo «Sistema de diseño · Colores». Cada tema los llena; los componentes solo
 * usan estos nombres (o el esquema de Material que sale de ellos), nunca un color suelto, así que cambiar de tema no
 * toca ninguna pantalla.
 */
@Immutable
data class BarberTokens(
    val fondo: Color,
    val superficie: Color,
    val linea: Color,
    val texto: Color,
    val texto2: Color,
    val acento: Color,
    /** Texto e íconos sobre el acento (botón primario, chip activo). */
    val sobreAcento: Color,
    val acentoSuave: Color,
    /** Texto sobre el acento suave (estado «Por aprobar», avatar, «Próxima en 25 min»). */
    val sobreAcentoSuave: Color,
    val exito: Color,
    val exitoSuave: Color,
    /** Texto sobre el éxito suave (estado «Abierto», «Confirmó»). */
    val sobreExitoSuave: Color,
    val peligro: Color,
    /** Pistas de barras, segmentos y chips apagados: entre la superficie y la línea. */
    val superficie2: Color = lerp(superficie, linea, 0.5f)
) {
    /** Caja de peligro («No vino»): el peligro apenas sobre el fondo. */
    val peligroSuave: Color get() = lerp(fondo, peligro, 0.14f)

    /**
     * Borde de campos y controles. La línea del lienzo es decorativa; WCAG 1.4.11 pide 3:1 en bordes que dicen
     * «aquí se escribe», así que se acerca al texto 2 lo justo para pasar sobre el fondo y la superficie.
     */
    val borde: Color by lazy {
        (0..10).map { lerp(linea, texto2, it / 10f) }.first { c ->
            contrast(c, fondo) >= BORDER_CONTRAST && contrast(c, superficie) >= BORDER_CONTRAST
        }
    }

    private companion object {
        const val BORDER_CONTRAST = 3.0
    }
}

internal fun contrast(a: Color, b: Color): Double {
    val la = a.relativeLuminance()
    val lb = b.relativeLuminance()
    return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
}

private fun Color.relativeLuminance(): Double {
    fun ch(v: Float): Double = if (v <= 0.03928f) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
    return 0.2126 * ch(red) + 0.7152 * ch(green) + 0.0722 * ch(blue)
}

/** Los colores con nombre del tema activo: `BarberTheme.tokens.acento`. */
val LocalBarberTokens = staticCompositionLocalOf { BarberPalette.DEFAULT.tokens }

/** DS-1: radios del lienzo: chips y campos 12, filas y avisos 14, tarjetas, hojas y diálogos 20, botones en píldora. */
object BarberRadius {
    val Chip = 12.dp
    val Row = 14.dp
    val Card = 20.dp
    val Pill = 24.dp
}

/** DS-1: espacios del lienzo (múltiplos de 2 que se repiten en todas las vistas). */
object BarberSpace {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
}

internal val BarberShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(BarberRadius.Chip),
    medium = RoundedCornerShape(BarberRadius.Row),
    large = RoundedCornerShape(BarberRadius.Card),
    extraLarge = RoundedCornerShape(BarberRadius.Pill)
)
