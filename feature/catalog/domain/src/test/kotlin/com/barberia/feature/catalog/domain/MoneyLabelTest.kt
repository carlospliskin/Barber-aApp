package com.barberia.feature.catalog.domain

import com.barberia.feature.catalog.domain.model.Money
import org.junit.Assert.assertEquals
import org.junit.Test

/** MON-1: los montos de 4 cifras o más llevan coma de miles, como se escriben en México. */
class MoneyLabelTest {
    @Test fun `menos de mil, igual que antes`() {
        assertEquals("$0", Money(0).label)
        assertEquals("$250", Money.pesos(250).label)
        assertEquals("$153.74", Money(15_374).label)
        assertEquals("$999.05", Money(99_905).label)
    }

    @Test fun `miles y millones con coma`() {
        assertEquals("$1,000", Money.pesos(1_000).label)
        assertEquals("$56,900", Money.pesos(56_900).label)
        assertEquals("$1,234,567.80", Money(123_456_780).label)
    }

    @Test fun `negativos con el signo antes del peso`() {
        assertEquals("-$1,200.50", Money(-120_050).label)
    }
}
