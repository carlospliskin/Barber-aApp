package com.barberia.feature.booking.domain

import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.testing.FakeCutPhotoStore
import com.barberia.feature.booking.domain.usecase.AttachCutPhotoUseCase
import com.barberia.feature.booking.domain.usecase.CutPhotosUseCase
import com.barberia.feature.booking.domain.usecase.RemoveCutPhotoUseCase
import com.barberia.feature.catalog.domain.model.Money
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** CUT-2: la foto del corte que quiere, guardada solo en el teléfono y solo mientras la cita sigue en pie. */
class CutPhotoTest {
    private val now = Instant.parse("2026-12-17T16:00:00Z")
    private val clock = Clock.fixed(now, ZoneId.of("UTC"))
    private val store = FakeCutPhotoStore()
    private val photos = CutPhotosUseCase(store, clock)
    private val attach = AttachCutPhotoUseCase(store, clock)
    private val remove = RemoveCutPhotoUseCase(store)

    private fun appt(id: String, inHours: Long, status: AppointmentStatus = AppointmentStatus.BOOKED): Appointment {
        val start = now.plus(Duration.ofHours(inHours))
        return Appointment(
            id, "t1", "cli", "Ana", "b1", "Luis", "s1", "Corte", Money(100),
            start.atZone(ZoneId.of("UTC")).toLocalDate(), 600, 630, status, start
        )
    }

    @Test fun `guarda la foto de una cita que viene`() = runTest {
        val a = appt("a1", inHours = 24)
        val photo = attach("cli", a, "content://foto")
        assertNotNull(photo)
        assertEquals(mapOf("a1" to photo), photos("cli", listOf(a)))
    }

    @Test fun `tambien a una solicitud por aceptar y a la que ya empezo`() = runTest {
        assertNotNull(attach("cli", appt("p", inHours = 5, status = AppointmentStatus.PENDING), "content://x"))
        // empezó hace 10 min y dura 30: todavía está en la silla
        val started = appt("s", inHours = 0).let { it.copy(startsAt = now.minusSeconds(600)) }
        assertNotNull(attach("cli", started, "content://x"))
    }

    @Test fun `no a una cita cancelada, atendida o que ya termino`() = runTest {
        assertNull(attach("cli", appt("c", 24, AppointmentStatus.CANCELLED), "content://x"))
        assertNull(attach("cli", appt("d", -24, AppointmentStatus.COMPLETED), "content://x"))
        assertNull(attach("cli", appt("v", -24), "content://x"))
        assertTrue(store.saved.isEmpty())
    }

    @Test fun `si la imagen no se pudo leer devuelve null`() = runTest {
        store.unreadable += "content://rota"
        assertNull(attach("cli", appt("a1", 24), "content://rota"))
    }

    @Test fun `al cargar borra las de citas que terminaron o se cancelaron`() = runTest {
        val viene = appt("viene", 24)
        val cancelada = appt("cancelada", 24)
        val atendida = appt("atendida", 2)
        listOf(viene, cancelada, atendida).forEach { attach("cli", it, "content://x") }

        val list = listOf(viene, cancelada.copy(status = AppointmentStatus.CANCELLED), atendida.copy(status = AppointmentStatus.COMPLETED))
        assertEquals(setOf("viene"), photos("cli", list).keys)
        assertEquals(setOf("cli/viene"), store.saved.keys)
    }

    @Test fun `una cita que no viene en la lista no se toca (lista vacia por un error)`() = runTest {
        attach("cli", appt("a1", 24), "content://x")
        assertTrue(photos("cli", emptyList()).isEmpty())
        assertEquals(setOf("cli/a1"), store.saved.keys)
    }

    @Test fun `las fotos son de cada cuenta`() = runTest {
        val a = appt("a1", 24)
        attach("cli", a, "content://x")
        assertTrue(photos("otro", listOf(a)).isEmpty())
    }

    @Test fun `quitar la foto`() = runTest {
        val a = appt("a1", 24)
        attach("cli", a, "content://x")
        remove("cli", "a1")
        assertTrue(photos("cli", listOf(a)).isEmpty())
    }
}
