package com.barberia.feature.booking.presentation

import com.barberia.feature.auth.domain.model.SessionState
import com.barberia.feature.auth.domain.model.StaffRole
import com.barberia.feature.auth.domain.testing.FakeSessionRepository
import com.barberia.feature.auth.domain.testing.user
import com.barberia.feature.auth.domain.usecase.ObserveCurrentUserUseCase
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.MonthSales
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.ObserveMonthSalesUseCase
import com.barberia.feature.booking.presentation.sales.SalesIntent
import com.barberia.feature.booking.presentation.sales.SalesViewModel
import com.barberia.feature.catalog.domain.model.Money
import java.time.Clock
import java.time.Instant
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

/** VEN-1: pantalla de ventas y horas pico del dueño. */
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

    private fun vm(role: StaffRole = StaffRole.OWNER) = SalesViewModel(
        ObserveCurrentUserUseCase(FakeSessionRepository(SessionState.SignedIn(user(role).copy(staffTenantId = "t1")))),
        GetBarbershopUseCase(bookings),
        ObserveMonthSalesUseCase(bookings),
        clock
    )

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
        assertTrue(s.noAccess)
        assertEquals(MonthSales.EMPTY, s.sales)
    }
}
