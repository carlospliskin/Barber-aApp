package com.barberia.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barberia.core.designsystem.tap.Button
import com.barberia.core.designsystem.tap.OutlinedButton

@Composable
fun BarberButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, isLoading: Boolean = false) {
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        shape = CircleShape, // DS-1: píldora, como el lienzo
        // R-3: cargando conserva su color (antes la ruedita oscura sobre gris casi no se veía).
        colors = if (isLoading) {
            ButtonDefaults.buttonColors(
                disabledContainerColor = MaterialTheme.colorScheme.primary,
                disabledContentColor = MaterialTheme.colorScheme.onPrimary
            )
        } else {
            ButtonDefaults.buttonColors()
        },
        // R-3: cargando solo se ve la ruedita; TalkBack sigue diciendo qué botón es.
        modifier = modifier.fillMaxWidth().height(48.dp).semantics { if (isLoading) contentDescription = text }
    ) {
        if (isLoading) {
            // LOAD-1: el poste de la marca en vez de la ruedita.
            BarberLoader(height = 30.dp, color = MaterialTheme.colorScheme.onPrimary, stripeColor = MaterialTheme.colorScheme.primary)
        } else {
            BarberFitText(text, style = MaterialTheme.typography.titleMedium, minSize = 11.sp)
        }
    }
}

/**
 * Acción destructiva (cancelar, eliminar): ancho completo, píldora rellena del color de peligro (DS-1 «Boton ·
 * Peligro»). Antes era un texto rojo chico difícil de tocar.
 */
@Composable
fun BarberDangerButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError
        ),
        modifier = modifier.fillMaxWidth().height(48.dp)
    ) {
        BarberFitText(text, style = MaterialTheme.typography.titleMedium, minSize = 11.sp)
    }
}

/**
 * Acción secundaria de ancho completo (cambiar de modo, cerrar sesión): contorno y alto fijo. SMALL-2: el texto va en un
 * renglón que se encoge (con letra grande antes bajaba a un segundo renglón que el alto fijo cortaba).
 */
@Composable
fun BarberOutlinedButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth().height(50.dp)
    ) {
        BarberFitText(text, style = MaterialTheme.typography.titleMedium, minSize = 11.sp)
    }
}
