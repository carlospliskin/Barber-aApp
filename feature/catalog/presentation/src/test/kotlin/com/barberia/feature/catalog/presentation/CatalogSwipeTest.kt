package com.barberia.feature.catalog.presentation

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.model.Service
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** SWP-1: deslizar un servicio lo apaga; los apagados bajan a «Ver apagados» y ahí se encienden igual. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-xxhdpi")
class CatalogSwipeTest {
    @get:Rule val compose = createComposeRule()

    private val intents = mutableListOf<CatalogIntent>()
    private fun text(id: Int, vararg args: Any) = RuntimeEnvironment.getApplication().getString(id, *args)
    private val catalog = Catalog(
        listOf(Service("s1", "Corte", 30, Money(15_000)), Service("s2", "Cejas", 10, Money(5_000), active = false)),
        emptyList(),
        1
    )

    @Test fun `deslizar apaga el servicio y los apagados se ven aparte`() {
        compose.setContent { BarberTheme { CatalogScreen(CatalogState(canEdit = true, catalog = catalog), { intents += it }, {}) } }
        compose.onNodeWithText("Cejas").assertDoesNotExist() // apagado: plegado
        compose.onNodeWithText("Corte").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertTrue(CatalogIntent.SetServiceActive("s1", false) in intents)
        compose.onNodeWithText(text(R.string.catalog_off_show, 1)).performClick()
        compose.onNodeWithText("Cejas").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertTrue(CatalogIntent.SetServiceActive("s2", true) in intents)
    }
}
