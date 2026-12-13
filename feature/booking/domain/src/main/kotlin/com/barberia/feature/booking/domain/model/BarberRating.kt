package com.barberia.feature.booking.domain.model

/** RATE-2: estrellas de un barbero: promedio y cuántas citas calificadas ([count] 0 = sin calificaciones). */
data class BarberRating(val average: Double, val count: Int) {
    /** «4.5»: un decimal. */
    val label: String get() = String.format(java.util.Locale.ROOT, "%.1f", average)

    companion object {
        val NONE = BarberRating(0.0, 0)
    }
}
