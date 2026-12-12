package com.barberia.feature.agenda.presentation.agenda

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.core.uitesting.assertAccessible
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.catalog.domain.model.Barber
import com.barberia.feature.catalog.domain.model.Money
import java.time.Instant
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Q5: la agenda del dueño (filtro, días, citas con todas sus acciones) se puede usar con TalkBack y el dedo. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class AgendaScreenTest {
    @get:Rule val compose = createComposeRule()

    private val day = LocalDate.of(2026, 12, 14)
    private val started = Instant.parse("2026-12-14T16:30:00Z")

    private fun appt(id: String, start: Int, status: AppointmentStatus, uid: String?, phone: String? = null) = Appointment(
        id, "t1", uid, "Cliente $id", "b1", "Luis", "s1", "Corte", Money(20_000), day, start, start + 30, status,
        started, clientPhone = phone
    )

    @Test fun `Q5 todo lo que se toca tiene nombre y tamano suficiente`() {
        val state = AgendaState(
            tenantId = "t1",
            shopName = "Gold",
            canFilter = true,
            barbers = listOf(Barber("b1", "Luis"), Barber("b2", "Pepe")),
            date = day,
            today = day,
            appointments = listOf(
                appt("a1", 630, AppointmentStatus.BOOKED, "u1"),
                appt("a2", 690, AppointmentStatus.BOOKED, null, phone = "5512345678"),
                appt("a3", 600, AppointmentStatus.COMPLETED, "u3")
            ),
            now = started.plusSeconds(20 * 60)
        )
        compose.setContent { BarberTheme { AgendaScreen(state, {}, onBack = {}) } }
        compose.assertAccessible()
    }

    @Test fun `como pestana del barbero se titula Mi agenda y no lleva flecha (NAV-4)`() {
        val day = LocalDate.of(2026, 12, 12)
        compose.setContent {
            BarberTheme { AgendaScreen(AgendaState(date = day, today = day), {}, onBack = null, title = "Mi agenda") }
        }
        compose.onNodeWithText("Mi agenda").assertExists()
        compose.onNodeWithContentDescription("Volver").assertDoesNotExist()
    }

    @Test fun `AG-6 lo libre va arriba con cuantos cortes caben y se agenda de un toque`() {
        val tr = com.barberia.feature.catalog.domain.model.TimeRange::of
        val hours = com.barberia.feature.catalog.domain.model.WeeklySchedule(mapOf(day.dayOfWeek to listOf(tr("10:00", "12:00"))))
        val state = AgendaState(
            tenantId = "t1",
            barbers = listOf(Barber("b1", "Luis", schedule = hours)),
            date = day,
            today = day,
            shortestService = 30,
            appointments = listOf(appt("a1", 630, AppointmentStatus.BOOKED, "u1")), // 10:30–11:00
            now = started // 10:30
        )
        var added: Int? = null
        compose.setContent { BarberTheme { AgendaScreen(state, {}, onBack = {}, onAddInGap = { _, _, m -> added = m }) } }
        compose.onNodeWithText("Libre · caben 2 cortes más").assertExists()
        compose.onNodeWithText("caben 2 cortes").assertExists()
        compose.onNodeWithText("+ Agendar").performClick()
        org.junit.Assert.assertEquals(660, added)
    }
}
