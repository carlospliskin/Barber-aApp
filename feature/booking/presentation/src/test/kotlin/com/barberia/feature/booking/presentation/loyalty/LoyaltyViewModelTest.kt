package com.barberia.feature.booking.presentation.loyalty

import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.testing.FakeUserSession
import com.barberia.core.session.testing.user
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.ClientRecord
import com.barberia.feature.booking.domain.model.ClientReferral
import com.barberia.feature.booking.domain.model.LoyaltyPolicy
import com.barberia.feature.booking.domain.model.ShopRewards
import com.barberia.feature.booking.domain.model.StampEntry
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.testing.FakeJoinedStore
import com.barberia.feature.booking.domain.usecase.GetMyStampsUseCase
import com.barberia.feature.booking.domain.usecase.ObserveJoinedBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.ObserveMyLoyaltyUseCase
import com.barberia.feature.catalog.domain.model.Money
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** NAV-5-b: Premios pide su historial una vez, al abrirse, y solo si la barbería tiene premios. */
@OptIn(ExperimentalCoroutinesApi::class)
class LoyaltyViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private val zone = ZoneId.of("America/Mexico_City")
    private val clock = Clock.fixed(Instant.parse("2026-12-12T18:00:00Z"), zone)
    private val bookings = FakeBookingRepository()
    private val store = FakeJoinedStore()
    private val day = LocalDate.of(2026, 12, 1)

    private fun vm(rewards: ShopRewards = ShopRewards.DEFAULT): LoyaltyViewModel {
        bookings.barbershops["t1"] = Barbershop("t1", "Gold", zone, "ABC234", rewards = rewards)
        store.saved["uid-1"] = "t1"
        bookings.clients["uid-1"] = ClientRecord("uid-1", "Ana", 1, 0, 0, null, bonus = 1)
        bookings.seed(
            Appointment(
                "a1", "t1", "uid-1", "Ana", "b1", "Luis", "s1", "Fade", Money(15_000), day, 600, 630,
                AppointmentStatus.COMPLETED, day.atStartOfDay(zone).plusHours(10).toInstant()
            )
        )
        bookings.referrals.value =
            listOf(ClientReferral("leo", "uid-1", rewarded = true, rewardedAt = Instant.parse("2026-11-20T18:00:00Z")))
        return LoyaltyViewModel(
            ObserveSessionUserUseCase(FakeUserSession(user())),
            ObserveJoinedBarbershopUseCase(bookings, store),
            ObserveMyLoyaltyUseCase(bookings),
            LoyaltyPolicy(),
            clock,
            GetMyStampsUseCase(bookings)
        )
    }

    @Test fun `sin abrir Premios no se lee el historial`() {
        val vm = vm()
        assertNull(vm.state.value.history)
        assertEquals(0, bookings.pastVisitsCalls)
    }

    @Test fun `al abrir Premios trae los sellos y los amigos, una sola vez`() {
        val vm = vm()
        vm.onIntent(LoyaltyIntent.LoadHistory)
        vm.onIntent(LoyaltyIntent.LoadHistory)
        assertEquals(
            listOf(StampEntry.Visit(day, "Fade"), StampEntry.Referral(LocalDate.of(2026, 11, 20))),
            vm.state.value.history
        )
        assertEquals(1, vm.state.value.friendsCame)
        assertEquals(1, bookings.pastVisitsCalls)
    }

    @Test fun `con premios apagados no gasta lecturas`() {
        val vm = vm(ShopRewards(enabled = false))
        vm.onIntent(LoyaltyIntent.LoadHistory)
        assertNull(vm.state.value.history)
        assertEquals(0, bookings.pastVisitsCalls)
    }
}
