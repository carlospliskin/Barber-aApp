package com.barberia.feature.catalog.domain.model

import java.time.DayOfWeek
import java.time.LocalDate

/** HR-1: ¿la barbería está abierta? Sale del catálogo (un documento que ya se lee): no cuesta lecturas extra. */
sealed interface OpenStatus {
    data class Open(val closesAt: Int) : OpenStatus

    data class Closed(val opensOn: LocalDate, val opensAt: Int) : OpenStatus

    /** Nadie tiene horario todavía. */
    data object NoHours : OpenStatus
}

/**
 * HR-1: el horario de atención es la unión de los horarios de los barberos activos (lo que de verdad se puede
 * reservar). Así el dueño lo configura una sola vez, en cada barbero, y nunca se contradice.
 */
fun Catalog.shopHours(): WeeklySchedule = WeeklySchedule(
    DayOfWeek.entries
        .associateWith { d -> merge(bookableBarbers.flatMap { it.schedule.days[d].orEmpty() }) }
        .filterValues { it.isNotEmpty() }
)

/** Rangos de [date]: solo los barberos que trabajan ese día (sin día libre completo). */
fun Catalog.hoursOn(date: LocalDate): List<TimeRange> =
    merge(bookableBarbers.filter { it.worksOn(date) }.flatMap { it.schedule.days[date.dayOfWeek].orEmpty() })

fun Catalog.openStatus(date: LocalDate, minute: Int): OpenStatus {
    if (bookableBarbers.isEmpty()) return OpenStatus.NoHours
    hoursOn(date).firstOrNull { minute in it.startMinute until it.endMinute }?.let { return OpenStatus.Open(it.endMinute) }
    hoursOn(date).firstOrNull { it.startMinute > minute }?.let { return OpenStatus.Closed(date, it.startMinute) }
    for (i in 1L..LOOKAHEAD_DAYS) {
        val d = date.plusDays(i)
        hoursOn(d).firstOrNull()?.let { return OpenStatus.Closed(d, it.startMinute) }
    }
    return OpenStatus.NoHours
}

private const val LOOKAHEAD_DAYS = 14L

private fun merge(ranges: List<TimeRange>): List<TimeRange> = ranges.sortedBy { it.startMinute }.fold(mutableListOf()) { acc, r ->
    val last = acc.lastOrNull()
    if (last != null && r.startMinute <= last.endMinute) {
        acc[acc.lastIndex] = TimeRange(last.startMinute, maxOf(last.endMinute, r.endMinute))
    } else {
        acc += r
    }
    acc
}
