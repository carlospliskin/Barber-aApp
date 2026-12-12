package com.barberia.feature.booking.domain.usecase

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.BookingResult
import com.barberia.feature.booking.domain.model.ClientRecord
import com.barberia.feature.booking.domain.model.LoyaltyPolicy
import com.barberia.feature.booking.domain.model.ShopTheme
import com.barberia.feature.booking.domain.repository.BookingRepository
import com.barberia.feature.catalog.domain.model.Money
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class GetBarbershopUseCase(private val bookings: BookingRepository) {
    suspend operator fun invoke(tenantId: String) = bookings.barbershop(tenantId)

    /** LOC-2: la barbería y sus cambios hechos desde la app (p. ej. la dirección guardada en Ajustes). */
    fun observe(tenantId: String) = bookings.observeBarbershop(tenantId)
}

/**
 * N5: el dueño cambia la zona horaria. No con citas por venir: su hora (`startsAt`) se calculó con la zona vieja
 * y los recordatorios y el límite de cancelación quedarían corridos.
 */
class ChangeShopZoneUseCase(private val bookings: BookingRepository, private val clock: Clock) {
    suspend operator fun invoke(tenantId: String, zone: java.time.ZoneId): BookingResult<Unit> {
        if (zone !in com.barberia.feature.booking.domain.model.ShopZones.ALLOWED) {
            return AppResult.Failure(BookingFailure.InvalidZone)
        }
        val shop = when (val r = bookings.barbershop(tenantId)) {
            is AppResult.Success -> r.value ?: return AppResult.Failure(BookingFailure.NotYours)
            is AppResult.Failure -> return r
        }
        if (shop.zone == zone) return AppResult.Success(Unit)
        // Desde ayer: cubre la diferencia de horas entre zonas.
        val from = LocalDate.now(clock.withZone(shop.zone)).minusDays(1)
        return when (val r = bookings.hasUpcoming(tenantId, from)) {
            is AppResult.Failure -> r

            is AppResult.Success -> if (r.value) {
                AppResult.Failure(
                    BookingFailure.HasActiveAppointments
                )
            } else {
                bookings.updateZone(tenantId, zone)
            }
        }
    }
}

/** T1: el dueño elige el tema de su barbería; si es el mismo no se escribe nada. */
class ChangeShopThemeUseCase(private val bookings: BookingRepository) {
    suspend operator fun invoke(tenantId: String, theme: ShopTheme): BookingResult<Unit> {
        val current = when (val r = bookings.barbershop(tenantId)) {
            is AppResult.Success -> r.value?.theme ?: return AppResult.Failure(BookingFailure.NotYours)
            is AppResult.Failure -> return r
        }
        return if (current == theme) AppResult.Success(Unit) else bookings.updateTheme(tenantId, theme)
    }
}

/** T1: colores con los que se pinta la app (los de la barbería del usuario o los de por defecto). */
class ObserveShopThemeUseCase(private val bookings: BookingRepository) {
    operator fun invoke(tenantId: String?): Flow<ShopTheme> =
        if (tenantId == null) flowOf(ShopTheme.DEFAULT) else bookings.observeTheme(tenantId)
}

class ObserveAgendaUseCase(private val bookings: BookingRepository) {
    /** A2/A3: agenda de un día, ordenada por hora. */
    operator fun invoke(tenantId: String, date: LocalDate, barberId: String?): Flow<List<Appointment>> =
        bookings.observeDay(tenantId, date, barberId).map { list -> list.sortedBy { it.startMinute } }
}

/**
 * PEND-1: citas de los últimos [DAYS] días que siguen «agendadas» o «pedidas»: nadie dijo si vino o no.
 * La más vieja primero, para que el dueño las marque y no se pierdan las ventas ni los sellos.
 */
class ObserveUnmarkedUseCase(private val bookings: BookingRepository) {
    operator fun invoke(tenantId: String, today: LocalDate): Flow<List<Appointment>> =
        bookings.observeUnmarked(tenantId, today.minusDays(DAYS), today)
            .map { list -> list.sortedWith(compareBy({ it.date }, { it.startMinute })) }

