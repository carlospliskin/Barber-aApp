package com.barberia.feature.booking.presentation.common

import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.catalog.domain.model.Haircut
import com.barberia.feature.catalog.domain.model.Haircuts

/** R-17-c: el corte del catálogo que eligió el cliente (null si no eligió o lo escribió el dueño a mano). */
fun Appointment.haircut(): Haircut? = style?.let(Haircuts::byName)

/**
 * ICO-1: dibujo para la tarjeta de la cita. El estilo elegido; si no hay, el corte que se llama como el servicio; si
 * no, el primero de la familia que nombra el servicio («Corte clásico» → clásicos); si no, el primero que ofrece.
 * Lo que no es corte ni barba (mascarilla, tinte…) va sin dibujo.
 */
fun Appointment.cutIcon(): Haircut? {
    haircut()?.let { return it }
    Haircuts.byName(serviceName)?.let { return it }
    val offered = Haircuts.categoriesFor(serviceName).ifEmpty { return null }
    val words = plain(serviceName).split(' ').filter { it.length >= STEM }
    val named = offered.firstOrNull { c ->
        plain(c.name).split(' ').filter { it.length >= STEM && it !in GENERIC }.any { w -> words.any { it.take(STEM) == w.take(STEM) } }
    }
    return Haircuts.cutsOf(named ?: offered.first()).firstOrNull()
}

private fun plain(s: String) = java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

private const val STEM = 5
private val GENERIC = setOf("cortes", "corte", "cabello", "barba", "barbas")
