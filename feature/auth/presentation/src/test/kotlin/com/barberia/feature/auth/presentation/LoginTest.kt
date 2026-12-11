package com.barberia.feature.auth.presentation

import app.cash.turbine.test
import com.barberia.core.common.AppResult
import com.barberia.feature.auth.domain.model.AuthFailure
import com.barberia.feature.auth.domain.model.FieldError
import com.barberia.feature.auth.domain.session.SessionExpiry
import com.barberia.feature.auth.domain.session.SessionValidity
import com.barberia.feature.auth.domain.testing.FakeAuthRepository
import com.barberia.feature.auth.domain.testing.FakeSessionRepository
import com.barberia.feature.auth.domain.usecase.SendPasswordResetUseCase
import com.barberia.feature.auth.domain.usecase.SignInUseCase
import com.barberia.feature.auth.domain.usecase.SignOutUseCase
import com.barberia.feature.auth.presentation.login.LoginEffect
import com.barberia.feature.auth.presentation.login.LoginIntent
import com.barberia.feature.auth.presentation.login.LoginMutation
import com.barberia.feature.auth.presentation.login.LoginState
import com.barberia.feature.auth.presentation.login.LoginViewModel
import com.barberia.feature.auth.presentation.login.reduce
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LoginTest {
    @get:Rule val main = MainDispatcherRule()

    private val auth = FakeAuthRepository()
    private var validity = SessionValidity.VALID
    private val expiry = SessionExpiry({ validity }, SignOutUseCase(auth, FakeSessionRepository()))
    private val lastEmail = com.barberia.feature.auth.domain.testing.FakeLastEmailStore()
    private fun vm() = LoginViewModel(SignInUseCase(auth), SendPasswordResetUseCase(auth), expiry, lastEmail)

    // ── Reducer puro (hueco 5) ────────────────────────────────────────────────
    @Test fun `escribir limpia el error de ese campo y el mensaje general`() {
        val s = LoginState(fieldErrors = setOf(FieldError.EMAIL_INVALID, FieldError.PASSWORD_EMPTY), failure = AuthFailure.NoConnection)
        val r = s.reduce(LoginMutation.EmailChanged("a"))
        assertEquals("a", r.email)
        assertEquals(setOf(FieldError.PASSWORD_EMPTY), r.fieldErrors)
        assertEquals(null, r.failure)
    }

    @Test fun `un fallo de validacion va a los campos, no al mensaje general`() {
        val r = LoginState(isLoading = true).reduce(
            LoginMutation.Failed(AuthFailure.Validation(setOf(FieldError.EMAIL_INVALID)))
        )
        assertFalse(r.isLoading)
        assertEquals(setOf(FieldError.EMAIL_INVALID), r.fieldErrors)
        assertEquals(null, r.failure)
    }

    @Test fun `exito borra la contrasena del estado`() {
        val r = LoginState(email = "a@b.co", password = "x", isLoading = true).reduce(LoginMutation.Succeeded)
        assertEquals("", r.password)
        assertFalse(r.isLoading)
    }

    @Test fun `NET-1 olvide mi contrasena muestra que esta enviando y al fallar lo quita`() {
        val sending = LoginState(email = "a@b.co").reduce(LoginMutation.ResetStarted)
        assertTrue(sending.isSendingReset)
        assertEquals(null, sending.failure)
        val failed = sending.reduce(LoginMutation.Failed(AuthFailure.NoConnection))
        assertFalse(failed.isSendingReset)
        assertEquals(AuthFailure.NoConnection, failed.failure)
        assertFalse(sending.reduce(LoginMutation.ResetSent).isSendingReset)
    }

    // ── ViewModel ─────────────────────────────────────────────────────────────
    @Test fun `enviar llama al caso de uso y la navegacion la decide la sesion, no el login`() = runTest {
        val vm = vm()
        vm.onIntent(LoginIntent.EmailChanged("ana@mail.com"))
        vm.onIntent(LoginIntent.PasswordChanged("secreto"))
        vm.effects.test {
            vm.onIntent(LoginIntent.Submit)
            // REM-2: lo único que pide es guardar la contraseña en Google; navegar lo decide la sesión.
            assertEquals(LoginEffect.OfferSavePassword("ana@mail.com", "secreto"), awaitItem())
        }
        assertEquals(listOf("signIn:ana@mail.com"), auth.calls)
    }

    @Test fun `REM-2 al volver a entrar el correo de la ultima vez ya esta escrito`() = runTest {
        lastEmail.saved = "ana@mail.com"
        assertEquals("ana@mail.com", vm().state.value.email)
    }

    @Test fun `REM-2 entrar bien guarda el correo, nunca la contrasena`() = runTest {
        val vm = vm()
        vm.onIntent(LoginIntent.EmailChanged(" Ana@Mail.com "))
        vm.onIntent(LoginIntent.PasswordChanged("secreto"))
        vm.onIntent(LoginIntent.Submit)
        assertEquals("ana@mail.com", lastEmail.saved)
    }

    @Test fun `REM-2 si falla no se guarda el correo`() = runTest {
        auth.result = AppResult.Failure(AuthFailure.InvalidCredentials)
        val vm = vm()
        vm.onIntent(LoginIntent.EmailChanged("ana@mail.com"))
        vm.onIntent(LoginIntent.PasswordChanged("x"))
        vm.onIntent(LoginIntent.Submit)
        assertEquals(null, lastEmail.saved)
    }

    @Test fun `REM-2 con la contrasena guardada en Google entra solo y no vuelve a ofrecer guardarla`() = runTest {
        val vm = vm()
        vm.effects.test {
            vm.onIntent(LoginIntent.CredentialPicked("ana@mail.com", "secreto"))
            expectNoEvents()
        }
        assertEquals(listOf("signIn:ana@mail.com"), auth.calls)
    }

    @Test fun `credenciales invalidas se muestran como mensaje general`() = runTest {
        auth.result = AppResult.Failure(AuthFailure.InvalidCredentials)
        val vm = vm()
        vm.onIntent(LoginIntent.EmailChanged("ana@mail.com"))
        vm.onIntent(LoginIntent.PasswordChanged("x"))
        vm.onIntent(LoginIntent.Submit)
        assertEquals(AuthFailure.InvalidCredentials, vm.state.value.failure)
    }

    @Test fun `olvide mi contrasena avisa que se envio el correo (A1)`() = runTest {
        val vm = vm()
        vm.onIntent(LoginIntent.EmailChanged("ana@mail.com"))
        vm.effects.test {
            vm.onIntent(LoginIntent.ForgotPassword)
            assertEquals(LoginEffect.PasswordResetSent, awaitItem())
        }
    }

    @Test fun `olvide mi contrasena sin email valido marca el campo`() = runTest {
        val vm = vm()
        vm.onIntent(LoginIntent.ForgotPassword)
        assertTrue(FieldError.EMAIL_INVALID in vm.state.value.fieldErrors)
        assertTrue(auth.calls.isEmpty())
    }

    @Test fun `ir a registro es un efecto`() = runTest {
        val vm = vm()
        vm.effects.test {
            vm.onIntent(LoginIntent.GoToRegister)
            assertEquals(LoginEffect.OpenRegister, awaitItem())
        }
    }
}
