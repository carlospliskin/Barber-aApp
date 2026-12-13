package com.barberia.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.barberia.core.designsystem.components.R
import com.barberia.core.designsystem.tap.TextButton
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

private const val DAY_MS = 86_400_000L

/** UX-5: la app solo habla español; el reloj y el calendario también, aunque el teléfono esté en otro idioma. */
private val SPANISH: Locale = Locale.forLanguageTag("es-MX")

@Composable
private fun InSpanish(content: @Composable () -> Unit) {
    val base = LocalConfiguration.current
    if (base.locales[0].language == SPANISH.language) return content()
    val context = LocalContext.current
    val config = remember(base) { Configuration(base).apply { setLocale(SPANISH) } }
    val localized = remember(context, config) { context.createConfigurationContext(config) }
    CompositionLocalProvider(LocalConfiguration provides config, LocalContext provides localized, content = content)
}

/** Campo que se toca: no abre el teclado. Muestra [label] arriba y [value] grande; el borde ámbar marca [isError]. */
@Composable
private fun PickerField(label: String, value: String, isError: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val outline = if (isError) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline
    OutlinedCard(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, outline)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** "HH:mm" → (hora, minuto); lo que no se entiende abre en 09:00. */
private fun String.hourMinute(): Pair<Int, Int> =
    split(':').mapNotNull { it.trim().toIntOrNull() }.takeIf { it.size == 2 && it[0] in 0..23 && it[1] in 0..59 }
        ?.let { it[0] to it[1] } ?: (9 to 0)

/** HORA-12: "HH:mm" → «9:30 a.m.» para mostrar; lo que no se entiende se muestra tal cual. */
private fun String.as12h(): String = split(':').mapNotNull { it.trim().toIntOrNull() }.takeIf { it.size == 2 }
    ?.let { com.barberia.core.common.clock12(it[0] * 60 + it[1]) } ?: this

/**
 * HORA-2: tocar el campo abre RUEDAS ahí mismo (HORA-12: hora 1–12, minutos de 5 en 5 y a.m./p.m.), sin ventana
 * encima. Girar o tocar guarda al momento; tocar el campo otra vez las cierra. Se ve a 12 h y devuelve "HH:mm" (24 h).
 * (HORA-1 eran fichas en un diálogo; a Carlos le gustaron más las ruedas.)
 */
@Composable
fun BarberTimeField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    /** MOD-1: horas de un toque bajo las ruedas ("HH:mm"), como en el lienzo. */
    shortcuts: List<String> = emptyList()
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val (h, m) = value.hourMinute()
    val emit by rememberUpdatedState(onValueChange)
    Column(modifier) {
        PickerField(label, value.as12h(), isError, Modifier.fillMaxWidth()) { open = !open }
        if (open) {
            // HORA-12: rueda 0 = «12»; la tarde suma 12 al guardar.
            val pm = h >= 12
            val h12Index = h % 12
            val emitHm = { hour24: Int, minute: Int -> emit("%02d:%02d".format(hour24, minute)) }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Wheel(HOURS, h12Index, { emitHm(it + if (pm) 12 else 0, m - m % MINUTE_STEP) }, Modifier.weight(1f).testTag("wheel-hour"))
                Wheel(MINUTES, m / MINUTE_STEP, { emitHm(h, it * MINUTE_STEP) }, Modifier.weight(1f).testTag("wheel-minute"))
                Wheel(AM_PM, if (pm) 1 else 0, { emitHm(h12Index + if (it == 1) 12 else 0, m) }, Modifier.weight(1f).testTag("wheel-ampm"))
            }
            if (shortcuts.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    shortcuts.forEach { t ->
                        BarberChip(t.as12h(), t == value, { emit(t) }, Modifier.weight(1f)) // HORA-12: «9:00 a.m.»
                    }
                }
            }
        }
    }
}

/** Una rueda: 5 renglones a la vista, el del centro es el elegido; se detiene justo en un número. */
@Composable
private fun Wheel(items: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier) {
    val state = rememberLazyListState(selected)
    val scope = rememberCoroutineScope()
    val select by rememberUpdatedState(onSelect)
    val itemPx = with(LocalDensity.current) { WHEEL_ROW.toPx() }
    // MOD-1: si la hora cambia desde fuera (un atajo), la rueda se mueve a ella.
    LaunchedEffect(selected) {
        if (!state.isScrollInProgress && state.firstVisibleItemIndex != selected) state.scrollToItem(selected)
    }
    LaunchedEffect(state) {
        snapshotFlow {
            if (state.isScrollInProgress) {
                null
            } else {
                val i = state.firstVisibleItemIndex + if (state.firstVisibleItemScrollOffset > itemPx / 2) 1 else 0
                i.coerceIn(0, items.lastIndex)
            }
        }.filterNotNull().distinctUntilChanged().drop(1).collect { select(it) }
    }
    Box(modifier.height(WHEEL_ROW * WHEEL_ROWS), contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxWidth().height(WHEEL_ROW)
                // DS-1 «Ruedas»: franja del acento suave con borde del acento.
                .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(10.dp))
                .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
        )
        LazyColumn(
            state = state,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = WHEEL_ROW * (WHEEL_ROWS / 2)),
            flingBehavior = rememberSnapFlingBehavior(state),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            items(items.size) { i ->
                val isSelected = i == selected
                Box(
                    Modifier.fillMaxWidth().height(WHEEL_ROW).clickable {
                        select(i)
                        scope.launch { state.animateScrollToItem(i) }
                    },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        items[i],
                        style = if (isSelected) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
    }
}

private const val MINUTE_STEP = 5
private const val WHEEL_ROWS = 5
private val WHEEL_ROW = 40.dp
private val HOURS = (0..11).map { if (it == 0) "12" else it.toString() }
private val AM_PM = listOf("a.m.", "p.m.")
private val MINUTES = (0 until 60 step MINUTE_STEP).map { ":%02d".format(it) }

/**
 * Fecha con calendario en vez de teclado. [value] y lo que devuelve van como "dd/MM/aaaa" mediante
 * [parse]/[format] (los da la pantalla, que ya los usa). No deja elegir antes de [minDate].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarberDateField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    parse: (String) -> LocalDate?,
    format: (LocalDate) -> String,
    modifier: Modifier = Modifier,
    minDate: LocalDate? = null,
    isError: Boolean = false
) {
    var open by remember { mutableStateOf(false) }
    PickerField(label, value, isError, modifier) { open = true }
    if (!open) return
    InSpanish {
        val initial = parse(value) ?: minDate ?: LocalDate.now()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = initial.toEpochDay() * DAY_MS,
            selectableDates = object : androidx.compose.material3.SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = minDate == null || utcTimeMillis / DAY_MS >= minDate.toEpochDay()
            }
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onValueChange(format(LocalDate.ofEpochDay(it / DAY_MS))) }
                    open = false
                }) { Text(stringResource(R.string.ds_ok)) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.ds_cancel)) } }
        ) { DatePicker(state, title = { Text(stringResource(R.string.ds_pick_date), Modifier.padding(start = 24.dp, top = 16.dp)) }) }
    }
}
