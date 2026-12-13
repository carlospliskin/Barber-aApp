package com.barberia.feature.booking.data

import com.barberia.feature.booking.data.local.LastVisitCodec
import com.barberia.feature.booking.domain.model.LastVisit
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** SUG-1: el último corte se guarda como texto en DataStore y vuelve igual. */
class LastVisitCodecTest {
    @Test fun `ida y vuelta con y sin estilo`() {
        val v = LastVisit("a1", "s1", "Corte clásico", "Mid fade", "b1", "Luis", LocalDate.of(2026, 12, 8))
        assertEquals(v, LastVisitCodec.decode(LastVisitCodec.encode(v)))
        val sin = v.copy(style = null)
        assertEquals(sin, LastVisitCodec.decode(LastVisitCodec.encode(sin)))
    }

    @Test fun `SRV-2 con segundo servicio vuelve igual y lo guardado antes se sigue leyendo`() {
        val dos = LastVisit("a1", "s1", "Corte + Barba", null, "b1", "Luis", LocalDate.of(2026, 12, 8), secondServiceId = "s2")
        assertEquals(dos, LastVisitCodec.decode(LastVisitCodec.encode(dos)))
        val viejo = listOf("a1", "s1", "Corte", "", "b1", "Luis", "2026-12-08").joinToString("\u001F")
        assertEquals(dos.copy(serviceName = "Corte", secondServiceId = null), LastVisitCodec.decode(viejo))
    }

    @Test fun `texto danado no truena`() {
        assertNull(LastVisitCodec.decode("basura"))
        assertNull(LastVisitCodec.decode(null))
    }
}