    companion object {
        const val DAYS = 30L
    }
}

/**
 * PROX-1: citas activas de mañana en adelante (14 días, máx. 30), la más cercana primero. Para que «Hoy»
 * avise «mañana tienes 3 citas» cuando ya no quedan hoy. Misma consulta que PEND-1 (solo el dueño).
 */
class ObserveComingUseCase(private val bookings: BookingRepository) {
    operator fun invoke(tenantId: String, today: LocalDate): Flow<List<Appointment>> =
        bookings.observeUnmarked(tenantId, today.plusDays(1), today.plusDays(1 + DAYS))
            .map { list -> list.sortedWith(compareBy({ it.date }, { it.startMinute })) }

    companion object {
        const val DAYS = 14L
    }
}

class MarkCompletedUseCase(
    private val bookings: BookingRepository,
    private val clock: Clock,
    private val catalog: com.barberia.feature.catalog.domain.repository.CatalogRepository? = null
) {
    suspend operator fun invoke(appointment: Appointment): BookingResult<Unit> = markStatus(
        bookings,
        appointment,
        AppointmentStatus.COMPLETED,
        earliest = appointment.startsAt,
        clock,
        updateClient = appointment.clientUid?.let { uid ->
            // P3, F7-7
            { c: ClientRecord? -> (c ?: ClientRecord.new(uid, appointment.clientName)).withName(appointment.clientName).afterCompleted() }
        },
        // INV-1: los productos de la cita salen del inventario al atenderla.
        stock = taken(catalog, appointment).mapValues { -it.value }
    )
}

/** INV-1: productos de la cita (por nombre en el catálogo, que ya está en caché). Sin catálogo no se descuenta nada. */
private suspend fun taken(
    catalog: com.barberia.feature.catalog.domain.repository.CatalogRepository?,
    appointment: Appointment
): Map<String, Int> {
    if (catalog == null || appointment.extras.isEmpty()) return emptyMap()
    val products = runCatching { catalog.observe(appointment.tenantId).first().extras }.getOrNull() ?: return emptyMap()
    return com.barberia.feature.booking.domain.model.productsTaken(appointment.extras, products)
}

/** Resultado de marcar un no-show: si penalizó y cuántas citas futuras canceló (F7-3). */
data class NoShowOutcome(val penalized: Boolean, val cancelledFuture: Int, val failedToCancel: Int)

class MarkNoShowUseCase(
    private val bookings: BookingRepository,
    private val clock: Clock,
    private val loyalty: LoyaltyPolicy = LoyaltyPolicy()
) {
    suspend operator fun invoke(appointment: Appointment): BookingResult<NoShowOutcome> {
        val now = clock.instant()
        var before: ClientRecord? = null
        var after: ClientRecord? = null
        val uid = appointment.clientUid
        val marked = markStatus(
            bookings,
            appointment,
            AppointmentStatus.NO_SHOW,
            earliest = appointment.startsAt.plus(NO_SHOW_GRACE),
            clock,
            // N1: sin cuenta no hay ficha ni penalización
            updateClient = uid?.let {
                { c: ClientRecord? ->
                    before = c
                    (c ?: ClientRecord.new(uid, appointment.clientName)).withName(appointment.clientName)
                        .afterNoShow(now, loyalty).also { after = it } // P1, F7-7
                }
            }
        )
        if (marked is AppResult.Failure) return marked
        if (uid == null) return AppResult.Success(NoShowOutcome(penalized = false, cancelledFuture = 0, failedToCancel = 0))
        val justPenalized = after?.let { it.isPenalized(now) && it.penaltyUntil != before?.penaltyUntil } == true
        if (!justPenalized) return AppResult.Success(NoShowOutcome(penalized = false, cancelledFuture = 0, failedToCancel = 0))

        // F7-3: se cancelan sus citas futuras en esta barbería (con cualquier barbero). Se liberan los horarios.
        val future = when (val r = bookings.activeAppointments(appointment.tenantId, uid)) {
            is AppResult.Success -> r.value.filter { it.id != appointment.id && it.startsAt.isAfter(now) }
            is AppResult.Failure -> return AppResult.Success(NoShowOutcome(penalized = true, cancelledFuture = 0, failedToCancel = 1))
        }
        val results = future.map { bookings.cancelForPenalty(it, appointment.id) }
        return AppResult.Success(
            NoShowOutcome(
                penalized = true,
                cancelledFuture = results.count { it is AppResult.Success },
                failedToCancel = results.count { it is AppResult.Failure }
            )
        )
    }

    companion object {
        /** A4: tolerancia antes de marcar que el cliente no llegó. */
        val NO_SHOW_GRACE: Duration = Duration.ofMinutes(10)
    }
}

