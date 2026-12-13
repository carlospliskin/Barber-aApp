package com.barberia.feature.agenda.presentation.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.common.AppResult
import com.barberia.core.designsystem.component.BarberAlert
import com.barberia.core.designsystem.component.BarberAppointmentRow
import com.barberia.core.designsystem.component.BarberButton
import com.barberia.core.designsystem.component.BarberHomeHeader
import com.barberia.core.designsystem.component.BarberSheet
import com.barberia.core.designsystem.component.BarberTile
import com.barberia.core.designsystem.component.BarberTileRow
import com.barberia.core.designsystem.component.StatusTone
import com.barberia.core.designsystem.component.Tone
import com.barberia.core.designsystem.tap.TextButton
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.StaffRole
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.whatsAppNumber
import com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.ObserveAgendaUseCase
import com.barberia.feature.booking.domain.usecase.TodayOverview
import com.barberia.feature.booking.domain.usecase.todayOverview
import com.barberia.feature.booking.presentation.R
import com.barberia.feature.booking.presentation.common.ShopHoursSheet
import com.barberia.feature.booking.presentation.common.Until
import com.barberia.feature.booking.presentation.common.greeting
import com.barberia.feature.booking.presentation.common.headerStatus
import com.barberia.feature.booking.presentation.common.shortLabel
import com.barberia.feature.catalog.domain.model.Barber
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.OpenStatus
import com.barberia.feature.catalog.domain.model.TimeRange
import com.barberia.feature.catalog.domain.model.WeeklySchedule
import com.barberia.feature.catalog.domain.model.countedBarbers
import com.barberia.feature.catalog.domain.model.openStatus
import com.barberia.feature.catalog.domain.model.shopHours
import com.barberia.feature.catalog.domain.usecase.ObserveCatalogUseCase
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.koin.androidx.compose.koinViewModel

