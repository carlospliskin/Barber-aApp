package com.barberia.feature.news.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.news.domain.testing.FakeNewsAlertStore
import com.barberia.feature.news.domain.testing.FakeNewsRepository
import com.barberia.feature.news.domain.testing.FakeNewsSeenStore
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** NEWS-1: el CEO manda noticias a clientes y/o dueños; la campanita cuenta las que no han visto. */
class NewsTest {
    private val now = Instant.parse("2026-12-13T18:00:00Z")
    private val clock = Clock.fixed(now, ZoneId.of("UTC"))
    private val repo = FakeNewsRepository()
    private val seen = FakeNewsSeenStore()
    private var n = 0
    private val publish = PublishNewsUseCase(repo, clock) { "n${++n}" }

    @Test fun `publica a los publicos elegidos, la mas nueva primero, sin espacios de mas`() = runTest {
        assertEquals(AppResult.Success(Unit), publish(setOf(NewsAudience.CLIENTS), "  Próximamente ", " Una  red de barberías "))
        assertEquals(AppResult.Success(Unit), publish(setOf(NewsAudience.CLIENTS, NewsAudience.OWNERS), "Promo", "Mes gratis"))
        val clients = repo.items(NewsAudience.CLIENTS)
        assertEquals(listOf("Promo", "Próximamente"), clients.map { it.title })
        assertEquals("Una red de barberías", clients[1].body)
        assertEquals(now, clients[0].at)
        assertEquals(listOf("Promo"), repo.items(NewsAudience.OWNERS).map { it.title })
    }

    @Test fun `valida titulo, texto y publico`() = runTest {
        assertEquals(AppResult.Failure(NewsFailure.InvalidTitle), publish(setOf(NewsAudience.CLIENTS), " ", "x"))
        assertEquals(AppResult.Failure(NewsFailure.InvalidTitle), publish(setOf(NewsAudience.CLIENTS), "x".repeat(61), "x"))
        assertEquals(AppResult.Failure(NewsFailure.InvalidBody), publish(setOf(NewsAudience.CLIENTS), "Hola", ""))
        assertEquals(AppResult.Failure(NewsFailure.InvalidBody), publish(setOf(NewsAudience.CLIENTS), "Hola", "x".repeat(301)))
        assertEquals(AppResult.Failure(NewsFailure.NoAudience), publish(emptySet(), "Hola", "x"))
        assertEquals(0, repo.writes)
    }

    @Test fun `se quedan las ultimas 20`() = runTest {
        repeat(22) { publish(setOf(NewsAudience.OWNERS), "T$it", "x") }
        val items = repo.items(NewsAudience.OWNERS)
        assertEquals(20, items.size)
        assertEquals("T21", items.first().title)
    }

    @Test fun `borrar quita solo esa`() = runTest {
        publish(setOf(NewsAudience.CLIENTS), "A", "x")
        publish(setOf(NewsAudience.CLIENTS), "B", "x")
        assertEquals(AppResult.Success(Unit), DeleteNewsUseCase(repo)(NewsAudience.CLIENTS, "n1"))
        assertEquals(listOf("B"), repo.items(NewsAudience.CLIENTS).map { it.title })
    }

    @Test fun `la campanita cuenta las que llegaron despues de la ultima vez que las vio`() = runTest {
        val observe = ObserveNewsUseCase(repo, seen)
        repo.put(NewsAudience.CLIENTS, listOf(NewsItem("b", "B", "x", now), NewsItem("a", "A", "x", now.minusSeconds(3600))))
        assertEquals(2, observe("cli", NewsAudience.CLIENTS).first().unread) // nunca las ha visto
        MarkNewsSeenUseCase(seen, clock)("cli", NewsAudience.CLIENTS)
        assertEquals(0, observe("cli", NewsAudience.CLIENTS).first().unread)
        repo.put(NewsAudience.CLIENTS, listOf(NewsItem("c", "C", "x", now.plusSeconds(60))) + repo.items(NewsAudience.CLIENTS))
        val feed = observe("cli", NewsAudience.CLIENTS).first()
        assertEquals(1, feed.unread)
        assertEquals(listOf("C", "B", "A"), feed.items.map { it.title })
        assertEquals(3, observe("otro", NewsAudience.CLIENTS).first().unread) // cada usuario lleva su cuenta
    }
}

/** NEWS-2: el aviso al teléfono va por un tema de FCM por público (se manda desde la consola de Firebase). */
class NewsPushTest {
    @Test fun `un tema por publico`() {
        assertEquals("news_clients", NewsAudience.CLIENTS.topic)
        assertEquals("news_owners", NewsAudience.OWNERS.topic)
    }
}

/** NEWS-3: el teléfono revisa solo cada tantas horas y avisa de las noticias que llegaron (sin consola). */
class NewsAlertTest {
    private val t0 = Instant.parse("2026-12-13T18:00:00Z")
    private var now = t0
    private val clock = object : Clock() {
        override fun getZone() = ZoneId.of("UTC")
        override fun withZone(zone: ZoneId?) = this
        override fun instant() = now
    }
    private val repo = FakeNewsRepository()
    private val seen = FakeNewsSeenStore()
    private val store = FakeNewsAlertStore()
    private val check = CheckNewsAlertsUseCase(repo, seen, store, clock)
    private fun item(id: String, minutes: Long) = NewsItem(id, id, "x", t0.plusSeconds(minutes * 60))

    @Test fun `la primera vez solo marca desde cuando, no avisa lo viejo`() = runTest {
        repo.put(NewsAudience.CLIENTS, listOf(item("vieja", -60)))
        assertEquals(AppResult.Success(emptyList<NewsItem>()), check("cli", NewsAudience.CLIENTS))
        assertEquals(t0, store.since("cli", NewsAudience.CLIENTS))
    }

    @Test fun `avisa las nuevas una sola vez`() = runTest {
        check("cli", NewsAudience.CLIENTS)
        repo.put(NewsAudience.CLIENTS, listOf(item("b", 20), item("a", 10), item("vieja", -60)))
        assertEquals(listOf("b", "a"), (check("cli", NewsAudience.CLIENTS) as AppResult.Success).value.map { it.id })
        assertEquals(AppResult.Success(emptyList<NewsItem>()), check("cli", NewsAudience.CLIENTS))
    }

    @Test fun `si ya la vio en la campanita no avisa`() = runTest {
        check("cli", NewsAudience.OWNERS)
        repo.put(NewsAudience.OWNERS, listOf(item("a", 10)))
        now = t0.plusSeconds(30 * 60)
        MarkNewsSeenUseCase(seen, clock)("cli", NewsAudience.OWNERS)
        assertEquals(AppResult.Success(emptyList<NewsItem>()), check("cli", NewsAudience.OWNERS))
    }

    @Test fun `sin red no marca nada`() = runTest {
        check("cli", NewsAudience.CLIENTS)
        repo.put(NewsAudience.CLIENTS, listOf(item("a", 10)))
        repo.failure = NewsFailure.Network
        assertEquals(AppResult.Failure(NewsFailure.Network), check("cli", NewsAudience.CLIENTS))
        repo.failure = null
        assertEquals(1, (check("cli", NewsAudience.CLIENTS) as AppResult.Success).value.size)
    }
}
