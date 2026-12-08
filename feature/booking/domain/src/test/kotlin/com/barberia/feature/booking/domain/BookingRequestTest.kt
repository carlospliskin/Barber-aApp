package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.BookingPolicy
import com.barberia.feature.booking.domain.model.BookingRequest
import com.barberia.feature.booking.domain.model.ClientRecord
import com.barberia.feature.booking.domain.model.Revisit
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.ApproveRequestUseCase
import com.barberia.feature.booking.domain.usecase.BookAppointmentUseCase
import com.barberia.feature.booking.domain.usecase.CancelAppointmentUseCase
import com.barberia.feature.booking.domain.usecase.CancelByStaffUseCase
import com.barberia.feature.booking.domain.usecase.agendaSections
import com.barberia.feature.catalog.domain.model.Barber
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.model.Service
import com.barberia.feature.catalog.domain.model.TimeRange
import com.barberia.feature.catalog.domain.model.WeeklySchedule
import com.barberia.feature.catalog.domain.testing.FakeCatalogRepository
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** NS-3: un cliente con faltas pide la cita; el personal la aprueba o la rechaza. El horario queda apartado. */
class BookingRequestTest {
    private val now = Instant.parse("2026-11-16T17:00:00Z") // lunes 11:00 CDMX
    private val clock = Clock.fixed(now, ZoneId.of("UTC"))
    private val zone = ZoneId.of("America/Mexico_City")
    private val tuesday = LocalDate.of(2026, 11, 17)
    private val repo = FakeBookingRepository()
    private val catalog = FakeCatalogRepository(
        Catalog(
            listOf(Service("s1", "Corte", 30, Money(100))),
            listOf(Barber("b1", "Luis", schedule = WeeklySchedule(mapOf(DayOfWeek.TUESDAY to listOf(TimeRange.of("10:00", "14:00")))))),
            1
        )
    )

    private suspend fun book(): Appointment {
        val r = BookAppointmentUseCase(catalog, repo, BookingPolicy(), clock) { "n1" }(
            BookingRequest("t1", zone, "cli", "Ana", "b1", "s1", tuesday, 600)
        )
        return (r as AppResult.Success).value
    }

    private fun pending(startsAt: Instant) = Appointment(
        "p1", "t1", "cli", "Ana", "b1", "Luis", "s1", "Corte", Money(100), tuesday, 600, 630, AppointmentStatus.PENDING, startsAt
    )

    @Test fun `con faltas la cita queda pendiente de aprobar`() = runTest {
        repo.clients["cli"] = ClientRecord("cli", "Ana", 2, 1, 0, null)
        assertEquals(AppointmentStatus.PENDING, book().status)
    }

    @Test fun `un cliente cumplido o nuevo reserva directo`() = runTest {
        repo.clients["cli"] = ClientRecord("cli", "Ana", 9, 1, 0, null)
        assertEquals(AppointmentStatus.BOOKED, book().status)
    }

    @Test fun `el personal aprueba antes de la hora`() = runTest {
        val p = pending(now.plusSeconds(3600))
        repo.book(p)
        assertEquals(AppResult.Success(Unit), ApproveRequestUseCase(repo, clock)(p))
        assertEquals(AppointmentStatus.BOOKED, repo.created.single().status)
        assertEquals(
            AppResult.Failure(BookingFailure.AlreadyClosed),
            ApproveRequestUseCase(repo, clock)(p.copy(status = AppointmentStatus.BOOKED))
        )
        assertEquals(
            AppResult.Failure(BookingFailure.StaffCancelAfterStart),
            ApproveRequestUseCase(repo, clock)(pending(now.minusSeconds(60)))
        )
    }

    @Test fun `rechazar es cancelar y libera el horario`() = runTest {
        val p = pending(now.plusSeconds(3600))
        repo.book(p)
        assertEquals(AppResult.Success(Unit), CancelByStaffUseCase(repo, clock)(p))
        assertEquals(AppointmentStatus.CANCELLED, repo.created.single().status)
    }

    @Test fun `el cliente retira su solicitud aunque falte menos de 2 h`() = runTest {
        val p = pending(now.plusSeconds(1800))
        repo.book(p)
        assertEquals(AppResult.Success(Unit), CancelAppointmentUseCase(repo, BookingPolicy(), clock)(p, zone, "cli"))
    }

    @Test fun `la solicitud se ve con las que faltan y cuenta como cita por venir`() {
        val p = pending(now.plusSeconds(3600))
        assertEquals(listOf(p), agendaSections(listOf(p), now).upcoming)
        assertTrue(Revisit.hasUpcoming(listOf(p)))
    }
}
