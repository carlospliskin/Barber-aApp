package com.barberia.feature.agenda.presentation.agenda

import com.barberia.core.common.AppResult
import com.barberia.core.common.TrackEvent
import com.barberia.core.common.Tracking
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.RepeatableIntent
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.StaffRole
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.BookingResult
import com.barberia.feature.booking.domain.model.ClientTrust
import com.barberia.feature.booking.domain.model.whatsAppNumber
import com.barberia.feature.booking.domain.usecase.AddExtrasUseCase
import com.barberia.feature.booking.domain.usecase.AddTipUseCase
import com.barberia.feature.booking.domain.usecase.AgendaSections
import com.barberia.feature.booking.domain.usecase.ApproveRequestUseCase
import com.barberia.feature.booking.domain.usecase.CancelByStaffUseCase
import com.barberia.feature.booking.domain.usecase.ClientsTrustUseCase
import com.barberia.feature.booking.domain.usecase.DaySummary
import com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.MarkCompletedUseCase
import com.barberia.feature.booking.domain.usecase.MarkNoShowUseCase
import com.barberia.feature.booking.domain.usecase.NoShowOutcome
import com.barberia.feature.booking.domain.usecase.ObserveAgendaUseCase
import com.barberia.feature.booking.domain.usecase.RestoreOutcome
import com.barberia.feature.booking.domain.usecase.RestorePenaltyCancellationsUseCase
import com.barberia.feature.booking.domain.usecase.UndoMarkUseCase
import com.barberia.feature.booking.domain.usecase.agendaSections
import com.barberia.feature.booking.domain.usecase.summarize
import com.barberia.feature.booking.presentation.common.asBookingFailure
import com.barberia.feature.catalog.domain.model.Barber
import com.barberia.feature.catalog.domain.model.Extra
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.usecase.ObserveCatalogUseCase
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

