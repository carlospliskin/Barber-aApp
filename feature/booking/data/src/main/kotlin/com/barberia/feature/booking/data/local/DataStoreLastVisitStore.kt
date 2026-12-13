package com.barberia.feature.booking.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.barberia.feature.booking.domain.model.LastVisit
import com.barberia.feature.booking.domain.repository.LastVisitStore
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.revisitPrefs by preferencesDataStore(name = "revisit_prefs")

/** SUG-1: el último corte por usuario y barbería, en el teléfono (0 lecturas de Firestore). */
internal class DataStoreLastVisitStore(private val context: Context) : LastVisitStore {
    private fun key(uid: String, tenantId: String) = stringPreferencesKey("last_visit_${uid}_$tenantId")

    private fun triedKey(uid: String, tenantId: String) =
        androidx.datastore.preferences.core.booleanPreferencesKey("restore_tried_${uid}_$tenantId")

    override suspend fun restoreTried(uid: String, tenantId: String): Boolean =
        context.revisitPrefs.data.first()[triedKey(uid, tenantId)] == true

    override suspend fun markRestoreTried(uid: String, tenantId: String) {
        context.revisitPrefs.edit { it[triedKey(uid, tenantId)] = true }
    }

    private fun ratedKey(uid: String, tenantId: String) = stringPreferencesKey("rated_visit_${uid}_$tenantId")

    override suspend fun ratedVisit(uid: String, tenantId: String): String? = context.revisitPrefs.data.first()[ratedKey(uid, tenantId)]

    override suspend fun markRated(uid: String, tenantId: String, appointmentId: String) {
        context.revisitPrefs.edit { it[ratedKey(uid, tenantId)] = appointmentId }
    }

    override fun observe(uid: String, tenantId: String): Flow<LastVisit?> =
        context.revisitPrefs.data.map { LastVisitCodec.decode(it[key(uid, tenantId)]) }

    override suspend fun save(uid: String, tenantId: String, visit: LastVisit?) {
        context.revisitPrefs.edit {
            if (visit == null) it.remove(key(uid, tenantId)) else it[key(uid, tenantId)] = LastVisitCodec.encode(visit)
        }
    }
}

internal object LastVisitCodec {
    private const val SEP = "\u001F"

    fun encode(v: LastVisit): String = (
        listOf(v.appointmentId, v.serviceId, v.serviceName, v.style.orEmpty(), v.barberId, v.barberName, v.date.toString()) +
            listOfNotNull(v.secondServiceId) // SRV-2: campo 8, opcional (lo guardado antes tiene 7)
        ).joinToString(SEP)

    fun decode(text: String?): LastVisit? {
        val p = text?.split(SEP)?.takeIf { it.size == 7 || it.size == 8 } ?: return null
        val date = runCatching { LocalDate.parse(p[6]) }.getOrNull() ?: return null
        return LastVisit(p[0], p[1], p[2], p[3].ifEmpty { null }, p[4], p[5], date, p.getOrNull(7)?.ifEmpty { null })
    }
}
