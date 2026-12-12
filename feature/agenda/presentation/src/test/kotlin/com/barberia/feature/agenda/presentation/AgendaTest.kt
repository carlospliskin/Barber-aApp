package com.barberia.feature.agenda.presentation

import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.RefreshSessionUseCase
import com.barberia.core.session.StaffRole
import com.barberia.core.session.testing.FakeUserSession
import com.barberia.core.session.testing.user
import com.barberia.feature.agenda.presentation.agenda.AgendaIntent
import com.barberia.feature.agenda.presentation.agenda.AgendaViewModel
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.CancelByStaffUseCase
import com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.MarkCompletedUseCase
import com.barberia.feature.booking.domain.usecase.MarkNoShowUseCase
import com.barberia.feature.booking.domain.usecase.ObserveAgendaUseCase
import com.barberia.feature.booking.presentation.invite.RedeemInviteIntent
import com.barberia.feature.booking.presentation.invite.RedeemInviteViewModel
import com.barberia.feature.catalog.domain.model.Barber
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.CatalogFailure
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.model.StaffInvite
import com.barberia.feature.catalog.domain.testing.FakeCatalogRepository
import com.barberia.feature.catalog.domain.testing.FakeInviteRepository
import com.barberia.feature.catalog.domain.usecase.ObserveCatalogUseCase
import com.barberia.feature.catalog.domain.usecase.RedeemBarberInviteUseCase
import java.time.Clock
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AgendaTest {
    private val main = UnconfinedTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(main)

    @After fun tearDown() = Dispatchers.resetMain()

    private val zone = ZoneId.of("America/Mexico_City")
    private val clock = Clock.fixed(Instant.parse("2026-11-16T17:00:00Z"), ZoneId.of("UTC")) // lunes 11:00 CDMX
    private val monday = LocalDate.of(2026, 11, 16)
    private val bookings = FakeBookingRepository().apply { barbershops["t1"] = Barbershop("t1", "Gold", zone, null) }
    private val cera = com.barberia.feature.catalog.domain.model.Extra("x1", "Cera", Money(18_000))
    private val catalog = FakeCatalogRepository(
        Catalog(emptyList(), listOf(Barber("b1", "Luis"), Barber("b2", "Pepe")), 1, extras = listOf(cera))
    )

    private fun appt(id: String, barber: String, startMin: Int, startsAt: String) = Appointment(
        id, "t1", "cli", "Ana", barber, barber, "s1", "Corte", Money(15_000), monday, startMin, startMin + 30,
        AppointmentStatus.BOOKED, Instant.parse(startsAt)
    )

    init {
        runBlocking {
            bookings.book(appt("a1", "b1", 600, "2026-11-16T16:00:00Z")) // 10:00, ya pasó
            bookings.book(appt("a2", "b2", 720, "2026-11-16T18:00:00Z")) // 12:00, todavía no
        }
    }

    private fun vm(role: StaffRole, barberId: String? = null, clock: Clock = this.clock, catalog: FakeCatalogRepository = this.catalog) =
        AgendaViewModel(
            ObserveSessionUserUseCase(
                FakeUserSession(user(role).copy(staffTenantId = "t1", staffBarberId = barberId))
            ),
            GetBarbershopUseCase(bookings),
            ObserveCatalogUseCase(catalog),
            ObserveAgendaUseCase(bookings),
            MarkCompletedUseCase(bookings, clock),
            MarkNoShowUseCase(bookings, clock),
            CancelByStaffUseCase(bookings, clock),
            com.barberia.feature.booking.domain.usecase.UndoMarkUseCase(
                bookings,
                com.barberia.feature.booking.domain.model.LoyaltyPolicy(),
                clock
            ),
            com.barberia.feature.booking.domain.usecase.AddExtrasUseCase(catalog, bookings),
            com.barberia.feature.booking.domain.usecase.RemoveExtraUseCase(bookings),
            com.barberia.feature.booking.domain.usecase.ClientsTrustUseCase(bookings),
            com.barberia.feature.booking.domain.usecase.ApproveRequestUseCase(bookings, clock),
            com.barberia.feature.booking.domain.usecase.RestorePenaltyCancellationsUseCase(bookings, clock),
            clock,
            com.barberia.feature.booking.domain.usecase.ReassignDayUseCase(mover(catalog, clock)),
            com.barberia.feature.booking.domain.usecase.ShiftFollowingUseCase(mover(catalog, clock), clock),
            com.barberia.feature.booking.domain.usecase.AddTipUseCase(bookings),
            com.barberia.feature.booking.domain.usecase.ObserveInventoryUseCase(bookings)
        )

    private fun mover(catalog: FakeCatalogRepository, clock: Clock) = com.barberia.feature.booking.domain.usecase.MoveAppointmentUseCase(
        catalog,
        bookings,
        com.barberia.feature.booking.domain.model.BookingPolicy(),
        clock
    ) { "m${++ids}" }

    private var ids = 0

    @Test fun `NS-3 el personal aprueba o rechaza una cita pedida antes de la hora`() = runBlocking {
        bookings.book(
            appt("p1", "b1", 780, "2026-11-16T19:00:00Z").copy(status = AppointmentStatus.PENDING, startMinute = 780, endMinute = 810)
        )
        bookings.book(
            appt("p2", "b1", 840, "2026-11-16T20:00:00Z").copy(status = AppointmentStatus.PENDING, startMinute = 840, endMinute = 870)
        )
        val vm = vm(StaffRole.OWNER)
        val p1 = vm.state.value.appointments.first { it.id == "p1" }
        assertTrue(vm.state.value.canApprove(p1))
        assertFalse(vm.state.value.canComplete(p1))
        vm.onIntent(AgendaIntent.Approve("p1"))
        assertEquals(AppointmentStatus.BOOKED, vm.state.value.appointments.first { it.id == "p1" }.status)
        vm.onIntent(AgendaIntent.Cancel("p2"))
        assertEquals(AppointmentStatus.CANCELLED, vm.state.value.appointments.first { it.id == "p2" }.status)
    }

    @Test fun `NS-1 la agenda sabe que tan cumplido es cada cliente y se actualiza al marcar falta`() {
        bookings.clients["cli"] = com.barberia.feature.booking.domain.model.ClientRecord("cli", "Ana", 3, 0, 0, null)
        val vm = vm(StaffRole.OWNER)
        val a1 = vm.state.value.appointments.first { it.id == "a1" }
        assertEquals(com.barberia.feature.booking.domain.model.ClientTrust.RELIABLE, vm.state.value.trustOf(a1))
        vm.onIntent(AgendaIntent.NoShow("a1"))
        val after = vm.state.value.appointments.first { it.id == "a2" }
        assertEquals(com.barberia.feature.booking.domain.model.ClientTrust.WITH_NO_SHOWS, vm.state.value.trustOf(after))
    }

    @Test fun `AN-1 cobrar una cita registra la venta (sin datos del cliente)`() {
        val events = mutableListOf<com.barberia.core.common.TrackEvent>()
        com.barberia.core.common.Tracking.sink = { events += it }
        try {
            vm(StaffRole.OWNER).onIntent(AgendaIntent.Complete("a1"))
            assertEquals(listOf(com.barberia.core.common.TrackEvent.appointmentCompleted(150.0)), events)
        } finally {
            com.barberia.core.common.Tracking.sink = {}
        }
    }

    @Test fun `PROD-2 el personal agrega productos a una cita y suben el total`() {
        val vm = vm(StaffRole.OWNER)
        assertEquals(listOf(cera), vm.state.value.extras)
        vm.onIntent(AgendaIntent.OpenAddExtras("a2"))
        assertEquals("a2", vm.state.value.addingExtrasTo?.id)
        vm.onIntent(AgendaIntent.ToggleDraftExtra("x1"))
        vm.onIntent(AgendaIntent.ConfirmAddExtras)
        assertNull(vm.state.value.addingExtrasTo)
        val a2 = vm.state.value.appointments.first { it.id == "a2" }
        assertEquals(listOf("Cera"), a2.extras.map { it.name })
        assertEquals(Money(33_000), a2.price)
    }

    @Test fun `PROD-2-b quitar un extra agregado por error baja el total`() {
        val vm = vm(StaffRole.OWNER)
        vm.onIntent(AgendaIntent.OpenAddExtras("a2"))
        vm.onIntent(AgendaIntent.ToggleDraftExtra("x1"))
        vm.onIntent(AgendaIntent.ConfirmAddExtras)
        vm.onIntent(AgendaIntent.OpenAddExtras("a2"))
        vm.onIntent(AgendaIntent.RemoveExtra(0))
        assertNull(vm.state.value.addingExtrasTo)
        val a2 = vm.state.value.appointments.first { it.id == "a2" }
        assertEquals(emptyList<String>(), a2.extras.map { it.name })
        assertEquals(Money(15_000), a2.price)
    }

    @Test fun `PROD-2 solo se ofrece en citas reservadas y si hay extras`() {
        val vm = vm(StaffRole.OWNER)
        val a2 = vm.state.value.appointments.first { it.id == "a2" }
        assertTrue(vm.state.value.canAddExtras(a2))
        assertFalse(vm.state.value.canAddExtras(a2.copy(status = AppointmentStatus.COMPLETED)))
        catalog.stored.value = catalog.stored.value.copy(extras = emptyList())
        assertFalse(vm.state.value.canAddExtras(a2))
    }

    @Test fun `AG-1 la agenda separa lo de ahora de lo que sigue y dice cuanto falta cobrar`() {
        val s = vm(StaffRole.OWNER).state.value
        assertEquals(listOf("a1"), s.sections.current.map { it.id }) // 10:00, ya empezó
        assertEquals(listOf("a2"), s.sections.upcoming.map { it.id })
        assertEquals(Money(30_000), s.summary.toCollect)
    }

    @Test fun `N1-d la agenda sabe el nombre de la barberia para el aviso por WhatsApp`() {
        assertEquals("Gold", vm(StaffRole.OWNER).state.value.shopName)
    }

    @Test fun `A2 el duenio ve a todos y filtra por barbero`() {
        val vm = vm(StaffRole.OWNER)
        assertEquals(monday, vm.state.value.date)
        assertEquals(listOf("a1", "a2"), vm.state.value.appointments.map { it.id })
        assertTrue(vm.state.value.canFilter)
        vm.onIntent(AgendaIntent.FilterBarber("b2"))
        assertEquals(listOf("a2"), vm.state.value.appointments.map { it.id })
    }

    @Test fun `AG-2 la semana del dia elegido va de lunes a domingo y se salta a un dia tocandolo`() {
        val vm = vm(StaffRole.OWNER)
        assertEquals((0L..6L).map { monday.plusDays(it) }, vm.state.value.week)
        vm.onIntent(AgendaIntent.SelectDate(monday.plusDays(3)))
        assertEquals(monday.plusDays(3), vm.state.value.date)
        assertEquals(monday, vm.state.value.week.first())
        repeat(4) { vm.onIntent(AgendaIntent.NextDay) }
        assertEquals(monday.plusDays(7), vm.state.value.week.first()) // pasó a la semana siguiente
        assertEquals(monday, vm.state.value.today)
    }

    @Test fun `AG-2 el filtro por barbero solo aparece si hay mas de uno`() {
        assertTrue(vm(StaffRole.OWNER).state.value.showFilter)
        assertEquals(false, vm(StaffRole.BARBER, barberId = "b1").state.value.showFilter)
    }

    @Test fun `A16 sin acceso no muestra citas de la cache y lo dice`() {
        bookings.agendaError = BookingFailure.NoAccess
        val vm = vm(StaffRole.BARBER, barberId = "b1")
        assertEquals(BookingFailure.NoAccess, vm.state.value.failure)
        assertEquals(emptyList<String>(), vm.state.value.appointments.map { it.id })
        assertTrue(vm.state.value.noAccess)
        vm.onIntent(AgendaIntent.DismissFailure)
        assertTrue(vm.state.value.noAccess) // quitar el aviso no vuelve a mostrar "+ Agendar cliente"
    }

    @Test fun `tras un error (p ej sin red) cambiar de dia vuelve a cargar`() {
        bookings.agendaError = BookingFailure.NoConnection
        val vm = vm(StaffRole.OWNER)
        assertEquals(BookingFailure.NoConnection, vm.state.value.failure)
        bookings.agendaError = null
        vm.onIntent(AgendaIntent.NextDay)
        vm.onIntent(AgendaIntent.PreviousDay)
        assertEquals(listOf("a1", "a2"), vm.state.value.appointments.map { it.id })
    }

    @Test fun `F7-2-c U7 la agenda abierta actualiza la hora cada minuto (aparece Atendida, se va Deshacer)`() {
        var now = Instant.parse("2026-11-16T17:59:30Z") // a2 empieza a las 18:00 UTC
        val moving = object : Clock() {
            override fun getZone() = ZoneId.of("UTC")
            override fun withZone(zone: ZoneId?) = this
            override fun instant() = now
        }
        val vm = vm(StaffRole.OWNER, clock = moving)
        val a2 = { vm.state.value.appointments.first { it.id == "a2" } }
        assertEquals(false, vm.state.value.canComplete(a2()))
        now = Instant.parse("2026-11-16T18:00:30Z")
        main.scheduler.advanceTimeBy(61_000)
        assertTrue(vm.state.value.canComplete(a2()))
    }

    @Test fun `E1 si una accion falla de forma inesperada los botones no quedan bloqueados`() {
        bookings.statusCrash = IllegalStateException("bug")
        val vm = vm(StaffRole.OWNER)
        vm.onIntent(AgendaIntent.Complete("a1"))
        assertNull(vm.state.value.busyId)
        assertTrue(vm.state.value.failure is BookingFailure.Unknown)
    }

    @Test fun `F7-9 sin red al marcar se ofrece reintentar y al reintentar se marca`() {
        bookings.statusFailure = BookingFailure.NoConnection
        val vm = vm(StaffRole.OWNER)
        vm.onIntent(AgendaIntent.Complete("a1"))
        assertEquals(BookingFailure.NoConnection, vm.state.value.failure)
        assertEquals(AgendaIntent.Complete("a1"), vm.state.value.retry)
        bookings.statusFailure = null
        vm.onIntent(AgendaIntent.Retry)
        assertNull(vm.state.value.failure)
        assertNull(vm.state.value.retry)
        assertEquals(com.barberia.feature.booking.domain.model.AppointmentStatus.COMPLETED, bookings.lastStatus)
    }

    @Test fun `F7-9 un error que no es de red no ofrece reintentar`() {
        bookings.statusFailure = BookingFailure.AlreadyClosed
        val vm = vm(StaffRole.OWNER)
        vm.onIntent(AgendaIntent.Complete("a1"))
        assertNull(vm.state.value.retry)
    }

    @Test fun `con acceso se puede agendar sin cuenta`() {
        assertEquals(false, vm(StaffRole.BARBER, barberId = "b1").state.value.noAccess)
    }

    @Test fun `F7-2 el duenio deshace una atendida por error`() {
        bookings.serverNow = Instant.parse("2026-11-16T16:55:00Z") // se marcó hace 5 min
        val vm = vm(StaffRole.OWNER)
        vm.onIntent(AgendaIntent.Complete("a1"))
        val marked = vm.state.value.appointments.first { it.id == "a1" }
        assertEquals(AppointmentStatus.COMPLETED, marked.status)
        assertTrue(vm.state.value.canUndo(marked))

        vm.onIntent(AgendaIntent.Undo("a1"))
        assertEquals(AppointmentStatus.BOOKED, vm.state.value.appointments.first { it.id == "a1" }.status)
        assertEquals(0, bookings.clients.getValue("cli").completed)
    }

    @Test fun `F7-2 deshacer el no-show que penalizo quita el aviso de penalizacion`() {
        bookings.serverNow = Instant.parse("2026-11-16T16:55:00Z")
        bookings.clients["cli"] =
            com.barberia.feature.booking.domain.model.ClientRecord("cli", "Ana", 0, noShows = 2, rewardsUsed = 0, penaltyUntil = null)
        val vm = vm(StaffRole.OWNER)
        vm.onIntent(AgendaIntent.NoShow("a1"))
        assertTrue(vm.state.value.penaltyNotice?.penalized == true)
        assertEquals(AppointmentStatus.CANCELLED, bookings.created.first { it.id == "a2" }.status) // F7-3
        vm.onIntent(AgendaIntent.Undo("a1"))
        assertNull(vm.state.value.penaltyNotice)
        // F7-2-b: la cita de las 12:00 que canceló la penalización vuelve
        assertEquals(AppointmentStatus.BOOKED, bookings.created.first { it.id == "a2" }.status)
        assertEquals(com.barberia.feature.booking.domain.usecase.RestoreOutcome(1, 0), vm.state.value.restoreNotice)
    }

    @Test fun `F7-2 el barbero no ve deshacer`() {
        bookings.serverNow = Instant.parse("2026-11-16T16:55:00Z")
        val vm = vm(StaffRole.BARBER, barberId = "b1")
        vm.onIntent(AgendaIntent.Complete("a1"))
        assertEquals(false, vm.state.value.canUndo(vm.state.value.appointments.first { it.id == "a1" }))
    }

    @Test fun `A2 el barbero solo ve lo suyo y no puede filtrar`() {
        val vm = vm(StaffRole.BARBER, barberId = "b1")
        assertEquals(listOf("a1"), vm.state.value.appointments.map { it.id })
        vm.onIntent(AgendaIntent.FilterBarber("b2"))
        assertEquals(listOf("a1"), vm.state.value.appointments.map { it.id })
    }

    @Test fun `A4 completar una cita que ya empezo y no una futura`() {
        val vm = vm(StaffRole.OWNER)
        vm.onIntent(AgendaIntent.Complete("a1"))
        assertEquals(AppointmentStatus.COMPLETED, vm.state.value.appointments.first { it.id == "a1" }.status)
        vm.onIntent(AgendaIntent.Complete("a2"))
        assertEquals(BookingFailure.TooEarly, vm.state.value.failure)
    }

    @Test fun `U7 solo se ofrecen atendida y no-show cuando ya se pueden usar`() {
        val vm = vm(StaffRole.OWNER) // 11:00: a1 empezó 10:00, a2 empieza 12:00
        val a1 = vm.state.value.appointments.first { it.id == "a1" }
        val a2 = vm.state.value.appointments.first { it.id == "a2" }
        assertTrue(vm.state.value.canComplete(a1))
        assertTrue(vm.state.value.canNoShow(a1)) // ya pasaron los 10 min de tolerancia
        assertEquals(false, vm.state.value.canComplete(a2))
        assertEquals(false, vm.state.value.canNoShow(a2))
    }

    @Test fun `N1-b avisar por WhatsApp solo a citas sin app con telefono y antes de la hora`() {
        runBlocking {
            bookings.book(
                appt("w1", "b1", 780, "2026-11-16T19:00:00Z").copy(clientUid = null, clientName = "Pedro", clientPhone = "5512345678")
            )
            bookings.book(
                appt("w2", "b1", 540, "2026-11-16T15:00:00Z").copy(clientUid = null, clientName = "Juan", clientPhone = "5512345678")
            )
            bookings.book(appt("w3", "b1", 840, "2026-11-16T20:00:00Z").copy(clientUid = null, clientName = "Sin tel"))
        }
        val s = vm(StaffRole.OWNER).state.value
        fun remind(id: String) = s.whatsAppNumber(s.appointments.first { it.id == id })
        assertEquals("525512345678", remind("w1"))
        assertNull(remind("w2")) // ya pasó
        assertNull(remind("w3")) // sin teléfono
        assertNull(remind("a2")) // tiene la app
    }

    @Test fun `N1-b el enlace de WhatsApp lleva el mensaje codificado`() = assertEquals(
        "https://wa.me/525512345678?text=Hola%20Pedro%2C%20%C2%BFvienes%3F",
        com.barberia.feature.booking.presentation.common.whatsAppLink("525512345678", "Hola Pedro, ¿vienes?")
    )

    @Test fun `F7-3 al tercer no-show avisa cuantas citas futuras se cancelaron`() {
        runBlocking {
            bookings.clients["cli"] = com.barberia.feature.booking.domain.model.ClientRecord("cli", "Ana", 0, 2, 0, null)
            bookings.book(appt("f1", "b2", 600, "2026-11-20T16:00:00Z").copy(date = monday.plusDays(4)))
        }
        val vm = vm(StaffRole.OWNER)
        vm.onIntent(AgendaIntent.NoShow("a1"))
        // a2 (hoy 12:00, con b2) y f1 (día 20): ambas futuras del mismo cliente, con cualquier barbero
        assertEquals(2, vm.state.value.penaltyNotice?.cancelledFuture)
        assertEquals(AppointmentStatus.CANCELLED, vm.state.value.appointments.first { it.id == "a2" }.status)
    }

    @Test fun `X2 si alguna cita futura no se pudo cancelar se avisa`() {
        val outcome = com.barberia.feature.booking.domain.usecase.NoShowOutcome(penalized = true, cancelledFuture = 1, failedToCancel = 2)
        val state = com.barberia.feature.agenda.presentation.agenda.AgendaState(penaltyNotice = outcome)
        assertTrue(state.hasPendingCancellations)
    }

    @Test fun `A7 resumen y cambiar de dia`() {
        val vm = vm(StaffRole.OWNER)
        assertEquals(2, vm.state.value.summary.total)
        assertEquals(Money(30_000), vm.state.value.summary.expected)
        vm.onIntent(AgendaIntent.NextDay)
        assertEquals(monday.plusDays(1), vm.state.value.date)
        assertTrue(vm.state.value.appointments.isEmpty())
    }

    // ── Aceptar invitación (A1/A9) ────────────────────────────────────────────
    private val invites = FakeInviteRepository().apply {
        stored["MVK234"] = StaffInvite("MVK234", "t1", "b1", "Luis", Instant.parse("2026-11-20T00:00:00Z"), null)
    }

    @Test fun `A9 aceptar invitacion refresca la sesion para que aparezca el modo barbero`() {
        val session = FakeUserSession(user())
        val vm =
            RedeemInviteViewModel(
                ObserveSessionUserUseCase(session),
                RedeemBarberInviteUseCase(invites, FakeCatalogRepository(Catalog(emptyList(), listOf(Barber("b1", "Luis")), 1)), clock),
                RefreshSessionUseCase(session),
                com.barberia.core.session.EnterAsBarberUseCase(session)
            )
        vm.onIntent(RedeemInviteIntent.CodeChanged("mvk234"))
        vm.onIntent(RedeemInviteIntent.Redeem)
        assertEquals("Luis", vm.state.value.joinedAs)
        // BR-2-b: entra directo como barbero (no le pregunta Barbero / Cliente)
        assertEquals(listOf("enterAsBarber"), session.calls)
    }

    @Test fun `A8 invitacion invalida se muestra`() {
        val session = FakeUserSession(user())
        val vm =
            RedeemInviteViewModel(
                ObserveSessionUserUseCase(session),
                RedeemBarberInviteUseCase(invites, FakeCatalogRepository(Catalog(emptyList(), listOf(Barber("b1", "Luis")), 1)), clock),
                RefreshSessionUseCase(session),
                com.barberia.core.session.EnterAsBarberUseCase(session)
            )
        vm.onIntent(RedeemInviteIntent.CodeChanged("ZZZ999"))
        vm.onIntent(RedeemInviteIntent.Redeem)
        assertEquals(CatalogFailure.InviteInvalid, vm.state.value.failure)
        assertNull(vm.state.value.joinedAs)
    }

    @Test fun `AG-5 con un barbero a la vista se ofrecen sus huecos libres desde ahora`() {
        val tr = com.barberia.feature.catalog.domain.model.TimeRange::of
        val hours = com.barberia.feature.catalog.domain.model.WeeklySchedule(
            mapOf(java.time.DayOfWeek.MONDAY to listOf(tr("10:00", "14:00")), java.time.DayOfWeek.TUESDAY to listOf(tr("10:00", "12:00")))
        )
        val conHorario = FakeCatalogRepository(
            Catalog(
                listOf(com.barberia.feature.catalog.domain.model.Service("s1", "Corte", 30, Money(15_000))),
                listOf(Barber("b1", "Luis", schedule = hours), Barber("b2", "Pepe", schedule = hours)),
                1
            )
        )
        val vm = vm(StaffRole.OWNER, catalog = conHorario)
        // Con dos barberos a la vista no se sabe de quién es el hueco.
        assertEquals(emptyList<Any>(), vm.state.value.gaps)
        vm.onIntent(AgendaIntent.FilterBarber("b1"))
        // Son las 11:00: lo de antes ya pasó (su cita de las 10:00 también).
        assertEquals(listOf(tr("11:00", "14:00")), vm.state.value.gaps)
        vm.onIntent(AgendaIntent.SelectDate(monday.plusDays(1)))
        assertEquals(listOf(tr("10:00", "12:00")), vm.state.value.gaps)
        // Un día que ya pasó no ofrece huecos.
        vm.onIntent(AgendaIntent.SelectDate(monday.minusDays(7)))
        assertEquals(emptyList<Any>(), vm.state.value.gaps)
    }

    @Test fun `AG-7 al agregar un producto a la cita se ven las piezas que quedan si el dueno las controla`() {
        val vm = vm(StaffRole.OWNER)
        assertNull(vm.state.value.stockLeft(cera)) // sin controlar: no se dice
        runBlocking { bookings.setStock("t1", cera.id, 5) }
        assertEquals(5, vm.state.value.stockLeft(cera))
        runBlocking { bookings.setStock("t1", cera.id, -2) }
        assertEquals(0, vm.state.value.stockLeft(cera)) // vendido de más: se ve 0
    }

    @Test fun `AG-6 arriba se dice cuantos cortes caben en lo libre, de todos los barberos o del filtrado`() {
        val tr = com.barberia.feature.catalog.domain.model.TimeRange::of
        val hours = com.barberia.feature.catalog.domain.model.WeeklySchedule(
            mapOf(java.time.DayOfWeek.MONDAY to listOf(tr("10:00", "14:00")))
        )
        val conHorario = FakeCatalogRepository(
            Catalog(
                listOf(com.barberia.feature.catalog.domain.model.Service("s1", "Corte", 30, Money(15_000))),
                listOf(Barber("b1", "Luis", schedule = hours), Barber("b2", "Pepe", schedule = hours)),
                1
            )
        )
        val vm = vm(StaffRole.OWNER, catalog = conHorario)
        // Son las 11:00: Luis tiene libre 11–14 (6 cortes de 30 min) y Pepe lo mismo menos su cita de las 12:00 (5).
        assertEquals(
            com.barberia.feature.agenda.presentation.agenda.FreeTime(minutes = 330, fits = 11, serviceMinutes = 30),
            vm.state.value.freeTime
        )
        vm.onIntent(AgendaIntent.FilterBarber("b1"))
        assertEquals(
            com.barberia.feature.agenda.presentation.agenda.FreeTime(minutes = 180, fits = 6, serviceMinutes = 30),
            vm.state.value.freeTime
        )
        assertEquals(6, vm.state.value.fitsIn(tr("11:00", "14:00")))
        vm.onIntent(AgendaIntent.SelectDate(monday.minusDays(7)))
        assertNull(vm.state.value.freeTime)
    }

    @Test fun `R-2 en tableta se elige una cita para el detalle, por defecto la de ahora`() {
        val vm = vm(StaffRole.OWNER)
        // a1 (10:00) ya empezó: es la de «Ahora».
        assertEquals("a1", vm.state.value.selected?.id)
        vm.onIntent(AgendaIntent.Select("a2"))
        assertEquals("a2", vm.state.value.selected?.id)
        // Otro día: la elegida ya no está y se toma la primera de ese día (aquí ninguna).
        vm.onIntent(AgendaIntent.SelectDate(monday.plusDays(1)))
        assertEquals(null, vm.state.value.selected)
        vm.onIntent(AgendaIntent.SelectDate(monday))
        assertEquals("a1", vm.state.value.selected?.id)
    }

    @Test fun `MOV-1 se puede mover una cita reservada que aun no empieza`() {
        val s = vm(StaffRole.OWNER).state.value
        val past = s.appointments.first { it.id == "a1" } // 10:00, ya empezó
        val next = s.appointments.first { it.id == "a2" } // 12:00
        assertEquals(false, s.canMove(past))
        assertEquals(true, s.canMove(next))
        assertEquals(false, s.canMove(next.copy(status = AppointmentStatus.PENDING)))
    }

    // ── MOV-2: barbero enfermo ───────────────────────────────────────────────
    private val week = com.barberia.feature.catalog.domain.model.WeeklySchedule(
        mapOf(
            java.time.DayOfWeek.MONDAY to listOf(
                com.barberia.feature.catalog.domain.model.TimeRange.of("10:00", "14:00")
            )
        )
    )
    private val working = FakeCatalogRepository(
        Catalog(
            listOf(com.barberia.feature.catalog.domain.model.Service("s1", "Corte", 30, Money(15_000))),
            listOf(Barber("b1", "Luis", schedule = week), Barber("b2", "Pepe", schedule = week), Barber("b3", "Toño")),
            1
        )
    )

    @Test fun `MOV-2 el duenio pasa las citas de un barbero a otro que trabaja ese dia`() {
        val vm = vm(StaffRole.OWNER, catalog = working)
        assertEquals(emptyList<Barber>(), vm.state.value.reassignTargets) // sin filtro no se ofrece
        vm.onIntent(AgendaIntent.FilterBarber("b2"))
        // Toño no trabaja los lunes.
        assertEquals(listOf("b1"), vm.state.value.reassignTargets.map { it.id })
        vm.onIntent(AgendaIntent.OpenReassign)
        assertTrue(vm.state.value.reassignOpen)
        vm.onIntent(AgendaIntent.ReassignTo("b1"))
        val r = vm.state.value.reassignResult!!
        assertEquals("Luis" to 1, r.toName to r.moved)
        assertEquals(emptyList<Appointment>(), r.notMoved)
        assertFalse(vm.state.value.reassignOpen)
        assertEquals(AppointmentStatus.CANCELLED, bookings.created.first { it.id == "a2" }.status)
        assertEquals("b1", bookings.created.first { it.movedFrom == "a2" }.barberId)
        vm.onIntent(AgendaIntent.DismissFailure)
        assertNull(vm.state.value.reassignResult)
    }

    @Test fun `MOV-2 el barbero no pasa sus citas a otro`() {
        val vm = vm(StaffRole.BARBER, barberId = "b2", catalog = working)
        assertEquals(emptyList<Barber>(), vm.state.value.reassignTargets)
    }

    // ── TARDE-1: la cita se atrasa ───────────────────────────────────────────
    @Test fun `TARDE-1 el cliente avisa que llega tarde y se recorren su cita y la que se encima`() {
        runBlocking { bookings.book(appt("a3", "b2", 750, "2026-11-16T18:30:00Z")) } // 12:30, pegada a la de 12:00
        val vm = vm(StaffRole.OWNER, catalog = working)
        val a2 = vm.state.value.appointments.first { it.id == "a2" }
        assertTrue(vm.state.value.canDelay(a2))
        vm.onIntent(AgendaIntent.OpenDelay("a2"))
        assertEquals("a2", vm.state.value.delaying?.id)
        assertEquals(listOf("a2" to 735, "a3" to 765), vm.state.value.delayPreview(15).map { it.first.id to it.second })
        vm.onIntent(AgendaIntent.DelayBy(15))
        assertEquals(2, vm.state.value.shiftResult?.moved)
        assertNull(vm.state.value.delaying)
        assertEquals(735, bookings.created.first { it.movedFrom == "a2" }.startMinute)
        assertEquals(765, bookings.created.first { it.movedFrom == "a3" }.startMinute)
    }

    @Test fun `TARDE-1 una cita de otro dia no se atrasa`() {
        val vm = vm(StaffRole.OWNER, catalog = working)
        val a2 = vm.state.value.appointments.first { it.id == "a2" }
        assertFalse(vm.state.value.canDelay(a2.copy(date = monday.plusDays(1))))
    }

    // ── PROP-1: propina ──────────────────────────────────────────────────────
    @Test fun `PROP-1 en una cita atendida se pone la propina una vez y suma al mes de su barbero`() {
        val vm = vm(StaffRole.OWNER)
        val a1 = vm.state.value.appointments.first { it.id == "a1" }
        assertFalse(vm.state.value.canTip(a1)) // aún reservada
        vm.onIntent(AgendaIntent.Complete("a1"))
        val done = vm.state.value.appointments.first { it.id == "a1" }
        assertTrue(vm.state.value.canTip(done))
        vm.onIntent(AgendaIntent.OpenTip("a1"))
        assertEquals("a1", vm.state.value.tipping?.id)
        vm.onIntent(AgendaIntent.TipPesos(50))
        assertNull(vm.state.value.tipping)
        val withTip = vm.state.value.appointments.first { it.id == "a1" }
        assertEquals(Money(5_000), withTip.tip)
        assertFalse(vm.state.value.canTip(withTip))
        assertFalse(vm.state.value.canUndo(withTip)) // la propina quedaría sumada
        val month = bookings.sales.value["t1" to java.time.YearMonth.of(2026, 11)]
        assertEquals(mapOf("b1" to Money(5_000)), month?.tipsByBarber)
    }

    @Test fun `PROP-1 una cantidad fuera de rango no se guarda y el dialogo sigue abierto`() {
        val vm = vm(StaffRole.OWNER)
        vm.onIntent(AgendaIntent.Complete("a1"))
        vm.onIntent(AgendaIntent.OpenTip("a1"))
        vm.onIntent(AgendaIntent.TipPesos(0))
        assertEquals("a1", vm.state.value.tipping?.id)
        assertNull(vm.state.value.appointments.first { it.id == "a1" }.tip)
        vm.onIntent(AgendaIntent.DismissTip)
        assertNull(vm.state.value.tipping)
    }
}
