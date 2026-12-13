package com.barberia.feature.booking.presentation.book

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.catalog.domain.model.Money
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** CONF-2: al reservar, además del confeti, se confirma qué quedó; «Listo» sale. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class BookedDialogTest {
    @get:Rule val compose = createComposeRule()

    private val zone = ZoneId.of("America/Mexico_City")
    private val date = LocalDate.of(2026, 12, 11)

    private fun appt(status: AppointmentStatus) = Appointment(
        "a1", "t1", "cli", "Ana", "b1", "Luis", "s1", "Corte", Money(18_000), date, 690, 720, status,
        date.atStartOfDay(zone).plusMinutes(690).toInstant(), style = "Mid Fade"
    )

    private fun show(status: AppointmentStatus = AppointmentStatus.BOOKED, rescheduled: Boolean = false, onDone: () -> Unit = {}) =
        compose.setContent { BarberTheme { BookedDialog(appt(status), rescheduled, onDone) } }

    @Test fun `dice que la cita quedo, con dia, hora, corte, barbero y total`() {
        var done = false
        show(onDone = { done = true })
        compose.onNodeWithText("¡Tu cita quedó!").assertIsDisplayed()
        compose.onNodeWithText("11:30 a.m. · Corte · Mid Fade", substring = true).assertIsDisplayed()
        compose.onNodeWithText("con Luis · $180", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Listo").performClick()
        assertTrue(done)
    }

    @Test fun `una solicitud dice que falta que la barberia la apruebe`() {
        show(AppointmentStatus.PENDING)
        compose.onNodeWithText("Solicitud enviada").assertIsDisplayed()
        compose.onNodeWithText("aprobar", substring = true).assertIsDisplayed()
    }

    @Test fun `al cambiar la hora dice que la cita se cambio`() {
        show(rescheduled = true)
        compose.onNodeWithText("Cambiamos tu cita").assertIsDisplayed()
    }

    @Test fun `CAL-1 agregar al calendario con servicio, barbero, barberia, hora y direccion`() {
        val a = appt(AppointmentStatus.BOOKED)
        val e = calendarEvent(a, "Gold", "Av. Juárez 10")
        assertEquals("Corte · Mid Fade · Gold", e.title)
        assertEquals("con Luis", e.description)
        assertEquals(a.startsAt.toEpochMilli(), e.beginMillis)
        assertEquals(a.endsAt.toEpochMilli(), e.endMillis)
        assertEquals("Av. Juárez 10", e.location)
        show()
        compose.onNodeWithText("Agregar a mi calendario").assertIsDisplayed()
    }

    @Test fun `CAL-1 una solicitud aun no se agrega al calendario`() {
        show(AppointmentStatus.PENDING)
        compose.onNodeWithText("Agregar a mi calendario").assertDoesNotExist()
    }
}