class CancelByStaffUseCase(private val bookings: BookingRepository, private val clock: Clock) {
    /**
     * A5: el personal cancela y se liberan los bloques.
     * W4: solo antes de la hora de inicio; después se marca atendida o no-show (si no, se esconden no-shows).
     */
    suspend operator fun invoke(appointment: Appointment): BookingResult<Unit> {
        if (!appointment.isActive) return AppResult.Failure(BookingFailure.AlreadyClosed) // NS-3: rechazar = cancelar
        if (!clock.instant().isBefore(appointment.startsAt)) return AppResult.Failure(BookingFailure.StaffCancelAfterStart)
        // U14: el límite de 2 horas es solo del cliente; si las reglas rechazan, al personal se le dice lo suyo.
        return when (val r = bookings.cancel(appointment)) {
            AppResult.Failure(BookingFailure.CancelTooLate) -> AppResult.Failure(BookingFailure.StaffCancelAfterStart)
            else -> r
        }
    }
}

private suspend fun markStatus(
    bookings: BookingRepository,
    appointment: Appointment,
    status: AppointmentStatus,
    earliest: java.time.Instant,
    clock: Clock,
    updateClient: ((ClientRecord?) -> ClientRecord)?,
    stock: Map<String, Int> = emptyMap()
): BookingResult<Unit> {
    if (appointment.status != AppointmentStatus.BOOKED) return AppResult.Failure(BookingFailure.AlreadyClosed) // A6
    if (clock.instant().isBefore(earliest)) return AppResult.Failure(BookingFailure.TooEarly) // A4
    return bookings.setStatus(appointment, status, updateClient, stock)
}

/** NS-3: el personal aprueba una cita pedida, antes de la hora (el horario ya estaba apartado). */
class ApproveRequestUseCase(private val bookings: BookingRepository, private val clock: Clock) {
    suspend operator fun invoke(appointment: Appointment): BookingResult<Unit> {
        if (!appointment.isPending) return AppResult.Failure(BookingFailure.AlreadyClosed)
        if (!clock.instant().isBefore(appointment.startsAt)) return AppResult.Failure(BookingFailure.StaffCancelAfterStart)
        return bookings.approve(appointment)
    }
}

/** A7: resumen del día. Las canceladas no cuentan. */
data class DaySummary(
    val total: Int,
    val pending: Int,
    val completed: Int,
    val noShows: Int,
    /** Ingresos de las completadas. */
    val earned: Money,
    /** Completadas + pendientes (lo que se espera cobrar si todos llegan). */
    val expected: Money
) {
    /** AG-1: lo que falta cobrar de las citas pendientes. */
    val toCollect: Money get() = Money(expected.cents - earned.cents)
}

fun summarize(appointments: List<Appointment>): DaySummary {
    val active = appointments.filter { it.status != AppointmentStatus.CANCELLED }
    val completed = active.filter { it.status == AppointmentStatus.COMPLETED }
    val pending = active.filter { it.status == AppointmentStatus.BOOKED }
    return DaySummary(
        total = active.size,
        pending = pending.size,
        completed = completed.size,
        noShows = active.count { it.status == AppointmentStatus.NO_SHOW },
        earned = Money(completed.sumOf { it.price.cents }),
        expected = Money((completed + pending).sumOf { it.price.cents })
    )
}

