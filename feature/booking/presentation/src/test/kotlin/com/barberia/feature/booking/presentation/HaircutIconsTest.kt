package com.barberia.feature.booking.presentation

import com.barberia.core.designsystem.component.HaircutIcons
import com.barberia.feature.catalog.domain.model.Haircuts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HaircutIconsTest {
    @Test fun `R-17 cada corte del catalogo tiene icono chico y grande`() {
        val sinIcono = Haircuts.all.filter { HaircutIcons.small(it.id) == null || HaircutIcons.large(it.id) == null }
        assertTrue("sin ícono: ${sinIcono.map { it.id }}", sinIcono.isEmpty())
        assertEquals(Haircuts.all.size, Haircuts.all.map { HaircutIcons.small(it.id) }.toSet().size)
    }
}
