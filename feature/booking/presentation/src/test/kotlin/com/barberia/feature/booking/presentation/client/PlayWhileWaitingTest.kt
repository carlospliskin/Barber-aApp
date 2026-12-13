package com.barberia.feature.booking.presentation.client

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.catalog.domain.model.Money
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** GAME-1: «¿Esperando tu turno? Juega memorama» solo el día de su cita. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class PlayWhileWaitingTest {
    @get:Rule val compose = createComposeRule()
    private val zone = ZoneId.of("America/Mexico_City")
    private val date = LocalDate.of(2026, 12, 10)

    private fun state(daysBefore: Long) = ClientHomeState(
        uid = "cli",
        shop = Barbershop(id = "t1", name = "Gold", zone = zone, shareCode = "ABC234"),
        loading = false,
        appointments = listOf(
            Appointment(
                "a1", "t1", "cli", "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), date, 720, 750,
                AppointmentStatus.BOOKED, date.atStartOfDay(zone).plusMinutes(720).toInstant()
            )
        ),
        now = date.minusDays(daysBefore).atStartOfDay(zone).plusHours(9).toInstant()
    )

    @Test fun `el dia de la cita invita a jugar y abre el juego`() {
        var played = false
        compose.setContent { BarberTheme { PlayWhileWaiting(state(0), onPlay = { played = true }) } }
        compose.onNodeWithText("¿Esperando tu turno? Juega memorama").performClick()
        assertTrue(played)
    }

    @Test fun `otro dia o sin juego no aparece`() {
        var s by mutableStateOf(state(1))
        var play: (() -> Unit)? by mutableStateOf({})
        compose.setContent { BarberTheme { PlayWhileWaiting(s, onPlay = play) } }
        compose.onNodeWithText("¿Esperando tu turno? Juega memorama").assertDoesNotExist()
        s = state(0)
        play = null
        compose.waitForIdle()
        compose.onNodeWithText("¿Esperando tu turno? Juega memorama").assertDoesNotExist()
    }
}
