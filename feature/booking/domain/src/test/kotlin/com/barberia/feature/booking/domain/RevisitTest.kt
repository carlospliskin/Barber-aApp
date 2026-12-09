package com.barberia.feature.booking.domain

import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.LastVisit
import com.barberia.feature.booking.domain.model.Revisit
import com.barberia.feature.booking.domain.testing.FakeLastVisitStore
import com.barberia.feature.booking.domain.testing.FakeRevisitScheduler
import com.barberia.feature.booking.domain.usecase.RememberLastVisitUseCase
import com.barberia.feature.booking.domain.usecase.SyncRevisitReminderUseCase
import com.barberia.feature.catalog.domain.model.Money
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** SUG-1 + REM-1: corte sugerido y recordatorio para volver, sin lecturas extra (lo guarda el teléfono). */
class RevisitTest {
    private val zone = ZoneId.of("America/Mexico_City")
    private val clock = Clock.fixed(Instant.parse("2026-12-07T18:00:00Z"), zone) // lun 7 dic, 12:00 CDMX
    private val today = LocalDate.of(2026, 12, 7)

    private fun appt(id: String, date: LocalDate, status: AppointmentStatus = AppointmentStatus.BOOKED, style: String? = "Mid fade") =
        Appointment(
            id, "t1", "cli", "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), date, 600, 630, status,
            date.atTime(10, 0).atZone(zone).toInstant(), style = style
        )

    private fun visit(id: String, date: LocalDate) = LastVisit(id, "s1", "Corte", "Mid fade", "b1", "Luis", date)

    @Test fun `se guarda la cita mas reciente que no se cancelo ni falto`() = runBlocking {
        val store = FakeLastVisitStore()
        val remember = RememberLastVisitUseCase(store)
        remember("u1", "t1", today, listOf(appt("a", today.plusDays(1)), appt("b", today.plusDays(3), AppointmentStatus.CANCELLED)))
        assertEquals("a", store.get("u1", "t1")?.appointmentId)
        assertEquals("Mid fade", store.get("u1", "t1")?.style)
        // ya pasó su fecha: la lista viene vacía y lo guardado se conserva
        remember("u1", "t1", today.plusDays(2), emptyList())
        assertEquals("a", store.get("u1", "t1")?.appointmentId)
    }

    @Test fun `si la guardada se cancela se olvida`() = runBlocking {
        val store = FakeLastVisitStore()
        val remember = RememberLastVisitUseCase(store)
        remember("u1", "t1", today, listOf(appt("a", today.plusDays(1))))
        remember("u1", "t1", today, listOf(appt("a", today.plusDays(1), AppointmentStatus.CANCELLED)))
        assertNull(store.get("u1", "t1"))
    }

    @Test fun `SUG-1-d una futura que ya no sale en Mis citas se cancelo y se olvida`() = runBlocking {
        val store = FakeLastVisitStore()
        val remember = RememberLastVisitUseCase(store)
        remember("u1", "t1", today, listOf(appt("a", today.plusDays(1))))
        remember("u1", "t1", today, emptyList()) // "Mis citas" solo trae las reservadas: la cancelada desaparece
        assertNull(store.get("u1", "t1"))
    }

    @Test fun `la de hoy que ya no sale se conserva (pudo ser atendida)`() = runBlocking {
        val store = FakeLastVisitStore()
        val remember = RememberLastVisitUseCase(store)
        remember("u1", "t1", today, listOf(appt("a", today)))
        remember("u1", "t1", today, emptyList())
        assertEquals("a", store.get("u1", "t1")?.appointmentId)
    }

    @Test fun `la sugerencia sale si ya paso su ultima visita y no tiene cita`() {
        val last = visit("a", today.minusDays(20))
        assertEquals(20L, Revisit.suggest(last, emptyList(), today)?.daysSince)
        assertNull(Revisit.suggest(last, listOf(appt("n", today.plusDays(2))), today)) // ya reservó
        assertNull(Revisit.suggest(visit("a", today), emptyList(), today)) // hoy mismo, no
        assertNull(Revisit.suggest(null, emptyList(), today))
        // una cancelada no cuenta como "ya tiene cita"
        assertEquals(20L, Revisit.suggest(last, listOf(appt("n", today.plusDays(2), AppointmentStatus.CANCELLED)), today)?.daysSince)
    }

