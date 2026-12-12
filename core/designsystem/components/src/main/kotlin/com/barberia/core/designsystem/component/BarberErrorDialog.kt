package com.barberia.core.designsystem.component

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.barberia.core.designsystem.components.R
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

/**
 * NET-2: el fallo de una pantalla (`state.failure`) en un modal. «Entendido» lo cierra aquí mismo; si la pantalla
 * tiene cómo limpiarlo, pásalo en [onDismiss]. Cuando la siguiente acción limpia el fallo y vuelve a fallar,
 * el modal sale otra vez (aunque sea el mismo error).
 */
@Composable
fun <T : Any> BarberFailureDialog(failure: T?, onDismiss: () -> Unit = {}, message: @Composable (T) -> String) {
    var open by remember(failure) { mutableStateOf(failure != null) }
    if (failure == null || !open) return
    BarberErrorDialog(message(failure), {
        open = false
        onDismiss()
    })
}
