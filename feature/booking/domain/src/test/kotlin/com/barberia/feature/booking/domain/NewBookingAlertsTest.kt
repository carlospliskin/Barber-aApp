package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.testing.FakeStaffAlertStore
import com.barberia.feature.booking.domain.usecase.CheckNewBookingsUseCase
import com.barberia.feature.catalog.domain.model.Money
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** NT-1: el dueño y el barbero se enteran de las citas que reservan los clientes (sin servidor, revisando cada 15 min). */
class NewBookingAlertsTest {
    private val now = Instant.parse("2026-12-08T16:00:00Z")
    private val clock = Clock.fixed(now, ZoneId.of("UTC"))
    private val repo = FakeBookingRepository()
    private val store = FakeStaffAlertStore()
    private val check = CheckNewBookingsUseCase(repo, store, clock)

    private fun appt(id: String, barber: String = "b1", client: String? = "cli", startMinute: Int = 720) = Appointment(
        id, "t1", client, "Ana", barber, "Luis", "s1", "Corte", Money(15_000), LocalDate.of(2026, 12, 8), startMinute, startMinute + 30,
        AppointmentStatus.BOOKED, now.plus(Duration.ofHours(2)).plus(Duration.ofMinutes(startMinute.toLong()))
    )

    private fun ids(r: AppResult<*, List<Appointment>>) = (r as AppResult.Success).value.map { it.id }

    @Test fun `NT-1 la primera vez solo marca desde cuando (no avisa lo viejo)`() = runTest {
        repo.book(appt("viejo"))
        assertEquals(emptyList<String>(), ids(check("t1", null)))
        assertEquals(now, store.since)
    }

    @Test fun `NT-1 avisa una sola vez cada cita nueva de cliente`() = runTest {
        check("t1", null)
        repo.book(appt("a1"))
        assertEquals(listOf("a1"), ids(check("t1", null)))
        assertEquals(emptyList<String>(), ids(check("t1", null)))
    }

    @Test fun `NT-1 no avisa lo que agendo el personal (sin cuenta) ni lo de otro barbero`() = runTest {
        check("t1", "b1")
        repo.book(appt("mostrador", client = null, startMinute = 600))
        repo.book(appt("otro", barber = "b2", startMinute = 660))
        repo.book(appt("mio", startMinute = 780))
        assertEquals(listOf("mio"), ids(check("t1", "b1")))
    }
}
