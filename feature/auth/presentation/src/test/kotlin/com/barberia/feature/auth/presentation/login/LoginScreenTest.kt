package com.barberia.feature.auth.presentation.login

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.barberia.core.common.AppResult
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.core.uitesting.assertAccessible
import com.barberia.feature.auth.domain.model.AuthFailure
import com.barberia.feature.auth.domain.session.SessionExpiry
import com.barberia.feature.auth.domain.session.SessionValidity
import com.barberia.feature.auth.domain.testing.FakeAuthRepository
import com.barberia.feature.auth.domain.testing.FakeSessionRepository
import com.barberia.feature.auth.domain.usecase.SendPasswordResetUseCase
import com.barberia.feature.auth.domain.usecase.SignInUseCase
import com.barberia.feature.auth.domain.usecase.SignOutUseCase
import com.barberia.feature.auth.presentation.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Q4: el formulario de entrar, dibujado de verdad (Robolectric), con el ViewModel real y Auth falso.
 * Sin MainDispatcherRule: el ViewModel corre en el hilo principal de Robolectric, que la regla de Compose espera.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class LoginScreenTest {
    @get:Rule val compose = createComposeRule()

    private val auth = FakeAuthRepository()
    private var validity = SessionValidity.VALID
    private val expiry = SessionExpiry({ validity }, SignOutUseCase(auth, FakeSessionRepository()))
    private val vm =
        LoginViewModel(
            SignInUseCase(auth),
            SendPasswordResetUseCase(auth),
            expiry,
            com.barberia.feature.auth.domain.testing.FakeLastEmailStore()
        )

    private fun text(id: Int) = RuntimeEnvironment.getApplication().getString(id)

    private fun show() = compose.setContent {
        BarberTheme {
            val state by vm.state.collectAsState()
            LoginScreen(state, vm::onIntent)
        }
    }

    @Test fun `SES-1 si la sesión murió, el inicio de sesión lo dice y Entendido lo cierra`() {
        validity = SessionValidity.DEAD
        kotlinx.coroutines.runBlocking { expiry.verify() }
        show()
        compose.onNodeWithText(text(R.string.auth_session_expired_title)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.auth_session_expired_body)).assertIsDisplayed()
        compose.onNodeWithText(text(com.barberia.core.designsystem.components.R.string.ds_error_ok)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.auth_session_expired_title)).assertDoesNotExist()
        assertEquals(false, expiry.expired.value)
    }

    @Test fun `escribir y tocar entrar manda el correo a Auth`() {
        show()
        compose.onNodeWithText(text(R.string.auth_email)).performTextInput("ana@mail.com")
        compose.onNodeWithText(text(R.string.auth_password)).performTextInput("secreto1")
        compose.onNodeWithText(text(R.string.auth_sign_in)).performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(listOf("signIn:ana@mail.com"), auth.calls)
    }

    @Test fun `un correo mal escrito muestra el error en el campo y no llama a Auth`() {
        show()
        compose.onNodeWithText(text(R.string.auth_email)).performTextInput("ana@")
        compose.onNodeWithText(text(R.string.auth_password)).performTextInput("secreto1")
        compose.onNodeWithText(text(R.string.auth_sign_in)).performScrollTo().performClick()
        compose.onNodeWithText(text(R.string.auth_error_email)).assertIsDisplayed()
        assertEquals(emptyList<String>(), auth.calls)
    }

    @Test fun `credenciales malas se dicen en pantalla`() {
        auth.result = AppResult.Failure(AuthFailure.InvalidCredentials)
        show()
        compose.onNodeWithText(text(R.string.auth_email)).performTextInput("ana@mail.com")
        compose.onNodeWithText(text(R.string.auth_password)).performTextInput("mala1234")
        compose.onNodeWithText(text(R.string.auth_sign_in)).performScrollTo().performClick()
        compose.onNodeWithText(text(R.string.auth_error_credentials)).assertIsDisplayed()
    }

    @Test fun `NET-1 sin conexion el error sale en un modal que se cierra con Entendido`() {
        auth.result = AppResult.Failure(AuthFailure.NoConnection)
        show()
        compose.onNodeWithText(text(R.string.auth_email)).performTextInput("ana@mail.com")
        compose.onNodeWithText(text(R.string.auth_password)).performTextInput("secreto1")
        compose.onNodeWithText(text(R.string.auth_sign_in)).performScrollTo().performClick()
        compose.onNodeWithText(text(R.string.auth_error_no_connection)).assertIsDisplayed()
        compose.onNodeWithText(text(com.barberia.core.designsystem.components.R.string.ds_error_ok)).performClick()
        compose.onNodeWithText(text(R.string.auth_error_no_connection)).assertDoesNotExist()
    }

    @Test fun `Q5 todo lo que se toca tiene nombre y tamano suficiente`() {
        show()
        compose.assertAccessible()
    }

    @Test fun `BIO-2 con una cuenta para huella se ve el boton arriba y tocarlo pide entrar`() {
        var tapped = false
        compose.setContent {
            BarberTheme {
                val state by vm.state.collectAsState()
                LoginScreen(
                    state,
                    vm::onIntent,
                    quick = QuickAccount(
                        "ana@mail.com",
                        com.barberia.feature.auth.domain.model.SignInMethod.PASSWORD
                    ),
                    onQuick = {
                        tapped =
                            true
                    }
                )
            }
        }
        compose.onNodeWithText("Entrar con huella").assertIsDisplayed()
        compose.onNodeWithText("ana@mail.com", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Entrar con huella").performClick()
        assertEquals(true, tapped)
        // Con huella no se ven correo, contraseña ni Google: quedan detrás de «Entrar con otra cuenta».
        compose.onNodeWithText("Email").assertDoesNotExist()
        compose.onNodeWithText("Contraseña").assertDoesNotExist()
        compose.onNodeWithText("Iniciar sesión").assertDoesNotExist()
        compose.assertAccessible()
        vm.onIntent(LoginIntent.EmailChanged("ana@mail.com")) // la de la huella, ya escrita
        compose.waitForIdle()
        compose.onNodeWithText("Entrar con otra cuenta").performClick()
        compose.onNodeWithText("Email").assertIsDisplayed()
        compose.onNodeWithText("Entrar con otra cuenta").assertDoesNotExist()
        assertEquals("", vm.state.value.email) // otra cuenta: el correo empieza vacío
    }

    @Test fun `BIO-2 si la huella del telefono cambio se avisa y ya no sale el boton`() {
        compose.setContent {
            BarberTheme {
                val state by vm.state.collectAsState()
                LoginScreen(state, vm::onIntent, quick = null, quickReset = true)
            }
        }
        compose.onNodeWithText("Entrar con huella").assertDoesNotExist()
        compose.onNodeWithText("Cambiaron las huellas de este teléfono", substring = true).assertIsDisplayed()
    }
}
