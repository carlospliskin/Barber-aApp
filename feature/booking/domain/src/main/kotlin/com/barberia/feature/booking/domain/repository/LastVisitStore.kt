package com.barberia.feature.booking.domain.repository

import com.barberia.feature.booking.domain.model.LastVisit
import kotlinx.coroutines.flow.Flow

/** SUG-1: el último corte del cliente por barbería, guardado en el teléfono. */
interface LastVisitStore {
    fun observe(uid: String, tenantId: String): Flow<LastVisit?>
    suspend fun save(uid: String, tenantId: String, visit: LastVisit?)
}
