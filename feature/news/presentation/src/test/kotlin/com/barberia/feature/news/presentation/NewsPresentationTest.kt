package com.barberia.feature.news.presentation

import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.testing.FakeUserSession
import com.barberia.core.session.testing.user
import com.barberia.feature.news.domain.DeleteNewsUseCase
import com.barberia.feature.news.domain.MarkNewsSeenUseCase
import com.barberia.feature.news.domain.NewsAudience
import com.barberia.feature.news.domain.NewsFailure
import com.barberia.feature.news.domain.NewsItem
import com.barberia.feature.news.domain.ObserveNewsUseCase
import com.barberia.feature.news.domain.PublishNewsUseCase
import com.barberia.feature.news.domain.testing.FakeNewsRepository
import com.barberia.feature.news.domain.testing.FakeNewsSeenStore
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NewsPresentationTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private val now = Instant.parse("2026-12-13T18:00:00Z")
    private val clock = Clock.fixed(now, ZoneId.of("UTC"))
    private val repo = FakeNewsRepository()
    private val seen = FakeNewsSeenStore()
    private val session = FakeUserSession(user())
    private fun news() = NewsViewModel(ObserveSessionUserUseCase(session), ObserveNewsUseCase(repo, seen), MarkNewsSeenUseCase(seen, clock))

    @Test fun `NEWS-1 la campanita cuenta las nuevas de su publico y al abrir la lista quedan vistas`() {
        repo.put(NewsAudience.CLIENTS, listOf(NewsItem("a", "Próximamente", "Red de barberías", now.minusSeconds(60))))
        repo.put(
            NewsAudience.OWNERS,
            listOf(NewsItem("b", "Promo", "x", now.minusSeconds(60)), NewsItem("c", "Otra", "x", now.minusSeconds(90)))
        )
        val bell = news().apply { onIntent(NewsIntent.Watch(NewsAudience.CLIENTS)) }
        assertEquals(1, bell.state.value.feed.unread)
        val owner = news().apply { onIntent(NewsIntent.Watch(NewsAudience.OWNERS)) }
        assertEquals(2, owner.state.value.feed.unread)
        // abrir la lista de clientes
        news().apply {
            onIntent(NewsIntent.Watch(NewsAudience.CLIENTS))
            onIntent(NewsIntent.MarkSeen)
            assertEquals(listOf("Próximamente"), state.value.feed.items.map { it.title })
        }
        assertEquals(0, bell.state.value.feed.unread)
        assertEquals(2, owner.state.value.feed.unread) // las de dueños siguen
    }

    @Test fun `NEWS-1 sin sesion la campanita queda en cero`() {
        session.userFlow.value = null
        repo.put(NewsAudience.CLIENTS, listOf(NewsItem("a", "A", "x", now)))
        assertEquals(0, news().apply { onIntent(NewsIntent.Watch(NewsAudience.CLIENTS)) }.state.value.feed.unread)
    }

    private var n = 0
    private fun composer() = VendorNewsViewModel(
        PublishNewsUseCase(repo, clock) { "n${++n}" },
        DeleteNewsUseCase(repo),
        ObserveNewsUseCase(repo, seen),
        ObserveSessionUserUseCase(session)
    )

    @Test fun `NEWS-1 el CEO escribe, elige a quien y manda, se limpia y la ve en su lista`() {
        val vm = composer()
        assertEquals(setOf(NewsAudience.CLIENTS), vm.state.value.audiences) // por defecto, a clientes
        vm.onIntent(VendorNewsIntent.TitleChanged("Próximamente"))
        vm.onIntent(VendorNewsIntent.BodyChanged("Una red de barberías"))
        vm.onIntent(VendorNewsIntent.ToggleAudience(NewsAudience.OWNERS))
        assertTrue(vm.state.value.canSend)
        vm.onIntent(VendorNewsIntent.Send)
        assertEquals("", vm.state.value.title)
        assertEquals("", vm.state.value.body)
        assertTrue(vm.state.value.sent)
        assertEquals(listOf("Próximamente"), vm.state.value.clients.map { it.title })
        assertEquals(listOf("Próximamente"), vm.state.value.owners.map { it.title })
        vm.onIntent(VendorNewsIntent.Delete(NewsAudience.OWNERS, "n1"))
        assertEquals(emptyList<NewsItem>(), vm.state.value.owners)
        assertEquals(1, vm.state.value.clients.size)
    }

    @Test fun `NEWS-1 sin publico o sin texto no se manda, y un error se ve sin borrar lo escrito`() {
        val vm = composer()
        vm.onIntent(VendorNewsIntent.TitleChanged("Hola"))
        assertTrue(!vm.state.value.canSend) // falta el texto
        vm.onIntent(VendorNewsIntent.BodyChanged("x"))
        vm.onIntent(VendorNewsIntent.ToggleAudience(NewsAudience.CLIENTS)) // quita el único
        assertTrue(!vm.state.value.canSend)
        vm.onIntent(VendorNewsIntent.ToggleAudience(NewsAudience.CLIENTS))
        repo.failure = NewsFailure.NoAccess
        vm.onIntent(VendorNewsIntent.Send)
        assertEquals(NewsFailure.NoAccess, vm.state.value.failure)
        assertEquals("Hola", vm.state.value.title)
    }
}
