package com.barberia.feature.auth.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.auth.domain.model.AuthFailure
import com.barberia.feature.auth.domain.model.FieldError
import com.barberia.feature.auth.domain.model.SessionDestination
import com.barberia.feature.auth.domain.model.SessionState
import com.barberia.feature.auth.domain.model.SignInMethod
import com.barberia.feature.auth.domain.model.resolveDestination
import com.barberia.feature.auth.domain.repository.ProfileCompletion
import com.barberia.feature.auth.domain.testing.FakeAuthRepository
import com.barberia.feature.auth.domain.testing.FakeSessionRepository
import com.barberia.feature.auth.domain.testing.FakeUserDataEraser
import com.barberia.feature.auth.domain.testing.user
import com.barberia.feature.auth.domain.usecase.CompleteProfileUseCase
import com.barberia.feature.auth.domain.usecase.DeleteAccountUseCase
import com.barberia.feature.auth.domain.usecase.ReauthProof
import com.barberia.feature.auth.domain.usecase.SignInWithGoogleUseCase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** N6: registrarse e iniciar sesión con Google (además del correo). */
class GoogleSignInTest {
    private val auth = FakeAuthRepository()
    private val session = FakeSessionRepository()

    // ── Sesión ────────────────────────────────────────────────────────────────
    @Test fun `con sesion pero sin perfil (primera vez con Google) va a completar el registro`() = assertEquals(
        SessionDestination.CompleteProfile,
        resolveDestination(SessionState.NeedsProfile("g-1", "gina@gmail.com", "Gina Ruiz"), null)
    )

    // ── Iniciar ───────────────────────────────────────────────────────────────
    @Test fun `con el token de Google inicia sesion`() = runTest {
        assertEquals(AppResult.Success(Unit), SignInWithGoogleUseCase(auth)("token-abc"))
        assertEquals(listOf("google:token-abc"), auth.calls)
    }

    @Test fun `sin token (Google no respondio) no llama al repositorio`() = runTest {
        assertEquals(AppResult.Failure(AuthFailure.GoogleUnavailable), SignInWithGoogleUseCase(auth)(" "))
        assertEquals(emptyList<String>(), auth.calls)
    }

    // ── Completar el registro ─────────────────────────────────────────────────
    @Test fun `el cliente completa con nombre y telefono (limpios)`() = runTest {
        val r = CompleteProfileUseCase(auth, session)(ProfileCompletion.Client(name = "  Gina ", phone = "55 1234 5678"))
        assertEquals(AppResult.Success(Unit), r)
        assertEquals(ProfileCompletion.Client("Gina", "5512345678"), auth.lastCompletion)
    }

    @Test fun `el cliente sin telefono valido no pasa`() = runTest {
        val r = CompleteProfileUseCase(auth, session)(ProfileCompletion.Client(name = "", phone = "12"))
        assertEquals(AppResult.Failure(AuthFailure.Validation(setOf(FieldError.NAME_REQUIRED, FieldError.PHONE_INVALID))), r)
        assertEquals(null, auth.lastCompletion)
    }

    @Test fun `el duenio completa con su nombre y el de la barberia (telefono opcional)`() = runTest {
        val r =
            CompleteProfileUseCase(
                auth,
                session
            )(ProfileCompletion.Owner(ownerName = "Gina", businessName = " Gold ", phone = " ", acceptedTerms = true))
        assertEquals(AppResult.Success(Unit), r)
        assertEquals(ProfileCompletion.Owner("Gina", "Gold", null, acceptedTerms = true), auth.lastCompletion)
    }

    @Test fun `el duenio recien registrado entra directo como duenio (no le vuelve a preguntar)`() = runTest {
        CompleteProfileUseCase(
            auth,
            session
        )(ProfileCompletion.Owner(ownerName = "Gina", businessName = "Gold", phone = null, acceptedTerms = true))
        assertEquals(listOf("saveMode:OWNER"), session.calls)
    }

    @Test fun `el cliente no guarda modo (no tiene a donde elegir)`() = runTest {
        CompleteProfileUseCase(auth, session)(ProfileCompletion.Client(name = "Gina", phone = "5512345678"))
        assertEquals(emptyList<String>(), session.calls)
    }

    @Test fun `TERMS-1 el duenio que entra con Google tambien acepta terminos y aviso de privacidad`() = runTest {
        val r = CompleteProfileUseCase(auth, session)(
            ProfileCompletion.Owner(ownerName = "Gina", businessName = "Gold", phone = null, acceptedTerms = false)
        )
        assertEquals(AppResult.Failure(AuthFailure.Validation(setOf(FieldError.TERMS_NOT_ACCEPTED))), r)
        assertEquals(null, auth.lastCompletion)
    }

    @Test fun `el duenio sin nombre de barberia no pasa`() = runTest {
        val r =
            CompleteProfileUseCase(
                auth,
                session
            )(ProfileCompletion.Owner(ownerName = "Gina", businessName = "", phone = null, acceptedTerms = true))
        assertEquals(AppResult.Failure(AuthFailure.Validation(setOf(FieldError.BUSINESS_NAME_REQUIRED))), r)
        assertEquals(emptyList<String>(), session.calls)
    }

    // ── Eliminar la cuenta ────────────────────────────────────────────────────
    @Test fun `quien entro con Google confirma con Google, no con contrasenia`() = runTest {
        val session = FakeSessionRepository(SessionState.SignedIn(user().copy(signInMethod = SignInMethod.GOOGLE)))
        val delete = DeleteAccountUseCase(auth, session, FakeUserDataEraser())
        assertEquals(AppResult.Failure(AuthFailure.WrongReauth), delete(ReauthProof.Password("secreto1")))
        assertEquals(AppResult.Success(Unit), delete(ReauthProof.Google("token-xyz")))
        assertEquals(listOf("reauthGoogle:token-xyz", "deleteAccount"), auth.calls)
    }

    @Test fun `quien entro con correo sigue confirmando con su contrasenia`() = runTest {
        val session = FakeSessionRepository(SessionState.SignedIn(user()))
        val delete = DeleteAccountUseCase(auth, session, FakeUserDataEraser())
        assertEquals(AppResult.Failure(AuthFailure.WrongReauth), delete(ReauthProof.Google("token-xyz")))
        assertEquals(AppResult.Success(Unit), delete(ReauthProof.Password("secreto1")))
    }
}
