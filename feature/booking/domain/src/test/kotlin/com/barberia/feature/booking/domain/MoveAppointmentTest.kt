package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.BookedExtra
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.BookingPolicy
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.MoveAppointmentUseCase
import com.barberia.feature.booking.domain.usecase.MoveRequest
import com.barberia.feature.booking.domain.usecase.ReassignDayUseCase
import com.barberia.feature.booking.domain.usecase.ShiftFollowingUseCase
import com.barberia.feature.booking.domain.usecase.shiftPlan
import com.barberia.feature.catalog.domain.model.Barber
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.model.Service
import com.barberia.feature.catalog.domain.model.TimeRange
import com.barberia.feature.catalog.domain.model.WeeklySchedule
import com.barberia.feature.catalog.domain.testing.FakeCatalogRepository
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** MOV-1: el personal mueve una cita (hora, barbero, día o servicio) en un solo paso. */
class MoveAppointmentTest {
    private val zone = ZoneId.of("America/Mexico_City")
    private val clock = Clock.fixed(Instant.parse("2026-11-16T15:00:00Z"), zone) // lunes 9:00 CDMX
    private val monday = LocalDate.of(2026, 11, 16)
    private val week = WeeklySchedule(
        mapOf(DayOfWeek.MONDAY to listOf(TimeRange.of("10:00", "14:00")), DayOfWeek.TUESDAY to listOf(TimeRange.of("10:00", "14:00")))
    )
    private val catalog = FakeCatalogRepository(
        Catalog(
            listOf(Service("s1", "Corte", 30, Money(15_000)), Service("s2", "Corte + barba", 45, Money(25_000))),
            listOf(Barber("b1", "Luis", schedule = week), Barber("b2", "Pepe", schedule = week)),
            1
        )
    )
    private val bookings = FakeBookingRepository().apply { barbershops["t1"] = Barbershop("t1", "Gold", zone, null) }
    private var n = 0
    private val move = MoveAppointmentUseCase(catalog, bookings, BookingPolicy(), clock) { "m${++n}" }

    private fun appt(id: String, barber: String, start: Int, length: Int = 30) = Appointment(
        id, "t1", "cli", "Ana", barber, if (barber == "b1") "Luis" else "Pepe", "s1", "Corte", Money(15_000), monday,
        start, start + length, AppointmentStatus.BOOKED,
        monday.atStartOfDay(zone).plusMinutes(start.toLong()).toInstant(), style = "Mid fade"
    )

    private fun req(start: Int, barber: String = "b1", service: String = "s1", date: LocalDate = monday) =
        MoveRequest(date, barber, service, start, zone)

    @Test fun `correrla 15 minutos el mismo dia aunque se encime con ella misma`() = runBlocking {
        val old = appt("a", "b1", 600).also { bookings.book(it) }
        val r = move(old, req(615)) as AppResult.Success
        val moved = r.value
        assertEquals("a", moved.movedFrom)
        assertEquals("cli", moved.clientUid)
        assertEquals(615 to 645, moved.startMinute to moved.endMinute)
        assertEquals(AppointmentStatus.CANCELLED, bookings.created.first { it.id == "a" }.status)
        assertEquals((615 until 645 step 5).toSet(), bookings.day("b1", monday).keys)
        assertEquals(setOf(moved.id), bookings.day("b1", monday).values.toSet())
    }

    @Test fun `pasarla a otro barbero y otro dia`() = runBlocking {
        val old = appt("a", "b1", 600).also { bookings.book(it) }
        val moved = (move(old, req(720, barber = "b2", date = monday.plusDays(1))) as AppResult.Success).value
        assertEquals("Pepe", moved.barberName)
        assertEquals(monday.plusDays(1), moved.date)
        assertEquals(emptySet<Int>(), bookings.day("b1", monday).keys)
        assertEquals(6, bookings.day("b2", monday.plusDays(1)).size)
    }

    @Test fun `cambiar el servicio cambia duracion y precio y conserva los extras`() = runBlocking {
        val old = appt("a", "b1", 600).copy(extras = listOf(BookedExtra("Cera", Money(12_000))), price = Money(27_000))
        bookings.book(old)
        val moved = (move(old, req(600, service = "s2")) as AppResult.Success).value
        assertEquals("Corte + barba", moved.serviceName)
        assertEquals(645, moved.endMinute)
        assertEquals(Money(37_000), moved.price)
        assertEquals(old.extras, moved.extras)
        // El estilo era del corte anterior: con otro servicio ya no aplica.
        assertEquals(null, moved.style)
    }

    @Test fun `no se encima con otra cita ni sale del horario`() = runBlocking {
        val old = appt("a", "b1", 600).also { bookings.book(it) }
        bookings.book(appt("x", "b1", 660).copy(clientUid = null, clientName = "Pedro"))
        assertEquals(AppResult.Failure(BookingFailure.SlotTaken), move(old, req(645)))
        assertEquals(AppResult.Failure(BookingFailure.SlotUnavailable), move(old, req(14 * 60)))
        // Nada cambió.
        assertEquals(AppointmentStatus.BOOKED, bookings.created.first { it.id == "a" }.status)
    }

