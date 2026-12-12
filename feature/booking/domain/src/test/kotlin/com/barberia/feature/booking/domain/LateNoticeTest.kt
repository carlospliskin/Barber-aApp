package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.LateNotice
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.AnnounceLateUseCase
import com.barberia.feature.catalog.domain.model.Money
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** LATE-1: «Llego 10 / 20 min tarde»: el barbero lo ve en la agenda y en Hoy. */
class LateNoticeTest {
    private val now = Instant.parse("2026-12-08T16:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)

    private fun appt(startsIn: Duration, status: AppointmentStatus = AppointmentStatus.BOOKED, late: LateNotice? = null) = Appointment(
        "a1", "t1", "cli", "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), LocalDate.of(2026, 12, 8), 600, 630,
        status, now.plus(startsIn), late = late
    )

    @Test fun `se avisa de 90 min antes a 15 min despues, y solo para subir el retraso`() {
        assertTrue(appt(Duration.ofMinutes(60)).canSayLate(now))
        assertTrue(appt(Duration.ofMinutes(-10)).canSayLate(now))
        assertFalse(appt(Duration.ofMinutes(120)).canSayLate(now))
        assertFalse(appt(Duration.ofMinutes(-20)).canSayLate(now))
        assertFalse(appt(Duration.ofMinutes(60), AppointmentStatus.CANCELLED).canSayLate(now))
        assertTrue(appt(Duration.ofMinutes(60), late = LateNotice(now, 10)).canSayLate(now)) // aún puede decir 20
        assertFalse(appt(Duration.ofMinutes(60), late = LateNotice(now, 20)).canSayLate(now))
        assertEquals(listOf(20), appt(Duration.ofMinutes(60), late = LateNotice(now, 10)).lateOptions(now))
        assertEquals(LateNotice.OPTIONS, appt(Duration.ofMinutes(60)).lateOptions(now))
    }

    @Test fun `queda guardado en la cita`() = runTest {
        val repo = FakeBookingRepository()
        val a = appt(Duration.ofMinutes(30))
        repo.book(a)
        assertEquals(AppResult.Success(Unit), AnnounceLateUseCase(repo, clock)(a, "cli", 10))
        assertEquals(10, (repo.appointment("t1", "a1") as AppResult.Success).value?.late?.minutes)
    }

    @Test fun `ni de otro, ni minutos raros, ni bajar el retraso, ni fuera de tiempo`() = runTest {
        val repo = FakeBookingRepository()
        val use = AnnounceLateUseCase(repo, clock)
        assertEquals(AppResult.Failure(BookingFailure.NotYours), use(appt(Duration.ofMinutes(30)), "otro", 10))
        assertEquals(AppResult.Failure(BookingFailure.AlreadyClosed), use(appt(Duration.ofMinutes(30)), "cli", 15))
        assertEquals(
            AppResult.Failure(BookingFailure.AlreadyClosed),
            use(appt(Duration.ofMinutes(30), late = LateNotice(now, 20)), "cli", 10)
        )
        assertEquals(AppResult.Failure(BookingFailure.AlreadyClosed), use(appt(Duration.ofHours(3)), "cli", 10))
    }

    @Test fun `CITA-1-b con su aviso de en camino se sugiere cuanto tarde avisar`() {
        val start = Duration.ofMinutes(15)
        fun withEta(eta: Int, at: Instant = now) =
            appt(start).copy(onTheWay = com.barberia.feature.booking.domain.model.OnTheWay(at, eta, 3.0))
        assertEquals(null, appt(start).suggestedLate(now)) // sin aviso, nada
        assertEquals(null, withEta(15).suggestedLate(now)) // llega a tiempo
        assertEquals(10, withEta(22).suggestedLate(now)) // 7 min tarde → 10
        assertEquals(20, withEta(28).suggestedLate(now)) // 13 min tarde → 20
        assertEquals(20, withEta(60).suggestedLate(now)) // más de 20: lo más que se puede avisar
        assertEquals(null, withEta(28).copy(late = LateNotice(now, 20)).suggestedLate(now)) // ya avisó 20
    }
}
