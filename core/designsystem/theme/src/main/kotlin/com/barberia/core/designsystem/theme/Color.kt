package com.barberia.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * Avisos (ámbar): algo que conviene atender pero no es grave ni se pierde nada. El rojo (`error`) queda solo para
 * borrar, cancelar y lo que no se puede deshacer. Son los únicos colores fuera de los 14 con nombre (DS-1) y van en
 * `tertiary` del esquema de cada tema.
 */
object BarberColors {
    val WarningOnDark = Color(0xFFF0A645)
    val WarningContainerDark = Color(0xFF3B2A12)
    val OnWarningContainerDark = Color(0xFFFFDDAA)
    val WarningOnLight = Color(0xFF8A5300)
    val WarningContainerLight = Color(0xFFFBE7C6)
    val OnWarningContainerLight = Color(0xFF4F3000)
}
