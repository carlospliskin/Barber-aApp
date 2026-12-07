package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.BookingPolicy
import com.barberia.feature.booking.domain.model.BookingRequest
import com.barberia.feature.booking.domain.model.WalkInRequest
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.BookAppointmentUseCase
import com.barberia.feature.booking.domain.usecase.BookWalkInUseCase
import com.barberia.feature.booking.domain.usecase.GetShopLicenseUseCase
import com.barberia.feature.booking.domain.usecase.ShopLicenseInfo
import com.barberia.feature.catalog.domain.model.Barber
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.model.Service
import com.barberia.feature.catalog.domain.model.TimeRange
import com.barberia.feature.catalog.domain.model.WeeklySchedule
import com.barberia.feature.catalog.domain.testing.FakeCatalogRepository
import com.barberia.feature.license.domain.LicensePlan
import com.barberia.feature.license.domain.LicensePolicy
import com.barberia.feature.license.domain.LicenseState
import com.barberia.feature.license.domain.LicenseStatus
import com.barberia.feature.license.domain.ShopLicense
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bloque 10: con la prueba o el plan vencidos, o suspendida, no se crean citas nuevas (ni del cliente ni del personal). */
class LicenseBookingTest {
    private val zone = ZoneId.of("America/Mexico_City")
    private val monday = LocalDate.of(2026, 11, 16)
    private val clock = Clock.fixed(monday.atTime(8, 0).atZone(zone).toInstant(), ZoneId.of("UTC"))
    private val luis = Barber("b1", "Luis", schedule = WeeklySchedule(mapOf(DayOfWeek.MONDAY to listOf(TimeRange.of("10:00", "14:00")))))
    private val corte = Service("s1", "Corte", 30, Money(15_000))
    private val catalog = FakeCatalogRepository(Catalog(listOf(corte), listOf(luis), 1))
    private val bookings = FakeBookingRepository()

    private val expiredTrial = LicensePolicy.newTrial(clock.instant().minusSeconds(16L * 86_400))

    private fun client() = BookAppointmentUseCase(catalog, bookings, BookingPolicy(), clock) { "c${bookings.created.size + 1}" }
    private fun staff() = BookWalkInUseCase(catalog, bookings, BookingPolicy(), clock) { "w${bookings.created.size + 1}" }
    private val clientRequest = BookingRequest("t1", zone, "eva", "Eva", "b1", "s1", monday, 600)
    private val walkIn = WalkInRequest("t1", zone, "Pedro", null, "b1", "s1", monday, 630)

    @Test fun `con la prueba vigente se reserva`() = runTest {
        bookings.licenses["t1"] = LicensePolicy.newTrial(clock.instant())
        assertTrue(client()(clientRequest) is AppResult.Success)
        assertTrue(staff()(walkIn) is AppResult.Success)
    }

    @Test fun `con la prueba vencida el cliente no reserva y no se escribe nada`() = runTest {
        bookings.licenses["t1"] = expiredTrial
        assertEquals(AppResult.Failure(BookingFailure.NotTakingBookings), client()(clientRequest))
        assertTrue(bookings.created.isEmpty())
    }

    @Test fun `con la prueba vencida el personal tampoco agenda`() = runTest {
        bookings.licenses["t1"] = expiredTrial
        assertEquals(AppResult.Failure(BookingFailure.NotTakingBookings), staff()(walkIn))
    }

    @Test fun `suspendida no se reserva`() = runTest {
        bookings.licenses["t1"] = ShopLicense(LicenseStatus.REVOKED, LicensePlan.PRO, null)
        assertEquals(AppResult.Failure(BookingFailure.NotTakingBookings), client()(clientRequest))
    }

    @Test fun `el estado de la licencia para la pantalla`() = runTest {
        bookings.licenses["t1"] = expiredTrial
        assertEquals(
            AppResult.Success(ShopLicenseInfo(expiredTrial, LicenseState.TrialEnded)),
            GetShopLicenseUseCase(bookings, clock)("t1")
        )
        val basic = ShopLicense(LicenseStatus.ACTIVE, LicensePlan.BASIC, null)
        bookings.licenses["t1"] = basic
        assertEquals(AppResult.Success(ShopLicenseInfo(basic, LicenseState.Active(null))), GetShopLicenseUseCase(bookings, clock)("t1"))
    }
}
