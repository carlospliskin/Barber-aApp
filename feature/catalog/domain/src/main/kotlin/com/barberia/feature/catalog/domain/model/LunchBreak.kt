package com.barberia.feature.catalog.domain.model

/**
 * COM-1: hora de comida del barbero. No es un dato aparte: parte el turno en dos (turno partido), así el cálculo de
 * horarios ya no ofrece citas en ese hueco sin cambiar nada más.
 */
object LunchBreak {
    /** El turno sin la comida: dos partes si cae adentro, una recortada si toca la orilla, igual si cae fuera. */
    fun apply(day: TimeRange, lunch: TimeRange): List<TimeRange> {
        if (lunch.endMinute <= day.startMinute || lunch.startMinute >= day.endMinute) return listOf(day)
        return listOfNotNull(
            TimeRange(day.startMinute, lunch.startMinute).takeIf { it.startMinute < it.endMinute },
            TimeRange(lunch.endMinute, day.endMinute).takeIf { it.startMinute < it.endMinute }
        )
    }

    /** La comida si todos los días que trabaja tienen dos turnos con el mismo hueco; si no, null. */
    fun detect(schedule: WeeklySchedule): TimeRange? {
        val working = schedule.days.values.filter { it.isNotEmpty() }
        if (working.isEmpty() || working.any { it.size != 2 }) return null
        val gaps = working.map { TimeRange(it[0].endMinute, it[1].startMinute) }.distinct()
        return gaps.singleOrNull()?.takeIf { it.startMinute < it.endMinute }
    }
}
