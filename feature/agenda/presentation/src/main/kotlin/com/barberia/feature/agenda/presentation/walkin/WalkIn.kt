package com.barberia.feature.agenda.presentation.walkin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.common.AppResult
import com.barberia.core.common.PhoneInput
import com.barberia.core.common.TrackEvent
import com.barberia.core.common.Tracking
import com.barberia.core.designsystem.component.BarberAvatarOption
import com.barberia.core.designsystem.component.BarberButton
import com.barberia.core.designsystem.component.BarberChip
import com.barberia.core.designsystem.component.BarberDayTile
import com.barberia.core.designsystem.component.BarberFailureDialog
import com.barberia.core.designsystem.component.BarberNotice
import com.barberia.core.designsystem.component.BarberNoticeCard
import com.barberia.core.designsystem.component.BarberTextField
import com.barberia.core.designsystem.component.BarberTopBar
import com.barberia.core.designsystem.component.Tone
import com.barberia.core.mvi.CollectEffects
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.StaffRole
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.WalkInRequest
import com.barberia.feature.booking.domain.usecase.BookWalkInUseCase
import com.barberia.feature.booking.domain.usecase.GetAvailableSlotsUseCase
import com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase
import com.barberia.feature.booking.presentation.R
import com.barberia.feature.booking.presentation.common.StepHeader
import com.barberia.feature.booking.presentation.common.asBookingFailure
import com.barberia.feature.booking.presentation.common.dayParts
import com.barberia.feature.booking.presentation.common.messageRes
import com.barberia.feature.booking.presentation.common.shortLabel
import com.barberia.feature.booking.presentation.common.weekdayLabel
import com.barberia.feature.catalog.domain.model.Barber
import com.barberia.feature.catalog.domain.model.Service
import com.barberia.feature.catalog.domain.model.TimeRange
import com.barberia.feature.catalog.domain.usecase.ObserveCatalogUseCase
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import org.koin.androidx.compose.koinViewModel

// ── MVI ──────────────────────────────────────────────────────────────────────

data class WalkInState(
    val tenantId: String? = null,
    val zone: ZoneId? = null,
    /** Dueño: elige barbero. Barbero: solo en su propia agenda (las reglas lo exigen). */
    val canChooseBarber: Boolean = false,
    val services: List<Service> = emptyList(),
    val barbers: List<Barber> = emptyList(),
    val dates: List<LocalDate> = emptyList(),
    val name: String = "",
    val phone: String = "",
    val selectedServiceId: String? = null,
    val selectedBarberId: String? = null,
    val selectedDate: LocalDate? = null,
    val slots: List<Int> = emptyList(),
    val slotsLoading: Boolean = false,
    val selectedSlot: Int? = null,
    val isBooking: Boolean = false,
    val failure: BookingFailure? = null,
    /** WI-3: ya llegó el catálogo (antes no se decide si falta configurarlo). */
    val catalogLoaded: Boolean = false,
    /** MOV-1: se está moviendo esta cita (mismo cliente; no se escribe nombre). */
    val moving: MoveSource? = null
) : UiState {
    /** MOV-1: lo elegido es igual a como ya estaba la cita. */
    val unchanged: Boolean
        get() = moving?.let {
            it.serviceId == selectedServiceId && it.barberId == selectedBarberId && it.date == selectedDate &&
                it.startMinute == selectedSlot
        } == true

    fun isSelectable(date: LocalDate) = selectedBarberId == null || barbers.find { it.id == selectedBarberId }?.worksOn(date) == true

    val canConfirm: Boolean get() = selectedSlot != null && (moving != null || name.isNotBlank()) && !isBooking && !unchanged

    /** WI-1: con un solo barbero no se pregunta (se elige solo). */
    val showBarberPicker: Boolean get() = canChooseBarber && barbers.size > 1

    /** WI-3: sin servicios o sin barberos con horario no hay nada que agendar: se manda al catálogo. */
    val needsSetup: Boolean get() = catalogLoaded && (services.isEmpty() || barbers.isEmpty())

    /** WI-2: qué falta para poder ver las horas. */
    val missing: WalkInMissing? get() = when {
        selectedServiceId == null -> WalkInMissing.SERVICE
        selectedBarberId == null -> WalkInMissing.BARBER
        else -> null
    }
}

