package com.barberia.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barberia.core.designsystem.tap.TextButton

/**
 * DEL-1: lo que no se deshace (eliminar la cuenta) va al fondo de Ajustes, separado por una línea, con su título y
 * un aviso, y como botón de texto rojo: antes era un botón grande junto a «Cerrar sesión» y se confundían.
 * Google Play pide que siga dentro de la app, así que se mueve, no se quita.
 */
@Composable
fun BarberDangerZone(title: String, body: String, action: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().padding(top = 32.dp)) {
        HorizontalDivider(color = cs.outlineVariant)
        Spacer(Modifier.height(16.dp))
        Text(title.uppercase(), style = MaterialTheme.typography.labelLarge, color = cs.error, letterSpacing = 1.5.sp)
        Text(body, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        TextButton(onClick = onClick, modifier = Modifier.padding(top = 4.dp)) {
            Text(action, color = cs.error, style = MaterialTheme.typography.titleSmall)
        }
    }
}
