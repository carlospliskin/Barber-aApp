package com.barberia.core.designsystem.component

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp

/**
 * SMALL-1: texto de un renglón que, si no cabe (teléfono chico o letra grande del sistema, común en Xiaomi y Honor),
 * baja su tamaño hasta [minSize] en vez de cortarse con «…» o partirse a media palabra. Para etiquetas cortas
 * (pestañas, tarjetas de números, horas grandes); un texto largo debe poder bajar de renglón y no usa esto.
 */
@Composable
fun BarberFitText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    minSize: TextUnit = 8.sp
) {
    val merged = style.merge(TextStyle(fontSize = fontSize, fontWeight = fontWeight))
    val max = if (merged.fontSize.isSpecified) merged.fontSize else 14.sp
    Text(
        text,
        modifier,
        color = color,
        style = merged,
        textAlign = textAlign,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        autoSize = TextAutoSize.StepBased(minFontSize = minSize, maxFontSize = max, stepSize = 0.5.sp)
    )
}
