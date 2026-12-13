package com.barberia.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barberia.core.designsystem.tap.Button
import com.barberia.core.designsystem.theme.BarberRadius
import com.barberia.core.designsystem.theme.BarberTheme
import kotlin.math.roundToInt

/**
 * DS-2 «Segmento»: elegir una opción de pocas (Corte / Barba / Otro, Cliente / Dueño). La elegida va en el acento
 * suave; las demás en texto 2 sobre la superficie 2.
 */
@Composable
fun <T> BarberSegmented(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val t = BarberTheme.tokens
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(BarberRadius.Row)).background(t.superficie2).padding(4.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { option ->
            val on = option == selected
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (on) t.acentoSuave else t.superficie2)
                    // El fondo suave casi no se distingue en los temas oscuros: el borde dice cuál está elegida.
                    .then(if (on) Modifier.border(1.dp, t.acento, RoundedCornerShape(10.dp)) else Modifier)
                    .selectable(selected = on, enabled = enabled, role = Role.Tab) { if (!on) onSelect(option) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label(option),
                    color = if (on) t.sobreAcentoSuave else t.texto2,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * DS-2 «Aviso»: algo que pide atención en el inicio («2 citas sin marcar · Revisar», «Cera: quedan 2 · Surtir»), con
 * ícono, detalle y un botón. [Tone.WARNING] va en ámbar; lo demás, en el acento suave (DS-1: rojo solo para borrar).
 */
@Composable
fun BarberAlert(
    title: String,
    detail: String?,
    action: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tone: Tone = Tone.INFO
) {
    val t = BarberTheme.tokens
    val cs = MaterialTheme.colorScheme
    val (bg, fg) = if (tone == Tone.WARNING) cs.tertiaryContainer to cs.onTertiaryContainer else t.acentoSuave to t.texto
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(BarberRadius.Row)).background(bg).noticeFocus(title, tone == Tone.WARNING)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (icon != null) {
            Box(Modifier.size(32.dp).background(t.superficie, CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = t.acento, modifier = Modifier.size(16.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (detail != null) Text(detail, color = if (tone == Tone.WARNING) fg else t.texto2, fontSize = 12.sp)
        }
        Button(
            onClick = onAction,
            colors = ButtonDefaults.buttonColors(containerColor = t.acento, contentColor = t.sobreAcento),
            shape = CircleShape,
            modifier = Modifier.heightIn(min = 44.dp)
        ) { Text(action, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
    }
}

/** Minutos redondeados al [step] más cercano, dentro del día (0–1440). */
fun snapMinutes(value: Float, step: Int): Int = ((value / step).roundToInt() * step).coerceIn(0, MINUTES_IN_DAY)

private const val MINUTES_IN_DAY = 1440

// HORA-12: a 12 horas; 1440 (cierra a medianoche) sale «12:00 a.m.».
private fun hhmm(m: Int) = com.barberia.core.common.clock12(m)

/**
 * DS-2 «BarraTurno»: el turno de un barbero como una barra con dos extremos que se arrastran (cada [step] minutos).
 * [breakStart]–[breakEnd] se dibuja rayado (comida). Las horas de abajo se tocan para abrir las ruedas
 * ([onStartClick] / [onEndClick]); [showTimes] las oculta si el formulario ya tiene campos de hora.
 */
@Composable
fun BarberShiftBar(
    startMinute: Int,
    endMinute: Int,
    onChange: (Int, Int) -> Unit,
    startLabel: String,
    endLabel: String,
    modifier: Modifier = Modifier,
    dayStart: Int = 6 * 60,
    dayEnd: Int = MINUTES_IN_DAY,
    step: Int = 15,
    breakStart: Int? = null,
    breakEnd: Int? = null,
    onStartClick: (() -> Unit)? = null,
    onEndClick: (() -> Unit)? = null,
    showTimes: Boolean = true
) {
    val t = BarberTheme.tokens
    val span = (dayEnd - dayStart).toFloat()
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.Center) {
            // La versión con RangeSliderState no deja fijar el rango desde fuera en esta material3; esta sí.
            @Suppress("DEPRECATION")
            RangeSlider(
                value = startMinute.toFloat()..endMinute.toFloat(),
                onValueChange = { r: ClosedFloatingPointRange<Float> ->
                    val s = snapMinutes(r.start, step).coerceIn(dayStart, dayEnd)
                    val e = snapMinutes(r.endInclusive, step).coerceIn(dayStart, dayEnd)
                    if (s < e && (s != startMinute || e != endMinute)) onChange(s, e)
                },
                valueRange = dayStart.toFloat()..dayEnd.toFloat(),
                steps = ((dayEnd - dayStart) / step - 1).coerceAtLeast(0),
                colors = SliderDefaults.colors(
                    thumbColor = t.acento,
                    activeTrackColor = t.acento,
                    inactiveTrackColor = t.superficie2,
                    activeTickColor = t.acento,
                    inactiveTickColor = t.superficie2
                ),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "$startLabel – $endLabel" }
            )
            // La comida, rayada encima de la barra (solo se ve; no se toca).
            if (breakStart != null && breakEnd != null && breakEnd > breakStart) {
                Canvas(Modifier.fillMaxWidth().height(16.dp).padding(horizontal = 16.dp)) {
                    val x0 = size.width * (breakStart - dayStart) / span
                    val x1 = size.width * (breakEnd - dayStart) / span
                    // Rayas diagonales del color de la tarjeta sobre la barra: «aquí no se atiende».
                    clipRect(left = x0, right = x1) {
                        var x = x0 - size.height
                        while (x < x1) {
                            drawLine(t.superficie, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = 2.dp.toPx())
                            x += 5.dp.toPx()
                        }
                    }
                }
            }
        }
        // showTimes = false cuando el formulario ya muestra las horas en sus campos (no repetirlas).
        if (showTimes) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TimeTag("$startLabel ${hhmm(startMinute)}", onStartClick)
                TimeTag("$endLabel ${hhmm(endMinute)}", onEndClick)
            }
        }
    }
}

@Composable
private fun TimeTag(text: String, onClick: (() -> Unit)?) {
    val t = BarberTheme.tokens
    val base = Modifier.clip(RoundedCornerShape(8.dp))
    Box(
        (if (onClick != null) base.selectable(selected = false, role = Role.Button, onClick = onClick).heightIn(min = 48.dp) else base)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (onClick != null) t.acento else t.texto2, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
