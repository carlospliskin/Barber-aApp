package com.barberia.feature.booking.domain.usecase

import com.barberia.core.common.AppResult
import com.barberia.core.common.ShortCodes
import com.barberia.feature.booking.domain.availability.AvailabilityCalculator
import com.barberia.feature.booking.domain.model.ActiveLimit
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.BookedExtra
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.BookingNote
import com.barberia.feature.booking.domain.model.BookingPolicy
import com.barberia.feature.booking.domain.model.BookingRequest
import com.barberia.feature.booking.domain.model.BookingResult
import com.barberia.feature.booking.domain.model.ClientTrust
import com.barberia.feature.booking.domain.model.MonthSales
import com.barberia.feature.booking.domain.model.OnTheWay
import com.barberia.feature.booking.domain.model.ShopLocation
import com.barberia.feature.booking.domain.model.WalkInRequest
import com.barberia.feature.booking.domain.model.slotKeys
import com.barberia.feature.booking.domain.model.trust
import com.barberia.feature.booking.domain.repository.BookingRepository
import com.barberia.feature.booking.domain.repository.JoinedBarbershopStore
import com.barberia.feature.catalog.domain.editor.IdGenerator
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.CatalogException
import com.barberia.feature.catalog.domain.model.ComboStyle
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.repository.CatalogRepository
import com.barberia.feature.license.domain.LicensePolicy
import com.barberia.feature.license.domain.LicenseState
import com.barberia.feature.license.domain.ShopLicense
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Random
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private fun Clock.nowIn(zone: ZoneId): LocalDateTime = LocalDateTime.ofInstant(instant(), zone)

private suspend fun CatalogRepository.current(tenantId: String): BookingResult<Catalog> = try {
    AppResult.Success(observe(tenantId).first())
} catch (e: CatalogException) {
    AppResult.Failure(BookingFailure.NoConnection)
}

class GetAvailableSlotsUseCase(
    private val catalog: CatalogRepository,
    private val bookings: BookingRepository,
    private val policy: BookingPolicy,
    private val clock: Clock
) {
    private val calculator = AvailabilityCalculator(policy)
    private val staffCalculator = AvailabilityCalculator(policy.forStaff())

    suspend operator fun invoke(
        tenantId: String,
        zone: ZoneId,
        barberId: String,
        serviceId: String,
        date: LocalDate,
        /** N1: el personal ve también el turno actual. */
        forStaff: Boolean = false,
        /** PROD-1: los extras que ocupan al barbero alargan la cita. */
        extraIds: List<String> = emptyList(),
        /** MOV-1: bloques que cuentan como libres (los de la cita que se está moviendo). */
        release: Set<Int> = emptySet(),
        /** SRV-2: segundo servicio (alarga la cita). */
        secondServiceId: String? = null
    ): BookingResult<List<Int>> {
        val c = when (val r = catalog.current(tenantId)) {
            is AppResult.Success -> r.value
            is AppResult.Failure -> return r
        }
        val barber = c.barbers.find { it.id == barberId } ?: return AppResult.Failure(BookingFailure.BarberUnavailable)
        val first = c.services.find { it.id == serviceId } ?: return AppResult.Failure(BookingFailure.ServiceUnavailable)
        val second = secondServiceId?.takeIf { it != serviceId }?.let { id ->
            c.services.find { it.id == id } ?: return AppResult.Failure(BookingFailure.ServiceUnavailable)
        }
        val base = second?.let { first + it } ?: first
        val extraMinutes = c.extras.filter { it.id in extraIds }.sumOf { it.blockingMinutes }
        val service = base.copy(durationMinutes = base.durationMinutes + extraMinutes)
        return when (val booked = bookings.dayBookings(tenantId, barberId, date)) {
            is AppResult.Success -> AppResult.Success(
                (if (forStaff) staffCalculator else calculator).slots(barber, service, date, booked.value - release, clock.nowIn(zone))
            )

            is AppResult.Failure -> booked
        }
    }
}

/** PROD-2: su barbero o el dueño agregan productos a la cita al cobrar (se puede repetir: 2 ceras). */
class AddExtrasUseCase(private val catalog: CatalogRepository, private val bookings: BookingRepository) {
    suspend operator fun invoke(appointment: Appointment, extraIds: List<String>): BookingResult<Unit> {
        if (appointment.status != AppointmentStatus.BOOKED) return AppResult.Failure(BookingFailure.AlreadyClosed)
        if (extraIds.isEmpty()) return AppResult.Success(Unit)
        val c = when (val r = catalog.current(appointment.tenantId)) {
            is AppResult.Success -> r.value
            is AppResult.Failure -> return r
        }
        val added = extraIds.map { id ->
            c.bookableExtras.find { it.id == id } ?: return AppResult.Failure(BookingFailure.ExtraUnavailable)
        }
        val all = appointment.extras + added.map { BookedExtra(it.name, it.price) }
        if (all.size > BookAppointmentUseCase.MAX_EXTRAS_PER_BOOKING) return AppResult.Failure(BookingFailure.ExtraUnavailable)
        return bookings.addExtras(appointment, all, Money(appointment.price.cents + added.sumOf { it.price.cents }))
    }
}

