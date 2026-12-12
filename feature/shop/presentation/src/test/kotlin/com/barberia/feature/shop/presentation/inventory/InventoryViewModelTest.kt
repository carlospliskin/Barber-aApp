package com.barberia.feature.shop.presentation.inventory

import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.StaffRole
import com.barberia.core.session.testing.FakeUserSession
import com.barberia.core.session.testing.user
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.ObserveInventoryUseCase
import com.barberia.feature.booking.domain.usecase.SetStockUseCase
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.Extra
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.testing.FakeCatalogRepository
import com.barberia.feature.catalog.domain.usecase.ObserveCatalogUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** INV-1: el dueño ve y ajusta las piezas de sus productos. */
@OptIn(ExperimentalCoroutinesApi::class)
class InventoryViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private val cera = Extra("x1", "Cera", Money(18_000))
    private val gel = Extra("x2", "Gel", Money(9_000))
    private val masaje = Extra("x3", "Masaje", Money(10_000), minutes = 15)
    private val catalog = FakeCatalogRepository(Catalog(emptyList(), emptyList(), 1, extras = listOf(cera, gel, masaje)))
    private val repo = FakeBookingRepository()

    private fun vm() = InventoryViewModel(
        ObserveSessionUserUseCase(FakeUserSession(user(StaffRole.OWNER).copy(staffTenantId = "t1"))),
        ObserveCatalogUseCase(catalog),
        ObserveInventoryUseCase(repo),
        SetStockUseCase(repo)
    )

    @Test fun `solo lista productos, no servicios extra`() {
        assertEquals(listOf("Cera", "Gel"), vm().state.value.products.map { it.name })
    }

    @Test fun `controlar un producto pide sus piezas y las guarda`() {
        val vm = vm()
        vm.onIntent(InventoryIntent.EditCount("x1"))
        assertEquals(StockForm("x1", ""), vm.state.value.form)
        vm.onIntent(InventoryIntent.CountChanged("12"))
        vm.onIntent(InventoryIntent.SaveCount)
        assertNull(vm.state.value.form)
        assertEquals(12, vm.state.value.inventory.count("x1"))
    }

    @Test fun `piezas que no son numero o demasiadas no se guardan`() {
        val vm = vm()
        vm.onIntent(InventoryIntent.EditCount("x1"))
        vm.onIntent(InventoryIntent.CountChanged("doce"))
        assertEquals("", vm.state.value.form?.count) // solo dígitos
        vm.onIntent(InventoryIntent.CountChanged("99999"))
        vm.onIntent(InventoryIntent.SaveCount)
        assertEquals(BookingFailure.InvalidQuantity, vm.state.value.form?.failure)
    }

    @Test fun `llego mercancia suma a lo que hay`() {
        val vm = vm()
        vm.onIntent(InventoryIntent.EditCount("x2"))
        vm.onIntent(InventoryIntent.CountChanged("2"))
        vm.onIntent(InventoryIntent.SaveCount)
        vm.onIntent(InventoryIntent.Receive("x2", 12))
        assertEquals(14, vm.state.value.inventory.count("x2"))
    }

    @Test fun `dejar de controlar quita el conteo`() {
        val vm = vm()
        vm.onIntent(InventoryIntent.EditCount("x1"))
        vm.onIntent(InventoryIntent.CountChanged("3"))
        vm.onIntent(InventoryIntent.SaveCount)
        vm.onIntent(InventoryIntent.StopTracking("x1"))
        assertNull(vm.state.value.inventory.count("x1"))
    }
}