data class TodayState(
    val shopName: String? = null,
    val date: LocalDate? = null,
    val isOwner: Boolean = false,
    /** null = todavía no carga. Se guardan las citas y el resumen se calcula con la hora actual (avanza solo). */
    val appointments: List<com.barberia.feature.booking.domain.model.Appointment>? = null,
    val now: Instant = Instant.EPOCH,
    val zone: ZoneId = ZoneId.of("America/Mexico_City"),
    /** HR-1: el catálogo (ya en caché) da el horario de atención; null = aún no carga. */
    val catalog: Catalog? = null,
    /** OWN-2: ubicación del local (LOC-1); null = el dueño aún no la escribe. MAP-1: se abre en el mapa. */
    val location: com.barberia.feature.booking.domain.model.ShopLocation? = null,
    /** OWN-2: tope de barberos del plan (null = aún no carga). */
    val maxBarbers: Int? = null,
    /** PEND-1: citas de días pasados que nadie marcó (solo el dueño), la más vieja primero. */
    val unmarked: List<com.barberia.feature.booking.domain.model.Appointment> = emptyList(),
    /** PROX-1: citas de los próximos días (solo el dueño), la más cercana primero. */
    val coming: List<com.barberia.feature.booking.domain.model.Appointment> = emptyList(),
    /** INV-1: piezas de los productos (solo el dueño la carga). */
    val inventory: com.barberia.feature.booking.domain.model.Inventory = com.barberia.feature.booking.domain.model.Inventory.EMPTY,
    /** FOL-1: hasta cuándo no se vuelve a preguntar por cada cita («Luego» o «Ya llegó»). Vive mientras la app. */
    val snoozed: Map<String, Instant> = emptyMap(),
    /** FOL-1: guardando lo que se contestó. */
    val followBusy: Boolean = false,
    /** FOL-1: no se pudo guardar (sin red, etc.). */
    val followFailed: Boolean = false,
    /** FOL-2: recién contestada, a un cliente sin app se le puede escribir (gracias o reagendar). */
    val followAfter: FollowAfter? = null
) : UiState {
    /**
     * FOL-1: seguimiento al abrir: la cita de hoy más vieja que ya empezó y nadie ha marcado. Si ya terminó se pregunta
     * «¿La atendiste?»; si sigue en su horario, «¿Ya llegó?». Lo pospuesto no se pregunta hasta su hora.
     */
    val followUp: FollowUp?
        get() {
            val open = appointments.orEmpty()
                .filter { it.status == com.barberia.feature.booking.domain.model.AppointmentStatus.BOOKED && !now.isBefore(it.startsAt) }
                .filter { a -> snoozed[a.id]?.let { now.isBefore(it) } != true }
                .sortedBy { it.startsAt }
            val a = open.firstOrNull() ?: return null
            return FollowUp(
                appointment = a,
                ended = !now.isBefore(a.endsAt),
                canNoShow = !now.isBefore(a.startsAt.plus(com.barberia.feature.booking.domain.usecase.MarkNoShowUseCase.NO_SHOW_GRACE)),
                pending = open.size
            )
        }

    /** INV-1: productos con 3 piezas o menos (solo el dueño los ve). */
    val lowStock: List<Pair<com.barberia.feature.catalog.domain.model.Extra, Int>>
        get() = if (isOwner) inventory.low(catalog?.extras.orEmpty()) else emptyList()

    /**
     * CONF-3: citas de clientes con app que empiezan en menos de [UNCONFIRMED_ALERT] y no han confirmado (la más
     * cercana primero). El barbero puede llamarle o tener listo a otro cliente.
     */
    val unconfirmedSoon: List<com.barberia.feature.booking.domain.model.Appointment>
        get() = appointments.orEmpty()
            .filter { it.awaitsConfirmation(now) && !it.startsAt.isAfter(now.plus(UNCONFIRMED_ALERT)) }
            .sortedBy { it.startsAt }

    /** PROX-1: el siguiente día con citas y las de ese día. */
    val nextDay: Pair<LocalDate, List<com.barberia.feature.booking.domain.model.Appointment>>?
        get() = coming.firstOrNull()?.date?.let { d -> d to coming.filter { it.date == d } }

    val address: String? get() = location?.address?.takeIf { it.isNotBlank() }

    /** OWN-2: servicios que hoy se pueden reservar. */
    val activeServices: Int get() = catalog?.services?.count { it.active } ?: 0

    /** OWN-2: barberos que cuentan para el plan (el dueño que atiende no). */
    val countedBarbers: Int get() = catalog?.countedBarbers ?: 0

    /** OWN-1: el dueño también atiende. */
    val ownerWorks: Boolean get() = catalog?.barbers?.firstOrNull { it.owner }?.active == true

    /** HR-1: abierta o cerrada ahora (avanza con [now]). */
    val openStatus: OpenStatus?
        get() = catalog?.let {
            val local = java.time.LocalDateTime.ofInstant(now, zone)
            it.openStatus(local.toLocalDate(), local.hour * 60 + local.minute)
        }

    val overview: TodayOverview? get() = appointments?.let { todayOverview(it, now) }

    /** Minutos que faltan para la siguiente (redondeado hacia arriba); 0 si ya empezó. */
    val minutesToNext: Long?
        get() = overview?.next?.let { maxOf(0L, (Duration.between(now, it.startsAt).seconds + 59) / 60) }
}

/** FOL-1: la pregunta de seguimiento de una cita. [pending] = cuántas faltan por contestar (esta incluida). */
data class FollowUp(
    val appointment: com.barberia.feature.booking.domain.model.Appointment,
    val ended: Boolean,
    val canNoShow: Boolean,
    val pending: Int
)

/** FOL-2: lo que se acaba de marcar de un cliente sin app, con su WhatsApp. */
data class FollowAfter(val appointment: com.barberia.feature.booking.domain.model.Appointment, val attended: Boolean, val number: String)

sealed interface TodayIntent : UiIntent {
    data object DismissFollowAfter : TodayIntent

    /** FOL-1: «Ya llegó, lo estoy atendiendo»: no se pregunta otra vez hasta que termine. */
    data class FollowArrived(val id: String) : TodayIntent

    /** FOL-1: «Luego»: se pregunta otra vez en [FOLLOW_LATER]. */
    data class FollowLater(val id: String) : TodayIntent

    /** FOL-1: «Sí, lo atendí»: la marca atendida (cobrada). */
    data class FollowDone(val id: String) : TodayIntent

    /** FOL-1: «No vino». */
    data class FollowNoShow(val id: String) : TodayIntent

    data object DismissFollowFailure : TodayIntent
}

/** FOL-1: «Luego» vuelve a preguntar en 20 min. */
val FOLLOW_LATER: Duration = Duration.ofMinutes(20)
sealed interface TodayEffect : UiEffect

private data class Who(val tenantId: String, val barberId: String?)

