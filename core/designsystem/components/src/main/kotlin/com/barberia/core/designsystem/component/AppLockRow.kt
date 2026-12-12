package com.barberia.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.barberia.core.designsystem.components.R

/** BIO-1: estado del bloqueo con huella del perfil y cómo cambiarlo (lo da `app`, que sabe pedir la huella). */
data class AppLockToggle(val enabled: Boolean, val onChange: (Boolean) -> Unit)

/** `null` = sin sesión o el teléfono no tiene huella, cara ni PIN: el renglón no se muestra. */
val LocalAppLock = compositionLocalOf<AppLockToggle?> { null }

/** BIO-1: renglón de Ajustes (dueño, barbero y cliente) para bloquear la app con huella, cara o PIN. */
@Composable
fun AppLockRow(modifier: Modifier = Modifier) {
    val lock = LocalAppLock.current ?: return
    val cs = MaterialTheme.colorScheme
    BarberSettingsGroup(title = null, modifier = modifier) {
        Row(
            Modifier.fillMaxWidth()
                .toggleable(value = lock.enabled, role = Role.Switch, onValueChange = lock.onChange)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(cs.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Lock, null, tint = cs.primary, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                Text(stringResource(R.string.ds_app_lock), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.ds_app_lock_sub), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            }
            Switch(checked = lock.enabled, onCheckedChange = null)
        }
    }
}
