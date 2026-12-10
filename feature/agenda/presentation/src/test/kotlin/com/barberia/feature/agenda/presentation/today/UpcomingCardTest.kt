package com.barberia.feature.agenda.presentation.today

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.catalog.domain.model.Money
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** PROX-1: el inicio del personal muestra la siguiente y, debajo, hasta 4 más; el resto se cuenta. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class UpcomingCardTest {
    @get:Rule val compose = createComposeRule()

    private val zone = ZoneId.of("America/Mexico_City")
    private val day = LocalDate.of(2026, 12, 10)

    private fun appt(i: Int) = Appointment(
        "a$i", "t1", "c$i", "Cliente $i", "b1", "Luis", "s1", "Corte", Money(15_000), day, 600 + i * 60, 630 + i * 60,
        AppointmentStatus.BOOKED, day.atStartOfDay(zone).plusMinutes(600L + i * 60).toInstant()
    )

    @Test fun `la siguiente grande, cuatro en fila y el resto contado`() {
        val list = (0..6).map(::appt)
        val s = TodayState(isOwner = true, appointments = list, now = day.atStartOfDay(zone).plusHours(9).toInstant(), zone = zone)
        compose.setContent { BarberTheme { NextCard(s) {} } }
        compose.onNodeWithText("Cliente 0").assertIsDisplayed()
        compose.onNodeWithText("Después").assertIsDisplayed()
        compose.onNodeWithText("Cliente 4").assertIsDisplayed()
        compose.onNodeWithText("Cliente 5").assertDoesNotExist()
        compose.onNodeWithText("+ 2 más en la agenda").assertIsDisplayed()
    }
}
