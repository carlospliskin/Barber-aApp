package com.barberia.feature.booking.presentation.book

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.core.uitesting.assertAccessible
import com.barberia.feature.booking.presentation.R
import com.barberia.feature.booking.presentation.common.shortLabel
import com.barberia.feature.catalog.domain.model.Barber
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.model.Service
import com.barberia.feature.catalog.domain.model.TimeRange
import com.barberia.feature.catalog.domain.model.WeeklySchedule
import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Q4: la pantalla de reservar dibujada de verdad (Robolectric): qué se puede tocar y qué intent manda. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class BookingScreenTest {
    @get:Rule val compose = createComposeRule()

    private val monday = LocalDate.of(2026, 12, 14)
    private val tuesday = monday.plusDays(1)
    private val corte = Service("s1", "Corte", 30, Money(20_000))
    private val luis = Barber("b1", "Luis", schedule = WeeklySchedule(mapOf(DayOfWeek.MONDAY to listOf(TimeRange(600, 1200)))))
    private val base = BookingState(services = listOf(corte), barbers = listOf(luis), dates = listOf(monday, tuesday))
    private val sent = mutableListOf<BookingIntent>()

    private fun text(id: Int, vararg args: Any) = RuntimeEnvironment.getApplication().getString(id, *args)

    private fun show(state: BookingState) = compose.setContent {
        BarberTheme { BookingScreen(state, { sent += it }, onBack = {}) }
    }

    @Test fun `tocar un servicio lo elige`() {
        show(base)
        compose.onNodeWithText("Corte", substring = true).performClick()
        assertEquals(listOf<BookingIntent>(BookingIntent.SelectService("s1")), sent)
    }

    @Test fun `SRV-2 con un servicio elegido se ofrece sumar otro con su precio`() {
        val barba = Service("s2", "Barba", 30, Money(10_000))
        show(base.copy(services = listOf(corte, barba), selectedServiceId = "s1"))
        compose.onNodeWithText(text(R.string.booking_ask_second)).assertExists()
        compose.onNodeWithText(text(R.string.booking_second, "Barba", Money(10_000).label)).performScrollTo().performClick()
        assertEquals(listOf<BookingIntent>(BookingIntent.ToggleSecondService("s2")), sent)
    }

    @Test fun `un dia que el barbero no trabaja no se puede tocar`() {
        show(base.copy(selectedServiceId = "s1", selectedBarberId = "b1"))
        compose.onNodeWithText("15").assertIsNotEnabled()
        compose.onNodeWithText("14").assertIsEnabled().performClick()
        assertEquals(listOf<BookingIntent>(BookingIntent.SelectDate(monday)), sent)
    }

    @Test fun `sin hora el boton pide elegirla y no confirma`() {
        show(base.copy(selectedServiceId = "s1", selectedBarberId = "b1", selectedDate = monday, slots = listOf(630)))
        compose.onNodeWithText(text(R.string.booking_pick_time)).assertIsNotEnabled()
        compose.onNodeWithText("10:30 a.m.").performScrollTo().performClick()
        assertEquals(listOf<BookingIntent>(BookingIntent.SelectSlot(630)), sent)
    }

    @Test fun `con todo elegido se confirma con dia y hora en el boton`() {
        show(base.copy(selectedServiceId = "s1", selectedBarberId = "b1", selectedDate = monday, slots = listOf(630), selectedSlot = 630))
        compose.onNodeWithText(text(R.string.booking_confirm, monday.shortLabel(), "10:30 a.m.")).assertIsEnabled().performClick()
        assertEquals(listOf<BookingIntent>(BookingIntent.Confirm), sent)
    }

    @Test fun `Q5 todo lo que se toca tiene nombre y tamano suficiente`() {
        show(
            base.copy(
                selectedServiceId = "s1",
                selectedBarberId = "b1",
                selectedDate = monday,
                slots = listOf(630, 660),
                selectedSlot = 630
            )
        )
        compose.assertAccessible()
    }
}
