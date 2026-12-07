package com.barberia.feature.booking.presentation

import com.barberia.feature.auth.domain.model.SessionState
import com.barberia.feature.auth.domain.model.StaffRole
import com.barberia.feature.auth.domain.testing.FakeSessionRepository
import com.barberia.feature.auth.domain.testing.user
import com.barberia.feature.auth.domain.usecase.ObserveCurrentUserUseCase
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.ShopTheme
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.ChangeShopThemeUseCase
import com.barberia.feature.booking.domain.usecase.ObserveShopThemeUseCase
import com.barberia.feature.booking.presentation.owner.ShopThemeIntent
import com.barberia.feature.booking.presentation.owner.ShopThemeViewModel
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** T1: tarjeta del dueño para elegir los colores de su barbería. */
@OptIn(ExperimentalCoroutinesApi::class)
class ShopThemePresentationTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private val repo = FakeBookingRepository().apply {
        barbershops["uid-1"] = Barbershop("uid-1", "Gold", ZoneId.of("America/Mexico_City"), null)
    }

    private fun vm(role: StaffRole = StaffRole.OWNER, verified: Boolean = true) = ShopThemeViewModel(
        ObserveCurrentUserUseCase(FakeSessionRepository(SessionState.SignedIn(user(role).copy(emailVerified = verified)))),
        ObserveShopThemeUseCase(repo),
        ChangeShopThemeUseCase(repo)
    )

    @Test fun `muestra el tema actual y lo cambia`() {
        val vm = vm()
        assertEquals(ShopTheme.OBSIDIAN, vm.state.value.theme)
        vm.onIntent(ShopThemeIntent.Select(ShopTheme.WINE))
        assertEquals(ShopTheme.WINE, vm.state.value.theme)
        assertFalse(vm.state.value.saving)
        assertNull(vm.state.value.failure)
    }

    @Test fun `si falla se avisa y queda el tema de antes`() {
        val vm = vm()
        repo.failure = BookingFailure.NoConnection
        vm.onIntent(ShopThemeIntent.Select(ShopTheme.WINE))
        assertEquals(ShopTheme.OBSIDIAN, vm.state.value.theme)
        assertEquals(BookingFailure.NoConnection, vm.state.value.failure)
    }

    @Test fun `un barbero no ve la tarjeta`() = assertNull(vm(StaffRole.BARBER).state.value.theme)

    @Test fun `sin correo verificado no se muestra (las reglas no lo dejarian guardar)`() = assertNull(
        vm(verified = false).state.value.theme
    )
}
