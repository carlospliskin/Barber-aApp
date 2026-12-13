package com.barberia.feature.vendor.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.license.domain.LicensePlan
import com.barberia.feature.license.domain.LicensePolicy
import com.barberia.feature.license.domain.LicenseTerm
import com.barberia.feature.license.domain.VendorContact
import java.time.Clock
import java.time.ZoneId

class IsVendorUseCase(private val repo: VendorRepository) {
    suspend operator fun invoke(uid: String) = repo.isVendor(uid)
}

/** Barberías y lo cobrado desde el día 1 del mes (hora de México), ya contado. */
class LoadVendorPanelUseCase(
    private val repo: VendorRepository,
    private val clock: Clock,
    private val zone: ZoneId = ZoneId.of("America/Mexico_City")
) {
    suspend operator fun invoke(): VendorResult<VendorPanel> {
        val now = clock.instant()
        val shops = when (val r = repo.shops()) {
            is AppResult.Success -> r.value
            is AppResult.Failure -> return r
        }
        val since = now.atZone(zone).toLocalDate().withDayOfMonth(1).atStartOfDay(zone).toInstant()
        // Sin el historial el panel sigue sirviendo: solo no suma lo cobrado.
        val payments = (repo.payments(since) as? AppResult.Success)?.value.orEmpty()
        return AppResult.Success(VendorPanel(shops, VendorBoard.stats(shops, payments, now, zone)))
    }
}

/** Activar o renovar: renovar antes de vencer suma desde el vencimiento ([LicensePolicy.activate]). */
class ActivateLicenseUseCase(private val repo: VendorRepository, private val clock: Clock) {
    suspend operator fun invoke(shop: VendorShop, plan: LicensePlan, term: LicenseTerm, amount: Int?, note: String): VendorResult<Unit> {
        val kind = when (term) {
            LicenseTerm.MONTH -> PaymentKind.MONTH
            LicenseTerm.YEAR -> PaymentKind.YEAR
            LicenseTerm.LIFETIME -> PaymentKind.LIFETIME
        }
        val record = VendorRecord(kind, note.trim(), amount)
        if (!record.isValid) return AppResult.Failure(VendorFailure.InvalidPayment)
        val license = LicensePolicy.activate(plan, term, clock.instant(), shop.license)
        return repo.apply(shop.id, license, record)
    }
}

class SuspendLicenseUseCase(private val repo: VendorRepository) {
    suspend operator fun invoke(shop: VendorShop, note: String = ""): VendorResult<Unit> {
        val license = shop.license ?: return AppResult.Failure(VendorFailure.NoLicense)
        return repo.apply(shop.id, VendorBoard.suspend(license), VendorRecord(PaymentKind.SUSPEND, note.trim()))
    }
}

class ResumeLicenseUseCase(private val repo: VendorRepository, private val clock: Clock) {
    suspend operator fun invoke(shop: VendorShop, note: String = ""): VendorResult<Unit> {
        val license = shop.license?.let { VendorBoard.resume(it, clock.instant()) } ?: return AppResult.Failure(VendorFailure.CannotResume)
        return repo.apply(shop.id, license, VendorRecord(PaymentKind.RESUME, note.trim()))
    }
}

/** LIC-3: el contacto que el CEO tiene guardado (para editarlo en el panel). */
class GetVendorContactUseCase(private val repo: VendorRepository) {
    suspend operator fun invoke(): VendorResult<VendorContact?> = repo.contact()
}

/** LIC-3: guarda el contacto normalizado (52 + 10 dígitos); inválido no gasta escritura. */
class SaveVendorContactUseCase(private val repo: VendorRepository) {
    suspend operator fun invoke(contact: VendorContact): VendorResult<Unit> {
        val clean = contact.normalized()
        if (!clean.isValid) return AppResult.Failure(VendorFailure.InvalidContact)
        return repo.saveContact(clean)
    }
}

/**
 * REF-1: «Dar mes gratis» (lo hace el CEO al ver que el recomendado pagó). El recomendado siempre gana su mes; quien
 * recomienda, solo al completar 3 pagados (REF-1-c). [rewardedBefore]: recomendados suyos que ya recibieron su mes.
 */
class GiveReferralMonthUseCase(
    private val repo: VendorRepository,
    private val clock: Clock,
    private val zone: ZoneId = ZoneId.of("America/Mexico_City")
) {
    suspend operator fun invoke(referred: VendorShop, referrer: VendorShop, rewardedBefore: Int): VendorResult<Unit> {
        if (referred.referredBy != referrer.id || referred.referralRewarded || !Referrals.hasPaid(referred)) {
            return AppResult.Failure(VendorFailure.NotEligible)
        }
        val now = clock.instant()
        val year = now.atZone(zone).year
        val grants = listOfNotNull(
            Referrals.grant(referred, year, now, markRewarded = true, partner = referrer.name),
            Referrals.grant(referrer, year, now, markRewarded = false, partner = referred.name).takeIf {
                Referrals.referrerEarns(rewardedBefore)
            }
        )
        return repo.rewardReferral(grants)
    }
}
