package com.barberia.feature.booking.presentation

import com.barberia.feature.booking.presentation.book.StyleBrowse
import org.junit.Assert.assertEquals
import org.junit.Test

class StyleBrowseTest {
    private val many = listOf(
        "Mid Fade", "Low Fade", "Crew Cut", "Tijera", "Classic Taper", "Buzz Cut", "Mullet", "Wolf Cut", "Afro", "Edgar Cut"
    )

    @Test fun `R-17 con muchos estilos solo se ven dos filas de cuatro`() {
        assertEquals(many.take(8), StyleBrowse.preview(many, selected = null))
        assertEquals(listOf("Mid Fade", "Low Fade"), StyleBrowse.preview(listOf("Mid Fade", "Low Fade"), null))
    }

    @Test fun `R-17 el estilo elegido desde ver todos aparece al frente`() {
        assertEquals(listOf("Edgar Cut") + many.take(7), StyleBrowse.preview(many, selected = "Edgar Cut"))
        assertEquals(many.take(8), StyleBrowse.preview(many, selected = "Crew Cut"))
    }

    @Test fun `R-17 ver todos agrupa por categoria en su orden y deja al final los escritos a mano`() {
        val groups = StyleBrowse.groups(many)
        assertEquals(listOf("fade", "taper", "clasicos", "largos", "rizado", "urbanos", null), groups.map { it.category?.id })
        assertEquals(listOf("Mid Fade", "Low Fade"), groups.first().styles)
        assertEquals(listOf("Tijera"), groups.last().styles)
    }
}
