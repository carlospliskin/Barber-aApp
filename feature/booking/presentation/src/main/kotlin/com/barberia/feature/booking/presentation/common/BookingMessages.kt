package com.barberia.feature.booking.presentation.common

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.presentation.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@StringRes
fun BookingFailure.messageRes(): Int = when (this) {
    BookingFailure.SlotTaken -> R.string.booking_error_taken
    BookingFailure.SlotUnavailable -> R.string.booking_error_unavailable
    BookingFailure.ServiceUnavailable -> R.string.booking_error_service
    BookingFailure.StyleUnavailable -> R.string.booking_error_style
    BookingFailure.ExtraUnavailable -> R.string.booking_error_extra
    BookingFailure.BarberUnavailable -> R.string.booking_error_barber
    BookingFailure.TooManyActive -> R.string.booking_error_too_many
    BookingFailure.CancelTooLate -> R.string.booking_error_cancel_late
    BookingFailure.StaffCancelAfterStart -> R.string.booking_error_staff_cancel_late
    BookingFailure.InvalidCode -> R.string.booking_error_code
    BookingFailure.NotShareQr -> R.string.booking_error_not_share_qr
    BookingFailure.HasActiveAppointments -> R.string.booking_error_has_active
    BookingFailure.InvalidQuantity -> R.string.booking_error_quantity
    BookingFailure.TooEarly -> R.string.booking_error_too_early
    is BookingFailure.Penalized -> R.string.booking_error_penalized
    BookingFailure.NoRewardAvailable -> R.string.booking_error_no_reward
    BookingFailure.NotYetVisited -> R.string.clients_referral_waiting
    BookingFailure.NoConnection -> R.string.booking_error_connection
    BookingFailure.NoAccess -> R.string.booking_error_no_access
    BookingFailure.ShopGone -> R.string.booking_error_shop_gone
    BookingFailure.UndoExpired -> R.string.booking_error_undo_expired
    BookingFailure.RewardAlreadyUsed -> R.string.booking_error_reward_used
    BookingFailure.InvalidClient -> R.string.booking_error_invalid_client
    BookingFailure.InvalidZone -> R.string.booking_error_invalid_zone
    BookingFailure.InvalidRewards -> R.string.booking_error_invalid_rewards
    BookingFailure.InvalidLocation -> R.string.booking_error_invalid_location
    BookingFailure.OldNotCancelled -> R.string.booking_error_old_not_cancelled
    BookingFailure.DailyLimit -> R.string.booking_error_daily_limit
    BookingFailure.NotTakingBookings -> R.string.booking_error_not_taking
    else -> R.string.booking_error_unknown
}

private val DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.forLanguageTag("es-MX"))

fun LocalDate.shortLabel(): String = format(DAY).replaceFirstChar { it.uppercase() }

enum class RelativeDay { TODAY, TOMORROW }

/** R-8: partes del día para mostrarlo como calendario ("Mié" · "9" · "dic"); hoy y mañana van marcados. */
data class DayParts(val weekday: String, val day: String, val month: String, val relative: RelativeDay?)

private val ES = Locale.forLanguageTag("es-MX")
private val WEEKDAY = DateTimeFormatter.ofPattern("EEE", ES)
private val MONTH = DateTimeFormatter.ofPattern("MMM", ES)

fun LocalDate.dayParts(today: LocalDate): DayParts = DayParts(
    weekday = format(WEEKDAY).trimEnd('.').replaceFirstChar { it.uppercase() },
    day = dayOfMonth.toString(),
    month = format(MONTH).trimEnd('.'),
    relative = when (this) {
        today -> RelativeDay.TODAY
        today.plusDays(1) -> RelativeDay.TOMORROW
        else -> null
    }
)

/** A16-e: falla real de un Flow (booking o catálogo); "sin conexión" solo si no se sabe más. */
fun Throwable.asBookingFailure(): BookingFailure = when (this) {
    is com.barberia.feature.booking.domain.model.BookingException -> failure

    is com.barberia.feature.catalog.domain.model.CatalogException -> when (failure) {
        com.barberia.feature.catalog.domain.model.CatalogFailure.NotOwner -> BookingFailure.NoAccess
        com.barberia.feature.catalog.domain.model.CatalogFailure.NoConnection -> BookingFailure.NoConnection
        else -> BookingFailure.Unknown(failure.toString())
    }

    else -> BookingFailure.NoConnection
}

/** N1-b: enlace `wa.me` con el mensaje ya escrito (el personal solo toca "enviar"). */
fun whatsAppLink(number: String, message: String): String =
    "https://wa.me/$number?text=" + java.net.URLEncoder.encode(message, Charsets.UTF_8).replace("+", "%20")

/** "Hoy" o "Mañana" en vez del día de la semana cuando aplica. */
@Composable
fun DayParts.weekdayLabel(): String = when (relative) {
    RelativeDay.TODAY -> stringResource(R.string.booking_today)
    RelativeDay.TOMORROW -> stringResource(R.string.booking_tomorrow)
    null -> weekday
}

/** R-4: cuánto falta para una cita, en la unidad que se lee mejor ("en 10 h" en vez de "en 591 min"). */
sealed interface Until {
    data object Now : Until

    data class Minutes(val n: Int) : Until

    /** CNT-1: con menos de [EXACT_HOURS] h se dice exacto: «En 1 h 19 min». */
    data class HoursMinutes(val h: Int, val m: Int) : Until

    data class Hours(val n: Int) : Until

    data class Days(val n: Int) : Until

    companion object {
        private const val HOUR = 60L
        private const val DAY = 24 * HOUR
        private const val EXACT_HOURS = 3

        fun of(minutes: Long): Until = when {
            minutes <= 0 -> Now

            minutes < HOUR -> Minutes(minutes.toInt())

            minutes < EXACT_HOURS * HOUR -> HoursMinutes((minutes / HOUR).toInt(), (minutes % HOUR).toInt())

            // CNT-1: la hora más cercana (antes siempre hacia arriba: 1 h 19 min decía «En 2 h»)
            minutes < DAY -> Hours(((minutes + HOUR / 2) / HOUR).toInt())

            else -> Days((minutes / DAY).toInt())
        }
    }
}

private val SHORT_DATE = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("es-MX"))

/** "16 dic" (penalizado hasta…); lo usan clientes del dueño y la tarjeta de lealtad del cliente. */
fun Instant.dayLabel(zone: ZoneId = ZoneId.of("America/Mexico_City")): String = atZone(zone).format(SHORT_DATE)
