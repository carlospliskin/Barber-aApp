package com.barberia.feature.home.presentation

import com.barberia.feature.auth.domain.model.AppMode
import com.barberia.feature.auth.domain.model.AuthUser
import com.barberia.feature.auth.domain.model.SessionState
import com.barberia.feature.auth.domain.testing.FakeAuthRepository
import com.barberia.feature.auth.domain.testing.FakeSessionRepository
import com.barberia.feature.auth.domain.usecase.ObserveCurrentUserUseCase
import com.barberia.feature.auth.domain.usecase.SignOutUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** AR2: el home en su módulo; el ViewModel muestra quién entró y cierra sesión. */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val session = FakeSessionRepository(mode = AppMode.CLIENT)
    private val auth = FakeAuthRepository()
    private fun vm() = HomeViewModel(ObserveCurrentUserUseCase(session), SignOutUseCase(auth, session))

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun `sin sesion todavia no hay datos`() {
        assertFalse(vm().state.value.loaded)
    }

    @Test fun `con sesion muestra nombre, correo y si ya verifico`() {
        session.sessionFlow.value = SessionState.SignedIn(AuthUser("u1", "ana@mail.com", "Ana", emailVerified = true))
        val s = vm().state.value
        assertTrue(s.loaded)
        assertEquals("Ana", s.displayName)
        assertEquals("ana@mail.com", s.email)
        assertTrue(s.emailVerified)
    }

    @Test fun `cerrar sesion olvida el modo y sale de Auth`() = runTest {
        vm().onIntent(HomeIntent.SignOut)
        assertEquals(listOf("signOut"), auth.calls)
        assertEquals(null, session.modeFlow.value)
    }
}
