package com.barberia.feature.booking.domain.repository

import java.time.Instant

/** Recordatorios locales en el teléfono (sin servidor). Programar el mismo id lo reemplaza, no lo duplica. */
interface ReminderScheduler {
    fun schedule(tenantId: String, appointmentId: String, at: Instant)
    fun cancel(appointmentId: String)

    /** PROX-2: resumen de la noche anterior a [date]; uno por día (programar el mismo día lo reemplaza). */
    fun scheduleNightSummary(tenantId: String, date: java.time.LocalDate, appointmentIds: List<String>, at: Instant)
}
