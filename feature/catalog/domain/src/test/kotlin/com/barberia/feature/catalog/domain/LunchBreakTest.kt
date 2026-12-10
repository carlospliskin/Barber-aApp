package com.barberia.feature.catalog.domain

import com.barberia.feature.catalog.domain.model.LunchBreak
import com.barberia.feature.catalog.domain.model.TimeRange
import com.barberia.feature.catalog.domain.model.WeeklySchedule
import java.time.DayOfWeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** COM-1: la hora de comida parte el turno en dos; en ese hueco no se ofrecen citas. */
class LunchBreakTest {
    private fun r(a: String, b: String) = TimeRange.of(a, b)

    @Test fun `parte el turno en dos`() {
        assertEquals(listOf(r("10:00", "14:00"), r("15:00", "20:00")), LunchBreak.apply(r("10:00", "20:00"), r("14:00", "15:00")))
    }

    @Test fun `si la comida cae fuera del turno no cambia nada`() {
        assertEquals(listOf(r("16:00", "20:00")), LunchBreak.apply(r("16:00", "20:00"), r("14:00", "15:00")))
    }

    @Test fun `si la comida toca la orilla solo recorta`() {
        assertEquals(listOf(r("15:00", "20:00")), LunchBreak.apply(r("14:30", "20:00"), r("14:00", "15:00")))
        assertEquals(listOf(r("10:00", "14:00")), LunchBreak.apply(r("10:00", "14:30"), r("14:00", "15:00")))
    }

    @Test fun `reconoce la misma comida en todos los dias que trabaja`() {
        val partido = listOf(r("10:00", "14:00"), r("15:00", "20:00"))
        val s = WeeklySchedule(mapOf(DayOfWeek.MONDAY to partido, DayOfWeek.TUESDAY to partido))
        assertEquals(r("14:00", "15:00"), LunchBreak.detect(s))
    }

    @Test fun `sin comida o con huecos distintos no se reconoce`() {
        assertNull(LunchBreak.detect(WeeklySchedule(mapOf(DayOfWeek.MONDAY to listOf(r("10:00", "20:00"))))))
        val otro = WeeklySchedule(
            mapOf(
                DayOfWeek.MONDAY to listOf(r("10:00", "14:00"), r("15:00", "20:00")),
                DayOfWeek.TUESDAY to listOf(r("10:00", "13:00"), r("14:00", "20:00"))
            )
        )
        assertNull(LunchBreak.detect(otro))
        assertNull(LunchBreak.detect(WeeklySchedule.EMPTY))
    }
}
