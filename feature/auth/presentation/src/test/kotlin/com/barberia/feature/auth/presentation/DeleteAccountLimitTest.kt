package com.barberia.feature.auth.presentation

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.feature.auth.domain.model.AuthFailure
import com.barberia.feature.auth.presentation.account.DeleteAccountScreen
import com.barberia.feature.auth.presentation.account.DeleteAccountState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A7-d-b: al llegar al límite diario de borrados se dice cuánto se alcanzó a borrar esta vez. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class DeleteAccountLimitTest {
    @get:Rule val compose = createComposeRule()

    private fun show(f: AuthFailure) = compose.setContent {
        BarberTheme { DeleteAccountScreen(DeleteAccountState(isOwner = true, failure = f), onIntent = {}, onBack = {}) }
    }

    @Test fun `A7-d-b dice cuantos registros se borraron`() {
        show(AuthFailure.DailyLimit(erased = 400))
        compose.onNodeWithText("Esta vez se borraron 400 registros", substring = true).assertExists()
    }

    @Test fun `sin conteo queda el mensaje de siempre`() {
        show(AuthFailure.DailyLimit())
        compose.onNodeWithText("Hoy ya se borró todo lo que permite el plan gratuito", substring = true).assertExists()
    }
}
