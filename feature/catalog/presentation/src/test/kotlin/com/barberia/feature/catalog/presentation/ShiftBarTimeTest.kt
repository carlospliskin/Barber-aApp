package com.barberia.feature.catalog.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** DS-2: la barra del turno lee y escribe las horas del formulario («HH:mm»). */
class ShiftBarTimeTest {
    @Test fun `lee horas validas y descarta lo demas`() {
        assertEquals(600, "10:00".toMinutesOrNull())
        assertEquals(1335, "22:15".toMinutesOrNull())
        assertNull("".toMinutesOrNull())
        assertNull("25:00".toMinutesOrNull())
        assertNull("10".toMinutesOrNull())
        assertNull("24:30".toMinutesOrNull())
        assertEquals(1440, "24:00".toMinutesOrNull())
    }

    @Test fun `escribe con dos digitos`() {
        assertEquals("09:05", 545.hhmm())
        assertEquals("18:00", 1080.hhmm())
    }

    @Test fun `el inicio de la barra solo baja, para no cambiar de escala mientras se arrastra`() {
        assertEquals(360, shiftBarStart(current = 360, from = 600))
        assertEquals(0, shiftBarStart(current = 360, from = 0))
        // ya bajó a 0: arrastrar la entrada a la 1:00 no la vuelve a subir
        assertEquals(0, shiftBarStart(current = 0, from = 60))
        assertEquals(240, shiftBarStart(current = 360, from = 275))
    }
}
