package com.barberia.core.designsystem

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.barberia.core.designsystem.component.BarberNavBar
import com.barberia.core.designsystem.component.BarberNavItem
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.core.uitesting.assertAccessible
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** NAV-1: cada pestaña muestra su nombre, no solo la elegida. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-xxhdpi")
class NavBarTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `las tres pestanas muestran su nombre`() {
        val items = listOf(
            BarberNavItem("Inicio", Icons.Filled.Home),
            BarberNavItem("Clientes", Icons.Filled.Person),
            BarberNavItem("Ajustes", Icons.Filled.Settings)
        )
        compose.setContent { BarberTheme { BarberNavBar(items, selected = 0, onSelect = {}) } }
        items.forEach { compose.onNodeWithText(it.label).assertIsDisplayed() }
        compose.assertAccessible()
    }
}
