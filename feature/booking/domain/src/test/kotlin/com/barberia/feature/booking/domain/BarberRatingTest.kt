package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.BarberRating
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.GetBarberRatingsUseCase
import com.barberia.feature.catalog.domain.model.Money
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** RATE-2: el dueño ve el promedio de estrellas de cada barbero (una consulta por barbero, sin leer citas). */
class BarberRatingTest {
    private val repo = FakeBookingRepository()
    private val get = GetBarberRatingsUseCase(repo)
    private val day = LocalDate.of(2026, 12, 1)
    private fun done(id: String, barber: String, stars: Int?) = Appointment(
        id, "t1", "cli", "Ana", barber, barber, "s1", "Corte", Money(15_000), day, 600, 630,
        AppointmentStatus.COMPLETED, Instant.parse("2026-12-01T16:00:00Z"), rating = stars
    )

    @Test fun `promedio y cuantas por barbero, sin calificar no cuenta`() = runTest {
        repo.all.value = listOf(done("a1", "b1", 5), done("a2", "b1", 4), done("a3", "b1", null), done("a4", "b2", 3))
        val r = (get("t1", listOf("b1", "b2", "b3")) as AppResult.Success).value
        assertEquals(BarberRating(4.5, 2), r["b1"])
        assertEquals(BarberRating(3.0, 1), r["b2"])
        assertEquals(BarberRating(0.0, 0), r["b3"])
        assertEquals("4.5", r.getValue("b1").label)
        assertEquals("3.0", r.getValue("b2").label)
    }

    @Test fun `si falla la consulta se avisa`() = runTest {
        repo.failure = BookingFailure.NoAccess
        assertEquals(AppResult.Failure(BookingFailure.NoAccess), get("t1", listOf("b1")))
    }
}