enum class WalkInMissing { SERVICE, BARBER }

/** MOV-1: la cita que se mueve, tal como está (llega desde la agenda). */
data class MoveSource(
    val appointmentId: String,
    val clientName: String,
    val serviceId: String,
    val barberId: String,
    val date: LocalDate,
    val startMinute: Int,
    val endMinute: Int
) {
    /** Sus bloques cuentan como libres en su mismo barbero y día. */
    fun releases(barberId: String, date: LocalDate): Set<Int> =
        if (barberId == this.barberId && date == this.date) (startMinute until endMinute step 5).toSet() else emptySet()
}

sealed interface WalkInIntent : UiIntent {
    data class NameChanged(val value: String) : WalkInIntent
    data class PhoneChanged(val value: String) : WalkInIntent
    data class SelectService(val id: String) : WalkInIntent
    data class SelectBarber(val id: String) : WalkInIntent
    data class SelectDate(val date: LocalDate) : WalkInIntent
    data class SelectSlot(val minute: Int) : WalkInIntent

    /** AG-5: llega desde un hueco de la agenda: día, barbero y hora ya elegidos (la hora, en cuanto haya servicio). */
    data class Prefill(val date: LocalDate, val barberId: String?, val minute: Int) : WalkInIntent

    /** MOV-1: mover una cita: llega con su servicio, barbero, día y hora elegidos. */
    data class StartMove(val source: MoveSource) : WalkInIntent
    data object Confirm : WalkInIntent
}

sealed interface WalkInEffect : UiEffect {
    data object Booked : WalkInEffect
}

