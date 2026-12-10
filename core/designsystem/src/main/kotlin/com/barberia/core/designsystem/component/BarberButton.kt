package com.barberia.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.barberia.core.designsystem.tap.Button
import com.barberia.core.designsystem.tap.OutlinedButton

@Composable
fun BarberButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, isLoading: Boolean = false) {
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        shape = RoundedCornerShape(14.dp),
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
        modifier = modifier.fillMaxWidth().height(54.dp).semantics { if (isLoading) contentDescription = text }
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
        } else {
            Text(text, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/**
 * Acción destructiva (cancelar, eliminar): ancho completo y alto cómodo, borde y texto rojos. Antes era un
 * texto rojo chico difícil de tocar.
 */
@Composable
fun BarberDangerButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val red = MaterialTheme.colorScheme.error
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, if (enabled) red else red.copy(alpha = 0.38f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = red),
        modifier = modifier.fillMaxWidth().height(50.dp)
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}
