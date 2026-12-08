package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.ClientRecord
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.FindWalkInVisitsUseCase
import com.barberia.feature.booking.domain.usecase.LinkWalkInVisitsUseCase
import com.barberia.feature.booking.domain.usecase.phoneVariants
import com.barberia.feature.catalog.domain.model.Money
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** N1-c: unir las visitas de un cliente sin app a su ficha cuando se registra. */
class WalkInLinkTest {
    private val repo = FakeBookingRepository()

    private fun walkIn(id: String, phone: String?, status: AppointmentStatus = AppointmentStatus.COMPLETED, day: Long = 0) = Appointment(
        id, "t1", null, "Pedro", "b1", "Luis", "s1", "Corte", Money(15_000), LocalDate.of(2026, 11, 2).plusDays(day), 600, 630, status,
        Instant.parse("2026-11-02T16:00:00Z").plusSeconds(day * 86_400), clientPhone = phone
    )

    @Test fun `el telefono se busca escrito con o sin lada`() {
        assertEquals(setOf("5512345678", "+525512345678", "525512345678"), phoneVariants("55 1234-5678"))
        assertEquals(setOf("5512345678", "+525512345678", "525512345678"), phoneVariants("+52 55 1234 5678"))
        assertTrue(phoneVariants("12").isEmpty()) // muy corto: no se busca
    }

    @Test fun `encuentra solo visitas atendidas sin cuenta con ese telefono`() = runTest {
        repo.book(walkIn("w1", "5512345678"))
        repo.book(walkIn("w2", "+525512345678", day = 1))
        repo.book(walkIn("w3", "5512345678", AppointmentStatus.NO_SHOW, day = 2))
        repo.book(walkIn("w4", "5599999999", day = 3))
        repo.book(walkIn("w5", "5512345678", day = 4).copy(clientUid = "otro"))

        val r = FindWalkInVisitsUseCase(repo)("t1", "55-1234-5678") as AppResult.Success

        assertEquals(listOf("w1", "w2"), r.value.map { it.id })
    }

    @Test fun `unir suma una visita por cita y la cita queda a su nombre`() = runTest {
        repo.clients["cli"] = ClientRecord("cli", "Pedro P.", completed = 2, noShows = 1, rewardsUsed = 0, penaltyUntil = null)
        repo.book(walkIn("w1", "5512345678"))
        repo.book(walkIn("w2", "5512345678", day = 1))
        val visits = (FindWalkInVisitsUseCase(repo)("t1", "5512345678") as AppResult.Success).value

        assertEquals(AppResult.Success(2), LinkWalkInVisitsUseCase(repo)("t1", "cli", visits))

        val c = repo.clients.getValue("cli")
        assertEquals(4, c.completed)
        assertEquals(1, c.noShows)
        assertEquals("Pedro P.", c.name) // el nombre de la ficha no cambia
        assertTrue(repo.created.filter { it.id in setOf("w1", "w2") }.all { it.clientUid == "cli" })
    }

    @Test fun `sin ficha no se une (el cliente nunca reservo en esta barberia)`() = runTest {
        repo.book(walkIn("w1", "5512345678"))
        val visits = (FindWalkInVisitsUseCase(repo)("t1", "5512345678") as AppResult.Success).value
        assertEquals(AppResult.Failure(BookingFailure.NotYours), LinkWalkInVisitsUseCase(repo)("t1", "nadie", visits))
    }
}