/** PROD-2-b: el personal quita un extra agregado por error (el de la posición [index]) y el precio baja lo suyo. */
class RemoveExtraUseCase(private val bookings: BookingRepository) {
    suspend operator fun invoke(appointment: Appointment, index: Int): BookingResult<Unit> {
        if (appointment.status != AppointmentStatus.BOOKED) return AppResult.Failure(BookingFailure.AlreadyClosed)
        val removed = appointment.extras.getOrNull(index) ?: return AppResult.Failure(BookingFailure.ExtraUnavailable)
        val rest = appointment.extras.filterIndexed { i, _ -> i != index }
        return bookings.removeExtra(appointment, rest, removed, Money(appointment.price.cents - removed.price.cents))
    }
}

class BookAppointmentUseCase(
    private val catalog: CatalogRepository,
    private val bookings: BookingRepository,
    private val policy: BookingPolicy,
    private val clock: Clock,
    private val ids: IdGenerator
) {
    private val calculator = AvailabilityCalculator(policy)

    /** [replacing]: N4, la cita que se va a cancelar al cambiar de hora (no cuenta para el límite B5). */
    suspend operator fun invoke(req: BookingRequest, replacing: Appointment? = null): BookingResult<Appointment> {
        licensedOrFailure(bookings, req.tenantId, clock)?.let { return it }
        // B9: se valida contra el catálogo de ESTE momento, no el que vio la pantalla.
        val c = when (val r = catalog.current(req.tenantId)) {
            is AppResult.Success -> r.value
            is AppResult.Failure -> return r
        }
        val first = c.bookableServices.find { it.id == req.serviceId }
            ?: return AppResult.Failure(BookingFailure.ServiceUnavailable)
        // SRV-2: el segundo servicio también debe estar activo; se suman tiempo y precio.
        val second = req.secondServiceId?.takeIf { it != req.serviceId }?.let { id ->
            c.bookableServices.find { it.id == id } ?: return AppResult.Failure(BookingFailure.ServiceUnavailable)
        }
        val baseService = second?.let { first + it } ?: first
        // PROD-1: cada extra debe existir y estar activo; los que ocupan al barbero alargan la cita.
        val extras = req.extraIds.distinct().map { id ->
            c.bookableExtras.find { it.id == id } ?: return AppResult.Failure(BookingFailure.ExtraUnavailable)
        }
        if (extras.size > MAX_EXTRAS_PER_BOOKING) return AppResult.Failure(BookingFailure.ExtraUnavailable)
        val service = baseService.copy(durationMinutes = baseService.durationMinutes + extras.sumOf { it.blockingMinutes })
        // R-14: el estilo debe seguir en el catálogo
        if (req.style != null && !ComboStyle.isOffered(req.style, service.styles)) { // CB-1: corte + barba
            return AppResult.Failure(BookingFailure.StyleUnavailable)
        }
        val barber = c.bookableBarbers.find { it.id == req.barberId }
            ?: return AppResult.Failure(BookingFailure.BarberUnavailable)
        val now = clock.nowIn(req.zone)

        // B1, B2, B8: el inicio debe ser uno de los ofrecidos (sin contar lo ya ocupado).
        if (req.startMinute !in calculator.slots(barber, service, req.date, emptySet(), now)) {
            return AppResult.Failure(BookingFailure.SlotUnavailable)
        }
        // P2 (B4): penalizado por no-shows. NS-3: con faltas, la cita se pide (el personal la aprueba).
        val status = when (val client = bookings.client(req.tenantId, req.clientUid)) {
            is AppResult.Failure -> return client

            is AppResult.Success -> {
                client.value?.penaltyUntil?.let { until ->
                    if (until.isAfter(clock.instant())) return AppResult.Failure(BookingFailure.Penalized(until))
                }
                if (client.value.trust(clock.instant()) ==
                    ClientTrust.WITH_NO_SHOWS
                ) {
                    AppointmentStatus.PENDING
                } else {
                    AppointmentStatus.BOOKED
                }
            }
        }
        // B5
        when (val active = bookings.countActive(req.tenantId, req.clientUid, now.toLocalDate(), clock.instant())) {
            is AppResult.Failure -> return active

            is AppResult.Success -> if (active.value - (if (replacing != null) 1 else 0) >= limitFor(req)) {
                return AppResult.Failure(BookingFailure.TooManyActive)
            }
        }
        // B3 (aviso temprano; la garantía real es la escritura atómica del repositorio + reglas)
        val wanted = slotKeys(req.startMinute, service.durationMinutes)
        when (val day = bookings.dayBookings(req.tenantId, barber.id, req.date)) {
            is AppResult.Failure -> return day
            is AppResult.Success -> if (wanted.any { it in day.value }) return AppResult.Failure(BookingFailure.SlotTaken)
        }
        val appointment = Appointment(
            id = ids.next(),
            tenantId = req.tenantId,
            clientUid = req.clientUid,
            clientName = req.clientName,
            barberId = barber.id,
            barberName = barber.name,
            serviceId = service.id,
            serviceName = service.name,
            price = Money(service.price.cents + extras.sumOf { it.price.cents }),
            date = req.date,
            startMinute = req.startMinute,
            endMinute = req.startMinute + service.durationMinutes,
            status = status,
            startsAt = req.date.atStartOfDay(req.zone).plusMinutes(req.startMinute.toLong()).toInstant(),
            style = req.style,
            extras = extras.map { BookedExtra(it.name, it.price) },
            note = BookingNote.clean(req.note),
            serviceIds = second?.let { listOf(first.id, it.id) }.orEmpty()
        )
        return when (val saved = bookings.book(appointment)) {
            is AppResult.Success -> AppResult.Success(appointment)
            is AppResult.Failure -> saved
        }
    }

    /** MAX-1: el que eligió el dueño (1–5) o el de siempre. */
    private fun limitFor(req: BookingRequest) = req.maxActive?.takeIf(ActiveLimit::isValid) ?: policy.maxActivePerClient

    companion object {
        /** PROD-1: tope de extras por cita (también en las reglas). */
        const val MAX_EXTRAS_PER_BOOKING = 10
    }
}

