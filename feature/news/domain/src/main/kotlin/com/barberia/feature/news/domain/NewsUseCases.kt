package com.barberia.feature.news.domain

import com.barberia.core.common.AppResult
import java.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/** NEWS-1: el CEO manda una noticia a uno o dos públicos; se guardan las últimas [NewsLimits.KEPT] de cada uno. */
class PublishNewsUseCase(private val repo: NewsRepository, private val clock: Clock, private val newId: () -> String) {
    suspend operator fun invoke(audiences: Set<NewsAudience>, title: String, body: String): NewsResult<Unit> {
        val t = NewsLimits.clean(title)
        val b = NewsLimits.clean(body)
        if (t.isEmpty() || t.length > NewsLimits.MAX_TITLE) return AppResult.Failure(NewsFailure.InvalidTitle)
        if (b.isEmpty() || b.length > NewsLimits.MAX_BODY) return AppResult.Failure(NewsFailure.InvalidBody)
        if (audiences.isEmpty()) return AppResult.Failure(NewsFailure.NoAudience)
        val item = NewsItem(newId(), t, b, clock.instant())
        for (a in audiences.sortedBy { it.ordinal }) {
            val now = when (val r = repo.current(a)) {
                is AppResult.Success -> r.value
                is AppResult.Failure -> return r
            }
            val saved = repo.save(a, (listOf(item) + now).take(NewsLimits.KEPT))
            if (saved is AppResult.Failure) return saved
        }
        return AppResult.Success(Unit)
    }
}

/** NEWS-1: el CEO quita una noticia. */
class DeleteNewsUseCase(private val repo: NewsRepository) {
    suspend operator fun invoke(audience: NewsAudience, id: String): NewsResult<Unit> {
        val now = when (val r = repo.current(audience)) {
            is AppResult.Success -> r.value
            is AppResult.Failure -> return r
        }
        if (now.none { it.id == id }) return AppResult.Success(Unit)
        return repo.save(audience, now.filterNot { it.id == id })
    }
}

/** NEWS-1: las noticias del público y cuántas llegaron después de la última vez que las vio. */
class ObserveNewsUseCase(private val repo: NewsRepository, private val seen: NewsSeenStore) {
    operator fun invoke(uid: String, audience: NewsAudience): Flow<NewsFeed> =
        combine(repo.observe(audience), seen.lastSeen(uid, audience)) { items, last ->
            NewsFeed(items, items.count { last == null || it.at.isAfter(last) })
        }
}

/** NEWS-1: al abrir la lista, la campanita queda en cero. */
class MarkNewsSeenUseCase(private val seen: NewsSeenStore, private val clock: Clock) {
    suspend operator fun invoke(uid: String, audience: NewsAudience) = seen.markSeen(uid, audience, clock.instant())
}

/**
 * NEWS-3: qué noticias avisar en el teléfono: las que llegaron después del último aviso y que no ha visto en
 * la campanita. La primera vez solo marca desde cuándo (no avisa lo viejo). 1 lectura por revisión.
 */
class CheckNewsAlertsUseCase(
    private val repo: NewsRepository,
    private val seen: NewsSeenStore,
    private val store: NewsAlertStore,
    private val clock: Clock
) {
    suspend operator fun invoke(uid: String, audience: NewsAudience): NewsResult<List<NewsItem>> {
        val since = store.since(uid, audience)
        if (since == null) {
            store.save(uid, audience, clock.instant())
            return AppResult.Success(emptyList())
        }
        val items = when (val r = repo.current(audience)) {
            is AppResult.Success -> r.value
            is AppResult.Failure -> return r
        }
        val lastSeen = seen.lastSeen(uid, audience).first()
        val cut = if (lastSeen != null && lastSeen.isAfter(since)) lastSeen else since
        val fresh = items.filter { it.at.isAfter(cut) }
        if (fresh.isNotEmpty()) store.save(uid, audience, fresh.maxOf { it.at })
        return AppResult.Success(fresh)
    }
}
