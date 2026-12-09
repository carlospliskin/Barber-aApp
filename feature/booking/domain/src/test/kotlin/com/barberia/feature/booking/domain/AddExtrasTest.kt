package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.BookedExtra
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.AddExtrasUseCase
import com.barberia.feature.booking.domain.usecase.RemoveExtraUseCase
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.Extra
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.testing.FakeCatalogRepository
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** PROD-2: el personal agrega productos a la cita al cobrar. */
class AddExtrasTest {
    private val cera = Extra("x1", "Cera", Money(18_000))
    private val gel = Extra("x2", "Gel", Money(9_000))
    private val apagado = Extra("x3", "Pomada", Money(10_000), active = false)
    private val catalog = FakeCatalogRepository(Catalog(emptyList(), emptyList(), 1, extras = listOf(cera, gel, apagado)))
    private val repo = FakeBookingRepository()
    private val add = AddExtrasUseCase(catalog, repo)

    private fun appt(status: AppointmentStatus = AppointmentStatus.BOOKED, extras: List<BookedExtra> = emptyList()) = Appointment(
        "a1", "t1", "cli", "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), LocalDate.of(2026, 11, 16), 600, 630, status,
        Instant.parse("2026-11-16T16:00:00Z"), extras = extras
    )

    @Test fun `suma los productos y el precio`() = runTest {
        val a = appt(extras = listOf(BookedExtra("Gel", Money(9_000)))).copy(price = Money(24_000))
        repo.book(a)
        assertEquals(AppResult.Success(Unit), add(a, listOf("x1", "x1")))
        val saved = repo.created.single()
        assertEquals(listOf("Gel", "Cera", "Cera"), saved.extras.map { it.name })
        assertEquals(Money(24_000 + 36_000), saved.price)
    }

    @Test fun `un extra apagado o que no existe no se agrega`() = runTest {
        repo.book(appt())
        assertEquals(AppResult.Failure(BookingFailure.ExtraUnavailable), add(appt(), listOf("x3")))
        assertEquals(AppResult.Failure(BookingFailure.ExtraUnavailable), add(appt(), listOf("nope")))
    }

    @Test fun `no pasa de 10 por cita`() = runTest {
        val a = appt(extras = List(9) { BookedExtra("Gel", Money(9_000)) })
        repo.book(a)
        assertEquals(AppResult.Failure(BookingFailure.ExtraUnavailable), add(a, listOf("x1", "x1")))
    }

    @Test fun `una cita cerrada no cambia`() = runTest {
        assertEquals(AppResult.Failure(BookingFailure.AlreadyClosed), add(appt(AppointmentStatus.COMPLETED), listOf("x1")))
    }

    // ── PROD-2-b: quitar un extra agregado por error ─────────────────────────
    private val remove = RemoveExtraUseCase(repo)
    private val ceraB = BookedExtra("Cera", Money(18_000))
    private val gelB = BookedExtra("Gel", Money(9_000))

    @Test fun `PROD-2-b quita ese extra y baja su precio`() = runTest {
        val a = appt(extras = listOf(ceraB, gelB, ceraB)).copy(price = Money(60_000))
        repo.book(a)
        assertEquals(AppResult.Success(Unit), remove(a, 1))
        val saved = repo.created.single()
        assertEquals(listOf(ceraB, ceraB), saved.extras)
        assertEquals(Money(51_000), saved.price)
        assertEquals(listOf(gelB), repo.removedExtras)
    }

    @Test fun `PROD-2-b una posicion que no existe o una cita cerrada no cambian`() = runTest {
        val a = appt(extras = listOf(ceraB)).copy(price = Money(33_000))
        assertEquals(AppResult.Failure(BookingFailure.ExtraUnavailable), remove(a, 1))
        assertEquals(AppResult.Failure(BookingFailure.ExtraUnavailable), remove(a, -1))
        assertEquals(AppResult.Failure(BookingFailure.AlreadyClosed), remove(a.copy(status = AppointmentStatus.COMPLETED), 0))
        assertEquals(emptyList<BookedExtra>(), repo.removedExtras)
    }
}
