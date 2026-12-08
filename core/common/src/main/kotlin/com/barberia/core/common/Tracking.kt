package com.barberia.core.common

/**
 * AN-1: eventos de uso de la app. Kotlin puro: los ViewModel avisan aquí y `app` conecta el destino
 * (Firebase Analytics en release, logcat en debug). En tests se cambia [sink] por una lista.
 * Nunca lleva datos personales: ni nombres, ni teléfonos, ni correos; solo montos y tipos.
 */
object Tracking {
    @Volatile var sink: (TrackEvent) -> Unit = {}

    /** Un error al registrar nunca debe tumbar la acción del usuario. */
    fun log(event: TrackEvent) {
        runCatching { sink(event) }
    }
}

data class TrackEvent(val name: String, val params: Map<String, Any> = emptyMap()) {
    companion object {
        const val CURRENCY = "MXN"

        /** El cliente reservó desde la app. */
        fun bookingCreated(pesos: Double, withStyle: Boolean, extras: Int) = TrackEvent(
            "booking_created",
            mapOf("value" to pesos, "currency" to CURRENCY, "with_style" to withStyle.toString(), "extras" to extras.toLong())
        )

        /** El personal agendó a un cliente sin app (teléfono o en el local). */
        fun walkInCreated(byOwner: Boolean) = TrackEvent("walkin_created", mapOf("by" to if (byOwner) "owner" else "barber"))

        /** Cita cobrada: es la venta. */
        fun appointmentCompleted(pesos: Double) = TrackEvent("appointment_completed", mapOf("value" to pesos, "currency" to CURRENCY))

        fun appointmentNoShow() = TrackEvent("appointment_no_show")
    }
}
