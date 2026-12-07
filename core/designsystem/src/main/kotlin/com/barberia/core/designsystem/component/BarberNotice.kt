package com.barberia.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Qué tan serio es un mensaje. El rojo ([DANGER]) es SOLO para borrar, cancelar o lo que no se puede deshacer;
 * los errores de conexión, validación y avisos de plan son [WARNING] (ámbar); lo informativo, [INFO].
 */
enum class Tone { INFO, WARNING, DANGER }

@Composable
@ReadOnlyComposable
fun Tone.color(): Color = when (this) {
    Tone.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
    Tone.WARNING -> MaterialTheme.colorScheme.tertiary
    Tone.DANGER -> MaterialTheme.colorScheme.error
}

/** Texto de aviso con el color de su [tone]. */
@Composable
fun BarberNotice(text: String, modifier: Modifier = Modifier, tone: Tone = Tone.WARNING) {
    Text(text, modifier = modifier, color = tone.color(), style = MaterialTheme.typography.bodyMedium)
}

/** Tarjeta de aviso: [Tone.WARNING] en caja ámbar, el resto como tarjeta normal. */
@Composable
fun BarberNoticeCard(modifier: Modifier = Modifier, tone: Tone = Tone.WARNING, content: @Composable () -> Unit) {
    val colors = when (tone) {
        Tone.WARNING -> CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
        )

        Tone.DANGER -> CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        )

        Tone.INFO -> CardDefaults.cardColors()
    }
    Card(modifier.fillMaxWidth(), colors = colors) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}
