package com.barberia.feature.agenda.presentation.today

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.barberia.core.designsystem.theme.BarberTheme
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

/** FOL-1: al abrir, el personal contesta qué pasó con la cita que ya empezó. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class FollowUpDialogTest {
    @get:Rule val compose = createComposeRule()

    private val day = LocalDate.of(2026, 12, 14)
    private val start = Instant.parse("2026-12-14T16:30:00Z") // 10:30 CDMX

    private fun appt(id: String, minute: Int, startsAt: Instant) = Appointment(
        id, "t1", "u1", "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), day, minute, minute + 30,
        AppointmentStatus.BOOKED, startsAt
    )

    @Test fun `FOL-1 recien empezada pregunta si llego y aun no deja marcar no vino`() {
        val s = TodayState(appointments = listOf(appt("a1", 630, start)), now = start.plusSeconds(5 * 60))
        val sent = mutableListOf<TodayIntent>()
        compose.setContent { BarberTheme { FollowUpDialog(s) { sent += it } } }
        compose.onNodeWithText("¿Ya llegó Ana?").assertExists()
        compose.onNodeWithText("10:30 a.m. · Corte · con Luis").assertExists()
        compose.onNodeWithText("No vino").assertIsNotEnabled()
        compose.onNodeWithText("Desde las 10:40 a.m. se puede marcar «No vino».").assertExists()
        compose.onNodeWithText("Sí, ya está aquí").performClick()
        assertEquals(listOf<TodayIntent>(TodayIntent.FollowArrived("a1")), sent)
    }

    @Test fun `FOL-1 ya terminada pregunta si se atendio y avisa cuantas faltan`() {
        val s = TodayState(
            appointments = listOf(appt("a1", 630, start), appt("a2", 660, start.plusSeconds(30 * 60))),
            now = start.plusSeconds(65 * 60)
        )
        val sent = mutableListOf<TodayIntent>()
        compose.setContent { BarberTheme { FollowUpDialog(s) { sent += it } } }
        compose.onNodeWithText("¿Atendiste a Ana?").assertExists()
        compose.onNodeWithText("Después te pregunto por 1 cita más.").assertExists()
        compose.onNodeWithText("Luego").performClick()
        assertEquals(listOf<TodayIntent>(TodayIntent.FollowLater("a1")), sent)
    }

    @Test fun `FOL-2 al cliente sin app que no vino se le propone escribirle para reagendar`() {
        val a = appt("w1", 630, start).copy(clientUid = null, clientPhone = "5512345678")
        val s = TodayState(shopName = "Gold", followAfter = FollowAfter(a, attended = false, number = "525512345678"))
        val sent = mutableListOf<TodayIntent>()
        compose.setContent { BarberTheme { FollowUpDialog(s) { sent += it } } }
        compose.onNodeWithText("Ana no vino").assertExists()
        compose.onNodeWithText("Hola Ana, te esperábamos hoy a las 10:30 a.m. en Gold. ¿Quieres que te apartemos otra hora?").assertExists()
        compose.onNodeWithText("No, gracias").performClick()
        assertEquals(listOf<TodayIntent>(TodayIntent.DismissFollowAfter), sent)
    }

    @Test fun `FOL-2 el cierre del dia habla en singular con una sola cita`() {
        val s = TodayState(
            appointments = listOf(
                appt("a1", 630, start).copy(status = com.barberia.feature.booking.domain.model.AppointmentStatus.COMPLETED),
                appt("a2", 660, start.plusSeconds(1800)).copy(status = com.barberia.feature.booking.domain.model.AppointmentStatus.NO_SHOW)
            ),
            now = start.plusSeconds(3 * 3600)
        )
        compose.setContent { BarberTheme { NextCard(s) {} } }
        compose.onNodeWithText("Ya no hay citas pendientes hoy · 1 atendida · 1 no vino · \$150 cobrado").assertExists()
    }
}
