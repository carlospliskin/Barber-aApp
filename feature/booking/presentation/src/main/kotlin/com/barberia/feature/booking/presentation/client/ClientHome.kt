package com.barberia.feature.booking.presentation.client

import com.barberia.core.common.AppResult
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.BookingPolicy
import com.barberia.feature.booking.domain.model.CutSuggestion
import com.barberia.feature.booking.domain.model.LastVisit
import com.barberia.feature.booking.domain.model.Revisit
import com.barberia.feature.booking.domain.usecase.AnnounceOnTheWayUseCase
import com.barberia.feature.booking.domain.usecase.CancelAppointmentUseCase
import com.barberia.feature.booking.domain.usecase.CancelReminderUseCase
import com.barberia.feature.booking.domain.usecase.ConfirmAttendanceUseCase
import com.barberia.feature.booking.domain.usecase.JoinBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.LeaveBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.ObserveJoinedBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.ObserveLastVisitUseCase
import com.barberia.feature.booking.domain.usecase.ObserveMyAppointmentsUseCase
import com.barberia.feature.booking.domain.usecase.RememberLastVisitUseCase
import com.barberia.feature.booking.domain.usecase.ShareCodes
import com.barberia.feature.booking.domain.usecase.SyncRemindersUseCase
import com.barberia.feature.booking.domain.usecase.SyncRevisitReminderUseCase
import com.barberia.feature.booking.domain.usecase.acceptsCutPhoto
import com.barberia.feature.booking.presentation.common.asBookingFailure
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.OpenStatus
import com.barberia.feature.catalog.domain.model.WeeklySchedule
import com.barberia.feature.catalog.domain.model.openStatus
import com.barberia.feature.catalog.domain.model.shopHours
import com.barberia.feature.catalog.domain.usecase.ObserveCatalogUseCase
import java.time.Clock
import java.time.LocalDateTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** SUG-1-b: el estilo más pedido con el nombre de su servicio (del catálogo). */
data class PopularCut(val style: com.barberia.feature.booking.domain.model.PopularStyle, val serviceName: String)

