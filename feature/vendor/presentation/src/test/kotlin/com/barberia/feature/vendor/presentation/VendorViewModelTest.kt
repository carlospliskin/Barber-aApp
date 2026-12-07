package com.barberia.feature.vendor.presentation

import com.barberia.feature.auth.domain.model.SessionState
import com.barberia.feature.auth.domain.testing.FakeSessionRepository
import com.barberia.feature.auth.domain.testing.user
import com.barberia.feature.auth.domain.usecase.ObserveCurrentUserUseCase
import com.barberia.feature.license.domain.LicensePlan
import com.barberia.feature.license.domain.LicenseStatus
import com.barberia.feature.license.domain.LicenseTerm
import com.barberia.feature.license.domain.ShopLicense
import com.barberia.feature.vendor.domain.ActivateLicenseUseCase
import com.barberia.feature.vendor.domain.IsVendorUseCase
import com.barberia.feature.vendor.domain.LoadVendorPanelUseCase
import com.barberia.feature.vendor.domain.PaymentKind
import com.barberia.feature.vendor.domain.ResumeLicenseUseCase
import com.barberia.feature.vendor.domain.SuspendLicenseUseCase
import com.barberia.feature.vendor.domain.VendorFailure
import com.barberia.feature.vendor.domain.VendorFilter
import com.barberia.feature.vendor.domain.VendorShop
import com.barberia.feature.vendor.domain.testing.FakeVendorRepository
import java.time.Clock
import java.time.Duration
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VendorViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private val now = Instant.parse("2026-12-07T18:00:00Z")
    private val clock = Clock.fixed(now, ZoneId.of("UTC"))
    private val repo = FakeVendorRepository().apply {
        vendors += "ceo"
        shops += VendorShop("t1", "Gold", now, ShopLicense(LicenseStatus.TRIAL, LicensePlan.TRIAL, now.plus(Duration.ofDays(2))))
        shops += VendorShop("t2", "Navaja", now, ShopLicense(LicenseStatus.ACTIVE, LicensePlan.PRO, now.plus(Duration.ofDays(300))))
    }

    private fun session(uid: String) = ObserveCurrentUserUseCase(FakeSessionRepository(SessionState.SignedIn(user().copy(uid = uid))))

    private fun vm(uid: String = "ceo") = VendorViewModel(
        session(uid),
        IsVendorUseCase(repo),
        LoadVendorPanelUseCase(repo, clock),
        ActivateLicenseUseCase(repo, clock),
        SuspendLicenseUseCase(repo),
        ResumeLicenseUseCase(repo, clock),
        clock
    )

    @Test fun `el CEO ve sus barberias y empieza en Atender`() {
        val s = vm().state.value
        assertTrue(s.isVendor)
        assertEquals(VendorFilter.ATTENTION, s.filter)
        assertEquals(listOf("t1"), s.visible.map { it.id }) // la prueba vence en 2 días
        assertEquals(2, s.panel!!.stats.total)
    }

    @Test fun `alguien que no es CEO no carga nada`() {
        val s = vm("eva").state.value
        assertFalse(s.isVendor)
        assertNull(s.panel)
    }

    @Test fun `cambiar de filtro`() {
        val vm = vm()
        vm.onIntent(VendorIntent.SelectFilter(VendorFilter.ACTIVE))
        assertEquals(listOf("t2"), vm.state.value.visible.map { it.id })
    }

    @Test fun `activar con plan, vigencia, monto y nota, recarga y cierra`() {
        val vm = vm()
        vm.onIntent(VendorIntent.OpenActivate("t1"))
        vm.onIntent(VendorIntent.PlanChanged(LicensePlan.PRO))
        vm.onIntent(VendorIntent.TermChanged(LicenseTerm.LIFETIME))
        vm.onIntent(VendorIntent.AmountChanged("3500"))
        vm.onIntent(VendorIntent.NoteChanged("Transferencia"))
        vm.onIntent(VendorIntent.ConfirmActivate)
        val (license, record) = repo.applied.getValue("t1")
        assertEquals(ShopLicense(LicenseStatus.ACTIVE, LicensePlan.PRO, null), license)
        assertEquals(3500, record.amount)
        assertEquals("Transferencia", record.note)
        assertNull(vm.state.value.dialog)
        assertTrue(vm.state.value.visible.none { it.id == "t1" }) // ya no hay que atenderla
    }

    @Test fun `monto con letras no se guarda`() {
        val vm = vm()
        vm.onIntent(VendorIntent.OpenActivate("t1"))
        vm.onIntent(VendorIntent.AmountChanged("12a"))
        vm.onIntent(VendorIntent.ConfirmActivate)
        assertEquals(VendorFailure.InvalidPayment, vm.state.value.failure)
        assertTrue(repo.applied.isEmpty())
    }

    @Test fun `suspender pide confirmar y reanudar la regresa`() {
        val vm = vm()
        vm.onIntent(VendorIntent.AskSuspend("t2"))
        assertEquals(VendorDialog.ConfirmSuspend("t2"), vm.state.value.dialog)
        vm.onIntent(VendorIntent.ConfirmSuspend)
        assertEquals(LicenseStatus.REVOKED, repo.applied.getValue("t2").first.status)
        vm.onIntent(VendorIntent.Resume("t2"))
        assertEquals(LicenseStatus.ACTIVE, repo.applied.getValue("t2").first.status)
        assertEquals(PaymentKind.RESUME, repo.applied.getValue("t2").second.kind)
    }

    @Test fun `entrada en Ajustes solo para el CEO`() {
        assertTrue(VendorAccessViewModel(session("ceo"), IsVendorUseCase(repo)).state.value.isVendor)
        assertFalse(VendorAccessViewModel(session("eva"), IsVendorUseCase(repo)).state.value.isVendor)
    }
}
