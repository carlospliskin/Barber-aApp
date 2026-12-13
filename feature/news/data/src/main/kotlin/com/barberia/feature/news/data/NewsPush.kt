package com.barberia.feature.news.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.barberia.core.common.AppResult
import com.barberia.feature.news.domain.CheckNewsAlertsUseCase
import com.barberia.feature.news.domain.NewsAlertScheduler
import com.barberia.feature.news.domain.NewsAlertStore
import com.barberia.feature.news.domain.NewsAudience
import com.barberia.feature.news.domain.NewsItem
import com.barberia.feature.news.domain.NewsPush
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * NEWS-2: avisos del CEO por FCM (gratis en Spark, sin servidor propio). El teléfono sigue un tema por
 * público y el CEO manda el aviso desde la consola de Firebase → Messaging → tema `news_clients` / `news_owners`.
 * Con el emulador de Firebase (debug/QA) no hay FCM: no se hace nada.
 */
internal class FcmNewsPush(private val context: Context, private val enabled: Boolean) : NewsPush {
    override suspend fun follow(audience: NewsAudience?) {
        if (!enabled) return
        NewsNotifications.ensureChannel(context)
        try {
            val fcm = FirebaseMessaging.getInstance()
            fcm.isAutoInitEnabled = true
            NewsAudience.entries.filter { it != audience }.forEach { fcm.unsubscribeFromTopic(it.topic).await() }
            audience?.let { fcm.subscribeToTopic(it.topic).await() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Sin red o sin Play Services: se reintenta la próxima vez que cambie la sesión o se abra la app.
        }
    }
}

/** NEWS-2: con la app abierta FCM no dibuja el aviso; lo hacemos igual que el sistema. */
class NewsMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val n = message.notification
        NewsNotifications.show(this, n?.title ?: message.data["title"], n?.body ?: message.data["body"])
    }

    override fun onNewToken(token: String) = Unit // los temas siguen con el token nuevo
}

object NewsNotifications {
    const val CHANNEL = "news"
    private const val ID = 4_200

    /** NEWS-3: una noticia, tal cual; varias, cuántas y sus títulos (la más nueva primero). */
    fun textFor(context: Context, fresh: List<NewsItem>): Pair<String, String>? = when (fresh.size) {
        0 -> null

        1 -> fresh[0].title to fresh[0].body

        else -> context.resources.getQuantityString(R.plurals.news_alert_many, fresh.size, fresh.size) to
            fresh.sortedByDescending { it.at }.joinToString(" · ") { it.title }
    }

    fun ensureChannel(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.news_channel), NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    fun show(context: Context, title: String?, body: String?) {
        val t = title?.trim().orEmpty()
        val b = body?.trim().orEmpty()
        if (t.isEmpty() && b.isEmpty()) return
        ensureChannel(context)
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            PendingIntent.getActivity(context, ID, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_news)
            .setContentTitle(t.ifEmpty { context.getString(R.string.news_channel) })
            .setContentText(b)
            .setStyle(NotificationCompat.BigTextStyle().bigText(b))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { context.getSystemService(NotificationManager::class.java).notify(ID, notification) } // sin permiso: nada
    }
}

/** NEWS-3: un solo trabajo por teléfono; cambiar de usuario o de rol lo reemplaza. */
internal class WorkManagerNewsAlertScheduler(private val context: Context) : NewsAlertScheduler {
    override fun start(uid: String, audience: NewsAudience) {
        val request = PeriodicWorkRequestBuilder<NewsAlertWorker>(PERIOD_HOURS, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInputData(workDataOf(KEY_UID to uid, KEY_AUDIENCE to audience.name))
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    override fun stop() {
        WorkManager.getInstance(context).cancelUniqueWork(NAME)
    }

    companion object {
        const val NAME = "news_alerts"
        const val KEY_UID = "uid"
        const val KEY_AUDIENCE = "audience"

        /** Spark: 1 lectura por revisión → 6 al día por teléfono. */
        private const val PERIOD_HOURS = 4L
    }
}

/** NEWS-3: lo guarda el teléfono (no cuesta lecturas). */
internal class PrefsNewsAlertStore(context: Context) : NewsAlertStore {
    private val prefs = context.getSharedPreferences("news_alerts", Context.MODE_PRIVATE)
    private fun key(uid: String, a: NewsAudience) = "since_${uid}_${a.docId}"

    override suspend fun since(uid: String, audience: NewsAudience): Instant? =
        prefs.getLong(key(uid, audience), 0L).takeIf { it > 0 }?.let(Instant::ofEpochMilli)

    override suspend fun save(uid: String, audience: NewsAudience, at: Instant) {
        prefs.edit().putLong(key(uid, audience), at.toEpochMilli()).apply()
    }
}

internal class NewsAlertWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params),
    KoinComponent {

    private val check: CheckNewsAlertsUseCase by inject()

    override suspend fun doWork(): Result {
        val uid = inputData.getString(WorkManagerNewsAlertScheduler.KEY_UID) ?: return Result.success()
        val audience = inputData.getString(WorkManagerNewsAlertScheduler.KEY_AUDIENCE)
            ?.let { n -> NewsAudience.entries.firstOrNull { it.name == n } } ?: return Result.success()
        val fresh = (check(uid, audience) as? AppResult.Success)?.value ?: return Result.success() // se reintenta luego
        NewsNotifications.textFor(applicationContext, fresh)?.let { (t, b) -> NewsNotifications.show(applicationContext, t, b) }
        return Result.success()
    }
}