data class ClientHomeState(
    /** RATE-1: su última visita atendida, para preguntarle «¿Cómo te fue?»; null = nada que calificar. */
    val toRate: Appointment? = null,
    /** RATE-1: estrellas que acaba de poner (para dar las gracias); null = no ha calificado ahora. */
    val rated: Int? = null,
    val ratingSending: Boolean = false,
    val uid: String? = null,
    val shop: Barbershop? = null,
    val loading: Boolean = true,
    val code: String = "",
    /** REF-1: el cliente que lo invitó (del enlace); se anota al unirse. */
    val referredBy: String? = null,
    val joining: Boolean = false,
    val appointments: List<Appointment> = emptyList(),
    val cancellingId: String? = null,
    /** NS-2: cita que se está confirmando (botón ocupado). */
    val confirmingId: String? = null,
    /** NS-4: avisando «voy en camino» (pidiendo la ubicación o guardando). */
    val announcingId: String? = null,
    /** LATE-1: guardando «Llego N min tarde». */
    val lateSendingId: String? = null,
    /** NS-4: no se pudo saber dónde está (sin permiso o sin señal). */
    val noLocation: Boolean = false,
    /** R-5: cita que el cliente quiere cancelar; se pide confirmar porque no se deshace. */
    val confirmCancel: Appointment? = null,
    val failure: BookingFailure? = null,
    /** Hora con la que se decide qué se ofrece (se actualiza al llegar las citas). */
    val now: java.time.Instant = java.time.Instant.EPOCH,
    val cancelWindow: java.time.Duration = java.time.Duration.ofHours(2),
    /** SUG-1: su último corte en esta barbería (lo guarda el teléfono). */
    val lastVisit: LastVisit? = null,
    /** SUG-1-b: ya se buscó su último corte (si no hay, nunca ha ido). */
    val visitKnown: Boolean = false,
    /** HR-1: catálogo de su barbería (un documento en caché) para el horario y si está abierta. */
    val catalog: Catalog? = null,
    /** CUT-2: la foto del corte que quiere, por cita (solo en este teléfono). */
    val cutPhotos: Map<String, com.barberia.feature.booking.domain.repository.CutPhoto> = emptyMap(),
    /** CUT-2: cita cuya foto se está guardando. */
    val cutPhotoSaving: String? = null,
    /** CUT-2: cita cuya foto no se pudo guardar (se avisa junto a la cita). */
    val cutPhotoFailed: String? = null
) : UiState {
    /** CUT-2: se le puede poner foto (reservada o por aceptar y que no ha terminado). */
    fun acceptsCutPhoto(a: Appointment) = a.acceptsCutPhoto(now)

    val hours: WeeklySchedule? get() = catalog?.shopHours()

    val openStatus: OpenStatus?
        get() = shop?.let { s ->
            catalog?.let {
                val local = LocalDateTime.ofInstant(now, s.zone)
                it.openStatus(local.toLocalDate(), local.hour * 60 + local.minute)
            }
        }

    /** SUG-1: "¿Ya te toca?" cuando no tiene cita reservada. */
    val suggestion: CutSuggestion?
        get() = shop?.let { Revisit.suggest(lastVisit, appointments, LocalDateTime.ofInstant(now, it.zone).toLocalDate()) }

    /** SUG-1-b: el estilo más pedido para quien nunca ha ido, si su servicio sigue en el catálogo. */
    val popular: PopularCut?
        get() {
            val p = Revisit.popular(shop?.popular, lastVisit, visitKnown, appointments) ?: return null
            val service = catalog?.services?.find { it.id == p.serviceId && it.active } ?: return null
            return PopularCut(p, service.name)
        }

    /** B7: el cliente cancela hasta 2 h antes; después ya no se le ofrece (antes daba error al tocar). */
    fun canCancel(a: Appointment) = when {
        a.isPending -> now.isBefore(a.startsAt)

        // NS-3: una solicitud se retira hasta la hora
        else ->
            a.status == com.barberia.feature.booking.domain.model.AppointmentStatus.BOOKED &&
                now.isBefore(a.startsAt.minus(cancelWindow))
    }

    /** NS-4: «Voy en camino» si la barbería puso su ubicación en el mapa (ETA-2: ya confirmó que va). */
    fun canAnnounce(a: Appointment) = shop?.location?.hasCoordinates == true && a.isConfirmed && a.canAnnounce(now)

    /** ETA-1: «¿En cuánto llegas?» (5–20 min) aunque la barbería no tenga mapa. ETA-2: solo si ya confirmó que va. */
    fun canSayEta(a: Appointment) = a.isConfirmed && a.canAnnounce(now)

    /** LATE-1: «Llego 10 / 20 min tarde» que todavía puede avisar. ETA-2: solo si ya confirmó que va. */
    fun lateOptions(a: Appointment) = if (a.isConfirmed) a.lateOptions(now) else emptyList()

    /** NS-2: «Confirmo que voy» en las 3 h previas, una vez. */
    fun canConfirm(a: Appointment) = a.canConfirm(now)

    /** U12: ya pasó la hora (todavía no la marcan): no se dice "faltan menos de 2 horas". */
    fun hasStarted(a: Appointment) = !now.isBefore(a.startsAt)

    /** R-1: la cita grande del inicio: la reservada más cercana que todavía no termina (misma regla que el personal). */
    val next: Appointment?
        get() = appointments
            .filter { it.isActive } // NS-3: también la que pidió y espera aprobación
            .filter { now.isBefore(it.startsAt.plusSeconds((it.endMinute - it.startMinute) * 60L)) }
            .minByOrNull { it.startsAt }

    /** R-1: el resto de "Mis citas", en el orden en que llegan. */
    val others: List<Appointment> get() = next.let { n -> appointments.filter { it.id != n?.id } }

    /** MC-2: las demás citas que siguen en pie (reservadas o pedidas), de la más cercana a la más lejana. */
    val alsoUpcoming: List<Appointment>
        get() = next.let { n ->
            appointments.filter { it.isActive && it.id != n?.id && now.isBefore(it.endsAt) }.sortedBy { it.startsAt }
        }

    /** R-1: minutos que faltan para la próxima (redondeado hacia arriba); 0 si ya empezó. */
    fun minutesToNext(): Long? = next?.let(::minutesTo)

    /** MC-1: minutos que faltan para [a] (redondeado hacia arriba); 0 si ya empezó. */
    fun minutesTo(a: Appointment): Long {
        val secs = java.time.Duration.between(now, a.startsAt).seconds
        return if (secs <= 0) 0 else (secs + 59) / 60
    }

    /** MC-1: «Mis citas»: las que todavía no terminan, de la más cercana a la más lejana. */
    val upcoming: List<Appointment>
        get() = appointments.filter { now.isBefore(it.endsAt) }.sortedBy { it.startsAt }

    /** MC-1: las que ya terminaron y la barbería aún no marca (se ven aparte, en gris). */
    val past: List<Appointment>
        get() = appointments.filter { !now.isBefore(it.endsAt) }.sortedByDescending { it.startsAt }

    /** MC-1: reservada sin confirmar y todavía fuera de las 3 h: desde cuándo podrá confirmar. */
    fun confirmOpensAt(a: Appointment): java.time.Instant? {
        if (a.status != com.barberia.feature.booking.domain.model.AppointmentStatus.BOOKED || a.confirmedAt != null) return null
        val opens = a.startsAt.minus(Appointment.CONFIRM_WINDOW)
        return opens.takeIf { now.isBefore(it) }
    }
}

