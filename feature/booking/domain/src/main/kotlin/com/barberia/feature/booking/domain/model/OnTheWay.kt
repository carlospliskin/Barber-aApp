package com.barberia.feature.booking.domain.model

import java.time.Duration
import java.time.Instant
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * NS-4: el cliente avisó «voy en camino». Solo se guardan los minutos estimados y la distancia en línea recta
 * con un decimal: nunca dónde está (las reglas de Firestore no aceptan otros campos). [at] la pone el servidor.
 */
data class OnTheWay(val at: Instant, val etaMinutes: Int, val distanceKm: Double? = null) {
    /** Minutos que le faltan según lo que avisó (0 = ya debería estar llegando). */
    fun minutesLeft(now: Instant): Int = (etaMinutes - Duration.between(at, now).toMinutes().toInt()).coerceAtLeast(0)

    companion object {
        /** Se puede avisar desde [BEFORE] antes del inicio hasta [AFTER] después (va tarde). */
        val BEFORE: Duration = Duration.ofMinutes(90)
        val AFTER: Duration = Duration.ofMinutes(15)

        /** ETA-1: lo que puede elegir sin ubicación («¿En cuánto llegas?»). */
        val MANUAL_OPTIONS: List<Int> = listOf(5, 10, 15, 20)

        /** Tope de minutos (también en las reglas). */
        const val MAX_MINUTES = 600

        private const val EARTH_KM = 6371.0

        /** Ciudad: ~20 km/h de puerta a puerta (tráfico, semáforos) = 3 min por km. */
        private const val MINUTES_PER_KM = 3.0

        /** Distancia en línea recta (haversine). */
        fun distanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
            val dLat = Math.toRadians(lat2 - lat1)
            val dLng = Math.toRadians(lng2 - lng1)
            val h = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2) * sin(dLng / 2)
            return 2 * EARTH_KM * asin(sqrt(h))
        }

        fun etaMinutes(km: Double): Int = (km * MINUTES_PER_KM).roundToInt().coerceIn(1, MAX_MINUTES)

        /** Un decimal (~100 m): suficiente para el dueño, no delata la ubicación exacta. */
        fun roundKm(km: Double): Double = (km * 10).roundToInt() / 10.0
    }
}
