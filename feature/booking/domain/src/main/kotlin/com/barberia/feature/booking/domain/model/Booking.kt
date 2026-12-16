package com.barberia.feature.booking.domain.model

import com.barberia.core.common.AppResult
import com.barberia.feature.catalog.domain.model.Money
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Reglas de negocio configurables de las reservas. */
data class BookingPolicy(
    val minNoticeMinutes: Int = 30,
    val maxDaysAhead: Int = 30,
    val slotIntervalMinutes: Int = 15,
    val maxActivePerClient: Int = 2,
    val cancelHoursBefore: Long = 2,
    /** N1: el personal puede agendar en el turno que ya empezó hace hasta estos minutos (cliente que llega). */
    val staffLateStartMinutes: Int = 14
) {
    /** N1: para el personal no hay anticipación mínima; se acepta el turno actual. */
    fun forStaff(): BookingPolicy = copy(minNoticeMinutes = -staffLateStartMinutes)
}

/** NS-3: PENDING = la pidió un cliente con faltas; aparta el horario hasta que el personal la apruebe o la rechace. */
enum class AppointmentStatus { BOOKED, CANCELLED, COMPLETED, NO_SHOW, PENDING }

/**
 * Cita. Guarda copia del nombre y precio del servicio: si el catálogo cambia después,
 * la cita conserva lo que se acordó.
 */