data class AgendaState(
    val tenantId: String? = null,
    /** N1-d: para firmar el aviso por WhatsApp. */
    val shopName: String? = null,
    /** Dueño: puede ver a todos y filtrar. Barbero: solo lo suyo (A2). */
    val canFilter: Boolean = false,
    val barbers: List<Barber> = emptyList(),
    /** PROD-2: productos que el personal puede agregar al cobrar. */
    val extras: List<Extra> = emptyList(),
    /** AG-7: piezas de cada producto (INV-1), para decir cuántas quedan al agregarlo a la cita. */
    val inventory: com.barberia.feature.booking.domain.model.Inventory = com.barberia.feature.booking.domain.model.Inventory.EMPTY,
    /** PROD-2: cita a la que se le están agregando productos (diálogo abierto). */
    val addingExtrasTo: Appointment? = null,
    /** PROD-2: ids elegidos en el diálogo (se puede repetir un producto tocándolo de nuevo tras agregar). */
    val draftExtraIds: List<String> = emptyList(),
    val barberFilter: String? = null,
    val date: LocalDate? = null,
    val appointments: List<Appointment> = emptyList(),
    val summary: DaySummary = summarize(emptyList()),
    val busyId: String? = null,
    val failure: BookingFailure? = null,
    /** F7-9: lo que falló por falta de red, para el botón «Reintentar». */
    val retry: AgendaIntent? = null,
    /** A16-d: sin acceso a la barbería (no se ofrece agendar). Aparte de [failure], que se puede cerrar. */
    val noAccess: Boolean = false,
    /** F7-3: resultado del último no-show que penalizó (para avisar cuántas citas se cancelaron). */
    val penaltyNotice: NoShowOutcome? = null,
    /** F7-2-b: al deshacer el no-show, cuántas citas canceladas por la penalización volvieron. */
    val restoreNotice: RestoreOutcome? = null,
    /** Momento en que se calculó la vista; decide qué acciones se ofrecen (U7). */
    val now: Instant = Instant.EPOCH,
    /** AG-2: para marcar "hoy" en la tira de días. */
    val today: LocalDate? = null,
    /** NS-1: confianza por uid de cliente (las fichas ya leídas). */
    val trust: Map<String, ClientTrust> = emptyMap(),
    /** AG-5: el servicio más corto (lo mínimo que cabe en un hueco); null = sin servicios. */
    val shortestService: Int? = null,
    /** Zona de la barbería (para saber qué ya pasó hoy). */
    val zone: ZoneId = ZoneId.of("America/Mexico_City"),
    /** R-2: la cita elegida para el panel de detalle (tableta); null = la primera del día. */
    val selectedId: String? = null,
    /** MOV-2: diálogo «¿A quién le pasas sus citas?» abierto. */
    val reassignOpen: Boolean = false,
    val reassigning: Boolean = false,
    /** MOV-2: cuántas se pasaron y cuáles no cupieron (se quedan con su barbero para moverlas a mano). */
    val reassignResult: ReassignResult? = null,
    /** TARDE-1: cita cuyo diálogo «¿Cuánto se atrasa?» está abierto. */
    val delaying: Appointment? = null,
    val shifting: Boolean = false,
    val shiftResult: ShiftResult? = null,
    /** PROP-1: cita atendida a la que se le pone propina (diálogo abierto). */
    val tipping: Appointment? = null
) : UiState {
    /**
     * TARDE-1: una cita reservada de hoy que aún no termina (o terminó hace menos de una hora) puede atrasarse: si no
     * ha empezado se corre ella; si ya empezó, se recorren las siguientes que se enciman.
     */
    fun canDelay(a: Appointment): Boolean = a.status == AppointmentStatus.BOOKED && a.date == today &&
        now.isBefore(a.startsAt.plusSeconds((a.endMinute - a.startMinute + DELAY_GRACE_MIN) * 60L))

    /** TARDE-1: qué se recorre y a qué hora si [delaying] se atrasa [minutes]. */
    fun delayPreview(minutes: Int): List<Pair<Appointment, Int>> = delaying?.let {
        com.barberia.feature.booking.domain.usecase.shiftPlan(it, appointments, minutes, includeBase = now.isBefore(it.startsAt))
    }.orEmpty()

    /**
     * MOV-2: barbero enfermo. Solo el dueño, con un barbero elegido en el filtro y citas que aún se pueden mover;
     * se ofrecen los demás barberos activos que trabajan ese día.
     */
    val reassignTargets: List<Barber>
        get() {
            val from = barberFilter ?: return emptyList()
            val d = date ?: return emptyList()
            if (!canFilter || appointments.none { it.barberId == from && canMove(it) }) return emptyList()
            return barbers.filter { it.active && it.id != from && it.worksOn(d) }
        }

    /** R-2: la del detalle: la elegida o, si no está en el día, la de ahora, la siguiente o la última hecha. */
    val selected: Appointment?
        get() = appointments.find { it.id == selectedId }
            ?: sections.let { it.current.firstOrNull() ?: it.upcoming.firstOrNull() ?: it.done.firstOrNull() }

    /** AG-5: el barbero cuyos huecos se ofrecen: el del filtro o el único que hay. */
    val gapBarber: Barber? get() = barberFilter?.let { id -> barbers.find { it.id == id } } ?: barbers.filter { it.active }.singleOrNull()

    /** AG-5: huecos libres del día para agendar ahí (hoy, desde ahora; los días pasados no tienen). */
    val gaps: List<com.barberia.feature.catalog.domain.model.TimeRange>
        get() {
            val d = date ?: return emptyList()
            val t = today ?: return emptyList()
            val barber = gapBarber ?: return emptyList()
            val min = shortestService ?: return emptyList()
            if (d < t) return emptyList()
            val from = if (d == t) LocalDateTime.ofInstant(now, zone).let { it.hour * 60 + it.minute } else null
            return com.barberia.feature.booking.domain.usecase.freeGaps(barber, d, appointments, from, min)
        }

    /**
     * AG-6: cuánto libre queda en el día (desde ahora) y cuántos cortes caben, con el servicio más corto: de todos los
     * barberos activos o del filtrado. Null si no aplica (día pasado, sin servicios o sin nada libre).
     */
    val freeTime: FreeTime?
        get() {
            val d = date ?: return null
            val t = today ?: return null
            val min = shortestService?.takeIf { it > 0 } ?: return null
            if (d < t) return null
            val from = if (d == t) LocalDateTime.ofInstant(now, zone).let { it.hour * 60 + it.minute } else null
            val who = barberFilter?.let { id -> barbers.filter { it.id == id } } ?: barbers.filter { it.active }
            val gaps = who.flatMap { b ->
                com.barberia.feature.booking.domain.usecase.freeGaps(b, d, appointments.filter { it.barberId == b.id }, from, min)
            }
            if (gaps.isEmpty()) return null
            return FreeTime(gaps.sumOf { it.endMinute - it.startMinute }, gaps.sumOf { fitsIn(it) }, min)
        }

    /** AG-7: piezas que quedan de un producto; null si no es producto o el dueño no lo controla. Negativo → 0. */
    fun stockLeft(e: Extra): Int? = if (e.isProduct) inventory.count(e.id)?.coerceAtLeast(0) else null

    /** AG-6: cortes que caben en un hueco con el servicio más corto. */
    fun fitsIn(gap: com.barberia.feature.catalog.domain.model.TimeRange): Int =
        shortestService?.takeIf { it > 0 }?.let { (gap.endMinute - gap.startMinute) / it } ?: 0

    /** NS-1: null = cliente sin cuenta (lo agendó el personal) o ficha aún sin leer. */
    fun trustOf(a: Appointment): ClientTrust? = a.clientUid?.let(trust::get)

    /** AG-2: la semana (lunes a domingo) del día que se ve; se toca un día para ir a él. */
    val week: List<LocalDate>
        get() = date?.let { d -> d.minusDays((d.dayOfWeek.value - 1).toLong()).let { m -> (0L..6L).map(m::plusDays) } }.orEmpty()

    /** AG-2: con un solo barbero no hay qué filtrar. */
    val showFilter: Boolean get() = canFilter && barbers.size > 1

    /** AG-1: "Ahora", "Después" y "Hecho" según la hora. */
    val sections: AgendaSections get() = agendaSections(appointments, now)

    /** PROD-2: solo citas reservadas y si la barbería tiene extras. */
    fun canAddExtras(a: Appointment) = a.status == AppointmentStatus.BOOKED && extras.isNotEmpty()

    /** X2: quedaron citas futuras del penalizado sin cancelar (p. ej. sin red). */
    val hasPendingCancellations: Boolean get() = (penaltyNotice?.failedToCancel ?: 0) > 0

    fun canComplete(a: Appointment) = a.status == AppointmentStatus.BOOKED && !now.isBefore(a.startsAt)

    /** W4: cancelar solo antes de la hora. NS-3: en una cita pedida es «Rechazar». */
    fun canCancel(a: Appointment) = a.isActive && now.isBefore(a.startsAt)

    /** MOV-1: mover (hora, barbero, día o servicio) una cita reservada que aún no empieza. */
    fun canMove(a: Appointment) = a.status == AppointmentStatus.BOOKED && now.isBefore(a.startsAt)

    /** NS-3: aprobar una cita pedida antes de la hora. */
    fun canApprove(a: Appointment) = a.isPending && now.isBefore(a.startsAt)

    /** PROP-1: propina en una cita atendida, una vez. */
    fun canTip(a: Appointment) = a.status == AppointmentStatus.COMPLETED && a.tip == null

    /** F7-2: solo el dueño (el que filtra) y dentro de 15 min. */
    fun canUndo(a: Appointment) = canFilter && a.canUndo(now)

    /** N1-b: avisar por WhatsApp a un cliente sin app, mientras la cita no empiece. */
    fun whatsAppNumber(a: Appointment): String? = a.whatsAppNumber?.takeIf { canCancel(a) }

    fun canNoShow(a: Appointment) = a.status == AppointmentStatus.BOOKED && !now.isBefore(a.startsAt.plus(MarkNoShowUseCase.NO_SHOW_GRACE))
}

