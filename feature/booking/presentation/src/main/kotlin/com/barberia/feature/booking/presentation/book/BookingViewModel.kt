package com.barberia.feature.booking.presentation.book

import com.barberia.core.common.AppResult
import com.barberia.core.common.TrackEvent
import com.barberia.core.common.Tracking
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.BookingPolicy
import com.barberia.feature.booking.domain.model.BookingRequest
import com.barberia.feature.booking.domain.usecase.BookAppointmentUseCase
import com.barberia.feature.booking.domain.usecase.GetAvailableSlotsUseCase
import com.barberia.feature.booking.domain.usecase.ObserveJoinedBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.ObserveMyAppointmentsUseCase
import com.barberia.feature.booking.domain.usecase.RescheduleAppointmentUseCase
import com.barberia.feature.booking.presentation.common.asBookingFailure
import com.barberia.feature.catalog.domain.model.Barber
import com.barberia.feature.catalog.domain.model.Extra
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.model.Service
import com.barberia.feature.catalog.domain.usecase.ObserveCatalogUseCase
import com.barberia.feature.license.domain.LicensePolicy
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/** SUG-1: "reservar de nuevo" llega con lo de su último corte. */
data class BookingPrefill(
    val serviceId: String,
    val style: String?,
    val barberId: String?,
    val rescheduleId: String? = null,
    /** SRV-2 */
    val secondServiceId: String? = null
)

data class BookingState(
    /** CONF-2: la cita que quedó (se confirma después del confeti). */
    val booked: com.barberia.feature.booking.domain.model.Appointment? = null,
    val bookedWasReschedule: Boolean = false,
    /** SUG-1: se aplica cuando llega el catálogo. */
    val pendingPrefill: BookingPrefill? = null,
    /** N4: la cita que se está cambiando de hora (null = reserva nueva). */
    val rescheduling: com.barberia.feature.booking.domain.model.Appointment? = null,
    val pendingRescheduleId: String? = null,
    val shop: Barbershop? = null,
    val clientUid: String? = null,
    val clientName: String = "",
    val services: List<Service> = emptyList(),
    val barbers: List<Barber> = emptyList(),
    val dates: List<LocalDate> = emptyList(),
    val selectedServiceId: String? = null,
    /** SRV-2: segundo servicio de la cita (máximo 2). */
    val secondServiceId: String? = null,
    /** R-14: estilo del servicio (Mid fade…); null = sin preferencia. */
    val selectedStyle: String? = null,
    val selectedBarberId: String? = null,
    /** PROD-1: extras del catálogo (activos) y los que eligió el cliente. */
    val extras: List<Extra> = emptyList(),
    val selectedExtraIds: Set<String> = emptySet(),
    /** NOTE-1: nota opcional para el barbero (lo que escribe el cliente). */
    val note: String = "",
    val selectedDate: LocalDate? = null,
    val slots: List<Int> = emptyList(),
    val slotsLoading: Boolean = false,
    val selectedSlot: Int? = null,
    val isBooking: Boolean = false,
    /** LIC-2: false si la licencia venció o está suspendida; se avisa antes de elegir horario. */
    val takesBookings: Boolean = true,
    val failure: BookingFailure? = null
) : UiState {
    /** SRV-2: con dos servicios, la suma («Corte + Barba», tiempo y precio). */
    val selectedService: Service?
        get() = services.find { it.id == selectedServiceId }?.let { first ->
            services.find { it.id == secondServiceId }?.let { first + it } ?: first
        }

    /** SRV-2: los demás servicios que se pueden sumar al elegido. */
    val secondOptions: List<Service> get() = if (selectedServiceId == null) emptyList() else services.filter { it.id != selectedServiceId }
    val selectedExtras: List<Extra> get() = extras.filter { it.id in selectedExtraIds }

    /** R-7 + PROD-1: lo que pagará (servicio + extras). */
    val total: Money? get() = selectedService?.let { Money(it.price.cents + selectedExtras.sumOf { x -> x.price.cents }) }

    /** U2: días que trabaja el barbero elegido (vacío = todavía no elige barbero). */
    val workingDays: Set<DayOfWeek>
        get() = barbers.find { it.id == selectedBarberId }?.schedule?.days?.keys.orEmpty()

    /** U2 + N2: ni días que no trabaja ni días libres completos. */
    fun isSelectable(date: LocalDate) = selectedBarberId == null || barbers.find { it.id == selectedBarberId }?.worksOn(date) == true
    val canConfirm: Boolean get() = selectedSlot != null && !isBooking
}

sealed interface BookingIntent : UiIntent {
    data class SelectService(val id: String) : BookingIntent

