package com.barberia.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barberia.core.designsystem.theme.BarberRadius
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.core.designsystem.theme.BarberTokens

/**
 * DS-1 «Estado»: de qué color va una pastilla de estado. [OK] (abierto, confirmó, atendida) lleva punto; [ACCENT]
 * (por aprobar, en camino); [NEUTRAL] (comida, cerrado); [DANGER] (no vino, cancelada).
 */
enum class StatusTone { OK, ACCENT, NEUTRAL, DANGER }

private fun StatusTone.colors(t: BarberTokens): Pair<Color, Color> = when (this) {
    StatusTone.OK -> t.exitoSuave to t.sobreExitoSuave
    StatusTone.ACCENT -> t.acentoSuave to t.sobreAcentoSuave
    StatusTone.NEUTRAL -> t.superficie2 to t.texto2
    StatusTone.DANGER -> t.peligroSuave to t.peligro
}

/** DS-1 «Estado»: pastilla de estado (citas, barbería, avisos). */
@Composable
fun BarberStatus(text: String, tone: StatusTone, modifier: Modifier = Modifier, dot: Boolean = tone == StatusTone.OK) {
    val t = BarberTheme.tokens
    val (bg, fg) = tone.colors(t)
    Row(
        modifier.clip(CircleShape).background(bg).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (dot) Box(Modifier.size(8.dp).background(t.exito, CircleShape))
        Text(text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Iniciales de nombre y apellido para el avatar («Andrés Peña» → «AP»; un solo nombre, sus dos primeras letras). */
fun initials(name: String): String {
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val raw = when {
        words.isEmpty() -> "?"
        words.size == 1 -> words[0].take(2)
        else -> "${words[0].first()}${words[1].first()}"
    }
    return raw.uppercase()
}

/** DS-1 «Avatar»: círculo con las iniciales en el acento suave (barberos, clientes). */
@Composable
fun BarberAvatar(name: String, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    val t = BarberTheme.tokens
    Box(modifier.size(size).clip(CircleShape).background(t.acentoSuave), contentAlignment = Alignment.Center) {
        Text(
            initials(name),
            color = t.sobreAcentoSuave,
            fontSize = (size.value * 0.33f).sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

/**
 * DS-1 «FilaCita»: hora, cliente, servicio con barbero y su estado (Hoy, Agenda, barbero).
 * [selected] solo en listas donde se elige una (la de la tableta, DS-3): borde de 2 dp en el acento; [highlight] la
 * marca con 1 dp (la cita recién abierta desde un aviso).
 */
@Composable
fun BarberAppointmentRow(
    time: String,
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    status: String? = null,
    tone: StatusTone = StatusTone.NEUTRAL,
    selected: Boolean? = null,
    highlight: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val t = BarberTheme.tokens
    val shape = RoundedCornerShape(BarberRadius.Row)
    val border = when {
        selected == true -> BorderStroke(2.dp, t.acento)
        highlight -> BorderStroke(1.dp, t.acento)
        else -> BorderStroke(1.dp, t.linea)
    }
    Row(
        modifier.fillMaxWidth().clip(shape).background(t.superficie).border(border, shape)
            .then(
                when {
                    onClick == null -> Modifier
                    selected != null -> Modifier.selectable(selected = selected, onClick = onClick)
                    else -> Modifier.clickable(onClick = onClick)
                }
            )
            .heightIn(min = 56.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(time, Modifier.width(46.dp), color = t.texto, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = t.texto, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, color = t.texto2, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (status != null) BarberStatus(status, tone)
    }
}

/** DS-1 «TarjetaMetrica»: un número grande con su nombre y una línea de detalle (Resumen de Hoy, Ventas). */
@Composable
fun BarberMetricCard(label: String, value: String, modifier: Modifier = Modifier, sub: String? = null, compact: Boolean = false) {
    val t = BarberTheme.tokens
    val shape = RoundedCornerShape(BarberRadius.Row)
    Column(
        modifier.clip(shape).background(t.superficie).border(1.dp, t.linea, shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // SMALL-1: la etiqueta y el número se encogen si no caben («Canjeados» ya no se parte en «Canjead / os»).
        BarberFitText(label, color = t.texto2, fontSize = 12.sp)
        // compact: tres por renglón (Agenda); el número baja a titleLarge y no se parte en dos líneas.
        BarberFitText(
            value,
            color = t.texto,
            style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            minSize = 12.sp
        )
        if (sub != null) Text(sub, color = t.texto2, fontSize = 12.sp)
    }
}

/** DS-1 «Progreso»: barra de avance con lo logrado a la izquierda y la meta a la derecha (cobrado de lo esperado). */
@Composable
fun BarberProgress(fraction: Float, modifier: Modifier = Modifier, start: String? = null, end: String? = null) {
    val t = BarberTheme.tokens
    val f = fraction.coerceIn(0f, 1f)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(t.superficie2)
                .semantics { progressBarRangeInfo = ProgressBarRangeInfo(f, 0f..1f) }
        ) {
            Box(Modifier.fillMaxWidth(f).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(t.acento).clearAndSetSemantics {})
        }
        if (start != null || end != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(start.orEmpty(), color = t.texto2, fontSize = 12.sp)
                Text(end.orEmpty(), color = t.texto2, fontSize = 12.sp)
            }
        }
    }
}
