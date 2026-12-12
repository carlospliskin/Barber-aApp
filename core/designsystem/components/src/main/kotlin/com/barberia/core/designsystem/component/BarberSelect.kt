package com.barberia.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Opción grande para elegir una cosa de una lista (servicio, plan…): nombre, detalle y un dato a la derecha
 * (el precio). Seleccionada lleva borde y palomita del color de la barbería.
 */
@Composable
fun BarberOptionCard(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: String? = null
) {
    val primary = MaterialTheme.colorScheme.primary
    OutlinedCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().semantics { this.selected = selected },
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) primary else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            CheckDot(selected)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            trailing?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) primary else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun CheckDot(selected: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    Box(
        Modifier.size(22.dp).clip(CircleShape)
            .then(if (selected) Modifier.background(primary) else Modifier.border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)),
        contentAlignment = Alignment.Center
    ) {
        if (selected) Icon(Icons.Filled.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimary)
    }
}

/** Día como en un calendario: día de la semana chico, número grande y mes. */
@Composable
fun BarberDayTile(
    weekday: String,
    day: String,
    month: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val cs = MaterialTheme.colorScheme
    val content = if (selected) cs.onPrimary else cs.onSurface
    Column(
        modifier.width(64.dp).alpha(if (enabled) 1f else 0.38f).clip(RoundedCornerShape(16.dp))
            .then(if (selected) Modifier.background(cs.primary) else Modifier.border(1.dp, cs.outlineVariant, RoundedCornerShape(16.dp)))
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(weekday, style = MaterialTheme.typography.labelMedium, color = if (selected) content else cs.onSurfaceVariant)
        Text(day, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = content)
        Text(month, style = MaterialTheme.typography.labelSmall, color = if (selected) content else cs.onSurfaceVariant)
    }
}

/** Persona (barbero) con la inicial en un círculo y el nombre abajo. */
@Composable
fun BarberAvatarOption(name: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier.width(76.dp).clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            Modifier.size(56.dp).clip(CircleShape)
                .background(if (selected) cs.primary else cs.surfaceVariant)
                .then(if (selected) Modifier else Modifier.border(1.dp, cs.outlineVariant, CircleShape)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                name.trim().take(1).uppercase(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (selected) cs.onPrimary else cs.onSurface
            )
        }
        Text(
            name,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            textAlign = TextAlign.Center,
            color = if (selected) cs.primary else cs.onSurface
        )
    }
}

/** Fecha en bloque (DÍA / número / MES) para tarjetas de cita. */
@Composable
fun BarberDateBadge(weekday: String, day: String, month: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier.width(64.dp).clip(RoundedCornerShape(14.dp)).background(cs.primary).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(weekday.uppercase(), style = MaterialTheme.typography.labelMedium, color = cs.onPrimary)
        Text(day, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = cs.onPrimary)
        Text(month.uppercase(), style = MaterialTheme.typography.labelMedium, color = cs.onPrimary)
    }
}

/** Pastilla chica de estado ("En 3 h"). */
@Composable
fun BarberPill(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        // DS-1: acento suave con su texto (el acento sobre el acento con transparencia no se leía en todos los temas).
        modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onPrimaryContainer
    )
}
