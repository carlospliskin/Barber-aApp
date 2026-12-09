package com.barberia.feature.agenda.presentation.agenda

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.core.uitesting.assertAccessible
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.catalog.domain.model.Money
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** R-2: en tableta (≥ 840 dp, «Expanded») la agenda va en dos paneles: lista a la izquierda, detalle a la derecha. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h800dp-xhdpi")
class AgendaTwoPaneTest {
    @get:Rule val compose = createComposeRule()

    private val day = LocalDate.of(2026, 12, 14)
    private val now = Instant.parse("2026-12-14T16:40:00Z") // 10:40 CDMX

    private fun appt(id: String, start: Int) = Appointment(
        id, "t1", "u-$id", "Cliente $id", "b1", "Luis", "s1", "Corte", Money(20_000), day, start, start + 30,
        AppointmentStatus.BOOKED, day.atTime(start / 60, start % 60).atZone(java.time.ZoneId.of("America/Mexico_City")).toInstant()
    )

    private fun state(selected: String? = null) = AgendaState(
        tenantId = "t1",
        shopName = "Gold",
        date = day,
        today = day,
        appointments = listOf(appt("a1", 630), appt("a2", 720)),
        now = now,
        selectedId = selected
    )

    private val inDetail = hasAnyAncestor(hasTestTag("agenda-detail"))
    private val inList = hasAnyAncestor(hasTestTag("agenda-list"))

    @Test fun `el detalle muestra la elegida con sus acciones y la lista solo una linea por cita`() {
        compose.setContent { BarberTheme { AgendaScreen(state(selected = "a2"), {}, onBack = {}) } }
        compose.onNodeWithTag("agenda-detail").assertIsDisplayed()
        compose.onNode(hasText("Cliente a2") and inDetail).assertIsDisplayed()
        // Las acciones (cobrar, cancelar…) solo en el detalle: una vez, no una por cita.
        compose.onAllNodes(hasText("Cancelar cita")).assertCountEquals(1)
        compose.onAllNodes(hasText("Cancelar cita") and inDetail).assertCountEquals(1)
        compose.onAllNodes(hasText("Atendida")).assertCountEquals(0)
        compose.onAllNodes(hasText("Cliente a1") and inList).assertCountEquals(1)
        compose.assertAccessible()
    }

    @Test fun `tocar una cita de la lista la elige`() {
        val sent = mutableListOf<AgendaIntent>()
        compose.setContent { BarberTheme { AgendaScreen(state(), { sent += it }, onBack = {}) } }
        compose.onNode(hasText("Cliente a2") and inList).performClick()
        assertEquals(AgendaIntent.Select("a2"), sent.last())
    }

    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    @Test
    fun `en telefono sigue una sola columna con las tarjetas completas`() {
        compose.setContent { BarberTheme { AgendaScreen(state(), {}, onBack = {}) } }
        compose.onAllNodesWithTag("agenda-detail").assertCountEquals(0)
        // Cada cita con su tarjeta completa: la de las 10:30 ya empezó (atendida / no vino), la de las 12:00 se cancela.
        compose.onAllNodes(hasText("Cancelar cita")).assertCountEquals(1)
        compose.onAllNodes(hasText("Atendida")).assertCountEquals(1)
    }
}
