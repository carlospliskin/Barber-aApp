package com.barberia.feature.catalog.presentation

import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.StaffRole
import com.barberia.core.session.testing.FakeUserSession
import com.barberia.core.session.testing.user
import com.barberia.feature.catalog.domain.editor.CatalogEditor
import com.barberia.feature.catalog.domain.model.Barber
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.CatalogError
import com.barberia.feature.catalog.domain.model.CatalogFailure
import com.barberia.feature.catalog.domain.model.Haircuts
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.model.Service
import com.barberia.feature.catalog.domain.model.TimeRange
import com.barberia.feature.catalog.domain.model.WeeklySchedule
import com.barberia.feature.catalog.domain.testing.FakeCatalogRepository
import com.barberia.feature.catalog.domain.usecase.AddBarberUseCase
import com.barberia.feature.catalog.domain.usecase.AddServiceUseCase
import com.barberia.feature.catalog.domain.usecase.ObserveCatalogUseCase
import com.barberia.feature.catalog.domain.usecase.RenameBarberUseCase
import com.barberia.feature.catalog.domain.usecase.SetBarberActiveUseCase
import com.barberia.feature.catalog.domain.usecase.SetBarberScheduleUseCase
import com.barberia.feature.catalog.domain.usecase.SetServiceActiveUseCase
import com.barberia.feature.catalog.domain.usecase.UpdateServiceUseCase
import com.barberia.feature.catalog.presentation.CatalogDialog.BarberForm
import com.barberia.feature.catalog.presentation.CatalogDialog.Schedule
import com.barberia.feature.catalog.presentation.CatalogDialog.ServiceForm
import java.time.DayOfWeek
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
class CatalogViewModelTest {

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private val clock = java.time.Clock.fixed(java.time.Instant.parse("2026-11-16T16:00:00Z"), java.time.ZoneOffset.UTC)

    /** N2-c: "hoy" de la barbería (16 nov), no el del reloj en UTC. */
    private val calendar = com.barberia.feature.catalog.domain.usecase.ShopCalendar { java.time.LocalDate.of(2026, 11, 16) }
    private val conflicts = com.barberia.feature.catalog.domain.testing.FakeTimeOffAppointments()
    private var ids = 0
    private val editor = CatalogEditor { "id-${++ids}" }
    private val catalogRepo = FakeCatalogRepository()
    private val invites = com.barberia.feature.catalog.domain.testing.FakeInviteRepository()

    private fun vm(role: StaffRole? = StaffRole.OWNER): CatalogViewModel {
        val session = FakeUserSession(user(role))
        return CatalogViewModel(
            ObserveSessionUserUseCase(session),
            ObserveCatalogUseCase(catalogRepo),
            AddServiceUseCase(catalogRepo, editor),
            com.barberia.feature.catalog.domain.usecase.AddServicesUseCase(catalogRepo, editor),
            UpdateServiceUseCase(catalogRepo, editor),
            SetServiceActiveUseCase(catalogRepo, editor),
            AddBarberUseCase(catalogRepo, editor) { null },
            RenameBarberUseCase(catalogRepo, editor),
            SetBarberActiveUseCase(catalogRepo, editor) { null },
            SetBarberScheduleUseCase(catalogRepo, editor),
            com.barberia.feature.catalog.domain.usecase.CreateBarberInviteUseCase(
                invites,
                catalogRepo,
                clock,
                java.util.Random(1)
            ),
            com.barberia.feature.catalog.domain.usecase.AddTimeOffUseCase(catalogRepo, editor, calendar),
            com.barberia.feature.catalog.domain.usecase.RemoveTimeOffUseCase(catalogRepo, editor),
            com.barberia.feature.catalog.domain.usecase.RevokeBarberAccessUseCase(invites),
            calendar,
            conflicts,
            com.barberia.feature.catalog.domain.usecase.ManageExtrasUseCase(catalogRepo, editor),
            com.barberia.feature.catalog.domain.usecase.SetOwnerWorksUseCase(catalogRepo, editor) { null }
        )
    }

    private fun CatalogViewModel.newService(name: String, minutes: String, price: String) {
        onIntent(CatalogIntent.OpenNewService)
        onIntent(CatalogIntent.ServiceNameChanged(name))
        onIntent(CatalogIntent.ServiceDurationChanged(minutes))
        onIntent(CatalogIntent.ServicePriceChanged(price))
        onIntent(CatalogIntent.SaveDialog)
    }

