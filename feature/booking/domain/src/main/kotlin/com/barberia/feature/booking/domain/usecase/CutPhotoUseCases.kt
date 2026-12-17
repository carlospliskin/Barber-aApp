package com.barberia.feature.booking.domain.usecase

import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.repository.CutPhoto
import com.barberia.feature.booking.domain.repository.CutPhotoStore
import java.time.Clock

/** CUT-2: se puede poner foto a una cita que todavía no termina y sigue en pie (reservada o por aceptar). */
fun Appointment.acceptsCutPhoto(now: java.time.Instant): Boolean =
    (status == AppointmentStatus.BOOKED || status == AppointmentStatus.PENDING) && now.isBefore(endsAt)

/**
 * CUT-2: las fotos de las citas que se ven y, de paso, borra las que ya no sirven: citas de la lista que terminaron
 * o se cancelaron. Una cita que no viene en la lista no se toca (si la lista llegó vacía por un error, no se pierde nada).
 */
class CutPhotosUseCase(private val store: CutPhotoStore, private val clock: Clock) {
    suspend operator fun invoke(uid: String, appointments: List<Appointment>): Map<String, CutPhoto> {
        val now = clock.instant()
        val (live, done) = appointments.partition { it.acceptsCutPhoto(now) }
        val photos = store.photos(uid, appointments.map { it.id })
        done.filter { it.id in photos }.forEach { store.delete(uid, it.id) }
        return photos.filterKeys { id -> live.any { it.id == id } }
    }
}

/** CUT-2: guarda la foto de [appointment]; null si la cita ya no la acepta o no se pudo leer la imagen. */
class AttachCutPhotoUseCase(private val store: CutPhotoStore, private val clock: Clock) {
    suspend operator fun invoke(uid: String, appointment: Appointment, source: String): CutPhoto? {
        if (!appointment.acceptsCutPhoto(clock.instant())) return null
        return store.save(uid, appointment.id, source)
    }
}

class RemoveCutPhotoUseCase(private val store: CutPhotoStore) {
    suspend operator fun invoke(uid: String, appointmentId: String) = store.delete(uid, appointmentId)
}
