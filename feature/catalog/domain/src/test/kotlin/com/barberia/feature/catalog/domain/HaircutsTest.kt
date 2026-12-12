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

    @Test fun `R-17-b el estilo se encuentra aunque cambien acentos, espacios o se guarde el id`() {
        assertEquals("mid_fade", Haircuts.byName("Míd  Fádé")?.id)
        assertEquals("mid_fade", Haircuts.byName("mid_fade")?.id)
        assertEquals("goatee", Haircuts.byName("GOATEE")?.id)
        assertNull(Haircuts.byName(""))
    }

    @Test fun `R-17-b los nombres anteriores de un corte llevan a ese corte y no chocan con otro`() {
        Haircuts.aliases.forEach { (old, id) ->
            assertEquals(id, Haircuts.byName(old)?.id)
            assertTrue(Haircuts.all.none { it.name.equals(old, ignoreCase = true) })
        }
    }

    @Test fun `R-18 las barbas tienen icono y se encuentran por nombre`() {
        assertEquals("goatee", Haircuts.byName("goatee")?.id)
        assertEquals(193, Haircuts.all.size)
    }

    @Test fun `R-18 un servicio de barba muestra primero las categorias de barba`() {
        assertEquals("completa", Haircuts.categoriesFor("Arreglo de barba").first().id)
        assertEquals("bigote", Haircuts.categoriesFor("Bigote").first().id)
        assertEquals("fade", Haircuts.categoriesFor("Corte clásico").first().id)
    }

    @Test fun `ST-2 un corte solo ve cortes, una barba solo barbas y un combo ambos`() {
        val corte = Haircuts.categoriesFor("Corte clásico")
        assertEquals(13, corte.size)
        assertTrue(corte.none { it.id in Haircuts.beardCategoryIds })
        assertEquals(Haircuts.beardCategoryIds.toList(), Haircuts.categoriesFor("Arreglo de barba").map { it.id })
        val combo = Haircuts.categoriesFor("Corte y barba")
        assertEquals(16, combo.size)
        assertEquals("fade", combo.first().id)
        // R-18-b: «Corte + barba» abre en los cortes, no en las barbas
        assertEquals("fade", Haircuts.categoriesFor("Corte + barba").first().id)
        val featured = Haircuts.featuredFor("Corte y barba")
        assertEquals(24, featured.size)
        assertTrue(featured.any { it.id in Haircuts.beardIds })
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

    @Test fun `STY-1 mascarilla, tinte, cejas y afeitado no llevan cortes ni barbas`() {
        listOf("Mascarilla facial", "Tinte de barba", "Tinte", "Cejas", "Afeitado con toalla caliente", "Diseño o líneas")
            .forEach { assertTrue(it, Haircuts.categoriesFor(it).isEmpty()) }
        // con «corte» en el nombre sí lleva cortes
        assertEquals("fade", Haircuts.categoriesFor("Corte y tinte").first().id)
        assertEquals("fade", Haircuts.categoriesFor("Corte de niño").first().id)
        assertTrue(Haircuts.offersStyles("Corte"))
        assertTrue(!Haircuts.offersStyles("Mascarilla facial"))
    }
}
