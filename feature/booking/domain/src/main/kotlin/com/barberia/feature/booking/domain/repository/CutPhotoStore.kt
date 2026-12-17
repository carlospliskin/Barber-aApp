package com.barberia.feature.booking.domain.repository

/** CUT-2: la foto del corte que quiere, una por cita. [path] = archivo en el teléfono; [version] cambia al reemplazarla. */
data class CutPhoto(val path: String, val version: Long)

/**
 * CUT-2: las fotos de referencia viven **solo en el teléfono** (subirlas pide Storage, que no hay en Spark).
 * Van por cuenta ([uid]) para que otra persona en el mismo teléfono no las vea.
 */
interface CutPhotoStore {
    /** Las que hay de [appointmentIds] (las que no tienen foto no salen). */
    suspend fun photos(uid: String, appointmentIds: Collection<String>): Map<String, CutPhoto>

    /** Copia la imagen de [source] (un `content://` de la cámara o la galería), achicada; null si no se pudo. */
    suspend fun save(uid: String, appointmentId: String, source: String): CutPhoto?

    suspend fun delete(uid: String, appointmentId: String)

    /** Todas las de la cuenta (al eliminarla). */
    suspend fun clear(uid: String)
}
