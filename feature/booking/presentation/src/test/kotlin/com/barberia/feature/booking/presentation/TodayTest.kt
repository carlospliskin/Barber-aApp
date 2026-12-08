package com.barberia.feature.booking.presentation

import com.barberia.feature.auth.domain.model.SessionState
import com.barberia.feature.auth.domain.model.StaffRole
import com.barberia.feature.auth.domain.testing.FakeSessionRepository
import com.barberia.feature.auth.domain.testing.user
import com.barberia.feature.auth.domain.usecase.ObserveCurrentUserUseCase
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.ObserveAgendaUseCase
import com.barberia.feature.booking.presentation.today.TodayViewModel
import com.barberia.feature.catalog.domain.model.Barber
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.model.OpenStatus
import com.barberia.feature.catalog.domain.model.TimeRange
import com.barberia.feature.catalog.domain.model.WeeklySchedule
import com.barberia.feature.catalog.domain.testing.FakeCatalogRepository
import com.barberia.feature.catalog.domain.usecase.ObserveCatalogUseCase
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** Inicio nuevo ("Hoy"): nombre de la barbería, fecha local, resumen y siguiente cita. */
@OptIn(ExperimentalCoroutinesApi::class)
class TodayTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private val zone = ZoneId.of("America/Mexico_City")
    private val clock = Clock.fixed(Instant.parse("2026-11-16T17:00:00Z"), ZoneId.of("UTC")) // lunes 11:00 CDMX
    private val monday = LocalDate.of(2026, 11, 16)
    private val catalog = FakeCatalogRepository(
        Catalog(
            emptyList(),
            listOf(Barber("b1", "Luis", schedule = WeeklySchedule(mapOf(DayOfWeek.MONDAY to listOf(TimeRange.of("10:00", "14:00")))))),
            1
        )
    )
    private val bookings = FakeBookingRepository().apply { barbershops["t1"] = Barbershop("t1", "Gold", zone, null) }

    private fun appt(id: String, barber: String, startMin: Int, startsAt: String) = Appointment(
        id, "t1", "cli", "Ana", barber, barber, "s1", "Corte", Money(15_000), monday, startMin, startMin + 30,
        AppointmentStatus.BOOKED, Instant.parse(startsAt)
    )

    init {
        runBlocking {
            bookings.book(appt("a1", "b1", 600, "2026-11-16T16:00:00Z")) // 10:00, ya terminó
            bookings.book(appt("a2", "b2", 720, "2026-11-16T18:00:00Z")) // 12:00
        }
    }

    private fun vm(role: StaffRole, barberId: String? = null) = TodayViewModel(
        ObserveCurrentUserUseCase(
            FakeSessionRepository(SessionState.SignedIn(user(role).copy(staffTenantId = "t1", staffBarberId = barberId)))
        ),
        GetBarbershopUseCase(bookings),
        ObserveAgendaUseCase(bookings),
        clock,
        ObserveCatalogUseCase(catalog)
    )

    @Test fun `HR-1 el inicio del personal dice si esta abierto y a que hora cierra`() {
        // Lunes 11:00 CDMX; Luis atiende 10:00 a 14:00.
        assertEquals(OpenStatus.Open(14 * 60), vm(StaffRole.OWNER).state.value.openStatus)
    }

    @Test fun `el duenio ve toda la barberia, la fecha local y la siguiente cita`() {
        val s = vm(StaffRole.OWNER).state.value
        assertEquals("Gold", s.shopName)
        assertEquals(monday, s.date)
        assertEquals(2, s.overview?.summary?.total)
        assertEquals("a2", s.overview?.next?.id)
        assertEquals(60L, s.minutesToNext)
    }

    @Test fun `el barbero solo ve lo suyo`() {
        val s = vm(StaffRole.BARBER, barberId = "b1").state.value
        assertEquals(1, s.overview?.summary?.total)
        assertNull(s.overview?.next)
    }
}
