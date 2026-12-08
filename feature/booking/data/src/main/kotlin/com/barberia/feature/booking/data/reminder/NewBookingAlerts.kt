package com.barberia.feature.booking.data.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.barberia.core.common.AppResult
import com.barberia.feature.booking.data.R
import com.barberia.feature.booking.domain.repository.StaffAlertScheduler
import com.barberia.feature.booking.domain.repository.StaffAlertStore
import com.barberia.feature.booking.domain.usecase.CheckNewBookingsUseCase
import com.barberia.feature.catalog.domain.model.TimeRange
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/** NT-1: un solo trabajo periódico por teléfono; cambiar de barbería o de rol lo reemplaza. */
internal class WorkManagerStaffAlertScheduler(private val context: Context) : StaffAlertScheduler {
    override fun start(tenantId: String, barberId: String?) {
        val request = PeriodicWorkRequestBuilder<NewBookingWorker>(PERIOD_MIN, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInputData(workDataOf(KEY_TENANT to tenantId, KEY_BARBER to barberId))
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    override fun stop() {
        WorkManager.getInstance(context).cancelUniqueWork(NAME)
    }

    companion object {
        const val NAME = "staff_new_bookings"
        const val KEY_TENANT = "tenantId"
        const val KEY_BARBER = "barberId"
        private const val PERIOD_MIN = 15L
    }
}

/** NT-1: lo guarda el teléfono (no cuesta lecturas). */
internal class PrefsStaffAlertStore(context: Context) : StaffAlertStore {
    private val prefs = context.getSharedPreferences("staff_alerts", Context.MODE_PRIVATE)

    override fun since(): Instant? = prefs.getLong(KEY_SINCE, 0L).takeIf { it > 0 }?.let(Instant::ofEpochMilli)

    override fun seen(): Set<String> = prefs.getStringSet(KEY_SEEN, emptySet()).orEmpty()

    override fun save(since: Instant, seen: Set<String>) {
        prefs.edit().putLong(KEY_SINCE, since.toEpochMilli()).putStringSet(KEY_SEEN, seen).apply()
    }

    private companion object {
        const val KEY_SINCE = "since"
        const val KEY_SEEN = "seen"
    }
}

internal class NewBookingWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params),
    KoinComponent {

    private val check: CheckNewBookingsUseCase by inject()

    override suspend fun doWork(): Result {
        val tenantId = inputData.getString(WorkManagerStaffAlertScheduler.KEY_TENANT) ?: return Result.success()
        val barberId = inputData.getString(WorkManagerStaffAlertScheduler.KEY_BARBER)
        val fresh = when (val r = check(tenantId, barberId)) {
            is AppResult.Success -> r.value
            is AppResult.Failure -> return Result.success() // se reintenta en 15 min
        }
        fresh.forEach { a ->
            val day = a.date.format(DAY).replaceFirstChar(Char::uppercase)
            notify(
                a.id,
                applicationContext.getString(R.string.new_booking_title, a.clientName),
                applicationContext.getString(R.string.new_booking_text, day, TimeRange.label(a.startMinute), a.serviceLabel, a.barberName)
            )
        }
        return Result.success()
    }

    private fun notify(id: String, title: String, text: String) {
        val nm = NotificationManagerCompat.from(applicationContext)
        if (!nm.areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            applicationContext.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(
                    CHANNEL,
                    applicationContext.getString(R.string.new_booking_channel),
                    NotificationManager.IMPORTANCE_HIGH
                )
            )
        }
        val open = applicationContext.packageManager.getLaunchIntentForPackage(applicationContext.packageName)?.let {
            PendingIntent.getActivity(
                applicationContext,
                id.hashCode(),
                it,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL)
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

    private companion object {
        const val CHANNEL = "new_bookings"
        val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.forLanguageTag("es-MX"))
    }
}
