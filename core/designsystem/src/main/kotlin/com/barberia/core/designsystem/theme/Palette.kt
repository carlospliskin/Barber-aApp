package com.barberia.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * T1: temas que el dueño elige para su barbería. El orden es el de la lista que ve el dueño; el primero es el de
 * por defecto. Cada uno pasa `PaletteTest` (contraste WCAG AA; Q5: también texto secundario, cajas de color y
 * bordes de campos a 3:1).
 */
enum class BarberPalette(val isDark: Boolean, val colorScheme: ColorScheme) {
    /** Negro y oro: el de siempre. */
    OBSIDIAN(
        true,
        dark(
            bg = BarberColors.Obsidian, surface = BarberColors.Carbon, variant = BarberColors.Graphite,
            primary = BarberColors.Gold, primaryDeep = Color(0xFF906C2D), secondary = BarberColors.GoldLight,
            text = BarberColors.Ivory, muted = BarberColors.Silver, outline = Color(0xFF62626F), outlineVariant = BarberColors.Smoke
        )
    ),

    /** El poste de barbero: crema, rojo y azul marino (el único claro). */
    POLE_CLASSIC(
        false,
        lightColorScheme(
            primary = Color(0xFFB22234), onPrimary = Color.White,
            primaryContainer = Color(0xFFF6D9DC), onPrimaryContainer = Color(0xFF5C0F18),
            secondary = Color(0xFF1F3A5F), onSecondary = Color.White,
            secondaryContainer = Color(0xFFDCE4EF), onSecondaryContainer = Color(0xFF1F3A5F),
            background = Color(0xFFF6F1E7), onBackground = Color(0xFF1C2433),
            surface = Color(0xFFFFFFFF), onSurface = Color(0xFF1C2433),
            surfaceVariant = Color(0xFFEFE7D8), onSurfaceVariant = Color(0xFF3D4A5C),
            outline = Color(0xFF848994), outlineVariant = Color(0xFFD9D1C2),
            tertiary = BarberColors.WarningOnLight, onTertiary = Color.White,
            tertiaryContainer = BarberColors.WarningContainerLight, onTertiaryContainer = BarberColors.OnWarningContainerLight,
            error = Color(0xFF9F1D1D), onError = Color.White
        )
    ),

    /** Poste de noche: azul noche y rojo. */
    POLE_NIGHT(
        true,
        dark(
            bg = Color(0xFF0E1420), surface = Color(0xFF141C2E), variant = Color(0xFF1A243C),
            primary = Color(0xFFF05A5A), primaryDeep = Color(0xFF9E2B2B), secondary = Color(0xFFB9C7E0),
            text = Color(0xFFEEF1F6), muted = Color(0xFF9DB0D0), outline = Color(0xFF5B6A89), outlineVariant = Color(0xFF26314A)
        )
    ),

    /** Whisky y cuero: café y cobre. */
    WHISKY(
        true,
        dark(
            bg = Color(0xFF15100C), surface = Color(0xFF1F1813), variant = Color(0xFF2A211A),
            primary = Color(0xFFD08A4A), primaryDeep = Color(0xFF8A5528), secondary = Color(0xFFE6B98A),
            text = Color(0xFFF1E7DA), muted = Color(0xFFB59C84), outline = Color(0xFF776453), outlineVariant = Color(0xFF33291F)
        )
    ),

    /** Verde inglés: verde botella y latón. */
    BRITISH_GREEN(
        true,
        dark(
            bg = Color(0xFF0B1913), surface = Color(0xFF12241B), variant = Color(0xFF1A3226),
            primary = Color(0xFFCFAE5C), primaryDeep = Color(0xFF866F32), secondary = Color(0xFFE3CD8F),
            text = Color(0xFFECEBE2), muted = Color(0xFF9DB8A9), outline = Color(0xFF587363), outlineVariant = Color(0xFF223A2D)
        )
    ),

    /** Vino y carbón: burdeos y marfil. */
    WINE(
        true,
        dark(
            bg = Color(0xFF121012), surface = Color(0xFF1C181B), variant = Color(0xFF272126),
            primary = Color(0xFFD9677A), primaryDeep = Color(0xFF8E2B3A), secondary = Color(0xFFEAB8C0),
            text = Color(0xFFF3ECE8), muted = Color(0xFFBBA5AB), outline = Color(0xFF74636B), outlineVariant = Color(0xFF332A30)
        )
    );

    companion object {
        val DEFAULT = OBSIDIAN
    }
}

/** Esquema oscuro común: texto oscuro sobre el acento (todos los acentos oscuros son claros). */
private fun dark(
    bg: Color,
    surface: Color,
    variant: Color,
    primary: Color,
    primaryDeep: Color,
    secondary: Color,
    text: Color,
    muted: Color,
    outline: Color,
    outlineVariant: Color
) = darkColorScheme(
    primary = primary,
    onPrimary = bg,
    primaryContainer = primaryDeep,
    onPrimaryContainer = BarberColors.White,
    secondary = secondary,
    onSecondary = bg,
    secondaryContainer = variant,
    onSecondaryContainer = primary,
    background = bg,
    onBackground = text,
    surface = surface,
    onSurface = text,
    surfaceVariant = variant,
    onSurfaceVariant = muted,
    outline = outline,
    outlineVariant = outlineVariant,
    tertiary = BarberColors.WarningOnDark,
    onTertiary = bg,
    tertiaryContainer = BarberColors.WarningContainerDark,
    onTertiaryContainer = BarberColors.OnWarningContainerDark,
    error = BarberColors.ErrorOnDark,
    onError = bg
)
