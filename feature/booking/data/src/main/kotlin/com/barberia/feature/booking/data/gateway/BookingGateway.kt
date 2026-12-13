package com.barberia.feature.booking.data.gateway

import kotlinx.coroutines.flow.Flow

/** El día ya tenía alguno de los bloques pedidos (B3). */
internal class SlotTakenException : Exception()

/** Acceso crudo a Firestore para reservas. Los instantes viajan como `java.time.Instant`. */
internal interface BookingGateway {
    suspend fun getDay(tenantId: String, dayId: String): Map<String, Any?>?

    /** Citas BOOKED del cliente (solo filtros de igualdad: no requiere índice compuesto). */
    suspend fun activeAppointments(tenantId: String, clientUid: String): List<Pair<String, Map<String, Any?>>>

    /**
     * Transacción: si algún bloque ya existe lanza [SlotTakenException]; si no, escribe cita + bloques y,
     * si el cliente todavía no tiene ficha en esta barbería, la crea con [newClient] (F7-6).
     * N1: [clientUid] null = cita sin cuenta, sin ficha.
     */
    suspend fun book(
        tenantId: String,
        apptId: String,
        appointment: Map<String, Any?>,
        dayId: String,
        keys: Set<String>,
        clientUid: String?,
        newClient: Map<String, Any?>?
    )

    /**
     * MOV-1: transacción: crea la nueva (con `movedFrom`), cancela la anterior (con `movedTo`), suelta sus bloques
     * y toma los nuevos. Mismo día = una sola escritura del día. [SlotTakenException] si alguien ganó la hora.
     */
    suspend fun move(tenantId: String, write: MoveWrite)

    /** Batch: cita CANCELLED + quitar sus bloques del día. F7-2-b: [penaltyOf] = no-show que la canceló. */
    suspend fun cancel(tenantId: String, apptId: String, dayId: String, keys: Set<String>, penaltyOf: String? = null)

    /** N1-c: visitas COMPLETED con `clientUid == null` y `clientPhone in` [phones] (solo igualdades; máx. 50). */
    suspend fun walkInVisits(tenantId: String, phones: Set<String>): List<Pair<String, Map<String, Any?>>>

    /** N1-c: transacción: la cita toma [clientUid] y la ficha se escribe con [updateClient] (+ `updatedAt`). */
    suspend fun linkWalkIn(tenantId: String, apptId: String, clientUid: String, updateClient: (Map<String, Any?>?) -> Map<String, Any?>)

    /** F7-2-b: citas con `penaltyOf ==` [noShowId] (solo igualdad: sin índice compuesto). */
    suspend fun penaltyCancelled(tenantId: String, noShowId: String): List<Pair<String, Map<String, Any?>>>

    /** F7-2-b: batch: cita BOOKED (sin `penaltyOf`) + volver a ocupar sus bloques. */
    suspend fun restore(tenantId: String, apptId: String, dayId: String, keys: Set<String>)

    /** NS-4: `onTheWay {at (servidor), etaMinutes, distanceKm}` y `updatedAt`. */
    suspend fun announceOnTheWay(tenantId: String, apptId: String, etaMinutes: Int, distanceKm: Double?)

    /** RATE-1: `rating {stars, at (servidor)}` y `updatedAt`. */
    suspend fun rateVisit(tenantId: String, apptId: String, stars: Int)

    /** RATE-2: promedio (null = ninguna) y cuántas citas del barbero tienen `rating.stars`; una consulta de agregación. */
    suspend fun barberRating(tenantId: String, barberId: String): Pair<Double?, Long>

    /** LATE-1: `late {at (servidor), minutes}` y `updatedAt`. */
    suspend fun announceLate(tenantId: String, apptId: String, minutes: Int)

    /** NS-3: el personal aprueba una cita pedida (`status` PENDING → BOOKED). */
    suspend fun approve(tenantId: String, apptId: String)

    /** NS-2: el cliente confirma que va (`confirmedAt` y `updatedAt` con la hora del servidor). */
    suspend fun confirmAttendance(tenantId: String, apptId: String)

    /** PROP-1: `tipCents`/`tipAt` en la cita y [increments] + `lastTip` en `stats/{monthId}`, en un batch. */
    suspend fun addTip(tenantId: String, apptId: String, tipCents: Long, monthId: String, increments: Map<String, Any?>)

