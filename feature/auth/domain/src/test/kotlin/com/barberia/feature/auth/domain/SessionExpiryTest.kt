package com.barberia.feature.auth.domain

import com.barberia.feature.auth.domain.session.SessionExpiry
import com.barberia.feature.auth.domain.session.SessionValidity
import com.barberia.feature.auth.domain.testing.FakeAuthRepository
import com.barberia.feature.auth.domain.testing.FakeSessionRepository
import com.barberia.feature.auth.domain.usecase.SignOutUseCase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** SES-1: si la sesión ya no sirve, se cierra y el inicio de sesión avisa «Tu sesión expiró». */
class SessionExpiryTest {
    private val auth = FakeAuthRepository()
    private val session = FakeSessionRepository()
    private fun expiry(v: SessionValidity) = SessionExpiry({ v }, SignOutUseCase(auth, session))

    @Test fun `sesión muerta cierra la sesión y marca el aviso`() = runTest {
        val e = expiry(SessionValidity.DEAD)
        e.verify()
        assertTrue("signOut" in auth.calls)
        assertTrue(e.expired.value)
        e.acknowledge()
        assertFalse(e.expired.value)
    }

    @Test fun `sesión buena o sin poder saber (sin red) no hace nada`() = runTest {
        for (v in listOf(SessionValidity.VALID, SessionValidity.UNKNOWN)) {
            val e = expiry(v)
            e.verify()
            assertFalse(e.expired.value)
        }
        assertEquals(emptyList<String>(), auth.calls)
    }
}
