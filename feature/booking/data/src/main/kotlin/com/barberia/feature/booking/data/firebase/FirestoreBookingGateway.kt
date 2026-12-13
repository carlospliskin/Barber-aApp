package com.barberia.feature.booking.data.firebase

import com.barberia.core.firebase.GatewayError
import com.barberia.core.firebase.ReadMeter
import com.barberia.core.firebase.firebaseCall
import com.barberia.core.firebase.read
import com.barberia.core.firebase.toGatewayError
import com.barberia.feature.booking.data.gateway.BookingGateway
import com.barberia.feature.booking.data.gateway.SlotTakenException
import com.barberia.feature.booking.data.mapper.Increment
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.time.Instant
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Costos (plan Spark):
 * - ver disponibilidad de un día: 1 lectura;
 * - reservar: 1 lectura + 2 escrituras (+ 2 lecturas de reglas);
 * - mis citas en vivo: 1 lectura por cita al abrir y 1 por cambio (máx. 50).
 */
internal class FirestoreBookingGateway(private val db: FirebaseFirestore) : BookingGateway {

    private fun tenantRef(id: String) = db.collection("tenants").document(id)

    override suspend fun getDay(tenantId: String, dayId: String): Map<String, Any?>? = firebaseCall {
        tenantRef(tenantId).collection("days").document(dayId).read().data
    }

    override suspend fun activeAppointments(tenantId: String, clientUid: String) = firebaseCall {
        tenantRef(tenantId).collection("appointments")
            .whereEqualTo("clientUid", clientUid)
            .whereIn("status", ACTIVE) // NS-3: las pedidas también apartan horario
            .read()
            .documents.map { it.id to it.data.orEmpty().fromFirestore() }
    }

