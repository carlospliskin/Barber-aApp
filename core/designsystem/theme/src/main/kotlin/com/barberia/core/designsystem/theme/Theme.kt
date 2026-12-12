package com.barberia.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

/**
 * Tema de la app: los colores con nombre de la barbería (T1 / DS-1), sus radios y la tipografía "Atrevido"
 * (Syne + Manrope).
 */
@Composable
fun BarberTheme(palette: BarberPalette = BarberPalette.DEFAULT, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalBarberTokens provides palette.tokens) {
        MaterialTheme(colorScheme = palette.colorScheme, typography = BarberTypography, shapes = BarberShapes, content = content)
    }
}

/** Acceso corto a los colores con nombre del tema activo: `BarberTheme.tokens.acento`. */
object BarberTheme {
    val tokens: BarberTokens
        @Composable @ReadOnlyComposable
        get() = LocalBarberTokens.current
}
