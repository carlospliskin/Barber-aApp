package com.barberia.core.designsystem.component

import androidx.compose.animation.core.animate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.barberia.core.designsystem.tap.Button
import com.barberia.core.designsystem.tap.TextButton
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Diálogo con formulario que **no queda bajo el teclado**: ocupa la ventana (sin ajustar a las barras), se
 * recorre con `imePadding` y su contenido se desplaza. Los botones siempre quedan a la vista.
 * [confirmTone] = [Tone.DANGER] pinta el botón de confirmar en rojo (solo para borrar o lo que no se deshace).
 */
@Composable
fun BarberFormDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmText: String?,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    dismissText: String? = null,
    confirmEnabled: Boolean = true,
    confirmTone: Tone = Tone.INFO,
    /** UI-2: una línea que explica el diálogo, bajo el título. */
    subtitle: String? = null,
    /** UI-3: ícono en un medallón junto al título (dorado; rojo si [confirmTone] es [Tone.DANGER]). */
    icon: ImageVector? = null,
    /** CONF-3: algo encima de todo el diálogo (p. ej. el confeti); el diálogo es otra ventana y lo de atrás queda tapado. */
    overlay: (@Composable () -> Unit)? = null,
    /** LOAD-1: guardando: el loader de la marca tapa el diálogo y no deja confirmar otra vez. */
    saving: Boolean = false,
    content: @Composable () -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize()) {
            DialogBody(
                modifier, onDismiss, confirmTone, title, subtitle, icon, content,
                confirmText, confirmEnabled && !saving, onConfirm, dismissText
            )
            overlay?.invoke()
            BarberLoadingOverlay(saving)
        }
    }
}

@Composable
private fun DialogBody(
    modifier: Modifier,
    onDismiss: () -> Unit,
    confirmTone: Tone,
    title: String,
    subtitle: String?,
    icon: ImageVector?,
    content: @Composable () -> Unit,
    confirmText: String?,
    confirmEnabled: Boolean,
    onConfirm: () -> Unit,
    dismissText: String?
) {
    // SWP-1: se cierra deslizándolo hacia abajo (como las hojas). El contenido se desplaza primero; ya arriba del
    // todo, lo que sobra del gesto baja el diálogo. Pasando ~120 dp (o con un jalón rápido) se cierra; si no, regresa.
    val scope = rememberCoroutineScope()
    var dragY by remember { mutableFloatStateOf(0f) }
    val dismissAt = with(LocalDensity.current) { 120.dp.toPx() }
    fun settle(velocity: Float) {
        if (dragY > dismissAt || (dragY > 0f && velocity > 1800f)) {
            onDismiss()
        } else if (dragY > 0f) {
            scope.launch { animate(dragY, 0f) { v, _ -> dragY = v } }
        }
    }
    val swipe = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y >= 0f || dragY <= 0f) return Offset.Zero
                val used = maxOf(available.y, -dragY)
                dragY += used
                return Offset(0f, used)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y <= 0f || source != NestedScrollSource.UserInput) return Offset.Zero
                dragY += available.y
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (dragY <= 0f) return Velocity.Zero
                settle(available.y)
                return available
            }
        }
    }
    run {
        Box(
            Modifier
                .fillMaxSize()
                .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
                .systemBarsPadding()
                .imePadding()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = modifier
                    .offset { IntOffset(0, dragY.roundToInt()) }
                    .nestedScroll(swipe)
                    .draggable(
                        rememberDraggableState { d -> dragY = (dragY + d).coerceAtLeast(0f) },
                        Orientation.Vertical,
                        onDragStopped = { v -> settle(v) }
                    )
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    // Tocar dentro no cierra.
                    .clickable(remember { MutableInteractionSource() }, indication = null) {},
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                tonalElevation = 6.dp,
                shadowElevation = 12.dp
            ) {
                // UI-2: diálogo de la marca. Una línea del color de la barbería arriba, título grande con
                // subtítulo opcional y botones a lo ancho (el principal relleno; rojo si borra).
                Column {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(
                                if (confirmTone ==
                                    Tone.DANGER
                                ) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                    )
                    // KB-1: tocar dentro fuera de un campo oculta el teclado.
                    Column(Modifier.hideKeyboardOnTapOutside().padding(top = 20.dp, start = 22.dp, end = 22.dp, bottom = 18.dp)) {
                        // SWP-1: la manija avisa que se puede bajar.
                        Box(
                            Modifier.align(Alignment.CenterHorizontally).padding(bottom = 12.dp).size(width = 36.dp, height = 4.dp)
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(2.dp))
                        )
                        DialogHeader(title, subtitle, icon, confirmTone == Tone.DANGER)
                        Spacer(Modifier.height(16.dp))
                        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) { content() }
                        if (confirmText != null || dismissText != null) Spacer(Modifier.height(20.dp))
                        confirmText?.let {
                            val danger = confirmTone == Tone.DANGER
                            Button(
                                onClick = onConfirm,
                                enabled = confirmEnabled,
                                shape = RoundedCornerShape(14.dp),
                                colors = if (danger) {
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    )
                                } else {
                                    ButtonDefaults.buttonColors()
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp)
                            ) { Text(it, fontWeight = FontWeight.SemiBold) }
                        }
                        dismissText?.let {
                            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(46.dp)) {
                                Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogHeader(title: String, subtitle: String?, icon: ImageVector?, danger: Boolean) {
    val accent = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        icon?.let {
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) { Icon(it, null, tint = accent, modifier = Modifier.size(24.dp)) }
            }
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            subtitle?.let {
                Text(
                    it,
                    Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * UI-3: sobre qué actúa el diálogo (la cita, la barbería…): un bloque dorado con fecha u hora y dos líneas.
 * Ej.: `BarberDialogContext("VIE", "12", "11:30 · Corte clásico", "con Bruno · $180")`.
 */
@Composable
fun BarberDialogContext(badgeTop: String, badgeMain: String, title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Surface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)) {
                Column(Modifier.width(60.dp).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(badgeTop.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(
                        badgeMain,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                subtitle?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** Una línea de [BarberReceipt]: concepto y monto ya con formato. */
data class ReceiptLine(val label: String, val amount: String, val struck: Boolean = false)

/** UI-3: desglose de un cobro (servicio + productos) con el total grande en dorado. */
@Composable
fun BarberReceipt(lines: List<ReceiptLine>, totalLabel: String, total: String, modifier: Modifier = Modifier) {
    Surface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            lines.forEachIndexed { i, l ->
                Row {
                    Text(
                        l.label,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (i == 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        l.amount,
                        style = MaterialTheme.typography.bodyMedium,
                        textDecoration = if (l.struck) TextDecoration.LineThrough else null
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    totalLabel,
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    total,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
