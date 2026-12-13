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
import com.barberia.core.common.AppResult
import com.barberia.feature.booking.data.R
import com.barberia.feature.booking.domain.model.NightSummary
import com.barberia.feature.booking.domain.repository.BookingRepository
import com.barberia.feature.booking.domain.repository.OwnerNightSummaryScheduler
import com.barberia.feature.booking.domain.usecase.TomorrowSummaryUseCase
import com.barberia.feature.catalog.domain.model.TimeRange
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * PROX-2 (cliente): a las 10 p.m. de la noche anterior vuelve a leer sus citas de mañana (1 lectura por cita; sin red, la
 * caché). Si ya no queda ninguna vigente, no avisa.
 */
internal class ClientNightSummaryWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params),
    KoinComponent {

    private val bookings: BookingRepository by inject()

    override suspend fun doWork(): Result {
        val tenantId = inputData.getString(WorkManagerReminderScheduler.KEY_TENANT) ?: return Result.success()
        val ids = inputData.getStringArray(WorkManagerReminderScheduler.KEY_IDS).orEmpty()
        val list = ids.mapNotNull { id ->
            when (val r = bookings.appointment(tenantId, id)) {
                is AppResult.Success -> r.value
                is AppResult.Failure -> return Result.retry()
            }
        }
        val s = NightSummary.of(list) ?: return Result.success()
        val a = s.first
        val res = applicationContext.resources
        notifyNight(
            applicationContext,
            "night_client_$tenantId",
            res.getQuantityString(R.plurals.night_client_title, s.count, s.count),
            applicationContext.getString(R.string.night_client_text, a.serviceLabel, a.barberName, TimeRange.label(a.startMinute))
        )
        return Result.success()
    }
}

/** PROX-2 (dueño): un trabajo único que corre a las 10 p.m. y se vuelve a programar para la noche siguiente. */
internal class WorkManagerOwnerNightSummary(private val context: Context) : OwnerNightSummaryScheduler {
    override fun start(tenantId: String) = schedule(context, tenantId, ExistingWorkPolicy.KEEP)

    override fun stop() {
        WorkManager.getInstance(context).cancelUniqueWork(NAME)
    }

    companion object {
        const val NAME = "owner_night_summary"
        const val KEY_TENANT = "tenantId"

        /** La zona es la de todas las barberías (ZONA-1). */
        private val ZONE: ZoneId = ZoneId.of("America/Mexico_City")

        fun schedule(context: Context, tenantId: String, policy: ExistingWorkPolicy) {
            val delay = Duration.between(Instant.now(), NightSummary.nextRun(Instant.now(), ZONE)).toMillis()
            val request = OneTimeWorkRequestBuilder<OwnerNightSummaryWorker>()
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(KEY_TENANT to tenantId))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(NAME, policy, request)
        }
    }
}

internal class OwnerNightSummaryWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params),
    KoinComponent {

    private val tomorrow: TomorrowSummaryUseCase by inject()

    override suspend fun doWork(): Result {
        val tenantId = inputData.getString(WorkManagerOwnerNightSummary.KEY_TENANT) ?: return Result.success()
        (tomorrow(tenantId) as? AppResult.Success)?.value?.let { s ->
            val a = s.first
            notifyNight(
                applicationContext,
                "night_owner_$tenantId",
                applicationContext.resources.getQuantityString(R.plurals.night_owner_title, s.count, s.count),
                applicationContext.getString(R.string.night_owner_text, a.clientName, a.barberName, TimeRange.label(a.startMinute))
            )
        }
        // la noche siguiente (REPLACE: este mismo trabajo ya terminó)
        WorkManagerOwnerNightSummary.schedule(applicationContext, tenantId, ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }
}

private const val CHANNEL = "night_summary"

private fun notifyNight(context: Context, id: String, title: String, text: String) {
    val nm = NotificationManagerCompat.from(context)
    if (!nm.areNotificationsEnabled()) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.night_channel), NotificationManager.IMPORTANCE_DEFAULT)
        )
    }
    val open = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
        PendingIntent.getActivity(context, id.hashCode(), it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
    val notification = NotificationCompat.Builder(context, CHANNEL)
        .setSmallIcon(R.drawable.ic_stat_reminder)
        .setContentTitle(title)
        .setContentText(text)
        .setStyle(NotificationCompat.BigTextStyle().bigText(text))
        .setContentIntent(open)
        .setAutoCancel(true)
        .build()
    @Suppress("MissingPermission") // comprobado arriba con areNotificationsEnabled()
    nm.notify(id.hashCode(), notification)
}
