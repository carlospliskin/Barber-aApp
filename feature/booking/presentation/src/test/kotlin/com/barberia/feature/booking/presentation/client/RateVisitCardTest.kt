package com.barberia.feature.booking.presentation.client

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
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

/** RATE-1: «¿Cómo te fue con Luis?» con 5 estrellas grandes; después, «¡Gracias!». */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class RateVisitCardTest {
    @get:Rule val compose = createComposeRule()

    private val visit = Appointment(
        "v1", "t1", "u1", "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), LocalDate.of(2026, 12, 11), 600, 630,
        AppointmentStatus.COMPLETED, Instant.parse("2026-12-11T16:00:00Z")
    )

    @Test fun `RATE-1 se califica de un toque y se puede dejar para luego`() {
        val sent = mutableListOf<ClientHomeIntent>()
        compose.setContent { BarberTheme { RateVisitCard(ClientHomeState(toRate = visit)) { sent += it } } }
        compose.onNodeWithText("¿Cómo te fue con Luis?").assertExists()
        compose.assertAccessible()
        compose.onNodeWithContentDescription("4 estrellas").performClick()
        compose.onNodeWithText("Ahora no").performClick()
        assertEquals(listOf(ClientHomeIntent.RateVisit(4), ClientHomeIntent.SkipRating), sent)
    }

    @Test fun `RATE-1 al calificar da las gracias`() {
        compose.setContent { BarberTheme { RateVisitCard(ClientHomeState(rated = 5)) {} } }
        compose.onNodeWithText("¡Gracias! Le diste 5 estrellas.").assertExists()
    }
}
