package com.barberia.feature.booking.domain

import com.barberia.feature.booking.domain.model.ClientRecord
import com.barberia.feature.booking.domain.model.ClientTrust
import com.barberia.feature.booking.domain.model.trust
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.ClientsTrustUseCase
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** NS-1: nivel de confianza según el historial del cliente en esa barbería (no es una calificación pública). */
class ClientTrustTest {
    private val now = Instant.parse("2026-12-08T16:00:00Z")
    private fun record(completed: Int, noShows: Int, penaltyUntil: Instant? = null) =
        ClientRecord("u", "Ana", completed, noShows, 0, penaltyUntil)

    @Test fun `sin ficha o con pocas visitas es nuevo`() {
        assertEquals(ClientTrust.NEW, (null as ClientRecord?).trust(now))
        assertEquals(ClientTrust.NEW, record(2, 0).trust(now))
    }

    @Test fun `tres visitas sin faltas es confiable`() {
        assertEquals(ClientTrust.RELIABLE, record(3, 0).trust(now))
    }

    @Test fun `una falta aislada entre muchas visitas sigue siendo confiable`() {
        assertEquals(ClientTrust.RELIABLE, record(9, 1).trust(now))
    }

    @Test fun `faltas frecuentes o castigo vigente es con faltas`() {
        assertEquals(ClientTrust.WITH_NO_SHOWS, record(0, 1).trust(now))
        assertEquals(ClientTrust.WITH_NO_SHOWS, record(4, 1).trust(now))
        assertEquals(ClientTrust.WITH_NO_SHOWS, record(20, 1, penaltyUntil = now.plusSeconds(3600)).trust(now))
    }

    @Test fun `se leen solo las fichas pedidas y las que no existen son nuevos`() = runTest {
        val repo = FakeBookingRepository().apply {
            clients["a"] = ClientRecord("a", "Ana", 5, 0, 0, null)
            clients["b"] = ClientRecord("b", "Beto", 1, 2, 0, null)
        }
        val trust = ClientsTrustUseCase(repo)("t1", setOf("a", "b", "c"), now)
        assertEquals(mapOf("a" to ClientTrust.RELIABLE, "b" to ClientTrust.WITH_NO_SHOWS, "c" to ClientTrust.NEW), trust)
    }
}
