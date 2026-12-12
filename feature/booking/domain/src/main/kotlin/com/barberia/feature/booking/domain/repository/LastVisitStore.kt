package com.barberia.feature.booking.domain.repository

import com.barberia.feature.booking.domain.model.LastVisit
import kotlinx.coroutines.flow.Flow

/** SUG-1: el último corte del cliente por barbería, guardado en el teléfono. */
interface LastVisitStore {
    fun observe(uid: String, tenantId: String): Flow<LastVisit?>
    suspend fun save(uid: String, tenantId: String, visit: LastVisit?)

    /** SUG-1-c: si ya se buscó el último corte en su ficha (en este teléfono), para leerla una sola vez. */
    suspend fun restoreTried(uid: String, tenantId: String): Boolean
    suspend fun markRestoreTried(uid: String, tenantId: String)

    /** RATE-1: la última cita que ya se calificó (o se dijo «Ahora no»), para no volver a preguntar. */
    suspend fun ratedVisit(uid: String, tenantId: String): String?
    suspend fun markRated(uid: String, tenantId: String, appointmentId: String)
}
