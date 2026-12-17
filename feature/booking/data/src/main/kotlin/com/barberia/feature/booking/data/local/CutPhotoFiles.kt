package com.barberia.feature.booking.data.local

import com.barberia.feature.booking.domain.repository.CutPhoto
import java.io.File

/**
 * CUT-2: dónde viven las fotos del corte: `<root>/cut_photos/<uid>/<cita>.jpg`, dentro de la app (nadie más las lee y
 * se van al desinstalar). Solo archivos: lo que es de Android (leer la imagen) está en [AndroidCutPhotoStore].
 */
internal class CutPhotoFiles(root: File) {
    private val base = File(root, "cut_photos")

    /** Ids de Firebase: letras, números, «-» y «_». Cualquier otra cosa (como «../») no es un nombre de archivo válido. */
    private fun safe(id: String): String? = id.takeIf { SAFE.matches(it) }

    private fun dir(uid: String): File? = safe(uid)?.let { File(base, it) }

    fun file(uid: String, appointmentId: String): File? {
        val d = dir(uid) ?: return null
        return safe(appointmentId)?.let { File(d, "$it.jpg") }
    }

    fun photos(uid: String, appointmentIds: Collection<String>): Map<String, CutPhoto> = appointmentIds.mapNotNull { id ->
        file(uid, id)?.takeIf { it.isFile }?.let { id to CutPhoto(it.absolutePath, it.lastModified()) }
    }.toMap()

    /** Escribe a un temporal y luego lo renombra: si se corta a la mitad, no queda una foto rota. */
    fun write(uid: String, appointmentId: String, jpeg: ByteArray): CutPhoto? {
        val target = file(uid, appointmentId) ?: return null
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeBytes(jpeg)
        if (!tmp.renameTo(target)) {
            tmp.delete()
            return null
        }
        return CutPhoto(target.absolutePath, target.lastModified())
    }

    fun delete(uid: String, appointmentId: String) {
        file(uid, appointmentId)?.delete()
    }

    fun clear(uid: String) {
        dir(uid)?.deleteRecursively()
    }

    private companion object {
        val SAFE = Regex("^[A-Za-z0-9_-]{1,128}$")
    }
}
