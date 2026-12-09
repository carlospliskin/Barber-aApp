package com.barberia.feature.booking.domain.usecase

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.LastVisit
import com.barberia.feature.booking.domain.model.Revisit
import com.barberia.feature.booking.domain.repository.BookingRepository
import com.barberia.feature.booking.domain.repository.LastVisitStore
import com.barberia.feature.booking.domain.repository.RevisitReminderScheduler
import java.time.Clock
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * SUG-1: guarda la cita más reciente que cuenta como visita. "Mis citas" solo trae de hoy en adelante,
 * así que se guarda mientras se ve; una lista vacía no la borra si ya pasó. SUG-1-d: "Mis citas" solo trae
 * las reservadas, así que una guardada de días futuros que ya no sale (o sale cancelada) se canceló: se olvida.
 * La de hoy se conserva: pudo dejar de salir por estar atendida.
 */
class RememberLastVisitUseCase(private val store: LastVisitStore) {
    suspend operator fun invoke(uid: String, tenantId: String, today: java.time.LocalDate, appointments: List<Appointment>) {
        val stored = store.observe(uid, tenantId).first()
        val candidate = appointments.filter(Revisit::counts).maxByOrNull { it.startsAt }?.let(LastVisit::of)
        val listed = stored?.let { s -> appointments.find { it.id == s.appointmentId } }
        val storedGone = stored != null &&
            ((listed != null && !Revisit.counts(listed)) || (listed == null && stored.date.isAfter(today)))
        when {
            storedGone -> store.save(uid, tenantId, candidate)

            candidate != null && candidate != stored && (stored == null || !candidate.date.isBefore(stored.date)) ->
                store.save(uid, tenantId, candidate)
        }
    }
}

/**
 * SUG-1-c: en un teléfono nuevo (o tras borrar datos) no hay último corte guardado. Se busca una sola vez en su
 * ficha: la última cita que la tocó, si fue atendida (2 lecturas). Nunca pisa lo que ya hay; si la lectura falla,
 * se reintenta la próxima vez.
 */
class RestoreLastVisitUseCase(private val store: LastVisitStore, private val repo: BookingRepository) {
    suspend operator fun invoke(uid: String, tenantId: String) {
        if (store.observe(uid, tenantId).first() != null || store.restoreTried(uid, tenantId)) return
        val client = when (val r = repo.client(tenantId, uid)) {
            is AppResult.Success -> r.value
            else -> return
        }
        val appt = client?.lastAppointmentId?.let { id ->
            when (val r = repo.appointment(tenantId, id)) {
                is AppResult.Success -> r.value
                else -> return
            }
        }
        if (appt != null && appt.clientUid == uid && appt.status == AppointmentStatus.COMPLETED) {
            store.save(uid, tenantId, LastVisit.of(appt))
        }
        store.markRestoreTried(uid, tenantId)
    }
}

class ObserveLastVisitUseCase(private val store: LastVisitStore) {
    operator fun invoke(uid: String, tenantId: String): Flow<LastVisit?> = store.observe(uid, tenantId)
}

/** REM-1: programa (o quita) el aviso "¿ya te toca?" a los [days] días de la última visita (REM-1-b: los elige el dueño). */
class SyncRevisitReminderUseCase(private val scheduler: RevisitReminderScheduler, private val clock: Clock) {
    operator fun invoke(
        tenantId: String,
        zone: ZoneId,
        last: LastVisit?,
        appointments: List<Appointment>,
        days: Int = Revisit.DAYS.toInt()
    ) {
        val at = last?.let { Revisit.reminderAt(it, zone, days.toLong()) }
        if (at == null || Revisit.hasUpcoming(appointments) || !at.isAfter(clock.instant())) {
            scheduler.cancel(tenantId)
        } else {
            scheduler.schedule(tenantId, at, last)
        }
    }
}
