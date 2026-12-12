package com.barberia.feature.booking.domain.testing

import com.barberia.feature.booking.domain.model.LastVisit
import com.barberia.feature.booking.domain.repository.LastVisitStore
import com.barberia.feature.booking.domain.repository.RevisitReminderScheduler
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeLastVisitStore : LastVisitStore {
    val data = MutableStateFlow<Map<String, LastVisit>>(emptyMap())
    override fun observe(uid: String, tenantId: String): Flow<LastVisit?> = data.map { it["$uid/$tenantId"] }
    override suspend fun save(uid: String, tenantId: String, visit: LastVisit?) {
        data.value = if (visit == null) data.value - "$uid/$tenantId" else data.value + ("$uid/$tenantId" to visit)
    }
    fun get(uid: String, tenantId: String) = data.value["$uid/$tenantId"]
    val tried = mutableSetOf<String>()
    override suspend fun restoreTried(uid: String, tenantId: String) = "$uid/$tenantId" in tried
    override suspend fun markRestoreTried(uid: String, tenantId: String) {
        tried += "$uid/$tenantId"
    }
    val rated = mutableMapOf<String, String>()
    override suspend fun ratedVisit(uid: String, tenantId: String) = rated["$uid/$tenantId"]
    override suspend fun markRated(uid: String, tenantId: String, appointmentId: String) {
        rated["$uid/$tenantId"] = appointmentId
    }
}

class FakeRevisitScheduler : RevisitReminderScheduler {
    var scheduled: Pair<Instant, LastVisit>? = null
    var cancelled = 0
    override fun schedule(tenantId: String, at: Instant, visit: LastVisit) {
        scheduled = at to visit
    }
    override fun cancel(tenantId: String) {
        cancelled++
        scheduled = null
    }
}
