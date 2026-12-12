package com.barberia.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * T1 / DS-1: los 6 temas del lienzo que el dueño elige para su barbería, en el orden de su lista (el primero es el de
 * por defecto). Las claves son las que ya guarda Firestore (`ShopTheme`), así que no hay que migrar datos ni reglas:
 * cada clave vieja tomó el tema nuevo más parecido. Cada uno pasa `PaletteTest` (contraste WCAG AA).
 */
enum class BarberPalette(val isDark: Boolean, val tokens: BarberTokens) {
    /** Obsidiana y oro: barbería negra con luces cálidas y detalles dorados. */
    OBSIDIAN(
        true,
        BarberTokens(
            fondo = Color(0xFF0A0A0B), superficie = Color(0xFF16171A), linea = Color(0xFF26282D),
            texto = Color(0xFFF0F0F5), texto2 = Color(0xFFA3A8B4),
            acento = Color(0xFFDDAE6A), sobreAcento = Color(0xFF0A0A0B),
            acentoSuave = Color(0xFF2B2418), sobreAcentoSuave = Color(0xFFEFD08E),
            exito = Color(0xFF3DD68C), exitoSuave = Color(0xFF13241A), sobreExitoSuave = Color(0xFFA8E0BE),
            peligro = Color(0xFFFF8A8A)
        )
    ),

    /** Poste clásico: el poste de barbero, blanco, azul marino y una raya roja. */
    POLE_CLASSIC(
        false,
        BarberTokens(
            fondo = Color(0xFFFAFAF7), superficie = Color(0xFFFFFFFF), linea = Color(0xFFE2E2DA),
            texto = Color(0xFF14213D), texto2 = Color(0xFF5A6275),
            acento = Color(0xFF1E3A8A), sobreAcento = Color(0xFFFFFFFF),
            acentoSuave = Color(0xFFE4E9F6), sobreAcentoSuave = Color(0xFF1E3A8A),
            exito = Color(0xFF1F7A4D), exitoSuave = Color(0xFFE3F2EA), sobreExitoSuave = Color(0xFF14583A),
            peligro = Color(0xFFB42318)
        )
    ),

    /** Rojo navaja: pared roja, sillones negros y espejos (antes «Vino y carbón»). */
    WINE(
        true,
        BarberTokens(
            fondo = Color(0xFF121212), superficie = Color(0xFF1C1C1C), linea = Color(0xFF2E2E2E),
            texto = Color(0xFFF5F2F0), texto2 = Color(0xFFABA6A3),
            // Lienzo: #E5484D. Como texto en tarjetas daba 4.10–4.35:1; este rojo un poco más claro pasa 4.5 en todas.
            acento = Color(0xFFE85E63), sobreAcento = Color(0xFF121212),
            acentoSuave = Color(0xFF3A1517), sobreAcentoSuave = Color(0xFFFFB3B5),
            exito = Color(0xFF3DD68C), exitoSuave = Color(0xFF132A1D), sobreExitoSuave = Color(0xFFA8E0BE),
            peligro = Color(0xFFFFB27A)
        )
    ),

    /** Petróleo y madera: muros verde petróleo, techo de madera y focos cálidos (antes «Verde inglés»). */
    BRITISH_GREEN(
        false,
        BarberTokens(
            fondo = Color(0xFFF5EFE6), superficie = Color(0xFFFFFFFF), linea = Color(0xFFE0D5C4),
            texto = Color(0xFF10292B), texto2 = Color(0xFF556466),
            acento = Color(0xFF0F5F5F), sobreAcento = Color(0xFFFFFFFF),
            acentoSuave = Color(0xFFDCEDEA), sobreAcentoSuave = Color(0xFF0B4747),
            exito = Color(0xFF1F7A4D), exitoSuave = Color(0xFFE3F2EA), sobreExitoSuave = Color(0xFF14583A),
            peligro = Color(0xFFB42318)
        )
    ),

