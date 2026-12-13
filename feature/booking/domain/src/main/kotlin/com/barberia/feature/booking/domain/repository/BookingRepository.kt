package com.barberia.feature.booking.domain.repository

import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.BookingResult
import com.barberia.feature.booking.domain.model.ClientRecord
import com.barberia.feature.booking.domain.model.ClientReferral
import com.barberia.feature.catalog.domain.model.Money
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

interface BookingRepository {
    /** Bloques ocupados de un barbero en un día (1 lectura). */
    suspend fun dayBookings(tenantId: String, barberId: String, date: LocalDate): BookingResult<Set<Int>>

    /** R2: una cita por id (o null si no existe). */
    suspend fun appointment(tenantId: String, id: String): BookingResult<Appointment?>

    /** F7-3: citas BOOKED del cliente en la barbería (pasadas y futuras). */
    suspend fun activeAppointments(tenantId: String, clientUid: String): BookingResult<List<Appointment>>

    /**
     * Citas BOOKED del cliente desde [from] (para el límite de citas activas). B5-b: con [now], las que ya terminaron
     * no cuentan aunque nadie las haya marcado.
     */
    suspend fun countActive(tenantId: String, clientUid: String, from: LocalDate, now: java.time.Instant? = null): BookingResult<Int>

    /**
     * Guarda la cita y ocupa sus bloques de forma atómica.
     * Si algún bloque ya está tomado devuelve SlotTaken y no guarda nada (B3).
     */
    suspend fun book(appointment: Appointment): BookingResult<Unit>

    /** Marca la cita como cancelada y libera sus bloques, de forma atómica. */
    suspend fun cancel(appointment: Appointment): BookingResult<Unit>

    /** MOV-1: crea [moved] y cancela [old] en un solo paso; el día suelta los bloques viejos y toma los nuevos. */
    suspend fun move(old: Appointment, moved: Appointment): BookingResult<Unit>

    /** N1-c: visitas atendidas sin cuenta (clientUid null) con alguno de estos teléfonos. */
    suspend fun walkInVisits(tenantId: String, phones: Set<String>): BookingResult<List<Appointment>>

    /**
     * N1-c: la visita sin cuenta pasa a [uid] y su ficha cambia con [updateClient], en una transacción.
     * NotYours si el cliente no tiene ficha en esta barbería.
     */
    suspend fun linkWalkIn(appointment: Appointment, uid: String, updateClient: (ClientRecord) -> ClientRecord): BookingResult<Unit>

    /** F7-3 / F7-2-b: cancela por la penalización del no-show [noShowId] (queda anotado para poder devolverla). */
    suspend fun cancelForPenalty(appointment: Appointment, noShowId: String): BookingResult<Unit>

    /** F7-2-b: citas que canceló la penalización del no-show [noShowId]. */
    suspend fun penaltyCancelled(tenantId: String, noShowId: String): BookingResult<List<Appointment>>

    /** F7-2-b: vuelve a reservar una cita cancelada por la penalización; SlotTaken si su horario ya se ocupó. */
    suspend fun restore(appointment: Appointment): BookingResult<Unit>

    /** PROD-2: el personal agrega productos al cobrar (lista completa y nuevo total). */
    suspend fun addExtras(
        appointment: Appointment,
        extras: List<com.barberia.feature.booking.domain.model.BookedExtra>,
        price: com.barberia.feature.catalog.domain.model.Money
    ): BookingResult<Unit>

    /** PROD-2-b: quita [removed] (uno) y deja [extras] y [price]; las reglas exigen que baje justo su precio. */
    suspend fun removeExtra(
        appointment: Appointment,
        extras: List<com.barberia.feature.booking.domain.model.BookedExtra>,
        removed: com.barberia.feature.booking.domain.model.BookedExtra,
        price: com.barberia.feature.catalog.domain.model.Money
    ): BookingResult<Unit>

    /** NS-4: el cliente avisa que va en camino ([OnTheWay.at] lo pone el servidor). */
    suspend fun announceOnTheWay(appointment: Appointment, etaMinutes: Int, distanceKm: Double?): BookingResult<Unit>

    /** LATE-1: el cliente avisa que llega [minutes] min tarde (la hora la pone el servidor). */
    suspend fun announceLate(appointment: Appointment, minutes: Int): BookingResult<Unit>

    /** RATE-1: el cliente califica su cita atendida (una vez). */
    suspend fun rateVisit(appointment: Appointment, stars: Int): BookingResult<Unit>

