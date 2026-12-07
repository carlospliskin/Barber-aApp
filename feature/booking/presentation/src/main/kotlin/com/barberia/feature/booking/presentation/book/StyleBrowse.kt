package com.barberia.feature.booking.presentation.book

import com.barberia.feature.catalog.domain.model.HaircutCategory
import com.barberia.feature.catalog.domain.model.Haircuts

/**
 * R-17: un servicio puede tener hasta 60 estilos. Al reservar se ven solo dos filas de cuatro ([preview]);
 * el resto se abre en "Ver todos", agrupado por categoría ([groups]) para no tener un scroll infinito.
 */
object StyleBrowse {
    const val PREVIEW = 8

    /** Los primeros [PREVIEW]; si el elegido quedó fuera (se eligió en "Ver todos"), va al frente. */
    fun preview(styles: List<String>, selected: String?): List<String> {
        val head = styles.take(PREVIEW)
        return if (selected == null || selected in head || selected !in styles) head else listOf(selected) + styles.take(PREVIEW - 1)
    }

    /** Por categoría en el orden del catálogo (un corte en dos categorías va en la primera); los escritos a mano al final. */
    fun groups(styles: List<String>): List<StyleGroup> {
        val byCategory = styles.groupBy { style ->
            Haircuts.byName(style)?.let { cut -> Haircuts.categories.firstOrNull { cut.id in it.cutIds } }
        }
        return Haircuts.categories.mapNotNull { cat -> byCategory[cat]?.let { StyleGroup(cat, it) } } +
            listOfNotNull(byCategory[null]?.let { StyleGroup(null, it) })
    }
}

/** [category] es null para los estilos que el dueño escribió a mano (sin dibujo). */
data class StyleGroup(val category: HaircutCategory?, val styles: List<String>)
