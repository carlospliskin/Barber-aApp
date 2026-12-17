package com.barberia.feature.booking.presentation

import app.cash.turbine.test
import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.StaffRole
import com.barberia.core.session.testing.FakeUserSession
import com.barberia.core.session.testing.user
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.BookingPolicy
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.testing.FakeJoinedStore
import com.barberia.feature.booking.domain.usecase.BookAppointmentUseCase
import com.barberia.feature.booking.domain.usecase.CancelAppointmentUseCase
import com.barberia.feature.booking.domain.usecase.GetAvailableSlotsUseCase
import com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.JoinBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.LeaveBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.ObserveJoinedBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.ObserveMyAppointmentsUseCase
import com.barberia.feature.booking.presentation.book.BookingEffect
import com.barberia.feature.booking.presentation.book.BookingIntent
import com.barberia.feature.booking.presentation.book.BookingViewModel
import com.barberia.feature.booking.presentation.client.ClientHomeIntent
import com.barberia.feature.booking.presentation.client.ClientHomeViewModel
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
import java.util.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BookingPresentationTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private val zone = ZoneId.of("America/Mexico_City")
    private val clock = Clock.fixed(Instant.parse("2026-11-16T14:00:00Z"), ZoneId.of("UTC")) // lunes 08:00 CDMX
    private val monday = LocalDate.of(2026, 11, 16)
    private val policy = BookingPolicy()
    private val gold = Barbershop("t1", "Barber Gold", zone, shareCode = null)

    private val luis = Barber("b1", "Luis", schedule = WeeklySchedule(mapOf(DayOfWeek.MONDAY to listOf(TimeRange.of("10:00", "12:00")))))
    private val corte = Service("s1", "Corte", 30, Money(15_000))
    private val barba = Service("s2", "Barba", 60, Money(9_000))
    private val catalog = FakeCatalogRepository(Catalog(listOf(corte, barba), listOf(luis), 1))
    private val bookings = FakeBookingRepository().apply {
        barbershops["t1"] = gold
        shareCodes["ABC234"] = "t1"
    }
    private val store = FakeJoinedStore()
    private val session = FakeUserSession(user())
    private var n = 0
    private val reminders = com.barberia.feature.booking.domain.testing.FakeReminderScheduler()
    private val lastVisits = com.barberia.feature.booking.domain.testing.FakeLastVisitStore()
    private val revisits = com.barberia.feature.booking.domain.testing.FakeRevisitScheduler()

    private val cutPhotoStore = com.barberia.feature.booking.domain.testing.FakeCutPhotoStore()

    private fun clientHome(clock: Clock = this.clock) = ClientHomeViewModel(
        ObserveSessionUserUseCase(session),
        ObserveJoinedBarbershopUseCase(bookings, store),
        JoinBarbershopUseCase(bookings, store),
        LeaveBarbershopUseCase(bookings, store),
        ObserveMyAppointmentsUseCase(bookings, clock),
        CancelAppointmentUseCase(bookings, policy, clock),
        clock,
        com.barberia.feature.booking.domain.usecase.SyncRemindersUseCase(reminders, clock),
        com.barberia.feature.booking.domain.usecase.CancelReminderUseCase(reminders),
        policy,
        com.barberia.feature.booking.domain.usecase.RememberLastVisitUseCase(lastVisits),
        com.barberia.feature.booking.domain.usecase.ObserveLastVisitUseCase(lastVisits),
        com.barberia.feature.booking.domain.usecase.SyncRevisitReminderUseCase(revisits, clock),
        ObserveCatalogUseCase(catalog),
        com.barberia.feature.booking.domain.usecase.ConfirmAttendanceUseCase(bookings, clock),
        com.barberia.feature.booking.domain.usecase.AnnounceOnTheWayUseCase(bookings, clock),
        com.barberia.feature.booking.domain.usecase.AnnounceLateUseCase(bookings, clock),
        com.barberia.feature.booking.domain.usecase.AnnounceEtaUseCase(bookings, clock),
        com.barberia.feature.booking.domain.usecase.RestoreLastVisitUseCase(lastVisits, bookings),
        com.barberia.feature.booking.domain.usecase.PendingRatingUseCase(lastVisits, bookings, clock),
        com.barberia.feature.booking.domain.usecase.RateVisitUseCase(bookings, lastVisits, clock),
        com.barberia.feature.booking.domain.usecase.SkipRatingUseCase(lastVisits),
        com.barberia.feature.booking.domain.usecase.CutPhotosUseCase(cutPhotoStore, clock),
        com.barberia.feature.booking.domain.usecase.AttachCutPhotoUseCase(cutPhotoStore, clock),
        com.barberia.feature.booking.domain.usecase.RemoveCutPhotoUseCase(cutPhotoStore)
    )

    private fun booking() = BookingViewModel(
        ObserveSessionUserUseCase(session),
        ObserveJoinedBarbershopUseCase(bookings, store),
        ObserveCatalogUseCase(catalog),
        GetAvailableSlotsUseCase(catalog, bookings, policy, clock),
        BookAppointmentUseCase(catalog, bookings, policy, clock) { "cita-${++n}" },
        policy,
        clock,
        ObserveMyAppointmentsUseCase(bookings, clock),
        com.barberia.feature.booking.domain.usecase.RescheduleAppointmentUseCase(
            BookAppointmentUseCase(catalog, bookings, policy, clock) { "cita-${++n}" },
            bookings,
            policy,
            clock
        )
    )

    // ── Home del cliente ──────────────────────────────────────────────────────
    @Test fun `sin barberia pide el codigo y al unirse la muestra`() {
        val vm = clientHome()
        assertNull(vm.state.value.shop)
        vm.onIntent(ClientHomeIntent.CodeChanged("abc234"))
        vm.onIntent(ClientHomeIntent.Join)
        assertEquals("Barber Gold", vm.state.value.shop?.name)
    }

    @Test fun `HR-1 el cliente ve si su barberia esta abierta y cuando abre`() {
        val vm = clientHome()
        vm.onIntent(ClientHomeIntent.CodeChanged("abc234"))
        vm.onIntent(ClientHomeIntent.Join)
        // Lunes 08:00 y Luis entra a las 10:00.
        assertEquals(com.barberia.feature.catalog.domain.model.OpenStatus.Closed(monday, 600), vm.state.value.openStatus)
        assertEquals(1, vm.state.value.hours?.days?.size)
    }

    @Test fun `si falla Mis citas se dice el motivo y la app no se cae`() {
        store.saved["uid-1"] = "t1"
        bookings.agendaError = com.barberia.feature.booking.domain.model.BookingFailure.NoAccess
        val vm = clientHome()
        assertEquals(com.barberia.feature.booking.domain.model.BookingFailure.NoAccess, vm.state.value.failure)
    }

    @Test fun `tras un error en Mis citas, unirse a otra barberia vuelve a cargar`() = runTest {
        store.saved["uid-1"] = "t1"
        bookings.agendaError = BookingFailure.NoConnection
        val vm = clientHome()
        assertEquals(BookingFailure.NoConnection, vm.state.value.failure)
        bookings.agendaError = null
        bookings.book(
            com.barberia.feature.booking.domain.model.Appointment(
                "x1", "t1", "uid-1", "Ana", "b1", "Luis", "s1", "Corte", Money(100), monday.plusDays(1), 600, 630,
                com.barberia.feature.booking.domain.model.AppointmentStatus.BOOKED, clock.instant().plusSeconds(86_400)
            )
        )
        store.save("uid-1", null)
        store.save("uid-1", "t1")
        assertEquals(listOf("x1"), vm.state.value.appointments.map { it.id })
    }

    @Test fun `A7-c la barberia guardada ya no existe se avisa y pide codigo`() {
        store.saved["uid-1"] = "borrada"
        val vm = clientHome()
        assertNull(vm.state.value.shop)
        assertEquals(com.barberia.feature.booking.domain.model.BookingFailure.ShopGone, vm.state.value.failure)
    }

    @Test fun `solo se ofrece cancelar mientras falten mas de 2 horas`() {
        val start = { h: Long -> clock.instant().plusSeconds(h * 3600) }
        val appt = com.barberia.feature.booking.domain.model.Appointment(
            "a1", "t1", "uid-1", "Ana", "b1", "Luis", "s1", "Corte", Money(100), monday, 600, 630,
            com.barberia.feature.booking.domain.model.AppointmentStatus.BOOKED, start(3)
        )
        val state = clientHome().state.value
        assertTrue(state.canCancel(appt))
        assertFalse(state.canCancel(appt.copy(startsAt = start(1)))) // ya empezó o está por empezar
        assertFalse(state.canCancel(appt.copy(startsAt = start(-1))))
        // una que ya pasó no dice "faltan menos de 2 horas"
        assertFalse(state.hasStarted(appt.copy(startsAt = start(1))))
        assertTrue(state.hasStarted(appt.copy(startsAt = start(-1))))
    }

    @Test fun `R-1 la proxima cita es la reservada mas cercana que no ha terminado y el resto va aparte`() {
        val start = { h: Long -> clock.instant().plusSeconds(h * 3600) }
        val base = com.barberia.feature.booking.domain.model.Appointment(
            "a1", "t1", "uid-1", "Ana", "b1", "Luis", "s1", "Corte", Money(100), monday, 600, 630,
            com.barberia.feature.booking.domain.model.AppointmentStatus.BOOKED, start(48)
        )
        val enCurso = base.copy(id = "curso", startsAt = clock.instant().minusSeconds(10 * 60)) // dura 30 min
        val terminada = base.copy(id = "fin", startsAt = start(-2))
        val cancelada = base.copy(
            id = "cx",
            status = com.barberia.feature.booking.domain.model.AppointmentStatus.CANCELLED,
            startsAt = start(1)
        )
        val luego = base.copy(id = "luego", startsAt = start(5))
        val state = clientHome().state.value.copy(appointments = listOf(base, terminada, cancelada, luego, enCurso))

        assertEquals("curso", state.next?.id) // la que está en curso sigue siendo "la próxima" hasta que termina
        assertEquals(listOf("a1", "fin", "cx", "luego"), state.others.map { it.id })
        assertEquals(0L, state.minutesToNext()) // ya empezó

        val sinCurso = state.copy(appointments = listOf(base, luego))
        assertEquals("luego", sinCurso.next?.id)
        // MC-2: las demás que siguen activas se ven en el inicio (no las canceladas ni las que ya terminaron).
        assertEquals(listOf("luego", "a1"), state.alsoUpcoming.map { it.id }) // de la más cercana a la más lejana
        assertEquals(emptyList<String>(), sinCurso.copy(appointments = listOf(luego)).alsoUpcoming.map { it.id })
        assertEquals(300L, sinCurso.minutesToNext())
        assertNull(state.copy(appointments = listOf(terminada, cancelada)).next)
        assertNull(state.copy(appointments = emptyList()).minutesToNext())
    }

    @Test fun `R-1 Tick actualiza la hora para la cuenta regresiva`() {
        var now = clock.instant()
        val moving = object : Clock() {
            override fun getZone() = ZoneId.of("UTC")
            override fun withZone(zone: ZoneId?) = this
            override fun instant() = now
        }
        val vm = clientHome(moving)
        now = now.plusSeconds(120)
        vm.onIntent(ClientHomeIntent.Tick)
        assertEquals(now, vm.state.value.now)
    }

    @Test fun `Q-R al escanear el QR de la barberia se une sola`() {
        val vm = clientHome()
        vm.onIntent(ClientHomeIntent.Scanned(com.barberia.feature.booking.domain.usecase.ShareCodes.link("ABC234")))
        assertEquals("Barber Gold", vm.state.value.shop?.name)
        assertEquals("t1", store.saved["uid-1"])
    }

    @Test fun `REF-1 al unirse con la invitacion de otro cliente se anota quien invito`() {
        val vm = clientHome()
        vm.onIntent(ClientHomeIntent.Scanned(com.barberia.feature.booking.domain.usecase.ShareCodes.inviteLink("ABC234", "cli")))
        assertEquals("t1", store.saved["uid-1"])
        assertEquals(listOf(Triple("t1", "uid-1", "cli")), bookings.referralsRecorded)
    }

    @Test fun `REF-1 el enlace pendiente tambien trae quien invito (enlace o Play)`() {
        val pending = com.barberia.feature.booking.presentation.client.PendingShareCode()
        pending.offer("barberia://unirse?c=abc234&r=cli")
        assertEquals("ABC234", pending.consume())
        assertEquals("cli", pending.takeReferrer())
        assertNull(pending.takeReferrer())
        pending.offer("c=ABC234&r=leo") // referrer de Google Play
        assertEquals("ABC234", pending.consume())
        assertEquals("leo", pending.takeReferrer())
    }

    @Test fun `Q-R un QR que no es de una barberia avisa y no se une`() {
        val vm = clientHome()
        vm.onIntent(ClientHomeIntent.Scanned("https://example.com"))
        assertEquals(BookingFailure.NotShareQr, vm.state.value.failure)
        assertNull(vm.state.value.shop)
    }

    @Test fun `Q-R el codigo pendiente (enlace que abrio la app) se usa una sola vez`() {
        val pending = com.barberia.feature.booking.presentation.client.PendingShareCode()
        pending.offer("barberia://unirse?c=abc234")
        assertEquals("ABC234", pending.consume())
        assertNull(pending.consume())
        pending.offer("https://example.com")
        assertNull(pending.consume())
    }

    @Test fun `codigo invalido se muestra sin salir`() {
        val vm = clientHome()
        vm.onIntent(ClientHomeIntent.CodeChanged("ZZZ999"))
        vm.onIntent(ClientHomeIntent.Join)
        assertEquals(BookingFailure.InvalidCode, vm.state.value.failure)
        assertNull(store.saved["uid-1"])
    }

    @Test fun `LIC-2 si la barberia no recibe reservas se avisa desde el inicio`() = runTest {
        val vencida = com.barberia.feature.license.domain.ShopLicense(
            com.barberia.feature.license.domain.LicenseStatus.TRIAL,
            com.barberia.feature.license.domain.LicensePlan.TRIAL,
            Instant.parse("2026-11-01T00:00:00Z")
        )
        bookings.barbershops["t1"] = gold.copy(license = vencida)
        store.save("uid-1", "t1")
        assertFalse(booking().state.value.takesBookings)
    }

    @Test fun `LIC-2 con licencia vigente no hay aviso`() = runTest {
        val vigente = com.barberia.feature.license.domain.LicensePolicy.newTrial(Instant.parse("2026-11-10T00:00:00Z"))
        bookings.barbershops["t1"] = gold.copy(license = vigente)
        store.save("uid-1", "t1")
        assertTrue(booking().state.value.takesBookings)
    }

    // ── SUG-1 + REM-1: corte sugerido y recordatorio para volver ───────────────
    private fun lastVisit(daysAgo: Long) = com.barberia.feature.booking.domain.model.LastVisit(
        "old",
        "s1",
        "Corte",
        "Mid fade",
        "b1",
        "Luis",
        monday.minusDays(daysAgo)
    )

    @Test fun `SUG-1-b a quien nunca ha ido se le sugiere el estilo mas pedido con el nombre del servicio`() = runTest {
        bookings.barbershops["t1"] = gold.copy(popular = com.barberia.feature.booking.domain.model.PopularStyle("s1", "Mid fade"))
        store.save("uid-1", "t1")
        val s = clientHome().state.value
        assertNull(s.suggestion)
        assertEquals("Mid fade", s.popular?.style?.style)
        assertEquals("Corte", s.popular?.serviceName)
    }

    @Test fun `SUG-1-b no se sugiere si ya fue, si el servicio ya no existe o si no hay mas pedido`() = runTest {
        store.save("uid-1", "t1")
        lastVisits.save("uid-1", "t1", lastVisit(20))
        bookings.barbershops["t1"] = gold.copy(popular = com.barberia.feature.booking.domain.model.PopularStyle("s1", "Mid fade"))
        assertNull(clientHome().state.value.popular)
        lastVisits.data.value = emptyMap()
        bookings.barbershops["t1"] = gold.copy(popular = com.barberia.feature.booking.domain.model.PopularStyle("viejo", "Mid fade"))
        assertNull(clientHome().state.value.popular)
        bookings.barbershops["t1"] = gold
        assertNull(clientHome().state.value.popular)
    }

    @Test fun `SUG-1 sin cita se sugiere su ultimo corte y se programa el recordatorio`() = runTest {
        store.save("uid-1", "t1")
        lastVisits.save("uid-1", "t1", lastVisit(20))
        val s = clientHome().state.value
        assertEquals(20L, s.suggestion?.daysSince)
        assertEquals("Mid fade", s.suggestion?.last?.style)
        // 21 días después de la visita (mañana) a las 10:00 de la barbería
        assertEquals(monday.plusDays(1).atTime(10, 0).atZone(zone).toInstant(), revisits.scheduled?.first)
    }

    @Test fun `SUG-1-c en un telefono nuevo el ultimo corte sale de su ficha`() = runTest {
        store.save("uid-1", "t1")
        val done = com.barberia.feature.booking.domain.model.Appointment(
            "a0", "t1", "uid-1", "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), monday.minusDays(20), 600, 630,
            AppointmentStatus.COMPLETED, monday.minusDays(20).atTime(10, 0).atZone(zone).toInstant(), style = "Mid fade"
        )
        bookings.book(done)
        bookings.clients["uid-1"] =
            com.barberia.feature.booking.domain.model.ClientRecord("uid-1", "Ana", 1, 0, 0, null, lastAppointmentId = "a0")
        val s = clientHome().state.value
        assertEquals(20L, s.suggestion?.daysSince)
        assertEquals("Mid fade", s.suggestion?.last?.style)
    }

    @Test fun `SUG-1 con cita reservada no se sugiere nada, se guarda como ultima visita y se quita el recordatorio`() = runTest {
        store.save("uid-1", "t1")
        lastVisits.save("uid-1", "t1", lastVisit(20))
        bookings.book(
            com.barberia.feature.booking.domain.model.Appointment(
                "a1", "t1", "uid-1", "Ana", "b1", "Luis", "s2", "Barba", Money(9_000), monday, 600, 660,
                com.barberia.feature.booking.domain.model.AppointmentStatus.BOOKED, clock.instant().plusSeconds(7200)
            )
        )
        val s = clientHome().state.value
        assertNull(s.suggestion)
        assertNull(revisits.scheduled)
        assertEquals("a1", lastVisits.get("uid-1", "t1")?.appointmentId)
    }

    @Test fun `SUG-1 reservar de nuevo llega con servicio, estilo y barbero elegidos`() = runTest {
        catalog.stored.value = Catalog(listOf(corte.copy(styles = listOf("Mid fade")), barba), listOf(luis), 2)
        store.save("uid-1", "t1")
        val b = booking()
        b.onIntent(BookingIntent.Prefill("s1", "Mid fade", "b1"))
        assertEquals("s1", b.state.value.selectedServiceId)
        assertEquals("Mid fade", b.state.value.selectedStyle)
        assertEquals("b1", b.state.value.selectedBarberId)
    }

    @Test fun `SRV-2 reservar lo mismo llega con los dos servicios`() = runTest {
        store.save("uid-1", "t1")
        val b = booking()
        b.onIntent(BookingIntent.Prefill("s1", null, "b1", secondServiceId = "s2"))
        assertEquals("s2", b.state.value.secondServiceId)
        b.onIntent(BookingIntent.Prefill("s1", null, "b1", secondServiceId = "s9")) // ya no existe: solo el primero
        assertNull(b.state.value.secondServiceId)
    }

    @Test fun `SUG-1 si el estilo o el barbero ya no existen se elige solo el servicio`() = runTest {
        store.save("uid-1", "t1")
        val b = booking()
        b.onIntent(BookingIntent.Prefill("s1", "Mohicano", "b9"))
        assertEquals("s1", b.state.value.selectedServiceId)
        assertNull(b.state.value.selectedStyle)
        assertNull(b.state.value.selectedBarberId)
        b.onIntent(BookingIntent.Prefill("s9", null, null)) // servicio que ya no existe: no se elige nada
        assertEquals("s1", b.state.value.selectedServiceId)
    }

    // ── PROD-1: extras ────────────────────────────────────────────────────────
    private val cera = com.barberia.feature.catalog.domain.model.Extra("x1", "Cera", Money(18_000))
    private val masaje = com.barberia.feature.catalog.domain.model.Extra("x2", "Masaje", Money(8_000), 30, occupiesBarber = true)

    @Test fun `PROD-1 el cliente agrega extras, ve el total y se guardan en la cita`() = runTest {
        catalog.stored.value = Catalog(listOf(corte, barba), listOf(luis), 2, extras = listOf(cera, masaje))
        store.save("uid-1", "t1")
        val b = booking()
        assertEquals(listOf(cera, masaje), b.state.value.extras)
        b.onIntent(BookingIntent.SelectService("s1"))
        b.onIntent(BookingIntent.ToggleExtra("x1"))
        assertEquals(Money(15_000 + 18_000), b.state.value.total)
        b.onIntent(BookingIntent.SelectBarber("b1"))
        b.onIntent(BookingIntent.SelectDate(monday))
        b.onIntent(BookingIntent.SelectSlot(600))
        b.onIntent(BookingIntent.Confirm)
        assertEquals(listOf("Cera"), bookings.created.single().extras.map { it.name })
    }

    @Test fun `SRV-2 un segundo servicio suma total y tiempo, se guarda en la cita y tocarlo otra vez lo quita`() = runTest {
        store.save("uid-1", "t1")
        val b = booking()
        b.onIntent(BookingIntent.SelectService("s1"))
        assertEquals(listOf(barba), b.state.value.secondOptions) // los demás servicios
        b.onIntent(BookingIntent.ToggleSecondService("s2"))
        assertEquals(Money(15_000 + 9_000), b.state.value.total)
        assertEquals("Corte + Barba", b.state.value.selectedService?.name)
        b.onIntent(BookingIntent.SelectBarber("b1"))
        b.onIntent(BookingIntent.SelectDate(monday))
        assertEquals(30 + 60, b.state.value.selectedService?.durationMinutes)
        b.onIntent(BookingIntent.SelectSlot(600))
        b.onIntent(BookingIntent.Confirm)
        assertEquals(listOf("s1", "s2"), bookings.created.single().serviceIds)
        // quitarlo
        b.onIntent(BookingIntent.ToggleSecondService("s2"))
        assertEquals(null, b.state.value.secondServiceId)
        // elegir como principal el que era segundo lo quita de segundo
        b.onIntent(BookingIntent.ToggleSecondService("s2"))
        b.onIntent(BookingIntent.SelectService("s2"))
        assertEquals(null, b.state.value.secondServiceId)
    }

    @Test fun `B5-b con el maximo de citas avisa y no borra la hora elegida`() = runTest {
        catalog.stored.value = Catalog(listOf(corte, barba), listOf(luis), 2)
        store.save("uid-1", "t1")
        bookings.activeOverride = 2
        val b = booking()
        b.onIntent(BookingIntent.SelectService("s1"))
        b.onIntent(BookingIntent.SelectBarber("b1"))
        b.onIntent(BookingIntent.SelectDate(monday))
        b.onIntent(BookingIntent.SelectSlot(600))
        b.onIntent(BookingIntent.Confirm)
        assertEquals(BookingFailure.TooManyActive, b.state.value.failure)
        assertEquals(600, b.state.value.selectedSlot)
        assertTrue(bookings.created.isEmpty())
    }

    @Test fun `PROD-1 un extra que ocupa al barbero recalcula horarios y quita la hora elegida`() = runTest {
        catalog.stored.value = Catalog(listOf(corte, barba), listOf(luis), 2, extras = listOf(cera, masaje))
        store.save("uid-1", "t1")
        val b = booking()
        b.onIntent(BookingIntent.SelectService("s1"))
        b.onIntent(BookingIntent.SelectBarber("b1"))
        b.onIntent(BookingIntent.SelectDate(monday))
        assertTrue(690 in b.state.value.slots) // 11:30 cabe con 30 min (turno hasta 12:00)
        b.onIntent(BookingIntent.SelectSlot(690))
        b.onIntent(BookingIntent.ToggleExtra("x2"))
        assertFalse(690 in b.state.value.slots) // con masaje son 60 min: ya no cabe
        assertNull(b.state.value.selectedSlot)
        b.onIntent(BookingIntent.ToggleExtra("x2"))
        assertTrue(b.state.value.selectedExtraIds.isEmpty())
    }

    @Test fun `R-14 el cliente elige estilo y se guarda en la cita`() = runTest {
        catalog.stored.value = Catalog(listOf(corte.copy(styles = listOf("Mid fade", "Low fade")), barba), listOf(luis), 2)
        store.save("uid-1", "t1")
        val b = booking()
        b.onIntent(BookingIntent.SelectService("s1"))
        b.onIntent(BookingIntent.SelectStyle("Mid fade"))
        assertEquals("Mid fade", b.state.value.selectedStyle)
        b.onIntent(BookingIntent.SelectBarber("b1"))
        b.onIntent(BookingIntent.SelectDate(monday))
        b.onIntent(BookingIntent.SelectSlot(600))
        b.onIntent(BookingIntent.Confirm)
        assertEquals("Mid fade", bookings.created.single().style)
    }

    @Test fun `R-14 cambiar de servicio borra el estilo elegido`() = runTest {
        catalog.stored.value = Catalog(listOf(corte.copy(styles = listOf("Mid fade")), barba), listOf(luis), 2)
        store.save("uid-1", "t1")
        val b = booking()
        b.onIntent(BookingIntent.SelectService("s1"))
        b.onIntent(BookingIntent.SelectStyle("Mid fade"))
        b.onIntent(BookingIntent.SelectService("s2"))
        assertNull(b.state.value.selectedStyle)
    }

    @Test fun `MAX-1 con limite 1 de la barberia, la segunda cita no pasa`() = runTest {
        bookings.barbershops["t1"] = gold.copy(maxActive = 1)
        store.save("uid-1", "t1")
        val b = booking()
        b.onIntent(BookingIntent.SelectService("s1"))
        b.onIntent(BookingIntent.SelectBarber("b1"))
        b.onIntent(BookingIntent.SelectDate(monday))
        b.onIntent(BookingIntent.SelectSlot(600))
        b.onIntent(BookingIntent.Confirm)
        assertEquals(1, bookings.created.size)
        val b2 = booking()
        b2.onIntent(BookingIntent.SelectService("s1"))
        b2.onIntent(BookingIntent.SelectBarber("b1"))
        b2.onIntent(BookingIntent.SelectDate(monday))
        b2.onIntent(BookingIntent.SelectSlot(660))
        b2.onIntent(BookingIntent.Confirm)
        assertEquals(com.barberia.feature.booking.domain.model.BookingFailure.TooManyActive, b2.state.value.failure)
    }

    @Test fun `NOTE-1 la nota opcional llega a la cita`() = runTest {
        store.save("uid-1", "t1")
        val b = booking()
        b.onIntent(BookingIntent.SelectService("s1"))
        b.onIntent(BookingIntent.SelectBarber("b1"))
        b.onIntent(BookingIntent.SelectDate(monday))
        b.onIntent(BookingIntent.SelectSlot(600))
        b.onIntent(BookingIntent.NoteChanged("Voy con prisa"))
        b.onIntent(BookingIntent.NoteChanged("Voy con prisa, traigo foto"))
        b.onIntent(BookingIntent.Confirm)
        assertEquals("Voy con prisa, traigo foto", bookings.created.single().note)
    }

    @Test fun `mis citas y cancelar`() = runTest {
        store.save("uid-1", "t1")
        val vm = clientHome()
        val b = booking()
        b.onIntent(BookingIntent.SelectService("s1"))
        b.onIntent(BookingIntent.SelectBarber("b1"))
        b.onIntent(BookingIntent.SelectDate(monday))
        b.onIntent(BookingIntent.SelectSlot(600))
        b.onIntent(BookingIntent.Confirm)
        assertEquals(1, vm.state.value.appointments.size)

        vm.onIntent(ClientHomeIntent.Cancel("cita-1"))
        assertEquals(AppointmentStatus.CANCELLED, bookings.created.single().status)
    }

    @Test fun `NS-3 con faltas la cita queda por aprobar, se ve en el inicio y se puede retirar`() = runTest {
        bookings.clients["uid-1"] = com.barberia.feature.booking.domain.model.ClientRecord("uid-1", "Ana", 1, 1, 0, null)
        store.save("uid-1", "t1")
        val vm = clientHome()
        val b = booking()
        b.onIntent(BookingIntent.SelectService("s1"))
        b.onIntent(BookingIntent.SelectBarber("b1"))
        b.onIntent(BookingIntent.SelectDate(monday))
        b.onIntent(BookingIntent.SelectSlot(600)) // faltan 2 h: una reservada ya no se cancelaria
        b.onIntent(BookingIntent.Confirm)
        val next = vm.state.value.next!!
        assertEquals(AppointmentStatus.PENDING, next.status)
        assertTrue(vm.state.value.canCancel(next))
        assertFalse(vm.state.value.canConfirm(next))
    }

    @Test fun `NS-4 voy en camino solo si la barberia tiene mapa, y guarda minutos sin coordenadas`() = runTest {
        store.save("uid-1", "t1")
        val vm = clientHome()
        val b = booking()
        b.onIntent(BookingIntent.SelectService("s1"))
        b.onIntent(BookingIntent.SelectBarber("b1"))
        b.onIntent(BookingIntent.SelectDate(monday))
        b.onIntent(BookingIntent.SelectSlot(600)) // 10:00; son las 08:00
        b.onIntent(BookingIntent.Confirm)
        val cita = vm.state.value.appointments.single()
        assertFalse(vm.state.value.canAnnounce(cita)) // faltan 2 h y la barbería no tiene mapa

        bookings.barbershops["t1"] =
            gold.copy(location = com.barberia.feature.booking.domain.model.ShopLocation("Centro", 19.4326, -99.1332))
        store.save("uid-1", "t1")
        val vm2 = clientHome(Clock.fixed(Instant.parse("2026-11-16T15:00:00Z"), ZoneId.of("UTC"))) // 09:00
        assertFalse(vm2.state.value.canAnnounce(cita)) // ETA-2: todavía no confirma que va
        vm2.onIntent(ClientHomeIntent.ConfirmAttendance(cita.id))
        assertTrue(vm2.state.value.canAnnounce(vm2.state.value.appointments.single()))
        vm2.onIntent(ClientHomeIntent.AnnounceOnTheWay(cita.id, 19.4026, -99.1332))
        val ot = vm2.state.value.appointments.single().onTheWay!!
        assertEquals(10, ot.etaMinutes)
        assertFalse(vm2.state.value.canAnnounce(vm2.state.value.appointments.single()))
    }

    private suspend fun visitedYesterday(): com.barberia.feature.booking.domain.model.Appointment {
        val a = com.barberia.feature.booking.domain.model.Appointment(
            "v1", "t1", "uid-1", "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), monday.minusDays(1), 600, 630,
            com.barberia.feature.booking.domain.model.AppointmentStatus.COMPLETED, Instant.parse("2026-11-15T16:00:00Z")
        )
        bookings.book(a)
        lastVisits.save("uid-1", "t1", com.barberia.feature.booking.domain.model.LastVisit.of(a))
        return a
    }

    @Test fun `RATE-1 al volver al inicio se le pregunta como le fue y califica de un toque`() = runTest {
        store.save("uid-1", "t1")
        visitedYesterday()
        val vm = clientHome()
        assertEquals("v1", vm.state.value.toRate?.id)
        vm.onIntent(ClientHomeIntent.RateVisit(5))
        assertNull(vm.state.value.toRate)
        assertEquals(5, vm.state.value.rated)
        assertEquals(5, bookings.appointment("t1", "v1").let { (it as com.barberia.core.common.AppResult.Success).value?.rating })
        assertNull(clientHome().state.value.toRate) // no se vuelve a preguntar
    }

    @Test fun `RATE-1 ahora no lo quita y no vuelve`() = runTest {
        store.save("uid-1", "t1")
        visitedYesterday()
        val vm = clientHome()
        vm.onIntent(ClientHomeIntent.SkipRating)
        assertNull(vm.state.value.toRate)
        assertNull(clientHome().state.value.toRate)
    }

    @Test fun `ETA-1 sin mapa de la barberia el cliente elige en cuanto llega`() = runTest {
        store.save("uid-1", "t1")
        val b = booking()
        b.onIntent(BookingIntent.SelectService("s1"))
        b.onIntent(BookingIntent.SelectBarber("b1"))
        b.onIntent(BookingIntent.SelectDate(monday))
        b.onIntent(BookingIntent.SelectSlot(600)) // 10:00
        b.onIntent(BookingIntent.Confirm)
        val vm = clientHome(Clock.fixed(Instant.parse("2026-11-16T15:30:00Z"), ZoneId.of("UTC"))) // 09:30
        // ETA-2: primero confirma que va; antes no se le pregunta en cuánto llega.
        assertFalse(vm.state.value.canSayEta(vm.state.value.appointments.single()))
        vm.onIntent(ClientHomeIntent.ConfirmAttendance(vm.state.value.appointments.single().id))
        val cita = vm.state.value.appointments.single()
        assertFalse(vm.state.value.canAnnounce(cita)) // sin coordenadas no hay GPS
        assertTrue(vm.state.value.canSayEta(cita))
        vm.onIntent(ClientHomeIntent.AnnounceEta(cita.id, 15))
        assertEquals(15, vm.state.value.appointments.single().onTheWay?.etaMinutes)
        assertFalse(vm.state.value.canSayEta(vm.state.value.appointments.single()))
    }

    @Test fun `LATE-1 el cliente avisa que llega 10 y luego 20 min tarde`() = runTest {
        store.save("uid-1", "t1")
        val b = booking()
        b.onIntent(BookingIntent.SelectService("s1"))
        b.onIntent(BookingIntent.SelectBarber("b1"))
        b.onIntent(BookingIntent.SelectDate(monday))
        b.onIntent(BookingIntent.SelectSlot(600)) // 10:00
        b.onIntent(BookingIntent.Confirm)
        val vm = clientHome(Clock.fixed(Instant.parse("2026-11-16T15:30:00Z"), ZoneId.of("UTC"))) // 09:30
        // ETA-2: «Llego tarde» también aparece hasta que confirma que va.
        assertEquals(emptyList<Int>(), vm.state.value.lateOptions(vm.state.value.appointments.single()))
        vm.onIntent(ClientHomeIntent.ConfirmAttendance(vm.state.value.appointments.single().id))
        val cita = vm.state.value.appointments.single()
        assertEquals(listOf(10, 20), vm.state.value.lateOptions(cita))
        vm.onIntent(ClientHomeIntent.AnnounceLate(cita.id, 10))
        assertEquals(10, vm.state.value.appointments.single().late?.minutes)
        assertEquals(listOf(20), vm.state.value.lateOptions(vm.state.value.appointments.single()))
        vm.onIntent(ClientHomeIntent.AnnounceLate(cita.id, 20))
        assertEquals(20, vm.state.value.appointments.single().late?.minutes)
        assertNull(vm.state.value.lateSendingId)
    }

    @Test fun `CUT-2 el cliente pone la foto del corte a su cita, la ve al volver y la quita`() = runTest {
        store.save("uid-1", "t1")
        val b = booking()
        b.onIntent(BookingIntent.SelectService("s1"))
        b.onIntent(BookingIntent.SelectBarber("b1"))
        b.onIntent(BookingIntent.SelectDate(monday))
        b.onIntent(BookingIntent.SelectSlot(600))
        b.onIntent(BookingIntent.Confirm)
        val vm = clientHome()
        val cita = vm.state.value.appointments.single()
        assertTrue(vm.state.value.acceptsCutPhoto(cita))

        vm.onIntent(ClientHomeIntent.CutPhotoPicked(cita.id, "content://camara/1"))
        assertEquals(setOf(cita.id), vm.state.value.cutPhotos.keys)
        assertNull(vm.state.value.cutPhotoSaving)
        assertEquals(setOf(cita.id), clientHome().state.value.cutPhotos.keys) // sigue ahí al volver a abrir

        vm.onIntent(ClientHomeIntent.RemoveCutPhoto(cita.id))
        assertTrue(vm.state.value.cutPhotos.isEmpty())
        assertTrue(clientHome().state.value.cutPhotos.isEmpty())
    }

    @Test fun `CUT-2 si la foto no se pudo leer se avisa en esa cita`() = runTest {
        store.save("uid-1", "t1")
        val b = booking()
        b.onIntent(BookingIntent.SelectService("s1"))
        b.onIntent(BookingIntent.SelectBarber("b1"))
        b.onIntent(BookingIntent.SelectDate(monday))
        b.onIntent(BookingIntent.SelectSlot(600))
        b.onIntent(BookingIntent.Confirm)
        val vm = clientHome()
        val cita = vm.state.value.appointments.single()
        cutPhotoStore.unreadable += "content://rota"
        vm.onIntent(ClientHomeIntent.CutPhotoPicked(cita.id, "content://rota"))
        assertEquals(cita.id, vm.state.value.cutPhotoFailed)
        assertTrue(vm.state.value.cutPhotos.isEmpty())
        vm.onIntent(ClientHomeIntent.CutPhotoUnavailable(cita.id))
        assertEquals(cita.id, vm.state.value.cutPhotoFailed)
    }

    @Test fun `NS-2 el cliente confirma que va y ya no se le vuelve a ofrecer`() = runTest {
        store.save("uid-1", "t1")
        val vm = clientHome()
        val b = booking()
        b.onIntent(BookingIntent.SelectService("s1"))
        b.onIntent(BookingIntent.SelectBarber("b1"))
        b.onIntent(BookingIntent.SelectDate(monday))
        b.onIntent(BookingIntent.SelectSlot(600))
        b.onIntent(BookingIntent.Confirm)
        val cita = vm.state.value.appointments.single()
        assertTrue(vm.state.value.canConfirm(cita))

        vm.onIntent(ClientHomeIntent.ConfirmAttendance(cita.id))
        val after = vm.state.value.appointments.single()
        assertTrue(after.confirmedAt != null)
        assertFalse(vm.state.value.canConfirm(after))
    }

    @Test fun `R-5 cancelar pide confirmacion y solo cancela al confirmar`() = runTest {
        store.save("uid-1", "t1")
        val vm = clientHome()
        val b = booking()
        b.onIntent(BookingIntent.SelectService("s1"))
        b.onIntent(BookingIntent.SelectBarber("b1"))
        b.onIntent(BookingIntent.SelectDate(monday))
        b.onIntent(BookingIntent.SelectSlot(TimeRange.parse("11:30"))) // faltan 3.5 h: se puede cancelar
        b.onIntent(BookingIntent.Confirm)

        vm.onIntent(ClientHomeIntent.AskCancel("cita-1"))
        assertEquals("cita-1", vm.state.value.confirmCancel?.id)
        assertEquals(AppointmentStatus.BOOKED, bookings.created.single().status) // todavía no

        vm.onIntent(ClientHomeIntent.DismissCancel)
        assertNull(vm.state.value.confirmCancel)
        assertEquals(AppointmentStatus.BOOKED, bookings.created.single().status)

        vm.onIntent(ClientHomeIntent.AskCancel("cita-1"))
        vm.onIntent(ClientHomeIntent.Cancel("cita-1"))
        assertNull(vm.state.value.confirmCancel)
        assertEquals(AppointmentStatus.CANCELLED, bookings.created.single().status)
    }

    @Test fun `R-5 no se pide confirmar una cita que ya no se puede cancelar`() {
        val vm = clientHome()
        vm.onIntent(ClientHomeIntent.AskCancel("no-existe"))
        assertNull(vm.state.value.confirmCancel)
    }

    // ── Reservar ──────────────────────────────────────────────────────────────
    @Test fun `solo ofrece servicios y barberos reservables y 14 dias desde hoy en la zona de la barberia`() {
        store.saved["uid-1"] = "t1"
        val vm = booking()
        assertEquals(listOf("s1", "s2"), vm.state.value.services.map { it.id })
        assertEquals(listOf("b1"), vm.state.value.barbers.map { it.id })
        assertEquals(monday, vm.state.value.dates.first())
        assertEquals(14, vm.state.value.dates.size)
    }

    @Test fun `elegir servicio, barbero y dia carga las horas`() {
        store.saved["uid-1"] = "t1"
        val vm = booking()
        vm.onIntent(BookingIntent.SelectService("s1"))
        vm.onIntent(BookingIntent.SelectBarber("b1"))
        vm.onIntent(BookingIntent.SelectDate(monday))
        assertEquals(
            listOf("10:00 a.m.", "10:15 a.m.", "10:30 a.m.", "10:45 a.m.", "11:00 a.m.", "11:15 a.m.", "11:30 a.m."),
            vm.state.value.slots.map(TimeRange::label)
        )
    }

    @Test fun `B16 cambiar de servicio limpia la hora y recalcula`() {
        store.saved["uid-1"] = "t1"
        val vm = booking()
        vm.onIntent(BookingIntent.SelectService("s1"))
        vm.onIntent(BookingIntent.SelectBarber("b1"))
        vm.onIntent(BookingIntent.SelectDate(monday))
        vm.onIntent(BookingIntent.SelectSlot(TimeRange.parse("11:30")))
        vm.onIntent(BookingIntent.SelectService("s2")) // 60 min: 11:30 ya no cabe
        assertNull(vm.state.value.selectedSlot)
        assertTrue(TimeRange.parse("11:30") !in vm.state.value.slots)
    }

    @Test fun `confirmar reserva y avisa`() = runTest {
        store.saved["uid-1"] = "t1"
        val vm = booking()
        vm.onIntent(BookingIntent.SelectService("s1"))
        vm.onIntent(BookingIntent.SelectBarber("b1"))
        vm.onIntent(BookingIntent.SelectDate(monday))
        vm.onIntent(BookingIntent.SelectSlot(600))
        vm.effects.test {
            vm.onIntent(BookingIntent.Confirm)
            assertEquals(BookingEffect.Booked, awaitItem())
        }
        assertEquals("Ana Pérez", bookings.created.single().clientName)
        // CONF-2: la confirmación muestra la cita que quedó (no solo el confeti)
        assertEquals(bookings.created.single(), vm.state.value.booked)
        assertEquals(false, vm.state.value.bookedWasReschedule)
    }

    @Test fun `B15 si otro tomo la hora, avisa y recarga las horas`() {
        store.saved["uid-1"] = "t1"
        val vm = booking()
        vm.onIntent(BookingIntent.SelectService("s1"))
        vm.onIntent(BookingIntent.SelectBarber("b1"))
        vm.onIntent(BookingIntent.SelectDate(monday))
        vm.onIntent(BookingIntent.SelectSlot(600))
        // Otro cliente gana 10:00 justo antes de confirmar
        kotlinx.coroutines.runBlocking {
            BookAppointmentUseCase(catalog, bookings, policy, clock) { "otra" }(
                com.barberia.feature.booking.domain.model.BookingRequest("t1", zone, "otro", "Beto", "b1", "s1", monday, 600)
            )
        }
        vm.onIntent(BookingIntent.Confirm)
        assertEquals(BookingFailure.SlotTaken, vm.state.value.failure)
        assertNull(vm.state.value.selectedSlot)
        assertTrue(600 !in vm.state.value.slots)
    }

    @Test fun `U2 los dias que el barbero no trabaja no se pueden elegir`() {
        store.saved["uid-1"] = "t1"
        val vm = booking()
        vm.onIntent(BookingIntent.SelectBarber("b1"))
        assertEquals(setOf(DayOfWeek.MONDAY), vm.state.value.workingDays)
        vm.onIntent(BookingIntent.SelectDate(monday.plusDays(1))) // martes: no trabaja
        assertNull(vm.state.value.selectedDate)
    }

    @Test fun `N2 un dia libre completo del barbero no se puede elegir`() {
        catalog.stored.value = catalog.stored.value.copy(
            barbers = listOf(luis.copy(timeOff = listOf(com.barberia.feature.catalog.domain.model.TimeOff(monday.plusDays(7)))))
        )
        store.saved["uid-1"] = "t1"
        val vm = booking()
        vm.onIntent(BookingIntent.SelectBarber("b1"))
        assertEquals(false, vm.state.value.isSelectable(monday.plusDays(7)))
        assertEquals(true, vm.state.value.isSelectable(monday))
    }

    @Test fun `R3 R5 mis citas programa el recordatorio y cancelar lo borra`() = runTest {
        store.save("uid-1", "t1")
        val vm = clientHome()
        val b = booking()
        b.onIntent(BookingIntent.SelectService("s1"))
        b.onIntent(BookingIntent.SelectBarber("b1"))
        b.onIntent(BookingIntent.SelectDate(monday))
        b.onIntent(BookingIntent.SelectSlot(TimeRange.parse("11:30"))) // 11:30 CDMX = 17:30 UTC; ahora 14:00 UTC
        b.onIntent(BookingIntent.Confirm)
        assertEquals(setOf("cita-1"), reminders.scheduled.keys) // aviso a las 14:30 UTC (3 h antes)

        vm.onIntent(ClientHomeIntent.Cancel("cita-1"))
        assertTrue(reminders.scheduled.isEmpty())
    }

    @Test fun `U4 mis citas no muestra las canceladas`() = runTest {
        store.save("uid-1", "t1")
        val vm = clientHome()
        val b = booking()
        b.onIntent(BookingIntent.SelectService("s1"))
        b.onIntent(BookingIntent.SelectBarber("b1"))
        b.onIntent(BookingIntent.SelectDate(monday))
        b.onIntent(BookingIntent.SelectSlot(600))
        b.onIntent(BookingIntent.Confirm)
        vm.onIntent(ClientHomeIntent.Cancel("cita-1"))
        assertTrue(vm.state.value.appointments.isEmpty())
    }

    // ── N4: cambiar la hora ──────────────────────────────────────────────────
    @Test fun `SRV-2 cambiar hora de una cita de dos servicios llega con los dos`() = runTest {
        store.save("uid-1", "t1")
        val old = (
            BookAppointmentUseCase(catalog, bookings, policy, clock) { "vieja" }(
                com.barberia.feature.booking.domain.model.BookingRequest(
                    "t1",
                    zone,
                    "uid-1",
                    "Ana",
                    "b1",
                    "s1",
                    monday,
                    600,
                    secondServiceId = "s2"
                )
            ) as com.barberia.core.common.AppResult.Success
            ).value
        val b = booking()
        b.onIntent(BookingIntent.Prefill("s1", null, "b1", rescheduleId = old.id))
        assertEquals("s2", b.state.value.secondServiceId)
        assertEquals(Money(24_000), b.state.value.total)
    }

    @Test fun `N4 cambiar hora llega con la cita y al confirmar cambia la hora`() = runTest {
        store.save("uid-1", "t1")
        val old = (
            BookAppointmentUseCase(catalog, bookings, policy, clock) { "vieja" }(
                com.barberia.feature.booking.domain.model.BookingRequest("t1", zone, "uid-1", "Ana", "b1", "s1", monday, 600)
            ) as com.barberia.core.common.AppResult.Success
            ).value
        val b = booking()
        b.onIntent(BookingIntent.Prefill("s1", null, "b1", rescheduleId = old.id))
        assertEquals(old.id, b.state.value.rescheduling?.id)
        b.onIntent(BookingIntent.SelectDate(monday))
        assertFalse(600 in b.state.value.slots) // su hora actual sigue ocupada
        b.onIntent(BookingIntent.SelectSlot(660))
        b.onIntent(BookingIntent.Confirm)
        assertEquals(
            com.barberia.feature.booking.domain.model.AppointmentStatus.CANCELLED,
            bookings.created.first { it.id == "vieja" }.status
        )
        assertEquals(660, bookings.created.single { it.id != "vieja" }.startMinute)
    }
}
