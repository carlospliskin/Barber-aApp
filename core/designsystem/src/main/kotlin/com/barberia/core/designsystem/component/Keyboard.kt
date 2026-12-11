package com.barberia.core.designsystem.component

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

/**
 * KB-1: tocar fuera de un campo (en el fondo, un texto, una tarjeta) le quita el foco y oculta el teclado.
 * Solo recibe los toques que nadie más usó: tocar un botón o un campo funciona igual que antes.
 * El foco pasa al contenedor (no a «nadie»): con `clearFocus` Android a veces se lo regresaba al campo.
 */
@Composable
fun Modifier.hideKeyboardOnTapOutside(): Modifier {
    val keyboard = LocalSoftwareKeyboardController.current
    val sink = remember { FocusRequester() }
    return this
        .focusRequester(sink)
        .focusable()
        .pointerInput(keyboard) {
            detectTapGestures(onTap = {
                sink.requestFocus()
                keyboard?.hide()
            })
        }
}
