package com.barberia.feature.vendor.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.license.domain.LicensePlan
import com.barberia.feature.license.domain.LicenseStatus
import com.barberia.feature.license.domain.ShopLicense
import com.barberia.feature.vendor.domain.testing.FakeVendorRepository
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * REF-1 / REF-1-c: dueño→dueño. El recomendado gana un mes al pagar su primer plan; quien recomienda gana un mes por
 * cada 3 recomendados que pagan. Tope de 4 meses al año.
 */
class ReferralTest {
    private val now = Instant.parse("2026-12-09T18:00:00Z")
    private val clock = Clock.fixed(now, ZoneId.of("UTC"))
    private val repo = FakeVendorRepository()
    private val give = GiveReferralMonthUseCase(repo, clock)
    private val month = Duration.ofDays(30)

    private val paidUntil = now.plus(Duration.ofDays(365))
    private val referrer = VendorShop(
        "ana",
        "Gold",
        now.minus(Duration.ofDays(90)),
        ShopLicense(LicenseStatus.ACTIVE, LicensePlan.BASIC, now.plus(Duration.ofDays(10)))
    )
    private val referred = VendorShop(
        "bea",
        "Nueva",
        now.minus(Duration.ofDays(5)),
        ShopLicense(LicenseStatus.ACTIVE, LicensePlan.PRO, paidUntil),
        referredBy = "ana"
    )

    @Test fun `pendientes son los recomendados que ya pagaron y no han recibido su mes`() {
        val trial = referred.copy(id = "cris", license = ShopLicense(LicenseStatus.TRIAL, LicensePlan.TRIAL, now.plus(month)))
        val done = referred.copy(id = "dan", referralRewarded = true)
        val orphan = referred.copy(id = "eva", referredBy = "nadie")
        assertEquals(listOf(referred to referrer), Referrals.pending(listOf(referrer, referred, trial, done, orphan)))
    }

    @Test fun `REF-1-c el primero y el segundo que pagan solo le dan el mes al recomendado`() = runTest {
        assertEquals(AppResult.Success(Unit), give(referred, referrer, rewardedBefore = 0))
        assertEquals(listOf("bea"), repo.referralGrants.map { it.shop.id })
        repo.referralGrants.clear()
        give(referred, referrer, rewardedBefore = 1)
        assertEquals(listOf("bea"), repo.referralGrants.map { it.shop.id })
    }

    @Test fun `REF-1-c cuenta cuantos recomendados ya recibieron su mes`() {
        val two = referred.copy(id = "dan", referralRewarded = true)
        val other = referred.copy(id = "eva", referralRewarded = true, referredBy = "otro")
        assertEquals(1, Referrals.rewardedBy(listOf(referrer, referred, two, other), "ana"))
    }

    @Test fun `al tercero que paga los dos ganan 30 dias y se anota en el anio`() = runTest {
        assertEquals(AppResult.Success(Unit), give(referred, referrer, rewardedBefore = 2))
        val g = repo.referralGrants.associateBy { it.shop.id }
        assertEquals(paidUntil.plus(month), g.getValue("bea").license?.expiresAt)
        assertEquals(referrer.license!!.expiresAt!!.plus(month), g.getValue("ana").license?.expiresAt)
        assertEquals(1, g.getValue("ana").months)
        assertEquals(2026, g.getValue("ana").year)
        assertTrue(g.getValue("bea").markRewarded)
    }

    @Test fun `con la licencia vencida el mes cuenta desde hoy`() = runTest {
        val expired = referrer.copy(license = referrer.license!!.copy(expiresAt = now.minus(Duration.ofDays(3))))
        give(referred, expired, rewardedBefore = 2)
        assertEquals(now.plus(month), repo.referralGrants.first { it.shop.id == "ana" }.license?.expiresAt)
    }

    @Test fun `con 4 meses este anio ya no gana, pero el recomendado si`() = runTest {
        give(referred, referrer.copy(referralMonths = 4, referralYear = 2026), rewardedBefore = 5)
        val ana = repo.referralGrants.first { it.shop.id == "ana" }
        assertNull(ana.license)
        assertEquals(4, ana.months)
        assertEquals(paidUntil.plus(month), repo.referralGrants.first { it.shop.id == "bea" }.license?.expiresAt)
        // el año pasado no cuenta
        repo.referralGrants.clear()
        give(referred, referrer.copy(referralMonths = 4, referralYear = 2025), rewardedBefore = 5)
        assertEquals(1, repo.referralGrants.first { it.shop.id == "ana" }.months)
    }

    @Test fun `de por vida no suma dias y sin pagar o ya dado no se puede`() = runTest {
        give(referred, referrer.copy(license = ShopLicense(LicenseStatus.ACTIVE, LicensePlan.TEAM, null)), rewardedBefore = 2)
        assertNull(repo.referralGrants.first { it.shop.id == "ana" }.license)
        val trial = referred.copy(license = ShopLicense(LicenseStatus.TRIAL, LicensePlan.TRIAL, now.plus(month)))
        assertEquals(AppResult.Failure(VendorFailure.NotEligible), give(trial, referrer, 0))
        assertEquals(AppResult.Failure(VendorFailure.NotEligible), give(referred.copy(referralRewarded = true), referrer, 0))
        assertEquals(AppResult.Failure(VendorFailure.NotEligible), give(referred, referrer.copy(id = "otro"), 0))
    }
}
