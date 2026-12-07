package com.barberia.feature.booking.domain.repository

import com.barberia.feature.booking.domain.model.LastVisit
import java.time.Instant

/** REM-1: un aviso local por barbería para volver a reservar. */
interface RevisitReminderScheduler {
    fun schedule(tenantId: String, at: Instant, visit: LastVisit)
    fun cancel(tenantId: String)
}