data class Appointment(
    val id: String,
    val tenantId: String,
    /** N1: null = cliente sin cuenta (lo agendó el personal por teléfono o en el local). */
    val clientUid: String?,
    val clientName: String,
    val barberId: String,
    val barberName: String,
    val serviceId: String,
    val serviceName: String,
    val price: Money,
    val date: LocalDate,
    val startMinute: Int,
    val endMinute: Int,
    val status: AppointmentStatus,
    /** B10: inicio como instante (UTC). Las reglas de Firestore lo usan para el límite de cancelación. */
    val startsAt: Instant,
    /** N1: teléfono (solo dígitos) del cliente sin cuenta, para avisarle. */
    val clientPhone: String? = null,
    /** F7-2: cuándo se marcó atendida/no-show (hora del servidor, `updatedAt`). */
    val markedAt: Instant? = null,
    /** R-14: estilo que eligió el cliente (Mid fade…); null = sin preferencia. */
    val style: String? = null,
    /** PROD-1: extras que agregó (cera, masaje…) con el precio de ese momento; [price] ya los incluye. */
    val extras: List<BookedExtra> = emptyList(),
    /** NS-2: cuándo confirmó el cliente que viene (hora del servidor); null = no ha confirmado. */
    val confirmedAt: Instant? = null,
    /** NS-4: el cliente avisó que va en camino (minutos y distancia; nunca su ubicación). */
    val onTheWay: OnTheWay? = null,
    /** NOTE-1: nota que dejó el cliente para el barbero. */
    val note: String? = null,
    /** LATE-1: el cliente avisó que llega tarde (10 o 20 min). */
    val late: LateNotice? = null,
    /** RATE-1: estrellas (1–5) que puso el cliente después de su cita; null = sin calificar. */
    val rating: Int? = null,
    /** F7-2-b: la canceló la penalización de este no-show (id de esa cita); deshacerlo la devuelve. */
    val penaltyOf: String? = null,
    /** MOV-1: el personal la movió desde esta cita (que quedó cancelada en el mismo paso). */
    val movedFrom: String? = null,
    /** MOV-2: en la vieja (cancelada), la cita nueva a la que se movió: se muestra «Movida», no «Cancelada». */
    val movedTo: String? = null,
    /** PROP-1: propina que dejó al pagar (se pone después de «Atendida», una vez). */
    val tip: Money? = null,
    /** SRV-2: con dos servicios, sus ids (el primero es [serviceId]); vacío = uno solo. */
    val serviceIds: List<String> = emptyList()
) {
    /** B5-b: cuándo termina (inicio + duración). */
    val endsAt: Instant get() = startsAt.plusSeconds((endMinute - startMinute) * 60L)

    /** NS-4: «Voy en camino» una vez, de 90 min antes a 15 min después del inicio, si sigue reservada. */
    fun canAnnounce(now: Instant): Boolean = status == AppointmentStatus.BOOKED && onTheWay == null &&
        !now.isBefore(startsAt.minus(OnTheWay.BEFORE)) && now.isBefore(startsAt.plus(OnTheWay.AFTER))

    /** LATE-1: minutos de retraso que todavía puede avisar (en la misma ventana que «Voy en camino»). */
    fun lateOptions(now: Instant): List<Int> {
        if (status != AppointmentStatus.BOOKED) return emptyList()
        if (now.isBefore(startsAt.minus(OnTheWay.BEFORE)) || !now.isBefore(startsAt.plus(OnTheWay.AFTER))) return emptyList()
        return LateNotice.OPTIONS.filter { it > (late?.minutes ?: 0) }
    }

    fun canSayLate(now: Instant): Boolean = lateOptions(now).isNotEmpty()

    /**
     * CITA-1-b: con su «Voy en camino» se sabe a qué hora llega; si es más de [LATE_GRACE_MIN] min después del
     * inicio, se sugiere el retraso a avisar (el primero que lo cubre, o el mayor). Sin aviso o a tiempo: null.
     */
    fun suggestedLate(now: Instant): Int? {
        val ot = onTheWay ?: return null
        val lateBy = java.time.Duration.between(startsAt, ot.at.plusSeconds(ot.etaMinutes * 60L)).toMinutes()
        if (lateBy <= LATE_GRACE_MIN) return null
        val options = lateOptions(now).ifEmpty { return null }
        return options.firstOrNull { it >= lateBy } ?: options.last()
    }

    /** NS-3: reservada o pedida: aparta su horario y todavía puede cancelarse. */
    val isActive: Boolean get() = status == AppointmentStatus.BOOKED || status == AppointmentStatus.PENDING

    val isPending: Boolean get() = status == AppointmentStatus.PENDING

    /** NS-2: el cliente confirma una vez, en las [CONFIRM_WINDOW] previas y antes de la hora (como las reglas). */
    fun canConfirm(now: Instant): Boolean = status == AppointmentStatus.BOOKED && confirmedAt == null && now.isBefore(startsAt) &&
        !now.isBefore(startsAt.minus(CONFIRM_WINDOW))

    /** CONF-2: reservada y ya confirmada por el cliente. */
    val isConfirmed: Boolean get() = status == AppointmentStatus.BOOKED && confirmedAt != null

    /** NS-2: para el personal: cita de un cliente con app, en las próximas [CONFIRM_WINDOW], que aún no confirma. */
    fun awaitsConfirmation(now: Instant): Boolean = clientUid != null && canConfirm(now)

    /** R-14: "Corte · Mid fade" (o solo el servicio) para mostrar en la agenda y en las tarjetas. */
    val serviceLabel: String get() = style?.let { "$serviceName · $it" } ?: serviceName

    val slots: Set<Int> get() = slotKeys(startMinute, endMinute - startMinute)

    /** F7-2: "atendida" o "no llegó" se pueden deshacer durante [UNDO_WINDOW]. */
    fun canUndo(now: Instant): Boolean {
        val at = markedAt ?: return false
        // PROP-1: con propina ya no (quedaría sumada en el mes; las reglas tampoco lo dejan)
        return status in UNDOABLE && tip == null && now.isBefore(at.plus(UNDO_WINDOW))
    }

    companion object {
        val UNDO_WINDOW: java.time.Duration = java.time.Duration.ofMinutes(15)

        /** CITA-1-b: minutos de tolerancia antes de sugerir «llego tarde». */
        const val LATE_GRACE_MIN = 5L

        /** CONF-1: 3 h (antes 24 h): cerca de la hora, pero con tiempo para llenar el hueco si no confirma. */
        val CONFIRM_WINDOW: java.time.Duration = java.time.Duration.ofHours(3)
        private val UNDOABLE = setOf(AppointmentStatus.COMPLETED, AppointmentStatus.NO_SHOW)
    }
    val isWalkIn: Boolean get() = clientUid == null && !isFromDeletedAccount

    /** A7: el cliente borró su cuenta (una cita sin cuenta siempre lleva nombre). */
    val isFromDeletedAccount: Boolean get() = clientUid == null && clientName.isBlank()
}

