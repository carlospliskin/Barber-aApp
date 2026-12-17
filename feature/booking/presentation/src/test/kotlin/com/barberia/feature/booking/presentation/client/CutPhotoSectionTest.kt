package com.barberia.feature.booking.presentation.client

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.core.uitesting.assertAccessible
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.repository.CutPhoto
import com.barberia.feature.catalog.domain.model.Money
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** CUT-2: en la tarjeta de la cita, agregar la foto del corte, verla y quitarla. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class CutPhotoSectionTest {
    @get:Rule val compose = createComposeRule()

    private val zone = ZoneId.of("America/Mexico_City")
    private val date = LocalDate.of(2026, 12, 10)
    private val appt = Appointment(
        "a1", "t1", "cli", "Ana", "b1", "Luis", "s1", "Corte", Money(15_000), date, 720, 750,
        AppointmentStatus.BOOKED, date.atStartOfDay(zone).plusMinutes(720).toInstant()
    )

    private fun state(appointment: Appointment = appt, photos: Map<String, CutPhoto> = emptyMap(), failed: String? = null) =
        ClientHomeState(
            uid = "cli",
            shop = Barbershop(id = "t1", name = "Gold", zone = zone, shareCode = "ABC234"),
            loading = false,
            appointments = listOf(appointment),
            now = date.atStartOfDay(zone).minusDays(1).toInstant(),
            cutPhotos = photos,
            cutPhotoFailed = failed
        )

    @Test fun `sin foto ofrece agregarla y explica que se queda en el telefono`() {
        compose.setContent { BarberTheme { NextAppointmentCard(state(), {}, {}) } }
        compose.assertAccessible() // antes de abrir el diálogo (con él abierto hay dos raíces)
        compose.onNodeWithText("📷 Agregar foto del corte que quieres").performClick()
        compose.onNodeWithText("Tomar foto").assertIsDisplayed()
        compose.onNodeWithText("Elegir de la galería").assertIsDisplayed()
        compose.onNodeWithText("Se queda solo en tu teléfono", substring = true).assertIsDisplayed()
    }

    @Test fun `con foto la muestra y se puede quitar`() {
        var intent: ClientHomeIntent? = null
        val photo = CutPhoto("/no/existe.jpg", 1)
        compose.setContent { BarberTheme { NextAppointmentCard(state(photos = mapOf("a1" to photo)), { intent = it }, {}) } }
        compose.onNodeWithText("Tu foto del corte").assertIsDisplayed()
        compose.onNodeWithContentDescription("Ver en grande la foto del corte que quieres").assertExists()
        compose.onNodeWithText("📷 Agregar foto del corte que quieres").assertDoesNotExist()
        compose.onNodeWithText("Quitar").performClick()
        assertEquals(ClientHomeIntent.RemoveCutPhoto("a1"), intent)
        compose.assertAccessible()
    }

    @Test fun `si no se pudo guardar lo dice junto a la cita`() {
        compose.setContent { BarberTheme { NextAppointmentCard(state(failed = "a1"), {}, {}) } }
        compose.onNodeWithText("No se pudo guardar la foto", substring = true).assertIsDisplayed()
    }

    @Test fun `una cita cancelada no ofrece foto`() {
        val cancelled = appt.copy(status = AppointmentStatus.CANCELLED)
        compose.setContent { BarberTheme { CutPhotoSection(cancelled, state(cancelled)) {} } }
        compose.onNodeWithText("📷 Agregar foto del corte que quieres").assertDoesNotExist()
    }
}
