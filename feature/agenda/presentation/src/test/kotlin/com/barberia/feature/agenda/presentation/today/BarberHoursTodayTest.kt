package com.barberia.feature.agenda.presentation.today

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.feature.catalog.domain.model.Barber
import com.barberia.feature.catalog.domain.model.TimeRange
import com.barberia.feature.catalog.domain.model.WeeklySchedule
import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** HOY-1: en «Hoy», tocar el horario de un barbero abre directo SU horario (sin pasar por Barberos). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class BarberHoursTodayTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `tocar el horario de Luis abre el suyo`() {
        val monday = LocalDate.of(2026, 12, 14)
        val luis = Barber("b2", "Luis", schedule = WeeklySchedule(mapOf(DayOfWeek.MONDAY to listOf(TimeRange(11 * 60, 21 * 60)))))
        var opened: String? = null
        compose.setContent {
            BarberTheme { androidx.compose.foundation.layout.Column { BarberHoursToday(listOf(luis), monday) { opened = it } } }
        }
        compose.onNodeWithText("Luis").assertExists()
        compose.onNodeWithText("11:00 a.m.–9:00 p.m.").performClick()
        assertEquals("b2", opened)
    }
}
