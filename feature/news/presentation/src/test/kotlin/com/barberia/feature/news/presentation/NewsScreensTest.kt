package com.barberia.feature.news.presentation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.core.uitesting.assertAccessible
import com.barberia.feature.news.domain.NewsAudience
import com.barberia.feature.news.domain.NewsFeed
import com.barberia.feature.news.domain.NewsItem
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** NEWS-1: campanita, lista de noticias y formulario del CEO, dibujados de verdad. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-xxhdpi")
class NewsScreensTest {
    @get:Rule val compose = createComposeRule()
    private val at = Instant.parse("2026-12-13T18:00:00Z") // 12:00 p.m. en CDMX

    @Test fun `la campanita dice cuantas nuevas y abre la lista`() {
        var opened = false
        compose.setContent { BarberTheme { NewsBellIcon(unread = 2, onOpen = { opened = true }) } }
        compose.onNodeWithContentDescription("Noticias: 2 nuevas").performClick()
        assertTrue(opened)
        compose.assertAccessible()
    }

    @Test fun `la lista muestra las noticias con su fecha, o que no hay`() {
        compose.setContent {
            BarberTheme {
                NewsScreen(
                    NewsState(
                        NewsAudience.CLIENTS,
                        NewsFeed(listOf(NewsItem("a", "Próximamente", "Una red de barberías", at)), 0)
                    ),
                    onBack = {
                    }
                )
            }
        }
        compose.onNodeWithText("Próximamente").assertIsDisplayed()
        compose.onNodeWithText("Una red de barberías").assertIsDisplayed()
        compose.onNodeWithText("13 de diciembre", substring = true).assertIsDisplayed()
    }

    @Test fun `sin noticias se dice`() {
        compose.setContent { BarberTheme { NewsScreen(NewsState(NewsAudience.CLIENTS), onBack = {}) } }
        compose.onNodeWithText("Aún no hay noticias.").assertIsDisplayed()
    }

    @Test fun `el CEO elige a quien y manda, y borra las enviadas`() {
        val sent = mutableListOf<VendorNewsIntent>()
        val item = NewsItem("n1", "Promo", "Mes gratis", at)
        compose.setContent {
            BarberTheme {
                VendorNewsScreen(VendorNewsState(title = "Hola", body = "x", owners = listOf(item)), { sent += it }, onBack = {})
            }
        }
        compose.onNodeWithText("Dueños").performClick()
        compose.onNodeWithText("Mandar noticia").assertIsEnabled().performClick()
        compose.onNodeWithText("Promo").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Borrar «Promo»").performScrollTo().performClick()
        assertEquals(
            listOf(
                VendorNewsIntent.ToggleAudience(NewsAudience.OWNERS),
                VendorNewsIntent.Send,
                VendorNewsIntent.Delete(NewsAudience.OWNERS, "n1")
            ),
            sent
        )
    }

    @Test fun `sin texto no se puede mandar`() {
        compose.setContent { BarberTheme { VendorNewsScreen(VendorNewsState(), {}, onBack = {}) } }
        compose.onNodeWithText("Mandar noticia").assertIsNotEnabled()
    }
}
