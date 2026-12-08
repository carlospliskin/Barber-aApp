package com.barberia.app

import com.barberia.app.theme.AppThemeViewModel
import com.barberia.app.theme.ThemeCache
import com.barberia.core.designsystem.theme.BarberPalette
import com.barberia.feature.auth.domain.model.AppMode
import com.barberia.feature.auth.domain.model.AuthUser
import com.barberia.feature.auth.domain.model.SessionState
import com.barberia.feature.auth.domain.model.StaffRole
import com.barberia.feature.auth.domain.testing.FakeSessionRepository
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.ShopTheme
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.testing.FakeJoinedStore
import com.barberia.feature.booking.domain.usecase.ChangeShopThemeUseCase
import com.barberia.feature.booking.domain.usecase.ObserveShopThemeUseCase
import com.barberia.feature.booking.presentation.owner.palette
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** T1: la app se pinta con los colores de la barbería de quien entra. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppThemeTest {
    private val cdmx = ZoneId.of("America/Mexico_City")
    private val session = FakeSessionRepository()
    private val joined = FakeJoinedStore()
    private val bookings = FakeBookingRepository().apply {
        barbershops["ana"] = Barbershop("ana", "Gold", cdmx, null, ShopTheme.WHISKY)
        barbershops["leo"] = Barbershop("leo", "Leo", cdmx, null, ShopTheme.POLE_CLASSIC)
    }
    private val cache = object : ThemeCache {
        var saved: BarberPalette? = null
        override fun last() = saved ?: BarberPalette.DEFAULT
        override fun save(palette: BarberPalette) {
            saved = palette
        }
    }

    private fun vm() = AppThemeViewModel(session, joined, ObserveShopThemeUseCase(bookings), cache)
    private fun signIn(user: AuthUser) {
        session.sessionFlow.value = SessionState.SignedIn(user)
    }

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun `cada tema de la barberia tiene su paleta`() {
        ShopTheme.entries.forEach { assertEquals(it.name, it.palette().name) }
    }

    @Test fun `sin sesion se usa Obsidiana y oro`() = runTest {
        assertEquals(BarberPalette.OBSIDIAN, vm().palette.value)
    }

    @Test fun `el dueno y su equipo ven el tema de su barberia`() = runTest {
        signIn(AuthUser("ana", "a@x.com", "Ana", true, staffTenantId = "ana", staffRole = StaffRole.OWNER))
        assertEquals(BarberPalette.WHISKY, vm().palette.value)
    }

    @Test fun `el cliente ve el tema de la barberia que eligio`() = runTest {
        joined.saved["eva"] = "leo"
        signIn(AuthUser("eva", "e@x.com", "Eva", true))
        assertEquals(BarberPalette.POLE_CLASSIC, vm().palette.value)
    }

    @Test fun `T1-b el personal que reserva como cliente ve los colores de esa barberia`() = runTest {
        joined.saved["ana"] = "leo"
        session.modeFlow.value = AppMode.CLIENT
        signIn(AuthUser("ana", "a@x.com", "Ana", true, staffTenantId = "ana", staffRole = StaffRole.OWNER))
        val vm = vm()
        assertEquals(BarberPalette.POLE_CLASSIC, vm.palette.value)
        session.modeFlow.value = AppMode.OWNER
        assertEquals(BarberPalette.WHISKY, vm.palette.value)
    }

    @Test fun `el cliente sin barberia ve el de por defecto`() = runTest {
        signIn(AuthUser("eva", "e@x.com", "Eva", true))
        assertEquals(BarberPalette.OBSIDIAN, vm().palette.value)
    }

    @Test fun `cuando el dueno cambia el tema la app cambia al momento y se recuerda`() = runTest {
        signIn(AuthUser("ana", "a@x.com", "Ana", true, staffTenantId = "ana", staffRole = StaffRole.OWNER))
        val vm = vm()
        ChangeShopThemeUseCase(bookings)("ana", ShopTheme.BRITISH_GREEN)
        assertEquals(BarberPalette.BRITISH_GREEN, vm.palette.value)
        assertEquals(BarberPalette.BRITISH_GREEN, cache.saved)
    }

    @Test fun `al abrir la app arranca con el ultimo tema (sin parpadeo) hasta que llega el real`() = runTest {
        cache.saved = BarberPalette.WINE
        session.sessionFlow.value = SessionState.Loading
        assertEquals(BarberPalette.WINE, vm().palette.value)
    }
}
