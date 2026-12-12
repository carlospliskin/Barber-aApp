package com.barberia.feature.booking.presentation.client

import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.catalog.domain.model.Money
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** MC-1: «Mis citas»: arriba las que vienen (con cuándo se confirma), abajo las que ya pasaron y esperan marca. */
class MyAppointmentsStateTest {
    private val zone = ZoneId.of("America/Mexico_City")
    private val today = LocalDate.of(2026, 12, 9)

    private fun appt(
        id: String,
        day: LocalDate,
        minute: Int,
        status: AppointmentStatus = AppointmentStatus.BOOKED,
        confirmed: Boolean = false
    ) = Appointment(
        id, "t1", "cli", "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), day, minute, minute + 30, status,
        day.atStartOfDay(zone).plusMinutes(minute.toLong()).toInstant(),
        confirmedAt = if (confirmed) Instant.EPOCH else null
    )

    private fun state(now: String, vararg a: Appointment) = ClientHomeState(
        uid = "cli",
        shop = Barbershop(id = "t1", name = "Gold", zone = zone, shareCode = "ABC234"),
        loading = false,
        appointments = a.toList(),
        now = today.atTime(java.time.LocalTime.parse(now)).atZone(zone).toInstant()
    )

    @Test fun `las que vienen van primero por hora y las que ya terminaron aparte`() {
        val vieja = appt("vieja", today, 9 * 60)
        val manana = appt("manana", today.plusDays(1), 10 * 60)
        val hoy = appt("hoy", today, 20 * 60)
        val s = state("12:00", manana, vieja, hoy)
        assertEquals(listOf("hoy", "manana"), s.upcoming.map { it.id })
        assertEquals(listOf("vieja"), s.past.map { it.id })
    }

    @Test fun `antes de las 3 h dice desde cuando se confirma y ya en la ventana o confirmada, nada`() {
        val pasado = appt("p", today.plusDays(2), 10 * 60)
        val s = state("12:00", pasado)
        assertEquals(pasado.startsAt.minus(Appointment.CONFIRM_WINDOW), s.confirmOpensAt(pasado))
        assertEquals(today.plusDays(1).atStartOfDay(zone).plusHours(7).toInstant(), s.confirmOpensAt(appt("m", today.plusDays(1), 10 * 60)))
        assertNull(s.confirmOpensAt(appt("h", today, 14 * 60))) // CONF-1: a 2 h ya se puede confirmar
        assertNull(s.confirmOpensAt(appt("c", today.plusDays(2), 10 * 60, confirmed = true)))
        assertNull(s.confirmOpensAt(appt("x", today.plusDays(2), 10 * 60, AppointmentStatus.PENDING)))
    }

    @Test fun `minutos para cada cita`() {
        val hoy = appt("hoy", today, 13 * 60)
        assertEquals(60L, state("12:00", hoy).minutesTo(hoy))
        assertEquals(0L, state("13:10", hoy).minutesTo(hoy))
    }
}
