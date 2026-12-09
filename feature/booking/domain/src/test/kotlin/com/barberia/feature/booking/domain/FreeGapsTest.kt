package com.barberia.feature.booking.domain

import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.usecase.freeGaps
import com.barberia.feature.catalog.domain.model.Barber
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.model.TimeOff
import com.barberia.feature.catalog.domain.model.TimeRange
import com.barberia.feature.catalog.domain.model.WeeklySchedule
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** AG-5: huecos libres de un barbero en el día, para agendar ahí («+ Agendar»). */
class FreeGapsTest {
    private val monday = LocalDate.of(2026, 12, 7)
    private fun r(a: String, b: String) = TimeRange.of(a, b)
    private val luis =
        Barber("b1", "Luis", schedule = WeeklySchedule(mapOf(DayOfWeek.MONDAY to listOf(r("10:00", "14:00"), r("15:00", "19:00")))))

    private fun appt(id: String, from: String, to: String, status: AppointmentStatus = AppointmentStatus.BOOKED, barberId: String = "b1") =
        Appointment(
            id, "t1", "cli", "Cliente", barberId, "Luis", "s1", "Corte", Money(15_000), monday,
            r(from, to).startMinute, r(from, to).endMinute, status, Instant.EPOCH
        )

    @Test fun `los huecos son su horario menos sus citas`() {
        val gaps =
            freeGaps(luis, monday, listOf(appt("a", "10:00", "10:30"), appt("b", "11:00", "12:00")), fromMinute = null, minMinutes = 30)
        assertEquals(listOf(r("10:30", "11:00"), r("12:00", "14:00"), r("15:00", "19:00")), gaps)
    }

    @Test fun `una cancelada libera su hora, atendidas, pedidas y no-shows ocupan`() {
        val list = listOf(
            appt("a", "10:00", "11:00", AppointmentStatus.CANCELLED),
            appt("b", "11:00", "12:00", AppointmentStatus.COMPLETED),
            appt("c", "12:00", "13:00", AppointmentStatus.PENDING),
            appt("d", "13:00", "14:00", AppointmentStatus.NO_SHOW)
        )
        assertEquals(listOf(r("10:00", "11:00"), r("15:00", "19:00")), freeGaps(luis, monday, list, fromMinute = null, minMinutes = 30))
    }

    @Test fun `las citas de otro barbero no le quitan tiempo`() {
        val gaps = freeGaps(luis, monday, listOf(appt("a", "10:00", "14:00", barberId = "b2")), fromMinute = null, minMinutes = 30)
        assertEquals(listOf(r("10:00", "14:00"), r("15:00", "19:00")), gaps)
    }

    @Test fun `hoy solo desde ahora, redondeado a 5 minutos`() {
        // 12:07 → desde 12:10
        val gaps = freeGaps(luis, monday, emptyList(), fromMinute = 12 * 60 + 7, minMinutes = 30)
        assertEquals(listOf(r("12:10", "14:00"), r("15:00", "19:00")), gaps)
    }

    @Test fun `un hueco mas corto que el servicio mas corto no se ofrece`() {
        val gaps =
            freeGaps(luis, monday, listOf(appt("a", "10:00", "10:40"), appt("b", "11:00", "14:00")), fromMinute = null, minMinutes = 30)
        assertEquals(listOf(r("15:00", "19:00")), gaps)
    }

    @Test fun `el tiempo libre del barbero (vacaciones o un rato) no es hueco`() {
        val conRato = luis.copy(timeOff = listOf(TimeOff(monday, r("16:00", "17:00"))))
        assertEquals(
            listOf(r("10:00", "14:00"), r("15:00", "16:00"), r("17:00", "19:00")),
            freeGaps(conRato, monday, emptyList(), null, 30)
        )
        val deVacaciones = luis.copy(timeOff = listOf(TimeOff(monday)))
        assertEquals(emptyList<TimeRange>(), freeGaps(deVacaciones, monday, emptyList(), null, 30))
    }

    @Test fun `un dia que no trabaja no tiene huecos`() {
        assertEquals(emptyList<TimeRange>(), freeGaps(luis, monday.plusDays(1), emptyList(), null, 30))
    }
}
