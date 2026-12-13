package com.barberia.feature.news.data

import com.barberia.core.common.AppResult
import com.barberia.core.firebase.GatewayError
import com.barberia.feature.news.domain.NewsAudience
import com.barberia.feature.news.domain.NewsFailure
import com.barberia.feature.news.domain.NewsItem
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** NEWS-1: noticias ↔ mapa de Firestore y errores del repositorio. */
class NewsDataTest {
    private val at = Instant.parse("2026-12-13T18:00:00Z")
    private val item = NewsItem("n1", "Próximamente", "Una red de barberías", at)

    private class FakeGateway : NewsGateway {
        val docs = MutableStateFlow<Map<String, Map<String, Any?>?>>(emptyMap())
        var error: GatewayError? = null
        var broken = false
        override fun observe(docId: String): Flow<Map<String, Any?>?> = if (broken) {
            flow {
                throw GatewayError.PermissionDenied()
            }
        } else {
            docs.let { d -> kotlinx.coroutines.flow.flow { emit(d.value[docId]) } }
        }
        override suspend fun read(docId: String): Map<String, Any?>? {
            error?.let { throw it }
            return docs.value[docId]
        }
        override suspend fun write(docId: String, items: List<Map<String, Any?>>) {
            error?.let { throw it }
            docs.value = docs.value + (docId to mapOf("items" to items))
        }
    }

    private val gw = FakeGateway()
    private val repo = FirestoreNewsRepository(gw)

    @Test fun `ida y vuelta y lo danado se ignora`() = runTest {
        assertEquals(item, NewsMapper.fromMap(NewsMapper.toMap(item)))
        assertEquals(null, NewsMapper.fromMap(mapOf("id" to "x")))
        gw.docs.value = mapOf("clients" to mapOf("items" to listOf(NewsMapper.toMap(item), mapOf("basura" to 1))))
        assertEquals(listOf(item), repo.observe(NewsAudience.CLIENTS).first())
        assertEquals(emptyList<NewsItem>(), repo.observe(NewsAudience.OWNERS).first()) // sin documento: sin noticias
    }

    @Test fun `guardar escribe el documento del publico`() = runTest {
        assertEquals(AppResult.Success(Unit), repo.save(NewsAudience.OWNERS, listOf(item)))
        assertEquals(AppResult.Success(listOf(item)), repo.current(NewsAudience.OWNERS))
    }

    @Test fun `errores - sin permiso y sin red, y escuchar con error no truena`() = runTest {
        gw.error = GatewayError.PermissionDenied()
        assertEquals(AppResult.Failure(NewsFailure.NoAccess), repo.save(NewsAudience.CLIENTS, listOf(item)))
        gw.error = GatewayError.Network()
        assertEquals(AppResult.Failure(NewsFailure.Network), repo.current(NewsAudience.CLIENTS))
        gw.broken = true
        assertEquals(emptyList<NewsItem>(), repo.observe(NewsAudience.CLIENTS).first())
    }
}
