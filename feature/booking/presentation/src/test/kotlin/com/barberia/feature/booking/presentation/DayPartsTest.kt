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
        assertEquals(Until.Hours(10), Until.of(591))
        assertEquals(Until.Hours(1), Until.of(60))
        assertEquals(Until.Days(2), Until.of(2 * 24 * 60 + 30))
    }
}
