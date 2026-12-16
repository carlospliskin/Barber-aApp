package com.barberia.feature.booking.data.repository

import com.barberia.core.common.AppResult
import com.barberia.core.firebase.GatewayError
import com.barberia.feature.booking.data.gateway.BookingGateway
import com.barberia.feature.booking.data.gateway.SlotTakenException
import com.barberia.feature.booking.data.mapper.AppointmentMapper
import com.barberia.feature.booking.data.mapper.ClientMapper
import com.barberia.feature.booking.data.mapper.SalesMapper
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.BookingException
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.BookingResult
import com.barberia.feature.booking.domain.model.ClientRecord
import com.barberia.feature.booking.domain.model.Inventory
import com.barberia.feature.booking.domain.model.MonthSales
import com.barberia.feature.booking.domain.model.ShopLocation
import com.barberia.feature.booking.domain.model.ShopRewards
import com.barberia.feature.booking.domain.model.ShopTheme
import com.barberia.feature.booking.domain.model.dayId
import com.barberia.feature.booking.domain.model.salesDelta
import com.barberia.feature.booking.domain.model.searchKey
import com.barberia.feature.booking.domain.repository.BookingRepository
import com.barberia.feature.license.domain.LicensePlan
import com.barberia.feature.license.domain.LicenseStatus
import com.barberia.feature.license.domain.ShopLicense
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.flow.update

private val DEFAULT_ZONE: ZoneId = ZoneId.of("America/Mexico_City")

/** ESC-2: cuánto se comparte la barbería entre pantallas sin releerla. */
private const val SHOP_TTL_MS = 120_000L
private const val INVENTORY_KEEP_ALIVE_MS = 5_000L

