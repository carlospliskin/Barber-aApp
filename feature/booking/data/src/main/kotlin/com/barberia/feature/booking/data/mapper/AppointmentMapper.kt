package com.barberia.feature.booking.data.mapper

import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.BookedExtra
import com.barberia.feature.booking.domain.model.OnTheWay
import com.barberia.feature.booking.domain.model.dayId
import com.barberia.feature.catalog.domain.model.Money
import java.time.Instant
import java.time.LocalDate

/** Cita ↔ mapa con exactamente los campos que exigen las reglas (`slotKeys`, `dayId`, `startsAt`). */
internal object AppointmentMapper {

    fun extraToMap(e: com.barberia.feature.booking.domain.model.BookedExtra): Map<String, Any> =
        mapOf("name" to e.name, "priceCents" to e.price.cents)

    fun toMap(a: Appointment): Map<String, Any?> = listOfNotNull<Pair<String, Any>>(
        a.clientPhone?.let { "clientPhone" to it }, // N1: solo citas sin cuenta
        a.style?.let { "style" to it }, // R-14: solo si eligió estilo
        a.note?.let { "note" to it }, // NOTE-1
        a.movedFrom?.let { "movedFrom" to it }, // MOV-1: solo la que se movió (agendar sin app no la acepta)
        a.serviceIds.takeIf { it.size == 2 }?.let { "serviceIds" to it }, // SRV-2: solo con dos servicios
        // PROD-1: solo si agregó extras
        a.extras.takeIf {
            it.isNotEmpty()
        }?.let { list -> "extras" to list.map(::extraToMap) }
    ).toMap() + mapOf(
        "clientUid" to a.clientUid,
        "clientName" to a.clientName,
        "barberId" to a.barberId,
        "barberName" to a.barberName,
        "serviceId" to a.serviceId,
        "serviceName" to a.serviceName,
        "priceCents" to a.price.cents,
        "date" to a.date.toString(),
        "startMinute" to a.startMinute.toLong(),
        "endMinute" to a.endMinute.toLong(),
        "startsAt" to a.startsAt,
        "status" to a.status.name,
        "slotKeys" to a.slots.sorted().map { it.toString() },
        "dayId" to dayId(a.barberId, a.date)
    )

    fun fromMap(id: String, tenantId: String, m: Map<String, Any?>): Appointment? = runCatching {
        Appointment(
            id = id,
            tenantId = tenantId,
            clientUid = m["clientUid"] as? String, // N1: null = sin cuenta
            clientName = m["clientName"] as? String ?: "",
            barberId = m["barberId"] as String,
            barberName = m["barberName"] as? String ?: "",
            serviceId = m["serviceId"] as String,
            serviceName = m["serviceName"] as? String ?: "",
            price = Money((m["priceCents"] as Number).toLong()),
            date = LocalDate.parse(m["date"] as String),
            startMinute = (m["startMinute"] as Number).toInt(),
            endMinute = (m["endMinute"] as Number).toInt(),
            status = AppointmentStatus.valueOf(m["status"] as String),
            startsAt = m["startsAt"] as Instant,
            clientPhone = m["clientPhone"] as? String,
            markedAt = m["updatedAt"] as? Instant, // F7-2 (la pone el servidor)
            style = m["style"] as? String,
            note = m["note"] as? String, // NOTE-1
            serviceIds = (m["serviceIds"] as? List<*>)?.filterIsInstance<String>().orEmpty(), // SRV-2
            confirmedAt = m["confirmedAt"] as? Instant, // NS-2
            penaltyOf = m["penaltyOf"] as? String, // F7-2-b
            movedFrom = m["movedFrom"] as? String, // MOV-1
            movedTo = m["movedTo"] as? String, // MOV-2: solo se lee (lo escribe la transacción de mover)
            tip = (m["tipCents"] as? Number)?.let { Money(it.toLong()) }, // PROP-1: solo se lee (lo escribe addTip)
            onTheWay = (m["onTheWay"] as? Map<*, *>)?.let { ot ->
                // NS-4
                val at = ot["at"] as? Instant ?: return@let null
                val eta = (ot["etaMinutes"] as? Number)?.toInt() ?: return@let null
                val km = (ot["distanceKm"] as? Number)?.toDouble() // ETA-1: sin GPS no hay
                OnTheWay(at, eta, km)
            },
            rating = ((m["rating"] as? Map<*, *>)?.get("stars") as? Number)?.toInt()?.takeIf { it in 1..5 }, // RATE-1
            late = (m["late"] as? Map<*, *>)?.let { l ->
                // LATE-1
                val at = l["at"] as? Instant ?: return@let null
                val minutes = (l["minutes"] as? Number)?.toInt() ?: return@let null
                com.barberia.feature.booking.domain.model.LateNotice(at, minutes)
            },
            extras = (m["extras"] as? List<*>).orEmpty().mapNotNull { e ->
                val em = e as? Map<*, *> ?: return@mapNotNull null
                val name = em["name"] as? String ?: return@mapNotNull null
                val cents = (em["priceCents"] as? Number)?.toLong() ?: return@mapNotNull null
                BookedExtra(name, Money(cents))
            }
        )
    }.getOrNull()

    /** `{"600": "a1", "605": "a1"}` → {600, 605}. Claves que no son número se ignoran. */
    fun bookedMinutes(day: Map<String, Any?>?): Set<Int> =
        (day?.get("booked") as? Map<*, *>).orEmpty().keys.mapNotNull { (it as? String)?.toIntOrNull() }.toSet()
}
