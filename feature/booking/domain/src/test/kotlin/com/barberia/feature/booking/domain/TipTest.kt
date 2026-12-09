package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.MonthSales
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.AddTipUseCase
import com.barberia.feature.catalog.domain.model.Money
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** PROP-1: propina en una cita ya atendida, una vez, y sumada al mes (total y por barbero). */
class TipTest {
    private val bookings = FakeBookingRepository()
    private val addTip = AddTipUseCase(bookings)
    private val day = LocalDate.of(2026, 12, 9)

    private fun appt(status: AppointmentStatus = AppointmentStatus.COMPLETED, tip: Money? = null) = Appointment(
        "a1", "t1", "cli", "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), day, 600, 630, status,
        Instant.parse("2026-12-09T16:00:00Z"), tip = tip
    ).also { runBlocking { bookings.book(it) } }

    @Test fun `la propina se guarda en la cita y se suma al mes por barbero`() = runBlocking {
        val a = appt()
        assertEquals(AppResult.Success(Unit), addTip(a, Money(5_000)))
        assertEquals(Money(5_000), bookings.created.first { it.id == "a1" }.tip)
        val month = bookings.sales.value["t1" to YearMonth.of(2026, 12)] ?: MonthSales.EMPTY
        assertEquals(Money(5_000), month.tips)
        assertEquals(mapOf("b1" to Money(5_000)), month.tipsByBarber)
    }

    @Test fun `solo en una atendida, una vez y entre 1 y 5000 pesos`() = runBlocking {
        assertEquals(AppResult.Failure(BookingFailure.AlreadyClosed), addTip(appt(AppointmentStatus.BOOKED), Money(5_000)))
        assertEquals(AppResult.Failure(BookingFailure.AlreadyClosed), addTip(appt(tip = Money(2_000)), Money(5_000)))
        assertEquals(AppResult.Failure(BookingFailure.InvalidQuantity), addTip(appt(), Money(0)))
        assertEquals(AppResult.Failure(BookingFailure.InvalidQuantity), addTip(appt(), Money(600_000)))
    }

    @Test fun `las propinas por barbero llevan su nombre, de mayor a menor, y con propina ya no se deshace`() {
        val m = MonthSales.EMPTY.copy(
            barbers = listOf(com.barberia.feature.booking.domain.model.SalesLine("b1", "Luis", 3, Money(45_000))),
            tips = Money(7_000),
            tipsByBarber = mapOf("b1" to Money(2_000), "b2" to Money(5_000), "b3" to Money(0))
        )
        assertEquals(listOf("b2" to Money(5_000), "Luis" to Money(2_000)), m.tipRanking.map { it.name to it.revenue })
        val marked = appt().copy(markedAt = Instant.parse("2026-12-09T16:40:00Z"))
        val now = Instant.parse("2026-12-09T16:45:00Z")
        assertEquals(true, marked.canUndo(now))
        assertEquals(false, marked.copy(tip = Money(2_000)).canUndo(now))
    }
}
