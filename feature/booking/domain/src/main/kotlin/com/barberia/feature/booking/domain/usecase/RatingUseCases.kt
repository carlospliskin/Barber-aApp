package com.barberia.feature.booking.domain.usecase

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.BookingResult
import com.barberia.feature.booking.domain.repository.BookingRepository
import com.barberia.feature.booking.domain.repository.LastVisitStore
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.first

/** RATE-1: estrellas y plazo para calificar una visita. */
object VisitRating {
    val STARS = 1..5
    const val WINDOW_DAYS = 7L
}

/**
 * RATE-1: la visita que el cliente puede calificar: su último corte (guardado en el teléfono, SUG-1), de los últimos
 * [VisitRating.WINDOW_DAYS] días, que ya no está entre sus citas reservadas ([listedIds]) y que no calificó ni
 * pospuso. Se confirma con 1 lectura que fue atendida y sigue sin estrellas; si no, no se vuelve a leer.
 */
class PendingRatingUseCase(private val store: LastVisitStore, private val repo: BookingRepository, private val clock: Clock) {
    suspend operator fun invoke(uid: String, tenantId: String, today: LocalDate, listedIds: Set<String>): Appointment? {
        val last = store.observe(uid, tenantId).first() ?: return null
        if (last.appointmentId in listedIds) return null
        if (last.date.isAfter(today) || last.date.isBefore(today.minusDays(VisitRating.WINDOW_DAYS))) return null
        if (store.ratedVisit(uid, tenantId) == last.appointmentId) return null
        val appt = (repo.appointment(tenantId, last.appointmentId) as? AppResult.Success)?.value ?: return null
        val ok = appt.clientUid == uid && appt.status == AppointmentStatus.COMPLETED && appt.rating == null &&
            !appt.startsAt.isAfter(clock.instant())
        if (!ok) store.markRated(uid, tenantId, appt.id)
        return appt.takeIf { ok }
    }
}

/** RATE-1: guarda las estrellas (1–5). Si ya tenía, el servidor lo rechaza y tampoco se vuelve a preguntar. */
class RateVisitUseCase(private val repo: BookingRepository, private val store: LastVisitStore, private val clock: Clock) {
    suspend operator fun invoke(appointment: Appointment, byUid: String, stars: Int): BookingResult<Unit> {
        if (stars !in VisitRating.STARS) return AppResult.Failure(BookingFailure.InvalidQuantity)
        if (appointment.clientUid != byUid) return AppResult.Failure(BookingFailure.NotYours)
        if (appointment.status != AppointmentStatus.COMPLETED || appointment.startsAt.isAfter(clock.instant())) {
            return AppResult.Failure(BookingFailure.AlreadyClosed)
        }
        val r = repo.rateVisit(appointment, stars)
        if (r is AppResult.Success || (r as? AppResult.Failure)?.error == BookingFailure.NoAccess) {
            store.markRated(byUid, appointment.tenantId, appointment.id)
        }
        return r
    }
}

/** RATE-1: «Ahora no»: esa visita ya no se pregunta. */
class SkipRatingUseCase(private val store: LastVisitStore) {
    suspend operator fun invoke(uid: String, tenantId: String, appointmentId: String) = store.markRated(uid, tenantId, appointmentId)
}

/** RATE-2: promedio de estrellas de cada barbero (una consulta de agregación por barbero). */
class GetBarberRatingsUseCase(private val repo: BookingRepository) {
    suspend operator fun invoke(
        tenantId: String,
        barberIds: List<String>
    ): BookingResult<Map<String, com.barberia.feature.booking.domain.model.BarberRating>> {
        val out = linkedMapOf<String, com.barberia.feature.booking.domain.model.BarberRating>()
        for (id in barberIds.distinct()) {
            when (val r = repo.barberRating(tenantId, id)) {
                is AppResult.Success -> out[id] = r.value
                is AppResult.Failure -> return r
            }
        }
        return AppResult.Success(out)
    }
}
