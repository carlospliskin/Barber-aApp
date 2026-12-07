package com.barberia.feature.catalog.domain

import com.barberia.feature.catalog.domain.model.Haircuts
import com.barberia.feature.catalog.domain.model.ServiceDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HaircutsTest {
    @Test fun `R-17 trece categorias y cada corte de una categoria existe`() {
        assertEquals(13, Haircuts.categories.size)
        Haircuts.categories.forEach { cat ->
            assertEquals("categoría ${cat.id}", cat.cutIds.size, Haircuts.cutsOf(cat).size)
        }
    }

    @Test fun `R-17 ninguna categoria obliga a scroll largo`() {
        assertTrue(Haircuts.categories.all { it.cutIds.size <= 20 })
    }

    @Test fun `R-17 cada corte cabe como estilo y su nombre es unico`() {
        assertTrue(Haircuts.all.all { it.name.length <= ServiceDraft.MAX_STYLE_LENGTH })
        assertEquals(Haircuts.all.size, Haircuts.all.map { it.name.lowercase() }.toSet().size)
    }

    @Test fun `R-17 el estilo guardado encuentra su corte sin importar mayusculas`() {
        assertEquals("mid_fade", Haircuts.byName(" mid fade ")?.id)
        assertEquals("Mid Fade", Haircuts.byId("mid_fade")?.name)
        assertNull(Haircuts.byName("Tijera"))
    }
}