/**
 * N1: el personal agenda a un cliente sin cuenta (por teléfono o en el local). Sin ficha, sin penalización
 * ni límite de citas activas (no hay a quién contarlas). Sí respeta horario, días libres y bloques ocupados.
 */
class BookWalkInUseCase(
    private val catalog: CatalogRepository,
    private val bookings: BookingRepository,
    policy: BookingPolicy,
    private val clock: Clock,
    private val ids: IdGenerator
) {
    private val calculator = AvailabilityCalculator(policy.forStaff())

    suspend operator fun invoke(req: WalkInRequest): BookingResult<Appointment> {
        val name = req.clientName.trim().replace(Regex("\\s+"), " ")
        if (name.isEmpty() || name.length > MAX_NAME) return AppResult.Failure(BookingFailure.InvalidClient)
        val phone = req.clientPhone?.filterNot { it == ' ' || it == '-' }?.takeIf { it.isNotEmpty() }
        if (phone != null && (phone.length > MAX_PHONE || !phone.removePrefix("+").all { it.isDigit() })) {
            return AppResult.Failure(BookingFailure.InvalidClient)
        }
        licensedOrFailure(bookings, req.tenantId, clock)?.let { return it }
        val c = when (val r = catalog.current(req.tenantId)) {
            is AppResult.Success -> r.value
            is AppResult.Failure -> return r
        }
        val service = c.bookableServices.find { it.id == req.serviceId }
            ?: return AppResult.Failure(BookingFailure.ServiceUnavailable)
        val barber = c.bookableBarbers.find { it.id == req.barberId }
            ?: return AppResult.Failure(BookingFailure.BarberUnavailable)
        if (req.startMinute !in calculator.slots(barber, service, req.date, emptySet(), clock.nowIn(req.zone))) {
            return AppResult.Failure(BookingFailure.SlotUnavailable)
        }
        val wanted = slotKeys(req.startMinute, service.durationMinutes)
        when (val day = bookings.dayBookings(req.tenantId, barber.id, req.date)) {
            is AppResult.Failure -> return day
            is AppResult.Success -> if (wanted.any { it in day.value }) return AppResult.Failure(BookingFailure.SlotTaken)
        }
        val appointment = Appointment(
            id = ids.next(),
            tenantId = req.tenantId,
            clientUid = null,
            clientName = name,
            barberId = barber.id,
            barberName = barber.name,
            serviceId = service.id,
            serviceName = service.name,
            price = service.price,
            date = req.date,
            startMinute = req.startMinute,
            endMinute = req.startMinute + service.durationMinutes,
            status = AppointmentStatus.BOOKED,
            startsAt = req.date.atStartOfDay(req.zone).plusMinutes(req.startMinute.toLong()).toInstant(),
            clientPhone = phone
        )
        return when (val saved = bookings.book(appointment)) {
            is AppResult.Success -> AppResult.Success(appointment)
            is AppResult.Failure -> saved
        }
    }

    private companion object {
        const val MAX_NAME = 80
        const val MAX_PHONE = 20
    }
}

/** MOV-1: lo nuevo de una cita que el personal mueve. */
data class MoveRequest(val date: LocalDate, val barberId: String, val serviceId: String, val startMinute: Int, val zone: ZoneId)

/**
 * MOV-1: el personal mueve una cita reservada que aún no empieza (hora, barbero, día o servicio). Es la misma
 * persona: se crea la nueva ([Appointment.movedFrom]) y se cancela la anterior en un solo paso. Los bloques de la
 * propia cita cuentan como libres (se puede correr 15 min). Cambiar el servicio cambia duración y precio; los
 * extras se conservan (y los minutos que ya sumaban). El estilo se queda solo si el servicio es el mismo.
 */
