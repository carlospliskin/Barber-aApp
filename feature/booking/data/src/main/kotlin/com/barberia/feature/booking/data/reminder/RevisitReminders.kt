package com.barberia.feature.booking.data.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.barberia.feature.booking.data.R
import com.barberia.feature.booking.domain.model.LastVisit
import com.barberia.feature.booking.domain.repository.RevisitReminderScheduler
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit

/** REM-1: un trabajo único por barbería; volver a programarlo lo reemplaza (sin duplicados). */
internal class WorkManagerRevisitScheduler(private val context: Context) : RevisitReminderScheduler {
    override fun schedule(tenantId: String, at: Instant, visit: LastVisit) {
        val delay = Duration.between(Instant.now(), at).toMillis().coerceAtLeast(0)
        val request = OneTimeWorkRequestBuilder<RevisitWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(KEY_TENANT to tenantId, KEY_LABEL to visit.label))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(name(tenantId), ExistingWorkPolicy.REPLACE, request)
    }

    override fun cancel(tenantId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(name(tenantId))
    }

    companion object {
        const val KEY_TENANT = "tenantId"
        const val KEY_LABEL = "label"
        fun name(tenantId: String) = "revisit_$tenantId"
    }
}

/**
 * REM-1: "¿Ya te toca?". No lee Firestore: si el cliente reserva, el inicio lo cancela al ver la cita
 * nueva. Al tocarlo abre la app, donde la tarjeta del corte sugerido lleva a reservar.
 */
internal class RevisitWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val tenantId = inputData.getString(WorkManagerRevisitScheduler.KEY_TENANT) ?: return Result.success()
        val label = inputData.getString(WorkManagerRevisitScheduler.KEY_LABEL).orEmpty()
        val nm = NotificationManagerCompat.from(applicationContext)
        if (!nm.areNotificationsEnabled()) return Result.success()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            applicationContext.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, applicationContext.getString(R.string.revisit_channel), NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val open = applicationContext.packageManager.getLaunchIntentForPackage(applicationContext.packageName)?.let {
            PendingIntent.getActivity(
                applicationContext,
                tenantId.hashCode(),
                it,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }
        val text = applicationContext.getString(R.string.revisit_text, label)
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_reminder)
            .setContentTitle(applicationContext.getString(R.string.revisit_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        @Suppress("MissingPermission") // comprobado arriba con areNotificationsEnabled()
        nm.notify(("revisit_$tenantId").hashCode(), notification)
        return Result.success()
    }

    private companion object {
        const val CHANNEL = "revisit_reminders"
    }
}
