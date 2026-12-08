package com.barberia.feature.booking.domain.usecase

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.BookingResult
import com.barberia.feature.booking.domain.model.ShopLocation
import com.barberia.feature.booking.domain.repository.BookingRepository

/** LOC-1: el dueño guarda dónde está su barbería; si no cambió, no se escribe (Spark). */
class ChangeShopLocationUseCase(private val bookings: BookingRepository) {
    suspend operator fun invoke(tenantId: String, location: ShopLocation): BookingResult<Unit> {
        val wanted = location.normalized()
        if (!wanted.isValid) return AppResult.Failure(BookingFailure.InvalidLocation)
        val current = when (val r = bookings.barbershop(tenantId)) {
            is AppResult.Success -> r.value ?: return AppResult.Failure(BookingFailure.NotYours)
            is AppResult.Failure -> return r
        }.location
        return if (current == wanted) AppResult.Success(Unit) else bookings.updateLocation(tenantId, wanted)
    }
}