/**
 * N5: zonas válidas al leer una barbería; las reglas de Firestore repiten esta lista. ZONA-1: ya no se elige; toda
 * barbería nace con la primera (hora del centro: Guadalajara / CDMX) y no se cambia.
 */
object ShopZones {
    val ALLOWED: List<ZoneId> = listOf(
        "America/Mexico_City", "America/Monterrey", "America/Merida", "America/Cancun", "America/Chihuahua",
        "America/Mazatlan", "America/Hermosillo", "America/Tijuana",
        "America/Bogota", "America/Lima", "America/Guatemala", "America/Santiago", "America/Argentina/Buenos_Aires",
        "America/New_York", "America/Chicago", "America/Denver", "America/Los_Angeles", "Europe/Madrid"
    ).map(ZoneId::of)
}

/**
 * T1: colores que el dueño elige para su barbería. Los ve todo su equipo y sus clientes.
 * La lista es la misma que `validTheme` en las reglas de Firestore.
 */
enum class ShopTheme {
    OBSIDIAN,
    POLE_CLASSIC,
    POLE_NIGHT,
    WHISKY,
    BRITISH_GREEN,
    WINE;

    companion object {
        val DEFAULT = OBSIDIAN

        /** Una clave desconocida (versión nueva de la app o dato roto) no rompe: se usa el tema por defecto. */
        fun fromKey(key: String?): ShopTheme = entries.firstOrNull { it.name == key } ?: DEFAULT
    }
}

/** PROD-1: extra guardado en la cita (si el dueño cambia el precio después, la cita no cambia). */
data class BookedExtra(val name: String, val price: Money)

/** Datos públicos de la barbería que necesita el cliente (R6). */
data class Barbershop(
    val id: String,
    val name: String,
    val zone: ZoneId,
    val shareCode: String?,
    val theme: ShopTheme = ShopTheme.DEFAULT,
    /** Bloque 10: null = barbería anterior a las licencias (no recibe reservas). */
    val license: com.barberia.feature.license.domain.ShopLicense? = null,
    /** RW-1: programa de lealtad que eligió el dueño. */
    val rewards: ShopRewards = ShopRewards.DEFAULT,
    /** LOC-1: dirección y, si el dueño quiso, coordenadas. null = aún no la escribe. */
    val location: ShopLocation? = null,
    /** SUG-1-b: estilo más pedido (lo publica el dueño desde Ventas). */
    val popular: PopularStyle? = null,
    /** MAX-1: citas activas por cliente que decidió el dueño (null = [BookingPolicy.maxActivePerClient]). */
    val maxActive: Int? = null
)

/** MAX-1: rango que puede elegir el dueño (también en las reglas). */
object ActiveLimit {
    const val MIN = 1
    const val MAX = 5

    fun isValid(n: Int) = n in MIN..MAX
}

data class BookingRequest(
    val tenantId: String,
    /** Zona horaria de la barbería (B6): "hoy" y "ahora" se calculan aquí, no con la del teléfono. */
    val zone: ZoneId,
    val clientUid: String,
    val clientName: String,
    val barberId: String,
    val serviceId: String,
    val date: LocalDate,
    val startMinute: Int,
    /** R-14: uno de los estilos del servicio, o null. */
    val style: String? = null,
    /** PROD-1: ids de los extras del catálogo que agregó el cliente. */
    val extraIds: List<String> = emptyList(),
    /** NOTE-1: nota opcional para el barbero («Voy con prisa»…). */
    val note: String? = null,
    /** MAX-1: el límite de la barbería ([Barbershop.maxActive]); fuera de rango vale el de siempre. */
    val maxActive: Int? = null,
    /** SRV-2: segundo servicio de la cita (máximo 2); null o el mismo = uno solo. */
    val secondServiceId: String? = null
)

/** NOTE-1: la nota se guarda sin espacios de sobra y de hasta [MAX] letras (como las reglas); vacía = sin nota. */
object BookingNote {
    const val MAX = 80

    fun clean(text: String?): String? = text?.trim()?.replace(Regex("\\s+"), " ")?.take(MAX)?.trim()?.ifEmpty { null }
}