    /** PROD-2: reemplaza la lista de extras y el total (las reglas solo dejan agregar). */

    suspend fun addExtras(tenantId: String, apptId: String, extras: List<Map<String, Any>>, priceCents: Long)

    /** PROD-2-b: lista sin el extra, cuál se quitó (`removedExtra`, lo piden las reglas) y el total. */
    suspend fun removeExtra(tenantId: String, apptId: String, extras: List<Map<String, Any>>, removed: Map<String, Any>, priceCents: Long)

    /** R4: citas del cliente con `date >= fromDate` (yyyy-MM-dd), ordenadas por fecha, máx. 20. */
    fun observeUpcoming(tenantId: String, clientUid: String, fromDate: String): Flow<List<Pair<String, Map<String, Any?>>>>

    /**
     * PEND-1: citas activas (agendadas o pedidas) con `from <= date < before`, ordenadas por fecha, máx. 30.
     * Usa el índice (status, date) que ya existe; solo el dueño (las reglas no le piden filtro de barbero).
     */
    fun observeUnmarked(tenantId: String, from: String, before: String): Flow<List<Pair<String, Map<String, Any?>>>>

    /** A3: citas de un día (`date ==`, y `barberId ==` si se da). Solo igualdades: sin índice compuesto. */
    fun observeDay(tenantId: String, date: String, barberId: String?): Flow<List<Pair<String, Map<String, Any?>>>>

    /**
     * Transacción (P7/P9): lee la ficha del cliente, cambia el estado de la cita y escribe la ficha que
     * devuelva [updateClient] (la ficha nunca se pisa con un dato viejo). N1: sin cuenta, solo la cita.
     */
    suspend fun setStatus(
        tenantId: String,
        apptId: String,
        status: String,
        clientUid: String?,
        updateClient: ((Map<String, Any?>?) -> Map<String, Any?>)?,
        /** VT-1: (mes `yyyy-MM`, lo que se suma al resumen) en la misma transacción; null = no cambia. */
        sales: Pair<String, Map<String, Any?>>? = null,
        /** INV-1: piezas que cambian en la misma transacción (id del producto → +/-). */
        stock: Map<String, Long> = emptyMap()
    )

    /** INV-1: el documento del inventario (`stock`, `tracked`); null si no existe. */
    fun observeInventory(tenantId: String): Flow<Map<String, Any?>?>

    /** INV-1: pone las piezas y marca el producto como controlado; null lo deja de controlar. */
    suspend fun setStock(tenantId: String, productId: String, count: Long?)

    /** INV-1: suma o resta piezas (FieldValue.increment). */
    suspend fun addStock(tenantId: String, productId: String, delta: Long)

    /**
     * PRD-2: en un batch, crea `sales/{id}` con [sale] (+ `createdAt`) y suma [increments] a `stats/{monthId}` con
     * `lastSale` = ese id (las reglas comprueban que la suma sea exactamente la de la venta).
     */
    suspend fun sellAtCounter(
        tenantId: String,
        sale: Map<String, Any?>,
        monthId: String,
        increments: Map<String, Any?>,
        stock: Map<String, Long> = emptyMap()
    ): String

    /**
     * PRD-2-c: en un batch marca la venta (`undoneAt`) y resta del mes [decrements] con `lastUndo` = ese id
     * (las reglas comprueban que la resta sea exactamente la de la venta).
     */
    suspend fun undoCounterSale(
        tenantId: String,
        saleId: String,
        monthId: String,
        decrements: Map<String, Any?>,
        stock: Map<String, Long> = emptyMap()
    )

    /** PRD-2-d: ventas de mostrador de un día (`date ==`, máx. 100): (id, datos). */
    fun observeDaySales(tenantId: String, date: String): Flow<List<Pair<String, Map<String, Any?>>>>

    /** VT-1: resumen del mes (null si aún no hay nada). */
    fun observeSales(tenantId: String, monthId: String): Flow<Map<String, Any?>?>

    suspend fun getAppointment(tenantId: String, id: String): Map<String, Any?>?

    /**
     * NT-1: citas con `createdAt > since` (y `barberId ==` si se da; las reglas lo exigen al barbero). Máx. 20.
     * El del barbero usa el índice compuesto barberId + createdAt.
     */
    suspend fun createdSince(tenantId: String, barberId: String?, since: java.time.Instant): List<Pair<String, Map<String, Any?>>>

