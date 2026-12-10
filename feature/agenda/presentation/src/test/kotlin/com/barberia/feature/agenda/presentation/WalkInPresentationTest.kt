package com.barberia.feature.agenda.presentation

import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.StaffRole
import com.barberia.core.session.testing.FakeUserSession
import com.barberia.core.session.testing.user
import com.barberia.feature.agenda.presentation.walkin.MoveSource
import com.barberia.feature.agenda.presentation.walkin.WalkInEffect
import com.barberia.feature.agenda.presentation.walkin.WalkInIntent
import com.barberia.feature.agenda.presentation.walkin.WalkInMissing
import com.barberia.feature.agenda.presentation.walkin.WalkInViewModel
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.BookingPolicy
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.BookWalkInUseCase
import com.barberia.feature.booking.domain.usecase.GetAvailableSlotsUseCase
import com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase
import com.barberia.feature.catalog.domain.model.Barber
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.model.Service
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
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** N1: pantalla "Agendar cliente" del personal. */
@OptIn(ExperimentalCoroutinesApi::class)
class WalkInPresentationTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private val zone = ZoneId.of("America/Mexico_City")
    private val clock = Clock.fixed(Instant.parse("2026-11-16T16:07:00Z"), ZoneId.of("UTC")) // lunes 10:07 CDMX
    private val monday = LocalDate.of(2026, 11, 16)
    private val policy = BookingPolicy()
    private val week = WeeklySchedule(mapOf(DayOfWeek.MONDAY to listOf(TimeRange.of("10:00", "12:00"))))
    private val catalog = FakeCatalogRepository(
        Catalog(
            listOf(Service("s1", "Corte", 30, Money(15_000))),
            listOf(Barber("b1", "Luis", schedule = week), Barber("b2", "Pepe", schedule = week)),
            1
        )
    )
    private val bookings = FakeBookingRepository().apply { barbershops["t1"] = Barbershop("t1", "Gold", zone, null) }
    private var n = 0

    private fun vm(role: StaffRole, barberId: String? = null, repo: FakeCatalogRepository = catalog, clock: Clock = this.clock) =
        WalkInViewModel(
            ObserveSessionUserUseCase(
                FakeUserSession(user(role).copy(staffTenantId = "t1", staffBarberId = barberId))
            ),
            GetBarbershopUseCase(bookings),
            ObserveCatalogUseCase(repo),
            GetAvailableSlotsUseCase(repo, bookings, policy, clock),
            BookWalkInUseCase(repo, bookings, policy, clock) { "w-${++n}" },
            clock,
            com.barberia.feature.booking.domain.usecase.MoveAppointmentUseCase(repo, bookings, policy, clock) { "m-${++n}" }
        )

    @Test fun `N1 el barbero agenda solo en su agenda y empieza en hoy`() {
        val vm = vm(StaffRole.BARBER, barberId = "b1")
        val s = vm.state.value
        assertEquals(false, s.canChooseBarber)
        assertEquals("b1", s.selectedBarberId)
        assertEquals(monday, s.selectedDate)
        vm.onIntent(WalkInIntent.SelectBarber("b2"))
        assertEquals("b1", vm.state.value.selectedBarberId)
    }

    @Test fun `N1 el duenio elige barbero`() {
        val vm = vm(StaffRole.OWNER)
        assertEquals(true, vm.state.value.canChooseBarber)
        assertNull(vm.state.value.selectedBarberId)
        vm.onIntent(WalkInIntent.SelectBarber("b2"))
        assertEquals("b2", vm.state.value.selectedBarberId)
    }

    @Test fun `N1 las horas incluyen el turno actual (el cliente ya esta en el local)`() {
        val vm = vm(StaffRole.BARBER, barberId = "b1")
        vm.onIntent(WalkInIntent.SelectService("s1"))
        assertEquals("10:00", TimeRange.label(vm.state.value.slots.first()))
    }

    @Test fun `N1 confirmar crea la cita sin cuenta y vuelve a la agenda`() = runTest {
        val vm = vm(StaffRole.BARBER, barberId = "b1")
        vm.onIntent(WalkInIntent.NameChanged("Pedro"))
        vm.onIntent(WalkInIntent.PhoneChanged("55 1234 5678"))
        vm.onIntent(WalkInIntent.SelectService("s1"))
        vm.onIntent(WalkInIntent.SelectSlot(600))
        vm.onIntent(WalkInIntent.Confirm)
        assertEquals(WalkInEffect.Booked, vm.effects.first())
        val a = bookings.created.single()
        assertNull(a.clientUid)
        assertEquals("Pedro", a.clientName)
        assertEquals("5512345678", a.clientPhone)
    }

    @Test fun `AN-1 agendar a un cliente sin app se registra como evento`() = runTest {
        val events = mutableListOf<com.barberia.core.common.TrackEvent>()
        com.barberia.core.common.Tracking.sink = { events += it }
        try {
            val vm = vm(StaffRole.BARBER, barberId = "b1")
            vm.onIntent(WalkInIntent.NameChanged("Pedro"))
            vm.onIntent(WalkInIntent.SelectService("s1"))
            vm.onIntent(WalkInIntent.SelectSlot(600))
            vm.onIntent(WalkInIntent.Confirm)
            assertEquals(listOf(com.barberia.core.common.TrackEvent.walkInCreated(byOwner = false)), events)
        } finally {
            com.barberia.core.common.Tracking.sink = {}
        }
    }

    @Test fun `N1 sin nombre no se agenda`() {
        val vm = vm(StaffRole.BARBER, barberId = "b1")
        vm.onIntent(WalkInIntent.SelectService("s1"))
        vm.onIntent(WalkInIntent.SelectSlot(600))
        assertEquals(false, vm.state.value.canConfirm)
        vm.onIntent(WalkInIntent.Confirm)
        assertTrue(bookings.created.isEmpty())
        vm.onIntent(WalkInIntent.NameChanged("  "))
        vm.onIntent(WalkInIntent.Confirm)
        assertTrue(bookings.created.isEmpty())
    }

    @Test fun `N1 si la hora se ocupo, avisa y recarga`() {
        val vm = vm(StaffRole.BARBER, barberId = "b1")
        vm.onIntent(WalkInIntent.NameChanged("Pedro"))
        vm.onIntent(WalkInIntent.SelectService("s1"))
        vm.onIntent(WalkInIntent.SelectSlot(600))
        kotlinx.coroutines.runBlocking {
            BookWalkInUseCase(catalog, bookings, policy, clock) { "otra" }(
                com.barberia.feature.booking.domain.model.WalkInRequest("t1", zone, "Otro", null, "b1", "s1", monday, 600)
            )
        }
        vm.onIntent(WalkInIntent.Confirm)
        assertEquals(BookingFailure.SlotTaken, vm.state.value.failure)
        assertTrue(600 !in vm.state.value.slots)
    }

    private fun oneBarber() = FakeCatalogRepository(
        Catalog(listOf(Service("s1", "Corte", 30, Money(15_000))), listOf(Barber("b1", "Luis", schedule = week)), 1)
    )

    @Test fun `WI-1 con un solo barbero se elige solo y no se pregunta`() {
        val vm = vm(StaffRole.OWNER, repo = oneBarber())
        assertEquals("b1", vm.state.value.selectedBarberId)
        assertEquals(false, vm.state.value.showBarberPicker)
    }

    @Test fun `WI-1 con un solo servicio se elige solo y ya hay horas`() {
        val vm = vm(StaffRole.OWNER, repo = oneBarber())
        assertEquals("s1", vm.state.value.selectedServiceId)
        assertTrue(vm.state.value.slots.isNotEmpty())
    }

    @Test fun `WI-1 con varios barberos el duenio ve el selector`() {
        assertEquals(true, vm(StaffRole.OWNER).state.value.showBarberPicker)
    }

    @Test fun `WI-2 sin servicio o sin barbero dice que falta`() {
        val two = FakeCatalogRepository(
            Catalog(
                listOf(Service("s1", "Corte", 30, Money(15_000)), Service("s2", "Barba", 20, Money(10_000))),
                listOf(Barber("b1", "Luis", schedule = week), Barber("b2", "Pepe", schedule = week)),
                1
            )
        )
        val vm = vm(StaffRole.OWNER, repo = two)
        assertEquals(WalkInMissing.SERVICE, vm.state.value.missing)
        vm.onIntent(WalkInIntent.SelectService("s1"))
        assertEquals(WalkInMissing.BARBER, vm.state.value.missing)
        vm.onIntent(WalkInIntent.SelectBarber("b1"))
        assertNull(vm.state.value.missing)
    }

    @Test fun `WI-3 sin servicios o barberos con horario pide configurar el catalogo`() {
        val vm = vm(StaffRole.OWNER, repo = FakeCatalogRepository(Catalog(emptyList(), emptyList(), 1)))
        assertEquals(true, vm.state.value.needsSetup)
        assertEquals(false, vm(StaffRole.OWNER).state.value.needsSetup)
    }

    @Test fun `WI-4 el telefono acepta solo 10 digitos`() {
        val vm = vm(StaffRole.OWNER)
        vm.onIntent(WalkInIntent.PhoneChanged("55-1234 5678 99"))
        assertEquals("5512345678", vm.state.value.phone)
    }

    @Test fun `WI-5 al elegir un barbero que no trabaja ese dia salta a su siguiente dia`() {
        val vm = vm(StaffRole.OWNER, repo = oneBarber()) // hoy lunes trabaja
        vm.onIntent(WalkInIntent.SelectDate(monday.plusDays(1))) // martes no trabaja: no se elige
        assertEquals(monday, vm.state.value.selectedDate)
    }

    @Test fun `NOC-1 si ya no alcanza el tiempo hoy, abre en el siguiente dia que trabaja`() {
        val twoDays = WeeklySchedule(
            mapOf(DayOfWeek.MONDAY to listOf(TimeRange.of("10:00", "12:00")), DayOfWeek.TUESDAY to listOf(TimeRange.of("10:00", "12:00")))
        )
        val repo = FakeCatalogRepository(
            Catalog(listOf(Service("s1", "Corte", 30, Money(15_000))), listOf(Barber("b1", "Luis", schedule = twoDays)), 1)
        )
        val late = Clock.fixed(Instant.parse("2026-11-16T17:50:00Z"), ZoneId.of("UTC")) // lunes 11:50: quedan 10 min
        assertEquals(monday.plusDays(1), vm(StaffRole.OWNER, repo = repo, clock = late).state.value.selectedDate)
        val early = Clock.fixed(Instant.parse("2026-11-16T17:20:00Z"), ZoneId.of("UTC")) // 11:20: aún cabe un corte
        assertEquals(monday, vm(StaffRole.OWNER, repo = repo, clock = early).state.value.selectedDate)
    }

    @Test fun `AG-5 desde un hueco de la agenda llega con dia, barbero y hora ya elegidos`() {
        val vm = vm(StaffRole.OWNER)
        vm.onIntent(WalkInIntent.Prefill(monday, "b2", 11 * 60))
        assertEquals("b2", vm.state.value.selectedBarberId)
        assertEquals(monday, vm.state.value.selectedDate)
        // Solo hay un servicio: ya hay horas y la del hueco va elegida.
        assertEquals(11 * 60, vm.state.value.selectedSlot)
        // Si cambia de día, la hora del hueco ya no aplica.
        vm.onIntent(WalkInIntent.SelectDate(monday.plusDays(7)))
        assertEquals(null, vm.state.value.selectedSlot)
    }

    @Test fun `AG-5 con varios servicios la hora del hueco se elige al escoger el servicio`() {
        val dos = FakeCatalogRepository(
            Catalog(
                listOf(Service("s1", "Corte", 30, Money(15_000)), Service("s2", "Barba", 20, Money(9_000))),
                listOf(Barber("b1", "Luis", schedule = week)),
                1
            )
        )
        val vm = vm(StaffRole.OWNER, repo = dos)
        vm.onIntent(WalkInIntent.Prefill(monday, "b1", 11 * 60))
        assertEquals(null, vm.state.value.selectedSlot)
        vm.onIntent(WalkInIntent.SelectService("s2"))
        assertEquals(11 * 60, vm.state.value.selectedSlot)
    }

    // ── MOV-1: mover una cita desde la agenda ────────────────────────────────
    private fun ana(start: Int) = com.barberia.feature.booking.domain.model.Appointment(
        "a1", "t1", "cli", "Ana Cliente", "b1", "Luis", "s1", "Corte", Money(15_000), monday, start, start + 30,
        com.barberia.feature.booking.domain.model.AppointmentStatus.BOOKED,
        monday.atStartOfDay(zone).plusMinutes(start.toLong()).toInstant()
    )

    private fun source(a: com.barberia.feature.booking.domain.model.Appointment) =
        MoveSource(a.id, a.clientName, a.serviceId, a.barberId, a.date, a.startMinute, a.endMinute)

    @Test fun `MOV-1 mover llega con todo elegido y su propia hora cuenta como libre`() = runTest {
        val a = ana(630).also { bookings.book(it) }
        val vm = vm(StaffRole.OWNER)
        vm.onIntent(WalkInIntent.StartMove(source(a)))
        val s = vm.state.value
        assertEquals("Ana Cliente", s.moving?.clientName)
        assertEquals("s1" to "b1", s.selectedServiceId to s.selectedBarberId)
        assertEquals(monday, s.selectedDate)
        assertEquals(630, s.selectedSlot)
        // 10:45 se encima con su propia cita (10:30–11:00) y aun así se puede.
        assertTrue(645 in s.slots)
        // Sin cambios no hay nada que guardar.
        assertEquals(false, s.canConfirm)
        vm.onIntent(WalkInIntent.SelectSlot(645))
        assertEquals(true, vm.state.value.canConfirm)
    }

    @Test fun `MOV-1 confirmar mueve la cita y vuelve a la agenda`() = runTest {
        val a = ana(630).also { bookings.book(it) }
        val vm = vm(StaffRole.OWNER)
        vm.onIntent(WalkInIntent.StartMove(source(a)))
        vm.onIntent(WalkInIntent.SelectSlot(645))
        vm.onIntent(WalkInIntent.Confirm)
        assertEquals(WalkInEffect.Booked, vm.effects.first())
        val moved = bookings.created.first { it.movedFrom == "a1" }
        assertEquals(645, moved.startMinute)
        assertEquals("cli", moved.clientUid)
        assertEquals(com.barberia.feature.booking.domain.model.AppointmentStatus.CANCELLED, bookings.created.first { it.id == "a1" }.status)
    }
}
