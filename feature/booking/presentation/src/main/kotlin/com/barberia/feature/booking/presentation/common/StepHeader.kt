package com.barberia.feature.booking.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// AR3: lo usan la reserva del cliente y «Agendar cliente» (módulo agenda).
/** Número del paso en un círculo (palomita cuando ya se eligió) y la pregunta. */
@Composable
fun StepHeader(number: Int, title: String, done: Boolean) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(28.dp).clip(CircleShape).background(if (done) cs.primary else cs.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (done) {
                Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = cs.onPrimary)
            } else {
                Text("$number", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
            }
        }
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 10.dp)
        )
    }
}
