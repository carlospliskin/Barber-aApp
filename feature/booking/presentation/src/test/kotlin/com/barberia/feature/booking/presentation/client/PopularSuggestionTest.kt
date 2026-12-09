package com.barberia.feature.booking.presentation.client

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.core.uitesting.assertAccessible
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.PopularStyle
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.model.Service
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** SUG-1-b: quien nunca ha ido ve el estilo más pedido y reserva con él elegido. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class PopularSuggestionTest {
    @get:Rule val compose = createComposeRule()

    private val zone = ZoneId.of("America/Mexico_City")
    private val popular = PopularStyle("s1", "Mid fade")

    @Test fun `el cliente nuevo ve lo mas pedido y reserva con ese estilo`() {
        var booked: PopularStyle? = null
        compose.setContent {
            val state = ClientHomeState(
                uid = "cli",
                shop = Barbershop(id = "t1", name = "Gold", zone = zone, shareCode = "ABC234", popular = popular),
                loading = false,
                visitKnown = true,
                catalog = Catalog(listOf(Service("s1", "Corte", 30, Money(15_000))), emptyList(), 1),
                now = LocalDate.of(2026, 12, 9).atStartOfDay(zone).toInstant()
            )
            BarberTheme { NextAppointmentCard(state, {}, {}, onBookPopular = { booked = it }) }
        }
        compose.onNodeWithText("Lo más pedido aquí").assertIsDisplayed()
        compose.onNodeWithText("Corte · Mid fade", substring = true).assertIsDisplayed()
        compose.assertAccessible()
        compose.onNodeWithText("Reservar este corte").performClick()
        assertEquals(popular, booked)
    }
}
