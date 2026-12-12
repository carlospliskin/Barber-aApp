package com.barberia.feature.agenda.presentation.today

import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.catalog.domain.model.Money
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

/** CONF-3: el barbero ve en Hoy quién no ha confirmado y empieza en menos de 1 h (para llamarle o llenar el hueco). */
class UnconfirmedSoonTest {
    private val zone = ZoneId.of("America/Mexico_City")
    private val day = LocalDate.of(2026, 12, 12)
    private val now = day.atStartOfDay(zone).plusHours(12).toInstant() // 12:00

    private fun appt(
        id: String,
        minute: Int,
        confirmed: Boolean = false,
        uid: String? = "cli",
        status: AppointmentStatus = AppointmentStatus.BOOKED
    ) = Appointment(
        id, "t1", uid, "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), day, minute, minute + 30, status,
        day.atStartOfDay(zone).plusMinutes(minute.toLong()).toInstant(),
        confirmedAt = if (confirmed) now else null
    )

    @Test fun `solo las de la proxima hora sin confirmar, la mas cercana primero`() {
        val s = TodayState(
            zone = zone,
            now = now,
            appointments = listOf(
                appt("tarde", 12 * 60 + 50),
                appt("pronto", 12 * 60 + 20),
                appt("lejos", 14 * 60), // falta más de 1 h
                appt("ok", 12 * 60 + 30, confirmed = true),
                appt("sinapp", 12 * 60 + 40, uid = null), // la agendó el personal: no confirma
                appt("cancelada", 12 * 60 + 45, status = AppointmentStatus.CANCELLED),
                appt("empezada", 11 * 60 + 50)
            )
        )
        assertEquals(listOf("pronto", "tarde"), s.unconfirmedSoon.map { it.id })
    }
}