/** N1: cita que agenda el personal para un cliente sin cuenta. */
data class WalkInRequest(
    val tenantId: String,
    val zone: ZoneId,
    val clientName: String,
    val clientPhone: String?,
    val barberId: String,
    val serviceId: String,
    val date: LocalDate,
    val startMinute: Int
)

sealed interface BookingFailure {
    data object SlotTaken : BookingFailure
    data object SlotUnavailable : BookingFailure
    data object ServiceUnavailable : BookingFailure

    /** R-14: el estilo elegido ya no está en el catálogo. */
    data object StyleUnavailable : BookingFailure

    /** PROD-1: el extra se apagó o ya no existe. */
    data object ExtraUnavailable : BookingFailure
    data object BarberUnavailable : BookingFailure
    data object TooManyActive : BookingFailure
    data object CancelTooLate : BookingFailure

    /** U14: el personal ya no puede cancelar porque pasó la hora: se marca atendida o «no llegó». */
    data object StaffCancelAfterStart : BookingFailure
    data object NotYours : BookingFailure

    /** REF-1: el amigo invitado todavía no va a su primera cita. */
    data object NotYetVisited : BookingFailure

    /** NS-4: la barbería no ha puesto su ubicación en el mapa (no se puede calcular cuánto falta). */
    data object NoShopLocation : BookingFailure
    data object AlreadyClosed : BookingFailure
    data object InvalidCode : BookingFailure

    /** Q-R: se escaneó un QR que no es el de una barbería. */
    data object NotShareQr : BookingFailure
    data object HasActiveAppointments : BookingFailure

    /** PRD-2: cantidad fuera de 1–99 o venta de más de \$100,000. */
    data object InvalidQuantity : BookingFailure

    /** Bloque 10: la prueba o el plan vencieron, o la licencia está suspendida: no se crean citas nuevas. */
    data object NotTakingBookings : BookingFailure

    /**
     * A7-d: Spark llegó a su límite del día (p. ej. 20 000 borrados). Mañana se reintenta y sigue donde quedó.
     * A7-d-b: [erased] = documentos que se alcanzaron a borrar en este intento (0 si no era un borrado).
     */
    data class DailyLimit(val erased: Int = 0) : BookingFailure

    /** RW-1: visitas fuera de 3–30 o premio de más de 40 letras. */
    data object InvalidRewards : BookingFailure
    data object InvalidLocation : BookingFailure

    /** N4: la nueva hora quedó, pero la anterior no se pudo cancelar (sin red): hay que cancelarla a mano. */
    data object OldNotCancelled : BookingFailure
    data object TooEarly : BookingFailure

    /** P2: penalizado por no-shows hasta [until]. */
    data class Penalized(val until: Instant) : BookingFailure
    data object NoRewardAvailable : BookingFailure

    /** N1: nombre vacío o teléfono inválido. */
    data object InvalidClient : BookingFailure
    data object NoConnection : BookingFailure

    /** A16: sin permiso (le quitaron el acceso o la barbería ya no existe). */
    data object NoAccess : BookingFailure

    /** A7-c: la barbería guardada ya no existe (se borró). */
    data object ShopGone : BookingFailure

    /** F7-2: pasaron los 15 minutos para deshacer. */
    data object UndoExpired : BookingFailure

    /** F7-2: ya canjeó un premio contando esa visita. */
    data object RewardAlreadyUsed : BookingFailure
    data class Unknown(val detail: String? = null) : BookingFailure
}

typealias BookingResult<T> = AppResult<BookingFailure, T>

/** Error de un Flow del repositorio (los Flow no devuelven AppResult). */
class BookingException(val failure: BookingFailure) : Exception(failure.toString())

/** Unidad de agenda: bloques de 5 minutos (la misma que usa el catálogo para horarios y duraciones). */
const val SLOT_UNIT = 5

/** Bloques de 5 min que ocupa una cita que empieza en [start] y dura [duration] minutos. */
fun slotKeys(start: Int, duration: Int): Set<Int> = (start until start + duration step SLOT_UNIT).toSet()

/** Id del documento de agenda de un barbero en un día: `b1_2026-11-16`. */
fun dayId(barberId: String, date: LocalDate) = "${barberId}_$date"