/** TARDE-1: minutos que se ofrecen (los horarios van de 15 en 15). */
val DELAY_OPTIONS = listOf(15, 30, 45, 60)

/** TARDE-1: hasta una hora después de su fin todavía se puede recorrer lo que sigue. */
private const val DELAY_GRACE_MIN = 60

/** TARDE-1: cuántas se recorrieron y cuáles no cupieron. */
data class ShiftResult(val moved: Int, val notMoved: List<Appointment>)

/** MOV-2: lo que quedó tras pasar las citas de un barbero a otro. */
data class ReassignResult(val toName: String, val moved: Int, val notMoved: List<Appointment>)

sealed interface AgendaIntent : UiIntent {
    /** MOV-2: pasar las citas del barbero del filtro a otro. */
    data object OpenReassign : AgendaIntent
    data class ReassignTo(val barberId: String) : AgendaIntent
    data object DismissReassign : AgendaIntent

    /** TARDE-1: la cita se atrasa (o el cliente avisa que llega tarde). */
    data class OpenDelay(val id: String) : AgendaIntent
    data class DelayBy(val minutes: Int) : AgendaIntent
    data object DismissDelay : AgendaIntent

    /** PROP-1: propina en pesos enteros. */
    data class OpenTip(val id: String) : AgendaIntent
    data class TipPesos(val pesos: Int) : AgendaIntent
    data object DismissTip : AgendaIntent