    @Test fun `el recordatorio es a los 21 dias a las 10 de la manana de la barberia`() {
        val sync = SyncRevisitReminderUseCase(FakeRevisitScheduler(), clock)
        val s = FakeRevisitScheduler()
        SyncRevisitReminderUseCase(s, clock)("t1", zone, visit("a", today.minusDays(1)), emptyList())
        assertEquals(today.plusDays(20).atTime(10, 0).atZone(zone).toInstant(), s.scheduled?.first)
        assertEquals(Revisit.DAYS, 21L)
        sync("t1", zone, null, emptyList())
    }

    @Test fun `REM-1-b el recordatorio sale a los dias que eligio el duenio`() {
        val s = FakeRevisitScheduler()
        SyncRevisitReminderUseCase(s, clock)("t1", zone, visit("a", today.minusDays(1)), emptyList(), days = 28)
        assertEquals(today.plusDays(27).atTime(10, 0).atZone(zone).toInstant(), s.scheduled?.first)
        val shop = com.barberia.feature.booking.domain.model.ShopRewards.DEFAULT
        assertEquals(21, shop.revisitDays)
        assertEquals(true, shop.referrals)
        assertEquals(false, shop.copy(revisitDays = 6).isValid)
        assertEquals(false, shop.copy(revisitDays = 61).isValid)
        assertEquals(true, shop.copy(revisitDays = 42).isValid)
    }

    @Test fun `con cita reservada, sin visita o con la fecha ya pasada se cancela el recordatorio`() {
        val s = FakeRevisitScheduler()
        val sync = SyncRevisitReminderUseCase(s, clock)
        sync("t1", zone, visit("a", today.minusDays(1)), listOf(appt("n", today.plusDays(2))))
        assertNull(s.scheduled)
        sync("t1", zone, null, emptyList())
        assertNull(s.scheduled)
        sync("t1", zone, visit("a", today.minusDays(30)), emptyList())
        assertNull(s.scheduled)
        assertEquals(3, s.cancelled)
    }

    // SUG-1-c: teléfono nuevo o datos borrados: el último corte sale de su ficha (2 lecturas, una vez).
    private fun repoWith(lastId: String?, vararg appts: Appointment) =
        com.barberia.feature.booking.domain.testing.FakeBookingRepository().apply {
            lastId?.let {
                clients["u1"] =
                    com.barberia.feature.booking.domain.model.ClientRecord("u1", "Ana", 3, 0, 0, null, lastAppointmentId = it)
            }
            appts.forEach { runBlocking { book(it.copy(clientUid = "u1")) } }
        }

    @Test fun `SUG-1-c sin ultimo corte guardado se recupera de su ficha si fue atendida`() = runBlocking {
        val store = FakeLastVisitStore()
        val repo = repoWith("a", appt("a", today.minusDays(10), AppointmentStatus.COMPLETED))
        com.barberia.feature.booking.domain.usecase.RestoreLastVisitUseCase(store, repo)("u1", "t1")
        assertEquals("a", store.get("u1", "t1")?.appointmentId)
        assertEquals("Mid fade", store.get("u1", "t1")?.style)
    }

    @Test fun `SUG-1-c solo se intenta una vez y nunca pisa lo guardado`() = runBlocking {
        val store = FakeLastVisitStore()
        val repo = repoWith(null)
        val restore = com.barberia.feature.booking.domain.usecase.RestoreLastVisitUseCase(store, repo)
        restore("u1", "t1") // nunca ha ido: no hay ficha
        repo.clients["u1"] = com.barberia.feature.booking.domain.model.ClientRecord("u1", "Ana", 1, 0, 0, null, lastAppointmentId = "a")
        repo.book(appt("a", today.minusDays(3), AppointmentStatus.COMPLETED).copy(clientUid = "u1"))
        restore("u1", "t1") // ya se intentó: no vuelve a leer
        assertEquals(null, store.get("u1", "t1"))

        val other = FakeLastVisitStore().apply { save("u1", "t1", visit("z", today.minusDays(1))) }
        com.barberia.feature.booking.domain.usecase.RestoreLastVisitUseCase(other, repo)("u1", "t1")
        assertEquals("z", other.get("u1", "t1")?.appointmentId)
    }

    @Test fun `SUG-1-c si lo ultimo en su ficha fue una falta o algo por venir, no se sugiere`() = runBlocking {
        val noShow = FakeLastVisitStore()
        com.barberia.feature.booking.domain.usecase.RestoreLastVisitUseCase(
            noShow,
            repoWith("a", appt("a", today.minusDays(4), AppointmentStatus.NO_SHOW))
        )("u1", "t1")
        assertEquals(null, noShow.get("u1", "t1"))
    }
}
