package com.barberia.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.barberia.core.designsystem.theme.R

/** Fuentes variables (licencia OFL, en `licenses/`): un archivo por familia, el peso se elige al usarlas. */
private fun variable(res: Int, weights: List<Int>) = FontFamily(
    weights.map { w -> Font(res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w))) }
)

/** Syne: títulos con carácter (tipografía "Atrevido"). */
val Syne = variable(R.font.syne, listOf(400, 500, 600, 700, 800))

/** Manrope: texto y botones, muy legible en tamaños chicos. */
val Manrope = variable(R.font.manrope, listOf(400, 500, 600, 700))

private val base = Typography()

private fun TextStyle.syne(weight: Int) = copy(fontFamily = Syne, fontWeight = FontWeight(weight))
private fun TextStyle.manrope(weight: Int) = copy(fontFamily = Manrope, fontWeight = FontWeight(weight))

val BarberTypography = Typography(
    displayLarge = base.displayLarge.syne(700),
    displayMedium = base.displayMedium.syne(700),
    displaySmall = base.displaySmall.syne(700),
    headlineLarge = base.headlineLarge.syne(700),
    headlineMedium = base.headlineMedium.syne(700),
    headlineSmall = base.headlineSmall.syne(600),
    titleLarge = base.titleLarge.syne(600),
    titleMedium = base.titleMedium.manrope(600),
    titleSmall = base.titleSmall.manrope(600),
    bodyLarge = base.bodyLarge.manrope(400),
    bodyMedium = base.bodyMedium.manrope(400),
    bodySmall = base.bodySmall.manrope(400),
    labelLarge = base.labelLarge.manrope(600),
    labelMedium = base.labelMedium.manrope(600),
    labelSmall = base.labelSmall.manrope(500)
)
