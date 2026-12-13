package com.barberia.feature.news.presentation

import com.barberia.core.common.AppResult
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.RepeatableIntent
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.feature.news.domain.DeleteNewsUseCase
import com.barberia.feature.news.domain.MarkNewsSeenUseCase
import com.barberia.feature.news.domain.NewsAudience
import com.barberia.feature.news.domain.NewsFailure
import com.barberia.feature.news.domain.NewsFeed
import com.barberia.feature.news.domain.NewsItem
import com.barberia.feature.news.domain.NewsLimits
import com.barberia.feature.news.domain.ObserveNewsUseCase
import com.barberia.feature.news.domain.PublishNewsUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

// ── Campanita y lista (cliente o dueño) ─────────────────────────────────────

data class NewsState(val audience: NewsAudience? = null, val feed: NewsFeed = NewsFeed.EMPTY) : UiState

sealed interface NewsIntent : UiIntent {
    /** De qué público son las noticias de esta pantalla (inicio del cliente o del dueño). */
    data class Watch(val audience: NewsAudience) : NewsIntent

    /** Al abrir la lista: la campanita queda en cero. */
    data object MarkSeen : NewsIntent
}

sealed interface NewsEffect : UiEffect

/** NEWS-1: las noticias del público y cuántas no ha visto este usuario (1 lectura y caché). */
@OptIn(ExperimentalCoroutinesApi::class)
class NewsViewModel(
    observeUser: ObserveSessionUserUseCase,
    private val observeNews: ObserveNewsUseCase,
    private val markSeen: MarkNewsSeenUseCase
) : MviViewModel<NewsState, NewsIntent, NewsEffect>(NewsState()) {
    private val audience = MutableStateFlow<NewsAudience?>(null)
    private var uid: String? = null

    init {
        launchInScope {
            combine(observeUser().map { it?.uid }, audience) { u, a -> u to a }
                .flatMapLatest { (u, a) ->
                    uid = u
                    if (u == null || a == null) flowOf(NewsFeed.EMPTY) else observeNews(u, a)
                }
                .collect { f -> setState { copy(feed = f) } }
        }
    }

    override suspend fun handleIntent(intent: NewsIntent) {
        when (intent) {
            is NewsIntent.Watch -> {
                audience.value = intent.audience
                setState { copy(audience = intent.audience) }
            }

            NewsIntent.MarkSeen -> {
                val u = uid ?: return
                val a = currentState.audience ?: return
                markSeen(u, a)
            }
        }
    }
}

// ── Panel del CEO: escribir y mandar ────────────────────────────────────────

data class VendorNewsState(
    val title: String = "",
    val body: String = "",
    val audiences: Set<NewsAudience> = setOf(NewsAudience.CLIENTS),
    val sending: Boolean = false,
    val sent: Boolean = false,
    val failure: NewsFailure? = null,
    val clients: List<NewsItem> = emptyList(),
    val owners: List<NewsItem> = emptyList()
) : UiState {
    val canSend: Boolean
        get() = !sending && audiences.isNotEmpty() &&
            NewsLimits.clean(title).length in 1..NewsLimits.MAX_TITLE && NewsLimits.clean(body).length in 1..NewsLimits.MAX_BODY
}

sealed interface VendorNewsIntent : UiIntent {
    data class TitleChanged(val text: String) :
        VendorNewsIntent,
        RepeatableIntent
    data class BodyChanged(val text: String) :
        VendorNewsIntent,
        RepeatableIntent
    data class ToggleAudience(val audience: NewsAudience) : VendorNewsIntent
    data object Send : VendorNewsIntent
    data class Delete(val audience: NewsAudience, val id: String) : VendorNewsIntent
    data object DismissFailure : VendorNewsIntent
}

sealed interface VendorNewsEffect : UiEffect

/** NEWS-1: el CEO escribe una noticia, elige a quién (clientes, dueños o ambos) y ve y borra las enviadas. */
@OptIn(ExperimentalCoroutinesApi::class)
class VendorNewsViewModel(
    private val publish: PublishNewsUseCase,
    private val delete: DeleteNewsUseCase,
    observeNews: ObserveNewsUseCase,
    observeUser: ObserveSessionUserUseCase
) : MviViewModel<VendorNewsState, VendorNewsIntent, VendorNewsEffect>(VendorNewsState()) {
    init {
        launchInScope {
            observeUser().map { it?.uid }.flatMapLatest { u ->
                if (u == null) {
                    emptyFlow()
                } else {
                    combine(observeNews(u, NewsAudience.CLIENTS), observeNews(u, NewsAudience.OWNERS)) { c, o -> c.items to o.items }
                }
            }.collect { (c, o) -> setState { copy(clients = c, owners = o) } }
        }
    }

    override suspend fun handleIntent(intent: VendorNewsIntent) {
        when (intent) {
            is VendorNewsIntent.TitleChanged -> setState { copy(title = intent.text.take(NewsLimits.MAX_TITLE), sent = false) }

            is VendorNewsIntent.BodyChanged -> setState { copy(body = intent.text.take(NewsLimits.MAX_BODY), sent = false) }

            is VendorNewsIntent.ToggleAudience -> setState {
                copy(
                    audiences = if (intent.audience in
                        audiences
                    ) {
                        audiences - intent.audience
                    } else {
                        audiences + intent.audience
                    },
                    sent = false
                )
            }

            VendorNewsIntent.Send -> {
                val s = currentState
                if (!s.canSend) return
                setState { copy(sending = true, failure = null) }
                when (val r = publish(s.audiences, s.title, s.body)) {
                    is AppResult.Success -> setState { copy(sending = false, sent = true, title = "", body = "") }
                    is AppResult.Failure -> setState { copy(sending = false, failure = r.error) }
                }
            }

            is VendorNewsIntent.Delete -> (delete(intent.audience, intent.id) as? AppResult.Failure)?.let { f ->
                setState { copy(failure = f.error) }
            }

            VendorNewsIntent.DismissFailure -> setState { copy(failure = null) }
        }
    }
}
