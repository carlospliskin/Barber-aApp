package com.barberia.feature.news.data

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** NEWS-2: con la app abierta, el aviso de FCM se muestra igual (en el canal «Noticias»). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NewsNotificationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test fun `muestra titulo y texto en el canal de noticias`() {
        NewsNotifications.show(context, "Próximamente", "Una red de barberías")
        val nm = context.getSystemService(NotificationManager::class.java)
        assertEquals("Noticias", nm.getNotificationChannel(NewsNotifications.CHANNEL).name)
        val n = shadowOf(nm).allNotifications.single()
        assertEquals("news", n.channelId)
        assertEquals("Próximamente", n.extras.getString("android.title"))
        assertEquals("Una red de barberías", n.extras.getString("android.text"))
    }

    @Test fun `sin titulo ni texto no se muestra nada`() {
        NewsNotifications.show(context, null, " ")
        assertEquals(0, shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications.size)
    }

    @Test fun `NEWS-3 una noticia nueva se avisa tal cual, varias se cuentan`() {
        val at = java.time.Instant.parse("2026-12-13T18:00:00Z")
        val a = com.barberia.feature.news.domain.NewsItem("a", "Promo", "Mes gratis", at)
        val b = com.barberia.feature.news.domain.NewsItem("b", "Próximamente", "Red de barberías", at.plusSeconds(60))
        assertEquals("Promo" to "Mes gratis", NewsNotifications.textFor(context, listOf(a)))
        assertEquals("2 noticias nuevas" to "Próximamente · Promo", NewsNotifications.textFor(context, listOf(b, a)))
        assertEquals(null, NewsNotifications.textFor(context, emptyList()))
    }
}
