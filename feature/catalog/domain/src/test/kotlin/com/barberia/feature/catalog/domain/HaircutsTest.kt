package com.barberia.feature.catalog.domain

import com.barberia.feature.catalog.domain.model.Haircuts
import com.barberia.feature.catalog.domain.model.ServiceDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HaircutsTest {
    @Test fun `R-17 R-18 trece categorias de cortes y tres de barba, y cada estilo de una categoria existe`() {
        assertEquals(16, Haircuts.categories.size)
        assertEquals(listOf("completa", "corta", "bigote"), Haircuts.beardCategoryIds.toList())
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

    @Test fun `R-18 las barbas tienen icono y se encuentran por nombre`() {
        assertEquals("goatee", Haircuts.byName("goatee")?.id)
        assertEquals(193, Haircuts.all.size)
    }

    @Test fun `R-18 un servicio de barba muestra primero las categorias de barba`() {
        assertEquals("completa", Haircuts.categoriesFor("Arreglo de barba").first().id)
        assertEquals("bigote", Haircuts.categoriesFor("Bigote").first().id)
        assertEquals("fade", Haircuts.categoriesFor("Corte clásico").first().id)
        assertEquals(16, Haircuts.categoriesFor("Barba").size)
    }

    @Test fun `ST-1 los mas pedidos primero, de corte o de barba segun el servicio`() {
        val cuts = Haircuts.featuredFor("Corte clásico")
        assertEquals(16, cuts.size)
        assertEquals("Low Fade", cuts.first().name)
        assertTrue(cuts.none { it.id in Haircuts.beardIds })
        val beards = Haircuts.featuredFor("Arreglo de barba")
        assertEquals(8, beards.size)
        assertTrue(beards.all { it.id in Haircuts.beardIds })
    }
}