sealed interface ClientHomeIntent : UiIntent {
    /** RATE-1: de 1 a 5 estrellas. */
    data class RateVisit(val stars: Int) : ClientHomeIntent

    /** RATE-1: «Ahora no». */
    data object SkipRating : ClientHomeIntent

    data object DismissRated : ClientHomeIntent

    data class CodeChanged(val value: String) : ClientHomeIntent
    data object Join : ClientHomeIntent

    /** Q-R: texto del QR escaneado (o del enlace que abrió la app). REF-1: [referredBy], quien invitó; si no, se busca en [text]. */
    data class Scanned(val text: String, val referredBy: String? = null) : ClientHomeIntent
    data object Leave : ClientHomeIntent

    /** R-5: abre la confirmación; [Cancel] es el "sí" del diálogo. */
    data class AskCancel(val appointmentId: String) : ClientHomeIntent
    data object DismissCancel : ClientHomeIntent
    data class Cancel(val appointmentId: String) : ClientHomeIntent
    data object DismissFailure : ClientHomeIntent

    /** NS-2: «Confirmo que voy». */
    data class ConfirmAttendance(val appointmentId: String) : ClientHomeIntent

    /** NS-4: la pantalla pide la ubicación; [lat]/[lng] solo sirven para calcular la distancia (no se guardan). */
    data class StartAnnounce(val appointmentId: String) : ClientHomeIntent
    data class AnnounceOnTheWay(val appointmentId: String, val lat: Double, val lng: Double) : ClientHomeIntent
    data object NoLocation : ClientHomeIntent

    /** ETA-1: «Llego en [minutes] min» sin ubicación. */
    data class AnnounceEta(val appointmentId: String, val minutes: Int) : ClientHomeIntent

    /** LATE-1: «Llego [minutes] min tarde». */
    data class AnnounceLate(val appointmentId: String, val minutes: Int) : ClientHomeIntent

    /** R-1: cada minuto, para que "en N min" de la próxima cita no se quede viejo. */
    data object Tick : ClientHomeIntent

    /** CUT-2: tomó o eligió la foto del corte; [source] es el `content://` que dio la cámara o la galería. */
    data class CutPhotoPicked(val appointmentId: String, val source: String) : ClientHomeIntent

    /** CUT-2: la cámara o la galería no abrió. */
    data class CutPhotoUnavailable(val appointmentId: String) : ClientHomeIntent

    data class RemoveCutPhoto(val appointmentId: String) : ClientHomeIntent
}

sealed interface ClientHomeEffect : UiEffect