class MoveAppointmentUseCase(
    private val catalog: CatalogRepository,
    private val bookings: BookingRepository,
    policy: BookingPolicy,
    private val clock: Clock,
    private val ids: IdGenerator
) {
    private val calculator = AvailabilityCalculator(policy.forStaff())

    /** Desde la agenda: se lee la cita al guardar (1 lectura) para mover su versión vigente. */
    suspend fun byId(tenantId: String, appointmentId: String, req: MoveRequest): BookingResult<Appointment> =
        when (val r = bookings.appointment(tenantId, appointmentId)) {
            is AppResult.Success -> r.value?.let { invoke(it, req) } ?: AppResult.Failure(BookingFailure.AlreadyClosed)
            is AppResult.Failure -> r
        }

    suspend operator fun invoke(old: Appointment, req: MoveRequest): BookingResult<Appointment> {
        if (old.status != AppointmentStatus.BOOKED) return AppResult.Failure(BookingFailure.AlreadyClosed)
        if (!clock.instant().isBefore(old.startsAt)) return AppResult.Failure(BookingFailure.CancelTooLate)
        licensedOrFailure(bookings, old.tenantId, clock)?.let { return it }
        val c = when (val r = catalog.current(old.tenantId)) {
            is AppResult.Success -> r.value
            is AppResult.Failure -> return r
        }
        val first = c.bookableServices.find { it.id == req.serviceId }
            ?: return AppResult.Failure(BookingFailure.ServiceUnavailable)
        // SRV-2: con el mismo servicio se conserva el segundo (si sigue en el catálogo); con otro, queda uno solo.
        val second = old.serviceIds.getOrNull(1)?.takeIf { req.serviceId == old.serviceId }?.let { id -> c.services.find { it.id == id } }
        val service = second?.let { first + it } ?: first
        val barber = c.bookableBarbers.find { it.id == req.barberId }
            ?: return AppResult.Failure(BookingFailure.BarberUnavailable)
        // Minutos que ya sumaban sus extras (PROD-1): la cita dura su servicio (o sus dos) más eso.
        val oldBase = c.services.find { it.id == old.serviceId }?.let { f ->
            old.serviceIds.getOrNull(1)?.let { id -> c.services.find { it.id == id } }?.let { f + it } ?: f
        }
        val extraMinutes = oldBase?.let { (old.endMinute - old.startMinute - it.durationMinutes).coerceAtLeast(0) } ?: 0
        val length = service.durationMinutes + extraMinutes
        val timed = service.copy(durationMinutes = length)
        if (req.startMinute !in calculator.slots(barber, timed, req.date, emptySet(), clock.nowIn(req.zone))) {
            return AppResult.Failure(BookingFailure.SlotUnavailable)
        }
        val sameDay = barber.id == old.barberId && req.date == old.date
        when (val day = bookings.dayBookings(old.tenantId, barber.id, req.date)) {
            is AppResult.Failure -> return day

            is AppResult.Success -> {
                val taken = if (sameDay) day.value - old.slots else day.value
                if (slotKeys(req.startMinute, length).any { it in taken }) return AppResult.Failure(BookingFailure.SlotTaken)
            }
        }
        val sameService = service.id == old.serviceId
        val moved = old.copy(
            id = ids.next(),
            barberId = barber.id,
            barberName = barber.name,
            serviceId = service.id,
            serviceName = service.name,
            price = Money(service.price.cents + old.extras.sumOf { it.price.cents }),
            date = req.date,
            startMinute = req.startMinute,
            endMinute = req.startMinute + length,
            startsAt = req.date.atStartOfDay(req.zone).plusMinutes(req.startMinute.toLong()).toInstant(),
            style = old.style.takeIf { sameService },
            serviceIds = if (second != null) old.serviceIds else emptyList(),
            markedAt = null,
            confirmedAt = null,
            onTheWay = null,
            late = null, // LATE-1: el retraso era de la hora vieja
            penaltyOf = null,
            movedFrom = old.id
        )
        return when (val saved = bookings.move(old, moved)) {
            is AppResult.Success -> AppResult.Success(moved)
            is AppResult.Failure -> saved
        }
    }
}

class CancelAppointmentUseCase(private val bookings: BookingRepository, private val policy: BookingPolicy, private val clock: Clock) {
    suspend operator fun invoke(appointment: Appointment, zone: ZoneId, byUid: String): BookingResult<Unit> {
        if (appointment.clientUid != byUid) return AppResult.Failure(BookingFailure.NotYours)
        if (!appointment.isActive) return AppResult.Failure(BookingFailure.AlreadyClosed)
        // NS-3: una solicitud se retira hasta la hora (nadie contaba con ella).
        if (appointment.isPending) {
            return if (clock.instant().isBefore(
                    appointment.startsAt
                )
            ) {
                bookings.cancel(appointment)
            } else {
                AppResult.Failure(BookingFailure.AlreadyClosed)
            }
        }
        val start = appointment.date.atStartOfDay().plusMinutes(appointment.startMinute.toLong())
        if (clock.nowIn(zone).isAfter(start.minusHours(policy.cancelHoursBefore))) {
            return AppResult.Failure(BookingFailure.CancelTooLate) // B7
        }
        return bookings.cancel(appointment)
    }
}

