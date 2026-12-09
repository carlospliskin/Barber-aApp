package com.barberia.feature.auth.domain

import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.RefreshSessionUseCase
import com.barberia.core.session.SessionUser
import com.barberia.core.session.StaffRole
import com.barberia.feature.auth.domain.model.AuthUser
import com.barberia.feature.auth.domain.model.SessionState
import com.barberia.feature.auth.domain.session.AuthUserSession
import com.barberia.feature.auth.domain.testing.FakeSessionRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** AR4: las pantallas ven al usuario por `core:session`; auth lo traduce desde su sesión. */
class AuthUserSessionTest {
    private val barber = AuthUser(
        uid = "u1",
        email = "luis@mail.com",
        displayName = "Luis",
        emailVerified = true,
        phone = "5512345678",
        staffTenantId = "t1",
        staffRole = StaffRole.BARBER,
        staffBarberId = "b2"
    )

    @Test fun `con sesion entrega los datos que necesitan las pantallas`() = runTest {
        val session = AuthUserSession(FakeSessionRepository(SessionState.SignedIn(barber)))
        assertEquals(
            SessionUser("u1", "luis@mail.com", "Luis", true, "5512345678", "t1", StaffRole.BARBER, "b2"),
            ObserveSessionUserUseCase(session)().first()
        )
    }

    @Test fun `BR-2-b quien acepta su invitacion entra como barbero sin elegir modo`() = runTest {
        val repo =
            FakeSessionRepository(
                SessionState.SignedIn(barber.copy(staffRole = null, staffTenantId = null)),
                com.barberia.feature.auth.domain.model.AppMode.CLIENT
            )
        com.barberia.core.session.EnterAsBarberUseCase(AuthUserSession(repo))()
        assertEquals(listOf("saveMode:BARBER", "refresh"), repo.calls)
        // con el perfil ya refrescado, la sesión va directo al inicio del barbero
        val signedIn = SessionState.SignedIn(barber)
        assertEquals(
            com.barberia.feature.auth.domain.model.SessionDestination.BarberHome,
            com.barberia.feature.auth.domain.model.resolveDestination(signedIn, repo.modeFlow.value)
        )
    }

    @Test fun `sin sesion, cargando o sin perfil no hay usuario`() = runTest {
        for (s in listOf(
            SessionState.SignedOut,
            SessionState.Loading,
            SessionState.Unavailable,
            SessionState.NeedsProfile("u", "e", "n")
        )) {
            assertNull(s.toString(), ObserveSessionUserUseCase(AuthUserSession(FakeSessionRepository(s)))().first())
        }
    }

    @Test fun `no repite el mismo usuario`() = runTest {
        val repo = FakeSessionRepository(SessionState.SignedIn(barber))
        val seen = mutableListOf<SessionUser?>()
        val job = launch { ObserveSessionUserUseCase(AuthUserSession(repo))().take(2).toList(seen) }
        testScheduler.runCurrent()
        repo.sessionFlow.value = SessionState.SignedIn(barber.copy()) // mismo usuario: no se emite
        testScheduler.runCurrent()
        repo.sessionFlow.value = SessionState.SignedOut
        job.join()
        assertEquals(listOf(barber.uid, null), seen.map { it?.uid })
    }

    @Test fun `refrescar pide a auth releer el perfil`() {
        val repo = FakeSessionRepository(SessionState.SignedIn(barber))
        RefreshSessionUseCase(AuthUserSession(repo))()
        assertEquals(listOf("refresh"), repo.calls)
    }
}
