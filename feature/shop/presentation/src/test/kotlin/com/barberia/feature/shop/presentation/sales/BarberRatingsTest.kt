package com.barberia.feature.shop.presentation.sales

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.core.uitesting.assertAccessible
import com.barberia.feature.booking.domain.model.BarberRating
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** RATE-2: en Ventas, las estrellas de cada barbero (promedio y cuántas) o «Sin calificaciones». */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-xxhdpi")
class BarberRatingsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `cada barbero con su promedio o sin calificaciones`() {
        compose.setContent {
            BarberTheme { BarberRatings(listOf("Luis" to BarberRating(4.5, 2), "Leo" to BarberRating.NONE)) }
        }
        compose.onNodeWithText("Calificaciones").assertIsDisplayed()
        compose.onNodeWithText("Luis").assertIsDisplayed()
        compose.onNodeWithText("★ 4.5 · 2 calificaciones").assertIsDisplayed()
        compose.onNodeWithText("Sin calificaciones").assertIsDisplayed()
        compose.assertAccessible()
    }
}
