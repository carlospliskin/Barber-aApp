package com.barberia.feature.booking.domain.model

import java.time.Duration
import java.time.Instant

/** R1: 3 h antes, para que el cliente todavía pueda cancelar (el límite es 2 h). */
val REMINDER_BEFORE: Duration = Duration.ofHours(3)

/**
 * Al disparar el aviso: R2 la cita debe seguir vigente (pudo cancelarla el personal o una penalización);
 * R6 Android pudo retrasar el trabajo, y no se avisa si la cita ya empezó.
 */
fun shouldNotify(appointment: Appointment, now: Instant): Boolean =
    appointment.status == AppointmentStatus.BOOKED && now.isBefore(appointment.startsAt)

/** Momento del recordatorio, o null si ya no tiene sentido (cita no vigente o demasiado cerca). */
fun reminderTime(appointment: Appointment, now: Instant): Instant? {
    if (appointment.status != AppointmentStatus.BOOKED) return null
    val at = appointment.startsAt.minus(REMINDER_BEFORE)
    return at.takeIf { it.isAfter(now) }
}

/**
 * PROX-2: a las 10 p.m. (hora de la barbería) un resumen de las citas de mañana: al cliente, la noche anterior a cada
 * día con citas; al dueño, todas las noches con las de toda la barbería. Sin citas vigentes no se avisa.
 */
object NightSummary {
    const val HOUR = 22

    data class Summary(val count: Int, val first: Appointment)

    /** 10 p.m. del día anterior a la cita. `startsAt − startMinute` es la medianoche de su día en la zona de la barbería. */
    fun nightBefore(a: Appointment): Instant =
        a.startsAt.minus(Duration.ofMinutes(a.startMinute.toLong())).minus(Duration.ofHours((24 - HOUR).toLong()))

    /** Las próximas 10 p.m.: hoy si aún no pasan, si no mañana. */
    fun nextRun(now: Instant, zone: java.time.ZoneId): Instant {
        val today = now.atZone(zone).toLocalDate().atTime(HOUR, 0).atZone(zone)
        return (if (today.toInstant().isAfter(now)) today else today.plusDays(1)).toInstant()
    }

    fun of(appointments: List<Appointment>): Summary? {
        val active = appointments.filter { it.isActive }.sortedBy { it.startsAt }
        return active.firstOrNull()?.let { Summary(active.size, it) }
    }
}
