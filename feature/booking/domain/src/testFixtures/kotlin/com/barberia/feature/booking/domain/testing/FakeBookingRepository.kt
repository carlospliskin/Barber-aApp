package com.barberia.feature.booking.domain.testing

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.BookingResult
import com.barberia.feature.booking.domain.model.ClientRecord
import com.barberia.feature.booking.domain.model.dayId
import com.barberia.feature.booking.domain.model.searchKey
import com.barberia.feature.booking.domain.repository.BookingRepository
import com.barberia.feature.license.domain.LicensePlan
import com.barberia.feature.license.domain.LicenseStatus
import com.barberia.feature.license.domain.ShopLicense
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Agenda en memoria con la misma garantía que Firestore: un bloque ocupado no se sobrescribe. */
class FakeBookingRepository : BookingRepository {
    private val days = mutableMapOf<String, MutableMap<Int, String>>()
    val all = MutableStateFlow<List<Appointment>>(emptyList())
    val created: List<Appointment> get() = all.value
    val shareCodes = mutableMapOf<String, String>()
    var failure: BookingFailure? = null

    fun day(barberId: String, date: LocalDate): Map<Int, String> = days[dayId(barberId, date)].orEmpty()

    override suspend fun dayBookings(tenantId: String, barberId: String, date: LocalDate): BookingResult<Set<Int>> =
        failure?.let { AppResult.Failure(it) } ?: AppResult.Success(day(barberId, date).keys)

    var activeOverride: Int? = null

    override suspend fun appointment(tenantId: String, id: String): BookingResult<Appointment?> =
        AppResult.Success(all.value.find { it.id == id })

    override suspend fun activeAppointments(tenantId: String, clientUid: String): BookingResult<List<Appointment>> =
        AppResult.Success(all.value.filter { it.clientUid == clientUid && it.isActive })

    override suspend fun countActive(tenantId: String, clientUid: String, from: LocalDate, now: java.time.Instant?): BookingResult<Int> =
        activeOverride?.let { AppResult.Success(it) }
            ?: AppResult.Success(
                all.value.count {
                    it.clientUid == clientUid && it.isActive &&
                        !it.date.isBefore(from) && (now == null || it.endsAt.isAfter(now))
                }
            )

    override suspend fun book(appointment: Appointment): BookingResult<Unit> {
        failure?.let { return AppResult.Failure(it) }
        val day = days.getOrPut(dayId(appointment.barberId, appointment.date)) { mutableMapOf() }
        if (appointment.slots.any { it in day }) return AppResult.Failure(BookingFailure.SlotTaken)
        appointment.slots.forEach { day[it] = appointment.id }
        all.value = all.value + appointment
        // F7-6: primera reserva crea la ficha en ceros
        // N1: sin cuenta no hay ficha
        appointment.clientUid?.let { uid -> clients.getOrPut(uid) { ClientRecord.new(uid, appointment.clientName) } }
        publishClients()
        return AppResult.Success(Unit)
    }

    override suspend fun announceOnTheWay(appointment: Appointment, etaMinutes: Int, distanceKm: Double?): BookingResult<Unit> {
        failure?.let { return AppResult.Failure(it) }
        val ot = com.barberia.feature.booking.domain.model.OnTheWay(java.time.Instant.now(), etaMinutes, distanceKm)
        all.value = all.value.map { if (it.id == appointment.id) it.copy(onTheWay = ot) else it }
        return AppResult.Success(Unit)
    }

    override suspend fun announceLate(appointment: Appointment, minutes: Int): BookingResult<Unit> {
        failure?.let { return AppResult.Failure(it) }
        val late = com.barberia.feature.booking.domain.model.LateNotice(java.time.Instant.now(), minutes)
        all.value = all.value.map { if (it.id == appointment.id) it.copy(late = late) else it }
        return AppResult.Success(Unit)
    }

    override suspend fun rateVisit(appointment: Appointment, stars: Int): BookingResult<Unit> {
        failure?.let { return AppResult.Failure(it) }
        all.value = all.value.map { if (it.id == appointment.id) it.copy(rating = stars) else it }
        return AppResult.Success(Unit)
    }

