package com.barberia.core.designsystem.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Fondo crema fijo (paleta de los íconos): el cabello es negro y sobre el tema oscuro no se vería.
 * Es el mismo en claro y oscuro para que el dibujo se lea igual.
 */
private val HaircutBackground = Color(0xFFF6E3CF)
private val HaircutInitial = Color(0xFF141414)

/**
 * Celda de un corte para grids de 4 columnas (R-17): ícono en tarjeta crema y nombre abajo.
 * DS-1 «MosaicoEstilo»: elegida, la celda va en el acento suave con borde del acento y palomita; si no, en la
 * superficie con línea. Sin ícono (estilo escrito a mano) muestra la inicial.
 */
@Composable
fun BarberHaircutTile(name: String, iconRes: Int?, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .clip(shape)
            .background(if (selected) cs.primaryContainer else cs.surface)
            .border(1.dp, if (selected) cs.primary else cs.outlineVariant, shape)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .background(HaircutBackground),
            contentAlignment = Alignment.Center
        ) {
            if (iconRes != null) {
                Image(painterResource(iconRes), contentDescription = null, Modifier.fillMaxWidth().padding(4.dp))
            } else {
                Text(name.take(1).uppercase(), style = MaterialTheme.typography.headlineMedium, color = HaircutInitial)
            }
            if (selected) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp).clip(CircleShape).background(cs.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, Modifier.size(16.dp), tint = cs.onPrimary)
                }
            }
        }
        Text(
            name,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) cs.onSurface else cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Grid fijo de [columns] columnas sin lista perezosa: sirve dentro de hojas con scroll y para pocas celdas
 * (máx. ~20). La última fila se rellena con espacios para que todas las celdas midan igual.
 */
@Composable
fun <T> BarberTileGrid(
    items: List<T>,
    modifier: Modifier = Modifier,
    columns: Int = 4,
    cell: @Composable (item: T, modifier: Modifier) -> Unit
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { cell(it, Modifier.weight(1f)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** R-17-c: el dibujo del corte, chico, para tarjetas (próxima cita, agenda). Mismo fondo crema que la celda. */
@Composable
fun BarberHaircutBadge(iconRes: Int, contentDescription: String?, modifier: Modifier = Modifier, size: Dp = 56.dp) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(12.dp)).background(HaircutBackground),
        contentAlignment = Alignment.Center
    ) {
        Image(painterResource(iconRes), contentDescription, Modifier.fillMaxWidth().padding(2.dp))
    }
}
