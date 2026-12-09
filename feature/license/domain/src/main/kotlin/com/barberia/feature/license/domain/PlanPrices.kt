package com.barberia.feature.license.domain

/**
 * PLN-1 (9-dic-2026): lista de precios en pesos, IVA incluido. El mensual cuesta más que el anual entre 12 para que el
 * anual sea la mejor compra; de por vida ≈ 2.5 años. Fundador (primeras 20 barberías): 50 % el primer año.
 *
 * Solo la usa el panel del CEO para proponer el monto al activar. **Nunca se muestra al dueño en la app**: llevarlo a
 * pagar por fuera obligaría a usar el cobro de Google Play (PLN-2). Los precios públicos están en `web/planes.html`.
 */
object PlanPrices {
    private val LIST: Map<LicensePlan, Map<LicenseTerm, Int>> = mapOf(
        LicensePlan.BASIC to mapOf(LicenseTerm.MONTH to 249, LicenseTerm.YEAR to 1_990, LicenseTerm.LIFETIME to 4_990),
        LicensePlan.PRO to mapOf(LicenseTerm.MONTH to 429, LicenseTerm.YEAR to 3_490, LicenseTerm.LIFETIME to 8_490),
        LicensePlan.TEAM to mapOf(LicenseTerm.MONTH to 599, LicenseTerm.YEAR to 4_990, LicenseTerm.LIFETIME to 11_990)
    )

    /** Lo que se vende, en el orden del panel. */
    val PLANS: List<LicensePlan> = LIST.keys.toList()

    /** null = no se vende (la prueba). [founder] solo descuenta el anual. */
    fun suggested(plan: LicensePlan, term: LicenseTerm, founder: Boolean = false): Int? {
        val price = LIST[plan]?.get(term) ?: return null
        return if (founder && term == LicenseTerm.YEAR) price / 2 else price
    }
}
