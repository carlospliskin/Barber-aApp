package com.barberia.feature.shop.presentation

import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.StaffRole
import com.barberia.core.session.testing.FakeUserSession
import com.barberia.core.session.testing.user
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.ClientRecord
import com.barberia.feature.booking.domain.model.LoyaltyPolicy
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.testing.FakeJoinedStore
import com.barberia.feature.booking.domain.usecase.ForgivePenaltyUseCase
import com.barberia.feature.booking.domain.usecase.ObserveClientsUseCase
import com.barberia.feature.booking.domain.usecase.ObserveJoinedBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.ObserveMyLoyaltyUseCase
import com.barberia.feature.booking.domain.usecase.RedeemRewardUseCase
import com.barberia.feature.booking.presentation.loyalty.LoyaltyViewModel
import com.barberia.feature.shop.presentation.clients.ClientsIntent
import com.barberia.feature.shop.presentation.clients.ClientsViewModel
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoyaltyPresentationTest {
    private val main = UnconfinedTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(main)

    @After fun tearDown() = Dispatchers.resetMain()

    private val now = Instant.parse("2026-11-16T17:00:00Z")
    private val clock = Clock.fixed(now, ZoneId.of("UTC"))
    private val loyalty = LoyaltyPolicy()
    private val repo = FakeBookingRepository().apply {
        barbershops["t1"] = Barbershop("t1", "Gold", ZoneId.of("America/Mexico_City"), null)
        clients["c1"] = ClientRecord("c1", "Ana", 12, 0, 0, null)
        clients["c2"] = ClientRecord("c2", "Beto", 2, 3, 0, now.plusSeconds(86_400))
    }

    private fun clientsVm(clock: Clock = this.clock) = ClientsViewModel(
        ObserveSessionUserUseCase(FakeUserSession(user(StaffRole.OWNER).copy(staffTenantId = "t1"))),
        ObserveClientsUseCase(repo),
        com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase(repo),
        RedeemRewardUseCase(repo, loyalty),
        ForgivePenaltyUseCase(repo),
        com.barberia.feature.booking.domain.usecase.FindWalkInVisitsUseCase(repo),
        com.barberia.feature.booking.domain.usecase.LinkWalkInVisitsUseCase(repo),
        com.barberia.feature.booking.domain.usecase.SearchClientsUseCase(repo),
        loyalty,
        clock,
        com.barberia.feature.booking.domain.usecase.ObserveReferralsUseCase(repo),
        com.barberia.feature.booking.domain.usecase.GiveReferralStampUseCase(repo),
        com.barberia.feature.booking.domain.usecase.ObserveAgendaUseCase(repo)
    )

    @Test fun `CLI-1 en Clientes salen los que faltan por atender hoy (lo mismo que cuenta el badge)`() = kotlinx.coroutines.runBlocking {
        val monday = java.time.LocalDate.of(2026, 11, 16) // 11:00 en CDMX
        fun appt(id: String, name: String, min: Int, status: com.barberia.feature.booking.domain.model.AppointmentStatus) =
            com.barberia.feature.booking.domain.model.Appointment(
                id, "t1", null, name, "b1", "Luis", "s1", "Corte", com.barberia.feature.catalog.domain.model.Money(15_000),
                monday, min, min + 30, status, monday.atStartOfDay(ZoneId.of("America/Mexico_City")).plusMinutes(min.toLong()).toInstant()
            )
        repo.book(appt("a1", "Joel", 12 * 60, com.barberia.feature.booking.domain.model.AppointmentStatus.BOOKED))
        repo.book(appt("a0", "Temprano", 9 * 60, com.barberia.feature.booking.domain.model.AppointmentStatus.BOOKED)) // ya pasó
        repo.book(appt("a2", "Ya vino", 13 * 60, com.barberia.feature.booking.domain.model.AppointmentStatus.COMPLETED))
        val vm = clientsVm()
        assertEquals(listOf("Joel"), vm.state.value.waitingToday.map { it.clientName })
    }

    @Test fun `REF-1 el duenio ve las invitaciones y da un sello a los dos cuando el amigo ya vino`() = kotlinx.coroutines.runBlocking {
        repo.clients["eva"] = ClientRecord("eva", "Eva", 1, 0, 0, null)
        repo.recordReferral("t1", "eva", "c1")
        val vm = clientsVm()
        val r = vm.state.value.pendingReferrals.single()
        assertEquals("Eva" to "Ana", vm.state.value.namesOf(r))
        assertTrue(vm.state.value.isReady(r))
        vm.onIntent(ClientsIntent.GiveReferralStamp("eva"))
        assertEquals(1, repo.clients.getValue("eva").bonus)
        assertEquals(1, repo.clients.getValue("c1").bonus)
        assertTrue(vm.state.value.pendingReferrals.isEmpty())
    }

    @Test fun `P5 el duenio ve sus clientes, penalizados primero`() {
        val vm = clientsVm()
        assertEquals(listOf("Beto", "Ana"), vm.state.value.clients.map { it.name })
        assertTrue(vm.state.value.isPenalized(vm.state.value.clients[0]))
        assertEquals(1, vm.state.value.rewards(vm.state.value.clients[1]))
    }

    @Test fun `N1-c el duenio busca por telefono las visitas sin app y las une a la ficha`() = kotlinx.coroutines.runBlocking {
        repo.book(
            com.barberia.feature.booking.domain.model.Appointment(
                "w1", "t1", null, "Ana sin app", "b1", "Luis", "s1", "Corte", com.barberia.feature.catalog.domain.model.Money(15_000),
                java.time.LocalDate.of(2026, 11, 2), 600, 630, com.barberia.feature.booking.domain.model.AppointmentStatus.COMPLETED,
                Instant.parse("2026-11-02T16:00:00Z"), clientPhone = "5512345678"
            )
        )
        val vm = clientsVm()
        vm.onIntent(ClientsIntent.StartLink("c1"))
        assertEquals("c1", vm.state.value.linkingUid)
        vm.onIntent(ClientsIntent.LinkPhoneChanged("55 1234 5678"))
        vm.onIntent(ClientsIntent.FindWalkIns)
        assertEquals(listOf("w1"), vm.state.value.walkIns?.map { it.id })

        vm.onIntent(ClientsIntent.ConfirmLink)
        assertEquals(13, repo.clients["c1"]!!.completed)
        assertEquals(null, vm.state.value.linkingUid)
        assertEquals(1, vm.state.value.linkedCount)
    }

    @Test fun `N1-c si no hay visitas con ese telefono lo dice y no une nada`() {
        val vm = clientsVm()
        vm.onIntent(ClientsIntent.StartLink("c1"))
        vm.onIntent(ClientsIntent.LinkPhoneChanged("5599999999"))
        vm.onIntent(ClientsIntent.FindWalkIns)
        assertEquals(emptyList<Any>(), vm.state.value.walkIns)
        vm.onIntent(ClientsIntent.CancelLink)
        assertEquals(null, vm.state.value.linkingUid)
        assertEquals(12, repo.clients["c1"]!!.completed)
    }

    @Test fun `P4 canjear premio y P5 perdonar`() {
        val vm = clientsVm()
        vm.onIntent(ClientsIntent.Redeem("c1"))
        assertEquals(1, repo.clients["c1"]!!.rewardsUsed)
        vm.onIntent(ClientsIntent.Redeem("c1"))
        assertEquals(BookingFailure.NoRewardAvailable, vm.state.value.failure)
        vm.onIntent(ClientsIntent.Forgive("c2"))
        assertFalse(vm.state.value.isPenalized(vm.state.value.clients.first { it.uid == "c2" }))
    }

    @Test fun `P6 el cliente ve su progreso y su penalizacion`() {
        val store = FakeJoinedStore().apply { saved["c2"] = "t1" }
        val session = FakeUserSession(user().copy(uid = "c2"))
        val vm = LoyaltyViewModel(
            ObserveSessionUserUseCase(session),
            ObserveJoinedBarbershopUseCase(repo, store),
            ObserveMyLoyaltyUseCase(repo),
            loyalty,
            clock,
            com.barberia.feature.booking.domain.usecase.GetMyStampsUseCase(repo)
        )
        val s = vm.state.value
        assertEquals(2, s.visitsTowardNext)
        assertEquals(10, s.visitsPerReward)
        assertEquals(now.plusSeconds(86_400), s.penalizedUntil)
        assertFalse(s.canBook) // U10: se avisa antes de entrar a reservar
    }

    @Test fun `REF-1 el cliente con ficha invita a un amigo con su enlace, si el duenio no lo apago`() {
        repo.barbershops["t1"] = repo.barbershops["t1"]!!.copy(shareCode = "ABC234")
        assertEquals(com.barberia.feature.booking.domain.usecase.ShareCodes.inviteLink("ABC234", "c2"), loyaltyVm().state.value.inviteLink)
        repo.barbershops["t1"] =
            repo.barbershops["t1"]!!.copy(rewards = com.barberia.feature.booking.domain.model.ShopRewards(referrals = false))
        assertEquals(null, loyaltyVm().state.value.inviteLink)
    }

    // ── RW-1: el programa lo define cada dueño ───────────────────────────────
    private val shopRewards = com.barberia.feature.booking.domain.model.ShopRewards(visits = 5, reward = "Barba gratis")

    @Test fun `RW-1 el duenio ve y canjea premios con su propia meta`() {
        repo.barbershops["t1"] = repo.barbershops["t1"]!!.copy(rewards = shopRewards)
        val vm = clientsVm()
        val ana = vm.state.value.clients.first { it.uid == "c1" }
        assertEquals(2, vm.state.value.rewards(ana)) // 12 visitas / 5
        vm.onIntent(ClientsIntent.Redeem("c1"))
        vm.onIntent(ClientsIntent.Redeem("c1"))
        assertEquals(2, repo.clients["c1"]!!.rewardsUsed)
    }

    @Test fun `RW-1 con el programa apagado no se ofrecen premios`() {
        repo.barbershops["t1"] = repo.barbershops["t1"]!!.copy(rewards = shopRewards.copy(enabled = false))
        val vm = clientsVm()
        assertFalse(vm.state.value.rewardsEnabled)
        assertEquals(0, vm.state.value.rewards(vm.state.value.clients.first { it.uid == "c1" }))
    }

    @Test fun `RW-1 el cliente ve la meta y el premio de su barberia`() {
        repo.barbershops["t1"] = repo.barbershops["t1"]!!.copy(rewards = shopRewards)
        val s = loyaltyVm().state.value
        assertEquals(5, s.visitsPerReward)
        assertEquals(2, s.visitsTowardNext)
        assertEquals("Barba gratis", s.reward)
        assertTrue(s.rewardsEnabled)
    }

    @Test fun `RW-1 con el programa apagado el cliente no ve visitas pero si su penalizacion`() {
        repo.barbershops["t1"] = repo.barbershops["t1"]!!.copy(rewards = shopRewards.copy(enabled = false))
        val s = loyaltyVm().state.value
        assertFalse(s.rewardsEnabled)
        assertTrue(s.visible) // la penalización se sigue avisando
        assertEquals(now.plusSeconds(86_400), s.penalizedUntil)
    }

    private fun loyaltyVm(clock: Clock = this.clock) = LoyaltyViewModel(
        ObserveSessionUserUseCase(FakeUserSession(user().copy(uid = "c2"))),
        ObserveJoinedBarbershopUseCase(repo, FakeJoinedStore().apply { saved["c2"] = "t1" }),
        ObserveMyLoyaltyUseCase(repo),
        loyalty,
        clock,
        com.barberia.feature.booking.domain.usecase.GetMyStampsUseCase(repo)
    )

    private fun rewardsVm() = com.barberia.feature.shop.presentation.owner.ShopRewardsViewModel(
        ObserveSessionUserUseCase(FakeUserSession(user(StaffRole.OWNER).copy(staffTenantId = "t1"))),
        com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase(repo),
        com.barberia.feature.booking.domain.usecase.ChangeShopRewardsUseCase(repo)
    )

    @Test fun `RW-1 el duenio edita su programa y lo guarda`() {
        val vm = rewardsVm()
        assertEquals(com.barberia.feature.booking.domain.model.ShopRewards.DEFAULT, vm.state.value.draft)
        assertFalse(vm.state.value.dirty)
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopRewardsIntent.VisitsChanged(-5))
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopRewardsIntent.RewardChanged("Barba gratis"))
        assertEquals(5, vm.state.value.draft.visits)
        assertTrue(vm.state.value.dirty)
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopRewardsIntent.Save)
        assertEquals(shopRewards, repo.barbershops["t1"]!!.rewards)
        assertFalse(vm.state.value.dirty)
        assertTrue(vm.state.value.saved)
    }

    @Test fun `RW-2 al cambiar la meta se avisa que los premios se recalculan`() {
        val vm = rewardsVm()
        assertFalse(vm.state.value.goalChanged)
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopRewardsIntent.RewardChanged("Barba gratis"))
        assertFalse(vm.state.value.goalChanged) // cambiar solo el premio no avisa
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopRewardsIntent.VisitsChanged(-2))
        assertTrue(vm.state.value.goalChanged)
    }

    @Test fun `REM-1-b el duenio elige a los cuantos dias se les recuerda volver`() {
        val vm = rewardsVm()
        assertEquals(21, vm.state.value.draft.revisitDays)
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopRewardsIntent.RevisitDaysChanged(35))
        assertTrue(vm.state.value.dirty)
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopRewardsIntent.RevisitDaysChanged(99)) // no es opción
        assertEquals(35, vm.state.value.draft.revisitDays)
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopRewardsIntent.Save)
        assertEquals(35, repo.barbershops["t1"]!!.rewards.revisitDays)
    }

    @Test fun `REF-1 el duenio apaga las invitaciones de sus clientes`() {
        val vm = rewardsVm()
        assertTrue(vm.state.value.draft.referrals)
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopRewardsIntent.ReferralsChanged(false))
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopRewardsIntent.Save)
        assertFalse(repo.barbershops["t1"]!!.rewards.referrals)
    }

    @Test fun `RW-1 las visitas no bajan de 3 ni suben de 30`() {
        val vm = rewardsVm()
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopRewardsIntent.VisitsChanged(-50))
        assertEquals(3, vm.state.value.draft.visits)
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopRewardsIntent.VisitsChanged(+100))
        assertEquals(30, vm.state.value.draft.visits)
    }

    @Test fun `RW-1 apagar el programa y el premio demasiado largo no se guarda`() {
        val vm = rewardsVm()
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopRewardsIntent.EnabledChanged(false))
        assertFalse(vm.state.value.draft.enabled)
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopRewardsIntent.RewardChanged("x".repeat(41)))
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopRewardsIntent.Save)
        assertEquals(BookingFailure.InvalidRewards, vm.state.value.failure)
        assertTrue(repo.barbershops["t1"]!!.rewards.enabled)
    }

    // ── LOC-1: ubicación de la barbería ──────────────────────────────────────
    private fun locationVm() = com.barberia.feature.shop.presentation.owner.ShopLocationViewModel(
        ObserveSessionUserUseCase(FakeUserSession(user(StaffRole.OWNER).copy(staffTenantId = "t1"))),
        com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase(repo),
        com.barberia.feature.booking.domain.usecase.ChangeShopLocationUseCase(repo)
    )

    @Test fun `LOC-1 el duenio escribe la direccion y la guarda`() {
        val vm = locationVm()
        assertTrue(vm.state.value.loaded)
        assertEquals("", vm.state.value.address)
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopLocationIntent.AddressChanged("Av. Juárez 12"))
        assertTrue(vm.state.value.dirty)
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopLocationIntent.Save)
        assertEquals(com.barberia.feature.booking.domain.model.ShopLocation("Av. Juárez 12"), repo.barbershops["t1"]!!.location)
        assertFalse(vm.state.value.dirty)
        assertTrue(vm.state.value.saved)
    }

    @Test fun `LOC-3 si escribe otra direccion despues de usar su ubicacion el mapa usa lo escrito`() {
        repo.barbershops["t1"] = repo.barbershops["t1"]!!.copy(
            location = com.barberia.feature.booking.domain.model.ShopLocation("Mi casa, Calle 1", 19.1, -99.1)
        )
        val vm = locationVm()
        assertEquals(19.1, vm.state.value.lat)
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopLocationIntent.AddressChanged("Av. Reforma 50, Centro"))
        assertEquals(null, vm.state.value.lat)
        assertTrue(vm.state.value.pinDropped)
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopLocationIntent.Save)
        assertEquals(com.barberia.feature.booking.domain.model.ShopLocation("Av. Reforma 50, Centro"), repo.barbershops["t1"]!!.location)
    }

    @Test fun `LOC-1 usar mi ubicacion pone coordenadas y si no hay direccion la propone`() {
        val vm = locationVm()
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopLocationIntent.GotPosition(19.43, -99.13, "Av. Juárez 12, Centro"))
        assertEquals("Av. Juárez 12, Centro", vm.state.value.address)
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopLocationIntent.AddressChanged("Mi local, Av. Juárez 12"))
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopLocationIntent.GotPosition(19.5, -99.2, "Otra calle"))
        assertEquals("Mi local, Av. Juárez 12", vm.state.value.address) // no pisa lo que escribió
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopLocationIntent.Save)
        assertEquals(
            com.barberia.feature.booking.domain.model.ShopLocation("Mi local, Av. Juárez 12", 19.5, -99.2),
            repo.barbershops["t1"]!!.location
        )
    }

    @Test fun `LOC-1 quitar el punto deja solo la direccion y una direccion corta no se guarda`() {
        val vm = locationVm()
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopLocationIntent.GotPosition(19.43, -99.13, null))
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopLocationIntent.ClearPosition)
        assertEquals(null, vm.state.value.lat)
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopLocationIntent.AddressChanged("Av"))
        vm.onIntent(com.barberia.feature.shop.presentation.owner.ShopLocationIntent.Save)
        assertEquals(BookingFailure.InvalidLocation, vm.state.value.failure)
        assertEquals(null, repo.barbershops["t1"]!!.location)
    }

    // ── F7-5: buscar y ver más clientes ──────────────────────────────────────
    @Test fun `F7-5 buscar por nombre sin importar acentos ni mayusculas`() {
        repo.clients["c3"] = ClientRecord("c3", "José Pérez", 1, 0, 0, null)
        val vm = clientsVm()
        vm.onIntent(ClientsIntent.QueryChanged("jose"))
        assertEquals(listOf("c3"), vm.state.value.visible.map { it.uid })
        vm.onIntent(ClientsIntent.QueryChanged("  "))
        assertEquals(3, vm.state.value.visible.size)
    }

    @Test fun `F7-5 se cargan de 50 en 50 y Ver mas trae los siguientes`() {
        repeat(60) { repo.clients["x$it"] = ClientRecord("x$it", "Cliente $it", 1, 0, 0, null) }
        val vm = clientsVm()
        assertEquals(com.barberia.feature.shop.presentation.clients.ClientsState.PAGE, vm.state.value.clients.size)
        assertTrue(vm.state.value.hasMore)
        vm.onIntent(ClientsIntent.ShowMore)
        assertEquals(62, vm.state.value.clients.size)
        assertFalse(vm.state.value.hasMore)
    }

    @Test fun `F7-5 si no estan todos cargados se puede buscar en todos y se juntan sin repetir`() {
        repeat(60) { repo.clients["x$it"] = ClientRecord("x$it", "Cliente $it", 1, 0, 0, null) }
        repo.clients["z9"] = ClientRecord("z9", "Zoé Núñez", 4, 0, 0, null)
        val vm = clientsVm()
        vm.onIntent(ClientsIntent.QueryChanged("zoe"))
        assertTrue(vm.state.value.canSearchAll)
        assertEquals(emptyList<String>(), vm.state.value.visible.map { it.uid })
        vm.onIntent(ClientsIntent.SearchAll)
        assertEquals(listOf("zoe"), repo.clientSearches)
        assertEquals(listOf("z9"), vm.state.value.visible.map { it.uid })
        assertFalse(vm.state.value.canSearchAll) // ya se buscó esto
        // Cambiar lo escrito olvida el resultado anterior.
        vm.onIntent(ClientsIntent.QueryChanged("zo"))
        assertEquals(emptyList<String>(), vm.state.value.visible.map { it.uid })
    }

    @Test fun `F7-5 con todos cargados no hace falta buscar en todos`() {
        val vm = clientsVm()
        vm.onIntent(ClientsIntent.QueryChanged("jose"))
        assertFalse(vm.state.value.canSearchAll)
        vm.onIntent(ClientsIntent.SearchAll)
        assertEquals(emptyList<String>(), repo.clientSearches)
    }

    // ── F7-4: con la pantalla abierta la hora avanza ─────────────────────────
    private class MovingClock(var now: Instant) : Clock() {
        override fun getZone(): ZoneId = ZoneId.of("UTC")
        override fun withZone(zone: ZoneId?) = this
        override fun instant() = now
    }

    @Test fun `F7-4 en Clientes la penalizacion se quita sola al vencer`() {
        val moving = MovingClock(now)
        repo.clients["c2"] = repo.clients["c2"]!!.copy(penaltyUntil = now.plusSeconds(30))
        val vm = clientsVm(moving)
        val beto = { vm.state.value.clients.first { it.uid == "c2" } }
        assertTrue(vm.state.value.isPenalized(beto()))
        moving.now = now.plusSeconds(90)
        main.scheduler.advanceTimeBy(61_000)
        assertFalse(vm.state.value.isPenalized(beto()))
    }

    @Test fun `F7-4 el cliente penalizado puede reservar en cuanto vence`() {
        val moving = MovingClock(now)
        repo.clients["c2"] = repo.clients["c2"]!!.copy(penaltyUntil = now.plusSeconds(30))
        val vm = loyaltyVm(moving)
        assertFalse(vm.state.value.canBook)
        moving.now = now.plusSeconds(90)
        main.scheduler.advanceTimeBy(61_000)
        assertTrue(vm.state.value.canBook)
    }
}
