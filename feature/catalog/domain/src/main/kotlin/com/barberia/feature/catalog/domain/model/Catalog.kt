package com.barberia.feature.catalog.domain.model

import java.time.DayOfWeek
import java.time.LocalDate

/** Dinero en centavos (evita errores de redondeo con Double). */
@JvmInline
value class Money(val cents: Long) {
    /** «$56,900» o «$153.74»: coma de miles (MON-1) y centavos solo si hay. */
    val label: String
        get() {
            val abs = kotlin.math.abs(cents)
            val pesos = (abs / 100).toString().reversed().chunked(3).joinToString(",").reversed()
            val rest = abs % 100
            val sign = if (cents < 0) "-" else ""
            return if (rest == 0L) "$sign$$pesos" else "$sign$$pesos.${rest.toString().padStart(2, '0')}"
        }

    companion object {
        fun pesos(value: Long) = Money(value * 100)
    }
}

/** R-14: [styles] = variantes que el cliente elige (Mid fade, Low fade…); vacía = el servicio no tiene. */
data class Service(
    val id: String,
    val name: String,
    val durationMinutes: Int,
    val price: Money,
    val active: Boolean = true,
    val styles: List<String> = emptyList()
) {
    /** SRV-2: dos servicios en una cita («Corte + Barba»): se suman tiempo y precio; el id es el del primero. */
    operator fun plus(other: Service): Service = copy(
        name = "$name + ${other.name}",
        durationMinutes = durationMinutes + other.durationMinutes,
        price = Money(price.cents + other.price.cents),
        styles = (styles + other.styles).distinct()
    )
}

/** Lo que el dueño escribe en el formulario de servicio. */
data class ServiceDraft(val name: String, val durationMinutes: Int, val price: Money, val styles: List<String> = emptyList()) {
    /** R-14: estilos sin espacios de más, sin vacíos y sin repetir (sin importar mayúsculas). */
    val cleanStyles: List<String>
        get() = styles.map { it.trim().replace(Regex("\\s+"), " ") }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }

    companion object {
        const val MAX_STYLES = 60
        const val MAX_STYLE_LENGTH = 24
    }
}

/** Rango en minutos desde las 00:00. `end` es exclusivo. */
data class TimeRange(val startMinute: Int, val endMinute: Int) {
    val isValid: Boolean
        get() = startMinute in 0 until DAY && endMinute in 1..DAY && startMinute < endMinute &&
            startMinute % STEP == 0 && endMinute % STEP == 0

    fun overlaps(other: TimeRange) = startMinute < other.endMinute && other.startMinute < endMinute

    val startLabel: String get() = label(startMinute)
    val endLabel: String get() = label(endMinute)

    companion object {
        const val DAY = 24 * 60
        const val STEP = 5

        /** "09:30" → minutos. */
        fun of(start: String, end: String) = TimeRange(parse(start), parse(end))

        fun parse(hhmm: String): Int {
            val (h, m) = hhmm.split(':').map { it.trim().toInt() }
            return h * 60 + m
        }

        /** HORA-12: para mostrar, a 12 horas («5:30 p.m.»). */
        fun label(minute: Int) = com.barberia.core.common.clock12(minute)

        /** HORA-12: «17:30» (24 h) para los formularios: es lo que lee [parse]. */
        fun hhmm(minute: Int) = com.barberia.core.common.hhmm24(minute)
    }
}

data class WeeklySchedule(val days: Map<DayOfWeek, List<TimeRange>>) {
    val isEmpty: Boolean get() = days.values.all { it.isEmpty() }

    companion object {
        val EMPTY = WeeklySchedule(emptyMap())

        /** CFG-1: horario con el que llega el primer barbero (lunes a sábado, 10:00 a 20:00); se cambia en «Horario». */
        val DEFAULT = WeeklySchedule(
            DayOfWeek.entries.filter { it != DayOfWeek.SUNDAY }.associateWith { listOf(TimeRange(10 * 60, 20 * 60)) }
        )
    }
}

/** CFG-1: horario para un barbero nuevo: el del primer activo que ya tiene uno (el de la barbería); si no, [WeeklySchedule.DEFAULT]. */
val Catalog.scheduleForNewBarber: WeeklySchedule
    get() = barbers.firstOrNull { it.active && !it.schedule.isEmpty }?.schedule ?: WeeklySchedule.DEFAULT

/** A1: invitación de un solo uso para ligar un barbero del catálogo con una cuenta. */
data class StaffInvite(
    val code: String,
    val tenantId: String,
    val barberId: String,
    val barberName: String,
    val expiresAt: java.time.Instant,
    val usedBy: String?
)

/**
 * N2: excepción al horario de un barbero en una fecha: el día completo ([range] null) o solo un rango
 * ("hoy salgo temprano"). Vive en el documento del catálogo: no cuesta lecturas extra.
 */