    suspend fun getClient(tenantId: String, uid: String): Map<String, Any?>?

    fun observeClient(tenantId: String, uid: String): Flow<Map<String, Any?>?>

    /** Máx. 50, los actualizados más recientemente (orderBy de un solo campo: sin índice compuesto). */
    fun observeClients(tenantId: String, limit: Long): Flow<List<Pair<String, Map<String, Any?>>>>

    /** F7-5: fichas con `nameKey` que empieza con [prefix] (orderBy de un solo campo: sin índice compuesto). */
    suspend fun searchClients(tenantId: String, prefix: String, limit: Long): List<Pair<String, Map<String, Any?>>>

    /**
     * F7-5-c: fichas sin `nameKey` (escritas antes de F7-5-b). Primero dos conteos (≈2 lecturas); solo si no
     * cuadran lee las fichas (hasta [limit]) y devuelve las que no tienen clave.
     */
    suspend fun clientsMissingSearchKey(tenantId: String, limit: Long): List<Pair<String, Map<String, Any?>>>

    /** F7-5-c: pone solo la clave de búsqueda (sin tocar `updatedAt`, para no cambiar el orden de la lista). */
    suspend fun setClientSearchKey(tenantId: String, uid: String, key: String)

    /** Transacción sobre la ficha; [update] devuelve null para no guardar. */
    suspend fun updateClient(tenantId: String, uid: String, update: (Map<String, Any?>) -> Map<String, Any?>?)

    suspend fun shareCode(code: String): String?

    /** Documento `tenants/{id}` o null. */
    suspend fun tenant(tenantId: String): Map<String, Any?>?

    /** LIC-3: documento `config/vendor` (contacto del CEO). */
    suspend fun vendorConfig(): Map<String, Any?>?

    /** N5: ¿alguna cita BOOKED con `date >= fromDate`? Límite 1 (índice compuesto status + date). */
    suspend fun hasBookedFrom(tenantId: String, fromDate: String): Boolean

    /** RW-1: cambia `rewards` (enabled, visits, reward); las reglas validan los límites. */

    // LOC-1: reemplaza el mapa completo (si ya no hay coordenadas, se van).
    suspend fun updateLocation(tenantId: String, location: Map<String, Any?>)

    suspend fun updateRewards(tenantId: String, rewards: Map<String, Any?>)

    /** MAX-1: `maxActive` (1–5; las reglas validan el rango). */
    suspend fun updateMaxActive(tenantId: String, n: Int)

    /** T1: cambia `theme` de la barbería (las reglas validan la lista). */
    suspend fun updateTheme(tenantId: String, theme: String)

    /** SUG-1-b: `popular` = {serviceId, style} en el documento de la barbería. */
    suspend fun updatePopular(tenantId: String, popular: Map<String, Any?>)

    /** REF-1: `referrals/{friendUid}` = {by, createdAt del servidor}. */
    suspend fun recordReferral(tenantId: String, friendUid: String, by: String)

    /** REF-1: las 50 invitaciones más recientes (id = uid del amigo). */
    fun observeReferrals(tenantId: String): Flow<List<Pair<String, Map<String, Any?>>>>

    /** NAV-5-b: citas atendidas del cliente, de la más nueva, con tope. */
    suspend fun completedAppointments(tenantId: String, clientUid: String, limit: Int): List<Pair<String, Map<String, Any?>>>

    /** NAV-5-b: invitaciones hechas por [by] (las reglas exigen ese filtro). */
    suspend fun referralsBy(tenantId: String, by: String, limit: Int): List<Pair<String, Map<String, Any?>>>

    /** REF-1-c: batch: `rewardedAt` en la invitación, `bonus` +1 al amigo y `referred` +1 a quien invitó (con `lastReferral`). */
    suspend fun giveReferralStamp(tenantId: String, friendUid: String, by: String)

    /** Crea `shareCodes/{code}` y lo guarda en la barbería. `false` si el código ya existe. */
    suspend fun claimShareCode(tenantId: String, code: String): Boolean
}

/** MOV-1: lo que escribe mover una cita. */
data class MoveWrite(
    val oldId: String,
    val oldDayId: String,
    val oldKeys: Set<String>,
    val newId: String,
    val newDayId: String,
    val newKeys: Set<String>,
    val newAppointment: Map<String, Any?>
)