    /** Azul noche: azul profundo con techo de luces hexagonales (antes «Poste nocturno»). */
    POLE_NIGHT(
        true,
        BarberTokens(
            fondo = Color(0xFF0B1422), superficie = Color(0xFF132036), linea = Color(0xFF24365A),
            texto = Color(0xFFEEF3FA), texto2 = Color(0xFF9FB0C8),
            acento = Color(0xFF8EC5FF), sobreAcento = Color(0xFF0B1422),
            acentoSuave = Color(0xFF16314F), sobreAcentoSuave = Color(0xFFBFE0FF),
            exito = Color(0xFF3DD68C), exitoSuave = Color(0xFF10291F), sobreExitoSuave = Color(0xFFA8E0BE),
            peligro = Color(0xFFFF8A8A)
        )
    ),

    /** Concreto y nogal: gris cemento, ladrillo negro y piso de madera (antes «Whisky y cuero»). */
    WHISKY(
        false,
        BarberTokens(
            fondo = Color(0xFFECEBE8), superficie = Color(0xFFFAFAF8), linea = Color(0xFFD3D0C9),
            texto = Color(0xFF1A1A1A), texto2 = Color(0xFF57544F),
            acento = Color(0xFF7A4E2B), sobreAcento = Color(0xFFFFFFFF),
            acentoSuave = Color(0xFFEADBCB), sobreAcentoSuave = Color(0xFF5E3B1F),
            exito = Color(0xFF1F7A4D), exitoSuave = Color(0xFFE3F2EA), sobreExitoSuave = Color(0xFF14583A),
            peligro = Color(0xFFB42318)
        )
    );

    /** Esquema de Material armado con los colores con nombre: lo que aún usa Material cambia con el tema. */
    val colorScheme: ColorScheme by lazy { tokens.toColorScheme(isDark) }

    companion object {
        val DEFAULT = OBSIDIAN
    }
}

private fun BarberTokens.toColorScheme(dark: Boolean): ColorScheme {
    val onError = if (dark) fondo else Color.White
    return if (dark) {
        darkColorScheme(
            primary = acento, onPrimary = sobreAcento, primaryContainer = acentoSuave, onPrimaryContainer = sobreAcentoSuave,
            secondary = acento, onSecondary = sobreAcento, secondaryContainer = acentoSuave, onSecondaryContainer = sobreAcentoSuave,
            tertiary = BarberColors.WarningOnDark, onTertiary = fondo,
            tertiaryContainer = BarberColors.WarningContainerDark, onTertiaryContainer = BarberColors.OnWarningContainerDark,
            background = fondo, onBackground = texto, surface = superficie, onSurface = texto,
            surfaceVariant = superficie2, onSurfaceVariant = texto2,
            surfaceContainerLowest = fondo, surfaceContainerLow = superficie, surfaceContainer = superficie,
            surfaceContainerHigh = superficie, surfaceContainerHighest = superficie2,
            surfaceBright = superficie2, surfaceDim = fondo,
            outline = borde, outlineVariant = linea,
            error = peligro, onError = onError, errorContainer = peligroSuave, onErrorContainer = peligro,
            // DS-1: «Deshacer» va en caja invertida (color del texto) con la acción del color del fondo.
            inverseSurface = texto, inverseOnSurface = fondo, inversePrimary = fondo
        )
    } else {
        lightColorScheme(
            primary = acento, onPrimary = sobreAcento, primaryContainer = acentoSuave, onPrimaryContainer = sobreAcentoSuave,
            secondary = acento, onSecondary = sobreAcento, secondaryContainer = acentoSuave, onSecondaryContainer = sobreAcentoSuave,
            tertiary = BarberColors.WarningOnLight, onTertiary = Color.White,
            tertiaryContainer = BarberColors.WarningContainerLight, onTertiaryContainer = BarberColors.OnWarningContainerLight,
            background = fondo, onBackground = texto, surface = superficie, onSurface = texto,
            surfaceVariant = superficie2, onSurfaceVariant = texto2,
            surfaceContainerLowest = superficie, surfaceContainerLow = superficie, surfaceContainer = superficie,
            surfaceContainerHigh = superficie, surfaceContainerHighest = superficie2,
            surfaceBright = superficie, surfaceDim = linea,
            outline = borde, outlineVariant = linea,
            error = peligro, onError = onError, errorContainer = peligroSuave, onErrorContainer = peligro,
            // DS-1: «Deshacer» va en caja invertida (color del texto) con la acción del color del fondo.
            inverseSurface = texto, inverseOnSurface = fondo, inversePrimary = fondo
        )
    }
}
