package com.barberia.feature.booking.domain.usecase

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.BookingResult
import com.barberia.feature.booking.domain.repository.BookingRepository
import com.barberia.feature.booking.domain.repository.StaffAlertStore
import java.time.Clock
import java.time.Duration

/**
 * NT-1: citas que reservaron clientes desde la última revisión. Cuesta 1 lectura por revisión más las citas nuevas.
 * La primera vez solo marca la hora (no avisa lo viejo). Se repasan 5 min hacia atrás por si el reloj del teléfono
 * y el del servidor no coinciden; lo ya avisado no se repite.
 */
class CheckNewBookingsUseCase(private val repo: BookingRepository, private val store: StaffAlertStore, private val clock: Clock) {
    suspend operator fun invoke(tenantId: String, barberId: String?): BookingResult<List<Appointment>> {
        val now = clock.instant()
        val since = store.since() ?: run {
            store.save(now, emptySet())
            return AppResult.Success(emptyList())
        }
        val found = when (val r = repo.createdSince(tenantId, barberId, since.minus(OVERLAP))) {
            is AppResult.Success -> r.value
            is AppResult.Failure -> return r
        }
        val seen = store.seen()
        val fresh = found.filter {
            it.id !in seen && it.status == AppointmentStatus.BOOKED && it.clientUid != null && it.startsAt.isAfter(now) &&
                (barberId == null || it.barberId == barberId)
        }
        store.save(now, (seen + found.map { it.id }).toList().takeLast(MAX_SEEN).toSet())
        return AppResult.Success(fresh)
    }

    private companion object {
        val OVERLAP: Duration = Duration.ofMinutes(5)
        const val MAX_SEEN = 200
    }
}
