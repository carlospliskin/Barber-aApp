package com.barberia.feature.booking.presentation.client

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.core.uitesting.assertAccessible
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.catalog.domain.model.Money
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** MOV-1-b: si la barbería movió la cita, el cliente lo ve en su próxima cita (sin lecturas de más). Se prueba la tarjeta: el inicio completo necesita Koin. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class MovedAppointmentTest {
    @get:Rule val compose = createComposeRule()

    private val zone = ZoneId.of("America/Mexico_City")
    private val date = LocalDate.of(2026, 12, 10)

    private fun show(movedFrom: String?) = compose.setContent {
        val a = Appointment(
            "a2", "t1", "cli", "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), date, 720, 750,
            AppointmentStatus.BOOKED, date.atStartOfDay(zone).plusMinutes(720).toInstant(), movedFrom = movedFrom
        )
        val state = ClientHomeState(
            uid = "cli",
            shop = Barbershop(id = "t1", name = "Gold", zone = zone, shareCode = "ABC234"),
            loading = false,
            appointments = listOf(a),
            now = date.minusDays(1).atStartOfDay(zone).toInstant()
        )
        BarberTheme { NextAppointmentCard(state, {}, {}) }
    }

    @Test fun `la cita movida por la barberia lo dice`() {
        show(movedFrom = "a1")
        compose.onNodeWithText("La barbería cambió tu cita", substring = true).assertIsDisplayed()
        compose.assertAccessible()
    }

    @Test fun `una cita normal no lo dice`() {
        show(movedFrom = null)
        compose.onNodeWithText("La barbería cambió tu cita", substring = true).assertDoesNotExist()
    }
}