    /** SUG-1: elegir de una vez servicio, estilo y barbero (lo que exista todavía). */
    data class Prefill(
        val serviceId: String,
        val style: String?,
        val barberId: String?,
        val rescheduleId: String? = null,
        val secondServiceId: String? = null
    ) : BookingIntent
    data class SelectStyle(val style: String?) : BookingIntent

    /** SRV-2: sumar (o quitar) un segundo servicio. */
    data class ToggleSecondService(val id: String) : BookingIntent
    data class ToggleExtra(val id: String) : BookingIntent

    /** NOTE-1: cada tecla o chip: se repite seguido. */
    data class NoteChanged(val text: String) :
        BookingIntent,
        com.barberia.core.mvi.RepeatableIntent
    data class SelectBarber(val id: String) : BookingIntent
    data class SelectDate(val date: LocalDate) : BookingIntent
    data class SelectSlot(val minute: Int) : BookingIntent
    data object Confirm : BookingIntent
    data object DismissFailure : BookingIntent
}

sealed interface BookingEffect : UiEffect {
    data object Booked : BookingEffect
}

@OptIn(ExperimentalCoroutinesApi::class)
class BookingViewModel(
    observeUser: ObserveSessionUserUseCase,
    observeJoined: ObserveJoinedBarbershopUseCase,
    observeCatalog: ObserveCatalogUseCase,
    private val getSlots: GetAvailableSlotsUseCase,
    private val book: BookAppointmentUseCase,
    private val policy: BookingPolicy,
    private val clock: Clock,
    private val observeMine: ObserveMyAppointmentsUseCase,
    private val reschedule: RescheduleAppointmentUseCase
) : MviViewModel<BookingState, BookingIntent, BookingEffect>(BookingState()) {

    init {
        launchInScope {
            observeUser().collect { u -> setState { copy(clientUid = u?.uid, clientName = u?.displayName.orEmpty()) } }
        }
        launchInScope {
            observeUser()
                .map { it?.uid }
                .distinctUntilChanged()
                .flatMapLatest { uid -> if (uid == null) emptyFlow() else observeJoined(uid) }
                .map { (it as? AppResult.Success)?.value }
                .flatMapLatest { shop ->
                    if (shop == null) return@flatMapLatest emptyFlow()
                    val today = LocalDateTime.ofInstant(clock.instant(), shop.zone).toLocalDate()
                    val takes = shop.license?.let { LicensePolicy.state(it, clock.instant()).allowsBooking } ?: false
                    setState { copy(shop = shop, takesBookings = takes, dates = (0 until DAYS_SHOWN).map { today.plusDays(it.toLong()) }) }
                    findRescheduled()
                    observeCatalog(shop.id).catch { e -> setState { copy(failure = e.asBookingFailure()) } }
                }
                .collect { c ->
                    setState {
                        val extras = c.bookableExtras
                        copy(
                            services = c.bookableServices,
                            barbers = c.bookableBarbers,
                            extras = extras,
                            selectedExtraIds = selectedExtraIds.filterTo(mutableSetOf()) { id -> extras.any { it.id == id } }
                        ).withPrefill()
                    }
                }
        }
    }

    override suspend fun handleIntent(intent: BookingIntent) {
        when (intent) {
            // B16: cualquier cambio de servicio, barbero o día invalida la hora elegida.
            is BookingIntent.SelectService -> select {
                copy(
                    selectedServiceId = intent.id,
                    selectedStyle = selectedStyle.takeIf { intent.id == selectedServiceId },
                    secondServiceId = secondServiceId.takeIf { it != intent.id }
                )
            }

            is BookingIntent.ToggleSecondService -> if (currentState.secondOptions.any { it.id == intent.id }) {
                select { copy(secondServiceId = if (secondServiceId == intent.id) null else intent.id) }
            }

            is BookingIntent.Prefill -> {
                setState {
                    copy(
                        pendingPrefill = BookingPrefill(
                            intent.serviceId,
                            intent.style,
                            intent.barberId,
                            secondServiceId = intent.secondServiceId
                        ),
                        pendingRescheduleId = intent.rescheduleId
                    ).withPrefill()
                }
                findRescheduled()
                loadSlots()
            }

            is BookingIntent.SelectStyle -> setState { copy(selectedStyle = intent.style) }

            is BookingIntent.NoteChanged -> setState {
                copy(note = intent.text.take(com.barberia.feature.booking.domain.model.BookingNote.MAX))
            }

            // PROD-1: si el extra ocupa al barbero cambia la duración: se recalculan los horarios.
            is BookingIntent.ToggleExtra -> {
                val extra = currentState.extras.find { it.id == intent.id } ?: return
                val change: BookingState.() -> BookingState = {
                    copy(
                        selectedExtraIds = if (intent.id in
                            selectedExtraIds
                        ) {
                            selectedExtraIds - intent.id
                        } else {
                            selectedExtraIds + intent.id
                        }
                    )
                }
                if (extra.blockingMinutes > 0) select(change) else setState(change)
            }

            is BookingIntent.SelectBarber -> select {
                val next = copy(selectedBarberId = intent.id)
                next.copy(selectedDate = selectedDate?.takeIf { next.isSelectable(it) })
            }

            is BookingIntent.SelectDate -> if (currentState.isSelectable(intent.date)) select { copy(selectedDate = intent.date) }

            is BookingIntent.SelectSlot -> setState { copy(selectedSlot = intent.minute.takeIf { it in slots }) }

            BookingIntent.DismissFailure -> setState { copy(failure = null) }

            BookingIntent.Confirm -> confirm()
        }
    }

    /** SUG-1: con el catálogo a la mano, elige lo que todavía exista; si el servicio ya no existe, nada. */
    private fun BookingState.withPrefill(): BookingState {
        val p = pendingPrefill ?: return this
        if (services.isEmpty()) return this
        val service = services.find { it.id == p.serviceId } ?: return copy(pendingPrefill = null)
        return copy(
            pendingPrefill = null,
            selectedServiceId = service.id,
            secondServiceId = p.secondServiceId?.takeIf { id -> id != service.id && services.any { it.id == id } },
            selectedStyle = p.style?.takeIf { it in service.styles },
            selectedBarberId = p.barberId?.takeIf { id -> barbers.any { it.id == id } } ?: selectedBarberId,
            selectedSlot = null,
            slots = emptyList()
        )
    }

    /** N4: busca la cita a cambiar entre las suyas (ya están en caché del inicio). */
    private suspend fun findRescheduled() {
        val s = currentState
        val id = s.pendingRescheduleId ?: return
        val shop = s.shop ?: return
        val uid = s.clientUid ?: return
        val mine = observeMine(shop.id, uid, shop.zone).catch { emit(emptyList()) }.firstOrNull().orEmpty()
        val old = mine.find { it.id == id }
        setState {
            copy(
                rescheduling = old,
                pendingRescheduleId = null,
                // SRV-2: si sigue con el mismo servicio, llega también el segundo
                secondServiceId = old?.serviceIds?.getOrNull(1)
                    ?.takeIf { second -> old.serviceId == selectedServiceId && services.any { it.id == second } } ?: secondServiceId
            )
        }
    }

    private suspend fun select(change: BookingState.() -> BookingState) {
        setState { change().copy(selectedSlot = null, slots = emptyList(), failure = null) }
        loadSlots()
    }

    private suspend fun loadSlots() {
        val s = currentState
        val shop = s.shop ?: return
        val serviceId = s.selectedServiceId ?: return
        val barberId = s.selectedBarberId ?: return
        val date = s.selectedDate ?: return
        setState { copy(slotsLoading = true) }
        val r =
            getSlots(
                shop.id,
                shop.zone,
                barberId,
                serviceId,
                date,
                extraIds = s.selectedExtras.map {
                    it.id
                },
                secondServiceId = s.secondServiceId
            )
        setState {
            when (r) {
                is AppResult.Success -> copy(slotsLoading = false, slots = r.value)
                is AppResult.Failure -> copy(slotsLoading = false, failure = r.error)
            }
        }
    }

    private suspend fun confirm() {
        val s = currentState
        if (!s.canConfirm) return
        val shop = s.shop ?: return
        val uid = s.clientUid ?: return
        setState { copy(isBooking = true, failure = null) }
        val request = BookingRequest(
            shop.id,
            shop.zone,
            uid,
            s.clientName,
            s.selectedBarberId!!,
            s.selectedServiceId!!,
            s.selectedDate!!,
            s.selectedSlot!!,
            s.selectedStyle,
            s.selectedExtras.map { it.id },
            s.note,
            shop.maxActive, // MAX-1
            secondServiceId = s.secondServiceId // SRV-2
        )
        val r = s.rescheduling?.let { reschedule(it, request) } ?: book(request)
        when (r) {
            is AppResult.Success -> {
                Tracking.log(TrackEvent.bookingCreated((s.total?.cents ?: 0) / 100.0, s.selectedStyle != null, s.selectedExtras.size))
                setState { copy(isBooking = false, selectedSlot = null, booked = r.value, bookedWasReschedule = s.rescheduling != null) }
                sendEffect(BookingEffect.Booked)
            }

            is AppResult.Failure -> {
                // B5-b: la hora solo se quita si ya no está libre; con otro error (máximo de citas, red) se queda.
                val gone = r.error == BookingFailure.SlotTaken || r.error == BookingFailure.SlotUnavailable
                setState { copy(isBooking = false, failure = r.error, selectedSlot = if (gone) null else selectedSlot) }
                if (gone) loadSlots() // B15
            }
        }
    }

    private companion object {
        const val DAYS_SHOWN = 14
    }
}