    data object PreviousDay : AgendaIntent, RepeatableIntent
    data object NextDay : AgendaIntent, RepeatableIntent
    data object Today : AgendaIntent
    data class SelectDate(val date: LocalDate) : AgendaIntent

    /** R-2: elige la cita del panel de detalle (tableta). */
    data class Select(val id: String) : AgendaIntent
    data class FilterBarber(val barberId: String?) : AgendaIntent
    data class Complete(val id: String) : AgendaIntent
    data class NoShow(val id: String) : AgendaIntent
    data class Cancel(val id: String) : AgendaIntent
    data class Approve(val id: String) : AgendaIntent
    data class Undo(val id: String) : AgendaIntent
    data object DismissFailure : AgendaIntent
    data object Retry : AgendaIntent
    data class OpenAddExtras(val id: String) : AgendaIntent
    data class ToggleDraftExtra(val extraId: String) : AgendaIntent
    data object ConfirmAddExtras : AgendaIntent
    data object DismissAddExtras : AgendaIntent

    /** PROD-2-b: quitar el extra [index] de la cita abierta en el diálogo (agregado por error). */
    data class RemoveExtra(val index: Int) : AgendaIntent
}

sealed interface AgendaEffect : UiEffect

private data class Query(val tenantId: String, val date: LocalDate, val barberId: String?)

