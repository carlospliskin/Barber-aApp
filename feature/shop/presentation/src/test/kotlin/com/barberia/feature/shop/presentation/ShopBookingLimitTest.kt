package com.barberia.feature.shop.presentation

import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.StaffRole
import com.barberia.core.session.testing.FakeUserSession
import com.barberia.core.session.testing.user
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.ChangeMaxActiveUseCase
import com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase
import com.barberia.feature.shop.presentation.owner.ShopBookingLimitIntent
import com.barberia.feature.shop.presentation.owner.ShopBookingLimitViewModel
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

/** MAX-1: el dueño elige cuántas citas activas puede tener cada cliente (1–5; 2 si nunca lo cambió). */
@OptIn(ExperimentalCoroutinesApi::class)
class ShopBookingLimitTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private val repo = FakeBookingRepository().apply {
        barbershops["uid-1"] = Barbershop("uid-1", "Gold", ZoneId.of("America/Mexico_City"), null)
    }

    private fun vm(role: StaffRole = StaffRole.OWNER) = ShopBookingLimitViewModel(
        ObserveSessionUserUseCase(FakeUserSession(user(role))),
        GetBarbershopUseCase(repo),
        ChangeMaxActiveUseCase(repo)
    )

    @Test fun `empieza en 2, sube y baja dentro de 1 a 5 y se guarda`() {
        val vm = vm()
        assertEquals(2, vm.state.value.limit)
        repeat(6) { vm.onIntent(ShopBookingLimitIntent.Change(+1)) }
        assertEquals(5, vm.state.value.limit)
        assertEquals(5, repo.barbershops.getValue("uid-1").maxActive)
        repeat(9) { vm.onIntent(ShopBookingLimitIntent.Change(-1)) }
        assertEquals(1, vm.state.value.limit)
        assertEquals(1, repo.barbershops.getValue("uid-1").maxActive)
    }

    @Test fun `el barbero no la ve`() = assertNull(vm(StaffRole.BARBER).state.value.limit)
}
