package com.barberia.feature.catalog.domain

import com.barberia.feature.catalog.domain.model.ComboStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** CB-1: en «Corte y barba» el cliente elige primero el corte y luego la barba; se guarda como un solo estilo. */
class ComboStyleTest {
    private val offered = listOf("Mid Fade", "Full Beard", "Low Fade", "Boxed Beard", "Mi estilo")

    @Test fun `separa los cortes de las barbas (lo que no es barba cuenta como corte)`() {
        assertEquals(listOf("Mid Fade", "Low Fade", "Mi estilo") to listOf("Full Beard", "Boxed Beard"), ComboStyle.split(offered))
    }

    @Test fun `junta y separa corte y barba`() {
        assertEquals("Mid Fade + Full Beard", ComboStyle.join("Mid Fade", "Full Beard"))
        assertEquals("Mid Fade", ComboStyle.join("Mid Fade", null))
        assertEquals("Full Beard", ComboStyle.join(null, "Full Beard"))
        assertNull(ComboStyle.join(null, null))
        assertEquals("Mid Fade" to "Full Beard", ComboStyle.parts("Mid Fade + Full Beard", offered))
        assertEquals("Mid Fade" to null, ComboStyle.parts("Mid Fade", offered))
        assertEquals(null to "Full Beard", ComboStyle.parts("Full Beard", offered))
    }

    @Test fun `vale si cada parte esta en lo que ofrece`() {
        assertTrue(ComboStyle.isOffered("Mid Fade + Full Beard", offered))
        assertTrue(ComboStyle.isOffered("Low Fade", offered))
        assertFalse(ComboStyle.isOffered("Mid Fade + Garibaldi", offered))
        assertFalse(ComboStyle.isOffered("Buzz Cut", offered))
    }

    @Test fun `CB-2 el combo se reconoce por el nombre`() {
        assertTrue(ComboStyle.isComboService("Corte y barba"))
        assertFalse(ComboStyle.isComboService("Corte"))
        assertFalse(ComboStyle.isComboService("Barba"))
    }

    @Test fun `CB-2 los cortes que ya ofrece salen de los servicios de solo corte activos`() {
        val services = listOf(
            com.barberia.feature.catalog.domain.model.Service(
                "c",
                "Corte",
                30,
                com.barberia.feature.catalog.domain.model.Money(1),
                styles = listOf("Mid Fade", "Low Fade")
            ),
            com.barberia.feature.catalog.domain.model.Service(
                "n",
                "Corte de niño",
                25,
                com.barberia.feature.catalog.domain.model.Money(1),
                styles = listOf("low fade", "Buzz Cut")
            ),
            com.barberia.feature.catalog.domain.model.Service(
                "b",
                "Barba",
                20,
                com.barberia.feature.catalog.domain.model.Money(1),
                styles = listOf("Full Beard")
            ),
            com.barberia.feature.catalog.domain.model.Service(
                "x",
                "Corte viejo",
                30,
                com.barberia.feature.catalog.domain.model.Money(1),
                active = false,
                styles = listOf("Mullet")
            ),
            com.barberia.feature.catalog.domain.model.Service(
                "cb",
                "Corte y barba",
                50,
                com.barberia.feature.catalog.domain.model.Money(1),
                styles = listOf("Taper")
            )
        )
        assertEquals(listOf("Mid Fade", "Low Fade", "Buzz Cut"), ComboStyle.cutsOffered(services))
    }
}
