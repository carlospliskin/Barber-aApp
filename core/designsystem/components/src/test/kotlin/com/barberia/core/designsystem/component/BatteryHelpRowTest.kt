package com.barberia.core.designsystem.component

import android.app.Application
import android.provider.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.barberia.core.designsystem.theme.BarberTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBuild

/** OEM-1: en un Xiaomi con la app restringida sale «¿No te llegan los avisos?» y abre los ajustes de la app. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BatteryHelpRowTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `en un xiaomi restringido sale y abre los ajustes de la app`() {
        ShadowBuild.setManufacturer("Xiaomi")
        compose.setContent { BarberTheme { BatteryHelpRow() } }
        compose.onNodeWithText("¿No te llegan los avisos?").assertIsDisplayed()
        compose.onNodeWithText("Tu Xiaomi", substring = true).assertIsDisplayed()
        compose.onNodeWithText("¿No te llegan los avisos?").performClick()
        val app = ApplicationProvider.getApplicationContext<Application>()
        // La información de la app; si el teléfono no la tiene (aquí, Robolectric), la lista de optimización de batería.
        val opened = shadowOf(app).nextStartedActivity?.action
        assertTrue(
            "abrió $opened",
            opened in setOf(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        )
    }

    @Test fun `en un samsung no sale`() {
        ShadowBuild.setManufacturer("samsung")
        compose.setContent { BarberTheme { BatteryHelpRow() } }
        compose.onNodeWithText("¿No te llegan los avisos?").assertDoesNotExist()
    }
}
