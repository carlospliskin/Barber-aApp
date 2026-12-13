package com.barberia.feature.shop.presentation.clients

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.catalog.domain.model.Money
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** CLI-1: en Clientes se ven los que faltan por atender hoy; tocar uno abre la agenda. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class WaitingTodayTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `se ve Joel a las 10 y tocarlo abre la agenda`() {
        val joel = Appointment(
            "a1", "t1", null, "joel", "b1", "Ordo", "s1", "Corte clásico", Money(15_000),
            LocalDate.of(2026, 12, 12), 600, 630, AppointmentStatus.BOOKED, Instant.parse("2026-12-12T16:00:00Z")
        )
        var opened = false
        compose.setContent { BarberTheme { Column { WaitingToday(listOf(joel)) { opened = true } } } }
        compose.onNodeWithText("Por atender hoy (1)").assertExists()
        compose.onNodeWithText("10:00 a.m.").assertExists()
        compose.onNodeWithText("joel").performClick()
        assertTrue(opened)
    }
}
