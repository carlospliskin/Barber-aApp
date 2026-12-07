package com.barberia.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/** Paleta Obsidian + Gold heredada del diseño Flutter. */
object BarberColors {
    val Obsidian = Color(0xFF0A0A0B)
    val Carbon = Color(0xFF111114)
    val Graphite = Color(0xFF1A1A1F)
    val Slate = Color(0xFF242429)
    val Smoke = Color(0xFF2E2E35)
    val Mist = Color(0xFF3D3D47)
    val Ash = Color(0xFF6B6B78)
    val Silver = Color(0xFF9898A8)
    val Pearl = Color(0xFFC8C8D8)
    val Ivory = Color(0xFFF0F0F5)
    val White = Color(0xFFFAFAFA)

    val Gold = Color(0xFFC9A84C)
    val GoldLight = Color(0xFFE8C97A)
    val GoldDeep = Color(0xFFA07832)

    val Confirmed = Color(0xFF3A9B6F)
    val Pending = Gold
    val Error = Color(0xFFC44B3A)

    /** Error legible sobre fondos oscuros (4.5:1); `Error` queda para chips y marcas, no para texto. */
    val ErrorOnDark = Color(0xFFE5675A)
    val NoShow = Color(0xFF7B4FB5)

    /**
     * Avisos (ámbar): algo que conviene atender pero no es grave ni se pierde nada. El rojo (`error`) queda
     * solo para borrar, cancelar y lo que no se puede deshacer.
     */
    val WarningOnDark = Color(0xFFF0A645)
    val WarningContainerDark = Color(0xFF3B2A12)
    val OnWarningContainerDark = Color(0xFFFFDDAA)
    val WarningOnLight = Color(0xFF8A5300)
    val WarningContainerLight = Color(0xFFFBE7C6)
    val OnWarningContainerLight = Color(0xFF4F3000)
}
