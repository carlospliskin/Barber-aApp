package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.BookingPolicy
import com.barberia.feature.booking.domain.model.BookingRequest
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.BookAppointmentUseCase
import com.barberia.feature.booking.domain.usecase.RescheduleAppointmentUseCase
import com.barberia.feature.catalog.domain.model.Barber
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.model.Service
import com.barberia.feature.catalog.domain.model.TimeRange
import com.barberia.feature.catalog.domain.model.WeeklySchedule
import com.barberia.feature.catalog.domain.testing.FakeCatalogRepository
import java.time.Clock
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** N4: cambiar la hora en un paso: primero se aparta la nueva y luego se cancela la anterior. */
class RescheduleTest {
    private val zone = ZoneId.of("America/Mexico_City")
    private val clock = Clock.fixed(Instant.parse("2026-11-16T14:00:00Z"), ZoneId.of("UTC")) // lunes 08:00 CDMX
    private val monday = LocalDate.of(2026, 11, 16)
    private val policy = BookingPolicy(maxActivePerClient = 2, cancelHoursBefore = 2)
    private val luis = Barber("b1", "Luis", schedule = WeeklySchedule(mapOf(DayOfWeek.MONDAY to listOf(TimeRange.of("10:00", "14:00")))))
    private val catalog = FakeCatalogRepository(Catalog(listOf(Service("s1", "Corte", 30, Money(15_000))), listOf(luis), 1))
    private val bookings = FakeBookingRepository()
    private val book = BookAppointmentUseCase(catalog, bookings, policy, clock) { "cita-${bookings.created.size + 1}" }
    private fun request(start: String) = BookingRequest("t1", zone, "cliente-1", "Ana", "b1", "s1", monday, TimeRange.parse(start))
    private fun reschedule(c: Clock = clock) = RescheduleAppointmentUseCase(book, bookings, policy, c)

    @Test fun `N4 cambia la hora y la anterior queda cancelada y libre`() = runTest {
        val old = (book(request("11:00")) as AppResult.Success).value
        val new = (reschedule()(old, request("12:00")) as AppResult.Success).value
        assertEquals(TimeRange.parse("12:00"), new.startMinute)
        assertEquals(AppointmentStatus.CANCELLED, bookings.created.first { it.id == old.id }.status)
        assertTrue(bookings.day("b1", monday).keys.none { it in old.slots })
    }

    @Test fun `N4 con el maximo de citas activas si puede cambiar una`() = runTest {
        book(request("10:00"))
        val old = (book(request("11:00")) as AppResult.Success).value
        assertTrue(reschedule()(old, request("13:00")) is AppResult.Success)
    }

    @Test fun `N4 respeta la regla de 2 horas`() = runTest {
        val old = (book(request("10:00")) as AppResult.Success).value
        val late = Clock.offset(clock, Duration.ofMinutes(1))
        assertEquals(AppResult.Failure(BookingFailure.CancelTooLate), reschedule(late)(old, request("12:00")))
        assertEquals(1, bookings.created.size) // no apartó la nueva
    }

    @Test fun `N4 si la nueva hora ya no esta, la anterior sigue igual`() = runTest {
        val old = (book(request("11:00")) as AppResult.Success).value
        assertEquals(AppResult.Failure(BookingFailure.SlotUnavailable), reschedule()(old, request("15:00")))
        assertEquals(AppointmentStatus.BOOKED, bookings.created.single().status)
    }

    @Test fun `N4 solo quien reservo la cambia`() = runTest {
        val old = (book(request("11:00")) as AppResult.Success).value
        assertEquals(AppResult.Failure(BookingFailure.NotYours), reschedule()(old, request("12:00").copy(clientUid = "intruso")))
    }
}
