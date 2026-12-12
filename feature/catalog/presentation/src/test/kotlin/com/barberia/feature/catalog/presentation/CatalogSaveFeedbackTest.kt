package com.barberia.feature.catalog.presentation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.feature.catalog.domain.model.CatalogFailure
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * LOAD-1: al guardar un servicio se ve el loader; si falla (sin red), el error sale en un modal ENCIMA del
 * formulario. Antes era un aviso abajo de la pantalla, tapado por el formulario: «no sé qué pasó».
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-xxhdpi")
class CatalogSaveFeedbackTest {
    @get:Rule val compose = createComposeRule()

    private val intents = mutableListOf<CatalogIntent>()
    private fun text(id: Int) = RuntimeEnvironment.getApplication().getString(id)
    private val form = CatalogDialog.ServiceForm(name = "Corte", price = "150")

    @Test fun `guardando se ve el loader`() {
        compose.setContent {
            BarberTheme { CatalogScreen(CatalogState(canEdit = true, dialog = form, isSaving = true), { intents += it }, {}) }
        }
        compose.onNodeWithText(text(com.barberia.core.designsystem.components.R.string.ds_saving)).assertIsDisplayed()
    }

    @Test fun `si no se pudo guardar el error sale en un modal encima del formulario`() {
        compose.setContent {
            BarberTheme {
                CatalogScreen(CatalogState(canEdit = true, dialog = form, failure = CatalogFailure.NoConnection), { intents += it }, {})
            }
        }
        compose.onNodeWithText(text(R.string.catalog_failure_connection)).assertIsDisplayed()
        compose.onNodeWithText(text(com.barberia.core.designsystem.components.R.string.ds_error_ok)).performClick()
        assertTrue(CatalogIntent.DismissFailure in intents)
    }

    @Test fun `NAV-2 como pestaña del inicio no lleva flecha de regreso (la barra de abajo se queda)`() {
        compose.setContent { BarberTheme { CatalogScreen(CatalogState(canEdit = true), { intents += it }, onBack = null) } }
        compose.onNodeWithContentDescription(text(com.barberia.core.designsystem.components.R.string.ds_back)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.catalog_title)).assertIsDisplayed()
    }

    @Test fun `abierta desde una tarjeta sí lleva flecha`() {
        compose.setContent { BarberTheme { CatalogScreen(CatalogState(canEdit = true), { intents += it }, onBack = {}) } }
        compose.onNodeWithContentDescription(text(com.barberia.core.designsystem.components.R.string.ds_back)).assertIsDisplayed()
    }
}
