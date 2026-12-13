package com.barberia.feature.booking.presentation.client

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.core.uitesting.assertAccessible
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.Barbershop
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

/**
 * HC-1: en el inicio la próxima cita es compacta: lo urgente (confirmar) es el botón principal y cambiar o
 * cancelar se hace en «Mis citas» (ya no salen ahí dos botones grandes ni la fila del total).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class HomeNextCardTest {
    @get:Rule val compose = createComposeRule()

    private val zone = ZoneId.of("America/Mexico_City")
    private val date = LocalDate.of(2026, 12, 10)

    @Test fun `a menos de 3 h confirmar es lo principal y cambiar o cancelar lleva a Mis citas`() {
        var opened = false
        val a = Appointment(
            "a1", "t1", "cli", "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), date, 720, 750,
            AppointmentStatus.BOOKED, date.atStartOfDay(zone).plusMinutes(720).toInstant()
        )
        val state = ClientHomeState(
            uid = "cli",
            shop = Barbershop(id = "t1", name = "Gold", zone = zone, shareCode = "ABC234"),
            loading = false,
            appointments = listOf(a),
            now = date.atStartOfDay(zone).plusHours(9).plusMinutes(30).toInstant() // 2 h 30 antes (CONF-1: se confirma desde 3 h)
        )
        compose.setContent { BarberTheme { NextAppointmentCard(state, {}, {}, onOpenAppointments = { opened = true }) } }
        compose.onNodeWithText("Confirmo que voy").assertIsDisplayed()
        compose.onNodeWithText("con Luis · 30 min · $150").assertIsDisplayed()
        compose.onNodeWithText("Cancelar cita").assertDoesNotExist()
        compose.onNodeWithText("Total").assertDoesNotExist()
        compose.onNodeWithText("Cambiar o cancelar").performClick()
        assertTrue(opened)
        compose.assertAccessible()
    }

    @Test fun `HORA-12 la hora grande cabe en una sola linea con su a m`() {
        val a = Appointment(
            "a1", "t1", "cli", "Ana", "b1", "Luis", "s1", "Corte E2E", Money(15_000), date, 600, 630,
            AppointmentStatus.BOOKED, date.atStartOfDay(zone).plusMinutes(600).toInstant(), style = "Low Fade"
        )
        val state = ClientHomeState(
            uid = "cli",
            shop = Barbershop(id = "t1", name = "Gold", zone = zone, shareCode = "ABC234"),
            loading = false,
            appointments = listOf(a),
            now = date.atStartOfDay(zone).minusHours(20).toInstant()
        )
        compose.setContent { BarberTheme { NextAppointmentCard(state, {}, {}) } }
        val node = compose.onNodeWithText("10:00 a.m.").fetchSemanticsNode()
        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        node.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        assertEquals(1, layouts.single().lineCount)
    }

    @Test fun `ya confirmada no ofrece cambiar, solo «Ya no puedo ir» (CONF-2)`() {
        val a = Appointment(
            "a1", "t1", "cli", "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), date, 720, 750,
            AppointmentStatus.BOOKED, date.atStartOfDay(zone).plusMinutes(720).toInstant(),
            confirmedAt = date.atStartOfDay(zone).plusHours(9).toInstant()
        )
        val state = ClientHomeState(
            uid = "cli",
            shop = Barbershop(id = "t1", name = "Gold", zone = zone, shareCode = "ABC234"),
            loading = false,
            appointments = listOf(a),
            now = date.atStartOfDay(zone).plusHours(9).toInstant() // 3 h antes: todavía se puede cancelar
        )
        var intent: ClientHomeIntent? = null
        compose.setContent { BarberTheme { NextAppointmentCard(state, { intent = it }, {}) } }
        compose.onNodeWithText("Confirmo que voy").assertDoesNotExist()
        compose.onNodeWithText("Cambiar o cancelar").assertDoesNotExist()
        compose.onNodeWithText("Ya no puedo ir").performClick()
        assertEquals(ClientHomeIntent.AskCancel("a1"), intent)
    }

    @Test fun `MC-2 con dos citas se ven las dos en el inicio y la otra lleva a Mis citas`() {
        var opened = false
        val start = { d: LocalDate, m: Int -> d.atStartOfDay(zone).plusMinutes(m.toLong()).toInstant() }
        val first = Appointment(
            "a1", "t1", "cli", "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), date, 720, 750,
            AppointmentStatus.BOOKED, start(date, 720)
        )
        val second = first.copy(
            id = "a2",
            serviceName = "Barba",
            date = date.plusDays(2),
            startMinute = 1020,
            endMinute = 1050,
            startsAt = start(date.plusDays(2), 1020)
        )
        val state = ClientHomeState(
            uid = "cli",
            shop = Barbershop(id = "t1", name = "Gold", zone = zone, shareCode = "ABC234"),
            loading = false,
            appointments = listOf(second, first),
            now = date.atStartOfDay(zone).plusHours(8).toInstant()
        )
        compose.setContent { BarberTheme { NextAppointmentCard(state, {}, {}, onOpenAppointments = { opened = true }) } }
        compose.onNodeWithText("También tienes").assertIsDisplayed()
        compose.onNodeWithText("Barba · con Luis", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Barba · con Luis", substring = true).performClick()
        assertTrue(opened)
        compose.assertAccessible()
    }

    @Test fun `ETA-2 sin confirmar no pregunta en cuanto llega ni ofrece llego tarde`() {
        val a = Appointment(
            "a1", "t1", "cli", "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), date, 720, 750,
            AppointmentStatus.BOOKED, date.atStartOfDay(zone).plusMinutes(720).toInstant()
        )
        val now = date.atStartOfDay(zone).plusHours(11).plusMinutes(30).toInstant() // 30 min antes
        val state = ClientHomeState(
            uid = "cli",
            shop = Barbershop(id = "t1", name = "Gold", zone = zone, shareCode = "ABC234"),
            loading = false,
            appointments = listOf(a),
            now = now
        )
        compose.setContent { BarberTheme { NextAppointmentCard(state, {}, {}) } }
        compose.onNodeWithText("Confirmo que voy").assertIsDisplayed()
        compose.onNodeWithText("¿En cuánto llegas?", substring = true).assertDoesNotExist()
        compose.onNodeWithText("¿Vas tarde?", substring = true).assertDoesNotExist()
    }
}
