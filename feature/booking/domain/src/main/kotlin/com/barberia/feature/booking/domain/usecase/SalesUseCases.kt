package com.barberia.feature.booking.domain.usecase

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.BookingResult
import com.barberia.feature.booking.domain.model.CounterSale
import com.barberia.feature.booking.domain.model.MonthSales
import com.barberia.feature.booking.domain.repository.BookingRepository
import com.barberia.feature.catalog.domain.model.Extra
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** VT-1: ventas y horas pico de un mes (solo el dueño; 1 documento). */
class ObserveMonthSalesUseCase(private val bookings: BookingRepository) {
    operator fun invoke(tenantId: String, month: YearMonth): Flow<MonthSales> = bookings.observeMonthSales(tenantId, month)
}

/**
 * PRD-2: vender un producto sin cita (cera, gel…). Solo productos (extras de 0 min) activos, de 1 a 99 piezas y
 * hasta $100,000 por venta. El día es el de la barbería ([zone]), como las citas.
 */
class SellAtCounterUseCase(private val bookings: BookingRepository, private val clock: Clock) {
    suspend operator fun invoke(tenantId: String, soldBy: String, product: Extra, quantity: Int, zone: ZoneId): BookingResult<CounterSale> {
        if (!product.isProduct || !product.active) return AppResult.Failure(BookingFailure.ExtraUnavailable)
        if (quantity !in 1..CounterSale.MAX_QUANTITY) return AppResult.Failure(BookingFailure.InvalidQuantity)
        val sale = CounterSale(
            tenantId,
            product.id,
            product.name,
            product.price,
            quantity,
            LocalDate.now(clock.withZone(zone)),
            soldBy,
            soldAt = clock.instant()
        )
        if (sale.total.cents > CounterSale.MAX_CENTS) return AppResult.Failure(BookingFailure.InvalidQuantity)
        return when (val r = bookings.sellAtCounter(sale)) {
            is AppResult.Success -> AppResult.Success(sale.copy(id = r.value))
            is AppResult.Failure -> r
        }
    }
}

/** PRD-2-c: deshacer una venta de mostrador hecha por error: quien la vendió en 15 min, el dueño siempre. */
class UndoCounterSaleUseCase(private val bookings: BookingRepository, private val clock: Clock) {
    suspend operator fun invoke(sale: CounterSale, byOwner: Boolean): BookingResult<Unit> {
        if (sale.id.isBlank()) return AppResult.Failure(BookingFailure.UndoExpired)
        val inTime = sale.soldAt?.let { clock.instant().isBefore(it.plus(CounterSale.UNDO_WINDOW)) } ?: false
        if (!byOwner && !inTime) return AppResult.Failure(BookingFailure.UndoExpired)
        return bookings.undoCounterSale(sale)
    }
}

/** PRD-2-d: las ventas de mostrador de un día, la más reciente primero (las deshechas se quedan, marcadas). */
class ObserveDayCounterSalesUseCase(private val bookings: BookingRepository) {
    operator fun invoke(tenantId: String, date: LocalDate): Flow<List<CounterSale>> =
        bookings.observeDayCounterSales(tenantId, date).map { list -> list.sortedByDescending { it.soldAt } }
}
