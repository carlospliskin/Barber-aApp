package com.barberia.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

/** HORA-12: las horas se muestran a 12 horas con a.m. / p.m. (como se dice en México). */
class ClockLabelTest {
    @Test fun `mañana, mediodía, tarde y medianoche`() {
        assertEquals("12:00 a.m.", clock12(0))
        assertEquals("9:30 a.m.", clock12(9 * 60 + 30))
        assertEquals("11:55 a.m.", clock12(11 * 60 + 55))
        assertEquals("12:00 p.m.", clock12(12 * 60))
        assertEquals("5:05 p.m.", clock12(17 * 60 + 5))
        assertEquals("11:59 p.m.", clock12(23 * 60 + 59))
        // 1440 = cierra a medianoche.
        assertEquals("12:00 a.m.", clock12(24 * 60))
    }

    @Test fun `hora en punto corta para ejes`() {
        assertEquals("9 a.m.", hour12(9))
        assertEquals("12 p.m.", hour12(12))
        assertEquals("8 p.m.", hour12(20))
    }

    @Test fun `de hora y minuto a 24 h y de regreso`() {
        assertEquals("09:30", hhmm24(9 * 60 + 30))
        assertEquals("17:05", hhmm24(17 * 60 + 5))
    }
}