/** Inicio "Hoy": resumen y siguiente cita del día (de toda la barbería para el dueño; del barbero, lo suyo). */
@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModel(
    observeUser: ObserveSessionUserUseCase,
    private val getBarbershop: GetBarbershopUseCase,
    observeAgenda: ObserveAgendaUseCase,
    private val clock: Clock,
    observeCatalog: ObserveCatalogUseCase,
    observeUnmarked: com.barberia.feature.booking.domain.usecase.ObserveUnmarkedUseCase,
    observeInventory: com.barberia.feature.booking.domain.usecase.ObserveInventoryUseCase,
    observeComing: com.barberia.feature.booking.domain.usecase.ObserveComingUseCase,
    private val complete: com.barberia.feature.booking.domain.usecase.MarkCompletedUseCase,
    private val noShow: com.barberia.feature.booking.domain.usecase.MarkNoShowUseCase
) : MviViewModel<TodayState, TodayIntent, TodayEffect>(TodayState(now = clock.instant())) {

    private val who = MutableStateFlow<Pair<Who, LocalDate>?>(null)

    init {
        launchInScope {
            observeUser()
                .map { u -> Triple(u?.staffTenantId, u?.staffRole, u?.staffBarberId) }
                .distinctUntilChanged()
                .collect { (tenantId, role, barberId) ->
                    if (tenantId == null || role == null) return@collect
                    val shop = (getBarbershop(tenantId) as? AppResult.Success)?.value
                    val zone = shop?.zone ?: ZoneId.of("America/Mexico_City")
                    val today = LocalDate.now(clock.withZone(zone))
                    val isOwner = role == StaffRole.OWNER
                    setState {
                        copy(
                            shopName = shop?.name,
                            date = today,
                            isOwner = isOwner,
                            zone = zone,
                            location = shop?.location,
                            maxBarbers = com.barberia.feature.license.domain.LicensePolicy.maxBarbers(shop?.license)
                        )
                    }
                    who.value = Who(tenantId, if (isOwner) null else barberId) to today
                }
        }
        // LOC-2: lo que el dueño cambia en Ajustes (la dirección) se ve en Hoy sin salir de la app.
        launchInScope {
            who.filterNotNull().map { it.first.tenantId }.distinctUntilChanged()
                .flatMapLatest { getBarbershop.observe(it).catch { } }
                .collect { shop -> if (shop != null) setState { copy(shopName = shop.name, location = shop.location) } }
        }
        // PEND-1: el dueño ve las citas de días pasados que siguen sin marcar (un listener, máx. 30 citas).
        launchInScope {
            who.map { w -> w?.takeIf { it.first.barberId == null }?.let { it.first.tenantId to it.second } }
                .distinctUntilChanged()
                .flatMapLatest { w ->
                    if (w == null) flowOf(emptyList()) else observeUnmarked(w.first, w.second).catch { emit(emptyList()) }
                }
                .collect { list -> setState { copy(unmarked = list) } }
        }
        // PROX-1: el dueño ve las citas de los próximos días (para cuando ya no quedan hoy).
        launchInScope {
            who.map { w -> w?.takeIf { it.first.barberId == null }?.let { it.first.tenantId to it.second } }
                .distinctUntilChanged()
                .flatMapLatest { w -> if (w == null) flowOf(emptyList()) else observeComing(w.first, w.second).catch { emit(emptyList()) } }
                .collect { list -> setState { copy(coming = list) } }
        }
        // INV-1: el dueño ve si se le acaban productos (1 documento).
        launchInScope {
            who.map { w -> w?.takeIf { it.first.barberId == null }?.first?.tenantId }.distinctUntilChanged()
                .flatMapLatest { t ->
                    if (t ==
                        null
                    ) {
                        flowOf(com.barberia.feature.booking.domain.model.Inventory.EMPTY)
                    } else {
                        observeInventory(t).catch { }
                    }
                }
                .collect { inv -> setState { copy(inventory = inv) } }
        }
        launchInScope {
            while (true) {
                delay(TICK_MS)
                tick()
            }
        }
        launchInScope {
            who.map { it?.first?.tenantId }.distinctUntilChanged().flatMapLatest { t ->
                if (t == null) emptyFlow() else observeCatalog(t).catch { }
            }.collect { c -> setState { copy(catalog = c) } }
        }
        launchInScope {
            who.flatMapLatest { w ->
                if (w == null) emptyFlow() else observeAgenda(w.first.tenantId, w.second, w.first.barberId).catch { emit(emptyList()) }
            }.collect { list -> setState { copy(appointments = list, now = clock.instant()) } }
        }
    }

    /**
     * Avanza la hora; PROX-1: al pasar la medianoche cambia de día (antes «Hoy» se quedaba en ayer
     * hasta reabrir la app: decía «no hay citas» aunque hoy sí hubiera).
     */
    internal fun tick() {
        val now = clock.instant()
        val today = LocalDate.ofInstant(now, currentState.zone)
        setState { copy(now = now, date = if (date != null) today else null) }
        who.value?.let { (w, day) -> if (day != today) who.value = w to today }
    }

    override suspend fun handleIntent(intent: TodayIntent) {
        when (intent) {
            is TodayIntent.FollowArrived -> find(intent.id)?.let { a -> snooze(a.id, a.endsAt) }
            is TodayIntent.FollowLater -> snooze(intent.id, clock.instant().plus(FOLLOW_LATER))
            is TodayIntent.FollowDone -> mark(intent.id, attended = true) { complete(it) is AppResult.Success }
            is TodayIntent.FollowNoShow -> mark(intent.id, attended = false) { noShow(it) is AppResult.Success }
            TodayIntent.DismissFollowAfter -> setState { copy(followAfter = null) }
            TodayIntent.DismissFollowFailure -> setState { copy(followFailed = false) }
        }
    }

    private fun find(id: String) = currentState.appointments?.find { it.id == id }

    private fun snooze(id: String, until: Instant) = setState { copy(snoozed = snoozed + (id to until), now = clock.instant()) }

    private suspend fun mark(
        id: String,
        attended: Boolean,
        action: suspend (com.barberia.feature.booking.domain.model.Appointment) -> Boolean
    ) {
        val a = find(id) ?: return
        if (currentState.followBusy) return
        setState { copy(followBusy = true, followFailed = false) }
        val ok = action(a)
        // Mientras llega la cita marcada por el listener, no se vuelve a preguntar por ella (si alguien la deshace,
        // se vuelve a preguntar después).
        setState {
            copy(
                followBusy = false,
                followFailed = !ok,
                snoozed = if (ok) snoozed + (id to clock.instant().plus(FOLLOW_LATER)) else snoozed,
                // FOL-2: solo al cliente sin app (del que tenemos teléfono) se le escribe por WhatsApp.
                followAfter = a.whatsAppNumber?.takeIf { ok }?.let { FollowAfter(a, attended, it) }
            )
        }
    }

    private companion object {
        const val TICK_MS = 60_000L
    }
}