@OptIn(ExperimentalCoroutinesApi::class)
class ClientHomeViewModel(
    observeUser: ObserveSessionUserUseCase,
    observeJoined: ObserveJoinedBarbershopUseCase,
    private val join: JoinBarbershopUseCase,
    private val leave: LeaveBarbershopUseCase,
    observeMine: ObserveMyAppointmentsUseCase,
    private val cancel: CancelAppointmentUseCase,
    private val clock: Clock,
    private val syncReminders: SyncRemindersUseCase,
    private val cancelReminder: CancelReminderUseCase,
    policy: BookingPolicy,
    private val rememberLastVisit: RememberLastVisitUseCase,
    private val observeLastVisit: ObserveLastVisitUseCase,
    private val syncRevisit: SyncRevisitReminderUseCase,
    observeCatalog: ObserveCatalogUseCase,
    private val confirmAttendance: ConfirmAttendanceUseCase,
    private val announceOnTheWay: AnnounceOnTheWayUseCase,
    private val announceLate: com.barberia.feature.booking.domain.usecase.AnnounceLateUseCase,
    private val announceEta: com.barberia.feature.booking.domain.usecase.AnnounceEtaUseCase,
    /** SUG-1-c */
    private val restoreLastVisit: com.barberia.feature.booking.domain.usecase.RestoreLastVisitUseCase,
    private val pendingRating: com.barberia.feature.booking.domain.usecase.PendingRatingUseCase,
    private val rateVisit: com.barberia.feature.booking.domain.usecase.RateVisitUseCase,
    private val skipRating: com.barberia.feature.booking.domain.usecase.SkipRatingUseCase,
    /** CUT-2 */
    private val cutPhotos: com.barberia.feature.booking.domain.usecase.CutPhotosUseCase,
    private val attachCutPhoto: com.barberia.feature.booking.domain.usecase.AttachCutPhotoUseCase,
    private val removeCutPhoto: com.barberia.feature.booking.domain.usecase.RemoveCutPhotoUseCase
) : MviViewModel<ClientHomeState, ClientHomeIntent, ClientHomeEffect>(
    ClientHomeState(now = clock.instant(), cancelWindow = java.time.Duration.ofHours(policy.cancelHoursBefore))
) {

    init {
        launchInScope {
            state.map { it.shop?.id }.distinctUntilChanged().flatMapLatest { id ->
                if (id == null) flowOf(null) else observeCatalog(id).catch { emit(Catalog.empty()) }
            }.collect { c -> setState { copy(catalog = c) } }
        }
        launchInScope {
            observeUser()
                .map { it?.uid }
                .distinctUntilChanged()
                .flatMapLatest { uid ->
                    if (uid == null) flowOf(null to null) else observeJoined(uid).map { uid to it }
                }
                .flatMapLatest { (uid, joined) ->
                    val shop = (joined as? AppResult.Success)?.value
                    setState {
                        copy(
                            uid = uid,
                            shop = shop,
                            loading = false,
                            failure = (joined as? AppResult.Failure)?.error ?: failure
                        )
                    }
                    if (uid == null || shop == null) {
                        flowOf(emptyList())
                    } else {
                        // El catch va adentro: tras un error, cambiar de barbería vuelve a cargar.
                        observeMine(shop.id, uid, shop.zone).catch { e ->
                            setState { copy(failure = e.asBookingFailure(), appointments = emptyList()) }
                        }
                    }
                }
                .collect { list ->
                    setState { copy(appointments = list, now = clock.instant()) }
                    syncReminders(list) // R3: también en un teléfono nuevo o tras reinstalar
                    currentState.uid?.let { uid ->
                        val photos = cutPhotos(uid, list)
                        setState { copy(cutPhotos = photos) }
                    }
                    revisit(list)
                }
        }
    }

    /** SUG-1 + REM-1: guarda el último corte, lo muestra y (re)programa el "¿ya te toca?". */
    private suspend fun revisit(list: List<Appointment>) {
        val uid = currentState.uid ?: return
        val shop = currentState.shop ?: return
        restoreLastVisit(uid, shop.id) // SUG-1-c: teléfono nuevo (una vez)
        rememberLastVisit(uid, shop.id, LocalDateTime.ofInstant(clock.instant(), shop.zone).toLocalDate(), list)
        val last = observeLastVisit(uid, shop.id).first()
        setState { copy(lastVisit = last, visitKnown = true) }
        syncRevisit(shop.id, shop.zone, last, list, shop.rewards.revisitDays) // REM-1-b
        // RATE-1: ¿su último corte ya se atendió y no lo ha calificado? (1 lectura, solo si hay qué preguntar)
        if (currentState.toRate == null) {
            val today = LocalDateTime.ofInstant(clock.instant(), shop.zone).toLocalDate()
            val pending = pendingRating(uid, shop.id, today, list.map { it.id }.toSet())
            setState { copy(toRate = pending) }
        }
    }

    override suspend fun handleIntent(intent: ClientHomeIntent) {
        when (intent) {
            is ClientHomeIntent.RateVisit -> {
                val a = currentState.toRate ?: return
                val uid = currentState.uid ?: return
                if (currentState.ratingSending) return
                setState { copy(ratingSending = true) }
                val ok = rateVisit(a, uid, intent.stars) is AppResult.Success
                setState { copy(ratingSending = false, toRate = if (ok) null else toRate, rated = if (ok) intent.stars else null) }
            }

            ClientHomeIntent.SkipRating -> {
                val a = currentState.toRate ?: return
                currentState.uid?.let { skipRating(it, a.tenantId, a.id) }
                setState { copy(toRate = null) }
            }

            ClientHomeIntent.DismissRated -> setState { copy(rated = null) }

            is ClientHomeIntent.CodeChanged -> setState { copy(code = intent.value.uppercase(), failure = null) }

            ClientHomeIntent.DismissFailure -> setState { copy(failure = null) }

            ClientHomeIntent.Tick -> setState { copy(now = clock.instant()) }

            is ClientHomeIntent.CutPhotoPicked -> {
                val appt = currentState.appointments.find { it.id == intent.appointmentId } ?: return
                val uid = currentState.uid ?: return
                setState { copy(cutPhotoSaving = appt.id, cutPhotoFailed = null) }
                val photo = attachCutPhoto(uid, appt, intent.source)
                setState {
                    copy(
                        cutPhotoSaving = null,
                        cutPhotoFailed = if (photo == null) appt.id else null,
                        cutPhotos = if (photo == null) cutPhotos else cutPhotos + (appt.id to photo)
                    )
                }
            }

            is ClientHomeIntent.CutPhotoUnavailable -> setState { copy(cutPhotoFailed = intent.appointmentId) }

            is ClientHomeIntent.RemoveCutPhoto -> {
                val uid = currentState.uid ?: return
                removeCutPhoto(uid, intent.appointmentId)
                setState { copy(cutPhotos = cutPhotos - intent.appointmentId, cutPhotoFailed = null) }
            }

            ClientHomeIntent.Leave -> {
                val uid = currentState.uid ?: return
                val shop = currentState.shop ?: return
                val today = LocalDateTime.ofInstant(clock.instant(), shop.zone).toLocalDate()
                val r = leave(uid, shop.id, today)
                if (r is AppResult.Failure) setState { copy(failure = r.error) }
            }

            is ClientHomeIntent.Scanned -> {
                val code = ShareCodes.fromScan(intent.text) ?: return setState { copy(failure = BookingFailure.NotShareQr) }
                setState { copy(code = code, referredBy = intent.referredBy ?: ShareCodes.referrerFrom(intent.text), failure = null) }
                handleIntent(ClientHomeIntent.Join)
            }

            ClientHomeIntent.Join -> {
                setState { copy(joining = true, failure = null) }
                val uid = currentState.uid ?: return
                val r = join(currentState.code, uid, currentState.referredBy)
                setState {
                    when (r) {
                        is AppResult.Success -> copy(joining = false, shop = r.value, code = "", referredBy = null)
                        is AppResult.Failure -> copy(joining = false, failure = r.error)
                    }
                }
            }

            is ClientHomeIntent.AskCancel -> {
                val appt = currentState.appointments.find { it.id == intent.appointmentId } ?: return
                if (currentState.canCancel(appt)) setState { copy(confirmCancel = appt) }
            }

            ClientHomeIntent.DismissCancel -> setState { copy(confirmCancel = null) }

            is ClientHomeIntent.StartAnnounce -> setState { copy(announcingId = intent.appointmentId, noLocation = false) }

            ClientHomeIntent.NoLocation -> setState { copy(announcingId = null, noLocation = true) }

            is ClientHomeIntent.AnnounceOnTheWay -> {
                val appt = currentState.appointments.find { it.id == intent.appointmentId } ?: return
                val uid = currentState.uid ?: return
                setState { copy(announcingId = appt.id, noLocation = false, now = clock.instant()) }
                val r = announceOnTheWay(appt, uid, currentState.shop?.location, intent.lat, intent.lng)
                setState { copy(announcingId = null, failure = (r as? AppResult.Failure)?.error) }
            }

            is ClientHomeIntent.AnnounceEta -> {
                val appt = currentState.appointments.find { it.id == intent.appointmentId } ?: return
                val uid = currentState.uid ?: return
                setState { copy(announcingId = appt.id, noLocation = false, now = clock.instant()) }
                val r = announceEta(appt, uid, intent.minutes)
                setState { copy(announcingId = null, failure = (r as? AppResult.Failure)?.error) }
            }

            is ClientHomeIntent.AnnounceLate -> {
                val appt = currentState.appointments.find { it.id == intent.appointmentId } ?: return
                val uid = currentState.uid ?: return
                setState { copy(lateSendingId = appt.id, now = clock.instant()) }
                val r = announceLate(appt, uid, intent.minutes)
                setState { copy(lateSendingId = null, failure = (r as? AppResult.Failure)?.error) }
            }

            is ClientHomeIntent.ConfirmAttendance -> {
                val appt = currentState.appointments.find { it.id == intent.appointmentId } ?: return
                val uid = currentState.uid ?: return
                setState { copy(confirmingId = appt.id, now = clock.instant()) }
                val r = confirmAttendance(appt, uid)
                setState { copy(confirmingId = null, failure = (r as? AppResult.Failure)?.error) }
            }

            is ClientHomeIntent.Cancel -> {
                setState { copy(confirmCancel = null) }
                val appt = currentState.appointments.find { it.id == intent.appointmentId } ?: return
                val shop = currentState.shop ?: return
                val uid = currentState.uid ?: return
                setState { copy(cancellingId = appt.id) }
                val r = cancel(appt, shop.zone, uid)
                if (r is AppResult.Success) cancelReminder(appt.id) // R5
                setState { copy(cancellingId = null, failure = (r as? AppResult.Failure)?.error) }
            }
        }
    }
}
