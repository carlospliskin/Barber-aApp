package com.barberia.feature.auth.domain

import com.barberia.core.common.AppResult
import com.barberia.core.session.StaffRole
import com.barberia.feature.auth.domain.model.AppMode
import com.barberia.feature.auth.domain.model.AuthFailure
import com.barberia.feature.auth.domain.model.FieldError
import com.barberia.feature.auth.domain.model.SessionDestination
import com.barberia.feature.auth.domain.model.SessionState
import com.barberia.feature.auth.domain.repository.ClientRegistration
import com.barberia.feature.auth.domain.repository.OwnerRegistration
import com.barberia.feature.auth.domain.testing.*
import com.barberia.feature.auth.domain.usecase.ObserveSessionDestinationUseCase
import com.barberia.feature.auth.domain.usecase.RegisterClientUseCase
import com.barberia.feature.auth.domain.usecase.RegisterOwnerUseCase
import com.barberia.feature.auth.domain.usecase.SelectModeUseCase
import com.barberia.feature.auth.domain.usecase.SendPasswordResetUseCase
import com.barberia.feature.auth.domain.usecase.SignInUseCase
import com.barberia.feature.auth.domain.usecase.SignOutUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthUseCasesTest {

    // ── Iniciar sesión ────────────────────────────────────────────────────────
    @Test fun `login limpia espacios del email`() = runTest {
        val auth = FakeAuthRepository()
        SignInUseCase(auth)("  ana@mail.com ", "secreto")
        assertEquals(listOf("signIn:ana@mail.com"), auth.calls)
    }

    @Test fun `login invalido no llega al repositorio y dice que campo fallo`() = runTest {
        val auth = FakeAuthRepository()
        val result = SignInUseCase(auth)("ana", "")
        assertEquals(
            AppResult.Failure(AuthFailure.Validation(setOf(FieldError.EMAIL_INVALID, FieldError.PASSWORD_EMPTY))),
            result
        )
        assertTrue(auth.calls.isEmpty())
    }

    // ── Registro ──────────────────────────────────────────────────────────────
    @Test fun `registro de duenio valido normaliza datos`() = runTest {
        val auth = FakeAuthRepository()
        RegisterOwnerUseCase(auth, FakeSessionRepository())(
            OwnerRegistration(" ana@mail.com", "12345678", " Ana ", " Barber Gold ", " 55 1234 5678 ", acceptedTerms = true)
        )
        assertEquals(
            OwnerRegistration("ana@mail.com", "12345678", "Ana", "Barber Gold", "5512345678", acceptedTerms = true),
            auth.lastOwner
        )
    }

    @Test fun `el email se guarda en minusculas como lo guarda Firebase (si no, las reglas rechazan el perfil)`() = runTest {
        val auth = FakeAuthRepository()
        RegisterClientUseCase(auth)(ClientRegistration("Ana@Mail.COM", "12345678", "Ana", "5512345678"))
        assertEquals("ana@mail.com", auth.lastClient?.email)
        SignInUseCase(auth)("Ana@Mail.COM", "x")
        assertEquals("signIn:ana@mail.com", auth.calls.last())
    }

    @Test fun `el duenio recien registrado con correo entra directo como duenio`() = runTest {
        val session = FakeSessionRepository()
        RegisterOwnerUseCase(
            FakeAuthRepository(),
            session
        )(OwnerRegistration("ana@mail.com", "12345678", "Ana", "Gold", null, acceptedTerms = true))
        assertEquals(listOf("saveMode:OWNER"), session.calls)
    }

    @Test fun `REF-1 el codigo de quien lo recomendo se normaliza y uno mal escrito no pasa`() = runTest {
        val auth = FakeAuthRepository()
        RegisterOwnerUseCase(auth, FakeSessionRepository())(
            OwnerRegistration("ana@mail.com", "12345678", "Ana", "Gold", null, referralCode = " abc-234 ", acceptedTerms = true)
        )
        assertEquals("ABC234", auth.lastOwner?.referralCode)
        val bad = RegisterOwnerUseCase(FakeAuthRepository(), FakeSessionRepository())(
            OwnerRegistration("ana@mail.com", "12345678", "Ana", "Gold", null, referralCode = "AB", acceptedTerms = true)
        )
        assertEquals(AppResult.Failure(AuthFailure.Validation(setOf(FieldError.REFERRAL_CODE_INVALID))), bad)
        RegisterOwnerUseCase(
            auth,
            FakeSessionRepository()
        )(OwnerRegistration("ana@mail.com", "12345678", "Ana", "Gold", null, referralCode = "  ", acceptedTerms = true))
        assertEquals(null, auth.lastOwner?.referralCode)
    }

    @Test fun `registro de duenio sin telefono es valido`() = runTest {
        val auth = FakeAuthRepository()
        val r =
            RegisterOwnerUseCase(
                auth,
                FakeSessionRepository()
            )(OwnerRegistration("ana@mail.com", "12345678", "Ana", "Gold", null, acceptedTerms = true))
        assertEquals(AppResult.Success(Unit), r)
    }

    @Test fun `TERMS-1 el duenio que no acepta terminos y aviso de privacidad no se registra`() = runTest {
        val auth = FakeAuthRepository()
        val r = RegisterOwnerUseCase(auth, FakeSessionRepository())(
            OwnerRegistration("ana@mail.com", "12345678", "Ana", "Gold", null, acceptedTerms = false)
        )
        assertEquals(AppResult.Failure(AuthFailure.Validation(setOf(FieldError.TERMS_NOT_ACCEPTED))), r)
        assertTrue(auth.calls.isEmpty())
    }

    @Test fun `registro de cliente exige telefono`() = runTest {
        val auth = FakeAuthRepository()
        val r = RegisterClientUseCase(auth)(ClientRegistration("ana@mail.com", "12345678", "Ana", ""))
        assertEquals(AppResult.Failure(AuthFailure.Validation(setOf(FieldError.PHONE_INVALID))), r)
        assertTrue(auth.calls.isEmpty())
    }

    // ── Recuperar contraseña (A1) ─────────────────────────────────────────────
    @Test fun `recuperar contrasena valida el email`() = runTest {
        val auth = FakeAuthRepository()
        assertEquals(
            AppResult.Failure(AuthFailure.Validation(setOf(FieldError.EMAIL_INVALID))),
            SendPasswordResetUseCase(auth)("nada")
        )
        SendPasswordResetUseCase(auth)(" ana@mail.com ")
        assertEquals(listOf("reset:ana@mail.com"), auth.calls)
    }

    // ── Verificación de correo (A14) ─────────────────────────────────────────
    @Test fun `A14 reenviar correo de verificacion`() = runTest {
        val auth = FakeAuthRepository()
        assertEquals(AppResult.Success(Unit), com.barberia.feature.auth.domain.usecase.ResendVerificationEmailUseCase(auth)())
        assertEquals(listOf("resendVerification"), auth.calls)
    }

    @Test fun `A14 A15 comprobar si ya verifico recarga el usuario`() = runTest {
        val auth = FakeAuthRepository().apply { verified = true }
        assertEquals(AppResult.Success(true), com.barberia.feature.auth.domain.usecase.CheckEmailVerifiedUseCase(auth)())
        assertEquals(listOf("reloadUser"), auth.calls)
    }

    // ── Elegir modo (A4) ──────────────────────────────────────────────────────
    @Test fun `elegir un modo permitido lo guarda`() = runTest {
        val session = FakeSessionRepository(SessionState.SignedIn(user(StaffRole.OWNER)))
        assertEquals(AppResult.Success(Unit), SelectModeUseCase(session)(AppMode.CLIENT))
        assertEquals(AppMode.CLIENT, session.modeFlow.value)
    }

    @Test fun `no se puede elegir un modo que el usuario no tiene`() = runTest {
        val session = FakeSessionRepository(SessionState.SignedIn(user(StaffRole.BARBER)))
        assertEquals(AppResult.Failure(AuthFailure.ModeNotAllowed), SelectModeUseCase(session)(AppMode.OWNER))
        assertEquals(null, session.modeFlow.value)
    }

    @Test fun `sin sesion no se puede elegir modo`() = runTest {
        assertEquals(
            AppResult.Failure(AuthFailure.NotSignedIn),
            SelectModeUseCase(FakeSessionRepository())(AppMode.CLIENT)
        )
    }

    // ── Cerrar sesión (A5) ────────────────────────────────────────────────────
    @Test fun `cerrar sesion borra el modo antes de salir`() = runTest {
        val auth = FakeAuthRepository()
        val session = FakeSessionRepository(SessionState.SignedIn(user(StaffRole.OWNER)), AppMode.OWNER)
        SignOutUseCase(auth, session)()
        assertEquals(listOf("saveMode:null"), session.calls)
        assertEquals(listOf("signOut"), auth.calls)
    }

    // ── Destino observable (huecos 1 y 8) ─────────────────────────────────────
    @Test fun `el destino reacciona a la sesion y al modo sin repetir valores`() = runTest {
        val session = FakeSessionRepository(SessionState.Loading)
        val observe = ObserveSessionDestinationUseCase(session)

        assertEquals(null, observe().first())

        session.sessionFlow.value = SessionState.SignedIn(user(StaffRole.OWNER))
        assertEquals(SessionDestination.ModeSelection, observe().first())

        session.modeFlow.value = AppMode.OWNER
        assertEquals(SessionDestination.OwnerHome, observe().first())

        session.sessionFlow.value = SessionState.SignedOut
        assertEquals(SessionDestination.Login, observe().first())
    }

    @Test fun `el destino no emite duplicados`() = runTest {
        val session = FakeSessionRepository(SessionState.SignedOut)
        val observe = ObserveSessionDestinationUseCase(session)
        val values = mutableListOf<SessionDestination?>()
        backgroundScope.launch(kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler)) {
            observe().collect { values += it }
        }
        session.modeFlow.value = AppMode.CLIENT // sigue en Login
        assertEquals(listOf(SessionDestination.Login), values)
    }
}
