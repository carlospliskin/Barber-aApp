package com.barberia.feature.shop.presentation

import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.StaffRole
import com.barberia.core.session.testing.FakeUserSession
import com.barberia.core.session.testing.user
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.GetShopLicenseUseCase
import com.barberia.feature.license.domain.LicensePlan
import com.barberia.feature.license.domain.LicensePolicy
import com.barberia.feature.license.domain.LicenseState
import com.barberia.feature.license.domain.LicenseStatus
import com.barberia.feature.license.domain.ShopLicense
import com.barberia.feature.shop.presentation.owner.ShopLicenseEffect
import com.barberia.feature.shop.presentation.owner.ShopLicenseIntent
import com.barberia.feature.shop.presentation.owner.ShopLicenseViewModel
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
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

/** Bloque 10: tarjeta "Tu plan" del dueño (y aviso arriba cuando la prueba o el plan están por terminar). */
@OptIn(ExperimentalCoroutinesApi::class)
class ShopLicensePresentationTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private val now = Instant.parse("2026-12-07T18:00:00Z")
    private val repo = FakeBookingRepository()

    private fun vm(role: StaffRole = StaffRole.OWNER) = ShopLicenseViewModel(
        ObserveSessionUserUseCase(FakeUserSession(user(role))),
        GetShopLicenseUseCase(repo, Clock.fixed(now, ZoneOffset.UTC)),
        com.barberia.feature.booking.domain.usecase.GetVendorContactUseCase(repo)
    )

    @Test fun `LIC-3 con el aviso urgente trae el WhatsApp del CEO`() {
        repo.licenses["uid-1"] = LicensePolicy.newTrial(now.minusSeconds(14L * 86_400))
        repo.vendorContact = com.barberia.feature.license.domain.VendorContact("Carlos", "525512345678")
        assertEquals("525512345678", vm().state.value.contact?.whatsapp)
    }

    @Test fun `LIC-3 si todo esta bien no gasta la lectura del contacto`() {
        repo.licenses["uid-1"] = ShopLicense(LicenseStatus.ACTIVE, LicensePlan.PRO, null)
        repo.vendorContact = com.barberia.feature.license.domain.VendorContact("Carlos", "525512345678")
        assertNull(vm().state.value.contact)
        assertEquals(0, repo.vendorContactReads)
    }

    @Test fun `el duenio ve su prueba y los dias que quedan`() {
        val trial = LicensePolicy.newTrial(now.minusSeconds(10L * 86_400))
        repo.licenses["uid-1"] = trial
        val s = vm().state.value
        assertEquals(LicenseState.Trial(5), s.status)
        assertEquals(trial, s.license)
    }

    @Test fun `de por vida`() {
        repo.licenses["uid-1"] = ShopLicense(LicenseStatus.ACTIVE, LicensePlan.PRO, null)
        assertEquals(LicenseState.Active(null), vm().state.value.status)
    }

    @Test fun `un barbero no ve la tarjeta`() = assertNull(vm(StaffRole.BARBER).state.value.status)

    @Test fun `sin conexion no se muestra nada (no se asusta al duenio)`() {
        repo.barbershopFailure = BookingFailure.NoConnection
        assertNull(vm().state.value.status)
    }

    @Test fun `PLN-2 Hablar con soporte trae el contacto una sola vez y abre WhatsApp`() = runTest {
        repo.licenses["uid-1"] = ShopLicense(LicenseStatus.ACTIVE, LicensePlan.PRO, null)
        val carlos = com.barberia.feature.license.domain.VendorContact("Carlos", "525512345678")
        repo.vendorContact = carlos
        val vm = vm()
        vm.onIntent(ShopLicenseIntent.ContactSupport)
        assertEquals(ShopLicenseEffect.OpenSupport(carlos), vm.effects.first())
        vm.onIntent(ShopLicenseIntent.ContactSupport)
        assertEquals(ShopLicenseEffect.OpenSupport(carlos), vm.effects.first())
        assertEquals(1, repo.vendorContactReads)
    }

    @Test fun `SOP-2 sin contacto publicado abre el WhatsApp de soporte de siempre`() = kotlinx.coroutines.runBlocking {
        repo.licenses["uid-1"] = ShopLicense(LicenseStatus.ACTIVE, LicensePlan.PRO, null)
        repo.vendorContact = null
        val vm = vm()
        vm.onIntent(ShopLicenseIntent.ContactSupport)
        val open = vm.effects.first() as ShopLicenseEffect.OpenSupport
        assertEquals("525654538199", open.contact.whatsapp)
        assertEquals(false, vm.state.value.contactMissing)
    }
}