/**
 * NS-4: «Voy en camino». [lat]/[lng] es dónde está el cliente AHORA: solo se usa aquí para calcular la distancia
 * a la barbería; no se guarda ni se envía.
 */
class AnnounceOnTheWayUseCase(private val bookings: BookingRepository, private val clock: Clock) {
    suspend operator fun invoke(
        appointment: Appointment,
        byUid: String,
        shop: ShopLocation?,
        lat: Double,
        lng: Double
    ): BookingResult<Unit> {
        if (appointment.clientUid != byUid) return AppResult.Failure(BookingFailure.NotYours)
        val shopLat = shop?.lat ?: return AppResult.Failure(BookingFailure.NoShopLocation)
        val shopLng = shop.lng ?: return AppResult.Failure(BookingFailure.NoShopLocation)
        if (!appointment.canAnnounce(clock.instant())) return AppResult.Failure(BookingFailure.AlreadyClosed)
        val km = OnTheWay.distanceKm(lat, lng, shopLat, shopLng)
        return bookings.announceOnTheWay(appointment, OnTheWay.etaMinutes(km), OnTheWay.roundKm(km))
    }
}

/** ETA-1: «¿En cuánto llegas?» sin ubicación: 5, 10, 15 o 20 min. No necesita el mapa de la barbería. */
class AnnounceEtaUseCase(private val bookings: BookingRepository, private val clock: Clock) {
    suspend operator fun invoke(appointment: Appointment, byUid: String, minutes: Int): BookingResult<Unit> {
        if (appointment.clientUid != byUid) return AppResult.Failure(BookingFailure.NotYours)
        if (minutes !in OnTheWay.MANUAL_OPTIONS || !appointment.canAnnounce(clock.instant())) {
            return AppResult.Failure(BookingFailure.AlreadyClosed)
        }
        return bookings.announceOnTheWay(appointment, minutes, null)
    }
}

/** LATE-1: «Llego 10 / 20 min tarde». Minutos fuera de [LateNotice.OPTIONS], menores a lo ya avisado o fuera de tiempo = AlreadyClosed. */
class AnnounceLateUseCase(private val bookings: BookingRepository, private val clock: Clock) {
    suspend operator fun invoke(appointment: Appointment, byUid: String, minutes: Int): BookingResult<Unit> {
        if (appointment.clientUid != byUid) return AppResult.Failure(BookingFailure.NotYours)
        if (minutes !in appointment.lateOptions(clock.instant())) return AppResult.Failure(BookingFailure.AlreadyClosed)
        return bookings.announceLate(appointment, minutes)
    }
}

/** NS-2: «Confirmo que voy». Fuera de tiempo o ya confirmada = [BookingFailure.AlreadyClosed]. */
class ConfirmAttendanceUseCase(private val bookings: BookingRepository, private val clock: Clock) {
    suspend operator fun invoke(appointment: Appointment, byUid: String): BookingResult<Unit> {
        if (appointment.clientUid != byUid) return AppResult.Failure(BookingFailure.NotYours)
        if (!appointment.canConfirm(clock.instant())) return AppResult.Failure(BookingFailure.AlreadyClosed)
        return bookings.confirmAttendance(appointment)
    }
}

/**
 * N4: cambiar la hora en un paso. Misma regla que cancelar (B7: hasta 2 h antes). Primero se aparta la nueva hora
 * (si ya no está, la anterior sigue igual) y luego se cancela la anterior; si eso falla, se avisa para cancelarla
 * a mano ([BookingFailure.OldNotCancelled]) y la nueva queda.
 */
class RescheduleAppointmentUseCase(
    private val book: BookAppointmentUseCase,
    private val bookings: BookingRepository,
    private val policy: BookingPolicy,
    private val clock: Clock
) {
    suspend operator fun invoke(old: Appointment, req: BookingRequest): BookingResult<Appointment> {
        if (old.clientUid != req.clientUid) return AppResult.Failure(BookingFailure.NotYours)
        if (!old.isActive) return AppResult.Failure(BookingFailure.AlreadyClosed)
        val start = old.date.atStartOfDay().plusMinutes(old.startMinute.toLong())
        if (clock.nowIn(req.zone).isAfter(start.minusHours(policy.cancelHoursBefore))) {
            return AppResult.Failure(BookingFailure.CancelTooLate)
        }
        val created = when (val r = book(req, replacing = old)) {
            is AppResult.Success -> r.value
            is AppResult.Failure -> return r
        }
        return when (bookings.cancel(old)) {
            is AppResult.Success -> AppResult.Success(created)
            is AppResult.Failure -> AppResult.Failure(BookingFailure.OldNotCancelled)
        }
    }
}

