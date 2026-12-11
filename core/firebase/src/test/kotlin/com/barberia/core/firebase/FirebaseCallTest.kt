package com.barberia.core.firebase

import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** PROD-1-c: una escritura que nunca contesta (sesión vencida, red muerta) no deja la pantalla esperando. */
class FirebaseCallTest {
    @Test fun `PROD-1-c si tarda demasiado es un error de red`() = runTest {
        val e = runCatching { firebaseCall(timeoutMs = 1_000) { delay(60_000) } }.exceptionOrNull()
        assertTrue(e is GatewayError.Network)
    }

    @Test fun `PROD-1-c lo que contesta a tiempo pasa igual`() = runTest {
        assertEquals(
            7,
            firebaseCall(timeoutMs = 1_000) {
                delay(10)
                7
            }
        )
    }

    @Test fun `NET-1 sin red lo que necesita servidor falla al instante, sin esperar`() = runTest {
        NetworkStatus.isOnline = { false }
        try {
            var called = false
            val e = runCatching {
                firebaseCall(requiresServer = true) {
                    called = true
                    delay(60_000)
                }
            }.exceptionOrNull()
            assertTrue(e is GatewayError.Network)
            assertEquals("no debe ni intentarlo", false, called)
            assertEquals("no espera el tope", 0L, testScheduler.currentTime)
        } finally {
            NetworkStatus.isOnline = { true }
        }
    }

    @Test fun `NET-1 lo que puede leerse de la cache no se corta sin red`() = runTest {
        NetworkStatus.isOnline = { false }
        try {
            assertEquals(7, firebaseCall { 7 })
        } finally {
            NetworkStatus.isOnline = { true }
        }
    }
}