/**
 * AG-1: la agenda del dueño en tres bloques. [current]: pendientes que ya empezaron (en curso o sin
 * marcar); [upcoming]: las que faltan; [done]: atendidas, no llegaron y canceladas.
 */
data class AgendaSections(val current: List<Appointment>, val upcoming: List<Appointment>, val done: List<Appointment>)

fun agendaSections(appointments: List<Appointment>, now: java.time.Instant): AgendaSections {
    val sorted = appointments.sortedBy { it.startsAt }
    val (booked, closed) = sorted.partition { it.isActive } // NS-3: las pedidas van con las que faltan
    val (current, upcoming) = booked.partition { !now.isBefore(it.startsAt) }
    val done = closed.sortedBy { if (it.status == AppointmentStatus.CANCELLED) 1 else 0 }
    return AgendaSections(current, upcoming, done)
}

/**
 * Inicio: el resumen del día y la siguiente cita por atender (la que está en curso cuenta hasta que termina).
 * [done]: HOME-2, los cortes atendidos hoy, lo último primero (historial del inicio).
 */
data class TodayOverview(
    val summary: DaySummary,
    val next: Appointment?,
    val done: List<Appointment> = emptyList(),
    /** NAV-1: clientes por atender hoy (reservadas o por aprobar que no han terminado); el badge de «Clientes». */
    val waiting: Int = 0,
    /** PROX-1: lo que falta por atender hoy (reservadas y por aprobar que no han terminado), en orden. */
    val upcoming: List<Appointment> = emptyList()
)

fun todayOverview(appointments: List<Appointment>, now: java.time.Instant): TodayOverview = TodayOverview(
    summary = summarize(appointments),
    next = appointments
        .filter { it.status == AppointmentStatus.BOOKED }
        .filter { now.isBefore(it.startsAt.plusSeconds((it.endMinute - it.startMinute) * 60L)) }
        .minByOrNull { it.startsAt },
    done = appointments.filter { it.status == AppointmentStatus.COMPLETED }.sortedByDescending { it.startsAt },
    waiting = appointments.count { it.isActive && now.isBefore(it.endsAt) },
    upcoming = appointments.filter { it.isActive && now.isBefore(it.endsAt) }.sortedBy { it.startsAt }
)

/** F7-2-b: cuántas citas volvieron y cuántas no porque alguien más tomó su horario. */
data class RestoreOutcome(val restored: Int, val slotTaken: Int)

/**
 * F7-2-b: al deshacer el no-show que penalizó, se devuelven las citas futuras que esa penalización canceló (F7-3),
 * si su horario sigue libre. Se llama después de [UndoMarkUseCase].
 */
class RestorePenaltyCancellationsUseCase(private val bookings: BookingRepository, private val clock: Clock) {
    suspend operator fun invoke(noShow: Appointment): BookingResult<RestoreOutcome> {
        if (noShow.clientUid == null) return AppResult.Success(RestoreOutcome(0, 0))
        val now = clock.instant()
        val cancelled = when (val r = bookings.penaltyCancelled(noShow.tenantId, noShow.id)) {
            is AppResult.Success -> r.value.filter { it.status == AppointmentStatus.CANCELLED && it.startsAt.isAfter(now) }
            is AppResult.Failure -> return r
        }
        var restored = 0
        var taken = 0
        for (a in cancelled) {
            when (val r = bookings.restore(a)) {
                is AppResult.Success -> restored++
                is AppResult.Failure -> if (r.error == BookingFailure.SlotTaken) taken++ else return r
            }
        }
        return AppResult.Success(RestoreOutcome(restored, taken))
    }
}

/**
 * F7-2: deshacer "atendida" o "no llegó" marcado por error. Solo el dueño (lo exigen las reglas y la
 * pantalla solo se lo ofrece a él) y dentro de 15 min. La cita vuelve a BOOKED y la ficha se corrige
 * en la misma transacción. Las citas que una penalización canceló (F7-3) las devuelve
 * [RestorePenaltyCancellationsUseCase] (F7-2-b).
 */