    override suspend fun barberRating(
        tenantId: String,
        barberId: String
    ): BookingResult<com.barberia.feature.booking.domain.model.BarberRating> {
        failure?.let { return AppResult.Failure(it) }
        val stars = all.value.filter { it.barberId == barberId }.mapNotNull { it.rating }
        return AppResult.Success(
            com.barberia.feature.booking.domain.model.BarberRating(
                stars.average().takeIf {
                    stars.isNotEmpty()
                } ?: 0.0,
                stars.size
            )
        )
    }

    override suspend fun approve(appointment: Appointment): BookingResult<Unit> {
        failure?.let { return AppResult.Failure(it) }
        all.value = all.value.map { if (it.id == appointment.id) it.copy(status = AppointmentStatus.BOOKED) else it }
        return AppResult.Success(Unit)
    }

    override suspend fun confirmAttendance(appointment: Appointment): BookingResult<Unit> {
        failure?.let { return AppResult.Failure(it) }
        all.value = all.value.map { if (it.id == appointment.id) it.copy(confirmedAt = java.time.Instant.now()) else it }
        return AppResult.Success(Unit)
    }

    override suspend fun addExtras(
        appointment: Appointment,
        extras: List<com.barberia.feature.booking.domain.model.BookedExtra>,
        price: com.barberia.feature.catalog.domain.model.Money
    ): BookingResult<Unit> {
        failure?.let { return AppResult.Failure(it) }
        all.value = all.value.map { if (it.id == appointment.id) it.copy(extras = extras, price = price) else it }
        return AppResult.Success(Unit)
    }

    override suspend fun addTip(appointment: Appointment, tip: com.barberia.feature.catalog.domain.model.Money): BookingResult<Unit> {
        failure?.let { return AppResult.Failure(it) }
        all.value = all.value.map { if (it.id == appointment.id) it.copy(tip = tip) else it }
        val key = appointment.tenantId to java.time.YearMonth.from(appointment.date)
        val m = sales.value[key] ?: com.barberia.feature.booking.domain.model.MonthSales.EMPTY
        val before = m.tipsByBarber[appointment.barberId]?.cents ?: 0
        val updated = m.copy(
            tips = com.barberia.feature.catalog.domain.model.Money(m.tips.cents + tip.cents),
            tipsByBarber = m.tipsByBarber + (appointment.barberId to com.barberia.feature.catalog.domain.model.Money(before + tip.cents))
        )
        sales.value = sales.value + (key to updated)
        return AppResult.Success(Unit)
    }

    /** PROD-2-b: extras quitados, en orden. */
    val removedExtras = mutableListOf<com.barberia.feature.booking.domain.model.BookedExtra>()

    override suspend fun removeExtra(
        appointment: Appointment,
        extras: List<com.barberia.feature.booking.domain.model.BookedExtra>,
        removed: com.barberia.feature.booking.domain.model.BookedExtra,
        price: com.barberia.feature.catalog.domain.model.Money
    ): BookingResult<Unit> {
        failure?.let { return AppResult.Failure(it) }
        removedExtras += removed
        all.value = all.value.map { if (it.id == appointment.id) it.copy(extras = extras, price = price) else it }
        return AppResult.Success(Unit)
    }

    override suspend fun move(old: Appointment, moved: Appointment): BookingResult<Unit> {
        failure?.let { return AppResult.Failure(it) }
        val oldDay = days[dayId(old.barberId, old.date)]
        val newDay = days.getOrPut(dayId(moved.barberId, moved.date)) { mutableMapOf() }
        if (moved.slots.any { newDay[it] != null && newDay[it] != old.id }) return AppResult.Failure(BookingFailure.SlotTaken)
        oldDay?.keys?.removeAll(old.slots)
        moved.slots.forEach { newDay[it] = moved.id }
        all.value = all.value.map { if (it.id == old.id) it.copy(status = AppointmentStatus.CANCELLED) else it } + moved
        return AppResult.Success(Unit)
    }

    override suspend fun cancel(appointment: Appointment): BookingResult<Unit> {
        failure?.let { return AppResult.Failure(it) }
        days[dayId(appointment.barberId, appointment.date)]?.keys?.removeAll(appointment.slots)
        all.value = all.value.map { if (it.id == appointment.id) it.copy(status = AppointmentStatus.CANCELLED) else it }
        return AppResult.Success(Unit)
    }

    override suspend fun walkInVisits(tenantId: String, phones: Set<String>): BookingResult<List<Appointment>> =
        failure?.let { AppResult.Failure(it) } ?: AppResult.Success(
            all.value.filter {
                it.tenantId == tenantId && it.clientUid == null && it.status == AppointmentStatus.COMPLETED && it.clientPhone in phones
            }
        )

