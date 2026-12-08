package com.barberia.feature.shop.presentation.owner

import com.barberia.feature.auth.domain.model.SessionState
import com.barberia.feature.auth.domain.model.StaffRole
import com.barberia.feature.auth.domain.testing.FakeSessionRepository
import com.barberia.feature.auth.domain.testing.user
import com.barberia.feature.auth.domain.usecase.ObserveCurrentUserUseCase
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.EnsureShareCodeUseCase
import com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase
import java.time.ZoneId
import java.util.Random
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

/** R7/X1/R-11: el código del dueño para compartir (salió de BookingPresentationTest en AR3). */
@OptIn(ExperimentalCoroutinesApi::class)
class ShareCodePresentationTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private val bookings = FakeBookingRepository().apply {
        barbershops["t1"] = Barbershop("t1", "Barber Gold", ZoneId.of("America/Mexico_City"), shareCode = null)
    }

    // ── Código del dueño ──────────────────────────────────────────────────────
    @Test fun `X1 sin correo verificado no intenta crear el codigo y lo crea al verificar`() {
        val owner = FakeSessionRepository(
            SessionState.SignedIn(user(StaffRole.OWNER).copy(uid = "t1", staffTenantId = "t1", emailVerified = false))
        )
        val vm =
            ShareCodeViewModel(
                ObserveCurrentUserUseCase(owner),
                EnsureShareCodeUseCase(bookings, Random(3)),
                GetBarbershopUseCase(bookings)
            )
        assertEquals(0, bookings.claims) // no se gasta una escritura que las reglas rechazarían
        assertNull(vm.state.value.failure)

        owner.sessionFlow.value = SessionState.SignedIn(user(StaffRole.OWNER).copy(uid = "t1", staffTenantId = "t1", emailVerified = true))
        assertEquals(6, vm.state.value.code?.length)
    }

    @Test fun `R7 el duenio ve su codigo para compartir`() {
        val owner =
            FakeSessionRepository(SessionState.SignedIn(user(StaffRole.OWNER).copy(uid = "t1", staffTenantId = "t1", emailVerified = true)))
        val vm =
            ShareCodeViewModel(
                ObserveCurrentUserUseCase(owner),
                EnsureShareCodeUseCase(bookings, Random(3)),
                GetBarbershopUseCase(bookings)
            )
        assertEquals(bookings.barbershops["t1"]?.shareCode, vm.state.value.code)
        assertEquals(6, vm.state.value.code?.length)
    }

    @Test fun `R-11 el cartel para compartir lleva el nombre de la barberia`() {
        val owner =
            FakeSessionRepository(SessionState.SignedIn(user(StaffRole.OWNER).copy(uid = "t1", staffTenantId = "t1", emailVerified = true)))
        val vm =
            ShareCodeViewModel(
                ObserveCurrentUserUseCase(owner),
                EnsureShareCodeUseCase(bookings, Random(3)),
                GetBarbershopUseCase(bookings)
            )
        assertEquals("Barber Gold", vm.state.value.shopName)
    }
}