internal class FirestoreBookingRepository(
    private val gateway: BookingGateway,
    /** ESC-2: reloj de la caché de la barbería (los tests lo mueven). */
    private val now: () -> Long = System::currentTimeMillis,
    /** ESC-3: donde vive el listener compartido del inventario. */
    private val scope: kotlinx.coroutines.CoroutineScope =
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default)
) : BookingRepository {

    /** T1: tema por barbería ya leído (o recién cambiado) en esta sesión: cambiarlo se ve al momento y sin otra lectura. */
    private val themes = MutableStateFlow<Map<String, ShopTheme>>(emptyMap())

    override suspend fun dayBookings(tenantId: String, barberId: String, date: LocalDate) = attempt {
        AppointmentMapper.bookedMinutes(gateway.getDay(tenantId, dayId(barberId, date)))
    }

    override suspend fun countActive(tenantId: String, clientUid: String, from: LocalDate, now: java.time.Instant?) = attempt {
        gateway.activeAppointments(tenantId, clientUid)
            .mapNotNull { (id, m) -> AppointmentMapper.fromMap(id, tenantId, m) }
            .count { !it.date.isBefore(from) && (now == null || it.endsAt.isAfter(now)) } // B5-b
    }

    override suspend fun createdSince(tenantId: String, barberId: String?, since: java.time.Instant) = attempt {
        gateway.createdSince(tenantId, barberId, since).mapNotNull { (id, m) -> AppointmentMapper.fromMap(id, tenantId, m) }
    }

    override suspend fun appointment(tenantId: String, id: String) = attempt {
        gateway.getAppointment(tenantId, id)?.let { AppointmentMapper.fromMap(id, tenantId, it) }
    }

    override suspend fun activeAppointments(tenantId: String, clientUid: String) = attempt {
        gateway.activeAppointments(tenantId, clientUid).mapNotNull { (id, m) -> AppointmentMapper.fromMap(id, tenantId, m) }
    }

    override suspend fun book(appointment: Appointment): BookingResult<Unit> = attempt(onDenied = BookingFailure.SlotTaken) {
        gateway.book(
            appointment.tenantId,
            appointment.id,
            AppointmentMapper.toMap(appointment),
            dayId(appointment.barberId, appointment.date),
            appointment.slots.map { it.toString() }.toSet(),
            appointment.clientUid,
            // N1: sin cuenta no hay ficha
            appointment.clientUid?.let { uid ->
                ClientMapper.toMap(ClientRecord.new(uid, appointment.clientName), lastAppointmentId = appointment.id)
            }
        )
    }

    override suspend fun move(old: Appointment, moved: Appointment): BookingResult<Unit> = attempt(onDenied = BookingFailure.SlotTaken) {
        gateway.move(
            old.tenantId,
            com.barberia.feature.booking.data.gateway.MoveWrite(
                oldId = old.id,
                oldDayId = dayId(old.barberId, old.date),
                oldKeys = old.slots.map { it.toString() }.toSet(),
                newId = moved.id,
                newDayId = dayId(moved.barberId, moved.date),
                newKeys = moved.slots.map { it.toString() }.toSet(),
                newAppointment = AppointmentMapper.toMap(moved)
            )
        )
    }

    override suspend fun cancel(appointment: Appointment) = attempt(onDenied = BookingFailure.CancelTooLate) {
        gateway.cancel(
            appointment.tenantId,
            appointment.id,
            dayId(appointment.barberId, appointment.date),
            appointment.slots.map { it.toString() }.toSet()
        )
    }

    override suspend fun walkInVisits(tenantId: String, phones: Set<String>) = attempt {
        gateway.walkInVisits(tenantId, phones).mapNotNull { (id, m) -> AppointmentMapper.fromMap(id, tenantId, m) }
    }

    // N1-c: solo a un cliente con ficha (las reglas lo exigen); se revisa antes para dar un error claro.
    override suspend fun linkWalkIn(
        appointment: Appointment,
        uid: String,
        updateClient: (ClientRecord) -> ClientRecord
    ): BookingResult<Unit> {
        val current = when (val r = client(appointment.tenantId, uid)) {
            is AppResult.Success -> r.value ?: return AppResult.Failure(BookingFailure.NotYours)
            is AppResult.Failure -> return r
        }
        return attempt {
            gateway.linkWalkIn(appointment.tenantId, appointment.id, uid) { raw ->
                ClientMapper.toMap(updateClient(ClientMapper.fromMap(uid, raw) ?: current), lastAppointmentId = appointment.id)
            }
        }
    }

    override suspend fun cancelForPenalty(appointment: Appointment, noShowId: String) = attempt(onDenied = BookingFailure.CancelTooLate) {
        gateway.cancel(
            appointment.tenantId,
            appointment.id,
            dayId(appointment.barberId, appointment.date),
            appointment.slots.map { it.toString() }.toSet(),
            penaltyOf = noShowId
        )
    }

    override suspend fun penaltyCancelled(tenantId: String, noShowId: String) = attempt {
        gateway.penaltyCancelled(tenantId, noShowId).mapNotNull { (id, m) -> AppointmentMapper.fromMap(id, tenantId, m) }
    }

    // F7-2-b: se revisa el día antes (1 lectura) para no confundir "horario tomado" con otro rechazo.
    override suspend fun restore(appointment: Appointment) = attempt(onDenied = BookingFailure.SlotTaken) {
        val day = dayId(appointment.barberId, appointment.date)
        val keys = appointment.slots.map { it.toString() }.toSet()
        val booked = gateway.getDay(appointment.tenantId, day)?.get("booked") as? Map<*, *> ?: emptyMap<String, Any>()
        if (keys.any { it in booked.keys }) throw SlotTakenException()
        gateway.restore(appointment.tenantId, appointment.id, day, keys)
    }

    override suspend fun rateVisit(appointment: Appointment, stars: Int) = attempt {
        gateway.rateVisit(appointment.tenantId, appointment.id, stars)
    }

    override suspend fun barberRating(tenantId: String, barberId: String) = attempt {
        val (avg, n) = gateway.barberRating(tenantId, barberId)
        if (avg == null || n == 0L) {
            com.barberia.feature.booking.domain.model.BarberRating.NONE
        } else {
            com.barberia.feature.booking.domain.model.BarberRating(avg, n.toInt())
        }
    }

    override suspend fun announceLate(appointment: Appointment, minutes: Int) = attempt {
        gateway.announceLate(appointment.tenantId, appointment.id, minutes)
    }

    override suspend fun announceOnTheWay(appointment: Appointment, etaMinutes: Int, distanceKm: Double?) = attempt {
        gateway.announceOnTheWay(appointment.tenantId, appointment.id, etaMinutes, distanceKm)
    }

    override suspend fun approve(appointment: Appointment) = attempt {
        gateway.approve(appointment.tenantId, appointment.id)
    }

    override suspend fun confirmAttendance(appointment: Appointment) = attempt {
        gateway.confirmAttendance(appointment.tenantId, appointment.id)
    }

    override suspend fun removeExtra(
        appointment: Appointment,
        extras: List<com.barberia.feature.booking.domain.model.BookedExtra>,
        removed: com.barberia.feature.booking.domain.model.BookedExtra,
        price: com.barberia.feature.catalog.domain.model.Money
    ) = attempt {
        gateway.removeExtra(
            appointment.tenantId,
            appointment.id,
            extras.map { AppointmentMapper.extraToMap(it) },
            AppointmentMapper.extraToMap(removed),
            price.cents
        )
    }

    override suspend fun addTip(appointment: Appointment, tip: com.barberia.feature.catalog.domain.model.Money) = attempt {
        gateway.addTip(
            appointment.tenantId,
            appointment.id,
            tip.cents,
            SalesMapper.monthId(java.time.YearMonth.from(appointment.date)),
            SalesMapper.tipIncrements(appointment.barberId, tip.cents)
        )
    }

    override suspend fun addExtras(
        appointment: Appointment,
        extras: List<com.barberia.feature.booking.domain.model.BookedExtra>,
        price: com.barberia.feature.catalog.domain.model.Money
    ) = attempt {
        gateway.addExtras(
            appointment.tenantId,
            appointment.id,
            extras.map { AppointmentMapper.extraToMap(it) },
            price.cents
        )
    }

    override fun observeUpcoming(tenantId: String, clientUid: String, from: LocalDate): Flow<List<Appointment>> =
        gateway.observeUpcoming(tenantId, clientUid, from.toString()).map { docs ->
            docs.mapNotNull { (id, data) -> AppointmentMapper.fromMap(id, tenantId, data) }
                .filter { it.isActive } // U4 (la consulta ya filtra; doble seguro). NS-3: con las pedidas
                .sortedWith(compareBy({ it.date }, { it.startMinute }))
        }.asBookingFlow()

    override fun observeDay(tenantId: String, date: LocalDate, barberId: String?): Flow<List<Appointment>> =
        gateway.observeDay(tenantId, date.toString(), barberId).map { docs ->
            docs.mapNotNull { (id, data) -> AppointmentMapper.fromMap(id, tenantId, data) }
        }.asBookingFlow()

    override fun observeUnmarked(tenantId: String, from: LocalDate, before: LocalDate): Flow<List<Appointment>> =
        gateway.observeUnmarked(tenantId, from.toString(), before.toString()).map { docs ->
            docs.mapNotNull { (id, data) -> AppointmentMapper.fromMap(id, tenantId, data) }
        }.asBookingFlow()

    override suspend fun setStatus(
        appointment: Appointment,
        status: AppointmentStatus,
        updateClient: ((ClientRecord?) -> ClientRecord)?,
        stock: Map<String, Int>
    ) = attempt(onDenied = BookingFailure.TooEarly) {
        val uid = appointment.clientUid
        val change: ((Map<String, Any?>?) -> Map<String, Any?>)? = if (uid == null || updateClient == null) {
            null
        } else {
            { raw -> ClientMapper.toMap(updateClient(ClientMapper.fromMap(uid, raw)), lastAppointmentId = appointment.id) }
        }
        val sales = salesDelta(appointment, status)?.let { SalesMapper.monthId(it.month) to SalesMapper.increments(it) }
        gateway.setStatus(appointment.tenantId, appointment.id, status.name, uid, change, sales, stock.mapValues { it.value.toLong() })
    }

    override suspend fun sellAtCounter(sale: com.barberia.feature.booking.domain.model.CounterSale) = attempt {
        gateway.sellAtCounter(
            sale.tenantId,
            SalesMapper.counterSale(sale),
            SalesMapper.monthId(java.time.YearMonth.from(sale.date)),
            SalesMapper.counterIncrements(sale),
            mapOf(sale.productId to -sale.quantity.toLong()) // INV-1
        )
    }

    override suspend fun undoCounterSale(sale: com.barberia.feature.booking.domain.model.CounterSale) = attempt {
        gateway.undoCounterSale(
            sale.tenantId,
            sale.id,
            SalesMapper.monthId(java.time.YearMonth.from(sale.date)),
            SalesMapper.counterDecrements(sale),
            mapOf(sale.productId to sale.quantity.toLong()) // INV-1
        )
    }

    /**
     * ESC-3: un solo listener del inventario por barbería para todas las pantallas (agenda, mostrador, Hoy,
     * inventario). Sigue en tiempo real: cada cambio en el servidor llega a todas al momento; solo se deja de abrir
     * uno por pantalla. Vive 5 s después de la última (girar o volver no lo reabre). El error viaja como valor
     * para no tumbar el scope.
     */
    private val inventories =
        java.util.concurrent.ConcurrentHashMap<String, kotlinx.coroutines.flow.SharedFlow<Result<Inventory>>>()

    override fun observeInventory(tenantId: String): Flow<Inventory> = inventories.getOrPut(tenantId) {
        gateway.observeInventory(tenantId).map { doc ->
            Result.success(
                Inventory(
                    stock = (doc?.get("stock") as? Map<*, *>).orEmpty()
                        .mapNotNull { (k, v) -> (k as? String)?.let { id -> (v as? Number)?.let { id to it.toInt() } } }.toMap(),
                    tracked = (doc?.get("tracked") as? Map<*, *>).orEmpty().filterValues { it == true }.keys
                        .filterIsInstance<String>().toSet()
                )
            )
        }
            .catch { emit(Result.failure(it)) }
            .shareIn(scope, SharingStarted.WhileSubscribed(INVENTORY_KEEP_ALIVE_MS, replayExpirationMillis = 0), replay = 1)
    }.map { it.getOrThrow() }.asBookingFlow()

    override suspend fun setStock(tenantId: String, productId: String, count: Int?) = attempt {
        gateway.setStock(tenantId, productId, count?.toLong())
    }

    override suspend fun addStock(tenantId: String, productId: String, delta: Int) = attempt {
        gateway.addStock(tenantId, productId, delta.toLong())
    }

    override fun observeDayCounterSales(tenantId: String, date: java.time.LocalDate) = gateway.observeDaySales(tenantId, date.toString())
        .map { docs -> docs.map { (id, m) -> SalesMapper.counterSaleFrom(tenantId, id, m) } }
        .asBookingFlow()

    override fun observeMonthSales(tenantId: String, month: java.time.YearMonth): Flow<MonthSales> =
        gateway.observeSales(tenantId, SalesMapper.monthId(month)).map(SalesMapper::fromMap).asBookingFlow()

    override suspend fun client(tenantId: String, uid: String) = attempt {
        ClientMapper.fromMap(uid, gateway.getClient(tenantId, uid))
    }

    override fun observeClient(tenantId: String, uid: String): Flow<ClientRecord?> =
        gateway.observeClient(tenantId, uid).map { ClientMapper.fromMap(uid, it) }.asBookingFlow()

    /** F7-5-c: barberías cuyas fichas viejas ya tienen clave de búsqueda (se revisa una vez por sesión). */
    private val keyedTenants = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    override suspend fun searchClients(tenantId: String, prefix: String) = attempt {
        if (tenantId !in keyedTenants) fillSearchKeys(tenantId)
        gateway.searchClients(tenantId, prefix, SEARCH_LIMIT).mapNotNull { (uid, m) -> ClientMapper.fromMap(uid, m) }
    }

    /** F7-5-c: si falla, la búsqueda sigue (con lo que ya tenía clave) y se reintenta en la siguiente. */
    private suspend fun fillSearchKeys(tenantId: String) {
        runCatching {
            gateway.clientsMissingSearchKey(tenantId, BACKFILL_LIMIT).forEach { (uid, m) ->
                (m["name"] as? String)?.let { gateway.setClientSearchKey(tenantId, uid, it.searchKey()) }
            }
            keyedTenants += tenantId
        }.onFailure { if (it is kotlin.coroutines.cancellation.CancellationException) throw it }
    }

    override fun observeClients(tenantId: String, limit: Int): Flow<List<ClientRecord>> =
        gateway.observeClients(tenantId, limit.toLong()).map { docs ->
            docs.mapNotNull { (uid, m) -> ClientMapper.fromMap(uid, m) }
        }.asBookingFlow()

    override suspend fun updateClient(
        tenantId: String,
        uid: String,
        change: (ClientRecord) -> BookingResult<ClientRecord>
    ): BookingResult<ClientRecord> {
        var outcome: BookingResult<ClientRecord> = AppResult.Failure(BookingFailure.NotYours)
        val written = attempt {
            gateway.updateClient(tenantId, uid) { raw ->
                val current = ClientMapper.fromMap(uid, raw) ?: return@updateClient null
                outcome = change(current)
                (outcome as? AppResult.Success)?.let {
                    // Se conserva lastAppointmentId: las reglas lo exigen como texto.
                    ClientMapper.toMap(it.value, lastAppointmentId = raw["lastAppointmentId"] as? String ?: "")
                }
            }
        }
        return if (written is AppResult.Failure) written else outcome
    }

    override suspend fun resolveShareCode(code: String) = attempt { gateway.shareCode(code) }

    /**
     * ESC-2: la barbería se comparte entre pantallas 2 min (antes cada pantalla la releía: 5–8 lecturas por visita).
     * Lo que la app cambia la invalida al momento; la licencia (`license`) siempre va al servidor.
     */
    private val shops = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, Barbershop?>>()

    override suspend fun barbershop(tenantId: String): BookingResult<Barbershop?> {
        shops[tenantId]?.takeIf { now() - it.first < SHOP_TTL_MS }?.let { return AppResult.Success(it.second) }
        val r = readBarbershop(tenantId)
        if (r is AppResult.Success) shops[tenantId] = now() to r.value
        return r
    }

    private fun forget(tenantId: String) {
        shops.remove(tenantId)
    }

    /** LOC-2: cuántas veces la app cambió cada barbería; quien la mira la relee (de la caché ya fresca). */
    private val edits = MutableStateFlow<Map<String, Int>>(emptyMap())

    /** Ya escrito: se olvida la copia vieja y se avisa (después de escribir, para no guardar en caché lo de antes). */
    private fun edited(tenantId: String) {
        forget(tenantId)
        edits.update { it + (tenantId to (it[tenantId] ?: 0) + 1) }
    }

    override fun observeBarbershop(tenantId: String): Flow<Barbershop?> = edits
        .map { it[tenantId] ?: 0 }
        .distinctUntilChanged()
        .transform { (barbershop(tenantId) as? AppResult.Success)?.let { emit(it.value) } }

    private suspend fun readBarbershop(tenantId: String) = attempt {
        gateway.tenant(tenantId)?.let { t ->
            Barbershop(
                id = tenantId,
                name = t["name"] as? String ?: "",
                zone = (t["timezone"] as? String)?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: DEFAULT_ZONE,
                shareCode = t["shareCode"] as? String,
                theme = ShopTheme.fromKey(t["theme"] as? String),
                license = licenseOf(t["license"]),
                rewards = rewardsOf(t["rewards"]),
                location = locationOf(t["location"]),
                popular = (t["popular"] as? Map<*, *>)?.let { p ->
                    val service = p["serviceId"] as? String
                    val style = p["style"] as? String
                    if (service != null && style != null) com.barberia.feature.booking.domain.model.PopularStyle(service, style) else null
                },
                maxActive = (t["maxActive"] as? Number)?.toInt() // MAX-1
            ).also { shop -> themes.update { it + (tenantId to shop.theme) } }
        }
    }

    // Bloque 10: siempre del servidor (no de la caché de temas): decide si se puede reservar.
    override suspend fun vendorContact() = attempt {
        gateway.vendorConfig()?.let { m ->
            com.barberia.feature.license.domain.VendorContact.fromMap(m)
                .takeIf { it.isValid }
        }
    }

    override suspend fun license(tenantId: String) = attempt { gateway.tenant(tenantId)?.let { licenseOf(it["license"]) } }

    /** Bloque 10: lo que la app no entiende (plan o estado desconocidos) cuenta como sin licencia. */
    private fun licenseOf(raw: Any?): ShopLicense? {
        val m = raw as? Map<*, *> ?: return null
        val status = (m["status"] as? String)?.let { s -> LicenseStatus.entries.find { it.name == s } } ?: return null
        val plan = (m["plan"] as? String)?.let { p -> LicensePlan.entries.find { it.name == p } } ?: return null
        return ShopLicense(status, plan, m["expiresAt"] as? java.time.Instant)
    }

    /** RW-1: sin campo o con datos fuera de rango, el programa de siempre (10 visitas, corte gratis). */
    private fun rewardsOf(raw: Any?): ShopRewards {
        val m = raw as? Map<*, *> ?: return ShopRewards.DEFAULT
        val r = ShopRewards(
            enabled = m["enabled"] as? Boolean ?: true,
            visits = (m["visits"] as? Number)?.toInt() ?: ShopRewards.DEFAULT.visits,
            reward = m["reward"] as? String ?: "",
            revisitDays = (m["revisitDays"] as? Number)?.toInt() ?: ShopRewards.DEFAULT.revisitDays,
            referrals = m["referrals"] as? Boolean ?: ShopRewards.DEFAULT.referrals
        )
        return if (r.isValid) r else ShopRewards.DEFAULT
    }

    /** LOC-1: sin campo o con datos rotos, no se muestra (mejor nada que un mapa equivocado). */
    private fun locationOf(raw: Any?): ShopLocation? {
        val m = raw as? Map<*, *> ?: return null
        val l = ShopLocation(
            address = m["address"] as? String ?: return null,
            lat = (m["lat"] as? Number)?.toDouble(),
            lng = (m["lng"] as? Number)?.toDouble()
        )
        return l.takeIf { it.isValid }
    }

    override suspend fun updateLocation(tenantId: String, location: ShopLocation) = attempt {
        gateway.updateLocation(
            tenantId,
            buildMap {
                put("address", location.address)
                if (location.lat != null && location.lng != null) {
                    put("lat", location.lat)
                    put("lng", location.lng)
                }
            }
        )
        edited(tenantId)
    }

    override suspend fun updateRewards(tenantId: String, rewards: ShopRewards) = attempt {
        gateway.updateRewards(
            tenantId,
            mapOf(
                "enabled" to rewards.enabled,
                "visits" to rewards.visits.toLong(),
                "reward" to rewards.reward,
                "revisitDays" to rewards.revisitDays.toLong(),
                "referrals" to rewards.referrals
            )
        )
        edited(tenantId)
    }

    override suspend fun updateMaxActive(tenantId: String, n: Int) = attempt {
        gateway.updateMaxActive(tenantId, n)
        edited(tenantId)
    }

    override suspend fun recordReferral(tenantId: String, friendUid: String, by: String) = attempt {
        gateway.recordReferral(tenantId, friendUid, by)
    }

    override fun observeReferrals(tenantId: String): Flow<List<com.barberia.feature.booking.domain.model.ClientReferral>> =
        gateway.observeReferrals(tenantId).map { docs ->
            docs.mapNotNull { (id, m) ->
                referralOf(id, m)
            }
        }.asBookingFlow()

    private fun referralOf(id: String, m: Map<String, Any?>) = (m["by"] as? String)?.let {
        val at = m["rewardedAt"] as? java.time.Instant
        com.barberia.feature.booking.domain.model.ClientReferral(id, it, rewarded = m["rewardedAt"] != null, rewardedAt = at)
    }

    override suspend fun pastVisits(tenantId: String, clientUid: String, limit: Int) = attempt {
        gateway.completedAppointments(tenantId, clientUid, limit)
            .mapNotNull { (id, m) -> AppointmentMapper.fromMap(id, tenantId, m) }
            .sortedByDescending { it.date }
    }

    override suspend fun myReferrals(tenantId: String, by: String) = attempt {
        gateway.referralsBy(tenantId, by, MAX_MY_REFERRALS).mapNotNull { (id, m) -> referralOf(id, m) }
    }

    override suspend fun giveReferralStamp(tenantId: String, referral: com.barberia.feature.booking.domain.model.ClientReferral) = attempt {
        gateway.giveReferralStamp(tenantId, referral.friendUid, referral.by)
    }

    override suspend fun updatePopular(tenantId: String, popular: com.barberia.feature.booking.domain.model.PopularStyle) = attempt {
        forget(tenantId)
        gateway.updatePopular(tenantId, mapOf("serviceId" to popular.serviceId, "style" to popular.style))
    }

    override suspend fun updateTheme(tenantId: String, theme: ShopTheme) = attempt {
        forget(tenantId)
        gateway.updateTheme(tenantId, theme.name)
        themes.update { it + (tenantId to theme) }
    }

    override fun observeTheme(tenantId: String): Flow<ShopTheme> = flow {
        // Sin conexión o sin documento: el tema por defecto (no se guarda, se reintenta la próxima vez).
        if (tenantId !in themes.value) barbershop(tenantId)
        emitAll(themes.map { it[tenantId] ?: ShopTheme.DEFAULT })
    }.distinctUntilChanged()

    override suspend fun hasUpcoming(tenantId: String, from: java.time.LocalDate) = attempt {
        gateway.hasBookedFrom(tenantId, from.toString())
    }

    override suspend fun claimShareCode(tenantId: String, code: String) = attempt {
        forget(tenantId)
        gateway.claimShareCode(tenantId, code)
    }

    /**
     * Si las reglas rechazan una reserva, en la práctica es porque otro cliente ganó el horario (B3);
     * si rechazan una cancelación, es porque ya pasó el límite de 2 h (B7).
     */
    private suspend fun <T> attempt(onDenied: BookingFailure? = null, block: suspend () -> T): BookingResult<T> = try {
        AppResult.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: SlotTakenException) {
        AppResult.Failure(BookingFailure.SlotTaken)
    } catch (e: GatewayError) {
        AppResult.Failure(
            when (e) {
                is GatewayError.Network -> BookingFailure.NoConnection
                is GatewayError.PermissionDenied -> onDenied ?: BookingFailure.Unknown(e.cause?.message)
                else -> BookingFailure.Unknown(e.cause?.message)
            }
        )
    }
}

/** A16: errores de los Flow traducidos a fallas del dominio. */
internal fun Throwable.toBookingFailure(): BookingFailure = when (this) {
    is GatewayError.PermissionDenied -> BookingFailure.NoAccess
    is GatewayError.Network -> BookingFailure.NoConnection
    is GatewayError.TooManyRequests -> BookingFailure.DailyLimit()
    is GatewayError -> BookingFailure.Unknown(cause?.message)
    else -> BookingFailure.Unknown(message)
}

/** A16-e: los Flow del repositorio fallan con la falla del dominio, no con errores de Firebase. */
private fun <T> Flow<T>.asBookingFlow(): Flow<T> = catch { e ->
    throw if (e is BookingException) e else BookingException(e.toBookingFailure())
}

private const val SEARCH_LIMIT = 20L // F7-5
private const val BACKFILL_LIMIT = 500L // F7-5-c: el máximo de fichas que la lista deja ver
private const val MAX_MY_REFERRALS = 20 // NAV-5-b