    override suspend fun linkWalkIn(
        appointment: Appointment,
        uid: String,
        updateClient: (ClientRecord) -> ClientRecord
    ): BookingResult<Unit> {
        failure?.let { return AppResult.Failure(it) }
        val c = clients[uid] ?: return AppResult.Failure(BookingFailure.NotYours)
        clients[uid] = updateClient(c)
        all.value = all.value.map { if (it.id == appointment.id) it.copy(clientUid = uid) else it }
        publishClients()
        return AppResult.Success(Unit)
    }

    override suspend fun cancelForPenalty(appointment: Appointment, noShowId: String): BookingResult<Unit> {
        val r = cancel(appointment)
        if (r is AppResult.Success) all.value = all.value.map { if (it.id == appointment.id) it.copy(penaltyOf = noShowId) else it }
        return r
    }

    override suspend fun penaltyCancelled(tenantId: String, noShowId: String): BookingResult<List<Appointment>> =
        failure?.let { AppResult.Failure(it) } ?: AppResult.Success(all.value.filter { it.penaltyOf == noShowId })

    override suspend fun restore(appointment: Appointment): BookingResult<Unit> {
        failure?.let { return AppResult.Failure(it) }
        val day = days.getOrPut(dayId(appointment.barberId, appointment.date)) { mutableMapOf() }
        if (appointment.slots.any { it in day }) return AppResult.Failure(BookingFailure.SlotTaken)
        appointment.slots.forEach { day[it] = appointment.id }
        all.value = all.value.map { if (it.id == appointment.id) it.copy(status = AppointmentStatus.BOOKED, penaltyOf = null) else it }
        return AppResult.Success(Unit)
    }

    val barbershops = mutableMapOf<String, Barbershop>()

    /** Bloque 10: sin entrada, una licencia de por vida (los tests de antes no hablan de licencias). */
    val licenses = mutableMapOf<String, ShopLicense?>()

    var vendorContact: com.barberia.feature.license.domain.VendorContact? = null
    var vendorContactReads = 0
    override suspend fun vendorContact(): BookingResult<com.barberia.feature.license.domain.VendorContact?> {
        vendorContactReads++
        return AppResult.Success(vendorContact)
    }

    override suspend fun license(tenantId: String): BookingResult<ShopLicense?> = barbershopFailure?.let { AppResult.Failure(it) }
        ?: AppResult.Success(if (tenantId in licenses) licenses[tenantId] else ShopLicense(LicenseStatus.ACTIVE, LicensePlan.PRO, null))
    var claims = 0
    var lastUpcomingFrom: LocalDate? = null

    override fun observeUpcoming(tenantId: String, clientUid: String, from: LocalDate): Flow<List<Appointment>> {
        lastUpcomingFrom = from
        agendaError?.let { f ->
            return kotlinx.coroutines.flow.flow { throw com.barberia.feature.booking.domain.model.BookingException(f) }
        }
        return all.map { list ->
            list.filter { it.clientUid == clientUid && it.isActive && !it.date.isBefore(from) }
        }
    }

    var lastAgendaDate: LocalDate? = null
    var lastStatus: AppointmentStatus? = null

    /** Simula un error inesperado (bug) al cambiar el estado. */
    var statusCrash: RuntimeException? = null

    /** F7-9: marcar falla (p. ej. sin red). */
    var statusFailure: BookingFailure? = null

    /** Hora que el "servidor" pone al marcar (F7-2). */
    var serverNow: java.time.Instant? = null

    var agendaError: BookingFailure? = null

    override fun observeDay(tenantId: String, date: LocalDate, barberId: String?): Flow<List<Appointment>> {
        lastAgendaDate = date
        agendaError?.let { f ->
            return kotlinx.coroutines.flow.flow { throw com.barberia.feature.booking.domain.model.BookingException(f) }
        }
        return all.map { list -> list.filter { it.date == date && (barberId == null || it.barberId == barberId) } }
    }

    override fun observeUnmarked(tenantId: String, from: LocalDate, before: LocalDate): Flow<List<Appointment>> = all.map { list ->
        list.filter {
            it.tenantId == tenantId && it.date >= from && it.date < before &&
                it.status in
                setOf(
                    com.barberia.feature.booking.domain.model.AppointmentStatus.BOOKED,
                    com.barberia.feature.booking.domain.model.AppointmentStatus.PENDING
                )
        }
    }

