package com.barberia.core.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.barberia.core.designsystem.component.BarberAppointmentRow
import com.barberia.core.designsystem.component.BarberAvatar
import com.barberia.core.designsystem.component.BarberMetricCard
import com.barberia.core.designsystem.component.BarberProgress
import com.barberia.core.designsystem.component.BarberStatus
import com.barberia.core.designsystem.component.StatusTone
import com.barberia.core.designsystem.component.initials
import com.barberia.core.designsystem.theme.BarberPalette
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.core.uitesting.assertAccessible
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** DS-1: las piezas del lienzo «Sistema de diseño · Componentes» que no existían en Compose. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class PiecesTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `el avatar toma las iniciales del nombre y apellido`() {
        assertEquals("AP", initials("Andrés Peña"))
        assertEquals("MÁ", initials("miguel ángel"))
        assertEquals("JO", initials("Jorge"))
        assertEquals("DR", initials("  Diego   Ramos Luna "))
        assertEquals("?", initials(""))
    }

    @Test fun `estado, avatar y metrica se leen en todos los temas`() {
        var palette by mutableStateOf(BarberPalette.DEFAULT)
        compose.setContent {
            BarberTheme(palette) {
                Column {
                    StatusTone.entries.forEach { BarberStatus("Estado ${it.name}", it) }
                    BarberAvatar("Andrés Peña")
                    BarberMetricCard(label = "Citas del día", value = "12", sub = "7 atendidas")
                    BarberProgress(0.58f, start = "Cobrado $1,840", end = "de $3,200")
                }
            }
        }
        BarberPalette.entries.forEach { p ->
            palette = p
            compose.onNodeWithText("Estado OK").assertIsDisplayed()
            compose.onNodeWithText("AP").assertIsDisplayed()
            compose.onNodeWithText("12").assertIsDisplayed()
            compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(0.58f, 0f..1f)))
                .assertExists()
            compose.assertAccessible()
        }
    }

    @Test fun `la fila de cita muestra hora, cliente, detalle y estado y se toca`() {
        var taps = 0
        compose.setContent {
            BarberTheme {
                BarberAppointmentRow(
                    time = "18:00",
                    title = "Diego Ramos",
                    detail = "Corte clásico · con Jorge",
                    status = "Confirmó",
                    tone = StatusTone.OK,
                    onClick = { taps++ }
                )
            }
        }
        listOf("18:00", "Diego Ramos", "Corte clásico · con Jorge", "Confirmó").forEach { compose.onNodeWithText(it).assertExists() }
        compose.onNodeWithText("Diego Ramos").performClick()
        assertEquals(1, taps)
        compose.assertAccessible()
    }
}
