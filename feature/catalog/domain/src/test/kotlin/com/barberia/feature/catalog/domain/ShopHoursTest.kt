package com.barberia.feature.catalog.domain

import com.barberia.feature.catalog.domain.model.Barber
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.OpenStatus
import com.barberia.feature.catalog.domain.model.TimeOff
import com.barberia.feature.catalog.domain.model.TimeRange
import com.barberia.feature.catalog.domain.model.WeeklySchedule
import com.barberia.feature.catalog.domain.model.openStatus
import com.barberia.feature.catalog.domain.model.shopHours
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.TUESDAY
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class ShopHoursTest {
    private val monday = LocalDate.of(2026, 12, 7)
    private fun r(a: String, b: String) = TimeRange.of(a, b)
    private fun catalog(vararg barbers: Barber) = Catalog(emptyList(), barbers.toList(), version = 1)

    private val luis = Barber(
        "l",
        "Luis",
        schedule = WeeklySchedule(mapOf(MONDAY to listOf(r("10:00", "14:00")), TUESDAY to listOf(r("10:00", "18:00"))))
    )
    private val pepe = Barber(
        "p",
        "Pepe",
        schedule = WeeklySchedule(mapOf(MONDAY to listOf(r("13:00", "20:00")), SATURDAY to listOf(r("09:00", "15:00"))))
    )

    @Test fun `HR-1 el horario de la barberia une los de sus barberos activos`() {
        val hours = catalog(
            luis,
            pepe,
            pepe.copy(id = "x", active = false, schedule = WeeklySchedule(mapOf(SUNDAY to listOf(r("08:00", "09:00")))))
        )
            .shopHours()
        assertEquals(listOf(r("10:00", "20:00")), hours.days[MONDAY])
        assertEquals(listOf(r("09:00", "15:00")), hours.days[SATURDAY])
        assertEquals(null, hours.days[SUNDAY])
    }

    @Test fun `HR-1 abierto dice a que hora cierra`() {
        assertEquals(OpenStatus.Open(closesAt = 20 * 60), catalog(luis, pepe).openStatus(monday, 15 * 60))
    }

    @Test fun `HR-1 cerrado dice cuando abre, hoy mas tarde o el siguiente dia con horario`() {
        val c = catalog(luis, pepe)
        assertEquals(OpenStatus.Closed(monday, 10 * 60), c.openStatus(monday, 8 * 60))
        assertEquals(OpenStatus.Closed(monday.plusDays(1), 10 * 60), c.openStatus(monday, 21 * 60))
        assertEquals(OpenStatus.Closed(monday.plusDays(5), 9 * 60), c.openStatus(monday.plusDays(1), 19 * 60))
    }

    @Test fun `HR-1 un dia cerrado por dia libre de todos se salta`() {
        val off = TimeOff(monday)
        val c = catalog(luis.copy(timeOff = listOf(off)), pepe.copy(timeOff = listOf(off)))
        assertEquals(OpenStatus.Closed(monday.plusDays(1), 10 * 60), c.openStatus(monday, 11 * 60))
    }

    @Test fun `HR-1 sin horarios no hay estado`() {
        assertEquals(OpenStatus.NoHours, catalog().openStatus(monday, 600))
    }

    @Test fun `Q2-b quien trabaja de 00 00 a 24 00 deja la barberia abierta todo el dia`() {
        val todoElDia = Barber("t", "Toño", schedule = WeeklySchedule(mapOf(MONDAY to listOf(TimeRange(0, 1440)))))
        assertEquals(OpenStatus.Open(closesAt = 1440, allDay = true), catalog(todoElDia).openStatus(monday, 10 * 60))
    }

    @Test fun `Q2-b abrir a las 9 y cerrar a medianoche no es todo el dia`() {
        val noche = Barber("n", "Nico", schedule = WeeklySchedule(mapOf(MONDAY to listOf(r("09:00", "12:00"), TimeRange(13 * 60, 1440)))))
        assertEquals(OpenStatus.Open(closesAt = 1440, allDay = false), catalog(noche).openStatus(monday, 20 * 60))
    }
}