    val clients = mutableMapOf<String, ClientRecord>()
    private val clientsFlow = MutableStateFlow<Map<String, ClientRecord>>(emptyMap())
    private fun publishClients() {
        clientsFlow.value = clients.toMap()
    }

    /** INV-1: piezas por barbería. */
    val inventories = MutableStateFlow<Map<String, com.barberia.feature.booking.domain.model.Inventory>>(emptyMap())

    private fun changeStock(tenantId: String, delta: Map<String, Int>) {
        if (delta.isEmpty()) return
        val inv = inventories.value[tenantId] ?: com.barberia.feature.booking.domain.model.Inventory.EMPTY
        val stock = inv.stock.toMutableMap()
        delta.forEach { (id, d) -> stock[id] = (stock[id] ?: 0) + d }
        inventories.value = inventories.value + (tenantId to inv.copy(stock = stock))
    }

    override fun observeInventory(tenantId: String) =
        inventories.map { it[tenantId] ?: com.barberia.feature.booking.domain.model.Inventory.EMPTY }

    override suspend fun setStock(tenantId: String, productId: String, count: Int?): BookingResult<Unit> {
        val inv = inventories.value[tenantId] ?: com.barberia.feature.booking.domain.model.Inventory.EMPTY
        val next = if (count == null) {
            inv.copy(tracked = inv.tracked - productId)
        } else {
            inv.copy(stock = inv.stock + (productId to count), tracked = inv.tracked + productId)
        }
        inventories.value = inventories.value + (tenantId to next)
        return AppResult.Success(Unit)
    }

    override suspend fun addStock(tenantId: String, productId: String, delta: Int): BookingResult<Unit> {
        changeStock(tenantId, mapOf(productId to delta))
        return AppResult.Success(Unit)
    }

    override suspend fun setStatus(
        appointment: Appointment,
        status: AppointmentStatus,
        updateClient: ((ClientRecord?) -> ClientRecord)?,
        stock: Map<String, Int>
    ): BookingResult<Unit> {
        statusCrash?.let { throw it }
        statusFailure?.let { return AppResult.Failure(it) }
        lastStatus = status
        changeStock(appointment.tenantId, stock)
        // VT-1: como el real, el resumen del mes se suma en el mismo cambio.
        com.barberia.feature.booking.domain.model.salesDelta(appointment, status)?.let { d ->
            val key = appointment.tenantId to d.month
            with(com.barberia.feature.booking.domain.model.MonthSales) {
                sales.value =
                    sales.value + (key to (sales.value[key] ?: com.barberia.feature.booking.domain.model.MonthSales.EMPTY).plus(d))
            }
        }
        all.value = all.value.map { if (it.id == appointment.id) it.copy(status = status, markedAt = serverNow ?: it.markedAt) else it }
        val uid = appointment.clientUid
        if (uid != null && updateClient != null) clients[uid] = updateClient(clients[uid])
        publishClients()
        return AppResult.Success(Unit)
    }

    val sales = kotlinx.coroutines.flow.MutableStateFlow(
        emptyMap<Pair<String, java.time.YearMonth>, com.barberia.feature.booking.domain.model.MonthSales>()
    )

    /** PRD-2: ventas de mostrador guardadas, en orden. */
    val counterSales = mutableListOf<com.barberia.feature.booking.domain.model.CounterSale>()
    var counterFailure: BookingFailure? = null

    /** PRD-2-c: ventas deshechas, en orden. */
    val undoneSales = mutableListOf<com.barberia.feature.booking.domain.model.CounterSale>()

    /** PRD-2-d: cambia con cada venta o deshacer, para que la lista del día se actualice. */
    private val counterTick = kotlinx.coroutines.flow.MutableStateFlow(0)

    override fun observeDayCounterSales(tenantId: String, date: java.time.LocalDate) = counterTick.map {
        counterSales.mapIndexed { i, s -> s.copy(id = "v${i + 1}") }
            .filter { it.tenantId == tenantId && it.date == date }
            .map { s -> if (undoneSales.any { it.id == s.id }) s.copy(undoneAt = s.soldAt ?: java.time.Instant.EPOCH) else s }
    }

