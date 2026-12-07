package com.barberia.feature.booking.domain

import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.usecase.agendaSections
import com.barberia.feature.booking.domain.usecase.summarize
import com.barberia.feature.catalog.domain.model.Money
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** AG-1: la agenda del dueño en "Ahora", "Después" y "Hecho", y lo que falta cobrar. */
class AgendaSectionsTest {
    private val day = LocalDate.of(2026, 12, 7)

    private fun appt(id: String, h: Int, status: AppointmentStatus = AppointmentStatus.BOOKED, cents: Long = 15_000) = Appointment(
        id, "t1", "cli", "Cliente $id", "b1", "Luis", "s1", "Corte", Money(cents), day, h * 60, h * 60 + 30, status,
        Instant.parse("2026-12-07T%02d:00:00Z".format(h))
    )

    private fun at(hhmm: String) = Instant.parse("2026-12-07T$hhmm:00Z")

    @Test fun `ahora son las pendientes que ya empezaron, despues las que faltan y hecho lo cerrado`() {
        val list = listOf(
            appt("c", 12),
            appt("a", 9, AppointmentStatus.COMPLETED),
            appt("b", 10),
            appt("e", 8), // ya terminó y nadie la marcó: sigue en "Ahora" para cobrarla o marcar que no vino
            appt("d", 11, AppointmentStatus.CANCELLED),
            appt("f", 9, AppointmentStatus.NO_SHOW)
        )
        val s = agendaSections(list, at("10:10"))
        assertEquals(listOf("e", "b"), s.current.map { it.id })
        assertEquals(listOf("c"), s.upcoming.map { it.id })
        assertEquals(listOf("a", "f", "d"), s.done.map { it.id })
    }

    @Test fun `un dia futuro va todo en despues`() {
        val s = agendaSections(listOf(appt("a", 10)), at("06:00").minusSeconds(86_400))
        assertEquals(emptyList<Appointment>(), s.current)
        assertEquals(listOf("a"), s.upcoming.map { it.id })
    }

    @Test fun `por cobrar es lo pendiente de las citas que siguen activas`() {
        val list = listOf(
            appt("a", 9, AppointmentStatus.COMPLETED, 15_000),
            appt("b", 10, cents = 41_000),
            appt("c", 11, AppointmentStatus.NO_SHOW, 20_000),
            appt("d", 12, AppointmentStatus.CANCELLED, 30_000)
        )
        assertEquals(Money(41_000), summarize(list).toCollect)
    }
}
