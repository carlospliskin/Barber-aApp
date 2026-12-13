package com.barberia.core.designsystem

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import com.barberia.core.designsystem.component.BarberAlert
import com.barberia.core.designsystem.component.BarberAppointmentRow
import com.barberia.core.designsystem.component.BarberSegmented
import com.barberia.core.designsystem.component.BarberShiftBar
import com.barberia.core.designsystem.component.snapMinutes
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.core.uitesting.assertAccessible
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** DS-2: «Segmento», «Aviso» y «BarraTurno» del lienzo. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class Pieces2Test {
    @get:Rule val compose = createComposeRule()

    @Test fun `el segmento marca el elegido y avisa al tocar otro`() {
        var picked = ""
        compose.setContent {
            BarberTheme {
                BarberSegmented(listOf("Corte", "Barba", "Otro"), selected = "Corte", onSelect = { picked = it }, label = { it })
            }
        }
        compose.onNodeWithText("Corte").assertIsSelected()
        compose.onNodeWithText("Barba").assertIsNotSelected()
        compose.onNodeWithText("Barba").performClick()
        assertEquals("Barba", picked)
        compose.assertAccessible()
    }

    @Test fun `el aviso muestra titulo, detalle y su boton`() {
        var taps = 0
        compose.setContent {
            BarberTheme { BarberAlert("2 citas sin marcar", "11:00 y 13:30", action = "Revisar", onAction = { taps++ }) }
        }
        compose.onNodeWithText("2 citas sin marcar").assertExists()
        compose.onNodeWithText("11:00 y 13:30").assertExists()
        compose.onNodeWithText("Revisar").performClick()
        assertEquals(1, taps)
        compose.assertAccessible()
    }

    @Test fun `la barra de turno redondea a 15 minutos y no cruza los extremos`() {
        assertEquals(600, snapMinutes(607f, 15))
        assertEquals(615, snapMinutes(608f, 15))
        assertEquals(1440, snapMinutes(1439f, 15))
    }

    @Test fun `la barra de turno se mueve con TalkBack y respeta el paso`() {
        var range = 600 to 1080
        compose.setContent {
            BarberTheme {
                BarberShiftBar(
                    startMinute = range.first,
                    endMinute = range.second,
                    onChange = { s, e -> range = s to e },
                    startLabel = "Entra",
                    endLabel = "Sale"
                )
            }
        }
        val thumbs = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
        thumbs[0].performSemanticsAction(SemanticsActions.SetProgress) { it(547f) }
        assertEquals(540 to 1080, range)
        compose.assertAccessible()
    }

    @Test fun `la fila de cita dice si esta elegida (lista de la tableta)`() {
        compose.setContent {
            BarberTheme {
                androidx.compose.foundation.layout.Column {
                    BarberAppointmentRow("10:00", "Ana", "Corte · Luis", selected = true, onClick = {})
                    BarberAppointmentRow("11:00", "Beto", "Barba · Luis", selected = false, onClick = {})
                }
            }
        }
        compose.onNode(
            hasText("Ana", substring = true).and(SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)),
            useUnmergedTree = false
        )
            .assertIsSelected()
        compose.onNode(hasText("Beto", substring = true).and(SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)))
            .assertIsNotSelected()
        compose.assertAccessible()
    }

    @Test fun `la barra dice 12 00 a m al cerrar a medianoche (HORA-12) y puede ocultar las horas`() {
        var show by mutableStateOf(true)
        compose.setContent {
            BarberTheme { BarberShiftBar(0, 1440, { _, _ -> }, "Entra", "Sale", dayStart = 0, showTimes = show) }
        }
        compose.onNodeWithText("Sale 12:00 a.m.").assertExists()
        show = false
        compose.onNodeWithText("Sale 12:00 a.m.").assertDoesNotExist()
    }
}
