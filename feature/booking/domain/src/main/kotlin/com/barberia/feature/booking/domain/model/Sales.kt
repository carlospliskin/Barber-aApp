package com.barberia.feature.booking.domain.model

import com.barberia.feature.catalog.domain.model.Money
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/** VT-1: día de la semana y hora (0–23) en que empezó una cita: una casilla del mapa de horas pico. */
data class WeekHour(val day: DayOfWeek, val hour: Int)

/** VT-1: una fila de "lo que más vende" (servicio o barbero). */
data class SalesLine(val id: String, val name: String, val count: Int, val revenue: Money)

/**
 * VT-1: lo que cambia en el resumen del mes cuando una cita cambia de estado. Se escribe en el mismo
 * cambio de estado (un documento por mes): ver las ventas cuesta 1 lectura aunque haya cientos de citas.
 */
data class SalesDelta(
    val month: YearMonth,
    val completed: Int,
    val noShows: Int,
    val cents: Long,
    val serviceId: String,
    val serviceName: String,
    val barberId: String,
    val barberName: String,
    val hour: WeekHour,
    val day: Int,
    // VT-4: de [cents], lo que vino de extras (cera, masaje…).
    val extrasCents: Long = 0,
    // SUG-1-b: estilo de la cita (cuenta en [MonthSales.styles] si se atendió).
    val style: String? = null
)

/** null = el cambio no mueve las ventas (p. ej. cancelar). Solo las atendidas suman dinero. */
fun salesDelta(a: Appointment, to: AppointmentStatus): SalesDelta? {
    fun sign(s: AppointmentStatus) = (if (to == s) 1 else 0) - (if (a.status == s) 1 else 0)
    val completed = sign(AppointmentStatus.COMPLETED)
    val noShows = sign(AppointmentStatus.NO_SHOW)
    if (completed == 0 && noShows == 0) return null
    return SalesDelta(
        month = YearMonth.from(a.date),
        completed = completed,
        noShows = noShows,
        cents = completed * a.price.cents,
        serviceId = a.serviceIds.takeIf { it.size == 2 }?.joinToString("+") ?: a.serviceId, // SRV-2: la pareja va en su línea
        serviceName = a.serviceName,
        barberId = a.barberId,
        barberName = a.barberName,
        hour = WeekHour(a.date.dayOfWeek, a.startMinute / MINUTES_PER_HOUR),
        day = a.date.dayOfMonth,
        extrasCents = completed * a.extras.sumOf { it.price.cents },
        style = a.style
    )
}

/** PRD-2: venta de mostrador: un producto (extra de 0 min) que se vende sin cita. */
data class CounterSale(
    val tenantId: String,
    val productId: String,
    val productName: String,
    val unitPrice: Money,
    val quantity: Int,
    /** Día de la barbería (su zona horaria) en que se vendió. */
    val date: LocalDate,
    /** uid de quien la vendió. */
    val soldBy: String,
    /** PRD-2-c: id del documento (lo da el servidor al vender; vacío antes de guardarla). */
    val id: String = "",
    /** PRD-2-c: cuándo se vendió (para el plazo de deshacer de quien la vendió). */
    val soldAt: java.time.Instant? = null,
    /** PRD-2-d: cuándo se deshizo (null = cuenta en el mes). */
    val undoneAt: java.time.Instant? = null
) {
    val total: Money get() = Money(unitPrice.cents * quantity)
    val undone: Boolean get() = undoneAt != null

    companion object {
        const val MAX_QUANTITY = 99

        /** Igual que las reglas: \$100,000 por venta como máximo. */
        const val MAX_CENTS = 10_000_000L

        /** PRD-2-c: quien la vendió la deshace en este plazo (igual que las reglas); el dueño, siempre. */
        val UNDO_WINDOW: java.time.Duration = java.time.Duration.ofMinutes(15)
    }
}

