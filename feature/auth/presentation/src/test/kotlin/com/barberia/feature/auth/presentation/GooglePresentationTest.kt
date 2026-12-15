package com.barberia.feature.auth.presentation

import com.barberia.core.common.AppResult
import com.barberia.feature.auth.domain.model.AuthFailure
import com.barberia.feature.auth.domain.model.FieldError
import com.barberia.feature.auth.domain.model.SessionState
import com.barberia.feature.auth.domain.model.SignInMethod
import com.barberia.feature.auth.domain.repository.ProfileCompletion
import com.barberia.feature.auth.domain.testing.FakeAuthRepository
import com.barberia.feature.auth.domain.testing.FakeSessionRepository
import com.barberia.feature.auth.domain.testing.FakeUserDataEraser
import com.barberia.feature.auth.domain.testing.user
import com.barberia.feature.auth.domain.usecase.CompleteProfileUseCase
import com.barberia.feature.auth.domain.usecase.DeleteAccountUseCase
import com.barberia.feature.auth.domain.usecase.ObserveCurrentUserUseCase
import com.barberia.feature.auth.domain.usecase.ObservePendingProfileUseCase
import com.barberia.feature.auth.domain.usecase.SignInWithGoogleUseCase
import com.barberia.feature.auth.domain.usecase.SignOutUseCase
import com.barberia.feature.auth.presentation.account.DeleteAccountIntent
import com.barberia.feature.auth.presentation.account.DeleteAccountViewModel
import com.barberia.feature.auth.presentation.google.CompleteProfileIntent
import com.barberia.feature.auth.presentation.google.CompleteProfileViewModel
import com.barberia.feature.auth.presentation.google.GoogleSignInIntent
import com.barberia.feature.auth.presentation.google.GoogleSignInViewModel
import com.barberia.feature.auth.presentation.google.GoogleToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** N6: botón de Google, completar el registro y borrar la cuenta confirmando con Google. */
class GooglePresentationTest {
    @get:Rule val main = MainDispatcherRule()

    private val auth = FakeAuthRepository()

    // ── Botón "Continuar con Google" ──────────────────────────────────────────
    private fun google() = GoogleSignInViewModel(SignInWithGoogleUseCase(auth))

    @Test fun `con el token de Google inicia sesion`() {
        val vm = google()
        vm.onIntent(GoogleSignInIntent.Result(GoogleToken.Ok("tok")))
        assertEquals(listOf("google:tok"), auth.calls)
        assertFalse(vm.state.value.loading)
        assertNull(vm.state.value.failure)
    }

    @Test fun `si el usuario cierra la hoja de Google no pasa nada (ni error)`() {
        val vm = google()
        vm.onIntent(GoogleSignInIntent.Result(GoogleToken.Cancelled))
        assertEquals(emptyList<String>(), auth.calls)
        assertNull(vm.state.value.failure)
    }

    @Test fun `sin Google disponible lo dice (y queda el correo)`() {
        val vm = google()
        vm.onIntent(GoogleSignInIntent.Result(GoogleToken.Unavailable))
        assertEquals(AuthFailure.GoogleUnavailable, vm.state.value.failure)
    }

    @Test fun `si Firebase rechaza el token se muestra el error`() {
        auth.result = AppResult.Failure(AuthFailure.NoConnection)
        val vm = google()
        vm.onIntent(GoogleSignInIntent.Result(GoogleToken.Ok("tok")))
        assertEquals(AuthFailure.NoConnection, vm.state.value.failure)
    }

    // ── Completar el registro ─────────────────────────────────────────────────
    private val pending = FakeSessionRepository(SessionState.NeedsProfile("g1", "gina@gmail.com", "Gina Ruiz"))
    private fun complete() = CompleteProfileViewModel(
        ObservePendingProfileUseCase(pending),
        CompleteProfileUseCase(auth, pending),
        SignOutUseCase(auth, pending)
    )

    @Test fun `trae el nombre y el correo de Google`() {
        val s = complete().state.value
        assertEquals("Gina Ruiz", s.name)
        assertEquals("gina@gmail.com", s.email)
        assertFalse(s.isOwner)
    }

    @Test fun `WI-4 completar perfil corta el telefono a 10 digitos`() {
        val vm = complete()
        vm.onIntent(CompleteProfileIntent.PhoneChanged("55 1234 5678 0"))
        assertEquals("5512345678", vm.state.value.phone)
    }

    @Test fun `como cliente pide nombre y telefono`() {
        val vm = complete()
        vm.onIntent(CompleteProfileIntent.PhoneChanged("5512345678"))
        vm.onIntent(CompleteProfileIntent.Submit)
        assertEquals(ProfileCompletion.Client("Gina Ruiz", "5512345678"), auth.lastCompletion)
    }

    @Test fun `como duenio pide el nombre de la barberia`() {
        val vm = complete()
        vm.onIntent(CompleteProfileIntent.OwnerSelected(true))
        vm.onIntent(CompleteProfileIntent.Submit)
        // TERMS-1: también pide aceptar términos y aviso de privacidad
        assertEquals(setOf(FieldError.BUSINESS_NAME_REQUIRED, FieldError.TERMS_NOT_ACCEPTED), vm.state.value.fieldErrors)
        vm.onIntent(CompleteProfileIntent.BusinessNameChanged("Gold"))
        vm.onIntent(CompleteProfileIntent.TermsChanged(true))
        assertEquals(emptySet<FieldError>(), vm.state.value.fieldErrors)
        vm.onIntent(CompleteProfileIntent.Submit)
        assertEquals(ProfileCompletion.Owner("Gina Ruiz", "Gold", null, acceptedTerms = true), auth.lastCompletion)
    }

    @Test fun `puede salir sin completar (cierra la sesion de Google)`() {
        complete().onIntent(CompleteProfileIntent.Cancel)
        assertTrue("signOut" in auth.calls)
    }

    // ── Eliminar la cuenta ────────────────────────────────────────────────────
    private fun delete(method: SignInMethod): DeleteAccountViewModel {
        val session = FakeSessionRepository(SessionState.SignedIn(user().copy(signInMethod = method)))
        return DeleteAccountViewModel(ObserveCurrentUserUseCase(session), DeleteAccountUseCase(auth, session, FakeUserDataEraser()))
    }

    @Test fun `quien entro con Google confirma con Google`() {
        val vm = delete(SignInMethod.GOOGLE)
        assertTrue(vm.state.value.usesGoogle)
        vm.onIntent(DeleteAccountIntent.UnderstoodToggled)
        vm.onIntent(DeleteAccountIntent.GoogleConfirmed(GoogleToken.Ok("tok")))
        assertEquals(listOf("reauthGoogle:tok", "deleteAccount"), auth.calls)
    }

    @Test fun `sin marcar que entiende no borra aunque Google confirme`() {
        val vm = delete(SignInMethod.GOOGLE)
        vm.onIntent(DeleteAccountIntent.GoogleConfirmed(GoogleToken.Ok("tok")))
        assertEquals(emptyList<String>(), auth.calls)
    }

    @Test fun `si cierra la hoja de Google no borra`() {
        val vm = delete(SignInMethod.GOOGLE)
        vm.onIntent(DeleteAccountIntent.UnderstoodToggled)
        vm.onIntent(DeleteAccountIntent.GoogleConfirmed(GoogleToken.Cancelled))
        assertEquals(emptyList<String>(), auth.calls)
        assertFalse(vm.state.value.deleting)
    }

    @Test fun `quien entro con correo no ve la opcion de Google`() = assertFalse(delete(SignInMethod.PASSWORD).state.value.usesGoogle)
}
