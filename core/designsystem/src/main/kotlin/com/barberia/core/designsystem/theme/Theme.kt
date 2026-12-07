package com.barberia.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

/** Tema de la app: los colores de la barbería (T1) y la tipografía "Atrevido" (Syne + Manrope). */
@Composable
fun BarberTheme(palette: BarberPalette = BarberPalette.DEFAULT, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = palette.colorScheme, typography = BarberTypography, content = content)
}