/** VT-1: ventas de un mes (solo atendidas) y horas pico (clientes atendidos por día y hora). */
data class MonthSales(
    val completed: Int,
    val noShows: Int,
    val revenue: Money,
    val services: List<SalesLine>,
    val barbers: List<SalesLine>,
    val hours: Map<WeekHour, Int>,
    /** Día del mes → lo cobrado ese día. */
    val days: Map<Int, Money>,
    /** VT-4: de [revenue], lo que vino de extras. */
    val extras: Money = Money(0),
    /** PRD-2: ventas de mostrador (productos sin cita) y lo que sumaron; ya van dentro de [revenue]. */
    val counterSales: Int = 0,
    val counter: Money = Money(0),
    /** PROP-1: propinas del mes; no van dentro de [revenue] (son del barbero, no de la barbería). */
    val tips: Money = Money(0),
    /** PROP-1: propinas por id de barbero. */
    val tipsByBarber: Map<String, Money> = emptyMap(),
    /** SUG-1-b: atendidas por servicio y estilo (servicio → estilo → cuántas). */
    val styles: Map<String, Map<String, Int>> = emptyMap()
) {
    /** SUG-1-b: el estilo más atendido del mes; en empate, el primero por nombre. */
    val topStyle: PopularStyle?
        get() = styles.flatMap { (service, byStyle) -> byStyle.map { (style, n) -> Triple(service, style, n) } }
            .filter { it.third > 0 }
            .sortedWith(compareByDescending<Triple<String, String, Int>> { it.third }.thenBy { it.second }.thenBy { it.first })
            .firstOrNull()?.let { PopularStyle(it.first, it.second) }

    /** VT-4: lo cobrado sin contar extras ni mostrador (cortes y servicios). */
    val servicesOnly: Money get() = Money(revenue.cents - extras.cents - counter.cents)

    /** Por cita atendida: el mostrador no cuenta (no es una cita). */
    val averageTicket: Money get() = if (completed <= 0) Money(0) else Money((revenue.cents - counter.cents) / completed)

    val topServices: List<SalesLine> get() = services.filter { it.count > 0 }.sortedByDescending { it.revenue.cents }
    val topBarbers: List<SalesLine> get() = barbers.filter { it.count > 0 }.sortedByDescending { it.revenue.cents }

    /** PROP-1: propinas por barbero (con su nombre si atendió este mes), de mayor a menor; [SalesLine.count] no aplica. */
    val tipRanking: List<SalesLine>
        get() = tipsByBarber.filterValues { it.cents > 0 }
            .map { (id, m) -> SalesLine(id, barbers.find { it.id == id }?.name ?: id, 0, m) }
            .sortedByDescending { it.revenue.cents }

    /** La casilla con más clientes; null si aún no hay ninguno. */
    val peak: WeekHour? get() = hours.filterValues { it > 0 }.maxByOrNull { it.value }?.key

    val bestDay: Int? get() = days.filterValues { it.cents > 0 }.maxByOrNull { it.value.cents }?.key

    companion object {
        val EMPTY = MonthSales(0, 0, Money(0), emptyList(), emptyList(), emptyMap(), emptyMap())

        /** Aplica un cambio (lo usa el repositorio falso y sirve de referencia para el real). */
        fun MonthSales.plus(d: SalesDelta): MonthSales {
            fun List<SalesLine>.bump(id: String, name: String): List<SalesLine> {
                val old = find { it.id == id } ?: SalesLine(id, name, 0, Money(0))
                val new = SalesLine(id, name, old.count + d.completed, Money(old.revenue.cents + d.cents))
                return filterNot { it.id == id } + new
            }
            return copy(
                completed = completed + d.completed,
                noShows = noShows + d.noShows,
                revenue = Money(revenue.cents + d.cents),
                extras = Money(extras.cents + d.extrasCents),
                services = if (d.completed != 0) services.bump(d.serviceId, d.serviceName) else services,
                barbers = if (d.completed != 0) barbers.bump(d.barberId, d.barberName) else barbers,
                hours = if (d.completed != 0) hours + (d.hour to (hours[d.hour] ?: 0) + d.completed) else hours,
                days = if (d.completed != 0) days + (d.day to Money((days[d.day]?.cents ?: 0) + d.cents)) else days,
                styles = d.style?.takeIf { d.completed != 0 }?.let { style ->
                    val byStyle = styles[d.serviceId].orEmpty()
                    styles + (d.serviceId to byStyle + (style to (byStyle[style] ?: 0) + d.completed))
                } ?: styles
            )
        }

        /** PRD-2: suma una venta de mostrador (como el repositorio real: total, mostrador y su día). */
        fun MonthSales.plus(s: CounterSale): MonthSales = copy(
            revenue = Money(revenue.cents + s.total.cents),
            counter = Money(counter.cents + s.total.cents),
            counterSales = counterSales + 1,
            days = days + (s.date.dayOfMonth to Money((days[s.date.dayOfMonth]?.cents ?: 0) + s.total.cents))
        )

        /** PRD-2-c: el mes sin esa venta (al deshacerla). */
        fun MonthSales.minus(s: CounterSale): MonthSales = copy(
            revenue = Money(revenue.cents - s.total.cents),
            counter = Money(counter.cents - s.total.cents),
            counterSales = counterSales - 1,
            days = days + (s.date.dayOfMonth to Money((days[s.date.dayOfMonth]?.cents ?: 0) - s.total.cents))
        )
    }
}

private const val MINUTES_PER_HOUR = 60

/**
 * PROP-1-b: cierre del día (para cuadrar la caja). Se calcula con las citas del día y las ventas de mostrador
 * que ya se leen; no guarda nada. Las propinas van aparte: son de cada barbero, no de la barbería.
 */
data class DayClose(
    val completed: Int,
    val noShows: Int,
    /** Citas del día reservadas que siguen sin marcar (atendida o no llegó). */
    val pending: Int,
    val services: Money,
    val counter: Money,
    val tips: Money,
    val barbers: List<Barber>
) {
    data class Barber(val id: String, val name: String, val completed: Int, val charged: Money, val tips: Money)

    val charged: Money get() = Money(services.cents + counter.cents)
    val isEmpty: Boolean get() = completed == 0 && noShows == 0 && pending == 0 && counter.cents == 0L

    companion object {
        fun of(appointments: List<Appointment>, sales: List<CounterSale>): DayClose {
            val done = appointments.filter { it.status == AppointmentStatus.COMPLETED }
            return DayClose(
                completed = done.size,
                noShows = appointments.count { it.status == AppointmentStatus.NO_SHOW },
                pending = appointments.count { it.status == AppointmentStatus.BOOKED },
                services = Money(done.sumOf { it.price.cents }),
                counter = Money(sales.filterNot { it.undone }.sumOf { it.total.cents }),
                tips = Money(done.sumOf { it.tip?.cents ?: 0 }),
                barbers = done.groupBy { it.barberId }.map { (id, list) ->
                    Barber(
                        id,
                        list.first().barberName,
                        list.size,
                        Money(list.sumOf { it.price.cents }),
                        Money(
                            list.sumOf {
                                it.tip?.cents
                                    ?: 0
                            }
                        )
                    )
                }.sortedByDescending { it.charged.cents }
            )
        }
    }
}
