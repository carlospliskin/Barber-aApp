package com.barberia.feature.agenda.presentation.agenda

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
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
}
