package com.barberia.feature.booking.domain.model

import java.net.URLEncoder
import java.util.Locale

/**
 * LOC-1: dónde está la barbería. La dirección la escribe el dueño; las coordenadas salen de «usar mi ubicación»
 * (opcionales, las dos o ninguna). Las reglas de Firestore repiten los límites (5–160 letras, rangos de lat/lng).
 * Sin llave de mapas: «Cómo llegar» abre Google Maps con un enlace.
 */
data class ShopLocation(val address: String, val lat: Double? = null, val lng: Double? = null) {
    val hasCoordinates: Boolean get() = lat != null && lng != null

    val isValid: Boolean
        get() = address.trim().length in MIN_ADDRESS..MAX_ADDRESS &&
            (lat == null) == (lng == null) &&
            (lat == null || lat in -90.0..90.0) &&
            (lng == null || lng in -180.0..180.0)

    fun normalized(): ShopLocation = copy(address = address.trim())

    fun directionsUrl(): String = "https://www.google.com/maps/dir/?api=1&destination=" + place()

    /** MAP-1: el local en el mapa (el dueño revisa que esté bien puesto). */
    fun mapUrl(): String = "https://www.google.com/maps/search/?api=1&query=" + place()

    private fun place(): String {
        val destination = if (lat != null && lng != null) {
            String.format(
                Locale.ROOT,
                "%s,%s",
                lat.toBigDecimal().stripTrailingZeros().toPlainString(),
                lng.toBigDecimal().stripTrailingZeros().toPlainString()
            )
        } else {
            URLEncoder.encode(address.trim(), Charsets.UTF_8)
        }
        return destination
    }

    companion object {
        const val MIN_ADDRESS = 5
        const val MAX_ADDRESS = 160
    }
}
