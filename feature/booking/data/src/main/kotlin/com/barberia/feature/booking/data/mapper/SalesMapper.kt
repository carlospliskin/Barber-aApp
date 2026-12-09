package com.barberia.feature.booking.data.mapper

import com.barberia.feature.booking.domain.model.CounterSale
import com.barberia.feature.booking.domain.model.MonthSales
import com.barberia.feature.booking.domain.model.SalesDelta
import com.barberia.feature.booking.domain.model.SalesLine
import com.barberia.feature.booking.domain.model.WeekHour
import com.barberia.feature.catalog.domain.model.Money
import java.time.DayOfWeek
import java.time.YearMonth

/** VT-1: sumar [by] al número que haya (el gateway lo convierte en `FieldValue.increment`). */
internal data class Increment(val by: Long) {
    constructor(by: Int) : this(by.toLong())
}

/**
 * VT-1: resumen del mes `tenants/{t}/stats/{yyyy-MM}`:
 * `completed`, `noShows`, `cents`, `extrasCents` (VT-4), `services.{id}.{name,n,cents}`, `barbers.{id}.{name,n,cents}`,
 * `hours.{MONDAY_10}` (clientes atendidos) y `days.{16}` (centavos cobrados).
 */
internal object SalesMapper {
    fun monthId(month: YearMonth): String = month.toString()

    fun increments(d: SalesDelta): Map<String, Any?> = buildMap {
        put("completed", Increment(d.completed))
        put("noShows", Increment(d.noShows))
        put("cents", Increment(d.cents))
        // VT-4: solo si hubo extras (las citas sin extras no necesitan el campo nuevo de las reglas).
        if (d.extrasCents != 0L) put("extrasCents", Increment(d.extrasCents))
        if (d.completed != 0) {
            put("services", mapOf(d.serviceId to line(d.serviceName, d)))
            put("barbers", mapOf(d.barberId to line(d.barberName, d)))
            put("hours", mapOf("${d.hour.day.name}_${d.hour.hour}" to Increment(d.completed)))
            put("days", mapOf(d.day.toString() to Increment(d.cents)))
            // SUG-1-b: estilo atendido por servicio
            d.style?.let { put("styles", mapOf(d.serviceId to mapOf(it to Increment(d.completed)))) }
        }
    }

    /** PRD-2: documento `sales/{id}` de una venta de mostrador (`createdAt` lo pone el gateway). */
    fun counterSale(s: CounterSale): Map<String, Any?> = mapOf(
        "productId" to s.productId,
        "productName" to s.productName,
        "unitCents" to s.unitPrice.cents,
        "quantity" to s.quantity.toLong(),
        "cents" to s.total.cents,
        "date" to s.date.toString(),
        "soldBy" to s.soldBy
    )

    /** PRD-2-d: una venta guardada (con su id y, si se deshizo, cuándo). */
    fun counterSaleFrom(tenantId: String, id: String, m: Map<String, Any?>): CounterSale = CounterSale(
        tenantId = tenantId,
        productId = m["productId"] as String,
        productName = m["productName"] as String,
        unitPrice = Money((m["unitCents"] as Number).toLong()),
        quantity = (m["quantity"] as Number).toInt(),
        date = java.time.LocalDate.parse(m["date"] as String),
        soldBy = m["soldBy"] as String,
        id = id,
        soldAt = m["createdAt"] as? java.time.Instant,
        undoneAt = m["undoneAt"] as? java.time.Instant
    )

    /** PRD-2: lo que suma al mes: total, mostrador y su día (no es una cita atendida). */
    fun counterIncrements(s: CounterSale): Map<String, Any?> = mapOf(
        "cents" to Increment(s.total.cents),
        "counterSales" to Increment(1),
        "counterCents" to Increment(s.total.cents),
        "days" to mapOf(s.date.dayOfMonth.toString() to Increment(s.total.cents))
    )

    /** PRD-2-c: lo contrario de [counterIncrements]. */
    fun counterDecrements(s: CounterSale): Map<String, Any?> = mapOf(
        "cents" to Increment(-s.total.cents),
        "counterSales" to Increment(-1),
        "counterCents" to Increment(-s.total.cents),
        "days" to mapOf(s.date.dayOfMonth.toString() to Increment(-s.total.cents))
    )

    /** PROP-1: la propina suma al total de propinas y a las de su barbero (no a lo cobrado). */
    fun tipIncrements(barberId: String, cents: Long): Map<String, Any?> =
        mapOf("tipsCents" to Increment(cents), "tips" to mapOf(barberId to Increment(cents)))

    private fun line(name: String, d: SalesDelta) = mapOf("name" to name, "n" to Increment(d.completed), "cents" to Increment(d.cents))

    fun fromMap(raw: Map<String, Any?>?): MonthSales {
        raw ?: return MonthSales.EMPTY
        return MonthSales(
            completed = raw.int("completed"),
            noShows = raw.int("noShows"),
            revenue = Money(raw.long("cents")),
            extras = Money(raw.long("extrasCents")),
            counterSales = raw.int("counterSales"),
            counter = Money(raw.long("counterCents")),
            tips = Money(raw.long("tipsCents")),
            styles = (raw["styles"] as? Map<*, *>).orEmpty().entries.mapNotNull { (k, v) ->
                val service = k as? String ?: return@mapNotNull null
                service to (v as? Map<*, *>).orEmpty().entries.mapNotNull { (s, n) ->
                    (s as? String)?.let { it to ((n as? Number)?.toInt() ?: 0) }
                }.toMap()
            }.toMap(),
            tipsByBarber = (raw["tips"] as? Map<*, *>).orEmpty().entries.mapNotNull { (k, v) ->
                val id = k as? String ?: return@mapNotNull null
                id to Money((v as? Number)?.toLong() ?: 0)
            }.toMap(),
            services = lines(raw["services"]),
            barbers = lines(raw["barbers"]),
            hours = (raw["hours"] as? Map<*, *>).orEmpty().entries.mapNotNull { (k, v) ->
                val parts = (k as? String)?.split('_') ?: return@mapNotNull null
                val day = DayOfWeek.entries.find { it.name == parts.getOrNull(0) } ?: return@mapNotNull null
                val hour = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in 0..23 } ?: return@mapNotNull null
                WeekHour(day, hour) to ((v as? Number)?.toInt() ?: 0)
            }.toMap(),
            days = (raw["days"] as? Map<*, *>).orEmpty().entries.mapNotNull { (k, v) ->
                val day = (k as? String)?.toIntOrNull()?.takeIf { it in 1..31 } ?: return@mapNotNull null
                day to Money((v as? Number)?.toLong() ?: 0)
            }.toMap()
        )
    }

    private fun lines(any: Any?): List<SalesLine> = (any as? Map<*, *>).orEmpty().entries.mapNotNull { (k, v) ->
        val id = k as? String ?: return@mapNotNull null
        val m = v as? Map<*, *> ?: return@mapNotNull null
        SalesLine(id, m["name"] as? String ?: id, (m["n"] as? Number)?.toInt() ?: 0, Money((m["cents"] as? Number)?.toLong() ?: 0))
    }

    private fun Map<String, Any?>.long(key: String) = (this[key] as? Number)?.toLong() ?: 0L
    private fun Map<String, Any?>.int(key: String) = (this[key] as? Number)?.toInt() ?: 0
}
