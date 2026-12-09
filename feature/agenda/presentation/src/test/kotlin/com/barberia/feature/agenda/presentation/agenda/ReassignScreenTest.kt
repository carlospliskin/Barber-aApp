package com.barberia.feature.agenda.presentation.agenda

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.core.uitesting.assertAccessible
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.catalog.domain.model.Barber
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.model.TimeRange
import com.barberia.feature.catalog.domain.model.WeeklySchedule
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** MOV-2: barbero enfermo: con un barbero filtrado, el dueño pasa sus citas a otro y ve cuáles no cupieron. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class ReassignScreenTest {
    @get:Rule val compose = createComposeRule()

    private val day = LocalDate.of(2026, 12, 14) // lunes
    private val now = Instant.parse("2026-12-14T15:00:00Z") // 9:00 CDMX
    private val week = WeeklySchedule(mapOf(DayOfWeek.MONDAY to listOf(TimeRange.of("10:00", "18:00"))))

    private fun appt(id: String, start: Int) = Appointment(
        id, "t1", "u-$id", "Cliente $id", "b1", "Luis", "s1", "Corte", Money(20_000), day, start, start + 30,
        AppointmentStatus.BOOKED, day.atTime(start / 60, start % 60).atZone(java.time.ZoneId.of("America/Mexico_City")).toInstant()
    )

    private fun state() = AgendaState(
        tenantId = "t1",
        canFilter = true,
        barberFilter = "b1",
        barbers = listOf(Barber("b1", "Luis", schedule = week), Barber("b2", "Pepe", schedule = week)),
        date = day,
        today = day,
        appointments = listOf(appt("a1", 630), appt("a2", 720)),
        now = now
    )

    @Test fun `el duenio ve pasar sus citas y elige a quien`() {
        val sent = mutableListOf<AgendaIntent>()
        compose.setContent { BarberTheme { AgendaScreen(state(), { sent += it }, onBack = {}) } }
        compose.onNodeWithText("Pasar sus citas a otro barbero").performClick()
        assertEquals(AgendaIntent.OpenReassign, sent.last())
        compose.assertAccessible()
    }

    @Test fun `el dialogo ofrece a los barberos que trabajan ese dia`() {
        val sent = mutableListOf<AgendaIntent>()
        compose.setContent { BarberTheme { AgendaScreen(state().copy(reassignOpen = true), { sent += it }, onBack = {}) } }
        compose.onNode(hasText("Pepe") and hasAnyAncestor(androidx.compose.ui.test.isDialog())).performClick()
        assertEquals(AgendaIntent.ReassignTo("b2"), sent.last())
    }

    @Test fun `el resultado dice cuantas se pasaron y cuales no cupieron`() {
        val r = ReassignResult("Pepe", 1, listOf(appt("a2", 720)))
        compose.setContent { BarberTheme { AgendaScreen(state().copy(reassignResult = r), {}, onBack = {}) } }
        compose.onNodeWithText("Se pasó 1 cita a Pepe", substring = true).assertExists()
        compose.onNodeWithText("No cupo con Pepe: 12:00 Cliente a2", substring = true).assertExists()
    }

    @Test fun `la que se movio dice Movida y no Cancelada`() {
        val gone = appt("a0", 600).copy(status = AppointmentStatus.CANCELLED, movedTo = "a9")
        compose.setContent { BarberTheme { AgendaScreen(state().copy(appointments = listOf(gone)), {}, onBack = {}) } }
        compose.onNodeWithText("Movida").assertExists()
        compose.onNodeWithText("Cancelada").assertDoesNotExist()
    }
}
