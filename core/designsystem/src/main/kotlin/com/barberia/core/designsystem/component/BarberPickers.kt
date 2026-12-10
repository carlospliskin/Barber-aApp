package com.barberia.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.barberia.core.designsystem.R
import com.barberia.core.designsystem.tap.TextButton
import java.time.LocalDate
import java.util.Locale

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

/** Hora con reloj en vez de teclado. Devuelve "HH:mm" redondeado a 5 minutos (la regla del catálogo). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarberTimeField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false
) {
    var open by remember { mutableStateOf(false) }
    PickerField(label, value, isError, modifier) { open = true }
    if (!open) return
    val (h, m) = value.hourMinute()
    val state = rememberTimePickerState(initialHour = h, initialMinute = m, is24Hour = true)
    InSpanish {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(R.string.ds_pick_time)) },
            text = { TimePicker(state) },
            confirmButton = {
                TextButton(onClick = {
                    val minute = (state.minute / 5) * 5
                    onValueChange("%02d:%02d".format(state.hour, minute))
                    open = false
                }) { Text(stringResource(R.string.ds_ok)) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.ds_cancel)) } }
        )
    }
}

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
