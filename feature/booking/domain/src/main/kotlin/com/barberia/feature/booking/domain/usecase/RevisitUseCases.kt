package com.barberia.feature.booking.domain.usecase

import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.LastVisit
import com.barberia.feature.booking.domain.model.Revisit
import com.barberia.feature.booking.domain.repository.LastVisitStore
import com.barberia.feature.booking.domain.repository.RevisitReminderScheduler
import java.time.Clock
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * SUG-1: guarda la cita más reciente que cuenta como visita. "Mis citas" solo trae de hoy en adelante,
 * así que se guarda mientras se ve; una lista vacía no borra nada. Si la guardada se cancela, se olvida.
 */
class RememberLastVisitUseCase(private val store: LastVisitStore) {
    suspend operator fun invoke(uid: String, tenantId: String, appointments: List<Appointment>) {
        val stored = store.observe(uid, tenantId).first()
        val candidate = appointments.filter(Revisit::counts).maxByOrNull { it.startsAt }?.let(LastVisit::of)
        val storedGone = stored != null && appointments.any { it.id == stored.appointmentId && !Revisit.counts(it) }
        when {
            storedGone -> store.save(uid, tenantId, candidate)

            candidate != null && candidate != stored && (stored == null || !candidate.date.isBefore(stored.date)) ->
                store.save(uid, tenantId, candidate)
        }
    }
}

class ObserveLastVisitUseCase(private val store: LastVisitStore) {
    operator fun invoke(uid: String, tenantId: String): Flow<LastVisit?> = store.observe(uid, tenantId)
}

/** REM-1: programa (o quita) el aviso "¿ya te toca?" a los [Revisit.DAYS] días de la última visita. */
class SyncRevisitReminderUseCase(private val scheduler: RevisitReminderScheduler, private val clock: Clock) {
    operator fun invoke(tenantId: String, zone: ZoneId, last: LastVisit?, appointments: List<Appointment>) {
        val at = last?.let { Revisit.reminderAt(it, zone) }
        if (at == null || Revisit.hasUpcoming(appointments) || !at.isAfter(clock.instant())) {
            scheduler.cancel(tenantId)
        } else {
            scheduler.schedule(tenantId, at, last)
        }
    }
}
