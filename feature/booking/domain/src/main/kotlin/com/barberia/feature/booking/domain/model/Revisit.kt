package com.barberia.feature.booking.domain.model

import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** SUG-1: el último corte del cliente en una barbería. Lo guarda el teléfono (0 lecturas extra). */
data class LastVisit(
    val appointmentId: String,
    val serviceId: String,
    val serviceName: String,
    val style: String?,
    val barberId: String,
    val barberName: String,
    val date: LocalDate,
    /** SRV-2: el segundo servicio de esa cita, para reservar lo mismo. */
    val secondServiceId: String? = null
) {
    val label: String get() = style?.let { "$serviceName · $it" } ?: serviceName

    companion object {
        fun of(a: Appointment) =
            LastVisit(a.id, a.serviceId, a.serviceName, a.style, a.barberId, a.barberName, a.date, a.serviceIds.getOrNull(1))
    }
}

/** SUG-1-b: el estilo más pedido de la barbería (lo publica el dueño; lo ve quien nunca ha ido). */
data class PopularStyle(val serviceId: String, val style: String)

/** SUG-1: "¿Ya te toca?" con su último corte y los días que han pasado. */
data class CutSuggestion(val last: LastVisit, val daysSince: Long)

object Revisit {
    /** REM-1: días después de la última visita para recordarle (propuesta; luego lo define el dueño, REM-1-b). */
    const val DAYS = 21L

    /** Hora local de la barbería a la que llega el recordatorio. */
    const val HOUR = 10

    /** Cuentan como visita las reservadas y atendidas; no las canceladas ni las faltas. */
    fun counts(a: Appointment) = a.status == AppointmentStatus.BOOKED || a.status == AppointmentStatus.COMPLETED

    fun hasUpcoming(appointments: List<Appointment>) = appointments.any { it.isActive }

    /** Sale cuando ya pasó el día de su última visita y no tiene otra cita reservada. */
    fun suggest(last: LastVisit?, appointments: List<Appointment>, today: LocalDate): CutSuggestion? {
        if (last == null || hasUpcoming(appointments) || !last.date.isBefore(today)) return null
        return CutSuggestion(last, ChronoUnit.DAYS.between(last.date, today))
    }

    /** SUG-1-b: a quien nunca ha ido (ya se buscó su último corte y no hay) y no tiene cita. */
    fun popular(popular: PopularStyle?, last: LastVisit?, visitKnown: Boolean, appointments: List<Appointment>): PopularStyle? =
        popular?.takeIf { visitKnown && last == null && !hasUpcoming(appointments) }

    fun reminderAt(last: LastVisit, zone: ZoneId, days: Long = DAYS) = last.date.plusDays(days).atTime(HOUR, 0).atZone(zone).toInstant()
}
