package com.barberia.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.barberia.core.designsystem.components.R

/**
 * LOAD-1: el loader de la marca: el poste de barbería (el mismo de `brand_pole`) con sus franjas subiendo,
 * como el de verdad. Toma los colores del tema de la barbería ([color] = poste; franjas oscuras del fondo).
 */
@Composable
fun BarberLoader(
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    stripeColor: Color = MaterialTheme.colorScheme.background
) {
    val shift by rememberInfiniteTransition(label = "poste").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "franjas"
    )
    val label = stringResource(R.string.ds_loading)
    Canvas(modifier.size(width = height * POLE_RATIO, height = height).semantics { contentDescription = label }) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.06f
        // Bolita y tapas, como el poste de la marca.
        drawCircle(color, radius = w * 0.11f, center = Offset(w / 2, w * 0.11f))
        val capH = h * 0.075f
        val capTop = w * 0.24f
        drawRoundRect(color, Offset(0f, capTop), Size(w, capH), CornerRadius(capH / 2))
        drawRoundRect(color, Offset(0f, h - capH), Size(w, capH), CornerRadius(capH / 2))
        // Vidrio: cápsula con franjas diagonales que suben.
        val glassLeft = w * 0.1f
        val glassTop = capTop + capH + stroke
        val glassW = w - glassLeft * 2
        val glassH = h - capH - glassTop - stroke
        val glass = Path().apply {
            addRoundRect(
                RoundRect(glassLeft, glassTop, glassLeft + glassW, glassTop + glassH, CornerRadius(glassW / 2))
            )
        }
        clipPath(glass) {
            drawRect(color, Offset(glassLeft, glassTop), Size(glassW, glassH))
            val period = glassW * 0.9f
            val tilt = glassW * 0.55f
            var y = glassTop - period * 2 + (1f - shift) * period
            while (y < glassTop + glassH + period) {
                val stripe = Path().apply {
                    moveTo(glassLeft, y + tilt)
                    lineTo(glassLeft + glassW, y)
                    lineTo(glassLeft + glassW, y + period / 2)
                    lineTo(glassLeft, y + tilt + period / 2)
                    close()
                }
                drawPath(stripe, stripeColor)
                y += period
            }
        }
        drawPath(glass, color, style = Stroke(stroke))
    }
}

/**
 * LOAD-1: tapa la pantalla (o el diálogo) mientras se guarda: no deja tocar nada y dice qué pasa.
 * Ponerlo encima del contenido, dentro de un `Box`.
 */
@Composable
fun BarberLoadingOverlay(visible: Boolean, message: String = stringResource(R.string.ds_saving)) {
    if (!visible) return
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f))
            // Se come los toques: mientras guarda no se puede tocar lo de atrás.
            .clickable(remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center
    ) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, tonalElevation = 6.dp) {
            Column(
                Modifier.padding(horizontal = 36.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                BarberLoader(height = 64.dp)
                Spacer(Modifier.height(16.dp))
                Text(message, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/**
 * NET-2: el loader encima de TODO (es otra ventana), para acciones de la pantalla sin formulario abierto
 * (cancelar una cita, activar una licencia). No se cierra con atrás ni tocando fuera.
 */
@Composable
fun BarberLoadingDialog(visible: Boolean, message: String = stringResource(R.string.ds_saving)) {
    if (!visible) return
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, tonalElevation = 6.dp) {
            Column(Modifier.padding(horizontal = 36.dp, vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                BarberLoader(height = 64.dp)
                Spacer(Modifier.height(16.dp))
                Text(message, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

private const val POLE_RATIO = 152f / 320f
