package com.barberia.feature.booking.data.mapper

import com.barberia.feature.booking.domain.model.ClientRecord
import com.barberia.feature.booking.domain.model.searchKey
import java.time.Instant

/** Ficha del cliente ↔ mapa. Los campos coinciden con `validShape()` de firestore.rules. */
internal object ClientMapper {
    fun toMap(c: ClientRecord, lastAppointmentId: String): Map<String, Any?> = mapOf(
        "name" to c.name,
        "nameKey" to c.name.searchKey(), // F7-5
        "completed" to c.completed.toLong(),
        "noShows" to c.noShows.toLong(),
        "rewardsUsed" to c.rewardsUsed.toLong(),
        "penaltyUntil" to c.penaltyUntil,
        "lastAppointmentId" to lastAppointmentId
    ) + (if (c.bonus > 0) mapOf("bonus" to c.bonus.toLong()) else emptyMap()) + // REF-1: se conservan (las reglas lo exigen)
        (if (c.referred > 0) mapOf("referred" to c.referred.toLong()) else emptyMap()) // REF-1-c

    fun fromMap(uid: String, m: Map<String, Any?>?): ClientRecord? {
        m ?: return null
        return ClientRecord(
            uid = uid,
            name = m["name"] as? String ?: "",
            completed = (m["completed"] as? Number)?.toInt() ?: 0,
            noShows = (m["noShows"] as? Number)?.toInt() ?: 0,
            rewardsUsed = (m["rewardsUsed"] as? Number)?.toInt() ?: 0,
            penaltyUntil = m["penaltyUntil"] as? Instant,
            lastAppointmentId = m["lastAppointmentId"] as? String,
            bonus = (m["bonus"] as? Number)?.toInt() ?: 0,
            referred = (m["referred"] as? Number)?.toInt() ?: 0
        )
    }
}
