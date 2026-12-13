package com.barberia.feature.news.domain

import java.time.Instant
import kotlinx.coroutines.flow.Flow

/** NEWS-1: un documento por público con sus últimas noticias. */
interface NewsRepository {
    /** Las noticias del público, la más nueva primero (1 lectura y caché). */
    fun observe(audience: NewsAudience): Flow<List<NewsItem>>

    /** Las de ahora (para agregar o borrar una sin pisar las demás). */
    suspend fun current(audience: NewsAudience): NewsResult<List<NewsItem>>

    /** Escribe la lista completa (solo el CEO). */
    suspend fun save(audience: NewsAudience, items: List<NewsItem>): NewsResult<Unit>
}

/** NEWS-1: hasta cuándo vio las noticias cada usuario en este teléfono (para la cuenta de la campanita). */
interface NewsSeenStore {
    fun lastSeen(uid: String, audience: NewsAudience): Flow<Instant?>
    suspend fun markSeen(uid: String, audience: NewsAudience, at: Instant)
}

/** NEWS-2: el teléfono sigue el tema de su público (o ninguno sin sesión) para recibir los avisos del CEO. */
interface NewsPush {
    suspend fun follow(audience: NewsAudience?)
}

/** NEWS-3: desde cuándo ya se avisó en este teléfono (por usuario y público). */
interface NewsAlertStore {
    suspend fun since(uid: String, audience: NewsAudience): Instant?
    suspend fun save(uid: String, audience: NewsAudience, at: Instant)
}

/** NEWS-3: el trabajo periódico que revisa las noticias (uno por teléfono). */
interface NewsAlertScheduler {
    fun start(uid: String, audience: NewsAudience)
    fun stop()
}
