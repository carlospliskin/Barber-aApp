package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.LastVisit
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.testing.FakeLastVisitStore
import com.barberia.feature.booking.domain.usecase.PendingRatingUseCase
import com.barberia.feature.booking.domain.usecase.RateVisitUseCase
import com.barberia.feature.booking.domain.usecase.SkipRatingUseCase
import com.barberia.feature.catalog.domain.model.Money
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** RATE-1: después de su corte, el cliente califica de 1 a 5 estrellas (una vez, en los 7 días siguientes). */
class VisitRatingTest {
    private val now = Instant.parse("2026-12-12T20:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val today = LocalDate.of(2026, 12, 12)
    private val repo = FakeBookingRepository()
    private val store = FakeLastVisitStore()

    private fun appt(status: AppointmentStatus = AppointmentStatus.COMPLETED, day: LocalDate = today, rating: Int? = null) = Appointment(
        "a1", "t1", "cli", "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), day, 600, 630, status,
        day.atTime(10, 0).toInstant(ZoneOffset.UTC), rating = rating
    )

    private suspend fun visit(a: Appointment) {
        repo.book(a)
        store.save("cli", "t1", LastVisit.of(a))
    }

    @Test fun `su ultima visita atendida y sin calificar se ofrece y reservada, no vino o vieja no`() = runTest {
        val pending = PendingRatingUseCase(store, repo, clock)
        assertNull(pending("cli", "t1", today, emptySet())) // sin visita
        visit(appt())
        assertEquals("a1", pending("cli", "t1", today, emptySet())?.id)
        assertNull(pending("cli", "t1", today, setOf("a1"))) // sigue en sus citas: aún no la atienden
        repo.all.value = emptyList()
        visit(appt(AppointmentStatus.NO_SHOW))
        assertNull(pending("cli", "t1", today, emptySet()))
    }

    @Test fun `pasados 7 dias o ya calificada no se ofrece`() = runTest {
        visit(appt(day = today.minusDays(8)))
        assertNull(PendingRatingUseCase(store, repo, clock)("cli", "t1", today, emptySet()))
        repo.all.value = emptyList()
        visit(appt(rating = 4))
        assertNull(PendingRatingUseCase(store, repo, clock)("cli", "t1", today, emptySet()))
    }

    @Test fun `calificar guarda las estrellas y no se vuelve a preguntar y ahora no tampoco`() = runTest {
        visit(appt())
        val a = appt()
        assertEquals(AppResult.Failure(BookingFailure.InvalidQuantity), RateVisitUseCase(repo, store, clock)(a, "cli", 6))
        assertEquals(AppResult.Failure(BookingFailure.NotYours), RateVisitUseCase(repo, store, clock)(a, "otro", 5))
        assertEquals(AppResult.Success(Unit), RateVisitUseCase(repo, store, clock)(a, "cli", 5))
        assertEquals(5, repo.all.value.first().rating)
        assertNull(PendingRatingUseCase(store, repo, clock)("cli", "t1", today, emptySet()))
        // «Ahora no» en otra visita
        repo.all.value = emptyList()
        val b = appt().copy(id = "a2")
        repo.book(b)
        store.save("cli", "t1", LastVisit.of(b))
        SkipRatingUseCase(store)("cli", "t1", "a2")
        assertNull(PendingRatingUseCase(store, repo, clock)("cli", "t1", today, emptySet()))
    }
}
