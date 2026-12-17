package com.barberia.feature.booking.domain.testing

import com.barberia.feature.booking.domain.repository.CutPhoto
import com.barberia.feature.booking.domain.repository.CutPhotoStore

/** CUT-2: fotos en memoria; [unreadable] = fuentes que «no se pudieron leer». */
class FakeCutPhotoStore : CutPhotoStore {
    val saved = mutableMapOf<String, CutPhoto>()
    val unreadable = mutableSetOf<String>()
    var cleared = mutableListOf<String>()
    private var version = 0L

    override suspend fun photos(uid: String, appointmentIds: Collection<String>) =
        appointmentIds.mapNotNull { id -> saved["$uid/$id"]?.let { id to it } }.toMap()

    override suspend fun save(uid: String, appointmentId: String, source: String): CutPhoto? {
        if (source in unreadable) return null
        return CutPhoto("/fotos/$uid/$appointmentId.jpg", ++version).also { saved["$uid/$appointmentId"] = it }
    }

    override suspend fun delete(uid: String, appointmentId: String) {
        saved -= "$uid/$appointmentId"
    }

    override suspend fun clear(uid: String) {
        saved.keys.removeAll { it.startsWith("$uid/") }
        cleared += uid
    }
}