@OptIn(ExperimentalCoroutinesApi::class)
class AgendaViewModel(
    observeUser: ObserveSessionUserUseCase,
    private val getBarbershop: GetBarbershopUseCase,
    observeCatalog: ObserveCatalogUseCase,
    observeAgenda: ObserveAgendaUseCase,
    private val complete: MarkCompletedUseCase,
    private val noShow: MarkNoShowUseCase,
    private val cancel: CancelByStaffUseCase,
    private val undo: UndoMarkUseCase,
    private val addExtras: AddExtrasUseCase,
    private val removeExtra: com.barberia.feature.booking.domain.usecase.RemoveExtraUseCase,
    private val clientsTrust: ClientsTrustUseCase,
    private val approve: ApproveRequestUseCase,
    private val restorePenalty: RestorePenaltyCancellationsUseCase,
    private val clock: Clock,
    private val reassign: com.barberia.feature.booking.domain.usecase.ReassignDayUseCase,
    private val shift: com.barberia.feature.booking.domain.usecase.ShiftFollowingUseCase,
    private val addTip: AddTipUseCase,
    observeInventory: com.barberia.feature.booking.domain.usecase.ObserveInventoryUseCase
) : MviViewModel<AgendaState, AgendaIntent, AgendaEffect>(AgendaState()) {

    private var zone: ZoneId = ZoneId.of("America/Mexico_City")
    private val query = MutableStateFlow<Query?>(null)

    init {
        // AG-7: un documento por barbería (INV-1); si no se puede leer, simplemente no se muestran piezas.
        launchInScope {
            observeUser().map { it?.staffTenantId }.distinctUntilChanged()
                .flatMapLatest { t -> if (t == null) emptyFlow() else observeInventory(t).catch { } }
                .collect { inv -> setState { copy(inventory = inv) } }
        }
        launchInScope {
            observeUser()
                .map { u -> Triple(u?.staffTenantId, u?.staffRole, u?.staffBarberId) }
                .distinctUntilChanged()
                .collect { (tenantId, role, barberId) ->
                    if (tenantId == null || role == null) return@collect
                    val shop = (getBarbershop(tenantId) as? AppResult.Success)?.value
                    shop?.let { zone = it.zone }
                    val isOwner = role == StaffRole.OWNER
                    setState { copy(zone = this@AgendaViewModel.zone) }
                    val filter = if (isOwner) null else barberId
                    setState {
                        copy(
                            tenantId = tenantId,
                            shopName = shop?.name,
                            canFilter = isOwner,
                            barberFilter = filter,
                            date = today(),
                            today = today()
                        )
                    }
                    query.value = Query(tenantId, today(), filter)
                }
        }
        launchInScope {
            query.flatMapLatest { q -> if (q == null) emptyFlow() else observeCatalog(q.tenantId).catch { } }
                .collect { c ->
                    setState {
                        copy(
                            barbers = c.barbers,
                            extras = c.bookableExtras,
                            shortestService = c.bookableServices.minOfOrNull { it.durationMinutes }
                        )
                    }
                }
        }
        launchInScope {
            // F7-2-c/U7: con la agenda abierta, la hora avanza sola (aparece "Atendida", se va "Deshacer").
            while (true) {
                delay(TICK_MS)
                setState { copy(now = clock.instant()) }
            }
        }
        launchInScope {
            // A3: solo las citas del día consultado.
            query.flatMapLatest { q ->
                if (q == null) return@flatMapLatest emptyFlow()
                // El catch va adentro: tras un error, cambiar de día o de barbero vuelve a cargar.
                observeAgenda(q.tenantId, q.date, q.barberId).catch { e ->
                    // A16: si se pierde el acceso no se dejan a la vista las citas que quedaron en caché.
                    val f = e.asBookingFailure()
                    setState {
                        copy(
                            failure = f,
                            noAccess = f == BookingFailure.NoAccess,
                            appointments = emptyList(),
                            summary = summarize(emptyList())
                        )
                    }
                }
            }
                .collect { list ->
                    setState {
                        copy(
                            appointments = list,
                            summary = summarize(list),
                            now = clock.instant(),
                            noAccess = false,
                            failure = failure.takeUnless { it == BookingFailure.NoConnection || it == BookingFailure.NoAccess }
                        )
                    }
                    // NS-1: primero se ve la agenda; la confianza llega después.
                    loadTrust(list.mapNotNull { it.clientUid }.toSet() - currentState.trust.keys)
                }
        }
    }

    override suspend fun handleIntent(intent: AgendaIntent) {
        when (intent) {
            AgendaIntent.PreviousDay -> moveTo { it.minusDays(1) }

            AgendaIntent.NextDay -> moveTo { it.plusDays(1) }

            AgendaIntent.Today -> moveTo { today() }

            is AgendaIntent.SelectDate -> moveTo { intent.date }

            is AgendaIntent.Select -> setState { copy(selectedId = intent.id) }

            is AgendaIntent.FilterBarber -> if (currentState.canFilter) {
                setState { copy(barberFilter = intent.barberId) }
                query.value = query.value?.copy(barberId = intent.barberId)
            }

            is AgendaIntent.Complete -> act(intent.id, intent) { a ->
                complete(a).also { if (it is AppResult.Success) Tracking.log(TrackEvent.appointmentCompleted(a.price.cents / 100.0)) }
            }

            is AgendaIntent.NoShow -> act(intent.id, intent) { a ->
                when (val r = noShow(a)) {
                    is AppResult.Success -> {
                        Tracking.log(TrackEvent.appointmentNoShow())
                        a.clientUid?.let { loadTrust(setOf(it)) }
                        if (r.value.penalized) setState { copy(penaltyNotice = r.value) }
                        AppResult.Success(Unit)
                    }

                    is AppResult.Failure -> r
                }
            }

            is AgendaIntent.Cancel -> act(intent.id, intent) { cancel(it) }

            is AgendaIntent.Approve -> act(intent.id, intent) { approve(it) }

            is AgendaIntent.Undo -> if (currentState.canFilter) {
                act(intent.id, intent) { a ->
                    undo(a).also { r ->
                        // si se deshizo el no-show que penalizó, el aviso de penalización ya no es cierto
                        if (r is AppResult.Success && a.status == AppointmentStatus.NO_SHOW) {
                            setState { copy(penaltyNotice = null) }
                            // F7-2-b: vuelven las citas que esa penalización canceló (si su horario sigue libre)
                            val back = (restorePenalty(a) as? AppResult.Success)?.value
                            if (back != null && back.restored + back.slotTaken > 0) setState { copy(restoreNotice = back) }
                            a.clientUid?.let { loadTrust(setOf(it)) }
                        }
                    }
                }
            }

            AgendaIntent.DismissFailure -> setState {
                copy(failure = null, penaltyNotice = null, restoreNotice = null, retry = null, reassignResult = null, shiftResult = null)
            }

            AgendaIntent.OpenReassign -> if (currentState.reassignTargets.isNotEmpty()) {
                setState {
                    copy(reassignOpen = true, reassignResult = null)
                }
            }

            AgendaIntent.DismissReassign -> if (!currentState.reassigning) setState { copy(reassignOpen = false) }

            is AgendaIntent.ReassignTo -> reassignTo(intent.barberId)

            is AgendaIntent.OpenDelay -> currentState.appointments.find { it.id == intent.id }
                ?.takeIf { currentState.canDelay(it) }
                ?.let { a -> setState { copy(delaying = a, shiftResult = null) } }

            AgendaIntent.DismissDelay -> if (!currentState.shifting) setState { copy(delaying = null) }

            is AgendaIntent.DelayBy -> delayBy(intent.minutes)

            is AgendaIntent.OpenTip -> currentState.appointments.find { it.id == intent.id }
                ?.takeIf { currentState.canTip(it) }
                ?.let { a -> setState { copy(tipping = a) } }

            AgendaIntent.DismissTip -> setState { copy(tipping = null) }

            is AgendaIntent.TipPesos -> {
                val a = currentState.tipping ?: return
                val cents = intent.pesos * 100L
                if (cents !in AddTipUseCase.MIN_CENTS..AddTipUseCase.MAX_CENTS) return
                setState { copy(tipping = null) }
                act(a.id) { addTip(it, Money(cents)) }
            }

            AgendaIntent.Retry -> currentState.retry?.let { again ->
                setState { copy(retry = null, failure = null) }
                handleIntent(again)
            }

            is AgendaIntent.OpenAddExtras -> {
                val a = currentState.appointments.find { it.id == intent.id } ?: return
                if (currentState.canAddExtras(a)) setState { copy(addingExtrasTo = a, draftExtraIds = emptyList()) }
            }

            is AgendaIntent.ToggleDraftExtra -> setState {
                copy(
                    draftExtraIds = if (intent.extraId in
                        draftExtraIds
                    ) {
                        draftExtraIds - intent.extraId
                    } else {
                        draftExtraIds + intent.extraId
                    }
                )
            }

            AgendaIntent.DismissAddExtras -> setState { copy(addingExtrasTo = null, draftExtraIds = emptyList()) }

            is AgendaIntent.RemoveExtra -> {
                val a = currentState.addingExtrasTo ?: return
                setState { copy(addingExtrasTo = null, draftExtraIds = emptyList()) }
                act(a.id) { removeExtra(it, intent.index) }
            }

            AgendaIntent.ConfirmAddExtras -> {
                val a = currentState.addingExtrasTo ?: return
                val ids = currentState.draftExtraIds
                setState { copy(addingExtrasTo = null, draftExtraIds = emptyList()) }
                act(a.id) { addExtras(it, ids) }
            }
        }
    }

    /** TARDE-1: recorre la cita (si no ha empezado) y las siguientes que se enciman. */
    private suspend fun delayBy(minutes: Int) {
        val s = currentState
        val a = s.delaying ?: return
        if (minutes !in DELAY_OPTIONS) return
        setState { copy(shifting = true) }
        val r = shift(a, s.appointments, minutes, s.zone)
        setState { copy(shifting = false, delaying = null, shiftResult = ShiftResult(r.moved.size, r.notMoved)) }
    }

    /** MOV-2: una por una a la misma hora; las que no caben se quedan y se dicen. */
    private suspend fun reassignTo(barberId: String) {
        val s = currentState
        val target = s.reassignTargets.find { it.id == barberId } ?: return
        val from = s.barberFilter ?: return
        setState { copy(reassigning = true) }
        val r = reassign(s.appointments.filter { it.barberId == from && s.canMove(it) }, barberId, s.zone)
        setState { copy(reassigning = false, reassignOpen = false, reassignResult = ReassignResult(target.name, r.moved.size, r.notMoved)) }
    }

    /** NS-1: una lectura por cliente nuevo en la vista; lo ya leído se guarda mientras la agenda esté abierta. */
    private suspend fun loadTrust(uids: Set<String>) {
        val tenantId = currentState.tenantId ?: return
        if (uids.isEmpty()) return
        val read = clientsTrust(tenantId, uids, clock.instant())
        setState { copy(trust = trust + read) }
    }

    private fun today(): LocalDate = LocalDateTime.ofInstant(clock.instant(), zone).toLocalDate()

    private fun moveTo(change: (LocalDate) -> LocalDate) {
        val current = currentState.date ?: return
        val next = change(current)
        setState { copy(date = next, selectedId = null) }
        query.value = query.value?.copy(date = next)
    }

    private suspend fun act(id: String, retryWith: AgendaIntent? = null, action: suspend (Appointment) -> BookingResult<Unit>) {
        val appointment = currentState.appointments.find { it.id == id } ?: return
        setState { copy(busyId = id, failure = null, retry = null) }
        // E1: un error inesperado no deja los botones de esa cita bloqueados para siempre.
        val r = try {
            action(appointment)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            onUnexpectedError(e)
            AppResult.Failure(BookingFailure.Unknown(e.message))
        }
        val error = (r as? AppResult.Failure)?.error
        setState { copy(busyId = null, failure = error, retry = retryWith.takeIf { error == BookingFailure.NoConnection }) }
    }

    private companion object {
        const val TICK_MS = 60_000L
    }
}

/** AG-6: lo libre del día: minutos, cuántos cortes caben y de cuántos minutos es el corte más corto. */
data class FreeTime(val minutes: Int, val fits: Int, val serviceMinutes: Int)
