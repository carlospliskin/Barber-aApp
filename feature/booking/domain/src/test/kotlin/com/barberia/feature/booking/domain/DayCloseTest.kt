package com.barberia.feature.booking.domain

import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.CounterSale
import com.barberia.feature.booking.domain.model.DayClose
import com.barberia.feature.catalog.domain.model.Money
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** PROP-1-b: el cierre del día: lo cobrado (citas atendidas + mostrador) y las propinas, por barbero. */
class DayCloseTest {
    private val day = LocalDate.of(2026, 12, 9)

    private fun appt(id: String, barber: String, status: AppointmentStatus, cents: Long, tip: Long? = null) = Appointment(
        id, "t1", "cli", "Ana", barber, "Barbero $barber", "s1", "Corte", Money(cents), day, 600, 630, status,
        Instant.parse("2026-12-09T16:00:00Z"), tip = tip?.let(::Money)
    )

    private fun sale(cents: Long, qty: Int, undone: Boolean = false) = CounterSale(
        "t1",
        "x1",
        "Cera",
        Money(cents),
        qty,
        day,
        "owner",
        undoneAt = if (undone) Instant.EPOCH else null
    )

    @Test fun `suma solo las atendidas, el mostrador que no se deshizo y las propinas aparte`() {
        val close = DayClose.of(
            listOf(
                appt("a1", "b1", AppointmentStatus.COMPLETED, 15_000, tip = 5_000),
                appt("a2", "b1", AppointmentStatus.COMPLETED, 20_000),
                appt("a3", "b2", AppointmentStatus.COMPLETED, 15_000, tip = 2_000),
                appt("a4", "b2", AppointmentStatus.NO_SHOW, 15_000),
                appt("a5", "b2", AppointmentStatus.BOOKED, 15_000)
            ),
            listOf(sale(12_000, 2), sale(12_000, 1, undone = true))
        )
        assertEquals(3, close.completed)
        assertEquals(Money(50_000), close.services)
        assertEquals(Money(24_000), close.counter)
        assertEquals(Money(74_000), close.charged)
        assertEquals(Money(7_000), close.tips)
        assertEquals(1, close.noShows)
        assertEquals(1, close.pending)
        assertEquals(
            listOf(
                DayClose.Barber("b1", "Barbero b1", 2, Money(35_000), Money(5_000)),
                DayClose.Barber("b2", "Barbero b2", 1, Money(15_000), Money(2_000))
            ),
            close.barbers
        )
    }

    @Test fun `sin nada el cierre esta vacio`() {
        val close = DayClose.of(emptyList(), emptyList())
        assertEquals(true, close.isEmpty)
        assertEquals(Money(0), close.charged)
    }
}
