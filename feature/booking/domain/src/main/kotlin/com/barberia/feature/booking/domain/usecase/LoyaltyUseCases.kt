package com.barberia.feature.booking.domain.usecase

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.BookingResult
import com.barberia.feature.booking.domain.model.ClientRecord
import com.barberia.feature.booking.domain.model.ClientTrust
import com.barberia.feature.booking.domain.model.LoyaltyPolicy
import com.barberia.feature.booking.domain.model.ShopRewards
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