    override suspend fun undoCounterSale(sale: com.barberia.feature.booking.domain.model.CounterSale): BookingResult<Unit> {
        counterFailure?.let { return AppResult.Failure(it) }
        undoneSales += sale
        changeStock(sale.tenantId, mapOf(sale.productId to sale.quantity))
        counterTick.value++
        val key = sale.tenantId to java.time.YearMonth.from(sale.date)
        with(com.barberia.feature.booking.domain.model.MonthSales) {
            sales.value =
                sales.value + (key to (sales.value[key] ?: com.barberia.feature.booking.domain.model.MonthSales.EMPTY).minus(sale))
        }
        return AppResult.Success(Unit)
    }

    override suspend fun sellAtCounter(sale: com.barberia.feature.booking.domain.model.CounterSale): BookingResult<String> {
        counterFailure?.let { return AppResult.Failure(it) }
        counterSales += sale
        changeStock(sale.tenantId, mapOf(sale.productId to -sale.quantity))
        counterTick.value++
        val key = sale.tenantId to java.time.YearMonth.from(sale.date)
        with(com.barberia.feature.booking.domain.model.MonthSales) {
            sales.value = sales.value + (key to (sales.value[key] ?: com.barberia.feature.booking.domain.model.MonthSales.EMPTY).plus(sale))
        }
        return AppResult.Success("v${counterSales.size}")
    }

    override fun observeMonthSales(tenantId: String, month: java.time.YearMonth) =
        sales.map { it[tenantId to month] ?: com.barberia.feature.booking.domain.model.MonthSales.EMPTY }

    override suspend fun client(tenantId: String, uid: String): BookingResult<ClientRecord?> = AppResult.Success(clients[uid])

    override fun observeClient(tenantId: String, uid: String): Flow<ClientRecord?> {
        publishClients()
        return clientsFlow.map { it[uid] }
    }

    override fun observeClients(tenantId: String, limit: Int): Flow<List<ClientRecord>> {
        publishClients()
        return clientsFlow.map { it.values.toList().take(limit) }
    }

    /** F7-5: prefijos buscados, en orden. */
    val clientSearches = mutableListOf<String>()

    override suspend fun searchClients(tenantId: String, prefix: String): BookingResult<List<ClientRecord>> {
        clientSearches += prefix
        return AppResult.Success(clients.values.filter { it.name.searchKey().startsWith(prefix) }.take(20))
    }

    override suspend fun updateClient(
        tenantId: String,
        uid: String,
        change: (ClientRecord) -> BookingResult<ClientRecord>
    ): BookingResult<ClientRecord> {
        val current = clients[uid] ?: return AppResult.Failure(BookingFailure.NotYours)
        val r = change(current)
        if (r is AppResult.Success) {
            clients[uid] = r.value
            publishClients()
        }
        return r
    }

    override suspend fun resolveShareCode(code: String): BookingResult<String?> = AppResult.Success(shareCodes[code])

    val referralsRecorded = mutableListOf<Triple<String, String, String>>()
    val referrals = MutableStateFlow<List<com.barberia.feature.booking.domain.model.ClientReferral>>(emptyList())

    override suspend fun recordReferral(tenantId: String, friendUid: String, by: String): BookingResult<Unit> {
        referralsRecorded += Triple(tenantId, friendUid, by)
        referrals.value = referrals.value + com.barberia.feature.booking.domain.model.ClientReferral(friendUid, by)
        return AppResult.Success(Unit)
    }

    override fun observeReferrals(tenantId: String) = referrals

    var referralsFailure: BookingFailure? = null

    fun seed(vararg appointments: Appointment) {
        all.value = all.value + appointments
    }

    var pastVisitsCalls = 0

    override suspend fun pastVisits(tenantId: String, clientUid: String, limit: Int): BookingResult<List<Appointment>> =
        also { pastVisitsCalls++ }.failure?.let { AppResult.Failure(it) } ?: AppResult.Success(
            all.value.filter { it.clientUid == clientUid && it.status == AppointmentStatus.COMPLETED }
                .sortedByDescending { it.date }.take(limit)
        )

    override suspend fun myReferrals(
        tenantId: String,
        by: String
    ): BookingResult<List<com.barberia.feature.booking.domain.model.ClientReferral>> =
        referralsFailure?.let { AppResult.Failure(it) } ?: AppResult.Success(referrals.value.filter { it.by == by })