class ObserveMyAppointmentsUseCase(private val bookings: BookingRepository, private val clock: Clock) {
    /** R4: solo de hoy (en la zona de la barbería) en adelante. */
    operator fun invoke(tenantId: String, clientUid: String, zone: ZoneId): Flow<List<Appointment>> =
        bookings.observeUpcoming(tenantId, clientUid, clock.nowIn(zone).toLocalDate())
}

class JoinBarbershopUseCase(private val bookings: BookingRepository, private val store: JoinedBarbershopStore) {
    /** B0/R8: código de 6 caracteres → barbería; se guarda en el teléfono. */
    suspend operator fun invoke(rawCode: String, uid: String, referredBy: String? = null): BookingResult<Barbershop> {
        val code = ShareCodes.normalize(rawCode) ?: return AppResult.Failure(BookingFailure.InvalidCode)
        val tenantId = when (val r = bookings.resolveShareCode(code)) {
            is AppResult.Success -> r.value ?: return AppResult.Failure(BookingFailure.InvalidCode)
            is AppResult.Failure -> return r
        }
        val shop = when (val r = bookings.barbershop(tenantId)) {
            is AppResult.Success -> r.value ?: return AppResult.Failure(BookingFailure.InvalidCode)
            is AppResult.Failure -> return r
        }
        store.save(uid, tenantId)
        // REF-1: si llegó por la invitación de otro cliente, se anota (las reglas solo lo dejan si es nuevo aquí).
        if (referredBy != null && referredBy != uid && shop.rewards.enabled && shop.rewards.referrals) {
            bookings.recordReferral(tenantId, uid, referredBy)
        }
        return AppResult.Success(shop)
    }
}

class ObserveJoinedBarbershopUseCase(private val bookings: BookingRepository, private val store: JoinedBarbershopStore) {
    /** Barbería guardada (Success(null) si todavía no elige una). */
    operator fun invoke(uid: String): Flow<BookingResult<Barbershop?>> = store.tenantId(uid).map { id ->
        if (id == null) return@map AppResult.Success(null)
        val r = bookings.barbershop(id)
        // A7-c: se borró. Se olvida (no se gasta una lectura cada vez) y se avisa una vez.
        if (r is AppResult.Success && r.value == null) {
            store.save(uid, null)
            AppResult.Failure(BookingFailure.ShopGone)
        } else {
            r
        }
    }
}

class LeaveBarbershopUseCase(private val bookings: BookingRepository, private val store: JoinedBarbershopStore) {
    /** V1: no se deja una barbería con citas activas (dejarían de verse y el cliente las olvidaría). */
    suspend operator fun invoke(uid: String, tenantId: String, today: LocalDate): BookingResult<Unit> {
        when (val active = bookings.countActive(tenantId, uid, today)) {
            is AppResult.Failure -> return active
            is AppResult.Success -> if (active.value > 0) return AppResult.Failure(BookingFailure.HasActiveAppointments)
        }
        store.save(uid, null)
        return AppResult.Success(Unit)
    }
}

class EnsureShareCodeUseCase(private val bookings: BookingRepository, private val random: Random) {
    /** R7: devuelve el código de la barbería; si no tiene, crea uno libre (reintenta si choca). */
    suspend operator fun invoke(tenantId: String): BookingResult<String> {
        val shop = when (val r = bookings.barbershop(tenantId)) {
            is AppResult.Success -> r.value ?: return AppResult.Failure(BookingFailure.NotYours)
            is AppResult.Failure -> return r
        }
        shop.shareCode?.let { return AppResult.Success(it) }
        repeat(MAX_ATTEMPTS) {
            val code = ShareCodes.generate(random)
            when (val claimed = bookings.claimShareCode(tenantId, code)) {
                is AppResult.Failure -> return claimed
                is AppResult.Success -> if (claimed.value) return AppResult.Success(code)
            }
        }
        return AppResult.Failure(BookingFailure.Unknown("No se encontró un código libre"))
    }

    private companion object {
        const val MAX_ATTEMPTS = 5
    }
}

/** B0: códigos para compartir la barbería (mismo formato que las invitaciones). */
object ShareCodes {
    const val LENGTH = ShortCodes.LENGTH
    fun generate(random: Random = Random()): String = ShortCodes.generate(random)
    fun normalize(raw: String): String? = ShortCodes.normalize(raw)

    /** Páginas públicas: sitio de Ordo (repo pos-farmacia, `sitio-ordo/barberia/`). Si cambia el dominio, cambia aquí. */
    const val WEB_BASE = "https://carlospliskin.github.io/medikapp-descargas/barberia"

    /** REF-1: la app en Google Play (para recomendarla a otro dueño). */
    const val PLAY_LINK = "https://play.google.com/store/apps/details?id=com.barberiashop.app"

    /** Enlace que abre `unirse.html`, que muestra el código y abre la app con `barberia://unirse?c=`. */
    private const val DEEP_LINK = "barberia://unirse"

