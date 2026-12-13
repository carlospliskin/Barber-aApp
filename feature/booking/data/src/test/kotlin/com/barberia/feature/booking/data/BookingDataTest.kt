package com.barberia.feature.booking.data

import com.barberia.core.common.AppResult
import com.barberia.core.firebase.GatewayError
import com.barberia.feature.booking.data.gateway.BookingGateway
import com.barberia.feature.booking.data.gateway.MoveWrite
import com.barberia.feature.booking.data.gateway.SlotTakenException
import com.barberia.feature.booking.data.mapper.AppointmentMapper
import com.barberia.feature.booking.data.mapper.Increment
import com.barberia.feature.booking.data.mapper.SalesMapper
import com.barberia.feature.booking.data.repository.FirestoreBookingRepository
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.ClientRecord
import com.barberia.feature.booking.domain.model.CounterSale
import com.barberia.feature.booking.domain.model.ShopLocation
import com.barberia.feature.booking.domain.model.ShopRewards
import com.barberia.feature.booking.domain.model.ShopTheme
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.license.domain.LicensePlan
import com.barberia.feature.license.domain.LicenseStatus
import com.barberia.feature.license.domain.ShopLicense
import com.barberia.feature.license.domain.VendorContact
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BookingDataTest {
    private val cita = Appointment(
        id = "a1", tenantId = "t", clientUid = "cli", clientName = "Ana", barberId = "b1", barberName = "Luis",
        serviceId = "s1", serviceName = "Corte", price = Money(15_000), date = LocalDate.of(2026, 11, 20),
        startMinute = 600, endMinute = 615, status = AppointmentStatus.BOOKED,
        startsAt = Instant.parse("2026-11-20T16:00:00Z")
    )

    // ── Mapper ────────────────────────────────────────────────────────────────
    @Test fun `R-14 el estilo va en la cita solo si se eligio`() {
        val conEstilo = cita.copy(style = "Mid fade")
        assertEquals("Mid fade", AppointmentMapper.toMap(conEstilo)["style"])
        assertEquals(conEstilo, AppointmentMapper.fromMap("a1", "t", AppointmentMapper.toMap(conEstilo)))
        assertEquals(false, AppointmentMapper.toMap(cita).containsKey("style"))
    }

    @Test fun `PROD-1 los extras van en la cita solo si hay`() {
        val conExtras = cita.copy(
            extras = listOf(
                com.barberia.feature.booking.domain.model.BookedExtra("Cera", com.barberia.feature.catalog.domain.model.Money(18_000))
            )
        )
        assertEquals(conExtras, AppointmentMapper.fromMap("a1", "t", AppointmentMapper.toMap(conExtras)))
        assertEquals(false, AppointmentMapper.toMap(cita).containsKey("extras"))
    }

    @Test fun `SRV-2 los dos servicios van en la cita solo si hay dos`() {
        val dos = cita.copy(serviceName = "Corte + Barba", serviceIds = listOf(cita.serviceId, "s2"))
        assertEquals(listOf(cita.serviceId, "s2"), AppointmentMapper.toMap(dos)["serviceIds"])
        assertEquals(dos, AppointmentMapper.fromMap("a1", "t", AppointmentMapper.toMap(dos)))
        assertEquals(false, AppointmentMapper.toMap(cita).containsKey("serviceIds"))
    }

    @Test fun `MOV-2 la cita vieja de una que se movio sabe a cual se movio`() {
        val m = AppointmentMapper.toMap(cita) + ("status" to "CANCELLED") + ("movedTo" to "a9")
        assertEquals("a9", AppointmentMapper.fromMap("a1", "t", m)?.movedTo)
        assertEquals(null, AppointmentMapper.fromMap("a1", "t", AppointmentMapper.toMap(cita))?.movedTo)
    }

    @Test fun `ida y vuelta`() = assertEquals(cita, AppointmentMapper.fromMap("a1", "t", AppointmentMapper.toMap(cita)))

    @Test fun `el documento lleva los bloques y el dia que exigen las reglas`() {
        val m = AppointmentMapper.toMap(cita)
        assertEquals(listOf("600", "605", "610"), m["slotKeys"])
        assertEquals("b1_2026-11-20", m["dayId"])
        assertEquals("2026-11-20", m["date"])
    }

    @Test fun `N1 cita sin cuenta ida y vuelta con telefono`() {
        val walkIn = cita.copy(clientUid = null, clientName = "Pedro", clientPhone = "5512345678")
        val m = AppointmentMapper.toMap(walkIn)
        assertEquals(null, m["clientUid"])
        assertEquals("5512345678", m["clientPhone"])
        assertEquals(walkIn, AppointmentMapper.fromMap("a1", "t", m))
    }

    @Test fun `N1 una cita de cliente no manda telefono (las reglas no lo esperan)`() =
        assertEquals(false, "clientPhone" in AppointmentMapper.toMap(cita))

    @Test fun `documento corrupto se descarta`() = assertEquals(null, AppointmentMapper.fromMap("x", "t", mapOf("status" to "BOOKED")))

    // ── Repositorio ───────────────────────────────────────────────────────────
    private class FakeGateway : BookingGateway {
        override suspend fun createdSince(tenantId: String, barberId: String?, since: java.time.Instant) =
            emptyList<Pair<String, Map<String, Any?>>>()

        var day: Map<String, Any?>? = null
        val active = mutableListOf<Pair<String, Map<String, Any?>>>()
        var bookError: Exception? = null
        val live = MutableStateFlow<List<Pair<String, Map<String, Any?>>>>(emptyList())
        var lastCancel: Set<String>? = null
        override suspend fun getDay(tenantId: String, dayId: String) = day
        override suspend fun activeAppointments(tenantId: String, clientUid: String) = active
        var newClient: Map<String, Any?>? = null
        override suspend fun book(
            tenantId: String,
            apptId: String,
            appointment: Map<String, Any?>,
            dayId: String,
            keys: Set<String>,
            clientUid: String?,
            newClient: Map<String, Any?>?
        ) {
            bookError?.let { throw it }
            this.newClient = newClient
        }
        val walkIns = mutableListOf<Pair<String, Map<String, Any?>>>()
        var walkInPhones: Set<String>? = null
        override suspend fun walkInVisits(tenantId: String, phones: Set<String>) = walkIns.also { walkInPhones = phones }
        var linked: Pair<String, String>? = null
        override suspend fun linkWalkIn(
            tenantId: String,
            apptId: String,
            clientUid: String,
            updateClient: (Map<String, Any?>?) -> Map<String, Any?>
        ) {
            linked = apptId to clientUid
            clientWritten = updateClient(client)
        }
        var lastPenaltyOf: String? = null
        var lastMove: MoveWrite? = null
        override suspend fun move(tenantId: String, write: MoveWrite) {
            lastMove = write
        }
        override suspend fun cancel(tenantId: String, apptId: String, dayId: String, keys: Set<String>, penaltyOf: String?) {
            lastCancel = keys
            lastPenaltyOf = penaltyOf
        }
        val penaltyDocs = mutableListOf<Pair<String, Map<String, Any?>>>()
        var penaltyQuery: String? = null
        override suspend fun penaltyCancelled(tenantId: String, noShowId: String) = penaltyDocs.also { penaltyQuery = noShowId }
        var restored: Pair<String, Set<String>>? = null
        override suspend fun restore(tenantId: String, apptId: String, dayId: String, keys: Set<String>) {
            restored = apptId to keys
        }
        var addedExtras: Triple<String, List<Map<String, Any>>, Long>? = null
        var confirmed: Pair<String, String>? = null
        var approved: String? = null
        var onTheWay: Triple<String, Int, Double?>? = null
        override suspend fun announceOnTheWay(tenantId: String, apptId: String, etaMinutes: Int, distanceKm: Double?) {
            onTheWay = Triple(apptId, etaMinutes, distanceKm)
        }
        var maxActive: Int? = null
        override suspend fun updateMaxActive(tenantId: String, n: Int) {
            maxActive = n
        }
        var rated: Pair<String, Int>? = null
        override suspend fun rateVisit(tenantId: String, apptId: String, stars: Int) {
            rated = apptId to stars
        }
        val ratings = mutableMapOf<String, Pair<Double?, Long>>()
        override suspend fun barberRating(tenantId: String, barberId: String): Pair<Double?, Long> = ratings[barberId] ?: (null to 0L)
        var late: Pair<String, Int>? = null
        override suspend fun announceLate(tenantId: String, apptId: String, minutes: Int) {
            late = apptId to minutes
        }
        override suspend fun approve(tenantId: String, apptId: String) {
            approved = apptId
        }
        override suspend fun confirmAttendance(tenantId: String, apptId: String) {
            confirmed = tenantId to apptId
        }
        override suspend fun addExtras(tenantId: String, apptId: String, extras: List<Map<String, Any>>, priceCents: Long) {
            addedExtras = Triple(apptId, extras, priceCents)
        }
        var removedExtra: List<Any>? = null
        override suspend fun removeExtra(
            tenantId: String,
            apptId: String,
            extras: List<Map<String, Any>>,
            removed: Map<String, Any>,
            priceCents: Long
        ) {
            removedExtra = listOf(apptId, extras, removed, priceCents)
        }
        var lastFrom: String? = null
        var tenant: Map<String, Any?>? = null
        val codes = mutableMapOf("ABC234" to "t")
        override fun observeUpcoming(
            tenantId: String,
            clientUid: String,
            fromDate: String
        ): kotlinx.coroutines.flow.Flow<List<Pair<String, Map<String, Any?>>>> {
            lastFrom = fromDate
            dayError?.let { e -> return kotlinx.coroutines.flow.flow { throw e } }
            return live
        }
        override suspend fun shareCode(code: String): String? = codes[code]
        var vendorConfig: Map<String, Any?>? = null
        override suspend fun vendorConfig(): Map<String, Any?>? = vendorConfig

        override suspend fun tenant(tenantId: String): Map<String, Any?>? {
            tenantReads++
            return tenant
        }
        var upcomingQuery: String? = null
        override suspend fun hasBookedFrom(tenantId: String, fromDate: String): Boolean {
            upcomingQuery = fromDate
            return active.any { (it.second["date"] as String) >= fromDate }
        }
        var themeWritten: String? = null
        var rewardsWritten: Map<String, Any?>? = null
        var referralWritten: Triple<String, String, String>? = null
        var stampGiven: Triple<String, String, String>? = null
        val referralDocs = kotlinx.coroutines.flow.MutableStateFlow<List<Pair<String, Map<String, Any?>>>>(emptyList())

        override suspend fun recordReferral(tenantId: String, friendUid: String, by: String) {
            referralWritten = Triple(tenantId, friendUid, by)
        }

        override fun observeReferrals(tenantId: String) = referralDocs

        var completedQuery: Triple<String, String, Int>? = null
        val completedDocs = mutableListOf<Pair<String, Map<String, Any?>>>()
        override suspend fun completedAppointments(tenantId: String, clientUid: String, limit: Int): List<Pair<String, Map<String, Any?>>> {
            completedQuery = Triple(tenantId, clientUid, limit)
            return completedDocs
        }

        var referralsByQuery: Triple<String, String, Int>? = null
        override suspend fun referralsBy(tenantId: String, by: String, limit: Int): List<Pair<String, Map<String, Any?>>> {
            referralsByQuery = Triple(tenantId, by, limit)
            return referralDocs.value
        }

        override suspend fun giveReferralStamp(tenantId: String, friendUid: String, by: String) {
            stampGiven = Triple(tenantId, friendUid, by)
        }
        var locationWritten: Map<String, Any?>? = null
        override suspend fun updateLocation(tenantId: String, location: Map<String, Any?>) {
            locationWritten = location
        }
        override suspend fun updateRewards(tenantId: String, rewards: Map<String, Any?>) {
            rewardsWritten = rewards
        }
        var tenantReads = 0
        override suspend fun updateTheme(tenantId: String, theme: String) {
            themeWritten = theme
        }
        var popularWritten: Map<String, Any?>? = null
        override suspend fun updatePopular(tenantId: String, popular: Map<String, Any?>) {
            popularWritten = popular
        }
        var dayQuery: Triple<String, String, String?>? = null
        var dayError: GatewayError? = null
        var status: Pair<String, String>? = null
        var unmarkedQuery: Triple<String, String, String>? = null
        override fun observeUnmarked(
            tenantId: String,
            from: String,
            before: String
        ): kotlinx.coroutines.flow.Flow<List<Pair<String, Map<String, Any?>>>> {
            unmarkedQuery = Triple(tenantId, from, before)
            return live
        }
        override fun observeDay(
            tenantId: String,
            date: String,
            barberId: String?
        ): kotlinx.coroutines.flow.Flow<List<Pair<String, Map<String, Any?>>>> {
            dayQuery = Triple(tenantId, date, barberId)
            dayError?.let { e -> return kotlinx.coroutines.flow.flow { throw e } }
            return live
        }
        var client: Map<String, Any?>? = null
        var clientWritten: Map<String, Any?>? = null
        override suspend fun setStatus(
            tenantId: String,
            apptId: String,
            status: String,
            clientUid: String?,
            updateClient: ((Map<String, Any?>?) -> Map<String, Any?>)?,
            sales: Pair<String, Map<String, Any?>>?,
            stock: Map<String, Long>
        ) {
            statusStock = stock
            this.status = apptId to status
            this.sales = sales
            clientWritten = updateClient?.invoke(client)
        }
        override suspend fun getClient(tenantId: String, uid: String) = client
        var sales: Pair<String, Map<String, Any?>>? = null
        var salesDoc: Map<String, Any?>? = null
        var counterSale: Triple<Map<String, Any?>, String, Map<String, Any?>>? = null
        var tip: List<Any>? = null

        override suspend fun addTip(tenantId: String, apptId: String, tipCents: Long, monthId: String, increments: Map<String, Any?>) {
            tip = listOf(tenantId, apptId, tipCents, monthId, increments)
        }
        var clientSearch: String? = null
        var found: List<Pair<String, Map<String, Any?>>> = emptyList()
        var missingKey: List<Pair<String, Map<String, Any?>>> = emptyList()
        var missingChecks = 0
        val keysSet = mutableListOf<Pair<String, String>>()
        override suspend fun clientsMissingSearchKey(tenantId: String, limit: Long): List<Pair<String, Map<String, Any?>>> {
            missingChecks++
            return missingKey
        }
        override suspend fun setClientSearchKey(tenantId: String, uid: String, key: String) {
            keysSet += uid to key
        }
        override suspend fun searchClients(tenantId: String, prefix: String, limit: Long): List<Pair<String, Map<String, Any?>>> {
            clientSearch = prefix
            return found
        }
        override suspend fun sellAtCounter(
            tenantId: String,
            sale: Map<String, Any?>,
            monthId: String,
            increments: Map<String, Any?>,
            stock: Map<String, Long>
        ): String {
            counterStock = stock
            counterSale = Triple(sale, monthId, increments)
            return "v9"
        }
        var undone: Triple<String, String, Map<String, Any?>>? = null
        override suspend fun undoCounterSale(
            tenantId: String,
            saleId: String,
            monthId: String,
            decrements: Map<String, Any?>,
            stock: Map<String, Long>
        ) {
            counterStock = stock
            undone = Triple(saleId, monthId, decrements)
        }
        var statusStock: Map<String, Long>? = null
        var counterStock: Map<String, Long>? = null
        val inventoryLive = MutableStateFlow<Map<String, Any?>?>(null)
        var inventoryDoc: Map<String, Any?>?
            get() = inventoryLive.value
            set(v) {
                inventoryLive.value = v
            }
        var inventoryListeners = 0
        var stockSet: Triple<String, String, Long?>? = null
        var stockAdded: Triple<String, String, Long>? = null
        override fun observeInventory(tenantId: String) = kotlinx.coroutines.flow.flow {
            inventoryListeners++
            emitAll(inventoryLive)
        }
        override suspend fun setStock(tenantId: String, productId: String, count: Long?) {
            stockSet = Triple(tenantId, productId, count)
        }
        override suspend fun addStock(tenantId: String, productId: String, delta: Long) {
            stockAdded = Triple(tenantId, productId, delta)
        }
        override fun observeSales(tenantId: String, monthId: String) = kotlinx.coroutines.flow.flowOf(salesDoc)

        var daySales: List<Pair<String, Map<String, Any?>>> = emptyList()
        var daySalesQuery: Pair<String, String>? = null
        override fun observeDaySales(tenantId: String, date: String): kotlinx.coroutines.flow.Flow<List<Pair<String, Map<String, Any?>>>> {
            daySalesQuery = tenantId to date
            return kotlinx.coroutines.flow.flowOf(daySales)
        }
        val appointments = mutableMapOf<String, Map<String, Any?>>()
        override suspend fun getAppointment(tenantId: String, id: String) = appointments[id]
        override fun observeClient(tenantId: String, uid: String) = kotlinx.coroutines.flow.flowOf(client)
        override fun observeClients(tenantId: String, limit: Long) =
            kotlinx.coroutines.flow.flowOf(listOfNotNull(client?.let { "cli" to it }))
        override suspend fun updateClient(tenantId: String, uid: String, update: (Map<String, Any?>) -> Map<String, Any?>?) {
            client?.let { c -> update(c)?.let { clientWritten = it } }
        }
        override suspend fun claimShareCode(tenantId: String, code: String): Boolean {
            if (code in codes) return false
            codes[code] = tenantId
            return true
        }
    }

    private val gw = FakeGateway()
    private val repo = FirestoreBookingRepository(gw)

    /** ESC-2: el documento cambió en el servidor y ya venció la caché de la barbería (2 min). */
    private fun fresh() = FirestoreBookingRepository(gw)

    @Test fun `PROD-2 agregar extras manda la lista completa y el total`() = runTest {
        val extras = listOf(
            com.barberia.feature.booking.domain.model.BookedExtra("Cera", com.barberia.feature.catalog.domain.model.Money(18_000))
        )
        repo.addExtras(cita, extras, com.barberia.feature.catalog.domain.model.Money(33_000))
        assertEquals(Triple(cita.id, listOf(mapOf<String, Any>("name" to "Cera", "priceCents" to 18_000L)), 33_000L), gw.addedExtras)
    }

    @Test fun `PROD-2-b quitar un extra manda la lista, cual se quito y el total`() = runTest {
        val cera = com.barberia.feature.booking.domain.model.BookedExtra("Cera", com.barberia.feature.catalog.domain.model.Money(18_000))
        val gel = com.barberia.feature.booking.domain.model.BookedExtra("Gel", com.barberia.feature.catalog.domain.model.Money(9_000))
        repo.removeExtra(cita, listOf(cera), gel, com.barberia.feature.catalog.domain.model.Money(33_000))
        assertEquals(
            listOf(
                cita.id,
                listOf(mapOf<String, Any>("name" to "Cera", "priceCents" to 18_000L)),
                mapOf<String, Any>("name" to "Gel", "priceCents" to 9_000L),
                33_000L
            ),
            gw.removedExtra
        )
    }

    @Test fun `bloques ocupados del dia como minutos`() = runTest {
        gw.day = mapOf("booked" to mapOf("600" to "a1", "605" to "a1", "basura" to "x"))
        assertEquals(AppResult.Success(setOf(600, 605)), repo.dayBookings("t", "b1", cita.date))
    }

    @Test fun `dia sin documento esta libre`() = runTest {
        assertEquals(AppResult.Success(emptySet<Int>()), repo.dayBookings("t", "b1", cita.date))
    }

    @Test fun `citas activas desde hoy (las viejas no cuentan)`() = runTest {
        gw.active += "a1" to AppointmentMapper.toMap(cita)
        gw.active += "a0" to AppointmentMapper.toMap(cita.copy(date = LocalDate.of(2026, 11, 1)))
        assertEquals(AppResult.Success(1), repo.countActive("t", "cli", LocalDate.of(2026, 11, 16)))
    }

    @Test fun `B5-b con la hora, la cita de hoy que ya termino no cuenta`() = runTest {
        gw.active += "a1" to AppointmentMapper.toMap(cita)
        val after = cita.startsAt.plusSeconds((cita.endMinute - cita.startMinute) * 60L)
        assertEquals(AppResult.Success(1), repo.countActive("t", "cli", cita.date, after.minusSeconds(60)))
        assertEquals(AppResult.Success(0), repo.countActive("t", "cli", cita.date, after))
    }

    @Test fun `F7-6 al reservar se manda la ficha nueva en ceros ligada a la cita`() = runTest {
        repo.book(cita)
        assertEquals(
            mapOf(
                "name" to "Ana",
                "nameKey" to "ana",
                "completed" to 0L,
                "noShows" to 0L,
                "rewardsUsed" to 0L,
                "penaltyUntil" to null,
                "lastAppointmentId" to "a1"
            ),
            gw.newClient
        )
    }

    @Test fun `N1 una cita sin cuenta no crea ficha`() = runTest {
        gw.newClient = mapOf("x" to 1)
        assertEquals(AppResult.Success(Unit), repo.book(cita.copy(clientUid = null)))
        assertEquals(null, gw.newClient)
    }

    @Test fun `N1 atender una cita sin cuenta no escribe ficha`() = runTest {
        assertEquals(AppResult.Success(Unit), repo.setStatus(cita.copy(clientUid = null), AppointmentStatus.COMPLETED, null))
        assertEquals("a1" to "COMPLETED", gw.status)
        assertEquals(null, gw.clientWritten)
    }

    @Test fun `VT-1 atender suma al resumen del mes en el mismo cambio`() = runTest {
        repo.setStatus(cita, AppointmentStatus.COMPLETED, null)
        val (month, inc) = gw.sales!!
        assertEquals("2026-11", month)
        assertEquals(Increment(1), inc["completed"])
        assertEquals(Increment(15_000), inc["cents"])
        assertEquals(mapOf("s1" to mapOf("name" to "Corte", "n" to Increment(1), "cents" to Increment(15_000))), inc["services"])
        assertEquals(mapOf("FRIDAY_10" to Increment(1)), inc["hours"])
        assertEquals(mapOf("20" to Increment(15_000)), inc["days"])
        assertEquals(false, inc.containsKey("extrasCents"))
    }

    @Test fun `VT-4 los extras de la cita se suman aparte en el resumen`() = runTest {
        val conExtras = cita.copy(extras = listOf(com.barberia.feature.booking.domain.model.BookedExtra("Cera", Money(3_000))))
        repo.setStatus(conExtras, AppointmentStatus.COMPLETED, null)
        assertEquals(Increment(3_000), gw.sales!!.second["extrasCents"])
    }

    @Test fun `PRD-2 vender en mostrador guarda la venta y suma al mes como mostrador`() = runTest {
        val sale = com.barberia.feature.booking.domain.model.CounterSale(
            "t1",
            "p1",
            "Cera",
            Money(12_000),
            2,
            java.time.LocalDate.of(2026, 11, 30),
            "ana"
        )
        assertEquals(AppResult.Success("v9"), repo.sellAtCounter(sale))
        val (doc, month, inc) = gw.counterSale!!
        assertEquals(
            mapOf(
                "productId" to "p1",
                "productName" to "Cera",
                "unitCents" to 12_000L,
                "quantity" to 2L,
                "cents" to 24_000L,
                "date" to "2026-11-30",
                "soldBy" to "ana"
            ),
            doc
        )
        assertEquals("2026-11", month)
        assertEquals(
            mapOf(
                "cents" to Increment(24_000),
                "counterSales" to Increment(1),
                "counterCents" to Increment(24_000),
                "days" to mapOf("30" to Increment(24_000))
            ),
            inc
        )
    }

    @Test fun `INV-1 vender descuenta piezas, deshacer las regresa y atender pasa las de la cita`() = runTest {
        val sale = com.barberia.feature.booking.domain.model.CounterSale(
            "t1",
            "p1",
            "Cera",
            Money(12_000),
            2,
            java.time.LocalDate.of(2026, 11, 30),
            "ana",
            id = "v9"
        )
        repo.sellAtCounter(sale)
        assertEquals(mapOf("p1" to -2L), gw.counterStock)
        repo.undoCounterSale(sale)
        assertEquals(mapOf("p1" to 2L), gw.counterStock)
        repo.setStatus(cita, AppointmentStatus.COMPLETED, null, mapOf("p1" to -1))
        assertEquals(mapOf("p1" to -1L), gw.statusStock)
    }

    @Test fun `ESC-3 las pantallas comparten un listener del inventario y ven cada cambio al momento`() = runTest {
        val repo = FirestoreBookingRepository(gw, scope = backgroundScope)
        gw.inventoryDoc = mapOf("stock" to mapOf("p1" to 7L), "tracked" to mapOf("p1" to true))
        val agenda = mutableListOf<Int?>()
        val mostrador = mutableListOf<Int?>()
        backgroundScope.launch { repo.observeInventory("t1").collect { agenda += it.count("p1") } }
        backgroundScope.launch { repo.observeInventory("t1").collect { mostrador += it.count("p1") } }
        testScheduler.runCurrent()
        gw.inventoryDoc = mapOf("stock" to mapOf("p1" to 6L), "tracked" to mapOf("p1" to true)) // se vendió una
        testScheduler.runCurrent()
        assertEquals(1, gw.inventoryListeners)
        assertEquals(listOf<Int?>(7, 6), agenda)
        assertEquals(listOf<Int?>(7, 6), mostrador)
    }

    @Test fun `INV-1 el inventario se lee del documento y el duenio pone o suma piezas`() = runTest {
        gw.inventoryDoc = mapOf("stock" to mapOf("p1" to 7L, "p2" to -1L), "tracked" to mapOf("p1" to true, "p3" to false))
        val inv = repo.observeInventory("t1").first()
        assertEquals(7, inv.count("p1"))
        assertEquals(null, inv.count("p2"))
        assertEquals(null, inv.count("p3"))
        assertEquals(AppResult.Success(Unit), repo.setStock("t1", "p1", 12))
        assertEquals(Triple("t1", "p1", 12L), gw.stockSet)
        assertEquals(AppResult.Success(Unit), repo.addStock("t1", "p1", 6))
        assertEquals(Triple("t1", "p1", 6L), gw.stockAdded)
    }

    @Test fun `PRD-2-c deshacer resta justo lo de la venta en su mes`() = runTest {
        val sale = com.barberia.feature.booking.domain.model.CounterSale(
            "t1",
            "p1",
            "Cera",
            Money(12_000),
            2,
            java.time.LocalDate.of(2026, 11, 30),
            "ana",
            id = "v9"
        )
        assertEquals(AppResult.Success(Unit), repo.undoCounterSale(sale))
        assertEquals(
            Triple(
                "v9",
                "2026-11",
                mapOf(
                    "cents" to Increment(-24_000),
                    "counterSales" to Increment(-1),
                    "counterCents" to Increment(-24_000),
                    "days" to mapOf("30" to Increment(-24_000))
                )
            ),
            gw.undone
        )
    }

    @Test fun `PROP-1 la propina se guarda en la cita y suma al mes total y de su barbero`() = runTest {
        val atendida = cita.copy(status = AppointmentStatus.COMPLETED)
        assertEquals(AppResult.Success(Unit), repo.addTip(atendida, Money(5_000)))
        assertEquals(
            listOf("t", "a1", 5_000L, "2026-11", mapOf("tipsCents" to Increment(5_000L), "tips" to mapOf("b1" to Increment(5_000L)))),
            gw.tip
        )
    }

    @Test fun `PROP-1 la propina se lee en la cita y en el resumen del mes`() = runTest {
        val conPropina = cita.copy(status = AppointmentStatus.COMPLETED, tip = Money(5_000))
        assertEquals(
            conPropina,
            AppointmentMapper.fromMap(
                "a1",
                "t",
                AppointmentMapper.toMap(cita.copy(status = AppointmentStatus.COMPLETED)) + ("tipCents" to 5_000L)
            )
        )
        gw.salesDoc = mapOf("tipsCents" to 7_000L, "tips" to mapOf("b1" to 5_000L, "b2" to 2_000L))
        val s = repo.observeMonthSales("t1", java.time.YearMonth.of(2026, 11)).first()
        assertEquals(Money(7_000), s.tips)
        assertEquals(mapOf("b1" to Money(5_000), "b2" to Money(2_000)), s.tipsByBarber)
    }

    @Test fun `PRD-2 el resumen guardado trae lo de mostrador`() = runTest {
        gw.salesDoc = mapOf("cents" to 24_000L, "counterSales" to 1L, "counterCents" to 24_000L)
        val s = repo.observeMonthSales("t1", java.time.YearMonth.of(2026, 11)).first()
        assertEquals(1, s.counterSales)
        assertEquals(Money(24_000), s.counter)
    }

    @Test fun `PRD-2-d las ventas del dia se leen con su id, hora y si se deshicieron`() = runTest {
        val at = java.time.Instant.parse("2026-11-30T18:00:00Z")
        val doc = mapOf(
            "productId" to "p1",
            "productName" to "Cera",
            "unitCents" to 12_000L,
            "quantity" to 2L,
            "cents" to 24_000L,
            "date" to "2026-11-30",
            "soldBy" to "ana",
            "createdAt" to at
        )
        gw.daySales = listOf("s1" to doc, "s2" to doc + ("undoneAt" to at.plusSeconds(60)))
        val day = repo.observeDayCounterSales("t1", java.time.LocalDate.of(2026, 11, 30)).first()
        assertEquals("t1" to "2026-11-30", gw.daySalesQuery)
        assertEquals(
            CounterSale("t1", "p1", "Cera", Money(12_000), 2, java.time.LocalDate.of(2026, 11, 30), "ana", id = "s1", soldAt = at),
            day[0]
        )
        assertEquals(listOf(false, true), day.map { it.undone })
    }

    @Test fun `F7-5 la ficha guarda su nombre para buscar`() = runTest {
        repo.setStatus(cita, AppointmentStatus.COMPLETED, updateClient = { ClientRecord.new("cli", "José Pérez").afterCompleted() })
        assertEquals("jose perez", gw.clientWritten!!["nameKey"])
    }

    @Test fun `F7-5 buscar clientes pide el prefijo y lee las fichas`() = runTest {
        gw.found = listOf("c1" to mapOf("name" to "José Pérez", "completed" to 3L))
        val r = repo.searchClients("t1", "jose")
        assertEquals("jose", gw.clientSearch)
        assertEquals(AppResult.Success(listOf(ClientRecord("c1", "José Pérez", 3, 0, 0, null))), r)
    }

    @Test fun `F7-5-c antes de la primera busqueda las fichas viejas reciben su clave, una sola vez`() = runTest {
        gw.missingKey = listOf("c0" to mapOf("name" to "Ñoño Ruiz", "completed" to 1L))
        repo.searchClients("t1", "nono")
        repo.searchClients("t1", "nono r")
        assertEquals(listOf("c0" to "nono ruiz"), gw.keysSet)
        assertEquals(1, gw.missingChecks)
    }

    @Test fun `VT-1 cancelar no toca el resumen`() = runTest {
        repo.setStatus(cita, AppointmentStatus.CANCELLED, null)
        assertEquals(null, gw.sales)
    }

    @Test fun `VT-1 el resumen guardado se lee como ventas del mes`() = runTest {
        gw.salesDoc = mapOf(
            "completed" to 3L,
            "noShows" to 1L,
            "cents" to 40_000L,
            "extrasCents" to 6_000L,
            "services" to mapOf("s1" to mapOf("name" to "Corte", "n" to 2L, "cents" to 30_000L)),
            "barbers" to mapOf("b1" to mapOf("name" to "Luis", "n" to 3L, "cents" to 40_000L)),
            "hours" to mapOf("SATURDAY_11" to 2L, "MONDAY_x" to 9L),
            "days" to mapOf("7" to 40_000L)
        )
        val m = repo.observeMonthSales("t", java.time.YearMonth.of(2026, 12)).first()
        assertEquals(3, m.completed)
        assertEquals(Money(40_000), m.revenue)
        assertEquals(Money(6_000), m.extras)
        assertEquals(listOf(com.barberia.feature.booking.domain.model.SalesLine("s1", "Corte", 2, Money(30_000))), m.services)
        assertEquals(mapOf(com.barberia.feature.booking.domain.model.WeekHour(java.time.DayOfWeek.SATURDAY, 11) to 2), m.hours)
        assertEquals(mapOf(7 to Money(40_000)), m.days)
        gw.salesDoc = null
        assertEquals(
            com.barberia.feature.booking.domain.model.MonthSales.EMPTY,
            repo.observeMonthSales("t", java.time.YearMonth.of(2026, 12)).first()
        )
    }

    @Test fun `B3 si el gateway detecta choque es SlotTaken`() = runTest {
        gw.bookError = SlotTakenException()
        assertEquals(AppResult.Failure(BookingFailure.SlotTaken), repo.book(cita))
    }

    @Test fun `B3 si las reglas rechazan la escritura tambien es SlotTaken`() = runTest {
        gw.bookError = GatewayError.PermissionDenied()
        assertEquals(AppResult.Failure(BookingFailure.SlotTaken), repo.book(cita))
    }

    @Test fun `sin red`() = runTest {
        gw.bookError = GatewayError.Network()
        assertEquals(AppResult.Failure(BookingFailure.NoConnection), repo.book(cita))
    }

    @Test fun `cancelar libera exactamente los bloques de la cita`() = runTest {
        repo.cancel(cita)
        assertEquals(setOf("600", "605", "610"), gw.lastCancel)
    }

    @Test fun `R4 mis citas desde una fecha, ordenadas`() = runTest {
        val later = cita.copy(id = "a2", date = LocalDate.of(2026, 11, 25))
        gw.live.value = listOf("a2" to AppointmentMapper.toMap(later), "a1" to AppointmentMapper.toMap(cita))
        assertEquals(listOf("a1", "a2"), repo.observeUpcoming("t", "cli", LocalDate.of(2026, 11, 16)).first().map { it.id })
        assertEquals("2026-11-16", gw.lastFrom)
    }

    @Test fun `NAV-5-b mis visitas atendidas, de la mas nueva, con tope`() = runTest {
        val vieja = cita.copy(id = "a2", date = LocalDate.of(2026, 11, 1), status = AppointmentStatus.COMPLETED)
        val nueva = cita.copy(id = "a3", date = LocalDate.of(2026, 11, 20), status = AppointmentStatus.COMPLETED)
        gw.completedDocs += listOf("a2" to AppointmentMapper.toMap(vieja), "a3" to AppointmentMapper.toMap(nueva), "x" to mapOf())
        assertEquals(listOf("a3", "a2"), (repo.pastVisits("t", "cli", 10) as AppResult.Success).value.map { it.id })
        assertEquals(Triple("t", "cli", 10), gw.completedQuery)
    }

    @Test fun `NAV-5-b mis invitaciones se piden filtradas por quien invita`() = runTest {
        gw.referralDocs.value = listOf("leo" to mapOf("by" to "cli", "rewardedAt" to java.time.Instant.EPOCH), "x" to mapOf())
        assertEquals(
            listOf(
                com.barberia.feature.booking.domain.model.ClientReferral(
                    "leo",
                    "cli",
                    rewarded = true,
                    rewardedAt = java.time.Instant.EPOCH
                )
            ),
            (repo.myReferrals("t", "cli") as AppResult.Success).value
        )
        assertEquals("cli", gw.referralsByQuery?.second)
    }

    @Test fun `U4 las canceladas no salen en mis citas`() = runTest {
        gw.live.value = listOf("a1" to AppointmentMapper.toMap(cita.copy(status = AppointmentStatus.CANCELLED)))
        assertEquals(emptyList<String>(), repo.observeUpcoming("t", "cli", LocalDate.of(2026, 11, 16)).first().map { it.id })
    }

    @Test fun `A3 agenda del dia filtrando por barbero`() = runTest {
        gw.live.value = listOf("a1" to AppointmentMapper.toMap(cita.copy(status = AppointmentStatus.CANCELLED)))
        val list = repo.observeDay("t", cita.date, "b1").first()
        assertEquals(Triple("t", "2026-11-20", "b1"), gw.dayQuery)
        assertEquals(listOf(AppointmentStatus.CANCELLED), list.map { it.status }) // la agenda sí muestra canceladas
    }

    @Test fun `A16 sin permiso la agenda dice sin acceso, no sin conexion`() = runTest {
        gw.dayError = GatewayError.PermissionDenied()
        val e = runCatching { repo.observeDay("t", cita.date, "b1").first() }.exceptionOrNull()
        assertEquals(BookingFailure.NoAccess, (e as com.barberia.feature.booking.domain.model.BookingException).failure)
        gw.dayError = GatewayError.Network()
        val e2 = runCatching { repo.observeDay("t", cita.date, "b1").first() }.exceptionOrNull()
        assertEquals(BookingFailure.NoConnection, (e2 as com.barberia.feature.booking.domain.model.BookingException).failure)
    }

    @Test fun `A16-e Mis citas tambien traduce el error`() = runTest {
        gw.dayError = GatewayError.PermissionDenied()
        val e = runCatching { repo.observeUpcoming("t", "cli", cita.date).first() }.exceptionOrNull()
        assertEquals(BookingFailure.NoAccess, (e as com.barberia.feature.booking.domain.model.BookingException).failure)
    }

    @Test fun `N1-c unir una visita sin app escribe la ficha con +1 y apuntando a la cita`() = runTest {
        val visita = cita.copy(id = "w1", clientUid = null, status = AppointmentStatus.COMPLETED, clientPhone = "5512345678")
        gw.walkIns += "w1" to AppointmentMapper.toMap(visita)
        val found = (repo.walkInVisits("t", setOf("5512345678")) as AppResult.Success).value.single()
        assertEquals(setOf("5512345678"), gw.walkInPhones)
        assertEquals("5512345678", found.clientPhone)

        gw.client = null
        assertEquals(AppResult.Failure(BookingFailure.NotYours), repo.linkWalkIn(found, "cli") { it.afterCompleted() })
        assertNull(gw.linked)

        gw.client =
            com.barberia.feature.booking.data.mapper.ClientMapper.toMap(
                ClientRecord("cli", "Pedro", 2, 0, 0, null),
                lastAppointmentId = "x"
            )
        assertEquals(AppResult.Success(Unit), repo.linkWalkIn(found, "cli") { it.afterCompleted() })
        assertEquals("w1" to "cli", gw.linked)
        assertEquals(3L, (gw.clientWritten!!["completed"] as Number).toLong())
        assertEquals("w1", gw.clientWritten!!["lastAppointmentId"])
    }

    @Test fun `F7-2-b cancelar por penalizacion anota el no-show y devolver revisa que el horario siga libre`() = runTest {
        assertEquals(AppResult.Success(Unit), repo.cancelForPenalty(cita, "ns1"))
        assertEquals("ns1", gw.lastPenaltyOf)
        assertEquals(cita.slots.map { it.toString() }.toSet(), gw.lastCancel)

        gw.penaltyDocs += "a1" to (AppointmentMapper.toMap(cita.copy(status = AppointmentStatus.CANCELLED)) + ("penaltyOf" to "ns1"))
        val found = (repo.penaltyCancelled("t", "ns1") as AppResult.Success).value.single()
        assertEquals("ns1", gw.penaltyQuery)
        assertEquals("ns1", found.penaltyOf)

        gw.day = mapOf("booked" to mapOf(cita.startMinute.toString() to "otra"))
        assertEquals(AppResult.Failure(BookingFailure.SlotTaken), repo.restore(found))
        assertNull(gw.restored)
        gw.day = mapOf("booked" to emptyMap<String, Any>())
        assertEquals(AppResult.Success(Unit), repo.restore(found))
        assertEquals("a1" to cita.slots.map { it.toString() }.toSet(), gw.restored)
    }

    @Test fun `LATE-1 el retraso se escribe y se lee`() = runTest {
        assertEquals(AppResult.Success(Unit), repo.announceLate(cita, 20))
        assertEquals(cita.id to 20, gw.late)
        val at = Instant.parse("2026-11-20T10:00:00Z")
        val m = AppointmentMapper.toMap(cita) + ("late" to mapOf("at" to at, "minutes" to 20L))
        assertEquals(com.barberia.feature.booking.domain.model.LateNotice(at, 20), AppointmentMapper.fromMap("a1", "t", m)!!.late)
    }

    @Test fun `RATE-2 el promedio del barbero llega de la consulta y sin calificaciones es 0`() = runTest {
        gw.ratings["b1"] = 4.5 to 2L
        assertEquals(
            AppResult.Success(com.barberia.feature.booking.domain.model.BarberRating(4.5, 2)),
            repo.barberRating("t1", "b1")
        )
        assertEquals(AppResult.Success(com.barberia.feature.booking.domain.model.BarberRating.NONE), repo.barberRating("t1", "b9"))
    }

    @Test fun `RATE-1 las estrellas se escriben y se leen`() = runTest {
        assertEquals(AppResult.Success(Unit), repo.rateVisit(cita, 4))
        assertEquals(cita.id to 4, gw.rated)
        val m = AppointmentMapper.toMap(cita) + ("rating" to mapOf("stars" to 4L, "at" to Instant.parse("2026-11-20T10:00:00Z")))
        assertEquals(4, AppointmentMapper.fromMap("a1", "t", m)!!.rating)
        assertNull(AppointmentMapper.fromMap("a1", "t", AppointmentMapper.toMap(cita))!!.rating)
    }

    @Test fun `NS-4 en camino se escribe y se lee sin coordenadas`() = runTest {
        assertEquals(AppResult.Success(Unit), repo.announceOnTheWay(cita, 12, 3.4))
        assertEquals(Triple(cita.id, 12, 3.4), gw.onTheWay)
        val at = Instant.parse("2026-11-20T10:00:00Z")
        val m = AppointmentMapper.toMap(cita) + ("onTheWay" to mapOf("at" to at, "etaMinutes" to 12L, "distanceKm" to 3.4))
        assertEquals(com.barberia.feature.booking.domain.model.OnTheWay(at, 12, 3.4), AppointmentMapper.fromMap("a1", "t", m)!!.onTheWay)
    }

    @Test fun `NS-2 confirmar escribe en la cita y la hora se lee de confirmedAt`() = runTest {
        assertEquals(AppResult.Success(Unit), repo.confirmAttendance(cita))
        assertEquals(cita.tenantId to cita.id, gw.confirmed)
        val at = Instant.parse("2026-11-20T10:00:00Z")
        assertEquals(at, AppointmentMapper.fromMap("a1", "t", AppointmentMapper.toMap(cita) + ("confirmedAt" to at))!!.confirmedAt)
    }

    @Test fun `F7-2 la hora en que se marco viene de updatedAt`() {
        val at = Instant.parse("2026-11-20T16:35:00Z")
        val m = AppointmentMapper.toMap(cita.copy(status = AppointmentStatus.COMPLETED)) + ("updatedAt" to at)
        assertEquals(at, AppointmentMapper.fromMap("a1", "t", m)!!.markedAt)
    }

    @Test fun `A4 P7 cambiar estado escribe la ficha con lo que exigen las reglas`() = runTest {
        val r = repo.setStatus(cita, AppointmentStatus.COMPLETED, updateClient = {
            (it ?: ClientRecord.new("cli", "Ana")).afterCompleted()
        })
        assertEquals(AppResult.Success(Unit), r)
        assertEquals("a1" to "COMPLETED", gw.status)
        assertEquals(
            mapOf(
                "name" to "Ana",
                "nameKey" to "ana",
                "completed" to 1L,
                "noShows" to 0L,
                "rewardsUsed" to 0L,
                "penaltyUntil" to null,
                "lastAppointmentId" to "a1"
            ),
            gw.clientWritten
        )
    }

    @Test fun `ficha ida y vuelta con penalizacion`() = runTest {
        val until = Instant.parse("2026-12-01T00:00:00Z")
        gw.client =
            mapOf(
                "name" to "Ana",
                "nameKey" to "ana",
                "completed" to 3L,
                "noShows" to 3L,
                "rewardsUsed" to 0L,
                "penaltyUntil" to until,
                "lastAppointmentId" to "a9"
            )
        assertEquals(AppResult.Success(ClientRecord("cli", "Ana", 3, 3, 0, until, lastAppointmentId = "a9")), repo.client("t", "cli"))
    }

    @Test fun `P5 cambiar la ficha conserva lastAppointmentId (lo exige la regla)`() = runTest {
        gw.client =
            mapOf(
                "name" to "Ana",
                "nameKey" to "ana",
                "completed" to 10L,
                "noShows" to 0L,
                "rewardsUsed" to 0L,
                "penaltyUntil" to null,
                "lastAppointmentId" to "a9"
            )
        repo.updateClient("t", "cli") { AppResult.Success(it.copy(rewardsUsed = 1)) }
        assertEquals("a9", gw.clientWritten!!["lastAppointmentId"])
        assertEquals(1L, gw.clientWritten!!["rewardsUsed"])
    }

    @Test fun `R6 datos de la barberia, con zona por defecto si viene mal`() = runTest {
        gw.tenant = mapOf("name" to "Gold", "timezone" to "Marte/Olimpo", "shareCode" to "ABC234")
        assertEquals(
            AppResult.Success(
                com.barberia.feature.booking.domain.model.Barbershop("t", "Gold", java.time.ZoneId.of("America/Mexico_City"), "ABC234")
            ),
            fresh().barbershop("t")
        )
        gw.tenant = null
        assertEquals(AppResult.Success(null), fresh().barbershop("t"))
    }

    @Test fun `N5 citas por venir desde una fecha`() = runTest {
        assertEquals(AppResult.Success(false), repo.hasUpcoming("t", java.time.LocalDate.of(2026, 11, 16)))
        assertEquals("2026-11-16", gw.upcomingQuery)
    }

    @Test fun `T1 el tema se lee del documento y uno desconocido cae en el de por defecto`() = runTest {
        gw.tenant = mapOf("name" to "Gold", "timezone" to "America/Mexico_City", "theme" to "WHISKY")
        assertEquals(ShopTheme.WHISKY, (fresh().barbershop("t") as AppResult.Success).value!!.theme)
        gw.tenant = mapOf("name" to "Gold", "timezone" to "America/Mexico_City", "theme" to "NEON")
        assertEquals(ShopTheme.OBSIDIAN, (fresh().barbershop("t") as AppResult.Success).value!!.theme)
        gw.tenant = mapOf("name" to "Gold", "timezone" to "America/Mexico_City")
        assertEquals(ShopTheme.OBSIDIAN, (fresh().barbershop("t") as AppResult.Success).value!!.theme)
    }

    @Test fun `T1 el tema se guarda por su nombre y se ve al momento sin otra lectura`() = runTest {
        gw.tenant = mapOf("name" to "Gold", "timezone" to "America/Mexico_City")
        assertEquals(ShopTheme.OBSIDIAN, repo.observeTheme("t").first())
        val reads = gw.tenantReads
        assertEquals(AppResult.Success(Unit), repo.updateTheme("t", ShopTheme.POLE_CLASSIC))
        assertEquals("POLE_CLASSIC", gw.themeWritten)
        assertEquals(ShopTheme.POLE_CLASSIC, repo.observeTheme("t").first())
        assertEquals(reads, gw.tenantReads)
    }

    @Test fun `SUG-1-b el estilo mas pedido se cuenta al atender, se publica y se lee de la barberia`() = runTest {
        val d = com.barberia.feature.booking.domain.model.salesDelta(cita.copy(style = "Mid fade"), AppointmentStatus.COMPLETED)!!
        assertEquals(mapOf("s1" to mapOf("Mid fade" to Increment(1))), SalesMapper.increments(d)["styles"])
        assertEquals(false, SalesMapper.increments(d.copy(style = null)).containsKey("styles"))
        gw.salesDoc = mapOf("styles" to mapOf("s1" to mapOf("Mid fade" to 3L)))
        assertEquals(mapOf("s1" to mapOf("Mid fade" to 3)), repo.observeMonthSales("t", java.time.YearMonth.of(2026, 11)).first().styles)
        val popular = com.barberia.feature.booking.domain.model.PopularStyle("s1", "Mid fade")
        assertEquals(AppResult.Success(Unit), repo.updatePopular("t", popular))
        assertEquals(mapOf("serviceId" to "s1", "style" to "Mid fade"), gw.popularWritten)
        gw.tenant =
            mapOf("name" to "Gold", "timezone" to "America/Mexico_City", "popular" to mapOf("serviceId" to "s1", "style" to "Mid fade"))
        assertEquals(popular, (repo.barbershop("t") as AppResult.Success).value!!.popular)
        gw.tenant = mapOf("name" to "Gold", "timezone" to "America/Mexico_City", "popular" to "raro")
        assertNull((fresh().barbershop("t") as AppResult.Success).value!!.popular)
    }

    @Test fun `RW-1 el programa de lealtad se lee del documento y sin campo es el de siempre`() = runTest {
        gw.tenant = mapOf("name" to "Gold", "timezone" to "America/Mexico_City")
        assertEquals(ShopRewards.DEFAULT, (fresh().barbershop("t") as AppResult.Success).value!!.rewards)
        gw.tenant = mapOf(
            "name" to "Gold",
            "timezone" to "America/Mexico_City",
            "rewards" to mapOf("enabled" to false, "visits" to 6L, "reward" to "Barba gratis")
        )
        assertEquals(ShopRewards(false, 6, "Barba gratis"), (fresh().barbershop("t") as AppResult.Success).value!!.rewards)
        // dato roto: vuelve al de siempre en vez de dividir entre cero
        gw.tenant = mapOf("name" to "Gold", "timezone" to "America/Mexico_City", "rewards" to mapOf("visits" to 0L))
        assertEquals(ShopRewards.DEFAULT, (fresh().barbershop("t") as AppResult.Success).value!!.rewards)
    }

    @Test fun `LOC-1 la ubicacion se lee del documento y si esta rota no se muestra`() = runTest {
        gw.tenant = mapOf("name" to "Gold", "timezone" to "America/Mexico_City")
        assertEquals(null, (fresh().barbershop("t") as AppResult.Success).value!!.location)
        gw.tenant = mapOf(
            "name" to "Gold",
            "timezone" to "America/Mexico_City",
            "location" to mapOf("address" to "Av. Juárez 12", "lat" to 19.43, "lng" to -99.13)
        )
        assertEquals(ShopLocation("Av. Juárez 12", 19.43, -99.13), (fresh().barbershop("t") as AppResult.Success).value!!.location)
        gw.tenant = mapOf("name" to "Gold", "timezone" to "America/Mexico_City", "location" to mapOf("address" to "x"))
        assertEquals(null, (fresh().barbershop("t") as AppResult.Success).value!!.location)
    }

    @Test fun `LOC-1 la ubicacion se guarda como mapa y sin coordenadas no las escribe`() = runTest {
        assertEquals(AppResult.Success(Unit), repo.updateLocation("t", ShopLocation("Av. Juárez 12", 19.43, -99.13)))
        assertEquals(mapOf("address" to "Av. Juárez 12", "lat" to 19.43, "lng" to -99.13), gw.locationWritten)
        repo.updateLocation("t", ShopLocation("Av. Juárez 12"))
        assertEquals(mapOf("address" to "Av. Juárez 12"), gw.locationWritten)
    }

    @Test fun `RW-1 el programa se guarda como mapa`() = runTest {
        assertEquals(AppResult.Success(Unit), repo.updateRewards("t", ShopRewards(true, 5, "Corte gratis")))
        assertEquals(
            mapOf("enabled" to true, "visits" to 5L, "reward" to "Corte gratis", "revisitDays" to 21L, "referrals" to true),
            gw.rewardsWritten
        )
    }

    @Test fun `REF-1 el sello extra se lee y se conserva al escribir la ficha`() {
        val c = com.barberia.feature.booking.data.mapper.ClientMapper.fromMap(
            "u",
            mapOf("name" to "Ana", "completed" to 3L, "bonus" to 2L)
        )!!
        assertEquals(2, c.bonus)
        assertEquals(2L, com.barberia.feature.booking.data.mapper.ClientMapper.toMap(c, "a1")["bonus"])
    }

    @Test fun `REF-1-c los amigos que vinieron se leen y se conservan al escribir la ficha`() {
        val c = com.barberia.feature.booking.data.mapper.ClientMapper.fromMap(
            "u",
            mapOf(
                "name" to "Ana",
                "completed" to 3L,
                "referred" to 4L
            )
        )!!
        assertEquals(4, c.referred)
        assertEquals(4L, com.barberia.feature.booking.data.mapper.ClientMapper.toMap(c, "a1")["referred"])
        assertEquals(null, com.barberia.feature.booking.data.mapper.ClientMapper.toMap(c.copy(referred = 0), "a1")["referred"])
    }

    @Test fun `REF-1 invitaciones se anotan, se leen y el sello va a los dos`() = runTest {
        assertEquals(AppResult.Success(Unit), repo.recordReferral("t", "eva", "cli"))
        assertEquals(Triple("t", "eva", "cli"), gw.referralWritten)
        gw.referralDocs.value =
            listOf("eva" to mapOf("by" to "cli"), "leo" to mapOf("by" to "cli", "rewardedAt" to java.time.Instant.EPOCH), "x" to mapOf())
        assertEquals(
            listOf(
                com.barberia.feature.booking.domain.model.ClientReferral("eva", "cli"),
                com.barberia.feature.booking.domain.model.ClientReferral(
                    "leo",
                    "cli",
                    rewarded = true,
                    rewardedAt = java.time.Instant.EPOCH
                )
            ),
            repo.observeReferrals("t").first()
        )
        repo.giveReferralStamp("t", com.barberia.feature.booking.domain.model.ClientReferral("eva", "cli"))
        assertEquals(Triple("t", "eva", "cli"), gw.stampGiven)
    }

    @Test fun `REM-1-b y REF-1 los dias del aviso y las invitaciones se leen y sin campo son 21 y encendidas`() = runTest {
        gw.tenant = mapOf(
            "name" to "Gold",
            "timezone" to "America/Mexico_City",
            "rewards" to mapOf("enabled" to true, "visits" to 10L, "reward" to "", "revisitDays" to 35L, "referrals" to false)
        )
        val r = (fresh().barbershop("t") as AppResult.Success).value!!.rewards
        assertEquals(35, r.revisitDays)
        assertEquals(false, r.referrals)
    }

    @Test fun `LIC-3 el contacto del CEO se lee de config vendor y si es invalido no se muestra`() = runTest {
        gw.vendorConfig = mapOf("name" to "Carlos", "whatsapp" to "525512345678")
        assertEquals(AppResult.Success(VendorContact("Carlos", "525512345678")), repo.vendorContact())
        gw.vendorConfig = mapOf("name" to "Carlos", "whatsapp" to "123")
        assertEquals(AppResult.Success(null), repo.vendorContact())
        gw.vendorConfig = null
        assertEquals(AppResult.Success(null), repo.vendorContact())
    }

    @Test fun `Bloque 10 la licencia se lee del documento de la barberia`() = runTest {
        val expires = Instant.parse("2026-12-22T18:00:00Z")
        gw.tenant = mapOf(
            "name" to "Gold",
            "timezone" to "America/Mexico_City",
            "license" to mapOf("status" to "TRIAL", "plan" to "TRIAL", "maxBarbers" to 5L, "expiresAt" to expires)
        )
        val trial = ShopLicense(LicenseStatus.TRIAL, LicensePlan.TRIAL, expires)
        assertEquals(AppResult.Success(trial), repo.license("t"))
        assertEquals(trial, (repo.barbershop("t") as AppResult.Success).value!!.license)

        gw.tenant =
            mapOf("name" to "Gold", "license" to mapOf("status" to "ACTIVE", "plan" to "BASIC", "maxBarbers" to 3L, "expiresAt" to null))
        assertEquals(AppResult.Success(ShopLicense(LicenseStatus.ACTIVE, LicensePlan.BASIC, null)), repo.license("t"))
    }

    @Test fun `Bloque 10 sin licencia o con una que la app no entiende es null`() = runTest {
        gw.tenant = mapOf("name" to "Gold")
        assertEquals(AppResult.Success(null), repo.license("t"))
        gw.tenant = mapOf("name" to "Gold", "license" to mapOf("status" to "ACTIVE", "plan" to "GOLD"))
        assertEquals(AppResult.Success(null), repo.license("t"))
        gw.tenant = null
        assertEquals(AppResult.Success(null), repo.license("t"))
    }

    @Test fun `T1 sin conexion el tema queda en el de por defecto (la app no se rompe)`() = runTest {
        gw.tenant = null
        assertEquals(ShopTheme.OBSIDIAN, repo.observeTheme("x").first())
    }

    @Test fun `R7 un codigo ocupado no se puede tomar`() = runTest {
        assertEquals(AppResult.Success(false), repo.claimShareCode("t2", "ABC234"))
        assertEquals(AppResult.Success(true), repo.claimShareCode("t2", "XYZ789"))
    }

    @Test fun `B11 SlotTaken envuelto por Firebase se recupera`() = runTest {
        val wrapped = GatewayError.Other(RuntimeException("tx falló", SlotTakenException()))
        val error = runCatching {
            com.barberia.feature.booking.data.firebase.unwrapSlotTaken<Unit> { throw wrapped }
        }.exceptionOrNull()
        assertEquals(SlotTakenException::class, error!!::class)
        val other = runCatching {
            com.barberia.feature.booking.data.firebase.unwrapSlotTaken<Unit> { throw GatewayError.Network() }
        }.exceptionOrNull()
        assertEquals(GatewayError.Network::class, other!!::class)
    }

    @Test fun `R2 leer una cita por id`() = runTest {
        gw.appointments["a1"] = AppointmentMapper.toMap(cita)
        assertEquals(AppResult.Success(cita), repo.appointment("t", "a1"))
        assertEquals(AppResult.Success(null), repo.appointment("t", "zz"))
    }

    @Test fun `codigo para compartir`() = runTest {
        assertEquals(AppResult.Success("t"), repo.resolveShareCode("ABC234"))
        assertEquals(AppResult.Success(null), repo.resolveShareCode("ZZZ999"))
    }

    @Test fun `MOV-1 mover manda la nueva con movedFrom y los bloques de cada dia`() = runTest {
        val moved = cita.copy(
            id = "a2",
            startMinute = 605,
            endMinute = 620,
            movedFrom = "a1",
            startsAt = Instant.parse("2026-11-20T16:05:00Z")
        )
        repo.move(cita, moved)
        val w = gw.lastMove!!
        assertEquals("a1" to "a2", w.oldId to w.newId)
        assertEquals("b1_2026-11-20" to "b1_2026-11-20", w.oldDayId to w.newDayId)
        assertEquals(setOf("600", "605", "610"), w.oldKeys)
        assertEquals(setOf("605", "610", "615"), w.newKeys)
        assertEquals("a1", w.newAppointment["movedFrom"])
        assertEquals("cli", w.newAppointment["clientUid"])
        // Una cita normal no lleva la clave (las reglas de agendar sin app la rechazan).
        assertEquals(false, AppointmentMapper.toMap(cita).containsKey("movedFrom"))
    }

    // ── ESC-2: la barbería se lee una vez y se comparte entre pantallas ─────────
    @Test fun `ESC-2 la barberia se comparte entre pantallas por 2 minutos`() = runTest {
        var now = 0L
        val repo = FirestoreBookingRepository(gw, now = { now })
        gw.tenant = mapOf("name" to "Gold", "timezone" to "America/Mexico_City")
        repo.barbershop("t")
        repo.barbershop("t")
        assertEquals(1, gw.tenantReads)
        now += 121_000
        repo.barbershop("t")
        assertEquals(2, gw.tenantReads)
    }

    @Test fun `ESC-2 cambiar la barberia desde la app la vuelve a leer y la licencia siempre va al servidor`() = runTest {
        gw.tenant = mapOf("name" to "Gold", "timezone" to "America/Mexico_City")
        repo.barbershop("t")
        repo.updateMaxActive("t", 3)
        repo.barbershop("t")
        assertEquals(2, gw.tenantReads)
        repo.license("t")
        assertEquals(3, gw.tenantReads)
    }

    @Test fun `LOC-2 guardar la ubicacion avisa a quien mira la barberia con la direccion nueva`() = runTest {
        gw.tenant = mapOf("name" to "Gold", "timezone" to "America/Mexico_City")
        assertEquals(null, repo.observeBarbershop("t").first()!!.location)
        gw.tenant = mapOf(
            "name" to "Gold",
            "timezone" to "America/Mexico_City",
            "location" to mapOf("address" to "Av. Juárez 12")
        )
        repo.updateLocation("t", ShopLocation("Av. Juárez 12"))
        assertEquals("Av. Juárez 12", repo.observeBarbershop("t").first()!!.location?.address)
    }
}
