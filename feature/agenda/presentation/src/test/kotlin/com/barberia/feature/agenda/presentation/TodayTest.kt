package com.barberia.feature.agenda.presentation

import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.StaffRole
import com.barberia.core.session.testing.FakeUserSession
import com.barberia.core.session.testing.user
import com.barberia.feature.agenda.presentation.today.TodayIntent
import com.barberia.feature.agenda.presentation.today.TodayViewModel
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.ObserveAgendaUseCase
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
import kotlinx.coroutines.flow.first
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
        ObserveSessionUserUseCase(
            FakeUserSession(user(role).copy(staffTenantId = "t1", staffBarberId = barberId))
        ),
        GetBarbershopUseCase(bookings),
        ObserveAgendaUseCase(bookings),
        clock,
        ObserveCatalogUseCase(catalog),
        com.barberia.feature.booking.domain.usecase.ObserveUnmarkedUseCase(bookings),
        com.barberia.feature.booking.domain.usecase.ObserveInventoryUseCase(bookings),
        com.barberia.feature.booking.domain.usecase.ObserveComingUseCase(bookings),
        com.barberia.feature.booking.domain.usecase.MarkCompletedUseCase(bookings, clock),
        com.barberia.feature.booking.domain.usecase.MarkNoShowUseCase(bookings, clock)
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

    @Test fun `OWN-2 el inicio del duenio trae la direccion, servicios activos y barberos del plan`() {
        bookings.barbershops["t1"] = Barbershop(
            "t1",
            "Gold",
            zone,
            null,
            license = com.barberia.feature.license.domain.ShopLicense(
                com.barberia.feature.license.domain.LicenseStatus.ACTIVE,
                com.barberia.feature.license.domain.LicensePlan.BASIC,
                null
            ),
            location = com.barberia.feature.booking.domain.model.ShopLocation("Av. Juárez 10, Centro")
        )
        catalog.stored.value = Catalog(
            listOf(
                com.barberia.feature.catalog.domain.model.Service("s1", "Corte", 30, Money(15_000)),
                com.barberia.feature.catalog.domain.model.Service("s2", "Barba", 20, Money(9_000)),
                com.barberia.feature.catalog.domain.model.Service("s3", "Viejo", 20, Money(9_000), active = false)
            ),
            listOf(Barber("yo", "Carlos", owner = true), Barber("b1", "Luis"), Barber("b2", "Beto", active = false)),
            2
        )
        val s = vm(StaffRole.OWNER).state.value
        assertEquals("Av. Juárez 10, Centro", s.address)
        assertEquals(2, s.activeServices)
        assertEquals(1, s.countedBarbers)
        assertEquals(3, s.maxBarbers)
        assertEquals(true, s.ownerWorks)
    }

    @Test fun `LOC-2 la direccion guardada en Ajustes aparece en Hoy sin salir`() = runBlocking {
        val vm = vm(StaffRole.OWNER)
        assertNull(vm.state.value.address)
        bookings.updateLocation("t1", com.barberia.feature.booking.domain.model.ShopLocation("Av. Juárez 12"))
        assertEquals("Av. Juárez 12", vm.state.value.address)
    }

    @Test fun `PROX-1 sin mas citas hoy el duenio ve las de los proximos dias, la mas cercana primero`() = runBlocking {
        fun later(id: String, days: Long, min: Int) = appt(id, "b1", min, "2026-11-20T16:00:00Z").copy(date = monday.plusDays(days))
        bookings.book(later("n2", 2, 600))
        bookings.book(later("n1", 1, 660))
        bookings.book(later("n0", 1, 600))
        bookings.book(later("far", 20, 600)) // más de 14 días: no
        val owner = vm(StaffRole.OWNER)
        assertEquals(listOf("n0", "n1", "n2"), owner.state.value.coming.map { it.id })
        assertEquals(monday.plusDays(1), owner.state.value.nextDay?.first)
        assertEquals(2, owner.state.value.nextDay?.second?.size)
        assertEquals(emptyList<Appointment>(), vm(StaffRole.BARBER, "b1").state.value.coming)
    }

    @Test fun `PROX-1 al pasar la medianoche Hoy cambia de dia solo`() = runBlocking {
        var t: Instant = Instant.parse("2026-11-17T05:50:00Z") // lunes 23:50 CDMX
        class Tick(private val z: ZoneId) : Clock() {
            override fun getZone(): ZoneId = z
            override fun withZone(zone: ZoneId): Clock = Tick(zone)
            override fun instant(): Instant = t
        }
        val tick = Tick(ZoneId.of("UTC"))
        val vm = TodayViewModel(
            ObserveSessionUserUseCase(FakeUserSession(user(StaffRole.OWNER).copy(staffTenantId = "t1"))),
            GetBarbershopUseCase(bookings),
            ObserveAgendaUseCase(bookings),
            tick,
            ObserveCatalogUseCase(catalog),
            com.barberia.feature.booking.domain.usecase.ObserveUnmarkedUseCase(bookings),
            com.barberia.feature.booking.domain.usecase.ObserveInventoryUseCase(bookings),
            com.barberia.feature.booking.domain.usecase.ObserveComingUseCase(bookings),
            com.barberia.feature.booking.domain.usecase.MarkCompletedUseCase(bookings, tick),
            com.barberia.feature.booking.domain.usecase.MarkNoShowUseCase(bookings, tick)
        )
        assertEquals(monday, vm.state.value.date)
        t = Instant.parse("2026-11-17T06:05:00Z") // martes 00:05
        vm.tick()
        assertEquals(monday.plusDays(1), vm.state.value.date)
    }

    @Test fun `PEND-1 el duenio ve las citas de dias pasados que nadie marco, la mas vieja primero`() = runBlocking {
        fun old(id: String, day: LocalDate, status: AppointmentStatus) = appt(id, "b1", 600, "2026-11-01T16:00:00Z")
            .copy(date = day, status = status)
        bookings.book(old("p1", monday.minusDays(2), AppointmentStatus.BOOKED))
        bookings.book(old("p2", monday.minusDays(5), AppointmentStatus.PENDING))
        bookings.book(old("p3", monday.minusDays(1), AppointmentStatus.COMPLETED)) // ya marcada
        bookings.book(old("p4", monday.minusDays(40), AppointmentStatus.BOOKED)) // más de 30 días: ya no
        val owner = vm(StaffRole.OWNER)
        assertEquals(listOf("p2", "p1"), owner.state.value.unmarked.map { it.id })
        // el barbero no lo ve (lo revisa el dueño)
        assertEquals(emptyList<Appointment>(), vm(StaffRole.BARBER, "b1").state.value.unmarked)
    }

    @Test fun `INV-1 el duenio ve los productos con pocas piezas`() = runBlocking {
        catalog.stored.value = catalog.stored.value.copy(
            extras = listOf(
                com.barberia.feature.catalog.domain.model.Extra("x1", "Cera", Money(18_000)),
                com.barberia.feature.catalog.domain.model.Extra("x2", "Gel", Money(9_000))
            )
        )
        bookings.setStock("t1", "x1", 2)
        bookings.setStock("t1", "x2", 20)
        assertEquals(listOf("Cera"), vm(StaffRole.OWNER).state.value.lowStock.map { it.first.name })
        assertEquals(emptyList<Any>(), vm(StaffRole.BARBER, "b1").state.value.lowStock)
    }

    private suspend fun statusOf(id: String) = bookings.observeDay("t1", monday, null).first().first { it.id == id }.status

    @Test fun `FOL-1 al abrir, una cita que ya termino y nadie marco pide decir si se atendio`() = runBlocking {
        val vm = vm(StaffRole.OWNER)
        val f = vm.state.value.followUp!!
        assertEquals("a1", f.appointment.id) // 10:00–10:30; son las 11:00
        assertEquals(true, f.ended)
        assertEquals(1, f.pending)
        vm.onIntent(TodayIntent.FollowDone("a1"))
        assertEquals(AppointmentStatus.COMPLETED, statusOf("a1"))
        assertNull(vm.state.value.followUp)
    }

    @Test fun `FOL-1 luego lo pospone y no vino la marca`() = runBlocking {
        val vm = vm(StaffRole.OWNER)
        vm.onIntent(TodayIntent.FollowLater("a1"))
        assertNull(vm.state.value.followUp) // vuelve a preguntar en 20 min
        val vm2 = vm(StaffRole.OWNER)
        vm2.onIntent(TodayIntent.FollowNoShow("a1"))
        assertEquals(AppointmentStatus.NO_SHOW, statusOf("a1"))
    }

    @Test fun `FOL-1 una cita en curso pregunta si llego y si llego no vuelve a preguntar hasta que termine`() = runBlocking {
        bookings.book(appt("a3", "b1", 650, "2026-11-16T16:50:00Z")) // 10:50–11:20, en curso
        val vm = vm(StaffRole.BARBER, barberId = "b1")
        vm.onIntent(TodayIntent.FollowDone("a1")) // la de las 10:00 primero
        val f = vm.state.value.followUp!!
        assertEquals("a3", f.appointment.id)
        assertEquals(false, f.ended)
        assertEquals(true, f.canNoShow) // ya pasaron los 10 min de tolerancia
        vm.onIntent(TodayIntent.FollowArrived("a3"))
        assertNull(vm.state.value.followUp)
    }

    @Test fun `FOL-2 a un cliente sin app se le ofrece escribirle por WhatsApp al contestar`() = runBlocking {
        bookings.book(appt("w1", "b1", 650, "2026-11-16T16:50:00Z").copy(clientUid = null, clientPhone = "5512345678"))
        val vm = vm(StaffRole.OWNER)
        vm.onIntent(TodayIntent.FollowDone("a1")) // con app: nada que mandar
        assertNull(vm.state.value.followAfter)
        vm.onIntent(TodayIntent.FollowNoShow("w1"))
        val after = vm.state.value.followAfter!!
        assertEquals("w1", after.appointment.id)
        assertEquals(false, after.attended)
        assertEquals("525512345678", after.number)
        vm.onIntent(TodayIntent.DismissFollowAfter)
        assertNull(vm.state.value.followAfter)
    }
}
