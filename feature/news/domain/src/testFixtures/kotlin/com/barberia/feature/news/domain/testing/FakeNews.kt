package com.barberia.feature.news.domain.testing

import com.barberia.core.common.AppResult
import com.barberia.feature.news.domain.NewsAlertStore
import com.barberia.feature.news.domain.NewsAudience
import com.barberia.feature.news.domain.NewsFailure
import com.barberia.feature.news.domain.NewsItem
import com.barberia.feature.news.domain.NewsRepository
import com.barberia.feature.news.domain.NewsResult
import com.barberia.feature.news.domain.NewsSeenStore
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeNewsRepository : NewsRepository {
    private val docs = MutableStateFlow<Map<NewsAudience, List<NewsItem>>>(emptyMap())
    var failure: NewsFailure? = null
    var writes = 0

    fun items(a: NewsAudience) = docs.value[a].orEmpty()
    fun put(a: NewsAudience, items: List<NewsItem>) {
        docs.value = docs.value + (a to items)
    }

    override fun observe(audience: NewsAudience): Flow<List<NewsItem>> = docs.map { it[audience].orEmpty() }

    override suspend fun current(audience: NewsAudience): NewsResult<List<NewsItem>> =
        failure?.let { AppResult.Failure(it) } ?: AppResult.Success(items(audience))

    override suspend fun save(audience: NewsAudience, items: List<NewsItem>): NewsResult<Unit> {
        failure?.let { return AppResult.Failure(it) }
        writes++
        put(audience, items)
        return AppResult.Success(Unit)
    }
}

class FakeNewsSeenStore : NewsSeenStore {
    private val seen = MutableStateFlow<Map<Pair<String, NewsAudience>, Instant>>(emptyMap())
    override fun lastSeen(uid: String, audience: NewsAudience): Flow<Instant?> = seen.map { it[uid to audience] }
    override suspend fun markSeen(uid: String, audience: NewsAudience, at: Instant) {
        seen.value = seen.value + ((uid to audience) to at)
    }
}

class FakeNewsAlertStore : NewsAlertStore {
    private val map = mutableMapOf<Pair<String, NewsAudience>, Instant>()
    override suspend fun since(uid: String, audience: NewsAudience): Instant? = map[uid to audience]
    override suspend fun save(uid: String, audience: NewsAudience, at: Instant) {
        map[uid to audience] = at
    }
}
