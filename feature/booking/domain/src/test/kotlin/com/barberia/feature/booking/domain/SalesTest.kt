package com.barberia.feature.booking.domain

import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.BookedExtra
import com.barberia.feature.booking.domain.model.MonthSales
import com.barberia.feature.booking.domain.model.MonthSales.Companion.plus
import com.barberia.feature.booking.domain.model.SalesLine
import com.barberia.feature.booking.domain.model.WeekHour
import com.barberia.feature.booking.domain.model.salesDelta
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.MarkCompletedUseCase
import com.barberia.feature.booking.domain.usecase.MarkNoShowUseCase
import com.barberia.feature.booking.domain.usecase.ObserveMonthSalesUseCase
import com.barberia.feature.catalog.domain.model.Money
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** VT-1: ventas del mes y horas pico, sumadas al marcar (1 documento por mes: 1 lectura para verlas). */
class SalesTest {
    private val monday = LocalDate.of(2026, 11, 16)

    private fun appt(status: AppointmentStatus = AppointmentStatus.BOOKED, start: Int = 630, cents: Long = 15_000, barber: String = "b1") =
        Appointment(
            "a1", "t1", null, "Ana", barber, if (barber == "b1") "Luis" else "Pepe", "s1", "Corte", Money(cents), monday, start,
            start + 30, status, Instant.parse("2026-11-16T16:30:00Z")
        )

    @Test fun `atender suma una venta con su servicio, barbero, dia y hora`() {
        val d = salesDelta(appt(), to = AppointmentStatus.COMPLETED)!!
        assertEquals(YearMonth.of(2026, 11), d.month)
        assertEquals(1, d.completed)
        assertEquals(0, d.noShows)
        assertEquals(15_000L, d.cents)
        assertEquals(WeekHour(DayOfWeek.MONDAY, 10), d.hour)
        assertEquals(16, d.day)
    }

    @Test fun `deshacer una atendida la resta`() {
        val d = salesDelta(appt(AppointmentStatus.COMPLETED), to = AppointmentStatus.BOOKED)!!
        assertEquals(-1, d.completed)
        assertEquals(-15_000L, d.cents)
    }

    @Test fun `no llego cuenta aparte y no suma dinero`() {
        val d = salesDelta(appt(), to = AppointmentStatus.NO_SHOW)!!
        assertEquals(0, d.completed)
        assertEquals(1, d.noShows)
        assertEquals(0L, d.cents)
        assertEquals(-1, salesDelta(appt(AppointmentStatus.NO_SHOW), to = AppointmentStatus.BOOKED)!!.noShows)
    }

    @Test fun `VT-4 los extras de la cita se cuentan aparte (y tambien dentro del total)`() {
        val a = appt(cents = 20_000).copy(extras = listOf(BookedExtra("Cera", Money(3_000)), BookedExtra("Masaje", Money(2_000))))
        val d = salesDelta(a, to = AppointmentStatus.COMPLETED)!!
        assertEquals(20_000L, d.cents)
        assertEquals(5_000L, d.extrasCents)
        assertEquals(-5_000L, salesDelta(a.copy(status = AppointmentStatus.COMPLETED), to = AppointmentStatus.BOOKED)!!.extrasCents)
        assertEquals(0L, salesDelta(a, to = AppointmentStatus.NO_SHOW)!!.extrasCents)
        val m = MonthSales.EMPTY.plus(d)
        assertEquals(Money(5_000), m.extras)
        assertEquals(Money(15_000), m.servicesOnly)
    }

    @Test fun `cancelar no cambia las ventas`() {
        assertNull(salesDelta(appt(), to = AppointmentStatus.CANCELLED))
    }

    @Test fun `el resumen ordena por lo que mas vende y encuentra la hora pico`() {
        val m = MonthSales.EMPTY.copy(
            completed = 4,
            revenue = Money(50_000),
            services = listOf(SalesLine("s2", "Barba", 1, Money(10_000)), SalesLine("s1", "Corte", 3, Money(40_000))),
            hours = mapOf(WeekHour(DayOfWeek.SATURDAY, 11) to 3, WeekHour(DayOfWeek.MONDAY, 10) to 1)
        )
        assertEquals("s1", m.topServices.first().id)
        assertEquals(Money(12_500), m.averageTicket)
        assertEquals(WeekHour(DayOfWeek.SATURDAY, 11), m.peak)
        assertEquals(Money(0), MonthSales.EMPTY.averageTicket)
        assertNull(MonthSales.EMPTY.peak)
    }

    @Test fun `marcar atendida y no llego actualiza las ventas del mes`() = runTest {
        val repo = FakeBookingRepository()
        val a = appt()
        val clock = Clock.fixed(Instant.parse("2026-11-16T18:00:00Z"), ZoneId.of("UTC"))
        MarkCompletedUseCase(repo, clock)(a)
        MarkNoShowUseCase(repo, clock)(a.copy(id = "a2", barberId = "b2", barberName = "Pepe"))
        val m = ObserveMonthSalesUseCase(repo)("t1", YearMonth.of(2026, 11)).first()
        assertEquals(1, m.completed)
        assertEquals(1, m.noShows)
        assertEquals(Money(15_000), m.revenue)
        assertEquals(listOf(SalesLine("b1", "Luis", 1, Money(15_000))), m.barbers)
        assertEquals(1, m.days.size) // un solo día con venta: el 16
        assertEquals(Money(15_000), m.days[16])
    }
}
