package com.barberia.feature.vendor.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.license.domain.LicensePlan
import com.barberia.feature.license.domain.LicenseStatus
import com.barberia.feature.license.domain.LicenseTerm
import com.barberia.feature.license.domain.ShopLicense
import com.barberia.feature.license.domain.VendorContact
import com.barberia.feature.vendor.domain.testing.FakeVendorRepository
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VendorUseCasesTest {
    private val now = Instant.parse("2026-12-07T18:00:00Z")
    private val clock = Clock.fixed(now, ZoneId.of("UTC"))
    private val zone = ZoneId.of("America/Mexico_City")
    private val repo = FakeVendorRepository()
    private val trial =
        VendorShop(
            "t1",
            "Gold",
            now.minus(Duration.ofDays(3)),
            ShopLicense(LicenseStatus.TRIAL, LicensePlan.TRIAL, now.plus(Duration.ofDays(12)))
        )

    @Test fun `LIC-4 una barberia sin licencia (de antes del bloque 10) se activa desde el panel`() = runTest {
        repo.shops += trial.copy(license = null)
        assertEquals(
            AppResult.Success(Unit),
            ActivateLicenseUseCase(repo, clock)(trial.copy(license = null), LicensePlan.BASIC, LicenseTerm.YEAR, 1_200, "")
        )
        val l = repo.applied.getValue("t1").first
        assertEquals(LicenseStatus.ACTIVE, l.status)
        assertTrue(l.expiresAt!!.isAfter(now))
    }

    @Test fun `solo quien tiene vendors uid es CEO`() = runTest {
        repo.vendors += "ceo"
        assertEquals(AppResult.Success(true), IsVendorUseCase(repo)("ceo"))
        assertEquals(AppResult.Success(false), IsVendorUseCase(repo)("otro"))
    }

    @Test fun `el panel lee las barberias y los pagos desde el inicio del mes en Mexico`() = runTest {
        repo.shops += trial
        repo.payments += VendorPayment("t1", PaymentKind.YEAR, now.minus(Duration.ofDays(1)), 1_200)
        val panel = (LoadVendorPanelUseCase(repo, clock, zone)() as AppResult.Success).value
        assertEquals(listOf(trial), panel.shops)
        assertEquals(1_200, panel.stats.monthIncome)
        assertEquals(Instant.parse("2026-12-01T06:00:00Z"), repo.paymentsSince) // 1 dic 00:00 en CDMX
    }

    @Test fun `activar anual guarda la licencia y el pago en el historial`() = runTest {
        repo.shops += trial
        val r = ActivateLicenseUseCase(repo, clock)(trial, LicensePlan.PRO, LicenseTerm.YEAR, amount = 2_400, note = "Transferencia")
        assertEquals(AppResult.Success(Unit), r)
        val (license, record) = repo.applied.getValue("t1")
        assertEquals(ShopLicense(LicenseStatus.ACTIVE, LicensePlan.PRO, Instant.parse("2027-12-07T18:00:00Z")), license)
        assertEquals(VendorRecord(PaymentKind.YEAR, "Transferencia", 2_400), record)
    }

    @Test fun `PLN-1 activar un mes de Equipo anota un pago de mes`() = runTest {
        repo.shops += trial
        ActivateLicenseUseCase(repo, clock)(trial, LicensePlan.TEAM, LicenseTerm.MONTH, amount = 599, note = "")
        val (license, record) = repo.applied.getValue("t1")
        assertEquals(ShopLicense(LicenseStatus.ACTIVE, LicensePlan.TEAM, Instant.parse("2027-01-07T18:00:00Z")), license)
        assertEquals(VendorRecord(PaymentKind.MONTH, "", 599), record)
    }

    @Test fun `pago o nota fuera de rango no se guardan`() = runTest {
        val activate = ActivateLicenseUseCase(repo, clock)
        assertEquals(AppResult.Failure(VendorFailure.InvalidPayment), activate(trial, LicensePlan.BASIC, LicenseTerm.YEAR, -1, ""))
        assertEquals(AppResult.Failure(VendorFailure.InvalidPayment), activate(trial, LicensePlan.BASIC, LicenseTerm.YEAR, 1_000_001, ""))
        assertEquals(
            AppResult.Failure(VendorFailure.InvalidPayment),
            activate(trial, LicensePlan.BASIC, LicenseTerm.YEAR, null, "x".repeat(201))
        )
        assertTrue(repo.applied.isEmpty())
    }

    @Test fun `suspender y reanudar quedan en el historial`() = runTest {
        assertEquals(AppResult.Success(Unit), SuspendLicenseUseCase(repo)(trial))
        val suspended = repo.applied.getValue("t1").first
        assertEquals(LicenseStatus.REVOKED, suspended.status)
        assertEquals(PaymentKind.SUSPEND, repo.applied.getValue("t1").second.kind)

        assertEquals(AppResult.Success(Unit), ResumeLicenseUseCase(repo, clock)(trial.copy(license = suspended)))
        assertEquals(trial.license, repo.applied.getValue("t1").first)
        assertEquals(PaymentKind.RESUME, repo.applied.getValue("t1").second.kind)
    }

    @Test fun `no se reanuda una vencida ni se suspende sin licencia`() = runTest {
        val old = trial.copy(license = ShopLicense(LicenseStatus.REVOKED, LicensePlan.PRO, now.minusSeconds(60)))
        assertEquals(AppResult.Failure(VendorFailure.CannotResume), ResumeLicenseUseCase(repo, clock)(old))
        assertEquals(AppResult.Failure(VendorFailure.NoLicense), SuspendLicenseUseCase(repo)(trial.copy(license = null)))
    }

    @Test fun `LIC-3 el CEO guarda su contacto normalizado`() = runTest {
        val r = SaveVendorContactUseCase(repo)(VendorContact(" Carlos ", "55 1234 5678"))
        assertEquals(AppResult.Success(Unit), r)
        assertEquals(VendorContact("Carlos", "525512345678"), repo.contact)
    }

    @Test fun `LIC-3 un contacto invalido no se guarda`() = runTest {
        assertEquals(AppResult.Failure(VendorFailure.InvalidContact), SaveVendorContactUseCase(repo)(VendorContact("Carlos", "123")))
        assertEquals(null, repo.contact)
    }

    @Test fun `LIC-3 el panel trae el contacto guardado`() = runTest {
        repo.contact = VendorContact("Carlos", "525512345678")
        assertEquals(AppResult.Success(repo.contact), GetVendorContactUseCase(repo)())
    }
}
