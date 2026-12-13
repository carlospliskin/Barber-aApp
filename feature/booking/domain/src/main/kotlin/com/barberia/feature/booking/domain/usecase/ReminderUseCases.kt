package com.barberia.feature.booking.domain.usecase

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.BookingException
import com.barberia.feature.booking.domain.model.BookingResult
import com.barberia.feature.booking.domain.model.NightSummary
import com.barberia.feature.booking.domain.model.reminderTime
import com.barberia.feature.booking.domain.repository.BookingRepository
import com.barberia.feature.booking.domain.repository.ReminderScheduler
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first

class SyncRemindersUseCase(private val scheduler: ReminderScheduler, private val clock: Clock) {
    /** R3: (re)programa los recordatorios de las citas próximas. Idempotente: abrir el home no duplica. */
    operator fun invoke(appointments: List<Appointment>) {
        val now = clock.instant()
        appointments.forEach { a ->
            val at = reminderTime(a, now)
            if (at != null) scheduler.schedule(a.tenantId, a.id, at) else scheduler.cancel(a.id)
        }
        // PROX-2: un resumen la noche anterior por cada día con citas vigentes (al disparar se vuelven a leer).
        appointments.filter { it.isActive }.groupBy { it.tenantId to it.date }.forEach { (key, list) ->
            val at = NightSummary.nightBefore(list.first())
            if (at.isAfter(now)) scheduler.scheduleNightSummary(key.first, key.second, list.map { it.id }, at)
        }
    }
}

/** PROX-2: las citas vigentes de mañana en toda la barbería (para el resumen del dueño a las 10 p.m.); 1 consulta. */
class TomorrowSummaryUseCase(private val bookings: BookingRepository, private val clock: Clock) {
    suspend operator fun invoke(tenantId: String): BookingResult<NightSummary.Summary?> {
        val zone = (bookings.barbershop(tenantId) as? AppResult.Success)?.value?.zone ?: DEFAULT_ZONE
        val tomorrow = LocalDate.now(clock.withZone(zone)).plusDays(1)
        return try {
            AppResult.Success(NightSummary.of(bookings.observeDay(tenantId, tomorrow, null).first()))
        } catch (e: BookingException) {
            AppResult.Failure(e.failure)
        }
    }

    private companion object {
        val DEFAULT_ZONE: ZoneId = ZoneId.of("America/Mexico_City")
    }
}

class CancelReminderUseCase(private val scheduler: ReminderScheduler) {
    /** R5 */
    operator fun invoke(appointmentId: String) = scheduler.cancel(appointmentId)
}
