package com.barberia.feature.catalog.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.catalog.domain.editor.CatalogEditor
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.CatalogError
import com.barberia.feature.catalog.domain.model.CatalogFailure
import com.barberia.feature.catalog.domain.model.Extra
import com.barberia.feature.catalog.domain.model.ExtraDraft
import com.barberia.feature.catalog.domain.model.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** PROD-1: extras personalizados (cera, masaje…). */
class ExtrasEditorTest {
    private var nextId = 0
    private val editor = CatalogEditor { "x-${++nextId}" }
    private val empty = Catalog.empty()

    private fun <T> AppResult<CatalogFailure, T>.ok(): T = (this as AppResult.Success).value
    private fun <T> AppResult<CatalogFailure, T>.errors(): Set<CatalogError> =
        ((this as AppResult.Failure).error as CatalogFailure.Validation).errors

    @Test fun `PROD-1 un producto sin tiempo solo suma precio`() {
        val c = editor.addExtra(empty, ExtraDraft("  Cera   mate ", Money.pesos(180))).ok()
        assertEquals(listOf(Extra("x-1", "Cera mate", Money.pesos(180), minutes = 0, occupiesBarber = false)), c.extras)
    }

    @Test fun `PROD-1 un masaje ocupa al barbero los minutos que diga el duenio`() {
        val c = editor.addExtra(empty, ExtraDraft("Masaje capilar", Money.pesos(80), minutes = 15, occupiesBarber = true)).ok()
        assertEquals(15, c.extras.single().blockingMinutes)
    }

    @Test fun `PROD-1 si no ocupa al barbero sus minutos no alargan la cita`() {
        val c = editor.addExtra(empty, ExtraDraft("Mascarilla", Money.pesos(80), minutes = 15, occupiesBarber = false)).ok()
        assertEquals(0, c.extras.single().blockingMinutes)
    }

    @Test fun `PROD-1 sin tiempo no puede ocupar al barbero`() {
        val c = editor.addExtra(empty, ExtraDraft("Gel", Money.pesos(90), minutes = 0, occupiesBarber = true)).ok()
        assertFalse(c.extras.single().occupiesBarber)
    }

    @Test fun `PROD-1 nombre, precio y minutos se validan`() {
        assertEquals(setOf(CatalogError.NAME_REQUIRED), editor.addExtra(empty, ExtraDraft(" ", Money.pesos(10))).errors())
        assertEquals(setOf(CatalogError.PRICE_INVALID), editor.addExtra(empty, ExtraDraft("Cera", Money(-1))).errors())
        assertEquals(setOf(CatalogError.DURATION_INVALID), editor.addExtra(empty, ExtraDraft("Masaje", Money.pesos(80), 7)).errors())
        assertEquals(setOf(CatalogError.DURATION_INVALID), editor.addExtra(empty, ExtraDraft("Masaje", Money.pesos(80), 125)).errors())
    }

    @Test fun `PROD-1 no se repite el nombre y hay tope de extras`() {
        val c = editor.addExtra(empty, ExtraDraft("Cera", Money.pesos(100))).ok()
        assertEquals(setOf(CatalogError.NAME_DUPLICATED), editor.addExtra(c, ExtraDraft("cera", Money.pesos(100))).errors())
        var full = empty
        repeat(CatalogEditor.MAX_EXTRAS) { full = editor.addExtra(full, ExtraDraft("Extra $it", Money.pesos(10))).ok() }
        assertEquals(setOf(CatalogError.TOO_MANY_ITEMS), editor.addExtra(full, ExtraDraft("Uno mas", Money.pesos(10))).errors())
    }

    @Test fun `PROD-1 editar y apagar un extra (nunca se borra)`() {
        val c = editor.addExtra(empty, ExtraDraft("Cera", Money.pesos(100))).ok()
        val edited = editor.updateExtra(c, "x-1", ExtraDraft("Cera mate", Money.pesos(120), 0, false)).ok()
        assertEquals(Money.pesos(120), edited.extras.single().price)
        val off = editor.setExtraActive(edited, "x-1", false).ok()
        assertEquals(emptyList<Extra>(), off.bookableExtras)
        assertEquals(1, off.extras.size)
    }
}