/** N1: el personal agenda a quien llama o llega al local (sin cuenta en la app). */
class WalkInViewModel(
    observeUser: ObserveSessionUserUseCase,
    private val getBarbershop: GetBarbershopUseCase,
    private val observeCatalog: ObserveCatalogUseCase,
    private val getSlots: GetAvailableSlotsUseCase,
    private val book: BookWalkInUseCase,
    private val clock: Clock,
    private val move: com.barberia.feature.booking.domain.usecase.MoveAppointmentUseCase
) : MviViewModel<WalkInState, WalkInIntent, WalkInEffect>(WalkInState()) {

    /** AG-5: el hueco de la agenda; se aplica cuando llega el catálogo. */
    private var prefill: WalkInIntent.Prefill? = null

    /** AG-5: la hora del hueco, que se elige sola en cuanto esté entre las horas libres. */
    private var wantedSlot: Int? = null

    init {
        launchInScope {
            observeUser()
                .map { u -> Triple(u?.staffTenantId, u?.staffRole, u?.staffBarberId) }
                .distinctUntilChanged()
                .collect { (tenantId, role, barberId) ->
                    if (tenantId == null || role == null) return@collect
                    val zone = (getBarbershop(tenantId) as? AppResult.Success)?.value?.zone ?: DEFAULT_ZONE
                    val today = LocalDateTime.ofInstant(clock.instant(), zone).toLocalDate()
                    val isOwner = role == StaffRole.OWNER
                    setState {
                        copy(
                            tenantId = tenantId,
                            zone = zone,
                            canChooseBarber = isOwner,
                            selectedBarberId = if (isOwner) null else barberId,
                            dates = (0 until DAYS_SHOWN).map { today.plusDays(it.toLong()) },
                            selectedDate = today
                        )
                    }
                    observeCatalog(tenantId)
                        .catch { e -> setState { copy(failure = e.asBookingFailure()) } }
                        .firstOrNull() // con error el flujo termina vacío: first() lanzaba NoSuchElementException
                        ?.let { c ->
                            val services = c.bookableServices
                            val barbers = c.bookableBarbers
                            setState {
                                copy(
                                    services = services,
                                    barbers = barbers,
                                    catalogLoaded = true,
                                    // WI-1: si solo hay uno, ya va elegido
                                    selectedServiceId = selectedServiceId ?: services.singleOrNull()?.id,
                                    selectedBarberId = selectedBarberId ?: barbers.singleOrNull()?.id?.takeIf { canChooseBarber }
                                )
                            }
                            if (prefill != null) applyPrefill() else select { firstWorkingDate() }
                        }
                }
        }
    }

    override suspend fun handleIntent(intent: WalkInIntent) {
        when (intent) {
            is WalkInIntent.NameChanged -> setState { copy(name = intent.value, failure = null) }

            is WalkInIntent.PhoneChanged -> setState { copy(phone = PhoneInput.clean(intent.value), failure = null) }

            is WalkInIntent.SelectService -> select { copy(selectedServiceId = intent.id) }

            // WI-5: si el barbero no trabaja el día elegido, se pasa a su siguiente día de trabajo.
            is WalkInIntent.SelectBarber -> if (currentState.canChooseBarber) {
                wantedSlot = null
                select {
                    copy(selectedBarberId = intent.id).firstWorkingDate()
                }
            }

            is WalkInIntent.SelectDate -> if (currentState.isSelectable(intent.date)) {
                wantedSlot = null
                select { copy(selectedDate = intent.date) }
            }

            is WalkInIntent.SelectSlot -> setState { copy(selectedSlot = intent.minute.takeIf { it in slots }) }

            is WalkInIntent.Prefill -> {
                prefill = intent
                if (currentState.catalogLoaded) applyPrefill()
            }

            is WalkInIntent.StartMove -> {
                val m = intent.source
                setState { copy(moving = m, name = m.clientName, selectedServiceId = m.serviceId) }
                prefill = WalkInIntent.Prefill(m.date, m.barberId, m.startMinute)
                if (currentState.catalogLoaded) applyPrefill()
            }

            WalkInIntent.Confirm -> confirm()
        }
    }

    /** AG-5: el barbero del hueco solo si el dueño puede elegirlo (el barbero agenda en lo suyo). */
    private suspend fun applyPrefill() {
        val p = prefill ?: return
        prefill = null
        wantedSlot = p.minute
        select {
            copy(
                selectedDate = p.date.takeIf { it in dates } ?: selectedDate,
                selectedBarberId = p.barberId?.takeIf { id -> canChooseBarber && barbers.any { it.id == id } } ?: selectedBarberId
            )
        }
    }

    private fun WalkInState.firstWorkingDate(): WalkInState {
        val date = selectedDate
        if (date != null && isSelectable(date) && hasTimeOn(date)) return this
        return copy(
            selectedDate = dates.firstOrNull {
                isSelectable(it) && hasTimeOn(it)
            } ?: dates.firstOrNull { isSelectable(it) } ?: date
        )
    }

    /**
     * NOC-1: hoy solo vale como día que se elige solo si todavía cabe el servicio (el elegido o el más corto) en el
     * turno de alguien; a las 11:30 de la noche abre en el siguiente día. Se puede volver a «Hoy» tocándolo.
     */
    private fun WalkInState.hasTimeOn(date: LocalDate): Boolean {
        val now = LocalDateTime.ofInstant(clock.instant(), zone ?: DEFAULT_ZONE)
        if (date != now.toLocalDate()) return true
        val minutes =
            services.find { it.id == selectedServiceId }?.durationMinutes ?: services.minOfOrNull { it.durationMinutes } ?: return true
        val who = barbers.filter { selectedBarberId == null || it.id == selectedBarberId }
        return who.any { it.hasTimeLeft(date, now.hour * 60 + now.minute, minutes) }
    }

    private suspend fun select(change: WalkInState.() -> WalkInState) {
        setState { change().copy(selectedSlot = null, slots = emptyList(), failure = null) }
        loadSlots()
    }

    private suspend fun loadSlots() {
        val s = currentState
        val tenantId = s.tenantId ?: return
        val zone = s.zone ?: return
        val serviceId = s.selectedServiceId ?: return
        val barberId = s.selectedBarberId ?: return
        val date = s.selectedDate ?: return
        setState { copy(slotsLoading = true) }
        val r = getSlots(tenantId, zone, barberId, serviceId, date, forStaff = true, release = s.moving?.releases(barberId, date).orEmpty())
        setState {
            when (r) {
                is AppResult.Success -> copy(slotsLoading = false, slots = r.value, selectedSlot = wantedSlot?.takeIf { it in r.value })
                is AppResult.Failure -> copy(slotsLoading = false, failure = r.error)
            }
        }
    }

    private suspend fun confirm() {
        val s = currentState
        if (!s.canConfirm) return
        s.moving?.let { m ->
            val req = com.barberia.feature.booking.domain.usecase.MoveRequest(
                s.selectedDate ?: return,
                s.selectedBarberId ?: return,
                s.selectedServiceId ?: return,
                s.selectedSlot ?: return,
                s.zone ?: return
            )
            setState { copy(isBooking = true, failure = null) }
            return finish(move.byId(s.tenantId ?: return, m.appointmentId, req))
        }
        val req = WalkInRequest(
            s.tenantId ?: return,
            s.zone ?: return,
            s.name,
            s.phone.ifBlank { null },
            s.selectedBarberId ?: return,
            s.selectedServiceId ?: return,
            s.selectedDate ?: return,
            s.selectedSlot ?: return
        )
        setState { copy(isBooking = true, failure = null) }
        val r = book(req)
        if (r is AppResult.Success) Tracking.log(TrackEvent.walkInCreated(byOwner = s.canChooseBarber))
        finish(r)
    }

    private suspend fun finish(r: AppResult<BookingFailure, *>) {
        when (r) {
            is AppResult.Success -> {
                setState { copy(isBooking = false) }
                sendEffect(WalkInEffect.Booked)
            }

            is AppResult.Failure -> {
                setState { copy(isBooking = false, failure = r.error, selectedSlot = null) }
                if (r.error == BookingFailure.SlotTaken || r.error == BookingFailure.SlotUnavailable) loadSlots()
            }
        }
    }

    private companion object {
        const val DAYS_SHOWN = 14
        val DEFAULT_ZONE: ZoneId = ZoneId.of("America/Mexico_City")
    }
}