    /** REF-1: el enlace con el que un cliente invita a un amigo a su barbería (`r` = uid de quien invita). */
    fun inviteLink(code: String, uid: String): String = "${link(code)}&r=$uid"

    /** REF-1: quién invita, del enlace de invitación (o del enlace a la app); null si no es una invitación. */
    fun referrerFrom(text: String): String? = text.trim().let { if ('?' in it) it.substringAfter('?') else it }.split('&')
        .firstOrNull { it.startsWith("r=") }?.removePrefix("r=")?.takeIf {
            it.isNotEmpty() && it.length <= MAX_UID &&
                it.all(Char::isLetterOrDigit)
        }

    private const val MAX_UID = 128

    /** Q-R: lo que lleva el QR. Con la cámara del teléfono abre la página; con el escáner de la app, el código. */
    fun link(code: String): String = "$WEB_BASE/unirse.html?c=$code"

    /** Q-R: código de lo escaneado: el enlace del QR, el de la página o el código suelto. Otra cosa → null. */
    fun fromScan(text: String): String? {
        val t = text.trim()
        val prefix = listOf("$WEB_BASE/unirse.html?c=", "$DEEP_LINK?c=").firstOrNull { t.startsWith(it, ignoreCase = true) }
        return when {
            prefix != null -> normalize(t.substring(prefix.length).substringBefore('&'))
            "://" in t || ":" in t -> null
            else -> normalize(t)
        }
    }

    /** R-12: el `referrer` de Google Play al instalar (`c=CODIGO`, junto a otros parámetros). Orgánica → null. */
    fun fromReferrer(referrer: String): String? = java.net.URLDecoder.decode(referrer, Charsets.UTF_8)
        .split('&')
        .firstOrNull { it.startsWith("c=") }
        ?.let { normalize(it.removePrefix("c=")) }
}

/**
 * Bloque 10: antes de escribir, la licencia vigente (las reglas lo vuelven a revisar con la hora del servidor).
 * null = se puede reservar.
 */
private suspend fun licensedOrFailure(bookings: BookingRepository, tenantId: String, clock: Clock): AppResult.Failure<BookingFailure>? =
    when (val l = bookings.license(tenantId)) {
        is AppResult.Failure -> l

        is AppResult.Success ->
            if (LicensePolicy.state(l.value, clock.instant()).allowsBooking) null else AppResult.Failure(BookingFailure.NotTakingBookings)
    }

/** Bloque 10: la licencia y cómo está ahora (para la tarjeta "Tu plan" y los avisos). */
data class ShopLicenseInfo(val license: ShopLicense?, val state: LicenseState)

/** LIC-3: a quién escribirle para activar el plan. Solo se lee cuando el aviso es urgente. */
class GetVendorContactUseCase(private val bookings: BookingRepository) {
    suspend operator fun invoke() = bookings.vendorContact()
}

/** Bloque 10: cómo está la licencia (aviso al dueño, mensaje al cliente). */
class GetShopLicenseUseCase(private val bookings: BookingRepository, private val clock: Clock) {
    suspend operator fun invoke(tenantId: String): BookingResult<ShopLicenseInfo> = when (val l = bookings.license(tenantId)) {
        is AppResult.Failure -> l
        is AppResult.Success -> AppResult.Success(ShopLicenseInfo(l.value, LicensePolicy.state(l.value, clock.instant())))
    }
}

/** MOV-2: cómo quedó pasar un día de citas a otro barbero. */
data class ReassignOutcome(val moved: List<Appointment>, val notMoved: List<Appointment>)

/**
 * MOV-2: barbero enfermo. Sus citas reservadas que aún no empiezan pasan a [toBarberId] a la misma hora, una por una
 * con [MoveAppointmentUseCase] (cada una en su transacción, con el cliente intacto). Las que no caben (el otro ya
 * tiene a alguien, no trabaja a esa hora o falla la red) se quedan donde estaban y se devuelven para moverlas a mano.
 */
class ReassignDayUseCase(private val move: MoveAppointmentUseCase) {
    suspend operator fun invoke(appointments: List<Appointment>, toBarberId: String, zone: java.time.ZoneId): ReassignOutcome {
        val moved = mutableListOf<Appointment>()
        val notMoved = mutableListOf<Appointment>()
        appointments
            .filter { it.status == AppointmentStatus.BOOKED && it.barberId != toBarberId }
            .sortedBy { it.startMinute }
            .forEach { a ->
                when (val r = move(a, MoveRequest(a.date, toBarberId, a.serviceId, a.startMinute, zone))) {
                    is AppResult.Success -> moved += r.value

                    // Ya empezada: no se toca ni se cuenta (se atiende con quien esté).
                    is AppResult.Failure -> if (r.error != BookingFailure.CancelTooLate) notMoved += a
                }
            }
        return ReassignOutcome(moved, notMoved)
    }
}