data class TimeOff(val date: LocalDate, val range: TimeRange? = null) {
    val wholeDay: Boolean get() = range == null

    /** ¿Bloquea algo de [start, end) en [day]? */
    fun blocks(day: LocalDate, start: Int, end: Int): Boolean =
        day == date && (range == null || (start < range.endMinute && range.startMinute < end))
}

data class Barber(
    val id: String,
    val name: String,
    val active: Boolean = true,
    val schedule: WeeklySchedule = WeeklySchedule.EMPTY,
    val timeOff: List<TimeOff> = emptyList(),
    /** OWN-1: es el dueño, que también atiende. Va primero y no cuenta para el plan. */
    val owner: Boolean = false
) {
    /** U2 + N2: tiene horario ese día de la semana y no lo tiene libre completo. */
    fun worksOn(date: LocalDate): Boolean =
        !schedule.days[date.dayOfWeek].isNullOrEmpty() && timeOff.none { it.wholeDay && it.date == date }

    /** NOC-1: ¿ese día, después de [fromMinute], le quedan al menos [minutes] seguidos en algún turno? */
    fun hasTimeLeft(date: LocalDate, fromMinute: Int, minutes: Int): Boolean =
        worksOn(date) && schedule.days[date.dayOfWeek].orEmpty().any { it.endMinute - maxOf(it.startMinute, fromMinute) >= minutes }
}

/** OWN-1: barberos activos que cuentan para el plan (el dueño que atiende, si va primero, no; igual que las reglas). */
val Catalog.countedBarbers: Int
    get() = barbers.withIndex().count { (i, b) -> b.active && !(i == 0 && b.owner) }

/**
 * PROD-1: extra que el cliente agrega a su cita (cera, gel, masaje…). Lo define cada dueño.
 * [minutes] 0 = no lleva tiempo (un producto). [occupiesBarber]: si es false, el barbero puede atender a otro mientras.
 */
data class Extra(
    val id: String,
    val name: String,
    val price: Money,
    val minutes: Int = 0,
    val occupiesBarber: Boolean = false,
    val active: Boolean = true
) {
    /** Minutos que alarga la cita: solo los que ocupan al barbero. */
    val blockingMinutes: Int get() = if (occupiesBarber) minutes else 0

    /** PRD-1: algo que se vende (cera, gel, perfume): no lleva tiempo. Lo demás es un servicio extra (masaje). */
    val isProduct: Boolean get() = minutes == 0
}

data class ExtraDraft(val name: String, val price: Money, val minutes: Int = 0, val occupiesBarber: Boolean = false)

data class Catalog(val services: List<Service>, val barbers: List<Barber>, val version: Long, val extras: List<Extra> = emptyList()) {
    val bookableServices: List<Service> get() = services.filter { it.active }
    val bookableExtras: List<Extra> get() = extras.filter { it.active }

    /** Un barbero se puede reservar si está activo y tiene al menos un horario. */
    val bookableBarbers: List<Barber> get() = barbers.filter { it.active && !it.schedule.isEmpty }

    companion object {
        fun empty() = Catalog(emptyList(), emptyList(), version = 0)
    }
}

enum class CatalogError {
    NAME_REQUIRED,
    NAME_TOO_LONG,
    NAME_DUPLICATED,
    DURATION_INVALID,
    PRICE_INVALID,
    TOO_MANY_ITEMS,
    SCHEDULE_RANGE_INVALID,
    SCHEDULE_OVERLAP,

    /** N2: no se bloquea una fecha que ya pasó. */
    TIME_OFF_PAST,

    /** Fecha mal escrita en el formulario. */
    DATE_INVALID,

    /** R-14: más de 8 estilos o alguno de más de 24 letras. */
    STYLES_INVALID
}

/** Lleva un [CatalogFailure] por un Flow (los flujos solo pueden fallar con excepciones). */
class CatalogException(val failure: CatalogFailure) : Exception(failure.toString())

sealed interface CatalogFailure {
    data class Validation(val errors: Set<CatalogError>) : CatalogFailure
    data object NotFound : CatalogFailure
    data object NotOwner : CatalogFailure
    data object NoConnection : CatalogFailure
    data object InviteInvalid : CatalogFailure
    data object InviteExpired : CatalogFailure
    data object AlreadyStaff : CatalogFailure

    /** W3: ese barbero ya tiene una cuenta ligada; otra invitación ligaría una segunda. */
    data object BarberHasAccount : CatalogFailure

    /** Bloque 10: el plan ya tiene [max] barberos activos. */
    data class BarberLimit(val max: Int) : CatalogFailure
    data class Unknown(val detail: String? = null) : CatalogFailure
}
