package com.barberia.feature.news.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import com.barberia.feature.news.domain.NewsAudience
import com.barberia.feature.news.domain.NewsPush
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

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