/**
 * TARDE-1: qué citas se recorren y a qué minuto cuando [base] se atrasa [delay] min. Si [includeBase], la propia cita
 * se corre (aún no empieza: el cliente avisó que llega tarde); si no, ya empezó y se queda, pero termina [delay] min
 * después. Las siguientes del mismo barbero se empujan solo mientras se encimen (un hueco libre absorbe el atraso).
 * Cada nuevo inicio sube al siguiente múltiplo de [step] (los horarios van de 15 en 15).
 */
fun shiftPlan(
    base: Appointment,
    day: List<Appointment>,
    delay: Int,
    includeBase: Boolean,
    step: Int = BookingPolicy().slotIntervalMinutes
): List<Pair<Appointment, Int>> {
    fun up(m: Int) = (m + step - 1) / step * step
    val plan = mutableListOf<Pair<Appointment, Int>>()
    var end = if (includeBase) {
        val start = up(base.startMinute + delay)
        plan += base to start
        start + (base.endMinute - base.startMinute)
    } else {
        base.endMinute + delay
    }
    day.filter {
        it.barberId == base.barberId && it.status == AppointmentStatus.BOOKED && it.startMinute >= base.endMinute &&
            it.id != base.id
    }
        .sortedBy { it.startMinute }
        .forEach { a ->
            if (a.startMinute >= end) return plan
            val start = up(end)
            plan += a to start
            end = start + (a.endMinute - a.startMinute)
        }
    return plan
}

/** TARDE-1: cómo quedó recorrer las citas. */
data class ShiftOutcome(val moved: List<Appointment>, val notMoved: List<Appointment>)

/**
 * TARDE-1: recorre las citas del plan con [MoveAppointmentUseCase], de la última a la primera (así cada una cae en un
 * lugar ya libre). Si una no cabe (se sale del horario o ya hay alguien), ella y las de antes se quedan donde estaban.
 */
class ShiftFollowingUseCase(private val move: MoveAppointmentUseCase, private val clock: java.time.Clock) {
    suspend operator fun invoke(base: Appointment, day: List<Appointment>, delay: Int, zone: java.time.ZoneId): ShiftOutcome {
        val plan = shiftPlan(base, day, delay, includeBase = clock.instant().isBefore(base.startsAt))
        val moved = mutableListOf<Appointment>()
        val notMoved = mutableListOf<Appointment>()
        var blocked = false
        plan.asReversed().forEach { (a, start) ->
            if (blocked) {
                notMoved += a
                return@forEach
            }
            when (val r = move(a, MoveRequest(a.date, a.barberId, a.serviceId, start, zone))) {
                is AppResult.Success -> moved += r.value

                is AppResult.Failure -> {
                    blocked = true
                    notMoved += a
                }
            }
        }
        return ShiftOutcome(moved, notMoved)
    }
}

/**
 * PROP-1: propina en una cita ya atendida, una vez. Se suma al mes aparte de lo cobrado (es del barbero) y por
 * barbero, en el mismo paso. Mismo tope que las reglas: de 1 a 5,000 pesos.
 */
class AddTipUseCase(private val bookings: BookingRepository) {
    suspend operator fun invoke(appointment: Appointment, tip: Money): BookingResult<Unit> {
        if (appointment.status != AppointmentStatus.COMPLETED || appointment.tip != null) {
            return AppResult.Failure(BookingFailure.AlreadyClosed)
        }
        if (tip.cents !in MIN_CENTS..MAX_CENTS) return AppResult.Failure(BookingFailure.InvalidQuantity)
        return bookings.addTip(appointment, tip)
    }

    companion object {
        const val MIN_CENTS = 100L
        const val MAX_CENTS = 500_000L
    }
}

/**
 * SUG-1-b: el dueño, al ver Ventas, publica el estilo más pedido del mes en su barbería (el cliente nuevo lo lee
 * con la barbería, sin lecturas extra). Solo escribe si cambió; sin estilos atendidos deja el que había.
 */
class PublishPopularStyleUseCase(private val bookings: BookingRepository) {
    suspend operator fun invoke(shop: Barbershop, sales: MonthSales): BookingResult<Unit> {
        val top = sales.topStyle ?: return AppResult.Success(Unit)
        if (top == shop.popular) return AppResult.Success(Unit)
        return bookings.updatePopular(shop.id, top)
    }
}

/** MAX-1: el dueño decide cuántas citas activas puede tener cada cliente (1–5). Lo mismo no escribe. */
class ChangeMaxActiveUseCase(private val bookings: BookingRepository, private val policy: BookingPolicy = BookingPolicy()) {
    suspend operator fun invoke(tenantId: String, n: Int): BookingResult<Unit> {
        if (!ActiveLimit.isValid(n)) return AppResult.Failure(BookingFailure.InvalidQuantity)
        val current = when (val r = bookings.barbershop(tenantId)) {
            is AppResult.Success -> r.value ?: return AppResult.Failure(BookingFailure.NotYours)
            is AppResult.Failure -> return r
        }
        return if ((current.maxActive ?: policy.maxActivePerClient) == n) AppResult.Success(Unit) else bookings.updateMaxActive(tenantId, n)
    }
}
