package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.OnTheWay
import com.barberia.feature.booking.domain.model.ShopLocation
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.AnnounceOnTheWayUseCase
import com.barberia.feature.catalog.domain.model.Money
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** NS-4: «Voy en camino»: el dueño ve cuánto le falta al cliente; nunca se guarda dónde está. */
class OnTheWayTest {
    private val now = Instant.parse("2026-12-08T16:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val shop = ShopLocation("Av. Reforma 1", 19.4326, -99.1332)

    private fun appt(startsIn: Duration, status: AppointmentStatus = AppointmentStatus.BOOKED) = Appointment(
        "a1", "t1", "cli", "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), LocalDate.of(2026, 12, 8), 600, 630,
        status, now.plus(startsIn)
    )

    @Test fun `distancia en linea recta y minutos estimados en ciudad`() {
        // ~3.3 km al sur del Zócalo
        val km = OnTheWay.distanceKm(19.4326, -99.1332, 19.4026, -99.1332)
        assertEquals(3.3, km, 0.1)
        assertEquals(10, OnTheWay.etaMinutes(km))
        assertEquals(1, OnTheWay.etaMinutes(0.05)) // ya está afuera
        assertEquals(600, OnTheWay.etaMinutes(800.0)) // tope
    }

    @Test fun `se avisa de 90 min antes a 15 min despues, una vez y si sigue reservada`() {
        assertTrue(appt(Duration.ofMinutes(60)).canAnnounce(now))
        assertTrue(appt(Duration.ofMinutes(-10)).canAnnounce(now))
        assertFalse(appt(Duration.ofMinutes(120)).canAnnounce(now))
        assertFalse(appt(Duration.ofMinutes(-20)).canAnnounce(now))
        assertFalse(appt(Duration.ofMinutes(60), AppointmentStatus.PENDING).canAnnounce(now))
        assertFalse(appt(Duration.ofMinutes(60)).copy(onTheWay = OnTheWay(now, 5, 1.0)).canAnnounce(now))
    }

    @Test fun `al avisar se guardan solo minutos y distancia redondeada`() = runTest {
        val repo = FakeBookingRepository()
        val a = appt(Duration.ofMinutes(30))
        repo.book(a)
        val r = AnnounceOnTheWayUseCase(repo, clock)(a, "cli", shop, 19.40261, -99.13321)
        assertEquals(AppResult.Success(Unit), r)
        val saved = repo.created.single().onTheWay!!
        assertEquals(10, saved.etaMinutes)
        assertEquals(3.3, saved.distanceKm!!, 0.0) // un decimal: no delata la ubicación exacta
    }

    @Test fun `sin la ubicacion de la barberia, de otro o fuera de tiempo no se avisa`() = runTest {
        val repo = FakeBookingRepository()
        val use = AnnounceOnTheWayUseCase(repo, clock)
        assertEquals(
            AppResult.Failure(BookingFailure.NoShopLocation),
            use(appt(Duration.ofMinutes(30)), "cli", ShopLocation("Calle 1"), 19.4, -99.1)
        )
        assertEquals(AppResult.Failure(BookingFailure.NotYours), use(appt(Duration.ofMinutes(30)), "otro", shop, 19.4, -99.1))
        assertEquals(AppResult.Failure(BookingFailure.AlreadyClosed), use(appt(Duration.ofMinutes(120)), "cli", shop, 19.4, -99.1))
    }

    @Test fun `el personal ve cuantos minutos le faltan`() {
        val ot = OnTheWay(now, 12, 3.4)
        assertEquals(12, ot.minutesLeft(now))
        assertEquals(7, ot.minutesLeft(now.plusSeconds(300)))
        assertEquals(0, ot.minutesLeft(now.plusSeconds(3600)))
    }

    @Test fun `ETA-1 sin ubicacion elige 5, 10, 15 o 20 min, aunque la barberia no tenga mapa`() = runTest {
        val repo = FakeBookingRepository()
        val a = appt(Duration.ofMinutes(30))
        repo.book(a)
        val use = com.barberia.feature.booking.domain.usecase.AnnounceEtaUseCase(repo, clock)
        assertEquals(AppResult.Failure(BookingFailure.AlreadyClosed), use(a, "cli", 7))
        assertEquals(AppResult.Failure(BookingFailure.NotYours), use(a, "otro", 10))
        assertEquals(AppResult.Success(Unit), use(a, "cli", 15))
        val ot = (repo.appointment("t1", "a1") as AppResult.Success).value!!.onTheWay!!
        assertEquals(15, ot.etaMinutes)
        assertEquals(null, ot.distanceKm)
        assertEquals(listOf(5, 10, 15, 20), OnTheWay.MANUAL_OPTIONS)
    }
}
