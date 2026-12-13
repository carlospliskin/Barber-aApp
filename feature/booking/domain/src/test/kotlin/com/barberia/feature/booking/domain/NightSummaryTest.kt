package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.NightSummary
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.testing.FakeReminderScheduler
import com.barberia.feature.booking.domain.usecase.SyncRemindersUseCase
import com.barberia.feature.booking.domain.usecase.TomorrowSummaryUseCase
import com.barberia.feature.catalog.domain.model.Money
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** PROX-2: a las 10 p.m. (hora de la barbería) un resumen de las citas de mañana, al cliente y al dueño. */
class NightSummaryTest {
    private val zone = ZoneId.of("America/Mexico_City")
    private val tomorrow = LocalDate.of(2026, 12, 15)

    // lunes 14 dic, 6 p.m. en CDMX
    private val now = tomorrow.minusDays(1).atTime(18, 0).atZone(zone).toInstant()
    private val clock = Clock.fixed(now, zone)

    private fun appt(id: String, date: LocalDate, minute: Int, status: AppointmentStatus = AppointmentStatus.BOOKED) = Appointment(
        id, "t1", "cli", "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), date, minute, minute + 30,
        status, date.atStartOfDay(zone).plusMinutes(minute.toLong()).toInstant()
    )

    @Test fun `la noche anterior a las 10 p m en la hora de la barberia`() {
        assertEquals(tomorrow.minusDays(1).atTime(22, 0).atZone(zone).toInstant(), NightSummary.nightBefore(appt("a", tomorrow, 600)))
    }

    @Test fun `la siguiente corrida es hoy a las 10 p m o si ya pasaron mañana`() {
        assertEquals(tomorrow.minusDays(1).atTime(22, 0).atZone(zone).toInstant(), NightSummary.nextRun(now, zone))
        val late = tomorrow.minusDays(1).atTime(22, 30).atZone(zone).toInstant()
        assertEquals(tomorrow.atTime(22, 0).atZone(zone).toInstant(), NightSummary.nextRun(late, zone))
    }

    @Test fun `el resumen cuenta las vigentes y da la primera y sin vigentes no hay resumen`() {
        val s = NightSummary.of(
            listOf(appt("b", tomorrow, 720), appt("a", tomorrow, 600), appt("x", tomorrow, 540, AppointmentStatus.CANCELLED))
        )!!
        assertEquals(2, s.count)
        assertEquals("a", s.first.id)
        assertNull(NightSummary.of(listOf(appt("x", tomorrow, 540, AppointmentStatus.CANCELLED))))
    }

    @Test fun `cliente al sincronizar se programa un resumen por dia con citas solo si las 10 p m no han pasado`() = runTest {
        val scheduler = FakeReminderScheduler()
        val today = tomorrow.minusDays(1)
        SyncRemindersUseCase(scheduler, clock)(
            listOf(
                appt("a", tomorrow, 600),
                appt("b", tomorrow, 900),
                appt("c", tomorrow.plusDays(3), 600),
                appt("d", today, 1200), // hoy: su noche anterior ya pasó
                appt("e", tomorrow.plusDays(4), 600, AppointmentStatus.CANCELLED)
            )
        )
        assertEquals(
            mapOf(
                tomorrow to listOf("a", "b"),
                tomorrow.plusDays(3) to listOf("c")
            ),
            scheduler.nights.mapValues { it.value.second }
        )
        assertEquals(tomorrow.minusDays(1).atTime(22, 0).atZone(zone).toInstant(), scheduler.nights.getValue(tomorrow).first)
    }

    @Test fun `dueño el resumen de mañana de toda la barberia`() = runTest {
        val repo = FakeBookingRepository()
        repo.barbershops["t1"] = Barbershop("t1", "Gold", zone, null)
        listOf(appt("a", tomorrow, 600), appt("b", tomorrow, 540), appt("c", tomorrow.plusDays(1), 600)).forEach { repo.book(it) }
        val r = TomorrowSummaryUseCase(repo, clock)("t1")
        val s = (r as AppResult.Success).value!!
        assertEquals(2, s.count)
        assertEquals("b", s.first.id)
    }
}
