package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.CounterSale
import com.barberia.feature.booking.domain.model.MonthSales
import com.barberia.feature.booking.domain.model.MonthSales.Companion.plus
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.ObserveMonthSalesUseCase
import com.barberia.feature.booking.domain.usecase.SellAtCounterUseCase
import com.barberia.feature.catalog.domain.model.Extra
import com.barberia.feature.catalog.domain.model.Money
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** PRD-2: vender un producto sin cita (venta de mostrador) y que sume a Ventas. */
class CounterSaleTest {
    // 1 de diciembre 03:00 UTC = 30 de noviembre 21:00 en CDMX: la venta es del 30 de noviembre.
    private val clock = Clock.fixed(Instant.parse("2026-12-01T03:00:00Z"), ZoneId.of("UTC"))
    private val cdmx = ZoneId.of("America/Mexico_City")
    private val wax = Extra("p1", "Cera", Money(12_000))
    private val bookings = FakeBookingRepository()
    private val sell = SellAtCounterUseCase(bookings, clock)

    @Test fun `vender guarda la venta con el dia de la barberia y quien la vendio`() = runTest {
        val r = sell("t1", "ana", wax, quantity = 2, zone = cdmx)
        val sale = CounterSale("t1", "p1", "Cera", Money(12_000), 2, LocalDate.of(2026, 11, 30), "ana")
        // PRD-2-c: vuelve con su id y la hora (para poder deshacerla).
        assertEquals(AppResult.Success(sale.copy(id = "v1", soldAt = clock.instant())), r)
        assertEquals(listOf(sale.copy(soldAt = clock.instant())), bookings.counterSales)
        assertEquals(Money(24_000), sale.total)
    }

    @Test fun `la venta suma al mes como mostrador, no como cita atendida`() = runTest {
        sell("t1", "ana", wax, quantity = 2, zone = cdmx)
        val s = ObserveMonthSalesUseCase(bookings)("t1", YearMonth.of(2026, 11)).first()
        assertEquals(Money(24_000), s.revenue)
        assertEquals(Money(24_000), s.counter)
        assertEquals(1, s.counterSales)
        assertEquals(0, s.completed)
        assertEquals(mapOf(30 to Money(24_000)), s.days)
    }

    @Test fun `el ticket promedio y lo de servicios no cuentan el mostrador`() {
        val sale = CounterSale("t1", "p1", "Cera", Money(10_000), 1, LocalDate.of(2026, 11, 30), "ana")
        val s = MonthSales.EMPTY.copy(completed = 2, revenue = Money(30_000)).plus(sale)
        assertEquals(Money(40_000), s.revenue)
        assertEquals(Money(15_000), s.averageTicket)
        assertEquals(Money(30_000), s.servicesOnly)
    }

    @Test fun `no se vende un servicio, un producto apagado ni cantidades sin sentido`() = runTest {
        assertEquals(AppResult.Failure(BookingFailure.ExtraUnavailable), sell("t1", "ana", wax.copy(minutes = 15), 1, cdmx))
        assertEquals(AppResult.Failure(BookingFailure.ExtraUnavailable), sell("t1", "ana", wax.copy(active = false), 1, cdmx))
        assertEquals(AppResult.Failure(BookingFailure.InvalidQuantity), sell("t1", "ana", wax, 0, cdmx))
        assertEquals(AppResult.Failure(BookingFailure.InvalidQuantity), sell("t1", "ana", wax, 100, cdmx))
        // Más de $100,000 en una venta: lo rechazarían las reglas.
        assertEquals(AppResult.Failure(BookingFailure.InvalidQuantity), sell("t1", "ana", wax.copy(price = Money(9_000_000)), 2, cdmx))
        assertTrue(bookings.counterSales.isEmpty())
    }

    // ── PRD-2-c: deshacer una venta de mostrador ─────────────────────────────
    private fun undoAt(minutesLater: Long) = com.barberia.feature.booking.domain.usecase.UndoCounterSaleUseCase(
        bookings,
        Clock.fixed(clock.instant().plusSeconds(minutesLater * 60), ZoneId.of("UTC"))
    )

    @Test fun `PRD-2-c deshacer resta la venta del mes`() = runTest {
        val sale = (sell("t1", "luis", wax, quantity = 2, zone = cdmx) as AppResult.Success).value
        assertEquals(AppResult.Success(Unit), undoAt(5)(sale, byOwner = false))
        assertEquals(listOf("v1"), bookings.undoneSales.map { it.id })
        val s = ObserveMonthSalesUseCase(bookings)("t1", YearMonth.of(2026, 11)).first()
        assertEquals(Money(0), s.revenue)
        assertEquals(Money(0), s.counter)
        assertEquals(0, s.counterSales)
        assertEquals(Money(0), s.days[30] ?: Money(0))
    }

    @Test fun `PRD-2-c quien vendio tiene 15 minutos y el duenio siempre`() = runTest {
        val sale = (sell("t1", "luis", wax, quantity = 1, zone = cdmx) as AppResult.Success).value
        assertEquals(AppResult.Failure(BookingFailure.UndoExpired), undoAt(15)(sale, byOwner = false))
        assertEquals(emptyList<CounterSale>(), bookings.undoneSales)
        assertEquals(AppResult.Success(Unit), undoAt(60 * 24)(sale, byOwner = true))
    }

    @Test fun `PRD-2-c una venta sin id no se puede deshacer`() = runTest {
        val sale = CounterSale("t1", "p1", "Cera", Money(12_000), 1, LocalDate.of(2026, 11, 30), "ana")
        assertEquals(AppResult.Failure(BookingFailure.UndoExpired), undoAt(0)(sale, byOwner = true))
    }

    @Test fun `PRD-2-d las ventas de mostrador de un dia, la mas reciente primero y marcando las deshechas`() = runTest {
        val first = (sell("t1", "ana", wax, 1, cdmx) as AppResult.Success).value
        val later = Clock.offset(clock, java.time.Duration.ofMinutes(30))
        val second = (SellAtCounterUseCase(bookings, later)("t1", "ana", wax, 2, cdmx) as AppResult.Success).value
        sell("t2", "ana", wax, 1, cdmx) // otra barbería
        bookings.undoCounterSale(first)
        val day = com.barberia.feature.booking.domain.usecase.ObserveDayCounterSalesUseCase(
            bookings
        )("t1", LocalDate.of(2026, 11, 30)).first()
        assertEquals(listOf(second.id, first.id), day.map { it.id })
        assertEquals(listOf(false, true), day.map { it.undone })
    }
}
