package com.barberia.feature.booking.presentation.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.barberia.core.designsystem.component.BarberSheet
import com.barberia.core.designsystem.component.HeaderStatus
import com.barberia.feature.booking.presentation.R
import com.barberia.feature.catalog.domain.model.OpenStatus
import com.barberia.feature.catalog.domain.model.TimeRange
import com.barberia.feature.catalog.domain.model.WeeklySchedule
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.TextStyle
import java.util.Locale

private val ES = Locale.forLanguageTag("es-MX")
private const val MIDNIGHT = 24 * 60

/** HR-1: "Abierto · cierra 20:00", "Cerrado · abre mañana 10:00"… null si nadie tiene horario. */
@Composable
fun OpenStatus.headerStatus(today: LocalDate): HeaderStatus? = when (this) {
    is OpenStatus.Open -> HeaderStatus(
        when {
            allDay -> stringResource(R.string.shop_open_all_day)

            // Q2-b: no «cierra 24:00»
            closesAt == MIDNIGHT -> stringResource(R.string.shop_open_until_midnight)

            else -> stringResource(R.string.shop_open, TimeRange.label(closesAt))
        },
        open = true
    )

    is OpenStatus.Closed -> HeaderStatus(
        when (opensOn) {
            today -> stringResource(R.string.shop_closed_today, TimeRange.label(opensAt))
            today.plusDays(1) -> stringResource(R.string.shop_closed_tomorrow, TimeRange.label(opensAt))
            else -> stringResource(R.string.shop_closed_day, opensOn.dayOfWeek.getDisplayName(TextStyle.FULL, ES), TimeRange.label(opensAt))
        },
        open = false
    )

    OpenStatus.NoHours -> null
}

/** HOME-4: "Buenos días, Bruno" según la hora local; sin nombre, solo el saludo. */
@Composable
fun greeting(now: LocalDateTime, name: String): String {
    val first = name.trim().substringBefore(' ')
    val res = when (now.hour) {
        in 5..11 -> if (first.isBlank()) R.string.greet_morning_plain else R.string.greet_morning
        in 12..18 -> if (first.isBlank()) R.string.greet_afternoon_plain else R.string.greet_afternoon
        else -> if (first.isBlank()) R.string.greet_night_plain else R.string.greet_night
    }
    return if (first.isBlank()) stringResource(res) else stringResource(res, first)
}

/** HR-1: el horario de atención de la semana; hoy resaltado. */
@Composable
fun ShopHoursSheet(hours: WeeklySchedule, today: LocalDate, onDismiss: () -> Unit, footer: @Composable () -> Unit = {}) {
    BarberSheet(onDismiss) {
        Text(stringResource(R.string.shop_hours_title), style = MaterialTheme.typography.titleLarge)
        Text(
            stringResource(R.string.shop_hours_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val allDayLabel = stringResource(R.string.shop_hours_all_day)
        Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            DayOfWeek.entries.forEach { d ->
                val isToday = d == today.dayOfWeek
                val ranges = hours.days[d].orEmpty()
                val color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        d.getDisplayName(TextStyle.FULL, ES).replaceFirstChar(Char::uppercase),
                        Modifier.weight(1f),
                        color = color,
                        fontWeight = if (isToday) FontWeight.Bold else null
                    )
                    Text(
                        if (ranges.isEmpty()) {
                            stringResource(R.string.shop_hours_closed)
                        } else {
                            ranges.joinToString("  ·  ") {
                                if (it.startMinute == 0 && it.endMinute == MIDNIGHT) {
                                    allDayLabel
                                } else {
                                    "${TimeRange.label(it.startMinute)} – ${TimeRange.label(it.endMinute)}"
                                }
                            }
                        },
                        color = if (ranges.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else color,
                        fontWeight = if (isToday) FontWeight.Bold else null
                    )
                }
            }
        }
        footer()
    }
}
