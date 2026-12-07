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

    @Test fun `texto danado no truena`() {
        assertNull(LastVisitCodec.decode("basura"))
        assertNull(LastVisitCodec.decode(null))
    }
}
