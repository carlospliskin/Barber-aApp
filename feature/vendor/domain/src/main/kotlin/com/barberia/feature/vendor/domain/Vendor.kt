package com.barberia.feature.vendor.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.license.domain.LicensePolicy
import com.barberia.feature.license.domain.LicenseState
import com.barberia.feature.license.domain.LicenseStatus
import com.barberia.feature.license.domain.ShopLicense
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** Bloque 11: una barbería como la ve el CEO (nunca sus citas ni sus clientes). */
data class VendorShop(val id: String, val name: String, val createdAt: Instant?, val license: ShopLicense?) {
    fun state(now: Instant): LicenseState = LicensePolicy.state(license, now)
}

/** Qué se anotó en `licenseHistory` (las reglas aceptan estos `term`). */
enum class PaymentKind { MONTH, YEAR, LIFETIME, TRIAL, SUSPEND, RESUME }

/** Un renglón del historial de una licencia, para sumar lo cobrado. [amount] en pesos; null = no se dijo. */
data class VendorPayment(val tenantId: String, val kind: PaymentKind, val at: Instant, val amount: Int?)

/** Lo que el CEO anota al cambiar una licencia. */
data class VendorRecord(val kind: PaymentKind, val note: String = "", val amount: Int? = null) {
    val isValid: Boolean get() = note.length <= MAX_NOTE && (amount == null || amount in 0..MAX_AMOUNT)

    companion object {
        const val MAX_NOTE = 200
        const val MAX_AMOUNT = 1_000_000
    }
}

enum class VendorFilter { ATTENTION, TRIAL, ACTIVE, OVERDUE, SUSPENDED, ALL }

/** A quién atender ya. [days] = días que faltan (o que pasaron, si venció); null sin fecha. */
data class Attention(val shop: VendorShop, val reason: Reason, val days: Int?) {
    enum class Reason { NO_LICENSE, OVERDUE, GRACE, TRIAL_OVER, TRIAL_ENDING, PAID_ENDING }
}

data class VendorStats(
    val total: Int,
    val trial: Int,
    val active: Int,
    val overdue: Int,
    val suspended: Int,
    val attention: Int,
    /** Pesos cobrados este mes (activaciones y renovaciones con monto). */
    val monthIncome: Int
)

data class VendorPanel(val shops: List<VendorShop>, val stats: VendorStats)

sealed interface VendorFailure {
    data object NoConnection : VendorFailure
    data object NotAllowed : VendorFailure
    data object InvalidPayment : VendorFailure
    data object CannotResume : VendorFailure
    data object NoLicense : VendorFailure
    data object InvalidContact : VendorFailure
    data object Unknown : VendorFailure
}

typealias VendorResult<T> = AppResult<VendorFailure, T>

/** Reglas del panel (de `VendorBoard` de la farmacia, con los estados de [LicensePolicy]). */
object VendorBoard {
    fun filter(all: List<VendorShop>, filter: VendorFilter, now: Instant): List<VendorShop> {
        fun of(vararg kinds: kotlin.reflect.KClass<out LicenseState>) = all.filter { s -> kinds.any { it.isInstance(s.state(now)) } }
        return when (filter) {
            VendorFilter.ATTENTION -> attention(all, now).map { it.shop }

            VendorFilter.TRIAL -> of(LicenseState.Trial::class).sortedBy { (it.state(now) as LicenseState.Trial).daysLeft }

            VendorFilter.ACTIVE -> of(LicenseState.Active::class).sortedBy { it.name.lowercase() }

            VendorFilter.OVERDUE -> of(
                LicenseState.Expired::class,
                LicenseState.Grace::class, // PLN-4: vencida, todavía con reservas
                LicenseState.TrialEnded::class,
                LicenseState.Missing::class
            )

            VendorFilter.SUSPENDED -> of(LicenseState.Suspended::class).sortedBy { it.name.lowercase() }

            VendorFilter.ALL -> all.sortedBy { it.name.lowercase() }
        }
    }

    /** Lo vencido primero (lo más viejo arriba) y luego lo que vence antes. Las suspendidas no: ya se atendieron. */
    fun attention(all: List<VendorShop>, now: Instant): List<Attention> = all.mapNotNull { s ->
        val expires = s.license?.expiresAt
        val ago = expires?.let { java.time.Duration.between(it, now).toDays().toInt() }
        when (val st = s.state(now)) {
            LicenseState.Missing -> Attention(s, Attention.Reason.NO_LICENSE, null)
            LicenseState.Expired -> Attention(s, Attention.Reason.OVERDUE, ago)
            is LicenseState.Grace -> Attention(s, Attention.Reason.GRACE, st.daysLeft)
            LicenseState.TrialEnded -> Attention(s, Attention.Reason.TRIAL_OVER, ago)
            is LicenseState.Trial -> if (st.needsAttention) Attention(s, Attention.Reason.TRIAL_ENDING, st.daysLeft) else null
            is LicenseState.Active -> if (st.needsAttention) Attention(s, Attention.Reason.PAID_ENDING, st.daysLeft) else null
            LicenseState.Suspended -> null
        }
    }.sortedWith(compareBy<Attention> { if (it.reason in ENDING) 1 else 0 }.thenBy { s -> s.shop.license?.expiresAt ?: Instant.MIN })

    private val PAID = setOf(PaymentKind.MONTH, PaymentKind.YEAR, PaymentKind.LIFETIME)

    private val ENDING = setOf(Attention.Reason.TRIAL_ENDING, Attention.Reason.PAID_ENDING)

    fun stats(all: List<VendorShop>, payments: List<VendorPayment>, now: Instant, zone: ZoneId): VendorStats {
        val month = YearMonth.from(now.atZone(zone))
        return VendorStats(
            total = all.size,
            trial = filter(all, VendorFilter.TRIAL, now).size,
            active = filter(all, VendorFilter.ACTIVE, now).size,
            overdue = filter(all, VendorFilter.OVERDUE, now).size,
            suspended = filter(all, VendorFilter.SUSPENDED, now).size,
            attention = attention(all, now).size,
            monthIncome = payments
                .filter { it.kind in PAID }
                .filter { YearMonth.from(it.at.atZone(zone)) == month }
                .sumOf { it.amount ?: 0 }
        )
    }

    /** Suspender conserva plan y vigencia (la vigencia sigue corriendo, como en la farmacia). */
    fun suspend(license: ShopLicense): ShopLicense = license.copy(status = LicenseStatus.REVOKED)

    /** Quitar la suspensión con el mismo plan y vencimiento; null si no está suspendida o ya venció. */
    fun resume(license: ShopLicense, now: Instant): ShopLicense? {
        if (license.status != LicenseStatus.REVOKED) return null
        if (license.expiresAt?.isAfter(now) == false) return null
        val status = if (license.plan ==
            com.barberia.feature.license.domain.LicensePlan.TRIAL
        ) {
            LicenseStatus.TRIAL
        } else {
            LicenseStatus.ACTIVE
        }
        return license.copy(status = status)
    }
}
