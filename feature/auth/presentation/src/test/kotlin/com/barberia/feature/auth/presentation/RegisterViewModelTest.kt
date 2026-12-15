package com.barberia.feature.auth.presentation

import com.barberia.feature.auth.domain.model.FieldError
import com.barberia.feature.auth.domain.repository.ClientRegistration
import com.barberia.feature.auth.domain.repository.OwnerRegistration
import com.barberia.feature.auth.domain.testing.FakeAuthRepository
import com.barberia.feature.auth.domain.testing.FakeSessionRepository
import com.barberia.feature.auth.domain.usecase.RegisterClientUseCase
import com.barberia.feature.auth.domain.usecase.RegisterOwnerUseCase
import com.barberia.feature.auth.presentation.register.AccountType
import com.barberia.feature.auth.presentation.register.RegisterIntent
import com.barberia.feature.auth.presentation.register.RegisterViewModel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RegisterViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val auth = FakeAuthRepository()
    private fun vm() = RegisterViewModel(RegisterOwnerUseCase(auth, FakeSessionRepository()), RegisterClientUseCase(auth))

    private fun RegisterViewModel.fill(type: AccountType) {
        onIntent(RegisterIntent.TypeChanged(type))
        onIntent(RegisterIntent.EmailChanged("ana@mail.com"))
        onIntent(RegisterIntent.PasswordChanged("12345678"))
        onIntent(RegisterIntent.NameChanged("Ana"))
        onIntent(RegisterIntent.PhoneChanged("5512345678"))
        if (type == AccountType.OWNER) onIntent(RegisterIntent.TermsChanged(true)) // TERMS-1
    }

    @Test fun `WI-4 el telefono queda en 10 digitos`() {
        val vm = vm()
        vm.onIntent(RegisterIntent.PhoneChanged("+52 55 1234 5678"))
        assertEquals("5255123456", vm.state.value.phone)
    }

    @Test fun `cliente registra con sus datos`() = runTest {
        val vm = vm()
        vm.fill(AccountType.CLIENT)
        vm.onIntent(RegisterIntent.Submit)
        assertEquals(ClientRegistration("ana@mail.com", "12345678", "Ana", "5512345678"), auth.lastClient)
    }

    @Test fun `duenio registra la barberia`() = runTest {
        val vm = vm()
        vm.fill(AccountType.OWNER)
        vm.onIntent(RegisterIntent.BusinessNameChanged("Barber Gold"))
        vm.onIntent(RegisterIntent.Submit)
        assertEquals(
            OwnerRegistration("ana@mail.com", "12345678", "Ana", "Barber Gold", "5512345678", acceptedTerms = true),
            auth.lastOwner
        )
    }

    @Test fun `REF-1 el duenio escribe el codigo de quien lo recomendo`() = runTest {
        val vm = vm()
        vm.fill(AccountType.OWNER)
        vm.onIntent(RegisterIntent.BusinessNameChanged("Barber Gold"))
        vm.onIntent(RegisterIntent.ReferralCodeChanged("abc234"))
        vm.onIntent(RegisterIntent.Submit)
        assertEquals("ABC234", auth.lastOwner?.referralCode)
    }

    @Test fun `duenio sin nombre de barberia marca ese campo y no envia`() = runTest {
        val vm = vm()
        vm.fill(AccountType.OWNER)
        vm.onIntent(RegisterIntent.Submit)
        assertEquals(setOf(FieldError.BUSINESS_NAME_REQUIRED), vm.state.value.fieldErrors)
        assertTrue(auth.calls.isEmpty())
    }

    @Test fun `TERMS-1 el duenio que no marca terminos y aviso ve el error y no se envia`() = runTest {
        val vm = vm()
        vm.fill(AccountType.OWNER)
        vm.onIntent(RegisterIntent.BusinessNameChanged("Barber Gold"))
        vm.onIntent(RegisterIntent.TermsChanged(false))
        vm.onIntent(RegisterIntent.Submit)
        assertEquals(setOf(FieldError.TERMS_NOT_ACCEPTED), vm.state.value.fieldErrors)
        assertTrue(auth.calls.isEmpty())
        // al marcarla se quita el error
        vm.onIntent(RegisterIntent.TermsChanged(true))
        assertEquals(emptySet<FieldError>(), vm.state.value.fieldErrors)
    }

    @Test fun `TERMS-1 el cliente no tiene que marcar la casilla del duenio`() = runTest {
        val vm = vm()
        vm.fill(AccountType.OWNER)
        vm.onIntent(RegisterIntent.TermsChanged(false))
        vm.onIntent(RegisterIntent.Submit)
        vm.onIntent(RegisterIntent.TypeChanged(AccountType.CLIENT))
        assertEquals(emptySet<FieldError>(), vm.state.value.fieldErrors)
    }

    @Test fun `cambiar a cliente quita el error de barberia`() = runTest {
        val vm = vm()
        vm.fill(AccountType.OWNER)
        vm.onIntent(RegisterIntent.Submit)
        vm.onIntent(RegisterIntent.TypeChanged(AccountType.CLIENT))
        assertEquals(emptySet<FieldError>(), vm.state.value.fieldErrors)
    }
}
