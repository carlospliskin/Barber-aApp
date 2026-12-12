package com.barberia.feature.booking.presentation

import com.barberia.feature.booking.presentation.common.DayParts
import com.barberia.feature.booking.presentation.common.RelativeDay
import com.barberia.feature.booking.presentation.common.Until
import com.barberia.feature.booking.presentation.common.dayParts
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** R-8: el día se muestra como en un calendario; hoy y mañana se marcan para decirlos con palabras. */
class DayPartsTest {
    private val today = LocalDate.of(2026, 12, 7)

    @Test fun `un dia cualquiera da dia de la semana, numero y mes cortos`() {
        assertEquals(DayParts("Mié", "9", "dic", null), LocalDate.of(2026, 12, 9).dayParts(today))
    }

    @Test fun `hoy y manana se marcan`() {
        assertEquals(RelativeDay.TODAY, today.dayParts(today).relative)
        assertEquals(RelativeDay.TOMORROW, today.plusDays(1).dayParts(today).relative)
        assertEquals("8", today.plusDays(1).dayParts(today).day)
    }

    @Test fun `R-4 cuanto falta se dice en minutos, horas o dias`() {
        assertEquals(Until.Now, Until.of(0))
        assertEquals(Until.Minutes(45), Until.of(45))
        // CNT-1: ya no se redondea hacia arriba (9:11 → 10:30 decía «En 2 h»); con menos de 3 h van horas y minutos
        assertEquals(Until.HoursMinutes(1, 19), Until.of(79))
        assertEquals(Until.HoursMinutes(1, 0), Until.of(60))
        assertEquals(Until.HoursMinutes(2, 59), Until.of(179))
        assertEquals(Until.Hours(9), Until.of(544)) // 11:11 → 20:15 decía «En 10 h»
        assertEquals(Until.Hours(10), Until.of(591)) // 9 h 51 min: la hora más cercana
        assertEquals(Until.Days(2), Until.of(2 * 24 * 60 + 30))
    }
}
