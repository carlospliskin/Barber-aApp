package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.ClientRecord
import com.barberia.feature.booking.domain.model.searchKey
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.SearchClientsUseCase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** F7-5: buscar a un cliente que todavía no está cargado en la lista (por el principio del nombre). */
class ClientSearchTest {
    private val bookings = FakeBookingRepository()
    private val search = SearchClientsUseCase(bookings)

    @Test fun `la clave no lleva acentos, mayusculas ni espacios de mas`() {
        assertEquals("jose maria perez", "  José   María PÉREZ ".searchKey())
        assertEquals("nunez", "Núñez".searchKey())
    }

    @Test fun `busca por el principio del nombre sin acentos`() = runTest {
        bookings.clients["c1"] = ClientRecord.new("c1", "José Pérez")
        bookings.clients["c2"] = ClientRecord.new("c2", "Ana López")
        assertEquals(AppResult.Success(listOf("c1")), search("t1", "jose").map { it.uid })
        assertEquals(listOf("jose"), bookings.clientSearches)
    }

    @Test fun `con menos de 2 letras no gasta lecturas`() = runTest {
        assertEquals(AppResult.Success(emptyList<ClientRecord>()), search("t1", " j "))
        assertEquals(emptyList<String>(), bookings.clientSearches)
    }

    private fun <E, T, R> AppResult<E, List<T>>.map(f: (T) -> R): AppResult<E, List<R>> = when (this) {
        is AppResult.Success -> AppResult.Success(value.map(f))
        is AppResult.Failure -> this
    }
}