    override suspend fun giveReferralStamp(
        tenantId: String,
        referral: com.barberia.feature.booking.domain.model.ClientReferral
    ): BookingResult<Unit> {
        listOf(referral.friendUid, referral.by).forEach { uid -> clients[uid]?.let { clients[uid] = it.copy(bonus = it.bonus + 1) } }
        publishClients()
        referrals.value = referrals.value.map { if (it.friendUid == referral.friendUid) it.copy(rewarded = true) else it }
        return AppResult.Success(Unit)
    }

    var barbershopFailure: BookingFailure? = null

    override suspend fun barbershop(tenantId: String): BookingResult<Barbershop?> =
        barbershopFailure?.let { AppResult.Failure(it) } ?: AppResult.Success(barbershops[tenantId])

    /** LOC-2: cambia cuando la app guarda algo de la barbería. */
    private val shopEdits = kotlinx.coroutines.flow.MutableStateFlow(0)

    override fun observeBarbershop(tenantId: String): kotlinx.coroutines.flow.Flow<Barbershop?> = shopEdits.map { barbershops[tenantId] }

    override suspend fun hasUpcoming(tenantId: String, from: LocalDate): BookingResult<Boolean> = AppResult.Success(
        all.value.any { it.tenantId == tenantId && it.status == AppointmentStatus.BOOKED && !it.date.isBefore(from) }
    )

    var locationWrites = 0

    override suspend fun updateLocation(
        tenantId: String,
        location: com.barberia.feature.booking.domain.model.ShopLocation
    ): BookingResult<Unit> {
        failure?.let { return AppResult.Failure(it) }
        locationWrites++
        barbershops[tenantId] = barbershops.getValue(tenantId).copy(location = location)
        shopEdits.value++
        return AppResult.Success(Unit)
    }

    var rewardsWrites = 0
    var maxActiveWrites = 0

    override suspend fun updateMaxActive(tenantId: String, n: Int): BookingResult<Unit> {
        failure?.let { return AppResult.Failure(it) }
        maxActiveWrites++
        barbershops[tenantId] = barbershops.getValue(tenantId).copy(maxActive = n)
        return AppResult.Success(Unit)
    }

    override suspend fun updateRewards(
        tenantId: String,
        rewards: com.barberia.feature.booking.domain.model.ShopRewards
    ): BookingResult<Unit> {
        failure?.let { return AppResult.Failure(it) }
        rewardsWrites++
        barbershops[tenantId] = barbershops.getValue(tenantId).copy(rewards = rewards)
        return AppResult.Success(Unit)
    }

    var themeWrites = 0
    private val themes = MutableStateFlow<Map<String, com.barberia.feature.booking.domain.model.ShopTheme>>(emptyMap())

    var popularWrites = 0

    override suspend fun updatePopular(
        tenantId: String,
        popular: com.barberia.feature.booking.domain.model.PopularStyle
    ): BookingResult<Unit> {
        failure?.let { return AppResult.Failure(it) }
        popularWrites++
        barbershops[tenantId] = barbershops.getValue(tenantId).copy(popular = popular)
        return AppResult.Success(Unit)
    }

    override suspend fun updateTheme(tenantId: String, theme: com.barberia.feature.booking.domain.model.ShopTheme): BookingResult<Unit> {
        failure?.let { return AppResult.Failure(it) }
        themeWrites++
        barbershops[tenantId] = barbershops.getValue(tenantId).copy(theme = theme)
        themes.value = themes.value + (tenantId to theme)
        return AppResult.Success(Unit)
    }

    override fun observeTheme(tenantId: String) = themes.map {
        it[tenantId] ?: barbershops[tenantId]?.theme ?: com.barberia.feature.booking.domain.model.ShopTheme.DEFAULT
    }

    override suspend fun claimShareCode(tenantId: String, code: String): BookingResult<Boolean> {
        claims++
        if (code in shareCodes) return AppResult.Success(false)
        shareCodes[code] = tenantId
        barbershops[tenantId]?.let { barbershops[tenantId] = it.copy(shareCode = code) }
        return AppResult.Success(true)
    }

    override suspend fun createdSince(tenantId: String, barberId: String?, since: Instant): BookingResult<List<Appointment>> =
        failure?.let { AppResult.Failure(it) } ?: AppResult.Success(all.value.filter { barberId == null || it.barberId == barberId })
}
