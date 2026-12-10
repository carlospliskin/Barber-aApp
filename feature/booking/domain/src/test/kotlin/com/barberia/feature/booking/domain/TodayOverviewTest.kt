package com.barberia.feature.booking.domain

import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.usecase.todayOverview
import com.barberia.feature.catalog.domain.model.Money
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Inicio nuevo: el resumen de hoy y la siguiente cita que falta atender. */
class TodayOverviewTest {
    private val day = LocalDate.of(2026, 12, 7)

    /** Citas a la hora [h]:00 UTC que duran 30 min. */
    private fun appt(id: String, h: Int, status: AppointmentStatus = AppointmentStatus.BOOKED) = Appointment(
        id, "t1", "cli", "Cliente $id", "b1", "Luis", "s1", "Corte", Money(15_000), day, h * 60, h * 60 + 30, status,
        Instant.parse("2026-12-07T%02d:00:00Z".format(h))
    )

    private fun at(hhmm: String) = Instant.parse("2026-12-07T$hhmm:00Z")

    @Test fun `la siguiente es la primera pendiente que no ha terminado`() {
        val list =
            listOf(appt("a", 9, AppointmentStatus.COMPLETED), appt("b", 10), appt("c", 12), appt("d", 11, AppointmentStatus.CANCELLED))
        assertEquals("b", todayOverview(list, at("10:10")).next?.id) // en curso: sigue siendo la de ahora
        assertEquals("c", todayOverview(list, at("10:31")).next?.id)
        assertEquals(3, todayOverview(list, at("10:31")).summary.total)
    }

    @Test fun `sin pendientes por delante no hay siguiente`() {
        val list = listOf(appt("a", 9), appt("b", 10, AppointmentStatus.NO_SHOW))
        assertNull(todayOverview(list, at("11:00")).next)
        assertNull(todayOverview(emptyList(), at("11:00")).next)
    }

    @Test fun `NAV-1 por atender hoy cuenta las reservadas y por aprobar que no han terminado`() {
        val list = listOf(
            appt("a", 9, AppointmentStatus.COMPLETED),
            appt("b", 10),
            appt("c", 12, AppointmentStatus.PENDING),
            appt("d", 11, AppointmentStatus.CANCELLED),
            appt("e", 13)
        )
        assertEquals(3, todayOverview(list, at("10:10")).waiting)
        assertEquals(2, todayOverview(list, at("10:31")).waiting)
    }

    @Test fun `PROX-1 por atender en orden, sin las que ya terminaron ni las canceladas`() {
        val list = listOf(
            appt("e", 13),
            appt("a", 9, AppointmentStatus.COMPLETED),
            appt("b", 10),
            appt("c", 12, AppointmentStatus.PENDING),
            appt("d", 11, AppointmentStatus.CANCELLED),
            appt("f", 8)
        )
        assertEquals(listOf("b", "c", "e"), todayOverview(list, at("10:10")).upcoming.map { it.id })
    }

    @Test fun `HOME-2 historial de hoy, lo ultimo atendido primero`() {
        val list = listOf(
            appt("a", 9, AppointmentStatus.COMPLETED),
            appt("b", 11, AppointmentStatus.COMPLETED),
            appt("c", 10, AppointmentStatus.NO_SHOW),
            appt("d", 12)
        )
        assertEquals(listOf("b", "a"), todayOverview(list, at("12:00")).done.map { it.id })
    }
}
