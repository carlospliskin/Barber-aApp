package com.barberia.core.designsystem.component

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.barberia.core.designsystem.R
import com.barberia.core.designsystem.tap.TextButton

/**
 * NET-1 / LOAD-1: el error en un modal, encima de todo (también de un formulario abierto). Un aviso abajo de la
 * pantalla quedaba tapado por el diálogo y la persona no sabía si se guardó.
 */
@Composable
fun BarberErrorDialog(message: String, onDismiss: () -> Unit, title: String = stringResource(R.string.ds_error_title)) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ds_error_ok)) } }
    )
}