// ── UI ───────────────────────────────────────────────────────────────────────

@Composable
fun WalkInRoute(
    onDone: () -> Unit,
    onBack: () -> Unit,
    onOpenCatalog: () -> Unit,
    prefill: WalkInIntent.Prefill? = null,
    move: MoveSource? = null,
    viewModel: WalkInViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // AG-5 / MOV-1: desde un hueco o desde «Mover» de la agenda (una sola vez, aunque gire la pantalla).
    androidx.compose.runtime.saveable.rememberSaveable {
        prefill?.let(viewModel::onIntent)
        move?.let { viewModel.onIntent(WalkInIntent.StartMove(it)) }
        true
    }
    CollectEffects(viewModel.effects) { if (it == WalkInEffect.Booked) onDone() }
    WalkInScreen(state, viewModel::onIntent, onBack, onOpenCatalog)
}

/**
 * WI: pasos numerados como la reserva del cliente. Lo que solo tiene una opción no se pregunta, las horas
 * dicen qué falta para verlas y el botón de agendar siempre está abajo, con lo que falta escrito.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WalkInScreen(state: WalkInState, onIntent: (WalkInIntent) -> Unit, onBack: () -> Unit, onOpenCatalog: () -> Unit = {}) {
    Scaffold(
        topBar = { BarberTopBar(stringResource(if (state.moving != null) R.string.walkin_move_title else R.string.walkin_title), onBack) },
        bottomBar = { if (!state.needsSetup) ConfirmBar(state, onIntent) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.needsSetup) {
                SetupNeeded(isOwner = state.canChooseBarber, onOpenCatalog = onOpenCatalog)
                return@Column
            }
            val moving = state.moving
            if (moving != null) {
                // MOV-1: es la misma persona; solo cambia hora, barbero, día o servicio.
                Text(
                    stringResource(R.string.walkin_move_now, moving.date.shortLabel(), TimeRange.label(moving.startMinute)),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(stringResource(R.string.walkin_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            var step = 1
            StepHeader(step++, stringResource(R.string.walkin_section_client), done = state.name.isNotBlank())
            if (moving != null) {
                Text(moving.clientName, style = MaterialTheme.typography.titleMedium)
            } else {
                ClientFields(state, onIntent)
            }
            StepHeader(step++, stringResource(R.string.booking_ask_service), done = state.selectedServiceId != null)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                state.services.forEach { s ->
                    BarberChip("${s.name} · ${s.durationMinutes} min", s.id == state.selectedServiceId, {
                        onIntent(WalkInIntent.SelectService(s.id))
                    })
                }
            }
            if (state.showBarberPicker) {
                StepHeader(step++, stringResource(R.string.booking_ask_barber), done = state.selectedBarberId != null)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.barbers, key = { it.id }) { b ->
                        BarberAvatarOption(b.name, b.id == state.selectedBarberId, { onIntent(WalkInIntent.SelectBarber(b.id)) })
                    }
                }
            }
            StepHeader(step++, stringResource(R.string.booking_ask_day), done = state.selectedDate != null)
            val today = state.dates.firstOrNull()
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.dates) { d ->
                    val parts = d.dayParts(today ?: d)
                    BarberDayTile(
                        weekday = parts.weekdayLabel(),
                        day = parts.day,
                        month = parts.month,
                        selected = d == state.selectedDate,
                        onClick = { onIntent(WalkInIntent.SelectDate(d)) },
                        enabled = state.isSelectable(d)
                    )
                }
            }
            StepHeader(step, stringResource(R.string.booking_ask_time), done = state.selectedSlot != null)
            when {
                state.missing == WalkInMissing.SERVICE -> Hint(stringResource(R.string.walkin_pick_service))

                state.missing == WalkInMissing.BARBER -> Hint(stringResource(R.string.walkin_pick_barber))

                state.slotsLoading -> CircularProgressIndicator()

                state.slots.isEmpty() -> Hint(stringResource(R.string.booking_no_slots))

                else -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    state.slots.forEach { m ->
                        BarberChip(TimeRange.label(m), m == state.selectedSlot, { onIntent(WalkInIntent.SelectSlot(m)) })
                    }
                }
            }
            BarberFailureDialog(state.failure) { stringResource(it.messageRes()) } // NET-2
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun ConfirmBar(state: WalkInState, onIntent: (WalkInIntent) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.background, tonalElevation = 3.dp) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val slot = state.selectedSlot
            val date = state.selectedDate
            when {
                slot == null -> Hint(stringResource(R.string.walkin_need_slot))
                state.unchanged -> Hint(stringResource(R.string.walkin_move_same))
                state.moving == null && state.name.isBlank() -> Hint(stringResource(R.string.walkin_need_name))
            }
            BarberButton(
                if (slot != null && date != null) {
                    stringResource(
                        if (state.moving != null) R.string.walkin_move_confirm else R.string.walkin_confirm,
                        date.shortLabel(),
                        TimeRange.label(slot)
                    )
                } else {
                    stringResource(R.string.walkin_confirm_idle)
                },
                { onIntent(WalkInIntent.Confirm) },
                isLoading = state.isBooking,
                enabled = state.canConfirm
            )
        }
    }
}

/** N1: nombre y teléfono del cliente sin app. */
@Composable
private fun ColumnScope.ClientFields(state: WalkInState, onIntent: (WalkInIntent) -> Unit) {
    BarberTextField(state.name, { onIntent(WalkInIntent.NameChanged(it)) }, stringResource(R.string.walkin_name))
    BarberTextField(
        state.phone,
        { onIntent(WalkInIntent.PhoneChanged(it)) },
        stringResource(R.string.walkin_phone),
        keyboardType = KeyboardType.Phone
    )
    if (state.phone.isNotEmpty()) {
        Text(
            stringResource(R.string.walkin_phone_counter, state.phone.length),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.End)
        )
    }
}

/** WI-3: sin servicios o sin barberos con horario no hay qué agendar; el dueño va directo al catálogo. */
@Composable
private fun SetupNeeded(isOwner: Boolean, onOpenCatalog: () -> Unit) {
    BarberNoticeCard(tone = Tone.WARNING) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.walkin_setup_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(if (isOwner) R.string.walkin_setup_body else R.string.walkin_setup_body_barber),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    if (isOwner) BarberButton(stringResource(R.string.walkin_setup_go), onOpenCatalog)
}