    @Test fun `una cita que ya empezo o que no esta reservada no se mueve`() = runBlocking {
        val started = appt("a", "b1", 600).copy(startsAt = clock.instant().minusSeconds(60))
        assertEquals(AppResult.Failure(BookingFailure.CancelTooLate), move(started, req(660)))
        val done = appt("b", "b1", 600).copy(status = AppointmentStatus.COMPLETED)
        assertEquals(AppResult.Failure(BookingFailure.AlreadyClosed), move(done, req(660)))
    }

    // ── MOV-2: barbero enfermo, sus citas del día pasan a otro ───────────────
    private val reassign = ReassignDayUseCase(move)

    @Test fun `MOV-2 pasa las citas a otro barbero a la misma hora y dice cuales no cupieron`() = runBlocking {
        val a = appt("a", "b1", 600).also { bookings.book(it) }
        val b = appt("b", "b1", 660).also { bookings.book(it) }
        val c = appt("c", "b1", 720).also { bookings.book(it) }
        // Pepe ya tiene a alguien a las 11:00: la de Luis a esa hora no cabe.
        bookings.book(appt("x", "b2", 660).copy(clientUid = null, clientName = "Pedro"))
        val r = reassign(listOf(c, a, b), toBarberId = "b2", zone = zone)
        assertEquals(listOf("a", "c"), r.moved.map { it.movedFrom })
        assertEquals(listOf("b"), r.notMoved.map { it.id })
        assertEquals(listOf("Pepe", "Pepe"), r.moved.map { it.barberName })
        assertEquals(AppointmentStatus.BOOKED, bookings.created.first { it.id == "b" }.status)
    }

    @Test fun `MOV-2 solo pasa las reservadas que aun no empiezan y que no son ya del otro barbero`() = runBlocking {
        val started = appt("a", "b1", 600).copy(startsAt = clock.instant().minusSeconds(60))
        val done = appt("d", "b1", 660).copy(status = AppointmentStatus.COMPLETED)
        val own = appt("o", "b2", 720)
        val r = reassign(listOf(started, done, own), toBarberId = "b2", zone = zone)
        assertEquals(emptyList<Appointment>(), r.moved)
        assertEquals(emptyList<Appointment>(), r.notMoved)
    }

    // ── TARDE-1: la cita se atrasa o el cliente llega tarde ───────────────────
    private val shift = ShiftFollowingUseCase(move, clock)

    @Test fun `TARDE-1 plan una cita que aun no empieza se corre y empuja solo a las que se enciman`() {
        val a = appt("a", "b1", 600) // 10:00–10:30
        val b = appt("b", "b1", 630) // 10:30–11:00 (pegada)
        val c = appt("c", "b1", 690) // 11:30–12:00 (hay 30 min libres antes)
        val other = appt("x", "b2", 630)
        val plan = shiftPlan(a, listOf(c, other, b, a), 15, includeBase = true)
        assertEquals(listOf("a" to 615, "b" to 645), plan.map { it.first.id to it.second })
    }

    @Test fun `TARDE-1 plan una cita que ya empezo no se mueve, se recorren las siguientes`() {
        val a = appt("a", "b1", 600)
        val b = appt("b", "b1", 630)
        val c = appt("c", "b1", 660)
        // Termina a las 10:50: la siguiente pasa a las 11:00 (los horarios van de 15 en 15).
        val plan = shiftPlan(a, listOf(a, b, c), 20, includeBase = false)
        assertEquals(listOf("b" to 660, "c" to 690), plan.map { it.first.id to it.second })
    }

    @Test fun `TARDE-1 recorre de la ultima a la primera y dice cuales no cupieron`() = runBlocking {
        // La de las 10:00 ya empezó (su startsAt pasó): se atrasa 20 min y empuja a las de 10:30 y 11:00.
        val now = appt("a", "b1", 600).copy(startsAt = clock.instant().minusSeconds(600))
        val b = appt("b", "b1", 630).also { bookings.book(it) }
        val c = appt("c", "b1", 660).also { bookings.book(it) }
        val r = shift(now, listOf(now, b, c), 20, zone)
        assertEquals(listOf(660, 690), r.moved.sortedBy { it.startMinute }.map { it.startMinute })
        assertEquals(emptyList<Appointment>(), r.notMoved)
        assertEquals(AppointmentStatus.CANCELLED, bookings.created.first { it.id == "b" }.status)
    }

    @Test fun `TARDE-1 si la ultima se sale del horario se queda y las de antes tampoco se mueven`() = runBlocking {
        val a = appt("a", "b1", 780).also { bookings.book(it) } // 13:00
        val b = appt("b", "b1", 810).also { bookings.book(it) } // 13:30, cierra a las 14:00
        val r = shift(a, listOf(a, b), 15, zone)
        assertEquals(emptyList<Appointment>(), r.moved)
        assertEquals(listOf("a", "b"), r.notMoved.map { it.id }.sorted())
    }
}
