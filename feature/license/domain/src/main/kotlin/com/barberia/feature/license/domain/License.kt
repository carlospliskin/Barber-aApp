package com.barberia.feature.license.domain

import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

/**
 * Bloque 10: licencia de una barbería, en `tenants/{id}.license`. Modelo tomado de la farmacia (MedikApp): la prueba la
 * crea el dueño al registrarse (las reglas la limitan a 15 días) y solo el proveedor (CEO) la cambia.
 * Las reglas (`vigente`, `licenciaValida`) repiten lo mismo: si cambia una, cambia la otra.
 */
enum class LicenseStatus { TRIAL, ACTIVE, REVOKED }

/**
 * Decisión del dueño (7-dic-2026): Básico hasta 3 barberos, Pro hasta 5. La prueba da lo del Pro.
 * PLN-1 (9-dic-2026): Equipo hasta 10, para barberías grandes (las reglas cuentan hasta 20 activos).
 */
enum class LicensePlan(val maxBarbers: Int) { TRIAL(5), BASIC(3), PRO(5), TEAM(10) }

/** Decisión del dueño (7-dic-2026): anual o de por vida. PLN-1 (9-dic-2026): también por mes. */
enum class LicenseTerm { MONTH, YEAR, LIFETIME }

/** [expiresAt] null = de por vida (solo ACTIVE; una prueba siempre vence). */
data class ShopLicense(val status: LicenseStatus, val plan: LicensePlan, val expiresAt: Instant?) {
    val maxBarbers: Int get() = plan.maxBarbers
}

sealed interface LicenseState {
    /** Barbería creada antes de las licencias (solo datos de prueba). */
    data object Missing : LicenseState

    data class Trial(val daysLeft: Int) : LicenseState

    /** [daysLeft] null = de por vida. */
    data class Active(val daysLeft: Int?) : LicenseState

    /** PLN-4: un plan pagado ya venció, pero sigue recibiendo reservas [daysLeft] días mientras llega el pago. */
    data class Grace(val daysLeft: Int) : LicenseState

    data object TrialEnded : LicenseState

    data object Expired : LicenseState

    data object Suspended : LicenseState

    /** Los clientes y el personal pueden crear citas nuevas. Lo ya agendado se atiende o se cancela siempre. */
    val allowsBooking: Boolean get() = this is Trial || this is Active || this is Grace

    /** El dueño ve el aviso: la prueba o el plan están por terminar, o ya no reciben reservas. */
    val needsAttention: Boolean
        get() = when (this) {
            is Trial -> daysLeft <= LicensePolicy.TRIAL_WARN_DAYS
            is Active -> daysLeft != null && daysLeft <= LicensePolicy.PAID_WARN_DAYS
            is Grace, Missing, TrialEnded, Expired, Suspended -> true
        }
}

object LicensePolicy {
    const val TRIAL_DAYS = 15L
    const val TRIAL_WARN_DAYS = 5
    const val PAID_WARN_DAYS = 15

    /** PLN-4: días que un plan pagado sigue recibiendo reservas después de vencer (la prueba no tiene). */
    const val GRACE_DAYS = 3L
    private const val SECONDS_PER_DAY = 86_400L

    fun newTrial(now: Instant): ShopLicense = ShopLicense(LicenseStatus.TRIAL, LicensePlan.TRIAL, now.plus(Duration.ofDays(TRIAL_DAYS)))

    fun state(license: ShopLicense?, now: Instant): LicenseState {
        license ?: return LicenseState.Missing
        if (license.status == LicenseStatus.REVOKED) return LicenseState.Suspended
        val expires = license.expiresAt
        if (expires == null) {
            return if (license.status == LicenseStatus.ACTIVE) LicenseState.Active(null) else LicenseState.TrialEnded
        }
        if (!now.isBefore(expires)) {
            if (license.status == LicenseStatus.TRIAL) return LicenseState.TrialEnded
            val graceEnds = expires.plus(Duration.ofDays(GRACE_DAYS))
            return if (now.isBefore(graceEnds)) LicenseState.Grace(daysLeft(now, graceEnds)) else LicenseState.Expired
        }
        val left = daysLeft(now, expires)
        return if (license.status == LicenseStatus.TRIAL) LicenseState.Trial(left) else LicenseState.Active(left)
    }

    /**
     * Lo que el CEO guarda al activar o renovar (de `VendorBoard.activation` de la farmacia): renovar antes de que venza
     * suma desde el vencimiento; una suspendida que aún no vence también (la vigencia corre durante la suspensión).
     * PLN-4: renovar dentro de la gracia también sigue desde el vencimiento (los días de gracia no son gratis).
     */
    fun activate(plan: LicensePlan, term: LicenseTerm, now: Instant, current: ShopLicense?): ShopLicense {
        require(plan != LicensePlan.TRIAL) { "La prueba no se vende" }
        val from = current
            ?.takeIf { it.status == LicenseStatus.ACTIVE || it.status == LicenseStatus.REVOKED }
            ?.expiresAt
            ?.takeIf { it.plus(Duration.ofDays(GRACE_DAYS)).isAfter(now) }
            ?: now
        val expires = when (term) {
            LicenseTerm.MONTH -> from.atOffset(ZoneOffset.UTC).plusMonths(1).toInstant()
            LicenseTerm.YEAR -> from.atOffset(ZoneOffset.UTC).plusYears(1).toInstant()
            LicenseTerm.LIFETIME -> null
        }
        return ShopLicense(LicenseStatus.ACTIVE, plan, expires)
    }

    /** Agregar o reactivar un barbero cabe en el plan. Sin licencia (barberías anteriores) vale el límite de la prueba. */
    fun canAddBarber(license: ShopLicense?, activeBarbers: Int): Boolean = activeBarbers < maxBarbers(license)

    /** Tope de barberos activos; sin licencia, el de la prueba. */
    fun maxBarbers(license: ShopLicense?): Int = license?.maxBarbers ?: LicensePlan.TRIAL.maxBarbers

    /** Días que quedan contando el día empezado: 1 minuto antes de vencer todavía es "1 día". */
    private fun daysLeft(now: Instant, expires: Instant): Int {
        val seconds = Duration.between(now, expires).seconds
        return ((seconds + SECONDS_PER_DAY - 1) / SECONDS_PER_DAY).toInt()
    }
}