    override suspend fun book(
        tenantId: String,
        apptId: String,
        appointment: Map<String, Any?>,
        dayId: String,
        keys: Set<String>,
        clientUid: String?,
        newClient: Map<String, Any?>?
    ) {
        unwrapSlotTaken {
            firebaseCall(requiresServer = true) {
                val dayRef = tenantRef(tenantId).collection("days").document(dayId)
                val apptRef = tenantRef(tenantId).collection("appointments").document(apptId)
                db.runTransaction { tx ->
                    // N1: una cita sin cuenta no tiene ficha (ni lectura extra)
                    val clientRef = clientUid?.let { tenantRef(tenantId).collection("clients").document(it) }
                    val hasClient = clientRef == null || tx.read(clientRef).exists()

                    // lecturas antes que escrituras
                    @Suppress("UNCHECKED_CAST")
                    val booked = (tx.read(dayRef).get("booked") as? Map<String, Any?>).orEmpty()
                    if (keys.any { it in booked }) throw SlotTakenException()
                    tx.set(apptRef, appointment.toFirestore() + ("createdAt" to FieldValue.serverTimestamp()))
                    tx.set(
                        dayRef,
                        mapOf(
                            "booked" to booked + keys.associateWith { apptId },
                            "lastOp" to apptId,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (!hasClient && clientRef != null && newClient != null) {
                        tx.set(clientRef, newClient + ("updatedAt" to FieldValue.serverTimestamp()))
                    }
                }.await()
            }
        }
    }

    override suspend fun move(tenantId: String, write: com.barberia.feature.booking.data.gateway.MoveWrite) {
        unwrapSlotTaken {
            firebaseCall(requiresServer = true) {
                val days = tenantRef(tenantId).collection("days")
                val appts = tenantRef(tenantId).collection("appointments")
                val newDay = days.document(write.newDayId)
                db.runTransaction { tx ->
                    @Suppress("UNCHECKED_CAST")
                    val booked = (tx.read(newDay).get("booked") as? Map<String, Any?>).orEmpty()
                    val sameDay = write.oldDayId == write.newDayId
                    // Los bloques de la propia cita no cuentan como ocupados (se puede correr 15 min).
                    if (write.newKeys.any { k -> booked[k] != null && !(sameDay && booked[k] == write.oldId) }) {
                        throw SlotTakenException()
                    }
                    val now = FieldValue.serverTimestamp()
                    tx.set(appts.document(write.newId), write.newAppointment.toFirestore() + ("createdAt" to now))
                    tx.update(appts.document(write.oldId), mapOf("status" to "CANCELLED", "movedTo" to write.newId, "updatedAt" to now))
                    val kept = if (sameDay) booked - write.oldKeys else booked
                    tx.set(
                        newDay,
                        mapOf(
                            "booked" to kept + write.newKeys.associateWith { write.newId },
                            "lastOp" to write.newId,
                            "updatedAt" to now
                        )
                    )
                    if (!sameDay) {
                        tx.update(
                            days.document(write.oldDayId),
                            write.oldKeys.associate { "booked.$it" to FieldValue.delete() } +
                                mapOf("lastOp" to write.oldId, "updatedAt" to now)
                        )
                    }
                }.await()
            }
        }
    }

    override suspend fun cancel(tenantId: String, apptId: String, dayId: String, keys: Set<String>, penaltyOf: String?) {
        firebaseCall {
            val batch = db.batch()
            batch.update(
                tenantRef(tenantId).collection("appointments").document(apptId),
                mapOf("status" to "CANCELLED", "updatedAt" to FieldValue.serverTimestamp()) +
                    (penaltyOf?.let { mapOf("penaltyOf" to it) } ?: emptyMap())
            )
            batch.update(
                tenantRef(tenantId).collection("days").document(dayId),
                keys.associate { "booked.$it" to FieldValue.delete() } +
                    mapOf("lastOp" to apptId, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
        }
    }

    override suspend fun walkInVisits(tenantId: String, phones: Set<String>) = firebaseCall {
        tenantRef(tenantId).collection("appointments")
            .whereEqualTo("clientUid", null)
            .whereEqualTo("status", "COMPLETED")
            .whereIn("clientPhone", phones.toList())
            .limit(WALK_IN_LIMIT)
            .read()
            .documents.map { it.id to it.data.orEmpty().fromFirestore() }
    }

    override suspend fun linkWalkIn(
        tenantId: String,
        apptId: String,
        clientUid: String,
        updateClient: (Map<String, Any?>?) -> Map<String, Any?>
    ) {
        firebaseCall(requiresServer = true) {
            val apptRef = tenantRef(tenantId).collection("appointments").document(apptId)
            val clientRef = tenantRef(tenantId).collection("clients").document(clientUid)
            db.runTransaction { tx ->
                val next = updateClient(tx.read(clientRef).data?.fromFirestore()).toFirestore() +
                    ("updatedAt" to FieldValue.serverTimestamp())
                tx.update(apptRef, mapOf("clientUid" to clientUid, "updatedAt" to FieldValue.serverTimestamp()))
                tx.set(clientRef, next)
            }.await()
        }
    }

    override suspend fun penaltyCancelled(tenantId: String, noShowId: String) = firebaseCall {
        tenantRef(tenantId).collection("appointments")
            .whereEqualTo("penaltyOf", noShowId)
            .read()
            .documents.map { it.id to it.data.orEmpty().fromFirestore() }
    }

    override suspend fun restore(tenantId: String, apptId: String, dayId: String, keys: Set<String>) {
        firebaseCall {
            val now = FieldValue.serverTimestamp()
            val batch = db.batch()
            batch.update(
                tenantRef(tenantId).collection("appointments").document(apptId),
                mapOf("status" to "BOOKED", "penaltyOf" to FieldValue.delete(), "updatedAt" to now)
            )
            batch.update(
                tenantRef(tenantId).collection("days").document(dayId),
                keys.associate { "booked.$it" to apptId } + mapOf("lastOp" to apptId, "updatedAt" to now)
            )
            batch.commit().await()
        }
    }

    override suspend fun announceOnTheWay(tenantId: String, apptId: String, etaMinutes: Int, distanceKm: Double?) {
        firebaseCall {
            val now = FieldValue.serverTimestamp()
            // NS-4: solo minutos y distancia (las reglas no aceptan otros campos: nunca coordenadas).
            // ETA-1: sin GPS no va la distancia
            val onTheWay = mapOf("at" to now, "etaMinutes" to etaMinutes) + (distanceKm?.let { mapOf("distanceKm" to it) } ?: emptyMap())
            tenantRef(tenantId).collection("appointments").document(apptId)
                .update(mapOf("onTheWay" to onTheWay, "updatedAt" to now))
                .await()
        }
    }

    override suspend fun rateVisit(tenantId: String, apptId: String, stars: Int) {
        firebaseCall {
            val now = FieldValue.serverTimestamp()
            tenantRef(tenantId).collection("appointments").document(apptId)
                .update(mapOf("rating" to mapOf("stars" to stars, "at" to now), "updatedAt" to now))
                .await()
        }
    }

    override suspend fun barberRating(tenantId: String, barberId: String): Pair<Double?, Long> = firebaseCall {
        val stars = com.google.firebase.firestore.AggregateField.average("rating.stars")
        val n = com.google.firebase.firestore.AggregateField.count()
        val snap = tenantRef(tenantId).collection("appointments")
            .whereEqualTo("barberId", barberId)
            .whereGreaterThan("rating.stars", 0)
            .aggregate(stars, n)
            .get(com.google.firebase.firestore.AggregateSource.SERVER)
            .await()
        snap.get(stars) to snap.get(n)
    }

    override suspend fun announceLate(tenantId: String, apptId: String, minutes: Int) {
        firebaseCall {
            val now = FieldValue.serverTimestamp()
            tenantRef(tenantId).collection("appointments").document(apptId)
                .update(mapOf("late" to mapOf("at" to now, "minutes" to minutes), "updatedAt" to now))
                .await()
        }
    }

    override suspend fun approve(tenantId: String, apptId: String) {
        firebaseCall {
            tenantRef(tenantId).collection("appointments").document(apptId)
                .update(mapOf("status" to "BOOKED", "updatedAt" to FieldValue.serverTimestamp()))
                .await()
        }
    }

    override suspend fun confirmAttendance(tenantId: String, apptId: String) {
        firebaseCall {
            val now = FieldValue.serverTimestamp()
            tenantRef(tenantId).collection("appointments").document(apptId)
                .update(mapOf("confirmedAt" to now, "updatedAt" to now))
                .await()
        }
    }

    override suspend fun addTip(tenantId: String, apptId: String, tipCents: Long, monthId: String, increments: Map<String, Any?>) {
        firebaseCall {
            val now = FieldValue.serverTimestamp()
            db.batch()
                .update(
                    tenantRef(tenantId).collection("appointments").document(apptId),
                    mapOf("tipCents" to tipCents, "tipAt" to now, "updatedAt" to now)
                )
                .set(
                    tenantRef(tenantId).collection("stats").document(monthId),
                    increments.asIncrements() + ("lastTip" to apptId) + ("updatedAt" to now),
                    com.google.firebase.firestore.SetOptions.merge()
                )
                .commit()
                .await()
        }
    }

    override suspend fun addExtras(tenantId: String, apptId: String, extras: List<Map<String, Any>>, priceCents: Long) {
        firebaseCall {
            tenantRef(tenantId).collection("appointments").document(apptId)
                .update(mapOf("extras" to extras, "priceCents" to priceCents, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
        }
    }

    override suspend fun removeExtra(
        tenantId: String,
        apptId: String,
        extras: List<Map<String, Any>>,
        removed: Map<String, Any>,
        priceCents: Long
    ) {
        firebaseCall {
            tenantRef(tenantId).collection("appointments").document(apptId)
                .update(
                    mapOf(
                        "extras" to extras,
                        "priceCents" to priceCents,
                        "removedExtra" to removed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
        }
    }

    override fun observeUpcoming(tenantId: String, clientUid: String, fromDate: String): Flow<List<Pair<String, Map<String, Any?>>>> =
        callbackFlow {
            // R4: solo de hoy en adelante, ordenadas. Índice compuesto en firebase/firestore.indexes.json.
            val registration = tenantRef(tenantId).collection("appointments")
                .whereEqualTo("clientUid", clientUid)
                .whereIn("status", ACTIVE) // U4: las canceladas no se leen (no se pagan). NS-3: con las pedidas
                .whereGreaterThanOrEqualTo("date", fromDate)
                .orderBy("date")
                .limit(MAX_LISTED)
                .addSnapshotListener { snapshot, error ->
                    ReadMeter.listened(snapshot)
                    if (error != null) {
                        close(error.toGatewayError())
                    } else {
                        trySend(snapshot?.documents.orEmpty().map { it.id to it.data.orEmpty().fromFirestore() })
                    }
                }
            awaitClose { registration.remove() }
        }

    override fun observeUnmarked(tenantId: String, from: String, before: String): Flow<List<Pair<String, Map<String, Any?>>>> =
        callbackFlow {
            val registration = tenantRef(tenantId).collection("appointments")
                .whereIn("status", ACTIVE)
                .whereGreaterThanOrEqualTo("date", from)
                .whereLessThan("date", before)
                .orderBy("date")
                .limit(MAX_UNMARKED)
                .addSnapshotListener { snapshot, error ->
                    ReadMeter.listened(snapshot)
                    if (error != null) {
                        close(error.toGatewayError())
                    } else {
                        trySend(snapshot?.documents.orEmpty().map { it.id to it.data.orEmpty().fromFirestore() })
                    }
                }
            awaitClose { registration.remove() }
        }

    override fun observeDay(tenantId: String, date: String, barberId: String?): Flow<List<Pair<String, Map<String, Any?>>>> = callbackFlow {
        var q = tenantRef(tenantId).collection("appointments").whereEqualTo("date", date)
        if (barberId != null) q = q.whereEqualTo("barberId", barberId) // las reglas exigen este filtro al barbero
        val registration = q.addSnapshotListener { snapshot, error ->
            ReadMeter.listened(snapshot)
            if (error != null) {
                close(error.toGatewayError())
            } else {
                trySend(snapshot?.documents.orEmpty().map { it.id to it.data.orEmpty().fromFirestore() })
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun setStatus(
        tenantId: String,
        apptId: String,
        status: String,
        clientUid: String?,
        updateClient: ((Map<String, Any?>?) -> Map<String, Any?>)?,
        sales: Pair<String, Map<String, Any?>>?,
        stock: Map<String, Long>
    ) {
        firebaseCall(requiresServer = true) {
            val apptRef = tenantRef(tenantId).collection("appointments").document(apptId)
            val salesRef = sales?.let { tenantRef(tenantId).collection("stats").document(it.first) }
            val clientRef = clientUid?.let { tenantRef(tenantId).collection("clients").document(it) }
            db.runTransaction { tx ->
                val next = if (clientRef != null && updateClient != null) {
                    updateClient(tx.read(clientRef).data?.fromFirestore()).toFirestore() +
                        ("updatedAt" to FieldValue.serverTimestamp())
                } else {
                    null // N1: cita sin cuenta
                }
                tx.update(apptRef, mapOf("status" to status, "updatedAt" to FieldValue.serverTimestamp()))
                if (clientRef != null && next != null) tx.set(clientRef, next)
                // VT-1: el resumen del mes se suma en el mismo cambio (si falla uno, no se aplica ninguno).
                if (salesRef != null && sales != null) {
                    tx.set(
                        salesRef,
                        sales.second.asIncrements() + ("lastOp" to apptId) + ("updatedAt" to FieldValue.serverTimestamp()),
                        com.google.firebase.firestore.SetOptions.merge()
                    )
                }
                // INV-1: los productos de la cita salen (o regresan) del inventario en el mismo cambio.
                if (stock.isNotEmpty()) {
                    tx.set(
                        inventoryRef(tenantId),
                        stockIncrements(stock),
                        com.google.firebase.firestore.SetOptions.merge()
                    )
                }
            }.await()
        }
    }

    private fun inventoryRef(tenantId: String) = tenantRef(tenantId).collection("inventory").document("stock")

    private fun stockIncrements(stock: Map<String, Long>): Map<String, Any?> = mapOf(
        "stock" to stock.mapValues { FieldValue.increment(it.value) },
        "updatedAt" to FieldValue.serverTimestamp()
    )

    override fun observeInventory(tenantId: String): Flow<Map<String, Any?>?> = callbackFlow {
        val registration = inventoryRef(tenantId).addSnapshotListener { snapshot, error ->
            ReadMeter.listened(snapshot)
            if (error != null) close(error.toGatewayError()) else trySend(snapshot?.data)
        }
        awaitClose { registration.remove() }
    }

    override suspend fun setStock(tenantId: String, productId: String, count: Long?) = firebaseCall {
        val data: Map<String, Any?> = if (count == null) {
            mapOf("tracked" to mapOf(productId to FieldValue.delete()), "updatedAt" to FieldValue.serverTimestamp())
        } else {
            mapOf(
                "stock" to mapOf(productId to count),
                "tracked" to mapOf(productId to true),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }
        inventoryRef(tenantId).set(data, com.google.firebase.firestore.SetOptions.merge()).await()
        Unit
    }

    override suspend fun addStock(tenantId: String, productId: String, delta: Long) = firebaseCall {
        inventoryRef(tenantId).set(stockIncrements(mapOf(productId to delta)), com.google.firebase.firestore.SetOptions.merge()).await()
        Unit
    }

    override suspend fun sellAtCounter(
        tenantId: String,
        sale: Map<String, Any?>,
        monthId: String,
        increments: Map<String, Any?>,
        stock: Map<String, Long>
    ): String = firebaseCall {
        val saleRef = tenantRef(tenantId).collection("sales").document()
        val statsRef = tenantRef(tenantId).collection("stats").document(monthId)
        db.batch()
            .apply {
                if (stock.isNotEmpty()) {
                    set(
                        inventoryRef(tenantId),
                        stockIncrements(stock),
                        com.google.firebase.firestore.SetOptions.merge()
                    )
                }
            }
            .set(saleRef, sale + ("createdAt" to FieldValue.serverTimestamp()))
            .set(
                statsRef,
                increments.asIncrements() + ("lastSale" to saleRef.id) + ("updatedAt" to FieldValue.serverTimestamp()),
                com.google.firebase.firestore.SetOptions.merge()
            )
            .commit()
            .await()
        saleRef.id
    }

    override suspend fun undoCounterSale(
        tenantId: String,
        saleId: String,
        monthId: String,
        decrements: Map<String, Any?>,
        stock: Map<String, Long>
    ) {
        firebaseCall {
            db.batch()
                .apply {
                    if (stock.isNotEmpty()) {
                        set(
                            inventoryRef(tenantId),
                            stockIncrements(stock),
                            com.google.firebase.firestore.SetOptions.merge()
                        )
                    }
                }
                .update(tenantRef(tenantId).collection("sales").document(saleId), "undoneAt", FieldValue.serverTimestamp())
                .set(
                    tenantRef(tenantId).collection("stats").document(monthId),
                    decrements.asIncrements() + ("lastUndo" to saleId) + ("updatedAt" to FieldValue.serverTimestamp()),
                    com.google.firebase.firestore.SetOptions.merge()
                )
                .commit()
                .await()
        }
    }

    override fun observeDaySales(tenantId: String, date: String): Flow<List<Pair<String, Map<String, Any?>>>> = callbackFlow {
        val registration = tenantRef(tenantId).collection("sales").whereEqualTo("date", date).limit(DAY_SALES_LIMIT)
            .addSnapshotListener { snapshot, error ->
                ReadMeter.listened(snapshot)
                if (error != null) {
                    close(error.toGatewayError())
                } else {
                    trySend(snapshot?.documents.orEmpty().map { it.id to it.data.orEmpty().fromFirestore() })
                }
            }
        awaitClose { registration.remove() }
    }

    override fun observeSales(tenantId: String, monthId: String): Flow<Map<String, Any?>?> = callbackFlow {
        val registration = tenantRef(tenantId).collection("stats").document(monthId).addSnapshotListener { snapshot, error ->
            ReadMeter.listened(snapshot)
            if (error != null) close(error.toGatewayError()) else trySend(snapshot?.data)
        }
        awaitClose { registration.remove() }
    }

    override suspend fun getAppointment(tenantId: String, id: String): Map<String, Any?>? = firebaseCall {
        tenantRef(tenantId).collection("appointments").document(id).read().data?.fromFirestore()
    }

    override suspend fun createdSince(tenantId: String, barberId: String?, since: java.time.Instant) = firebaseCall {
        var q = tenantRef(tenantId).collection("appointments") as com.google.firebase.firestore.Query
        if (barberId != null) q = q.whereEqualTo("barberId", barberId)
        q.whereGreaterThan("createdAt", com.google.firebase.Timestamp(java.util.Date.from(since)))
            .limit(NEW_LIMIT)
            .get(com.google.firebase.firestore.Source.SERVER)
            .await()
            .documents
            .map { it.id to it.data.orEmpty().fromFirestore() }
    }

    private fun clientRef(tenantId: String, uid: String) = tenantRef(tenantId).collection("clients").document(uid)

    override suspend fun getClient(tenantId: String, uid: String): Map<String, Any?>? = firebaseCall {
        clientRef(tenantId, uid).read().data?.fromFirestore()
    }

    override fun observeClient(tenantId: String, uid: String): Flow<Map<String, Any?>?> = callbackFlow {
        val registration = clientRef(tenantId, uid).addSnapshotListener { snapshot, error ->
            ReadMeter.listened(snapshot)
            if (error != null) close(error.toGatewayError()) else trySend(snapshot?.data?.fromFirestore())
        }
        awaitClose { registration.remove() }
    }

    override suspend fun searchClients(tenantId: String, prefix: String, limit: Long) = firebaseCall {
        tenantRef(tenantId).collection("clients")
            .orderBy("nameKey")
            .startAt(prefix)
            .endAt(prefix + "\uf8ff")
            .limit(limit)
            .read()
            .documents.map { it.id to it.data.orEmpty().fromFirestore() }
    }

    override suspend fun clientsMissingSearchKey(tenantId: String, limit: Long) = firebaseCall {
        val clients = tenantRef(tenantId).collection("clients")
        val server = com.google.firebase.firestore.AggregateSource.SERVER
        val all = clients.count().read().count
        val keyed = clients.orderBy("nameKey").count().read().count
        if (all == keyed) {
            emptyList()
        } else {
            clients.limit(limit).read().documents
                .filter { !it.contains("nameKey") }
                .map { it.id to it.data.orEmpty().fromFirestore() }
        }
    }

    override suspend fun setClientSearchKey(tenantId: String, uid: String, key: String) {
        firebaseCall { clientRef(tenantId, uid).update("nameKey", key).await() }
    }

    override fun observeClients(tenantId: String, limit: Long): Flow<List<Pair<String, Map<String, Any?>>>> = callbackFlow {
        val registration = tenantRef(tenantId).collection("clients")
            .orderBy("updatedAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(limit.coerceIn(1, MAX_CLIENTS))
            .addSnapshotListener { snapshot, error ->
                ReadMeter.listened(snapshot)
                if (error != null) {
                    close(error.toGatewayError())
                } else {
                    trySend(snapshot?.documents.orEmpty().map { it.id to it.data.orEmpty().fromFirestore() })
                }
            }
        awaitClose { registration.remove() }
    }

    override suspend fun updateClient(tenantId: String, uid: String, update: (Map<String, Any?>) -> Map<String, Any?>?) {
        firebaseCall(requiresServer = true) {
            val ref = clientRef(tenantId, uid)
            db.runTransaction { tx ->
                val current = tx.read(ref).data?.fromFirestore() ?: return@runTransaction
                update(current)?.let { tx.set(ref, it.toFirestore() + ("updatedAt" to FieldValue.serverTimestamp())) }
            }.await()
        }
    }

    override suspend fun shareCode(code: String): String? = firebaseCall {
        db.collection("shareCodes").document(code).read().getString("tenantId")
    }

    override suspend fun vendorConfig(): Map<String, Any?>? = firebaseCall {
        db.collection("config").document("vendor").read().data
    }

    override suspend fun tenant(tenantId: String): Map<String, Any?>? = firebaseCall {
        tenantRef(tenantId).read().data?.let { data ->
            // Bloque 10: la fecha de la licencia sale de aquí como Instant (el repositorio no conoce Firebase)
            val license = data["license"] as? Map<*, *> ?: return@let data
            data + ("license" to license + ("expiresAt" to (license["expiresAt"] as? Timestamp)?.toInstant()))
        }
    }

    override suspend fun hasBookedFrom(tenantId: String, fromDate: String): Boolean = firebaseCall {
        !tenantRef(tenantId).collection("appointments")
            .whereIn("status", ACTIVE) // NS-3: las pedidas también apartan horario
            .whereGreaterThanOrEqualTo("date", fromDate)
            .limit(1)
            .read().isEmpty
    }

    override suspend fun updateLocation(tenantId: String, location: Map<String, Any?>) = firebaseCall {
        tenantRef(tenantId).update("location", location).await()
        Unit
    }

    override suspend fun updateRewards(tenantId: String, rewards: Map<String, Any?>) = firebaseCall {
        tenantRef(tenantId).update("rewards", rewards).await()
        Unit
    }

    override suspend fun updateMaxActive(tenantId: String, n: Int) = firebaseCall {
        tenantRef(tenantId).update("maxActive", n.toLong()).await()
        Unit
    }

    override suspend fun updatePopular(tenantId: String, popular: Map<String, Any?>) = firebaseCall {
        tenantRef(tenantId).update("popular", popular).await()
        Unit
    }

    private fun referralRef(tenantId: String, friendUid: String) = tenantRef(tenantId).collection("referrals").document(friendUid)

    override suspend fun recordReferral(tenantId: String, friendUid: String, by: String) = firebaseCall {
        referralRef(tenantId, friendUid).set(mapOf("by" to by, "createdAt" to FieldValue.serverTimestamp())).await()
        Unit
    }

    override fun observeReferrals(tenantId: String): Flow<List<Pair<String, Map<String, Any?>>>> = callbackFlow {
        val registration = tenantRef(tenantId).collection("referrals")
            .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(MAX_REFERRALS)
            .addSnapshotListener { snapshot, error ->
                ReadMeter.listened(snapshot)
                if (error != null) {
                    close(error.toGatewayError())
                } else {
                    trySend(snapshot?.documents.orEmpty().map { it.id to it.data.orEmpty().fromFirestore() })
                }
            }
        awaitClose { registration.remove() }
    }

    override suspend fun completedAppointments(tenantId: String, clientUid: String, limit: Int) = firebaseCall {
        // NAV-5-b: índice compuesto clientUid + status + date (desc) en firebase/firestore.indexes.json.
        tenantRef(tenantId).collection("appointments")
            .whereEqualTo("clientUid", clientUid)
            .whereEqualTo("status", "COMPLETED")
            .orderBy("date", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(limit.toLong())
            .read()
            .documents.map { it.id to it.data.orEmpty().fromFirestore() }
    }

    override suspend fun referralsBy(tenantId: String, by: String, limit: Int) = firebaseCall {
        tenantRef(tenantId).collection("referrals")
            .whereEqualTo("by", by)
            .limit(limit.toLong())
            .read()
            .documents.map { it.id to it.data.orEmpty().fromFirestore() }
    }

    override suspend fun giveReferralStamp(tenantId: String, friendUid: String, by: String) = firebaseCall {
        val now = FieldValue.serverTimestamp()
        // REF-1-c: el amigo gana su sello de bienvenida; a quien lo invitó se le cuenta un amigo (cada 3, un premio).
        db.batch()
            .update(referralRef(tenantId, friendUid), "rewardedAt", now)
            .update(
                clientRef(tenantId, friendUid),
                mapOf(
                    "bonus" to FieldValue.increment(1),
                    "lastReferral" to friendUid,
                    "updatedAt" to now
                )
            )
            .update(clientRef(tenantId, by), mapOf("referred" to FieldValue.increment(1), "lastReferral" to friendUid, "updatedAt" to now))
            .commit().await()
        Unit
    }

    override suspend fun updateTheme(tenantId: String, theme: String) = firebaseCall {
        tenantRef(tenantId).update("theme", theme).await()
        Unit
    }

    override suspend fun claimShareCode(tenantId: String, code: String): Boolean = firebaseCall {
        val ref = db.collection("shareCodes").document(code)
        if (ref.read().exists()) return@firebaseCall false
        db.batch()
            .set(ref, mapOf("tenantId" to tenantId, "createdAt" to FieldValue.serverTimestamp()))
            .update(tenantRef(tenantId), "shareCode", code)
            .commit().await()
        true
    }

    private companion object {
        /** N1-c: visitas sin app que se buscan de una vez. */
        const val WALK_IN_LIMIT = 50L

        const val MAX_LISTED = 20L
        const val MAX_UNMARKED = 30L

        /** NS-3: estados que apartan horario. */
        val ACTIVE = listOf("BOOKED", "PENDING")
        const val MAX_CLIENTS = 500L // F7-5: de 50 en 50 con «Ver más», hasta 500
        const val MAX_REFERRALS = 50L // REF-1
    }
}

/** B11: Firebase envuelve la excepción lanzada dentro de la transacción; aquí se recupera. */
internal suspend fun <T> unwrapSlotTaken(block: suspend () -> T): T = try {
    block()
} catch (e: GatewayError) {
    if (generateSequence<Throwable>(e) { it.cause }.any { it is SlotTakenException }) throw SlotTakenException()
    throw e
}

/** VT-1: [Increment] → `FieldValue.increment`, también dentro de mapas anidados. */
@Suppress("UNCHECKED_CAST")
private fun Map<String, Any?>.asIncrements(): Map<String, Any?> = mapValues { (_, v) ->
    when (v) {
        is Increment -> FieldValue.increment(v.by)
        is Map<*, *> -> (v as Map<String, Any?>).asIncrements()
        else -> v
    }
}

private fun Map<String, Any?>.toFirestore(): Map<String, Any?> =
    mapValues { (_, v) -> if (v is Instant) Timestamp(v.epochSecond, v.nano) else v }

/** Timestamp → Instant, también dentro de mapas anidados (NS-4: `onTheWay.at`). */
@Suppress("UNCHECKED_CAST")
internal fun Map<String, Any?>.fromFirestore(): Map<String, Any?> = mapValues { (_, v) ->
    when (v) {
        is Timestamp -> Instant.ofEpochSecond(v.seconds, v.nanoseconds.toLong())
        is Map<*, *> -> (v as Map<String, Any?>).fromFirestore()
        else -> v
    }
}

private const val NEW_LIMIT = 20L
private const val DAY_SALES_LIMIT = 100L
