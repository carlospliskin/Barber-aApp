package com.barberia.feature.license.domain

import org.junit.Assert.assertEquals
import org.junit.Test

/** PLN-1: lista de precios (pesos, IVA incluido). Solo la ve el CEO al activar; nunca el dueño en la app. */
class PlanPricesTest {
    private fun price(plan: LicensePlan, term: LicenseTerm, founder: Boolean = false) = PlanPrices.suggested(plan, term, founder)

    @Test fun `Basico 249 al mes, 1990 al ano y 4990 de por vida`() {
        assertEquals(249, price(LicensePlan.BASIC, LicenseTerm.MONTH))
        assertEquals(1990, price(LicensePlan.BASIC, LicenseTerm.YEAR))
        assertEquals(4990, price(LicensePlan.BASIC, LicenseTerm.LIFETIME))
    }

    @Test fun `Pro 429, 3490 y 8490`() {
        assertEquals(429, price(LicensePlan.PRO, LicenseTerm.MONTH))
        assertEquals(3490, price(LicensePlan.PRO, LicenseTerm.YEAR))
        assertEquals(8490, price(LicensePlan.PRO, LicenseTerm.LIFETIME))
    }

    @Test fun `Equipo 599, 4990 y 11990`() {
        assertEquals(599, price(LicensePlan.TEAM, LicenseTerm.MONTH))
        assertEquals(4990, price(LicensePlan.TEAM, LicenseTerm.YEAR))
        assertEquals(11990, price(LicensePlan.TEAM, LicenseTerm.LIFETIME))
    }

    @Test fun `Fundador paga la mitad del primer ano y nada cambia en mensual ni de por vida`() {
        assertEquals(995, price(LicensePlan.BASIC, LicenseTerm.YEAR, founder = true))
        assertEquals(1745, price(LicensePlan.PRO, LicenseTerm.YEAR, founder = true))
        assertEquals(2495, price(LicensePlan.TEAM, LicenseTerm.YEAR, founder = true))
        assertEquals(249, price(LicensePlan.BASIC, LicenseTerm.MONTH, founder = true))
        assertEquals(4990, price(LicensePlan.BASIC, LicenseTerm.LIFETIME, founder = true))
    }

    @Test fun `la prueba no tiene precio`() {
        assertEquals(null, price(LicensePlan.TRIAL, LicenseTerm.YEAR))
    }
}
