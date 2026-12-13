package com.barberia.feature.shop.presentation

import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.StaffRole
import com.barberia.core.session.testing.FakeUserSession
import com.barberia.core.session.testing.user
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.CounterSale
import com.barberia.feature.booking.domain.model.MonthSales
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.ObserveMonthSalesUseCase
import com.barberia.feature.booking.domain.usecase.SellAtCounterUseCase
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.Extra
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.testing.FakeCatalogRepository
import com.barberia.feature.catalog.domain.usecase.ObserveCatalogUseCase
import com.barberia.feature.shop.presentation.sales.CounterForm
import com.barberia.feature.shop.presentation.sales.SalesIntent
import com.barberia.feature.shop.presentation.sales.SalesViewModel
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** VT-1: pantalla de ventas y horas pico del dueño. */
@OptIn(ExperimentalCoroutinesApi::class)
class SalesPresentationTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    // 1 de diciembre 03:00 UTC = 30 de noviembre 21:00 en CDMX: el mes de la barbería es noviembre.
    private val clock = Clock.fixed(Instant.parse("2026-12-01T03:00:00Z"), ZoneId.of("UTC"))
    private val nov = YearMonth.of(2026, 11)
    private val bookings = FakeBookingRepository().apply {
        barbershops["t1"] = Barbershop("t1", "Gold", ZoneId.of("America/Mexico_City"), null)
        sales.value = mapOf(
            ("t1" to nov) to MonthSales.EMPTY.copy(completed = 2, revenue = Money(30_000)),
            ("t1" to nov.minusMonths(1)) to MonthSales.EMPTY.copy(completed = 1, revenue = Money(10_000))
        )
    }

    private val wax = Extra("p1", "Cera", Money(12_000))
    private val gel = Extra("p2", "Gel", Money(8_000))
    private val catalog = FakeCatalogRepository(
        Catalog.empty().copy(
            extras = listOf(wax, gel, Extra("x1", "Masaje", Money(5_000), minutes = 15), Extra("p3", "Aceite", Money(1), active = false))
        )
    )

    private fun vm(role: StaffRole = StaffRole.OWNER, clock: Clock = this.clock) = SalesViewModel(
        ObserveSessionUserUseCase(FakeUserSession(user(role).copy(staffTenantId = "t1"))),
        GetBarbershopUseCase(bookings),
        ObserveMonthSalesUseCase(bookings),
        ObserveCatalogUseCase(catalog),
        SellAtCounterUseCase(bookings, clock),
        com.barberia.feature.booking.domain.usecase.UndoCounterSaleUseCase(bookings, clock),
        com.barberia.feature.booking.domain.usecase.ObserveDayCounterSalesUseCase(bookings),
        clock,
        com.barberia.feature.booking.domain.usecase.PublishPopularStyleUseCase(bookings),
        com.barberia.feature.booking.domain.usecase.ObserveAgendaUseCase(bookings),
        com.barberia.feature.booking.domain.usecase.ObserveInventoryUseCase(bookings),
        com.barberia.feature.booking.domain.usecase.GetBarberRatingsUseCase(bookings)
    )

    @Test fun `RATE-2 el duenio ve las estrellas de cada barbero activo y el barbero no`() = kotlinx.coroutines.runBlocking {
        val luis = com.barberia.feature.catalog.domain.model.Barber("b1", "Luis")
        val leo = com.barberia.feature.catalog.domain.model.Barber("b2", "Leo")
        catalog.stored.value = Catalog.empty().copy(
            barbers = listOf(luis, leo, com.barberia.feature.catalog.domain.model.Barber("b3", "Ido", active = false))
        )
        val day = LocalDate.of(2026, 11, 20)
        listOf(Triple(5, "a1", 600), Triple(4, "a2", 660)).forEach { (stars, id, start) ->
            bookings.book(
                com.barberia.feature.booking.domain.model.Appointment(
                    id, "t1", "c", "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), day, start, start + 30,
                    com.barberia.feature.booking.domain.model.AppointmentStatus.COMPLETED, Instant.parse("2026-11-20T16:00:00Z"),
                    rating = stars
                )
            )
        }
        val owner = vm().state.value.ratings
        assertEquals(listOf("Luis", "Leo"), owner.map { it.first })
        assertEquals(com.barberia.feature.booking.domain.model.BarberRating(4.5, 2), owner[0].second)
        assertEquals(com.barberia.feature.booking.domain.model.BarberRating.NONE, owner[1].second)
        assertTrue(vm(StaffRole.BARBER).state.value.ratings.isEmpty())
    }

    @Test fun `INV-1 al vender se ven las piezas que quedan y bajan con la venta`() = kotlinx.coroutines.runBlocking {
        bookings.setStock("t1", "p2", 5)
        val vm = vm()
        assertEquals(5, vm.state.value.inventory.count("p2"))
        assertEquals(null, vm.state.value.inventory.count("p1"))
        vm.onIntent(SalesIntent.OpenCounterSale)
        vm.onIntent(SalesIntent.CounterProductSelected("p2"))
        vm.onIntent(SalesIntent.CounterQuantityChanged(+1))
        vm.onIntent(SalesIntent.ConfirmCounterSale)
        assertEquals(3, vm.state.value.inventory.count("p2"))
    }

    @Test fun `PROP-1-b el duenio ve el cierre de hoy con lo cobrado y las propinas`() = kotlinx.coroutines.runBlocking {
        val today = LocalDate.of(2026, 11, 30) // hoy en la barbería (CDMX)
        bookings.book(
            com.barberia.feature.booking.domain.model.Appointment(
                "a1", "t1", "c", "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), today, 600, 630,
                com.barberia.feature.booking.domain.model.AppointmentStatus.COMPLETED, Instant.parse("2026-11-30T16:00:00Z"),
                tip = Money(5_000)
            )
        )
        val close = vm().state.value.dayClose
        assertEquals(1, close.completed)
        assertEquals(Money(15_000), close.charged)
        assertEquals(Money(5_000), close.tips)
    }

    @Test fun `PROP-1-b el barbero no ve el cierre`() {
        assertTrue(vm(StaffRole.BARBER).state.value.dayClose.isEmpty)
    }

    @Test fun `SUG-1-b el duenio publica el estilo mas pedido del mes actual, una vez y solo si cambio`() {
        val popular = com.barberia.feature.booking.domain.model.PopularStyle("s1", "Mid fade")
        bookings.sales.value =
            bookings.sales.value + (("t1" to nov) to MonthSales.EMPTY.copy(styles = mapOf("s1" to mapOf("Mid fade" to 3))))
        val vm = vm()
        assertEquals(popular, bookings.barbershops.getValue("t1").popular)
        assertEquals(1, bookings.popularWrites)
        vm.onIntent(SalesIntent.PreviousMonth) // un mes viejo no se publica
        vm.onIntent(SalesIntent.NextMonth)
        assertEquals(1, bookings.popularWrites)
    }

    @Test fun `SUG-1-b un barbero no publica nada`() {
        bookings.sales.value =
            bookings.sales.value + (("t1" to nov) to MonthSales.EMPTY.copy(styles = mapOf("s1" to mapOf("Mid fade" to 3))))
        vm(StaffRole.BARBER)
        assertEquals(0, bookings.popularWrites)
    }

    @Test fun `abre en el mes actual de la barberia con sus ventas`() {
        val s = vm().state.value
        assertEquals(nov, s.month)
        assertEquals(Money(30_000), s.sales.revenue)
        assertEquals(false, s.canGoNext)
    }

    @Test fun `se puede ver el mes anterior y volver, pero no meses futuros`() {
        val vm = vm()
        vm.onIntent(SalesIntent.NextMonth)
        assertEquals(nov, vm.state.value.month)
        vm.onIntent(SalesIntent.PreviousMonth)
        assertEquals(nov.minusMonths(1), vm.state.value.month)
        assertEquals(Money(10_000), vm.state.value.sales.revenue)
        assertTrue(vm.state.value.canGoNext)
        vm.onIntent(SalesIntent.NextMonth)
        assertEquals(Money(30_000), vm.state.value.sales.revenue)
    }

    @Test fun `un barbero no ve las ventas de la barberia`() {
        val s = vm(StaffRole.BARBER).state.value
        // PRD-2-b: solo vende en mostrador; el resumen del mes es del dueño.
        assertTrue(s.sellOnly)
        assertEquals(MonthSales.EMPTY, s.sales)
        assertEquals(null, s.month)
    }

    @Test fun `PRD-2-b el barbero vende en mostrador y puede deshacer su venta`() {
        val vm = vm(StaffRole.BARBER)
        assertEquals(listOf(wax, gel), vm.state.value.products)
        vm.onIntent(SalesIntent.OpenCounterSale)
        vm.onIntent(SalesIntent.ConfirmCounterSale)
        val sold = vm.state.value.sold!!
        assertEquals("uid-1", sold.soldBy)
        assertEquals(listOf(sold.copy(id = "")), bookings.counterSales)
        vm.onIntent(SalesIntent.UndoSold)
        assertEquals(listOf(sold), bookings.undoneSales)
        assertEquals(sold, vm.state.value.undone)
        // Nunca ve el resumen, ni después de vender.
        assertEquals(MonthSales.EMPTY, vm.state.value.sales)
    }

    @Test fun `PRD-2 vender en mostrador ofrece solo productos activos y empieza con el primero`() {
        val vm = vm()
        assertEquals(listOf(wax, gel), vm.state.value.products)
        vm.onIntent(SalesIntent.OpenCounterSale)
        assertEquals(CounterForm(productId = "p1", quantity = 1), vm.state.value.counter)
    }

    @Test fun `PRD-2 elegir producto y cantidad, vender y que se sume al mes`() {
        val vm = vm()
        vm.onIntent(SalesIntent.OpenCounterSale)
        vm.onIntent(SalesIntent.CounterProductSelected("p2"))
        vm.onIntent(SalesIntent.CounterQuantityChanged(+1))
        vm.onIntent(SalesIntent.CounterQuantityChanged(+1))
        vm.onIntent(SalesIntent.ConfirmCounterSale)
        val sale = CounterSale("t1", "p2", "Gel", Money(8_000), 3, LocalDate.of(2026, 11, 30), "uid-1", soldAt = clock.instant())
        assertEquals(listOf(sale), bookings.counterSales)
        assertEquals(null, vm.state.value.counter)
        assertEquals(sale.copy(id = "v1"), vm.state.value.sold)
        assertEquals(Money(54_000), vm.state.value.sales.revenue)
        assertEquals(1, vm.state.value.sales.counterSales)
    }

    @Test fun `PRD-2 la cantidad va de 1 a 99`() {
        val vm = vm()
        vm.onIntent(SalesIntent.OpenCounterSale)
        vm.onIntent(SalesIntent.CounterQuantityChanged(-1))
        assertEquals(1, vm.state.value.counter?.quantity)
        repeat(120) { vm.onIntent(SalesIntent.CounterQuantityChanged(+1)) }
        assertEquals(99, vm.state.value.counter?.quantity)
    }

    @Test fun `PRD-2 si falla se queda abierto con el motivo y no se suma`() {
        bookings.counterFailure = BookingFailure.NoConnection
        val vm = vm()
        vm.onIntent(SalesIntent.OpenCounterSale)
        vm.onIntent(SalesIntent.ConfirmCounterSale)
        assertEquals(CounterForm(productId = "p1", quantity = 1, failure = BookingFailure.NoConnection), vm.state.value.counter)
        assertEquals(Money(30_000), vm.state.value.sales.revenue)
    }

    @Test fun `PRD-2 cerrar el aviso o el dialogo`() {
        val vm = vm()
        vm.onIntent(SalesIntent.OpenCounterSale)
        vm.onIntent(SalesIntent.DismissCounterSale)
        assertEquals(null, vm.state.value.counter)
        vm.onIntent(SalesIntent.OpenCounterSale)
        vm.onIntent(SalesIntent.ConfirmCounterSale)
        vm.onIntent(SalesIntent.DismissSold)
        assertEquals(null, vm.state.value.sold)
    }

    @Test fun `PRD-2-c deshacer la venta recien hecha la resta del mes`() {
        val vm = vm()
        vm.onIntent(SalesIntent.OpenCounterSale)
        vm.onIntent(SalesIntent.ConfirmCounterSale)
        val before = vm.state.value.sales.revenue
        val sold = vm.state.value.sold!!
        vm.onIntent(SalesIntent.UndoSold)
        assertEquals(listOf(sold), bookings.undoneSales)
        assertEquals(null, vm.state.value.sold)
        assertEquals(sold, vm.state.value.undone)
        assertEquals(Money(before.cents - sold.total.cents), vm.state.value.sales.revenue)
        assertEquals(0, vm.state.value.sales.counterSales)
        vm.onIntent(SalesIntent.DismissSold)
        assertEquals(null, vm.state.value.undone)
    }

    @Test fun `PRD-2-c si no se pudo deshacer sigue el aviso y dice por que`() {
        val vm = vm()
        vm.onIntent(SalesIntent.OpenCounterSale)
        vm.onIntent(SalesIntent.ConfirmCounterSale)
        bookings.counterFailure = BookingFailure.NoConnection
        vm.onIntent(SalesIntent.UndoSold)
        assertEquals("v1", vm.state.value.sold?.id)
        assertEquals(BookingFailure.NoConnection, vm.state.value.failure)
        assertEquals(false, vm.state.value.undoing)
    }

    /** Avanza un minuto cada vez que se le pregunta la hora: cada venta tiene la suya. */
    private class TickingClock(private var now: Instant) : Clock() {
        override fun getZone(): ZoneId = ZoneId.of("UTC")
        override fun withZone(zone: ZoneId): Clock = Clock.fixed(now, zone)
        override fun instant(): Instant = now.also { now = now.plusSeconds(60) }
    }

    @Test fun `PRD-2-d el dueno ve las ventas de mostrador de hoy y deshace una anterior`() {
        val vm = vm(clock = TickingClock(clock.instant()))
        repeat(2) {
            vm.onIntent(SalesIntent.OpenCounterSale)
            vm.onIntent(SalesIntent.ConfirmCounterSale)
        }
        assertEquals(listOf("v2", "v1"), vm.state.value.today.map { it.id })
        val before = vm.state.value.sales.revenue
        vm.onIntent(SalesIntent.UndoSale("v1"))
        assertEquals(listOf("v1"), bookings.undoneSales.map { it.id })
        assertEquals(listOf(false, true), vm.state.value.today.map { it.undone })
        assertEquals(Money(before.cents - 12_000), vm.state.value.sales.revenue)
        // Una deshecha no se vuelve a deshacer.
        vm.onIntent(SalesIntent.UndoSale("v1"))
        assertEquals(1, bookings.undoneSales.size)
    }

    @Test fun `PRD-2-d el barbero no lista las ventas del dia (las reglas solo dejan al dueno)`() {
        val vm = vm(StaffRole.BARBER)
        vm.onIntent(SalesIntent.OpenCounterSale)
        vm.onIntent(SalesIntent.ConfirmCounterSale)
        assertEquals(emptyList<CounterSale>(), vm.state.value.today)
    }
}
