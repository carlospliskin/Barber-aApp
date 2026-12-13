package com.barberia.feature.news.domain

import com.barberia.core.common.AppResult
import java.time.Instant

/** NEWS-1: a quién va una noticia. Cada público es un documento (`news/clients`, `news/owners`). */
enum class NewsAudience(val docId: String) {
    CLIENTS("clients"),
    OWNERS("owners");

    /** NEWS-2: tema de FCM al que se suscribe el teléfono; el CEO manda el aviso a este tema desde la consola. */
    val topic: String get() = "news_$docId"
}

/** NEWS-1: una noticia del CEO. */
data class NewsItem(val id: String, val title: String, val body: String, val at: Instant)

/** NEWS-1: lo que muestra la campanita: las noticias (la más nueva primero) y cuántas no ha visto. */
data class NewsFeed(val items: List<NewsItem>, val unread: Int) {
    companion object {
        val EMPTY = NewsFeed(emptyList(), 0)
    }
}

enum class NewsFailure { InvalidTitle, InvalidBody, NoAudience, NoAccess, Network }

typealias NewsResult<T> = AppResult<NewsFailure, T>

/** NEWS-1: límites (los mismos que las reglas). */
object NewsLimits {
    const val MAX_TITLE = 60
    const val MAX_BODY = 300
    const val KEPT = 20

    fun clean(text: String): String = text.trim().replace(Regex("[ \\t]+"), " ")
}
