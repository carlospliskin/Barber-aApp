package com.barberia.feature.booking.domain.usecase

import com.barberia.feature.booking.domain.model.MonthSales
import com.barberia.feature.booking.domain.repository.BookingRepository
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow

/** VEN-1: ventas y horas pico de un mes (solo el dueño; 1 documento). */
class ObserveMonthSalesUseCase(private val bookings: BookingRepository) {
    operator fun invoke(tenantId: String, month: YearMonth): Flow<MonthSales> = bookings.observeMonthSales(tenantId, month)
}
