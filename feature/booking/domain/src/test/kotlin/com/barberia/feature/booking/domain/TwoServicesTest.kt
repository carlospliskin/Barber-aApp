package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.BookingPolicy
import com.barberia.feature.booking.domain.model.BookingRequest
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.BookAppointmentUseCase
import com.barberia.feature.booking.domain.usecase.GetAvailableSlotsUseCase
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
import org.junit.Test

/** SRV-2: el catálogo tiene n servicios; una cita lleva 1 o 2 (corte + barba): se suman tiempo y precio. */
class TwoServicesTest {
    private val zone = ZoneId.of("America/Mexico_City")
    private val clock = Clock.fixed(Instant.parse("2026-11-16T14:00:00Z"), ZoneId.of("UTC")) // lunes 08:00 CDMX
    private val monday = LocalDate.of(2026, 11, 16)
    private val policy = BookingPolicy(maxActivePerClient = 2, cancelHoursBefore = 2)

    // Luis trabaja 10:00–11:30
    private val luis = Barber("b1", "Luis", schedule = WeeklySchedule(mapOf(DayOfWeek.MONDAY to listOf(TimeRange.of("10:00", "11:30")))))
    private val corte = Service("s1", "Corte", 30, Money(15_000))
    private val barba = Service("s2", "Barba", 30, Money(10_000))
    private val off = Service("s3", "Tinte", 60, Money(30_000), active = false)
    private val catalog = FakeCatalogRepository(Catalog(listOf(corte, barba, off), listOf(luis), 1))
    private val bookings = FakeBookingRepository()
    private val book = BookAppointmentUseCase(catalog, bookings, policy, clock) { "cita-${bookings.created.size + 1}" }
    private fun request(second: String?, start: String = "10:00") =
        BookingRequest("t1", zone, "cli", "Ana", "b1", "s1", monday, TimeRange.parse(start), secondServiceId = second)

    @Test fun `corte y barba en una cita suma tiempo y precio y guarda los dos`() = runTest {
        val a = (book(request("s2")) as AppResult.Success).value
        assertEquals("Corte + Barba", a.serviceName)
        assertEquals(listOf("s1", "s2"), a.serviceIds)
        assertEquals("s1", a.serviceId)
        assertEquals(10 * 60 + 60, a.endMinute)
        assertEquals(Money(25_000), a.price)
        assertEquals("s2", com.barberia.feature.booking.domain.model.LastVisit.of(a).secondServiceId) // «Reservar lo mismo»
    }

    @Test fun `con un solo servicio no cambia nada`() = runTest {
        val a = (book(request(null)) as AppResult.Success).value
        assertEquals("Corte", a.serviceName)
        assertEquals(emptyList<String>(), a.serviceIds)
        // el mismo dos veces cuenta como uno
        val b = (book(request("s1", "11:00")) as AppResult.Success).value
        assertEquals("Corte", b.serviceName)
    }

    @Test fun `el segundo servicio debe existir y estar activo`() = runTest {
        assertEquals(AppResult.Failure(BookingFailure.ServiceUnavailable), book(request("s3")))
        assertEquals(AppResult.Failure(BookingFailure.ServiceUnavailable), book(request("nada")))
    }

    @Test fun `las horas libres cuentan los dos servicios`() = runTest {
        val slots = GetAvailableSlotsUseCase(catalog, bookings, policy, clock)
        val one = (slots("t1", zone, "b1", "s1", monday) as AppResult.Success).value
        val two = (slots("t1", zone, "b1", "s1", monday, secondServiceId = "s2") as AppResult.Success).value
        assertEquals(TimeRange.parse("11:00"), one.last()) // 30 min: hasta 11:00
        assertEquals(TimeRange.parse("10:30"), two.last()) // 60 min: hasta 10:30
    }

    @Test fun `mover una cita de dos servicios conserva los dos, su tiempo y su precio`() = runTest {
        val a = (book(request("s2")) as AppResult.Success).value
        val move = com.barberia.feature.booking.domain.usecase.MoveAppointmentUseCase(catalog, bookings, policy, clock) { "m1" }
        val moved = (
            move(
                a,
                com.barberia.feature.booking.domain.usecase.MoveRequest(monday, "b1", "s1", TimeRange.parse("10:30"), zone)
            ) as AppResult.Success
            ).value
        assertEquals("Corte + Barba", moved.serviceName)
        assertEquals(listOf("s1", "s2"), moved.serviceIds)
        assertEquals(Money(25_000), moved.price)
        assertEquals(TimeRange.parse("10:30") + 60, moved.endMinute)
        // cambiar a otro servicio deja uno solo
        val other = (
            move(
                moved,
                com.barberia.feature.booking.domain.usecase.MoveRequest(monday, "b1", "s2", TimeRange.parse("10:00"), zone)
            ) as AppResult.Success
            ).value
        assertEquals("Barba", other.serviceName)
        assertEquals(emptyList<String>(), other.serviceIds)
        assertEquals(Money(10_000), other.price)
    }

    @Test fun `en ventas la cita de dos servicios cuenta en su propia linea`() = runTest {
        val a = (book(request("s2")) as AppResult.Success).value
        val d = com.barberia.feature.booking.domain.model.salesDelta(
            a,
            com.barberia.feature.booking.domain.model.AppointmentStatus.COMPLETED
        )!!
        assertEquals("s1+s2", d.serviceId)
        assertEquals("Corte + Barba", d.serviceName)
        val solo = (book(request(null, "11:00")) as AppResult.Success).value
        assertEquals(
            "s1",
            com.barberia.feature.booking.domain.model.salesDelta(
                solo,
                com.barberia.feature.booking.domain.model.AppointmentStatus.COMPLETED
            )!!.serviceId
        )
    }
}
