package com.barberia.feature.booking.domain.usecase

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.BookingResult
import com.barberia.feature.booking.domain.model.ClientRecord
import com.barberia.feature.booking.domain.model.ClientReferral
import com.barberia.feature.booking.domain.model.ClientTrust
import com.barberia.feature.booking.domain.model.LoyaltyPolicy
import com.barberia.feature.booking.domain.model.ShopRewards
import com.barberia.feature.booking.domain.model.searchKey
import com.barberia.feature.booking.domain.model.trust
import com.barberia.feature.booking.domain.repository.BookingRepository
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RedeemRewardUseCase(private val bookings: BookingRepository, private val loyalty: LoyaltyPolicy) {
    /** P4: canjea un premio si el cliente tiene alguno disponible (RW-1: con la meta de su barbería). */
    suspend operator fun invoke(tenantId: String, clientUid: String, rewards: ShopRewards = ShopRewards.DEFAULT): BookingResult<Unit> {
        if (!rewards.enabled) return AppResult.Failure(BookingFailure.NoRewardAvailable)
        val policy = loyalty.forShop(rewards)
        val r = bookings.updateClient(tenantId, clientUid) { c ->
            if (c.availableRewards(policy) <= 0) {
                AppResult.Failure(BookingFailure.NoRewardAvailable)
            } else {
                AppResult.Success(c.copy(rewardsUsed = c.rewardsUsed + 1))
            }
        }
        return if (r is AppResult.Failure) r else AppResult.Success(Unit)
    }
}

class ForgivePenaltyUseCase(private val bookings: BookingRepository) {
    /** P5: el dueño quita la penalización y reinicia los no-shows. */
    suspend operator fun invoke(tenantId: String, clientUid: String): BookingResult<Unit> {
        val r = bookings.updateClient(tenantId, clientUid) { c -> AppResult.Success(c.copy(noShows = 0, penaltyUntil = null)) }
        return if (r is AppResult.Failure) r else AppResult.Success(Unit)
    }
}

class ObserveClientsUseCase(private val bookings: BookingRepository) {
    /** P5: lista del dueño, penalizados primero y luego por visitas. */
    operator fun invoke(tenantId: String, limit: Int = 50): Flow<List<ClientRecord>> =
        bookings.observeClients(tenantId, limit).map { list ->
            list.sortedWith(compareByDescending<ClientRecord> { it.penaltyUntil != null }.thenByDescending { it.completed })
        }
}

class ObserveMyLoyaltyUseCase(private val bookings: BookingRepository) {
    /** P6: la ficha del cliente en su barbería (1 lectura + cambios). */
    operator fun invoke(tenantId: String, uid: String): Flow<ClientRecord?> = bookings.observeClient(tenantId, uid)
}

/** RW-1: el dueño define su programa de lealtad. Lo mismo no escribe (cero escrituras de más). */
class ChangeShopRewardsUseCase(private val bookings: BookingRepository) {
    suspend operator fun invoke(tenantId: String, rewards: ShopRewards): BookingResult<Unit> {
        val wanted = rewards.normalized()
        if (!wanted.isValid) return AppResult.Failure(BookingFailure.InvalidRewards)
        val current = when (val r = bookings.barbershop(tenantId)) {
            is AppResult.Success -> r.value?.rewards ?: return AppResult.Failure(BookingFailure.NotYours)
            is AppResult.Failure -> return r
        }
        return if (current == wanted) AppResult.Success(Unit) else bookings.updateRewards(tenantId, wanted)
    }
}

/** NS-1: confianza de varios clientes (1 lectura por ficha; quien llama guarda lo ya leído). Un error deja fuera a ese cliente. */
class ClientsTrustUseCase(private val bookings: BookingRepository) {
    suspend operator fun invoke(tenantId: String, uids: Set<String>, now: Instant): Map<String, ClientTrust> =
        uids.mapNotNull { uid -> (bookings.client(tenantId, uid) as? AppResult.Success)?.let { uid to it.value.trust(now) } }.toMap()
}

/** N1-c: el teléfono como se pudo haber guardado (con o sin lada de México); vacío si es muy corto. */
fun phoneVariants(raw: String): Set<String> {
    val plus = raw.trim().startsWith("+")
    val digits = raw.filter { it.isDigit() }
    if (digits.length < LOCAL_PHONE) return emptySet()
    val local = when {
        digits.length == LOCAL_PHONE -> digits
        digits.length == LOCAL_PHONE + MX.length && digits.startsWith(MX) -> digits.drop(MX.length)
        else -> return setOf(if (plus) "+$digits" else digits)
    }
    return setOf(local, "+$MX$local", "$MX$local")
}

private const val LOCAL_PHONE = 10
private const val MX = "52"