    /** RATE-2: promedio de estrellas del barbero (consulta de agregación; solo el dueño). */
    suspend fun barberRating(tenantId: String, barberId: String): BookingResult<com.barberia.feature.booking.domain.model.BarberRating>

    /** NS-3: el personal aprueba una cita pedida (PENDING → BOOKED). */
    suspend fun approve(appointment: Appointment): BookingResult<Unit>

    /** NS-2: el cliente confirma que va (la hora la pone el servidor). */
    suspend fun confirmAttendance(appointment: Appointment): BookingResult<Unit>

    /** R4: citas del cliente desde [from], ordenadas (no todo el historial). */
    fun observeUpcoming(tenantId: String, clientUid: String, from: LocalDate): Flow<List<Appointment>>

    /** Bloque 10: licencia de la barbería tal como está ahora en la nube (1 lectura); null = no tiene. */
    suspend fun license(tenantId: String): BookingResult<com.barberia.feature.license.domain.ShopLicense?>

    /** LIC-3: contacto del CEO (`config/vendor`, 1 lectura). null = no lo ha puesto o no es válido. */
    suspend fun vendorContact(): BookingResult<com.barberia.feature.license.domain.VendorContact?>

    /** R6: nombre, zona horaria y código de la barbería (1 lectura). */
    suspend fun barbershop(tenantId: String): BookingResult<Barbershop?>

    /** LOC-2: la barbería ahora y cada vez que la app la cambia (dirección, zona, premios): sin lecturas de más. */
    fun observeBarbershop(tenantId: String): kotlinx.coroutines.flow.Flow<Barbershop?>

    /** N5: ¿hay alguna cita BOOKED desde [from]? (1 lectura: límite 1). */
    suspend fun hasUpcoming(tenantId: String, from: LocalDate): BookingResult<Boolean>

    /** RW-1: el dueño cambia su programa de lealtad. */

    // LOC-1
    suspend fun updateLocation(tenantId: String, location: com.barberia.feature.booking.domain.model.ShopLocation): BookingResult<Unit>

    suspend fun updateRewards(tenantId: String, rewards: com.barberia.feature.booking.domain.model.ShopRewards): BookingResult<Unit>

    /** MAX-1: citas activas por cliente (1–5). */
    suspend fun updateMaxActive(tenantId: String, n: Int): BookingResult<Unit>

    /** T1: el dueño cambia los colores de su barbería. */
    suspend fun updateTheme(tenantId: String, theme: com.barberia.feature.booking.domain.model.ShopTheme): BookingResult<Unit>

    /** T1: tema de la barbería; una lectura y después los cambios que se hagan desde este teléfono. */
    fun observeTheme(tenantId: String): Flow<com.barberia.feature.booking.domain.model.ShopTheme>

    /** R7: reserva [code] para la barbería. `false` si ya lo tiene otra. */
    suspend fun claimShareCode(tenantId: String, code: String): BookingResult<Boolean>

    /** A3: citas de un día (de un barbero, o de todos si [barberId] es null). Nunca todo el historial. */
    fun observeDay(tenantId: String, date: LocalDate, barberId: String?): Flow<List<Appointment>>

    /** PEND-1: citas agendadas o pedidas de días pasados (`from <= fecha < before`) que nadie marcó. */
    fun observeUnmarked(tenantId: String, from: LocalDate, before: LocalDate): Flow<List<Appointment>>

    /**
     * A4/P7: cambia el estado de una cita BOOKED a COMPLETED o NO_SHOW y actualiza la ficha del cliente
     * en la MISMA transacción ([updateClient] recibe la ficha actual o null si es su primera vez).
     * N1: [updateClient] es null en citas sin cuenta (no tienen ficha).
     */
    suspend fun setStatus(
        appointment: Appointment,
        status: AppointmentStatus,
        updateClient: ((ClientRecord?) -> ClientRecord)?,
        /** INV-1: piezas que cambian en el mismo cambio (id del producto → +/-). */
        stock: Map<String, Int> = emptyMap()
    ): BookingResult<Unit>

    /** INV-1: piezas de los productos (un documento; el personal lo lee). */
    fun observeInventory(tenantId: String): Flow<com.barberia.feature.booking.domain.model.Inventory>

