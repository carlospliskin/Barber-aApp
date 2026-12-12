package com.barberia.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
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

/**
 * AV-1: un aviso que aparece se lleva a la vista solo (si quedó abajo de una lista larga, la pantalla se mueve
 * hasta él) y TalkBack lo lee. [focus] = false para textos fijos que no son una alerta.
 */
@Composable
fun Modifier.noticeFocus(key: Any?, focus: Boolean = true): Modifier {
    if (!focus) return this
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(key) { if (key != null) requester.bringIntoView() }
    return bringIntoViewRequester(requester).semantics { liveRegion = LiveRegionMode.Polite }
}

/** Texto de aviso con el color de su [tone]; AV-1: se muestra solo al aparecer. */
@Composable
fun BarberNotice(text: String, modifier: Modifier = Modifier, tone: Tone = Tone.WARNING, focus: Boolean = true) {
    Text(text, modifier = modifier.noticeFocus(text, focus), color = tone.color(), style = MaterialTheme.typography.bodyMedium)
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
    Card(modifier.fillMaxWidth().noticeFocus(tone, tone != Tone.INFO), colors = colors) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}