class UndoMarkUseCase(
    private val bookings: BookingRepository,
    private val policy: LoyaltyPolicy,
    private val clock: Clock,
    private val catalog: com.barberia.feature.catalog.domain.repository.CatalogRepository? = null
) {
    suspend operator fun invoke(appointment: Appointment): BookingResult<Unit> {
        val status = appointment.status
        if (status != AppointmentStatus.COMPLETED && status != AppointmentStatus.NO_SHOW) {
            return AppResult.Failure(BookingFailure.AlreadyClosed)
        }
        if (!appointment.canUndo(clock.instant())) return AppResult.Failure(BookingFailure.UndoExpired)
        val uid = appointment.clientUid
        if (uid != null && status == AppointmentStatus.COMPLETED) {
            val c = (bookings.client(appointment.tenantId, uid) as? AppResult.Success)?.value
            // RW-1: la meta es la de la barbería (las reglas también la leen de ahí).
            val visits = (bookings.barbershop(appointment.tenantId) as? AppResult.Success)?.value?.rewards?.visits ?: policy.visitsPerReward
            if (c != null && c.rewardsUsed * visits > c.completed - 1) {
                return AppResult.Failure(BookingFailure.RewardAlreadyUsed)
            }
        }
        val update = uid?.let {
            { c: ClientRecord? ->
                val current = c ?: ClientRecord.new(it, appointment.clientName)
                if (status == AppointmentStatus.COMPLETED) current.undoCompleted() else current.undoNoShow(policy)
            }
        }
        // INV-1: deshacer «atendida» regresa sus productos al inventario.
        val stock = if (status == AppointmentStatus.COMPLETED) taken(catalog, appointment) else emptyMap()
        return when (val r = bookings.setStatus(appointment, AppointmentStatus.BOOKED, update, stock)) {
            // Reloj del teléfono adelantado: el servidor ya cerró el plazo.
            is AppResult.Failure -> if (r.error == BookingFailure.TooEarly) AppResult.Failure(BookingFailure.UndoExpired) else r

            is AppResult.Success -> r
        }
    }
}

/**
 * AG-5: huecos libres de [barber] en [date] para agendar ahí: su horario menos sus citas (una cancelada libera su
 * hora) y menos su tiempo libre. [fromMinute] (hoy) recorta lo que ya pasó, redondeado a 5 min; solo se ofrecen los
 * huecos donde cabe el servicio más corto ([minMinutes]). No lee nada: usa la agenda y el catálogo ya cargados.
 */
fun freeGaps(
    barber: com.barberia.feature.catalog.domain.model.Barber,
    date: LocalDate,
    appointments: List<Appointment>,
    fromMinute: Int?,
    minMinutes: Int
): List<com.barberia.feature.catalog.domain.model.TimeRange> {
    if (!barber.worksOn(date)) return emptyList()
    val busy = appointments
        .filter { it.barberId == barber.id && it.status != AppointmentStatus.CANCELLED }
        .map { it.startMinute to it.endMinute } +
        barber.timeOff.filter { it.date == date }.mapNotNull { o -> o.range?.let { it.startMinute to it.endMinute } }
    val start = fromMinute?.let { (it + GAP_STEP - 1) / GAP_STEP * GAP_STEP } ?: 0
    return barber.schedule.days[date.dayOfWeek].orEmpty()
        .sortedBy { it.startMinute }
        .flatMap { shift ->
            busy.sortedBy { it.first }.fold(listOf(maxOf(shift.startMinute, start) to shift.endMinute)) { free, (b0, b1) ->
                free.flatMap { (f0, f1) -> listOf(f0 to minOf(f1, b0), maxOf(f0, b1) to f1).filter { it.first < it.second } }
            }
        }
        .filter { (a, b) -> b - a >= minMinutes }
        .map { (a, b) -> com.barberia.feature.catalog.domain.model.TimeRange(a, b) }
}

private const val GAP_STEP = 5
