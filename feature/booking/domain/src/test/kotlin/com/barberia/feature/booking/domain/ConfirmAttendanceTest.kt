package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.ConfirmAttendanceUseCase
import com.barberia.feature.catalog.domain.model.Money
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** NS-2 / CONF-1: el cliente confirma que va (desde 3 h antes); el dueño ve quién confirmó. */
class ConfirmAttendanceTest {
    private val now = Instant.parse("2026-12-08T16:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)

    private fun appt(startsIn: Duration, status: AppointmentStatus = AppointmentStatus.BOOKED, confirmedAt: Instant? = null) = Appointment(
        "a1", "t1", "cli", "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), LocalDate.of(2026, 12, 8), 600, 630,
        status, now.plus(startsIn), confirmedAt = confirmedAt
    )

    @Test fun `se puede confirmar en las 3 h previas, una vez y si sigue reservada`() {
        assertTrue(appt(Duration.ofHours(3)).canConfirm(now))
        assertTrue(appt(Duration.ofMinutes(20)).canConfirm(now))
        assertFalse(appt(Duration.ofMinutes(181)).canConfirm(now)) // CONF-1: antes eran 24 h
        assertFalse(appt(Duration.ofHours(25)).canConfirm(now))
        assertFalse(appt(Duration.ofMinutes(-5)).canConfirm(now))
        assertFalse(appt(Duration.ofHours(3), confirmedAt = now).canConfirm(now))
        assertFalse(appt(Duration.ofHours(3), AppointmentStatus.CANCELLED).canConfirm(now))
    }

    @Test fun `al confirmar queda la hora en la cita`() = runTest {
        val repo = FakeBookingRepository()
        val a = appt(Duration.ofHours(3))
        repo.book(a)
        assertEquals(AppResult.Success(Unit), ConfirmAttendanceUseCase(repo, clock)(a, "cli"))
        assertNotNull(repo.appointment("t1", "a1").let { (it as AppResult.Success).value?.confirmedAt })
    }

    @Test fun `no se confirma la cita de otro ni fuera de tiempo`() = runTest {
        val repo = FakeBookingRepository()
        assertEquals(AppResult.Failure(BookingFailure.NotYours), ConfirmAttendanceUseCase(repo, clock)(appt(Duration.ofHours(3)), "otro"))
        assertEquals(
            AppResult.Failure(BookingFailure.AlreadyClosed),
            ConfirmAttendanceUseCase(repo, clock)(appt(Duration.ofHours(30)), "cli")
        )
    }

    @Test fun `el personal ve quien falta por confirmar entre las de las proximas 3 h`() {
        assertTrue(appt(Duration.ofHours(3)).awaitsConfirmation(now))
        assertFalse(appt(Duration.ofHours(3), confirmedAt = now).awaitsConfirmation(now))
        assertFalse(appt(Duration.ofHours(30)).awaitsConfirmation(now))
        assertFalse(appt(Duration.ofHours(3)).copy(clientUid = null).awaitsConfirmation(now))
    }
}