    // ── CFG-1: menos toques ──────────────────────────────────────────────────
    @Test fun `CFG-1 un servicio nuevo ya trae 30 minutos y basta nombre y precio`() {
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenNewService)
        assertEquals("30", (vm.state.value.dialog as CatalogDialog.ServiceForm).duration)
        vm.onIntent(CatalogIntent.ServiceNameChanged("Corte"))
        vm.onIntent(CatalogIntent.ServicePriceChanged("150"))
        vm.onIntent(CatalogIntent.SaveDialog)
        assertEquals(30, catalogRepo.stored.value.services.single().durationMinutes)
    }

    // ── OWN-1: el dueño también atiende ──────────────────────────────────────
    @Test fun `OWN-1 prender «Yo tambien atiendo» agrega al duenio con su nombre, primero`() {
        val vm = vm()
        assertFalse(vm.state.value.ownerWorks)
        vm.onIntent(CatalogIntent.SetOwnerWorks(true))
        val me = catalogRepo.stored.value.barbers.first()
        assertTrue(me.owner)
        assertEquals(vm.state.value.ownerName, me.name)
        assertTrue(vm.state.value.ownerWorks)
        vm.onIntent(CatalogIntent.SetOwnerWorks(false))
        assertFalse(vm.state.value.ownerWorks)
    }

    // ── PROD-1: extras ────────────────────────────────────────────────────────
    @Test fun `PROD-1 el duenio agrega un producto sin tiempo`() {
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenNewExtra)
        vm.onIntent(CatalogIntent.ExtraNameChanged("Cera mate"))
        vm.onIntent(CatalogIntent.ExtraPriceChanged("180"))
        vm.onIntent(CatalogIntent.SaveDialog)
        val x = catalogRepo.stored.value.extras.single()
        assertEquals(Money(18_000), x.price)
        assertEquals(0, x.minutes)
        assertNull(vm.state.value.dialog)
    }

    @Test fun `PROD-1 un masaje con minutos que ocupa al barbero`() {
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenNewExtra)
        vm.onIntent(CatalogIntent.ExtraKindChanged(product = false))
        vm.onIntent(CatalogIntent.ExtraNameChanged("Masaje"))
        vm.onIntent(CatalogIntent.ExtraPriceChanged("80"))
        vm.onIntent(CatalogIntent.ExtraMinutesChanged("15"))
        vm.onIntent(CatalogIntent.ExtraOccupiesChanged(true))
        vm.onIntent(CatalogIntent.SaveDialog)
        assertEquals(15, catalogRepo.stored.value.extras.single().blockingMinutes)
    }

    @Test fun `PROD-1 precio o minutos que no son numero marcan el campo`() {
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenNewExtra)
        vm.onIntent(CatalogIntent.ExtraKindChanged(product = false))
        vm.onIntent(CatalogIntent.ExtraNameChanged("Cera"))
        vm.onIntent(CatalogIntent.ExtraPriceChanged("abc"))
        vm.onIntent(CatalogIntent.ExtraMinutesChanged("x"))
        vm.onIntent(CatalogIntent.SaveDialog)
        val form = vm.state.value.dialog as CatalogDialog.ExtraForm
        assertEquals(setOf(CatalogError.PRICE_INVALID, CatalogError.DURATION_INVALID), form.errors)
    }

    @Test fun `PROD-1 editar precarga el extra y apagarlo lo saca de la reserva`() {
        catalogRepo.stored.value = Catalog(
            emptyList(),
            emptyList(),
            1,
            extras = listOf(com.barberia.feature.catalog.domain.model.Extra("x1", "Masaje", Money(8_050), 15, true))
        )
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenEditExtra("x1"))
        assertEquals(CatalogDialog.ExtraForm("x1", "Masaje", "80.50", "15", true, product = false), vm.state.value.dialog)
        vm.onIntent(CatalogIntent.DismissDialog)
        vm.onIntent(CatalogIntent.SetExtraActive("x1", false))
        assertTrue(catalogRepo.stored.value.bookableExtras.isEmpty())
    }

    @Test fun `PRD-1 un producto (cera, perfume) se guarda sin tiempo aunque se hayan escrito minutos`() {
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenNewExtra)
        assertTrue((vm.state.value.dialog as CatalogDialog.ExtraForm).product) // lo nuevo arranca como producto
        vm.onIntent(CatalogIntent.ExtraNameChanged("Perfume"))
        vm.onIntent(CatalogIntent.ExtraPriceChanged("350"))
        vm.onIntent(CatalogIntent.ExtraKindChanged(product = false))
        vm.onIntent(CatalogIntent.ExtraMinutesChanged("10"))
        vm.onIntent(CatalogIntent.ExtraOccupiesChanged(true))
        vm.onIntent(CatalogIntent.ExtraKindChanged(product = true))
        vm.onIntent(CatalogIntent.SaveDialog)
        val saved = catalogRepo.stored.value.extras.single()
        assertEquals(0, saved.minutes)
        assertFalse(saved.occupiesBarber)
        assertTrue(saved.isProduct)
    }

    @Test fun `muestra el catalogo en vivo de la barberia del duenio`() {
        val vm = vm()
        assertTrue(vm.state.value.canEdit)
        catalogRepo.stored.value = Catalog(listOf(Service("s", "Corte", 30, Money(100))), emptyList(), 1)
        assertEquals("Corte", vm.state.value.catalog.services.single().name)
    }

    @Test fun `C11 quien no es duenio lo ve en solo lectura y no guarda`() {
        val vm = vm(StaffRole.BARBER)
        assertFalse(vm.state.value.canEdit)
        vm.newService("Corte", "30", "150")
        assertEquals(0, catalogRepo.edits)
    }

    @Test fun `C12 guardar servicio convierte el precio a centavos y cierra el dialogo`() {
        val vm = vm()
        vm.newService("Corte", "30", "150.5")
        assertEquals(Money(15_050), catalogRepo.stored.value.services.single().price)
        assertNull(vm.state.value.dialog)
    }

    @Test fun `C12 precio o duracion que no son numero marcan el campo sin llamar al repositorio`() {
        val vm = vm()
        vm.newService("Corte", "media hora", "abc")
        val form = vm.state.value.dialog as ServiceForm
        assertEquals(setOf(CatalogError.DURATION_INVALID, CatalogError.PRICE_INVALID), form.errors)
        assertEquals(0, catalogRepo.edits)
    }

    @Test fun `C12 conversion de precio`() {
        assertEquals(Money(15_000), parsePrice("150"))
        assertEquals(Money(15_050), parsePrice(" 150.50 "))
        assertEquals(Money(15_050), parsePrice("150,5"))
        assertEquals(Money(1_999), parsePrice("$19.99"))
        assertNull(parsePrice("1.999"))
        assertNull(parsePrice("-5"))
        assertNull(parsePrice(""))
    }

    @Test fun `un error del dominio se muestra en el dialogo y no lo cierra`() {
        val vm = vm()
        vm.newService("Corte", "30", "150")
        vm.newService("corte", "30", "150")
        assertEquals(setOf(CatalogError.NAME_DUPLICATED), (vm.state.value.dialog as ServiceForm).errors)
    }

    @Test fun `sin conexion el dialogo sigue abierto y avisa`() {
        val vm = vm()
        catalogRepo.failure = CatalogFailure.NoConnection
        vm.newService("Corte", "30", "150")
        assertTrue(vm.state.value.dialog is ServiceForm)
        assertEquals(CatalogFailure.NoConnection, vm.state.value.failure)
    }

    @Test fun `editar servicio precarga el formulario`() {
        catalogRepo.stored.value = Catalog(listOf(Service("s", "Corte", 30, Money(15_050))), emptyList(), 1)
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenEditService("s"))
        assertEquals(ServiceForm(editingId = "s", name = "Corte", duration = "30", price = "150.50"), vm.state.value.dialog)
    }

    @Test fun `R-14 el duenio agrega estilos al servicio y se guardan limpios`() {
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenNewService)
        vm.onIntent(CatalogIntent.ServiceNameChanged("Corte clásico"))
        vm.onIntent(CatalogIntent.ServicePriceChanged("150"))
        vm.onIntent(CatalogIntent.ServiceStyleInputChanged("  Mid   fade "))
        vm.onIntent(CatalogIntent.AddServiceStyle)
        assertEquals("", (vm.state.value.dialog as ServiceForm).styleInput)
        vm.onIntent(CatalogIntent.ToggleServiceStyle("Low fade"))
        vm.onIntent(CatalogIntent.ToggleServiceStyle("Taper"))
        vm.onIntent(CatalogIntent.ToggleServiceStyle("Taper"))
        vm.onIntent(CatalogIntent.SaveDialog)
        assertEquals(listOf("Mid fade", "Low fade"), catalogRepo.stored.value.services.single().styles)
    }

    @Test fun `R-14 un estilo repetido no se agrega dos veces`() {
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenNewService)
        vm.onIntent(CatalogIntent.ServiceStyleInputChanged("mid fade"))
        vm.onIntent(CatalogIntent.AddServiceStyle)
        vm.onIntent(CatalogIntent.ServiceStyleInputChanged("Mid Fade"))
        vm.onIntent(CatalogIntent.AddServiceStyle)
        assertEquals(listOf("mid fade"), (vm.state.value.dialog as ServiceForm).styles)
    }

    @Test fun `R-17 al llegar a 60 estilos no agrega mas y avisa`() {
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenNewService)
        Haircuts.all.take(61).forEach { vm.onIntent(CatalogIntent.ToggleServiceStyle(it.name)) }
        val form = vm.state.value.dialog as ServiceForm
        assertEquals(60, form.styles.size)
        assertEquals(setOf(CatalogError.STYLES_INVALID), form.errors)
        vm.onIntent(CatalogIntent.ToggleServiceStyle(Haircuts.all.first().name))
        assertEquals(59, (vm.state.value.dialog as ServiceForm).styles.size)
        assertTrue((vm.state.value.dialog as ServiceForm).errors.isEmpty())
    }

    @Test fun `STY-1 una mascarilla se guarda sin cortes aunque los tuviera`() {
        catalogRepo.stored.value = Catalog(
            listOf(Service("s", "Mascarilla facial", 15, Money(8_000), styles = listOf("Taper", "Mid Fade"))),
            emptyList(),
            1
        )
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenEditService("s"))
        vm.onIntent(CatalogIntent.SaveDialog)
        assertEquals(emptyList<String>(), catalogRepo.stored.value.services.single().styles)
    }

    @Test fun `MARK-1 marcar todos los cortes de una categoria y volver a tocar los quita`() {
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenNewService)
        vm.onIntent(CatalogIntent.ServiceNameChanged("Corte"))
        val cat = Haircuts.categoriesFor("Corte").first()
        val names = Haircuts.cutsOf(cat).map { it.name }
        vm.onIntent(CatalogIntent.ToggleServiceStyle(names.first()))
        vm.onIntent(CatalogIntent.ToggleCategoryStyles(cat.id))
        assertEquals(names, (vm.state.value.dialog as ServiceForm).styles)
        vm.onIntent(CatalogIntent.ToggleCategoryStyles(cat.id))
        assertEquals(emptyList<String>(), (vm.state.value.dialog as ServiceForm).styles)
    }

    @Test fun `MARK-1 marcar todos respeta el tope de 60 estilos`() {
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenNewService)
        vm.onIntent(CatalogIntent.ServiceNameChanged("Corte"))
        Haircuts.categoriesFor("Corte").forEach { vm.onIntent(CatalogIntent.ToggleCategoryStyles(it.id)) }
        val form = vm.state.value.dialog as ServiceForm
        assertEquals(60, form.styles.size)
        assertTrue(CatalogError.STYLES_INVALID in form.errors)
    }

    @Test fun `HOY-1 desde Hoy se abre directo el horario del barbero y al cerrarlo regresa`() = kotlinx.coroutines.runBlocking {
        catalogRepo.stored.value = Catalog(emptyList(), listOf(Barber("b1", "Luis"), Barber("b2", "Ana")), 1)
        val vm = vm()
        vm.onIntent(CatalogIntent.EditHoursOf("b2"))
        assertEquals("b2", (vm.state.value.dialog as Schedule).barberId)
        vm.onIntent(CatalogIntent.DismissDialog)
        assertEquals(CatalogEffect.HoursDone, vm.effects.first())
    }

    @Test fun `HOY-1 guardar el horario abierto desde Hoy tambien regresa`() = kotlinx.coroutines.runBlocking {
        catalogRepo.stored.value = Catalog(emptyList(), listOf(Barber("b1", "Luis")), 1)
        val vm = vm()
        vm.onIntent(CatalogIntent.EditHoursOf("b1"))
        vm.onIntent(CatalogIntent.DayToggled(DayOfWeek.MONDAY, true))
        vm.onIntent(CatalogIntent.SaveDialog)
        assertNull(vm.state.value.dialog)
        assertEquals(CatalogEffect.HoursDone, vm.effects.first())
    }

    @Test fun `R-14 editar servicio precarga sus estilos`() {
        catalogRepo.stored.value = Catalog(listOf(Service("s", "Corte", 30, Money(100), styles = listOf("Taper"))), emptyList(), 1)
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenEditService("s"))
        assertEquals(listOf("Taper"), (vm.state.value.dialog as ServiceForm).styles)
    }

    @Test fun `activar y desactivar servicio`() {
        val vm = vm()
        vm.newService("Corte", "30", "150")
        vm.onIntent(CatalogIntent.SetServiceActive("id-1", false))
        assertFalse(catalogRepo.stored.value.services.single().active)
    }

    @Test fun `agregar barbero`() {
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenNewBarber)
        vm.onIntent(CatalogIntent.BarberNameChanged("Luis"))
        vm.onIntent(CatalogIntent.SaveDialog)
        assertEquals("Luis", catalogRepo.stored.value.barbers.single().name)
        assertNull(vm.state.value.dialog)
    }

    @Test fun `horario precarga los dias que trabaja`() {
        val monday = TimeRange.of("10:00", "19:00")
        catalogRepo.stored.value = Catalog(
            emptyList(),
            listOf(Barber("b", "Luis", schedule = WeeklySchedule(mapOf(DayOfWeek.MONDAY to listOf(monday))))),
            1
        )
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenSchedule("b"))
        val s = vm.state.value.dialog as Schedule
        assertEquals(DayDraft(enabled = true, start = "10:00", end = "19:00"), s.days.getValue(DayOfWeek.MONDAY))
        assertFalse(s.days.getValue(DayOfWeek.SUNDAY).enabled)
    }

    @Test fun `guardar horario solo con los dias activos`() {
        val vm = vm()
        catalogRepo.stored.value = catalogRepo.stored.value.copy(
            barbers = listOf(com.barberia.feature.catalog.domain.model.Barber("id-1", "Luis")) // sin horario (CFG-1 pone uno al crear)
        )
        vm.onIntent(CatalogIntent.OpenSchedule("id-1"))
        vm.onIntent(CatalogIntent.DayToggled(DayOfWeek.TUESDAY, true))
        vm.onIntent(CatalogIntent.DayStartChanged(DayOfWeek.TUESDAY, "09:00"))
        vm.onIntent(CatalogIntent.DayEndChanged(DayOfWeek.TUESDAY, "17:30"))
        vm.onIntent(CatalogIntent.SaveDialog)
        assertEquals(
            mapOf(DayOfWeek.TUESDAY to listOf(TimeRange.of("09:00", "17:30"))),
            catalogRepo.stored.value.barbers.single().schedule.days
        )
        assertNull(vm.state.value.dialog)
    }

    @Test fun `COM-1 la hora de comida parte el turno de cada dia y al reabrir se ve prendida`() {
        val vm = vm()
        catalogRepo.stored.value = catalogRepo.stored.value.copy(
            barbers = listOf(com.barberia.feature.catalog.domain.model.Barber("id-1", "Luis"))
        )
        vm.onIntent(CatalogIntent.OpenSchedule("id-1"))
        vm.onIntent(CatalogIntent.DayToggled(DayOfWeek.MONDAY, true))
        vm.onIntent(CatalogIntent.DayToggled(DayOfWeek.FRIDAY, true))
        vm.onIntent(CatalogIntent.AllDaysStartChanged("10:00"))
        vm.onIntent(CatalogIntent.AllDaysEndChanged("20:00"))
        vm.onIntent(CatalogIntent.LunchToggled(true))
        vm.onIntent(CatalogIntent.LunchStartChanged("14:00"))
        vm.onIntent(CatalogIntent.LunchEndChanged("15:00"))
        vm.onIntent(CatalogIntent.SaveDialog)
        val partido = listOf(TimeRange.of("10:00", "14:00"), TimeRange.of("15:00", "20:00"))
        assertEquals(
            mapOf(DayOfWeek.MONDAY to partido, DayOfWeek.FRIDAY to partido),
            catalogRepo.stored.value.barbers.single().schedule.days
        )

        vm.onIntent(CatalogIntent.OpenSchedule("id-1"))
        val form = vm.state.value.dialog as CatalogDialog.Schedule
        assertTrue(form.lunch)
        assertEquals("14:00" to "15:00", form.lunchStart to form.lunchEnd)
        assertEquals("10:00" to "20:00", form.days.getValue(DayOfWeek.MONDAY).let { it.start to it.end })
    }

    @Test fun `COM-1 una comida al reves no se guarda`() {
        val vm = vm()
        catalogRepo.stored.value = catalogRepo.stored.value.copy(
            barbers = listOf(com.barberia.feature.catalog.domain.model.Barber("id-1", "Luis"))
        )
        vm.onIntent(CatalogIntent.OpenSchedule("id-1"))
        vm.onIntent(CatalogIntent.DayToggled(DayOfWeek.MONDAY, true))
        vm.onIntent(CatalogIntent.LunchToggled(true))
        vm.onIntent(CatalogIntent.LunchStartChanged("15:00"))
        vm.onIntent(CatalogIntent.LunchEndChanged("14:00"))
        vm.onIntent(CatalogIntent.SaveDialog)
        assertEquals(setOf(CatalogError.SCHEDULE_RANGE_INVALID), vm.state.value.dialog?.errors)
    }

    @Test fun `HOR-1 un solo horario cambia todos los dias que trabaja y no los de descanso`() {
        val vm = vm()
        catalogRepo.stored.value = catalogRepo.stored.value.copy(
            barbers = listOf(com.barberia.feature.catalog.domain.model.Barber("id-1", "Luis")) // sin horario (CFG-1 pone uno al crear)
        )
        vm.onIntent(CatalogIntent.OpenSchedule("id-1"))
        vm.onIntent(CatalogIntent.DayToggled(DayOfWeek.MONDAY, true))
        vm.onIntent(CatalogIntent.DayToggled(DayOfWeek.FRIDAY, true))
        vm.onIntent(CatalogIntent.AllDaysStartChanged("09:00"))
        vm.onIntent(CatalogIntent.AllDaysEndChanged("18:30"))
        vm.onIntent(CatalogIntent.SaveDialog)
        val nineToSix = listOf(TimeRange.of("09:00", "18:30"))
        assertEquals(
            mapOf(DayOfWeek.MONDAY to nineToSix, DayOfWeek.FRIDAY to nineToSix),
            catalogRepo.stored.value.barbers.single().schedule.days
        )
    }

    @Test fun `HOR-1 un dia nuevo toma el horario que ya usan los demas`() {
        val vm = vm()
        catalogRepo.stored.value = catalogRepo.stored.value.copy(
            barbers = listOf(com.barberia.feature.catalog.domain.model.Barber("id-1", "Luis")) // sin horario (CFG-1 pone uno al crear)
        )
        vm.onIntent(CatalogIntent.OpenSchedule("id-1"))
        vm.onIntent(CatalogIntent.DayToggled(DayOfWeek.MONDAY, true))
        vm.onIntent(CatalogIntent.AllDaysStartChanged("11:00"))
        vm.onIntent(CatalogIntent.DayToggled(DayOfWeek.SATURDAY, true))
        val s = vm.state.value.dialog as Schedule
        assertEquals("11:00", s.days.getValue(DayOfWeek.SATURDAY).start)
        assertEquals(s.days.getValue(DayOfWeek.MONDAY), s.days.getValue(DayOfWeek.SATURDAY))
    }

    @Test fun `G1 un turno partido no se pierde al editar el horario`() {
        val split = listOf(TimeRange.of("10:00", "14:00"), TimeRange.of("16:00", "20:00"))
        catalogRepo.stored.value = Catalog(
            emptyList(),
            listOf(Barber("b", "Luis", schedule = WeeklySchedule(mapOf(DayOfWeek.MONDAY to split)))),
            1
        )
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenSchedule("b"))
        vm.onIntent(CatalogIntent.DayStartChanged(DayOfWeek.MONDAY, "09:00"))
        vm.onIntent(CatalogIntent.SaveDialog)
        assertEquals(
            listOf(TimeRange.of("09:00", "14:00"), TimeRange.of("16:00", "20:00")),
            catalogRepo.stored.value.barbers.single().schedule.days[DayOfWeek.MONDAY]
        )
    }

    @Test fun `G2 si falla la escucha se muestra el motivo real`() {
        catalogRepo.observeFailure = CatalogFailure.NotOwner
        assertEquals(CatalogFailure.NotOwner, vm().state.value.failure)
    }

    @Test fun `A1 invitar a un barbero muestra el codigo para mandarle`() {
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenNewBarber)
        vm.onIntent(CatalogIntent.BarberNameChanged("Luis"))
        vm.onIntent(CatalogIntent.SaveDialog)
        vm.onIntent(CatalogIntent.InviteBarber("id-1"))
        val d = vm.state.value.dialog as CatalogDialog.Invite
        assertEquals("Luis", d.barberName)
        assertEquals(invites.stored.keys.single(), d.code)
    }

    @Test fun `W3 otra invitacion para un barbero con cuenta pide confirmar`() {
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenNewBarber)
        vm.onIntent(CatalogIntent.BarberNameChanged("Luis"))
        vm.onIntent(CatalogIntent.SaveDialog)
        vm.onIntent(CatalogIntent.InviteBarber("id-1"))
        val code = invites.stored.keys.single()
        invites.stored[code] = invites.stored.getValue(code).copy(usedBy = "luis")
        vm.onIntent(CatalogIntent.DismissDialog)

        vm.onIntent(CatalogIntent.InviteBarber("id-1"))
        assertEquals(CatalogDialog.SecondInvite("id-1", "Luis"), vm.state.value.dialog)
        assertEquals(1, invites.stored.size)
        vm.onIntent(CatalogIntent.SaveDialog)
        assertTrue(vm.state.value.dialog is CatalogDialog.Invite)
        assertEquals(2, invites.stored.size)
    }

    @Test fun `A16 quitar acceso pide confirmar y dice a cuantas cuentas`() {
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenNewBarber)
        vm.onIntent(CatalogIntent.BarberNameChanged("Luis"))
        vm.onIntent(CatalogIntent.SaveDialog)
        vm.onIntent(CatalogIntent.InviteBarber("id-1"))
        val code = invites.stored.keys.single()
        invites.stored[code] = invites.stored.getValue(code).copy(usedBy = "luis")
        vm.onIntent(CatalogIntent.DismissDialog)

        vm.onIntent(CatalogIntent.OpenRevokeAccess("id-1"))
        assertEquals(CatalogDialog.RevokeAccess("id-1", "Luis"), vm.state.value.dialog)
        assertTrue(invites.revoked.isEmpty()) // todavía no: falta confirmar

        vm.onIntent(CatalogIntent.SaveDialog)
        assertEquals(CatalogDialog.RevokeAccess("id-1", "Luis", revoked = 1), vm.state.value.dialog)
        assertEquals(setOf(Triple("uid-1", "luis", "id-1")), invites.revoked)

        vm.onIntent(CatalogIntent.SaveDialog)
        assertNull(vm.state.value.dialog)
    }

    @Test fun `A16 un barbero no puede quitar accesos`() {
        val vm = vm(StaffRole.BARBER)
        vm.onIntent(CatalogIntent.OpenRevokeAccess("id-1"))
        assertNull(vm.state.value.dialog)
    }

    @Test fun `hora mal escrita marca error de horario`() {
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenNewBarber)
        vm.onIntent(CatalogIntent.BarberNameChanged("Luis"))
        vm.onIntent(CatalogIntent.SaveDialog)
        vm.onIntent(CatalogIntent.OpenSchedule("id-1"))
        vm.onIntent(CatalogIntent.DayToggled(DayOfWeek.TUESDAY, true))
        vm.onIntent(CatalogIntent.DayStartChanged(DayOfWeek.TUESDAY, "9am"))
        vm.onIntent(CatalogIntent.SaveDialog)
        assertEquals(setOf(CatalogError.SCHEDULE_RANGE_INVALID), (vm.state.value.dialog as Schedule).errors)
    }

    // ── N2: días libres ───────────────────────────────────────────────────────
    private val today = java.time.LocalDate.of(2026, 11, 16)
    private fun twoBarbers() {
        catalogRepo.stored.value = Catalog(emptyList(), listOf(Barber("b1", "Luis"), Barber("b2", "Ana")), 1)
    }

    @Test fun `N2 el formulario de dia libre abre con la fecha de hoy y dia completo`() {
        twoBarbers()
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenTimeOff("b1"))
        val d = vm.state.value.dialog as CatalogDialog.TimeOffForm
        assertEquals("16/11/2026", d.date)
        assertEquals("Luis", d.barberName)
        assertTrue(d.wholeDay)
    }

    @Test fun `N2 guardar un dia completo para un barbero`() {
        twoBarbers()
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenTimeOff("b1"))
        vm.onIntent(CatalogIntent.TimeOffDateChanged("24/12/2026"))
        vm.onIntent(CatalogIntent.SaveDialog)
        assertNull(vm.state.value.dialog)
        val off = com.barberia.feature.catalog.domain.model.TimeOff(java.time.LocalDate.of(2026, 12, 24))
        assertEquals(listOf(off), catalogRepo.stored.value.barbers[0].timeOff)
        assertEquals(emptyList<Any>(), catalogRepo.stored.value.barbers[1].timeOff)
    }

    @Test fun `N2-b si el dia libre choca con citas avisa cuantas y las cancela al confirmar`() {
        twoBarbers()
        conflicts.affected = 2
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenTimeOff("b1"))
        vm.onIntent(CatalogIntent.TimeOffDateChanged("24/12/2026"))
        vm.onIntent(CatalogIntent.SaveDialog)
        val off = com.barberia.feature.catalog.domain.model.TimeOff(java.time.LocalDate.of(2026, 12, 24))
        assertEquals(listOf(off), catalogRepo.stored.value.barbers[0].timeOff) // el día libre ya quedó guardado
        assertEquals(CatalogDialog.TimeOffConflicts("b1", "Luis", off, affected = 2), vm.state.value.dialog)
        vm.onIntent(CatalogIntent.SaveDialog) // "Cancelar citas"
        assertEquals(listOf("b1" to off), conflicts.cancelled)
        assertEquals(2, (vm.state.value.dialog as CatalogDialog.TimeOffConflicts).cancelled)
        assertEquals(emptyList<Any>(), (vm.state.value.dialog as CatalogDialog.TimeOffConflicts).toNotify)
        vm.onIntent(CatalogIntent.SaveDialog) // "Listo"
        assertNull(vm.state.value.dialog)
    }

    @Test fun `N2-d tras cancelar muestra a quien avisar por WhatsApp`() {
        twoBarbers()
        conflicts.affected = 2
        conflicts.toNotify = listOf(com.barberia.feature.catalog.domain.repository.NotifyContact("Pedro", "525512345678", 660))
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenTimeOff("b1"))
        vm.onIntent(CatalogIntent.TimeOffDateChanged("24/12/2026"))
        vm.onIntent(CatalogIntent.SaveDialog)
        vm.onIntent(CatalogIntent.SaveDialog) // "Cancelar citas"
        assertEquals(conflicts.toNotify, (vm.state.value.dialog as CatalogDialog.TimeOffConflicts).toNotify)
    }

    @Test fun `N2-d el enlace de WhatsApp lleva el numero y el mensaje con espacios y acentos`() {
        assertEquals(
            "https://wa.me/525512345678?text=Hola%20Pedro%2C%20se%20cancel%C3%B3",
            whatsAppLink("525512345678", "Hola Pedro, se canceló")
        )
    }

    @Test fun `N2-b dejarlas no cancela nada`() {
        twoBarbers()
        conflicts.affected = 1
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenTimeOff(null))
        vm.onIntent(CatalogIntent.SaveDialog)
        vm.onIntent(CatalogIntent.DismissDialog)
        assertNull(vm.state.value.dialog)
        assertEquals(emptyList<Any>(), conflicts.cancelled)
    }

    @Test fun `N2-b sin citas ese dia se cierra como antes`() {
        twoBarbers()
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenTimeOff("b1"))
        vm.onIntent(CatalogIntent.SaveDialog)
        assertNull(vm.state.value.dialog)
    }

    @Test fun `N2-b si no se pueden revisar las citas el dia libre queda y se avisa el error`() {
        twoBarbers()
        conflicts.failure = com.barberia.feature.catalog.domain.model.CatalogFailure.NoConnection
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenTimeOff("b1"))
        vm.onIntent(CatalogIntent.SaveDialog)
        assertNull(vm.state.value.dialog)
        assertEquals(1, catalogRepo.stored.value.barbers[0].timeOff.size)
        assertEquals(com.barberia.feature.catalog.domain.model.CatalogFailure.NoConnection, vm.state.value.failure)
    }

    @Test fun `N2 salir temprano guarda solo el rango`() {
        twoBarbers()
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenTimeOff("b1"))
        vm.onIntent(CatalogIntent.TimeOffWholeDayToggled(false))
        vm.onIntent(CatalogIntent.TimeOffStartChanged("17:00"))
        vm.onIntent(CatalogIntent.TimeOffEndChanged("20:00"))
        vm.onIntent(CatalogIntent.SaveDialog)
        assertEquals(
            listOf(com.barberia.feature.catalog.domain.model.TimeOff(today, TimeRange.of("17:00", "20:00"))),
            catalogRepo.stored.value.barbers[0].timeOff
        )
    }

    @Test fun `N2 sin barbero se cierra la barberia para todos`() {
        twoBarbers()
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenTimeOff(null))
        assertNull((vm.state.value.dialog as CatalogDialog.TimeOffForm).barberName)
        vm.onIntent(CatalogIntent.SaveDialog)
        assertTrue(catalogRepo.stored.value.barbers.all { it.timeOff.size == 1 })
    }

    @Test fun `N2 fecha mal escrita o pasada muestra el error en el formulario`() {
        twoBarbers()
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenTimeOff("b1"))
        vm.onIntent(CatalogIntent.TimeOffDateChanged("31/02/2026"))
        vm.onIntent(CatalogIntent.SaveDialog)
        assertEquals(setOf(CatalogError.DATE_INVALID), (vm.state.value.dialog as CatalogDialog.TimeOffForm).errors)
        vm.onIntent(CatalogIntent.TimeOffDateChanged("15/11/2026"))
        assertEquals(emptySet<CatalogError>(), (vm.state.value.dialog as CatalogDialog.TimeOffForm).errors)
        vm.onIntent(CatalogIntent.SaveDialog)
        assertEquals(setOf(CatalogError.TIME_OFF_PAST), (vm.state.value.dialog as CatalogDialog.TimeOffForm).errors)
    }

    @Test fun `N2 quitar un dia libre`() {
        val off = com.barberia.feature.catalog.domain.model.TimeOff(today)
        catalogRepo.stored.value = Catalog(emptyList(), listOf(Barber("b1", "Luis", timeOff = listOf(off))), 1)
        val vm = vm()
        vm.onIntent(CatalogIntent.RemoveTimeOff("b1", off))
        assertEquals(emptyList<Any>(), catalogRepo.stored.value.barbers[0].timeOff)
    }

    @Test fun `N2 un barbero no abre el formulario de dias libres`() {
        twoBarbers()
        val vm = vm(StaffRole.BARBER)
        vm.onIntent(CatalogIntent.OpenTimeOff("b1"))
        assertNull(vm.state.value.dialog)
    }

    @Test fun `primeros pasos elegir de la lista lo que ofrece sin las que ya tiene`() {
        val sugg = com.barberia.feature.catalog.domain.model.ServiceSuggestions.ALL
        catalogRepo.stored.value = Catalog(listOf(Service("x", sugg[0].name, 30, Money(100))), emptyList(), 1)
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenSuggestions)
        val d = vm.state.value.dialog as CatalogDialog.Suggestions
        assertEquals(sugg.drop(1), d.options)
        assertTrue(d.selected.isEmpty())
        vm.onIntent(CatalogIntent.SuggestionToggled(0))
        vm.onIntent(CatalogIntent.SuggestionToggled(2))
        vm.onIntent(CatalogIntent.SuggestionToggled(2))
        vm.onIntent(CatalogIntent.SuggestionToggled(1))
        vm.onIntent(CatalogIntent.SaveDialog)
        assertEquals(listOf(sugg[0].name, sugg[1].name, sugg[2].name), catalogRepo.stored.value.services.map { it.name })
        // SVC-2: en seguida se abre el primero agregado para poner su precio y sus cortes.
        assertEquals(sugg[1].name, (vm.state.value.dialog as ServiceForm).name)
    }

    @Test fun `SVC-2 al agregar de la lista se abre cada servicio, uno tras otro, y cancelar pasa al siguiente`() {
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenSuggestions)
        vm.onIntent(CatalogIntent.SuggestionToggled(0)) // Corte
        vm.onIntent(CatalogIntent.SuggestionToggled(1)) // Barba
        vm.onIntent(CatalogIntent.SuggestionToggled(4)) // Corte de niño
        vm.onIntent(CatalogIntent.SaveDialog)
        val first = vm.state.value.dialog as ServiceForm
        assertEquals("Corte", first.name)
        assertEquals(1 to 3, first.progress)
        assertTrue(first.suggestedPrice)
        vm.onIntent(CatalogIntent.ServicePriceChanged("180"))
        vm.onIntent(CatalogIntent.SaveDialog)
        assertEquals(Money.pesos(180), catalogRepo.stored.value.services.first { it.name == "Corte" }.price)
        assertEquals("Barba" to (2 to 3), (vm.state.value.dialog as ServiceForm).let { it.name to it.progress })
        vm.onIntent(CatalogIntent.DismissDialog)
        assertEquals("Corte de niño" to (3 to 3), (vm.state.value.dialog as ServiceForm).let { it.name to it.progress })
        vm.onIntent(CatalogIntent.DismissDialog)
        assertNull(vm.state.value.dialog)
    }

    @Test fun `SVC-2 tocar un servicio de la lista abre su formulario sin cola`() {
        catalogRepo.stored.value = Catalog(listOf(Service("c", "Corte", 30, Money(100))), emptyList(), 1)
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenEditService("c"))
        val f = vm.state.value.dialog as ServiceForm
        assertNull(f.progress)
        assertFalse(f.suggestedPrice)
    }

    @Test fun `CB-2 el combo trae los cortes que ya ofrece y solo pide las barbas`() {
        catalogRepo.stored.value = Catalog(
            listOf(
                Service("c", "Corte", 30, Money(100), styles = listOf("Mid Fade", "Low Fade")),
                Service("cb", "Corte y barba", 50, Money(200))
            ),
            emptyList(),
            1
        )
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenEditService("cb"))
        val f = vm.state.value.dialog as ServiceForm
        assertEquals(listOf("Mid Fade", "Low Fade"), f.styles)
        assertTrue(f.cutsFromOtherServices)
    }

    @Test fun `CB-2 sin cortes elegidos todavia, el combo pide cortes y barbas`() {
        catalogRepo.stored.value = Catalog(
            listOf(Service("c", "Corte", 30, Money(100)), Service("cb", "Corte y barba", 50, Money(200))),
            emptyList(),
            1
        )
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenEditService("cb"))
        val f = vm.state.value.dialog as ServiceForm
        assertTrue(f.styles.isEmpty())
        assertFalse(f.cutsFromOtherServices)
    }

    @Test fun `CB-2 un combo que ya tiene cortes no se toca`() {
        catalogRepo.stored.value = Catalog(
            listOf(
                Service("c", "Corte", 30, Money(100), styles = listOf("Mid Fade")),
                Service("cb", "Corte y barba", 50, Money(200), styles = listOf("Taper", "Full Beard"))
            ),
            emptyList(),
            1
        )
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenEditService("cb"))
        assertEquals(listOf("Taper", "Full Beard"), (vm.state.value.dialog as ServiceForm).styles)
    }

    @Test fun `primeros pasos sin elegir nada no guarda`() {
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenSuggestions)
        vm.onIntent(CatalogIntent.SaveDialog)
        assertEquals(0, catalogRepo.edits)
        assertTrue(vm.state.value.dialog is CatalogDialog.Suggestions)
    }

    @Test fun `primeros pasos un barbero no puede abrir la lista`() {
        val vm = vm(StaffRole.BARBER)
        vm.onIntent(CatalogIntent.OpenSuggestions)
        assertNull(vm.state.value.dialog)
    }

    @Test fun `horario copiar un dia a los demas dias activos`() {
        catalogRepo.stored.value = Catalog(emptyList(), listOf(Barber("b", "Luis")), 1)
        val vm = vm()
        vm.onIntent(CatalogIntent.OpenSchedule("b"))
        listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.SATURDAY).forEach { vm.onIntent(CatalogIntent.DayToggled(it, true)) }
        vm.onIntent(CatalogIntent.DayStartChanged(DayOfWeek.MONDAY, "09:00"))
        vm.onIntent(CatalogIntent.DayEndChanged(DayOfWeek.MONDAY, "18:30"))
        vm.onIntent(CatalogIntent.CopyDayToAll(DayOfWeek.MONDAY))
        val days = (vm.state.value.dialog as Schedule).days
        listOf(DayOfWeek.TUESDAY, DayOfWeek.SATURDAY).forEach {
            assertEquals("09:00", days.getValue(it).start)
            assertEquals("18:30", days.getValue(it).end)
        }
        assertFalse(days.getValue(DayOfWeek.SUNDAY).enabled)
        assertEquals("10:00", days.getValue(DayOfWeek.SUNDAY).start)
    }
}