/** N1-c: visitas atendidas de un cliente sin app, buscadas por su teléfono (1 consulta). */
class FindWalkInVisitsUseCase(private val bookings: BookingRepository) {
    suspend operator fun invoke(tenantId: String, phone: String): BookingResult<List<Appointment>> {
        val phones = phoneVariants(phone)
        if (phones.isEmpty()) return AppResult.Success(emptyList())
        return when (val r = bookings.walkInVisits(tenantId, phones)) {
            is AppResult.Success -> AppResult.Success(r.value.sortedBy { it.startsAt })
            is AppResult.Failure -> r
        }
    }
}

/** N1-c: el dueño une esas visitas a la ficha del cliente registrado (+1 visita por cita). Devuelve cuántas unió. */
class LinkWalkInVisitsUseCase(private val bookings: BookingRepository) {
    suspend operator fun invoke(tenantId: String, uid: String, visits: List<Appointment>): BookingResult<Int> {
        var linked = 0
        for (v in visits.filter { it.tenantId == tenantId && it.clientUid == null && it.status == AppointmentStatus.COMPLETED }) {
            when (val r = bookings.linkWalkIn(v, uid) { it.afterCompleted() }) {
                is AppResult.Success -> linked++
                is AppResult.Failure -> return if (linked == 0) r else AppResult.Success(linked)
            }
        }
        return AppResult.Success(linked)
    }
}

/**
 * F7-5: buscar a un cliente que aún no está en la lista cargada: por el principio del nombre, sin acentos ni
 * mayúsculas. Con menos de 2 letras no se busca (no gasta lecturas).
 */
class SearchClientsUseCase(private val bookings: BookingRepository) {
    suspend operator fun invoke(tenantId: String, text: String): BookingResult<List<ClientRecord>> {
        val key = text.searchKey()
        if (key.length < MIN_LETTERS) return com.barberia.core.common.AppResult.Success(emptyList())
        return bookings.searchClients(tenantId, key)
    }

    private companion object {
        const val MIN_LETTERS = 2
    }
}

/** REF-1: invitaciones de la barbería (para que el dueño dé los sellos). */
class ObserveReferralsUseCase(private val bookings: BookingRepository) {
    operator fun invoke(tenantId: String): Flow<List<ClientReferral>> = bookings.observeReferrals(tenantId)
}

/** REF-1-c: el dueño da el sello al amigo y le cuenta un amigo a quien lo invitó, cuando el amigo ya fue a su primera cita. */
class GiveReferralStampUseCase(private val bookings: BookingRepository) {
    suspend operator fun invoke(tenantId: String, referral: ClientReferral, rewards: ShopRewards): BookingResult<Unit> {
        if (!rewards.enabled) return AppResult.Failure(BookingFailure.NoRewardAvailable)
        val friend = when (val r = bookings.client(tenantId, referral.friendUid)) {
            is AppResult.Success -> r.value
            is AppResult.Failure -> return r
        }
        if (!referral.readyWith(friend)) return AppResult.Failure(BookingFailure.NotYetVisited)
        return bookings.giveReferralStamp(tenantId, referral)
    }
}

/**
 * NAV-5-b: «Tus sellos» y «amigos que ya vinieron» de Premios. Dos consultas acotadas ([MAX_ROWS] visitas y las
 * invitaciones del cliente) que la pantalla pide una vez. Si fallan las invitaciones, igual se ven las visitas.
 */
class GetMyStampsUseCase(private val bookings: BookingRepository) {
    suspend operator fun invoke(
        tenantId: String,
        uid: String,
        zone: java.time.ZoneId
    ): BookingResult<com.barberia.feature.booking.domain.model.StampHistory> {
        val visits = when (val r = bookings.pastVisits(tenantId, uid, MAX_ROWS)) {
            is AppResult.Failure -> return r
            is AppResult.Success -> r.value.filter { it.clientUid == uid && it.status == AppointmentStatus.COMPLETED }
        }
        val referrals = (bookings.myReferrals(tenantId, uid) as? AppResult.Success)?.value.orEmpty().filter { it.by == uid }
        val came = referrals.filter { it.rewarded }
        val entries = visits.map { com.barberia.feature.booking.domain.model.StampEntry.Visit(it.date, it.serviceLabel) } +
            came.mapNotNull { r ->
                r.rewardedAt?.let { com.barberia.feature.booking.domain.model.StampEntry.Referral(java.time.LocalDate.ofInstant(it, zone)) }
            }
        return AppResult.Success(
            com.barberia.feature.booking.domain.model.StampHistory(
                entries.sortedByDescending { it.date }.take(MAX_ROWS),
                friendsCame = came.size,
                friendsInvited = referrals.size
            )
        )
    }

    companion object {
        const val MAX_ROWS = 10
    }
}
