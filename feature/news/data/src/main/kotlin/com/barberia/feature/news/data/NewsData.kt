package com.barberia.feature.news.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.barberia.core.common.AppResult
import com.barberia.core.firebase.GatewayError
import com.barberia.core.firebase.ReadMeter
import com.barberia.core.firebase.firebaseCall
import com.barberia.core.firebase.read
import com.barberia.core.firebase.toGatewayError
import com.barberia.feature.news.domain.NewsAudience
import com.barberia.feature.news.domain.NewsFailure
import com.barberia.feature.news.domain.NewsItem
import com.barberia.feature.news.domain.NewsRepository
import com.barberia.feature.news.domain.NewsResult
import com.barberia.feature.news.domain.NewsSeenStore
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

/** NEWS-1: lo mínimo de Firestore: `news/{clients|owners}` con `items` y `updatedAt` (servidor). */
interface NewsGateway {
    fun observe(docId: String): Flow<Map<String, Any?>?>
    suspend fun read(docId: String): Map<String, Any?>?
    suspend fun write(docId: String, items: List<Map<String, Any?>>)
}

internal class FirestoreNewsGateway(private val db: FirebaseFirestore) : NewsGateway {
    private fun doc(id: String) = db.collection("news").document(id)

    override fun observe(docId: String): Flow<Map<String, Any?>?> = callbackFlow {
        val registration = doc(docId).addSnapshotListener { snapshot, error ->
            ReadMeter.listened(snapshot)
            if (error != null) close(error.toGatewayError()) else trySend(snapshot?.data)
        }
        awaitClose { registration.remove() }
    }

    override suspend fun read(docId: String) = firebaseCall { doc(docId).read().data }

    override suspend fun write(docId: String, items: List<Map<String, Any?>>) = firebaseCall {
        doc(docId).set(mapOf("items" to items, "updatedAt" to FieldValue.serverTimestamp())).await()
        Unit
    }
}

/** NEWS-1: noticia ↔ mapa. La fecha va como Timestamp en Firestore e Instant en el dominio. */
object NewsMapper {
    fun toMap(n: NewsItem): Map<String, Any?> = mapOf("id" to n.id, "title" to n.title, "body" to n.body, "at" to n.at)

    fun fromMap(m: Map<*, *>): NewsItem? {
        val id = m["id"] as? String ?: return null
        val title = m["title"] as? String ?: return null
        val body = m["body"] as? String ?: return null
        val at = when (val v = m["at"]) {
            is Instant -> v
            is Timestamp -> Instant.ofEpochSecond(v.seconds, v.nanoseconds.toLong())
            else -> return null
        }
        return NewsItem(id, title, body, at)
    }

    fun listFrom(doc: Map<String, Any?>?): List<NewsItem> =
        (doc?.get("items") as? List<*>).orEmpty().mapNotNull { (it as? Map<*, *>)?.let(::fromMap) }

    /** Firestore guarda Timestamp, no Instant. */
    internal fun forFirestore(n: NewsItem): Map<String, Any?> = toMap(n) + ("at" to Timestamp(n.at.epochSecond, n.at.nano))
}

class FirestoreNewsRepository(private val gateway: NewsGateway, private val forStore: (NewsItem) -> Map<String, Any?> = NewsMapper::toMap) :
    NewsRepository {
    // Una noticia que no llega no debe tumbar el inicio: sin permiso o sin red, sin noticias.
    override fun observe(audience: NewsAudience): Flow<List<NewsItem>> =
        gateway.observe(audience.docId).map(NewsMapper::listFrom).catch { e ->
            if (e is CancellationException) throw e else emit(emptyList())
        }

    override suspend fun current(audience: NewsAudience): NewsResult<List<NewsItem>> = attempt {
        NewsMapper.listFrom(gateway.read(audience.docId))
    }

    override suspend fun save(audience: NewsAudience, items: List<NewsItem>): NewsResult<Unit> = attempt {
        gateway.write(audience.docId, items.map(forStore))
    }

    private suspend fun <T> attempt(block: suspend () -> T): NewsResult<T> = try {
        AppResult.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: GatewayError.PermissionDenied) {
        AppResult.Failure(NewsFailure.NoAccess)
    } catch (e: GatewayError) {
        AppResult.Failure(NewsFailure.Network)
    }
}

private val Context.newsPrefs by preferencesDataStore(name = "news_prefs")

/** NEWS-1: hasta cuándo vio las noticias cada usuario (en el teléfono; 0 lecturas). */
internal class DataStoreNewsSeenStore(private val context: Context) : NewsSeenStore {
    private fun key(uid: String, a: NewsAudience) = longPreferencesKey("news_seen_${uid}_${a.docId}")

    override fun lastSeen(uid: String, audience: NewsAudience): Flow<Instant?> =
        context.newsPrefs.data.map { p -> p[key(uid, audience)]?.let(Instant::ofEpochMilli) }

    override suspend fun markSeen(uid: String, audience: NewsAudience, at: Instant) {
        context.newsPrefs.edit { it[key(uid, audience)] = at.toEpochMilli() }
    }
}

val newsDataModule = module {
    single<NewsGateway> { FirestoreNewsGateway(get()) }
    single<NewsRepository> { FirestoreNewsRepository(get(), NewsMapper::forFirestore) }
    single<NewsSeenStore> { DataStoreNewsSeenStore(androidContext()) }
    single<com.barberia.feature.news.domain.NewsAlertStore> { PrefsNewsAlertStore(androidContext()) } // NEWS-3
    single<com.barberia.feature.news.domain.NewsAlertScheduler> { WorkManagerNewsAlertScheduler(androidContext()) }
    factory { com.barberia.feature.news.domain.CheckNewsAlertsUseCase(get(), get(), get(), get()) }
    single<com.barberia.feature.news.domain.NewsPush> {
        FcmNewsPush(androidContext(), enabled = !get<com.barberia.core.firebase.FirebaseConfig>().usesEmulator)
    }
}
