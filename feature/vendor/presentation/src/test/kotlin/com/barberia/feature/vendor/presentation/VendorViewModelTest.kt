package com.barberia.feature.vendor.presentation

import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.testing.FakeUserSession
import com.barberia.core.session.testing.user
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

    private fun session(uid: String) = ObserveSessionUserUseCase(FakeUserSession(user().copy(uid = uid)))

    private fun vm(uid: String = "ceo") = VendorViewModel(
        session(uid),
        IsVendorUseCase(repo),
        LoadVendorPanelUseCase(repo, clock),
        ActivateLicenseUseCase(repo, clock),
        SuspendLicenseUseCase(repo),
        ResumeLicenseUseCase(repo, clock),
        clock,
        com.barberia.feature.vendor.domain.GiveReferralMonthUseCase(repo, clock)
    )

    @Test fun `REF-1-c el primer recomendado que paga solo le da el mes a el y el CEO ve que lleva 1 de 3`() {
        repo.shops += VendorShop(
            "t3",
            "Nueva",
            now,
            ShopLicense(LicenseStatus.ACTIVE, LicensePlan.BASIC, now.plus(Duration.ofDays(30))),
            referredBy = "t2"
        )
        val vm = vm()
        assertEquals(listOf("t3" to "t2"), vm.state.value.referrals.map { (a, b) -> a.id to b.id })
        assertEquals("Navaja", vm.state.value.referrerName("t3"))
        assertEquals(0, vm.state.value.referralProgress("t2"))
        vm.onIntent(VendorIntent.GiveReferralMonth("t3"))
        assertEquals(listOf("t3"), repo.referralGrants.map { it.shop.id }) // al tercero gana también quien recomienda
        assertTrue(vm.state.value.referrals.isEmpty())
        assertEquals(1, vm.state.value.referralProgress("t2"))
    }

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

    @Test fun `PLN-1 el monto se propone con la lista de precios y sigue al plan, la vigencia y Fundador`() {
        val vm = vm()
        vm.onIntent(VendorIntent.OpenActivate("t1"))
        fun amount() = (vm.state.value.dialog as VendorDialog.Activate).amount
        assertEquals("1990", amount()) // Básico anual
        vm.onIntent(VendorIntent.TermChanged(LicenseTerm.MONTH))
        assertEquals("249", amount())
        vm.onIntent(VendorIntent.PlanChanged(LicensePlan.TEAM))
        assertEquals("599", amount())
        vm.onIntent(VendorIntent.TermChanged(LicenseTerm.YEAR))
        vm.onIntent(VendorIntent.FounderChanged(true))
        assertEquals("2495", amount())
        vm.onIntent(VendorIntent.AmountChanged("2000")) // el CEO puede escribir otro monto
        vm.onIntent(VendorIntent.ConfirmActivate)
        assertEquals(2000, repo.applied.getValue("t1").second.amount)
        assertEquals(LicensePlan.TEAM, repo.applied.getValue("t1").first.plan)
    }

    @Test fun `PLN-1 renovar propone el mismo plan con su precio`() {
        val vm = vm()
        vm.onIntent(VendorIntent.OpenActivate("t2"))
        val d = vm.state.value.dialog as VendorDialog.Activate
        assertEquals(LicensePlan.PRO, d.plan)
        assertEquals("3490", d.amount)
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
