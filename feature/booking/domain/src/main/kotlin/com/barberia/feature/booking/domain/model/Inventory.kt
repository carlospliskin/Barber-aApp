package com.barberia.feature.booking.domain.model

import com.barberia.feature.catalog.domain.model.Extra

/**
 * INV-1: piezas de cada producto (cera, gel…). Un documento por barbería. Solo se muestran los productos que el
 * dueño controla ([tracked]); las ventas descuentan siempre, así que el conteo puede quedar negativo si se vendió
 * más de lo que se tenía anotado (se muestra 0 y el dueño lo corrige).
 */
data class Inventory(val stock: Map<String, Int> = emptyMap(), val tracked: Set<String> = emptySet()) {
    /** Piezas del producto; null si el dueño no lo controla. */
    fun count(productId: String): Int? = if (productId in tracked) stock[productId] ?: 0 else null

    /** Productos activos que se controlan y tienen [LOW] piezas o menos, primero los que menos tienen. */
    fun low(products: List<Extra>): List<Pair<Extra, Int>> = products
        .filter { it.active && it.isProduct }
        .mapNotNull { p -> count(p.id)?.takeIf { it <= LOW }?.let { p to it } }
        .sortedBy { it.second }

    companion object {
        const val LOW = 3
        const val MAX = 9_999
        const val MAX_RECEIVED = 999
        val EMPTY = Inventory()
    }
}

/** INV-1: piezas que se lleva el cliente de cada producto de su cita (se buscan por nombre en el catálogo). */
fun productsTaken(extras: List<BookedExtra>, products: List<Extra>): Map<String, Int> {
    fun key(s: String) = s.trim().lowercase()
    val byName = products.filter { it.isProduct }.associateBy { key(it.name) }
    return extras.mapNotNull { byName[key(it.name)]?.id }.groupingBy { it }.eachCount()
}
