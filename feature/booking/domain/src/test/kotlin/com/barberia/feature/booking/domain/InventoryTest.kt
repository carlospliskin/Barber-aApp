package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.BookedExtra
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.Inventory
import com.barberia.feature.booking.domain.model.LoyaltyPolicy
import com.barberia.feature.booking.domain.model.productsTaken
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.MarkCompletedUseCase
import com.barberia.feature.booking.domain.usecase.SellAtCounterUseCase
import com.barberia.feature.booking.domain.usecase.SetStockUseCase
import com.barberia.feature.booking.domain.usecase.UndoCounterSaleUseCase
import com.barberia.feature.booking.domain.usecase.UndoMarkUseCase
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.Extra
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.testing.FakeCatalogRepository
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** INV-1: piezas de cada producto; se descuentan al vender y regresan al deshacer. */
class InventoryTest {
    private val cera = Extra("x1", "Cera", Money(18_000))
    private val gel = Extra("x2", "Gel", Money(9_000))
    private val masaje = Extra("x3", "Masaje", Money(10_000), minutes = 15)
    private val catalog = FakeCatalogRepository(Catalog(emptyList(), emptyList(), 1, extras = listOf(cera, gel, masaje)))
    private val repo = FakeBookingRepository()
    private val zone = ZoneId.of("America/Mexico_City")
    private val clock = Clock.fixed(Instant.parse("2026-11-16T16:40:00Z"), ZoneId.of("UTC"))

    private suspend fun inventory() = repo.observeInventory("t1").first()

    @Test fun `el duenio pone las piezas de un producto y empieza a controlarlo`() = runTest {
        val set = SetStockUseCase(repo)
        assertEquals(AppResult.Success(Unit), set("t1", "x1", 12))
        assertEquals(12, inventory().count("x1"))
        assertNull(inventory().count("x2")) // no se controla
        assertEquals(AppResult.Failure(BookingFailure.InvalidQuantity), set("t1", "x1", -1))
        assertEquals(AppResult.Failure(BookingFailure.InvalidQuantity), set("t1", "x1", Inventory.MAX + 1))
        assertEquals(AppResult.Success(Unit), set("t1", "x1", null)) // deja de controlarlo
        assertNull(inventory().count("x1"))
    }

    @Test fun `llega mercancia y se suma sin pisar lo que se vendio`() = runTest {
        SetStockUseCase(repo)("t1", "x1", 2)
        assertEquals(AppResult.Success(Unit), SetStockUseCase(repo).receive("t1", "x1", 12))
        assertEquals(14, inventory().count("x1"))
        assertEquals(AppResult.Failure(BookingFailure.InvalidQuantity), SetStockUseCase(repo).receive("t1", "x1", 0))
    }

    @Test fun `vender en mostrador descuenta y deshacer la regresa`() = runTest {
        SetStockUseCase(repo)("t1", "x1", 10)
        val sale = (SellAtCounterUseCase(repo, clock)("t1", "b1", cera, 3, zone) as AppResult.Success).value
        assertEquals(7, inventory().count("x1"))
        UndoCounterSaleUseCase(repo, clock)(sale, byOwner = true)
        assertEquals(10, inventory().count("x1"))
    }

    @Test fun `atender una cita descuenta sus productos y deshacer los regresa`() = runTest {
        SetStockUseCase(repo)("t1", "x1", 10)
        SetStockUseCase(repo)("t1", "x2", 5)
        val a = Appointment(
            "a1", "t1", null, "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), LocalDate.of(2026, 11, 16), 600, 630,
            AppointmentStatus.BOOKED, Instant.parse("2026-11-16T16:00:00Z"),
            extras = listOf(BookedExtra("Cera", Money(18_000)), BookedExtra("cera ", Money(18_000)), BookedExtra("Gel", Money(9_000)))
        )
        repo.book(a)
        assertEquals(AppResult.Success(Unit), MarkCompletedUseCase(repo, clock, catalog)(a))
        assertEquals(8, inventory().count("x1"))
        assertEquals(4, inventory().count("x2"))
        val done = a.copy(status = AppointmentStatus.COMPLETED, markedAt = clock.instant())
        assertEquals(AppResult.Success(Unit), UndoMarkUseCase(repo, LoyaltyPolicy(), clock, catalog)(done))
        assertEquals(10, inventory().count("x1"))
        assertEquals(5, inventory().count("x2"))
    }

    @Test fun `solo cuentan los productos, no los servicios extra`() {
        val taken = productsTaken(
            listOf(BookedExtra("Masaje", Money(10_000)), BookedExtra("Gel", Money(9_000)), BookedExtra("Ya no existe", Money(1))),
            listOf(cera, gel, masaje)
        )
        assertEquals(mapOf("x2" to 1), taken)
    }

    @Test fun `pocas piezas son 3 o menos de lo que se controla y activo, primero lo que menos tiene`() {
        val inv = Inventory(stock = mapOf("x1" to 3, "x2" to 0, "x3" to 1), tracked = setOf("x1", "x2"))
        assertEquals(listOf(gel to 0, cera to 3), inv.low(listOf(cera, gel, masaje)))
        assertEquals(emptyList<Pair<Extra, Int>>(), inv.low(listOf(cera.copy(active = false))))
    }
}