/**
 * FOL-1: al abrir (y mientras está abierta), la cita que ya empezó y nadie marcó: «¿Ya llegó?» en su horario,
 * «¿La atendiste?» al terminar. Contestar marca la cita; «Luego» vuelve a preguntar en 20 min.
 */
@Composable
internal fun FollowUpDialog(s: TodayState, onIntent: (TodayIntent) -> Unit) {
    s.followAfter?.let {
        FollowAfterDialog(it, s.shopName, onIntent)
        return
    }
    val f = s.followUp ?: return
    val a = f.appointment
    val later = { onIntent(TodayIntent.FollowLater(a.id)) }
    com.barberia.core.designsystem.component.BarberFormDialog(
        title = if (f.ended) {
            stringResource(R.string.follow_done_title, a.clientName)
        } else {
            stringResource(R.string.follow_arrived_title, a.clientName)
        },
        subtitle = stringResource(R.string.follow_subtitle, TimeRange.label(a.startMinute), a.serviceLabel, a.barberName),
        onDismiss = later,
        confirmText = if (f.ended) {
            stringResource(R.string.follow_done_yes, a.price.label)
        } else {
            stringResource(R.string.follow_arrived_yes)
        },
        onConfirm = {
            onIntent(if (f.ended) TodayIntent.FollowDone(a.id) else TodayIntent.FollowArrived(a.id))
        },
        dismissText = stringResource(R.string.follow_later),
        saving = s.followBusy,
        icon = Icons.Filled.DateRange
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (f.pending > 1) {
                Text(
                    pluralStringResource(R.plurals.follow_pending, f.pending - 1, f.pending - 1),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!f.ended) {
                // Ya llegó y está en la silla: se puede cobrar de una vez.
                com.barberia.core.designsystem.tap.OutlinedButton(
                    onClick = { onIntent(TodayIntent.FollowDone(a.id)) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.follow_done_yes, a.price.label)) }
            }
            com.barberia.core.designsystem.tap.OutlinedButton(
                onClick = { onIntent(TodayIntent.FollowNoShow(a.id)) },
                enabled = f.canNoShow,
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.follow_no_show), color = MaterialTheme.colorScheme.error) }
            if (!f.canNoShow) {
                Text(
                    stringResource(
                        R.string.follow_no_show_from,
                        TimeRange.label(
                            a.startMinute + com.barberia.feature.booking.domain.usecase.MarkNoShowUseCase.NO_SHOW_GRACE.toMinutes().toInt()
                        )
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (s.followFailed) {
                Text(
                    stringResource(R.string.follow_failed),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

/** FOL-2: recién marcada, a un cliente sin app se le escribe por WhatsApp: gracias o para reagendar. */
@Composable
private fun FollowAfterDialog(f: FollowAfter, shopName: String?, onIntent: (TodayIntent) -> Unit) {
    val a = f.appointment
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    val shop = shopName.orEmpty()
    val message = if (f.attended) {
        stringResource(R.string.follow_thanks_message, a.clientName, shop)
    } else {
        stringResource(R.string.follow_reschedule_message, a.clientName, TimeRange.label(a.startMinute), shop)
    }
    val close = { onIntent(TodayIntent.DismissFollowAfter) }
    com.barberia.core.designsystem.component.BarberFormDialog(
        title = if (f.attended) {
            stringResource(R.string.follow_after_done, a.clientName)
        } else {
            stringResource(R.string.follow_after_no_show, a.clientName)
        },
        subtitle = stringResource(R.string.follow_after_hint),
        onDismiss = close,
        confirmText = if (f.attended) stringResource(R.string.follow_send_thanks) else stringResource(R.string.follow_send_reschedule),
        onConfirm = {
            runCatching { uri.openUri(com.barberia.feature.booking.presentation.common.whatsAppLink(f.number, message)) }
            close()
        },
        dismissText = stringResource(R.string.follow_after_close)
    ) {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val DATE = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale.forLanguageTag("es-MX"))

/**
 * Encabezado y tarjetas del día. Las acciones del dueño (agendar, catálogo) las pone quien lo usa en [extraTiles].
 * HOME-1: tarjetas de igual alto ([BarberTileRow]); HOME-2: historial de los cortes de hoy (toca "Cobrado hoy").
 */
@Composable
fun TodayPanel(
    displayName: String,
    onOpenAgenda: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TodayViewModel = koinViewModel(),
    /** Arriba a la derecha del saludo (el dueño pone ahí su QR). */
    headerAction: @Composable () -> Unit = {},
    /** Justo debajo del saludo (el dueño pone ahí sus primeros pasos mientras falten). */
    afterHeader: @Composable () -> Unit = {},
    /** VT-1: desde el historial se llega a las ventas del mes (solo dueño). */
    onOpenSales: (() -> Unit)? = null,
    /** HR-1: desde el horario el dueño va a cambiarlo (horario de cada barbero en el catálogo). */
    onEditHours: (() -> Unit)? = null,
    /** OWN-2: el dueño sin dirección la escribe desde el encabezado (Ajustes). */
    onAddAddress: (() -> Unit)? = null,
    /** PEND-1: abre la agenda en el día de la cita sin marcar más vieja. */
    onOpenAgendaAt: (LocalDate) -> Unit = { onOpenAgenda() },
    /** INV-1: abre el inventario desde el aviso de pocas piezas (null = no se muestra). */
    onOpenInventory: (() -> Unit)? = null,
    /** HOY-1: el dueño toca un barbero en la hoja del horario y va directo a su horario. */
    onEditBarberHours: ((String) -> Unit)? = null,
    extraTiles: @Composable (TodayState) -> Unit = {}
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    var showHistory by rememberSaveable { mutableStateOf(false) }
    var showHours by rememberSaveable { mutableStateOf(false) }
    FollowUpDialog(s, viewModel::onIntent)
    if (showHours) {
        val today = s.date ?: LocalDate.now()
        ShopHoursSheet(s.catalog?.shopHours() ?: WeeklySchedule.EMPTY, today, { showHours = false }) {
            onEditBarberHours?.let { open ->
                BarberHoursToday(s.catalog?.barbers.orEmpty().filter { it.active }, today) { id ->
                    showHours = false
                    open(id)
                }
            }
            onEditHours?.let { edit ->
                BarberButton(stringResource(R.string.shop_hours_edit), {
                    showHours = false
                    edit()
                }, Modifier.fillMaxWidth())
            }
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // HOME-4: la barbería con su estado (abierta/cerrada) y el saludo según la hora.
        val local = java.time.LocalDateTime.ofInstant(s.now, s.zone)
        val context = androidx.compose.ui.platform.LocalContext.current
        BarberHomeHeader(
            shopName = s.shopName,
            greeting = greeting(local, displayName),
            date = s.date?.format(DATE)?.replaceFirstChar(Char::uppercase),
            status = s.openStatus?.headerStatus(local.toLocalDate()),
            onStatusClick = { showHours = true },
            role = stringResource(if (s.isOwner) R.string.role_owner else R.string.role_barber), // OWN-2
            address = s.address,
            addressHint = if (s.isOwner && onAddAddress != null) stringResource(R.string.home_add_address) else null,
            addressAction = s.location?.let { stringResource(R.string.home_open_map) },
            onAddressClick = s.location?.takeIf { s.address != null }?.let { loc ->
                { com.barberia.feature.booking.presentation.common.openMap(context, loc) } // MAP-1
            } ?: onAddAddress,
            action = headerAction
        )
        afterHeader()
        UnmarkedCard(s.unmarked, onOpenAgendaAt)
        UnconfirmedCard(s, onOpenAgenda)
        onOpenInventory?.let { LowStockCard(s.lowStock, it) }
        // PROX-1: sin citas hoy pero sí mañana, tocar la tarjeta abre la agenda en ese día.
        NextCard(s) { s.overview?.next?.let { onOpenAgenda() } ?: s.nextDay?.let { onOpenAgendaAt(it.first) } ?: onOpenAgenda() }
        val overview = s.overview
        val summary = overview?.summary
        BarberTileRow {
            BarberTile(
                title = stringResource(R.string.today_agenda),
                value = (summary?.total ?: 0).toString(),
                subtitle = stringResource(R.string.today_agenda_sub, summary?.pending ?: 0),
                accent = true,
                onClick = onOpenAgenda,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            BarberTile(
                title = stringResource(R.string.today_earned_title),
                value = summary?.earned?.label ?: "$0",
                subtitle = stringResource(R.string.today_of_expected, summary?.expected?.label ?: "$0"),
                accent = true,
                onClick = { showHistory = true },
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
        val done = overview?.done.orEmpty()
        if (done.isNotEmpty()) {
            HistoryCard(done.take(HISTORY_PREVIEW), done.size, s.isOwner, onSeeAll = { showHistory = true })
        }
        extraTiles(s)
    }
    if (showHistory) {
        HistorySheet(
            done = s.overview?.done.orEmpty(),
            earned = s.overview?.summary?.earned?.label ?: "$0",
            showBarber = s.isOwner,
            onOpenSales = onOpenSales?.takeIf { s.isOwner },
            onDismiss = { showHistory = false }
        )
    }
}

private const val HISTORY_PREVIEW = 3

/** HOME-3: la siguiente cita en una franja: hora en un bloque dorado, quién y qué a la derecha. */
@Composable
internal fun NextCard(s: TodayState, onOpenAgenda: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Card(
        onClick = onOpenAgenda,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceVariant, contentColor = cs.onSurface)
    ) {
        val next = s.overview?.next
        if (next == null) {
            val done = s.overview?.done?.size ?: 0
            Column(Modifier.padding(16.dp)) {
                val sum = s.overview?.summary
                Text(
                    when {
                        done == 0 || sum == null -> stringResource(R.string.today_next_none)

                        // FOL-2: el cierre del día de un vistazo: atendidas, no vinieron y lo cobrado.
                        else -> listOfNotNull(
                            stringResource(R.string.today_close),
                            pluralStringResource(R.plurals.today_close_done, sum.completed, sum.completed),
                            sum.noShows.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.today_close_no_shows, it, it) },
                            stringResource(R.string.today_close_earned, sum.earned.label)
                        ).joinToString(" · ")
                    },
                    color = cs.onSurfaceVariant
                )
                // PROX-1: ya no hay hoy, pero sí después: «Mañana: 3 citas · la primera 10:00».
                s.nextDay?.let { (day, list) -> ComingLine(day, list, s.date) }
            }
            return@Card
        }
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(12.dp), color = cs.primary) {
                Text(
                    com.barberia.feature.catalog.domain.model.TimeRange.label(next.startMinute),
                    Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onPrimary
                )
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(
                    when (val u = Until.of(s.minutesToNext ?: 0)) {
                        Until.Now -> stringResource(R.string.today_next_now)

                        is Until.Minutes -> stringResource(R.string.today_next_in, u.n)

                        is Until.HoursMinutes ->
                            if (u.m == 0) {
                                stringResource(R.string.today_next_in_hours, u.h)
                            } else {
                                stringResource(R.string.today_next_in_hours_min, u.h, u.m)
                            }

                        is Until.Hours -> stringResource(R.string.today_next_in_hours, u.n)

                        is Until.Days -> stringResource(R.string.today_next_in_days, u.n)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.primary
                )
                Text(next.clientName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                next.note?.let { n ->
                    // NOTE-1
                    Text(stringResource(R.string.agenda_note, n), style = MaterialTheme.typography.bodySmall, maxLines = 2)
                }
                next.late?.let { l ->
                    // LATE-1
                    Text(
                        stringResource(R.string.agenda_late, l.minutes),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.error
                    )
                }
                val what = if (s.isOwner) "${next.serviceLabel} · ${next.barberName}" else next.serviceLabel
                Text(
                    what,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(next.price.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
        // PROX-1: las que siguen, en filas de una línea; el resto, en la agenda.
        val after = s.overview?.upcoming.orEmpty().filter { it.id != next.id }
        if (after.isNotEmpty()) {
            HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = cs.outlineVariant)
            Text(
                stringResource(R.string.today_upcoming_title),
                Modifier.padding(start = 16.dp, top = 10.dp, bottom = 2.dp),
                style = MaterialTheme.typography.labelMedium,
                color = cs.onSurfaceVariant
            )
            after.take(UPCOMING_PREVIEW).forEach { HistoryRow(it, s.isOwner) }
            val rest = after.size - UPCOMING_PREVIEW
            if (rest > 0) {
                Text(
                    pluralStringResource(R.plurals.today_upcoming_more, rest, rest),
                    Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp, top = 4.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.primary
                )
            } else {
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

private const val UPCOMING_PREVIEW = 4

/** HOME-2: los últimos cortes atendidos hoy. DS-3-b: cada uno es una «FilaCita» con su precio en la pastilla verde. */
@Composable
private fun HistoryCard(done: List<Appointment>, total: Int, showBarber: Boolean, onSeeAll: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.today_history), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = onSeeAll) { Text(stringResource(R.string.today_history_all, total)) }
        }
        done.forEach { DoneRow(it, showBarber) }
    }
}

/** Un corte ya atendido: hora, cliente, servicio (y barbero si lo ve el dueño) y lo cobrado. */
@Composable
private fun DoneRow(a: Appointment, showBarber: Boolean) {
    BarberAppointmentRow(
        time = com.barberia.feature.catalog.domain.model.TimeRange.label(a.startMinute),
        title = a.clientName,
        detail = if (showBarber) "${a.serviceLabel} · ${a.barberName}" else a.serviceLabel,
        status = a.price.label,
        tone = StatusTone.OK
    )
}

@Composable
private fun HistoryRow(a: Appointment, showBarber: Boolean) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            com.barberia.feature.catalog.domain.model.TimeRange.label(a.startMinute),
            Modifier.width(52.dp),
            style = MaterialTheme.typography.labelLarge,
            color = cs.onSurfaceVariant
        )
        Column(Modifier.weight(1f)) {
            Text(a.clientName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (showBarber) "${a.serviceLabel} · ${a.barberName}" else a.serviceLabel,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(a.price.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = cs.primary)
    }
}

/** HOME-2: todo lo cobrado hoy, corte por corte, con el total arriba. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistorySheet(done: List<Appointment>, earned: String, showBarber: Boolean, onOpenSales: (() -> Unit)?, onDismiss: () -> Unit) {
    BarberSheet(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text(stringResource(R.string.today_history), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.today_history_total, done.size, earned),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))
            if (done.isEmpty()) {
                Text(
                    stringResource(R.string.today_history_empty),
                    Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(
                Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                done.forEach { DoneRow(it, showBarber) }
            }
            onOpenSales?.let { open ->
                BarberButton(
                    text = stringResource(R.string.today_month_sales),
                    onClick = {
                        onDismiss()
                        open()
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}

/**
 * PEND-1: citas de días pasados que siguen «agendadas»: nadie dijo si el cliente vino. Antes no había aviso y
 * el dueño no sabía qué pasó con ellas. «Revisar» abre la agenda en el día de la más vieja para marcarlas.
 */
@Composable
private fun UnmarkedCard(unmarked: List<com.barberia.feature.booking.domain.model.Appointment>, onOpen: (LocalDate) -> Unit) {
    val first = unmarked.firstOrNull() ?: return
    // DS-2 «Aviso»: cuántas, la más antigua en una línea y «Revisar».
    BarberAlert(
        title = pluralStringResource(R.plurals.today_unmarked_title, unmarked.size, unmarked.size),
        detail = stringResource(
            R.string.today_unmarked_detail,
            first.date.shortLabel(),
            "%d:%02d".format(first.startMinute / 60, first.startMinute % 60),
            first.clientName
        ),
        action = stringResource(R.string.today_unmarked_review),
        onAction = { onOpen(first.date) },
        icon = Icons.Filled.DateRange,
        tone = Tone.WARNING
    )
}

/** CONF-3: «Ana no ha confirmado · 12:20»: aviso en Hoy (la agenda ya dice «Sin confirmar» en cada cita). */
@Composable
private fun UnconfirmedCard(s: TodayState, onOpen: () -> Unit) {
    val list = s.unconfirmedSoon
    val first = list.firstOrNull() ?: return
    val mins = java.time.Duration.between(s.now, first.startsAt).toMinutes().toInt().coerceAtLeast(1)
    BarberAlert(
        title = pluralStringResource(R.plurals.today_unconfirmed_title, list.size, list.size),
        detail = stringResource(R.string.today_unconfirmed_detail, first.clientName, TimeRange.label(first.startMinute), mins),
        action = stringResource(R.string.today_unconfirmed_action),
        onAction = onOpen,
        icon = Icons.Filled.DateRange,
        tone = Tone.WARNING
    )
}

/** INV-1: productos que se están acabando (3 piezas o menos); «Surtir» lleva a sumar lo que llegue. */
@Composable
private fun LowStockCard(low: List<Pair<com.barberia.feature.catalog.domain.model.Extra, Int>>, onOpen: () -> Unit) {
    if (low.isEmpty()) return
    BarberAlert(
        title = pluralStringResource(R.plurals.today_low_stock_title, low.size, low.size),
        detail = low.take(4).joinToString(" · ") { (p, n) -> "${p.name}: ${n.coerceAtLeast(0)}" },
        action = stringResource(R.string.today_low_stock_action),
        onAction = onOpen,
        icon = Icons.Filled.ShoppingCart,
        tone = Tone.WARNING
    )
}

/** HOY-1: en la hoja del horario, un renglón por barbero con su horario de hoy; tocarlo abre su horario. */
@Composable
internal fun BarberHoursToday(barbers: List<Barber>, today: LocalDate, onOpen: (String) -> Unit) {
    if (barbers.isEmpty()) return
    Text(stringResource(R.string.today_barber_hours_title), style = MaterialTheme.typography.titleMedium)
    barbers.forEach { b ->
        val ranges = b.schedule.days[today.dayOfWeek].orEmpty()
        val label = if (ranges.isEmpty()) {
            stringResource(R.string.shop_hours_closed)
        } else {
            ranges.joinToString(" · ") {
                "${TimeRange.label(it.startMinute)}–" +
                    TimeRange.label(it.endMinute)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(b.name, Modifier.weight(1f))
            TextButton({ onOpen(b.id) }) { Text(label) }
        }
    }
}

/** PROX-1: el siguiente día con citas, para que el dueño no crea que no tiene nada. */
@Composable
private fun ComingLine(day: LocalDate, list: List<com.barberia.feature.booking.domain.model.Appointment>, today: LocalDate?) {
    val whenLabel = if (today != null && day == today.plusDays(1)) {
        stringResource(R.string.today_coming_tomorrow)
    } else {
        day.format(DATE).replaceFirstChar(Char::uppercase)
    }
    Text(
        pluralStringResource(R.plurals.today_coming, list.size, whenLabel, list.size, TimeRange.label(list.first().startMinute)),
        Modifier.padding(top = 6.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )
}

/** CONF-3: con cuánta anticipación se avisa al barbero de una cita sin confirmar. */
private val UNCONFIRMED_ALERT: java.time.Duration = java.time.Duration.ofHours(1)
