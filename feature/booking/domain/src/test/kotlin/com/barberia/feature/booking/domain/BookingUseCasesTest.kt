package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.BookedExtra
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.BookingNote
import com.barberia.feature.booking.domain.model.BookingPolicy
import com.barberia.feature.booking.domain.model.BookingRequest
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.BookAppointmentUseCase
import com.barberia.feature.booking.domain.usecase.CancelAppointmentUseCase
import com.barberia.feature.booking.domain.usecase.GetAvailableSlotsUseCase
import com.barberia.feature.booking.domain.usecase.ShareCodes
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
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookingUseCasesTest {
    private val zone = ZoneId.of("America/Mexico_City")

    // Lunes 16-nov-2026 08:00 en CDMX = 14:00 UTC
    private val clock = Clock.fixed(Instant.parse("2026-11-16T14:00:00Z"), ZoneId.of("UTC"))
    private val monday = LocalDate.of(2026, 11, 16)
    private val policy = BookingPolicy(maxActivePerClient = 2, cancelHoursBefore = 2)

    private val luis = Barber("b1", "Luis", schedule = WeeklySchedule(mapOf(DayOfWeek.MONDAY to listOf(TimeRange.of("10:00", "14:00")))))
    private val corte = Service("s1", "Corte", 30, Money(15_000))
    private val catalogRepo = FakeCatalogRepository(Catalog(listOf(corte), listOf(luis), 1))
    private val bookings = FakeBookingRepository()

    private val book = BookAppointmentUseCase(catalogRepo, bookings, policy, clock) { "cita-${bookings.created.size + 1}" }
    private fun request(start: String = "10:00", date: LocalDate = monday) =
        BookingRequest("t1", zone, "cliente-1", "Ana", "b1", "s1", date, TimeRange.parse(start))

    @Test fun `B6 la hora de la barberia manda, no la del telefono`() = runTest {
        // En UTC ya son las 14:00, pero en CDMX son las 08:00: 10:00 sigue disponible
        val slots = (
            GetAvailableSlotsUseCase(
                catalogRepo,
                bookings,
                policy,
                clock
            )("t1", zone, "b1", "s1", monday) as AppResult.Success
            ).value
        assertEquals("10:00", TimeRange.label(slots.first()))
    }

    @Test fun `MAX-1 el duenio decide cuantas citas activas (1 a 5)`() = runTest {
        assertTrue(book(request("10:00").copy(maxActive = 1)) is AppResult.Success)
        assertEquals(AppResult.Failure(BookingFailure.TooManyActive), book(request("11:00").copy(maxActive = 1)))
        assertTrue(book(request("11:00").copy(maxActive = 3)) is AppResult.Success)
        assertTrue(book(request("12:00").copy(maxActive = 3)) is AppResult.Success)
        assertEquals(AppResult.Failure(BookingFailure.TooManyActive), book(request("13:00").copy(maxActive = 3)))
        // fuera de 1–5 vale el de siempre (2)
        assertEquals(AppResult.Failure(BookingFailure.TooManyActive), book(request("13:00").copy(maxActive = 99)))
    }

    @Test fun `MAX-1 guardar el limite valida el rango y no escribe lo mismo`() = runTest {
        bookings.barbershops["t1"] = com.barberia.feature.booking.domain.model.Barbershop("t1", "Gold", zone, "ABC234")
        val change = com.barberia.feature.booking.domain.usecase.ChangeMaxActiveUseCase(bookings)
        assertEquals(AppResult.Failure(BookingFailure.InvalidQuantity), change("t1", 0))
        assertEquals(AppResult.Failure(BookingFailure.InvalidQuantity), change("t1", 6))
        assertEquals(AppResult.Success(Unit), change("t1", 2)) // ya es 2 (por defecto): no escribe
        assertEquals(0, bookings.maxActiveWrites)
        assertEquals(AppResult.Success(Unit), change("t1", 4))
        assertEquals(4, bookings.barbershops.getValue("t1").maxActive)
        assertEquals(1, bookings.maxActiveWrites)
    }

    @Test fun `NOTE-1 la nota para el barbero se guarda limpia y recortada`() = runTest {
        val a = (book(request().copy(note = "  Voy   con prisa  ")) as AppResult.Success).value
        assertEquals("Voy con prisa", a.note)
        val b = (book(request("11:00").copy(note = "x".repeat(100))) as AppResult.Success).value
        assertEquals(BookingNote.MAX, b.note!!.length)
        assertEquals(null, BookingNote.clean("   "))
    }

    @Test fun `R-14 la cita guarda el estilo elegido y lo muestra junto al servicio`() = runTest {
        catalogRepo.stored.value = Catalog(listOf(corte.copy(styles = listOf("Mid fade", "Low fade"))), listOf(luis), 2)
        val a = (book(request().copy(style = "Mid fade")) as AppResult.Success).value
        assertEquals("Mid fade", a.style)
        assertEquals("Corte · Mid fade", a.serviceLabel)
    }

    @Test fun `R-14 un estilo que el servicio ya no ofrece no se reserva`() = runTest {
        catalogRepo.stored.value = Catalog(listOf(corte.copy(styles = listOf("Low fade"))), listOf(luis), 2)
        assertEquals(AppResult.Failure(BookingFailure.StyleUnavailable), book(request().copy(style = "Mid fade")))
    }

    @Test fun `CB-1 en corte y barba se reserva corte mas barba si los dos se ofrecen`() = runTest {
        catalogRepo.stored.value = Catalog(listOf(corte.copy(styles = listOf("Mid Fade", "Full Beard"))), listOf(luis), 2)
        val a = (book(request().copy(style = "Mid Fade + Full Beard")) as AppResult.Success).value
        assertEquals("Corte · Mid Fade + Full Beard", a.serviceLabel)
        assertEquals(AppResult.Failure(BookingFailure.StyleUnavailable), book(request("11:00").copy(style = "Mid Fade + Garibaldi")))
    }

    // ── PROD-1: extras ────────────────────────────────────────────────────────
    private val cera = com.barberia.feature.catalog.domain.model.Extra("x1", "Cera", Money(18_000))
    private val masaje = com.barberia.feature.catalog.domain.model.Extra("x2", "Masaje", Money(8_000), 15, occupiesBarber = true)
    private val mascarilla = com.barberia.feature.catalog.domain.model.Extra("x3", "Mascarilla", Money(5_000), 15, occupiesBarber = false)

    private fun withExtras() {
        catalogRepo.stored.value = Catalog(listOf(corte), listOf(luis), 2, extras = listOf(cera, masaje, mascarilla))
    }

    @Test fun `PROD-1 los extras suman al total y la cita guarda nombre y precio`() = runTest {
        withExtras()
        val a = (book(request().copy(extraIds = listOf("x1", "x3"))) as AppResult.Success).value
        assertEquals(Money(15_000 + 18_000 + 5_000), a.price)
        assertEquals(listOf(BookedExtra("Cera", Money(18_000)), BookedExtra("Mascarilla", Money(5_000))), a.extras)
        assertEquals(630, a.endMinute) // ninguno ocupa al barbero: la cita no se alarga
    }

    @Test fun `PROD-1 un extra que ocupa al barbero alarga la cita y sus bloques`() = runTest {
        withExtras()
        val a = (book(request().copy(extraIds = listOf("x2"))) as AppResult.Success).value
        assertEquals(645, a.endMinute)
        assertEquals(a.slots, (bookings.dayBookings("t1", "b1", monday) as AppResult.Success).value)
    }

    @Test fun `PROD-1 un extra apagado o que no existe no se reserva`() = runTest {
        withExtras()
        catalogRepo.stored.value = catalogRepo.stored.value.copy(extras = listOf(cera.copy(active = false)))
        assertEquals(AppResult.Failure(BookingFailure.ExtraUnavailable), book(request().copy(extraIds = listOf("x1"))))
        assertEquals(AppResult.Failure(BookingFailure.ExtraUnavailable), book(request().copy(extraIds = listOf("nada"))))
    }

    @Test fun `PROD-1 los horarios consideran los minutos de los extras que ocupan al barbero`() = runTest {
        withExtras()
        val slots = GetAvailableSlotsUseCase(catalogRepo, bookings, policy, clock)
        val sin = (slots("t1", zone, "b1", "s1", monday) as AppResult.Success).value
        val con = (slots("t1", zone, "b1", "s1", monday, extraIds = listOf("x2")) as AppResult.Success).value
        assertEquals(TimeRange.parse("13:30"), sin.last())
        assertEquals(TimeRange.parse("13:15"), con.last()) // 45 min deben caber antes de las 14:00
    }

    @Test fun `R-14 sin estilo la etiqueta es solo el servicio`() = runTest {
        assertEquals("Corte", (book(request()) as AppResult.Success).value.serviceLabel)
    }

    @Test fun `reservar guarda la cita con los datos del catalogo y sus bloques`() = runTest {
        val r = book(request()) as AppResult.Success
        assertEquals(
            Appointment(
                id = "cita-1", tenantId = "t1", clientUid = "cliente-1", clientName = "Ana", barberId = "b1",
                barberName = "Luis", serviceId = "s1", serviceName = "Corte", price = Money(15_000),
                date = monday, startMinute = 600, endMinute = 630, status = AppointmentStatus.BOOKED,
                // B10: 10:00 en CDMX = 16:00 UTC; las reglas lo usan para el límite de cancelación
                startsAt = Instant.parse("2026-11-16T16:00:00Z")
            ),
            r.value
        )
        assertEquals((600 until 630 step 5).toSet(), bookings.day("b1", monday).keys)
    }

    @Test fun `B3 si otro cliente tomo el horario antes, falla con SlotTaken`() = runTest {
        book(request("10:00"))
        assertEquals(AppResult.Failure(BookingFailure.SlotTaken), book(request("10:15").copy(clientUid = "otro")))
    }

    @Test fun `B1 hora que no esta en los horarios ofrecidos`() = runTest {
        assertEquals(AppResult.Failure(BookingFailure.SlotUnavailable), book(request("10:07")))
        assertEquals(AppResult.Failure(BookingFailure.SlotUnavailable), book(request("13:45"))) // termina 14:15
    }

    @Test fun `B9 servicio desactivado entre abrir y confirmar`() = runTest {
        catalogRepo.stored.value = Catalog(listOf(corte.copy(active = false)), listOf(luis), 2)
        assertEquals(AppResult.Failure(BookingFailure.ServiceUnavailable), book(request()))
    }

    @Test fun `B5 maximo dos citas activas por cliente`() = runTest {
        book(request("10:00"))
        book(request("11:00"))
        assertEquals(AppResult.Failure(BookingFailure.TooManyActive), book(request("12:00")))
    }

    @Test fun `B5-b una cita de hoy que ya termino (sin marcar) no cuenta para el maximo`() = runTest {
        // 07:00–07:30 CDMX de hoy; el reloj marca las 08:00 CDMX y nadie la marcó como atendida.
        bookings.book(
            com.barberia.feature.booking.domain.model.Appointment(
                "vieja", "t1", "cliente-1", "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), monday, 420, 450,
                com.barberia.feature.booking.domain.model.AppointmentStatus.BOOKED, Instant.parse("2026-11-16T13:00:00Z")
            )
        )
        assertTrue(book(request("10:00")) is AppResult.Success)
        assertTrue(book(request("11:00")) is AppResult.Success)
        assertEquals(AppResult.Failure(BookingFailure.TooManyActive), book(request("12:00")))
    }

    @Test fun `B7 cancelar libera el horario`() = runTest {
        val cita = (book(request("10:00")) as AppResult.Success).value
        val r = CancelAppointmentUseCase(bookings, policy, clock)(cita, zone, byUid = "cliente-1")
        assertEquals(AppResult.Success(Unit), r)
        assertTrue(bookings.day("b1", monday).isEmpty())
        assertEquals(AppointmentStatus.CANCELLED, bookings.created.single().status)
    }

    @Test fun `B7 no se cancela con menos de 2 horas`() = runTest {
        val cita = (book(request("10:00")) as AppResult.Success).value // son las 08:00 → faltan 2 h justas
        val late = Clock.offset(clock, java.time.Duration.ofMinutes(1))
        assertEquals(
            AppResult.Failure(BookingFailure.CancelTooLate),
            CancelAppointmentUseCase(bookings, policy, late)(cita, zone, byUid = "cliente-1")
        )
    }

    @Test fun `solo quien reservo la cancela`() = runTest {
        val cita = (book(request("10:00")) as AppResult.Success).value
        assertEquals(
            AppResult.Failure(BookingFailure.NotYours),
            CancelAppointmentUseCase(bookings, policy, clock)(cita, zone, byUid = "intruso")
        )
    }

    @Test fun `B0 codigo para compartir de 6 caracteres sin letras confusas`() {
        val code = ShareCodes.generate(java.util.Random(7))
        assertEquals(6, code.length)
        assertTrue(code.none { it in "01OIL" })
        assertEquals("ABC234", ShareCodes.normalize(" abc-234 "))
        assertEquals(null, ShareCodes.normalize("abc"))
    }
}
