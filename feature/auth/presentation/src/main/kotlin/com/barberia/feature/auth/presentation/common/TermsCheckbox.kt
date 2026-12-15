package com.barberia.feature.auth.presentation.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.barberia.core.designsystem.component.noticeFocus
import com.barberia.core.designsystem.tap.TextButton
import com.barberia.feature.auth.presentation.R

/** TERMS-1: el dueño acepta términos y aviso de privacidad (páginas públicas de Ordo) antes de crear su barbería. */
@Composable
internal fun TermsCheckbox(accepted: Boolean, onChange: (Boolean) -> Unit, error: String?, enabled: Boolean) {
    val uri = LocalUriHandler.current
    // AV-1: si falta marcarla, se trae a la vista como los campos con error.
    Column(Modifier.fillMaxWidth().noticeFocus(error)) {
        Row(
            Modifier.fillMaxWidth()
                .toggleable(value = accepted, enabled = enabled, role = Role.Checkbox, onValueChange = onChange)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Checkbox(checked = accepted, onCheckedChange = null, enabled = enabled)
            Text(stringResource(R.string.auth_terms_accept), style = MaterialTheme.typography.bodyMedium)
        }
        // Ámbar como los demás campos: el rojo es solo para borrar o lo que no se deshace.
        if (error != null) {
            Text(
                error,
                color = MaterialTheme.colorScheme.tertiary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 16.dp)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { uri.openUri(TERMS_URL) }) { Text(stringResource(R.string.auth_terms_read)) }
            TextButton(onClick = { uri.openUri(PRIVACY_URL) }) { Text(stringResource(R.string.auth_privacy_read)) }
        }
    }
}

private const val LEGAL_BASE = "https://carlospliskin.github.io/medikapp-descargas/legal"
private const val TERMS_URL = "$LEGAL_BASE/terminos.html"
private const val PRIVACY_URL = "$LEGAL_BASE/privacidad.html"
