package com.barberia.core.designsystem.tap

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button as M3Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.ElevatedButton as M3ElevatedButton
import androidx.compose.material3.FilledTonalButton as M3FilledTonalButton
import androidx.compose.material3.OutlinedButton as M3OutlinedButton
import androidx.compose.material3.TextButton as M3TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape

/** TAP-1: tiempo en el que un segundo toque al mismo botón se toma como doble toque y se ignora. */
const val ONE_TAP_WINDOW_MILLIS = 600L

/**
 * TAP-1: envuelve un `onClick` para que un doble toque rápido haga la acción una sola vez (no navega dos
 * veces, no abre dos diálogos, no manda dos correos). El MVI además ignora un intent igual que sigue corriendo.
 * No usar en botones de +/− o «día siguiente»: ahí tocar seguido es lo normal.
 */
@Composable
fun rememberOneTap(onClick: () -> Unit): () -> Unit {
    val current by rememberUpdatedState(onClick)
    return remember {
        var last: Long? = null
        {
            val now = System.nanoTime() / 1_000_000
            val previous = last
            if (previous == null || now - previous >= ONE_TAP_WINDOW_MILLIS) {
                last = now
                current()
            }
        }
    }
}

// Los botones de Material con el mismo nombre y parámetros, pero de un solo toque. Las pantallas importan
// estos (`com.barberia.core.designsystem.tap.*`) en vez de los de `androidx.compose.material3`.

@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    elevation: ButtonElevation? = ButtonDefaults.buttonElevation(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) = M3Button(rememberOneTap(onClick), modifier, enabled, shape, colors, elevation, border, contentPadding, content = content)

@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.outlinedShape,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    elevation: ButtonElevation? = null,
    border: BorderStroke? = ButtonDefaults.outlinedButtonBorder(enabled),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) = M3OutlinedButton(rememberOneTap(onClick), modifier, enabled, shape, colors, elevation, border, contentPadding, content = content)

@Composable
fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.textShape,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    elevation: ButtonElevation? = null,
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    content: @Composable RowScope.() -> Unit
) = M3TextButton(rememberOneTap(onClick), modifier, enabled, shape, colors, elevation, border, contentPadding, content = content)

@Composable
fun FilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.filledTonalShape,
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    elevation: ButtonElevation? = ButtonDefaults.filledTonalButtonElevation(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) = M3FilledTonalButton(rememberOneTap(onClick), modifier, enabled, shape, colors, elevation, border, contentPadding, content = content)

@Composable
fun ElevatedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.elevatedShape,
    colors: ButtonColors = ButtonDefaults.elevatedButtonColors(),
    elevation: ButtonElevation? = ButtonDefaults.elevatedButtonElevation(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) = M3ElevatedButton(rememberOneTap(onClick), modifier, enabled, shape, colors, elevation, border, contentPadding, content = content)
