package com.barberia.feature.catalog.presentation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.core.uitesting.assertAccessible
import com.barberia.feature.catalog.domain.model.Barber
import com.barberia.feature.catalog.domain.model.TimeOff
import com.barberia.feature.catalog.domain.model.TimeRange
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * CAT-1: la tarjeta de cada barbero en un teléfono angosto. Antes los botones de la derecha aplastaban el nombre,
 * el horario y los días libres en una columna y se partían palabra por palabra.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-xxhdpi")
class BarberCardTest {
    @get:Rule val compose = createComposeRule()

    private val intents = mutableListOf<CatalogIntent>()
    private fun text(id: Int) = RuntimeEnvironment.getApplication().getString(id)
    private val thursday = TimeOff(LocalDate.of(2026, 12, 10))
    private val pepe = Barber(
        "b2",
        "Pepe",
        timeOff = listOf(thursday, TimeOff(LocalDate.of(2026, 12, 11), TimeRange(14 * 60, 20 * 60)))
    )

    private fun show(barber: Barber = pepe, canEdit: Boolean = true) = compose.setContent {
        BarberTheme { BarberCard(barber, canEdit, onIntent = { intents += it }) }
    }

    @Test fun `el horario y los dias libres usan el ancho de la tarjeta, no una columna angosta`() {
        show()
        // Sin árbol fusionado: la tarjeta es tocable y junta los textos en un solo nodo.
        fun height(t: String) = compose.onNodeWithText(t, useUnmergedTree = true).assertIsDisplayed().getBoundsInRoot()
            .let { it.bottom - it.top }
        // Antes se partía palabra por palabra (5 renglones); ahora cabe en 1 o 2.
        assertTrue(
            "el horario quedó aplastado: ${height(text(R.string.catalog_no_schedule))}",
            height(text(R.string.catalog_no_schedule)) < 40.dp
        )
        assertTrue("el día libre quedó aplastado", height("Libre jue 10 dic") < 40.dp)
        assertTrue("el rango quedó aplastado", height("Libre vie 11 dic · 2:00 p.m.–8:00 p.m.") < 40.dp)
        assertTrue("quitar acceso quedó aplastado", height(text(R.string.catalog_revoke)) < 40.dp)
    }

    @Test fun `TXT-1 cada parte dice para que sirve`() {
        show()
        val app = RuntimeEnvironment.getApplication()
        // Sin horario: dice qué falta y qué tocar.
        compose.onNodeWithText(text(R.string.catalog_no_schedule), useUnmergedTree = true).assertIsDisplayed()
        assertTrue(text(R.string.catalog_no_schedule).contains(text(R.string.catalog_schedule)))
        // Los días libres llevan título y cada ficha dice «Libre».
        compose.onNodeWithText(text(R.string.catalog_time_off_title), useUnmergedTree = true).assertIsDisplayed()
        // «Darle la app» explica para qué.
        compose.onNodeWithText(app.getString(R.string.catalog_invite_why, "Pepe"), useUnmergedTree = true).assertIsDisplayed()
        // El interruptor dice qué es.
        compose.onNodeWithText(text(R.string.catalog_barber_active), useUnmergedTree = true).assertIsDisplayed()
    }

    @Test fun `cada accion manda su intent`() {
        show()
        compose.onNodeWithText(text(R.string.catalog_schedule)).performClick()
        compose.onNodeWithText("+ " + text(R.string.catalog_time_off)).performClick()
        compose.onNodeWithText(text(R.string.catalog_invite)).performClick()
        compose.onNodeWithContentDescription(
            RuntimeEnvironment.getApplication().getString(R.string.catalog_time_off_remove_cd, "jue 10 dic")
        ).performClick()
        compose.onNodeWithText(text(R.string.catalog_revoke)).performClick()
        assertEquals(
            listOf(
                CatalogIntent.OpenSchedule("b2"),
                CatalogIntent.OpenTimeOff("b2"),
                CatalogIntent.InviteBarber("b2"),
                CatalogIntent.RemoveTimeOff("b2", thursday),
                CatalogIntent.OpenRevokeAccess("b2")
            ),
            intents
        )
    }

    @Test fun `un barbero desactivado lo dice y no ofrece dia libre ni invitar`() {
        show(pepe.copy(active = false))
        compose.onNodeWithText(text(R.string.catalog_barber_inactive)).assertIsDisplayed()
        assertTrue(compose.onAllNodesWithTextCount("+ " + text(R.string.catalog_time_off)) == 0)
        assertTrue(compose.onAllNodesWithTextCount(text(R.string.catalog_invite)) == 0)
    }

    @Test fun `es accesible (tamanos de toque y descripciones)`() {
        show()
        compose.assertAccessible()
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTextCount(t: String) =
        onAllNodes(androidx.compose.ui.test.hasText(t)).fetchSemanticsNodes().size
}