    /** INV-1: el dueño pone las piezas de un producto (empieza a controlarlo); null deja de controlarlo. */
    suspend fun setStock(tenantId: String, productId: String, count: Int?): BookingResult<Unit>

    /** INV-1: suma (o resta) piezas sin pisar las ventas que pasen al mismo tiempo (llegó mercancía). */
    suspend fun addStock(tenantId: String, productId: String, delta: Int): BookingResult<Unit>

    /**
     * VT-1: [setStatus] también suma al resumen del mes ([com.barberia.feature.booking.domain.model.salesDelta])
     * en la misma transacción. Aquí se lee ese resumen: un documento por mes.
     */
    fun observeMonthSales(tenantId: String, month: java.time.YearMonth): Flow<com.barberia.feature.booking.domain.model.MonthSales>

    /** PRD-2: guarda la venta de mostrador y la suma al resumen de su mes, en un solo cambio. */
    suspend fun sellAtCounter(sale: com.barberia.feature.booking.domain.model.CounterSale): BookingResult<String>

    /** PRD-2-c: marca la venta como deshecha y la resta del resumen de su mes, en un solo cambio. */
    suspend fun undoCounterSale(sale: com.barberia.feature.booking.domain.model.CounterSale): BookingResult<Unit>

    /**
     * PRD-2-d: las ventas de mostrador de un día (solo el dueño; las reglas no dejan listar al barbero). Una lectura
     * por venta del día, sin índice compuesto (solo `date ==`).
     */
    fun observeDayCounterSales(
        tenantId: String,
        date: java.time.LocalDate
    ): Flow<List<com.barberia.feature.booking.domain.model.CounterSale>>

    suspend fun client(tenantId: String, uid: String): BookingResult<ClientRecord?>

    fun observeClient(tenantId: String, uid: String): Flow<ClientRecord?>

    /** P5: clientes de la barbería (máx. 50, los más recientes). */

    // F7-5: los [limit] actualizados más recientemente.
    fun observeClients(tenantId: String, limit: Int = 50): Flow<List<ClientRecord>>

    /** F7-5: fichas cuyo nombre empieza con [prefix] (ya en [com.barberia.feature.booking.domain.model.searchKey]); hasta 20. */
    suspend fun searchClients(tenantId: String, prefix: String): BookingResult<List<ClientRecord>>

    /** Cambia la ficha en una transacción (premios, perdonar). Si [change] falla no se guarda nada. */
    suspend fun updateClient(
        tenantId: String,
        uid: String,
        change: (ClientRecord) -> BookingResult<ClientRecord>
    ): BookingResult<ClientRecord>

    /** REF-1: el amigo nuevo anota quién lo invitó (mejor esfuerzo: si no se puede, se une igual). */
    suspend fun recordReferral(tenantId: String, friendUid: String, by: String): BookingResult<Unit>

    /** REF-1: invitaciones de la barbería (solo el dueño), las más recientes primero. */
    fun observeReferrals(tenantId: String): Flow<List<ClientReferral>>

    /** NAV-5-b: visitas atendidas del cliente, de la más nueva (una consulta acotada, sin escuchar). */
    suspend fun pastVisits(tenantId: String, clientUid: String, limit: Int): BookingResult<List<Appointment>>

    /** NAV-5-b: las invitaciones que hizo este cliente (las reglas solo le dejan listar las suyas). */
    suspend fun myReferrals(tenantId: String, by: String): BookingResult<List<ClientReferral>>

    /** REF-1: un batch: sello +1 en las dos fichas y la invitación marcada. */
    suspend fun giveReferralStamp(tenantId: String, referral: ClientReferral): BookingResult<Unit>

    /** Barbería a la que apunta un código para compartir (B0), o null. */
    suspend fun resolveShareCode(code: String): BookingResult<String?>

    /** NT-1: citas creadas después de [since] (del barbero si se da; si no, de toda la barbería). Máx. 20. */
    suspend fun createdSince(tenantId: String, barberId: String?, since: java.time.Instant): BookingResult<List<Appointment>>

    /** PROP-1: propina en una cita atendida, sumada al mes en el mismo paso. */
    suspend fun addTip(appointment: Appointment, tip: com.barberia.feature.catalog.domain.model.Money): BookingResult<Unit>

    /** SUG-1-b: publica el estilo más pedido en el documento de la barbería. */
    suspend fun updatePopular(tenantId: String, popular: com.barberia.feature.booking.domain.model.PopularStyle): BookingResult<Unit>
}
