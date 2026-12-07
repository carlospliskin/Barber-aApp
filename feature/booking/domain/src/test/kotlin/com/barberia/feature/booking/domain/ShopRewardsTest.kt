package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.ClientRecord
import com.barberia.feature.booking.domain.model.LoyaltyPolicy
import com.barberia.feature.booking.domain.model.ShopRewards
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.ChangeShopRewardsUseCase
import com.barberia.feature.booking.domain.usecase.RedeemRewardUseCase
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RW-1: cada dueño define su programa de lealtad: cuántas visitas y qué premio (o apagarlo). */
class ShopRewardsTest {
    private val repo = FakeBookingRepository().apply {
        barbershops["t1"] = Barbershop("t1", "Gold", ZoneId.of("America/Mexico_City"), null)
    }
    private val change = ChangeShopRewardsUseCase(repo)

    @Test fun `por defecto 10 visitas, premio corte gratis y encendido (como antes)`() {
        assertEquals(ShopRewards(enabled = true, visits = 10, reward = ""), repo.barbershops["t1"]!!.rewards)
        assertEquals(10, LoyaltyPolicy().forShop(ShopRewards.DEFAULT).visitsPerReward)
    }

    @Test fun `visitas entre 3 y 30 y premio de hasta 40 letras`() {
        assertTrue(ShopRewards(visits = 3).isValid)
        assertTrue(ShopRewards(visits = 30, reward = "x".repeat(40)).isValid)
        assertFalse(ShopRewards(visits = 2).isValid)
        assertFalse(ShopRewards(visits = 31).isValid)
        assertFalse(ShopRewards(reward = "x".repeat(41)).isValid)
    }

    @Test fun `la politica usa las visitas de la barberia`() {
        val p = LoyaltyPolicy().forShop(ShopRewards(visits = 5))
        val c = ClientRecord("cli", "Ana", completed = 12, noShows = 0, rewardsUsed = 1, penaltyUntil = null)
        assertEquals(1, c.availableRewards(p)) // ganó 2, usó 1
        assertEquals(2, c.visitsTowardNext(p))
    }

    @Test fun `si el dueno sube la meta nadie queda con premios negativos`() {
        val c = ClientRecord("cli", "Ana", completed = 12, noShows = 0, rewardsUsed = 1, penaltyUntil = null)
        assertEquals(0, c.availableRewards(LoyaltyPolicy().forShop(ShopRewards(visits = 30))))
    }

    @Test fun `el dueno cambia su programa y se guarda sin espacios de mas`() = runTest {
        assertEquals(AppResult.Success(Unit), change("t1", ShopRewards(visits = 5, reward = "  Barba gratis ")))
        assertEquals(ShopRewards(visits = 5, reward = "Barba gratis"), repo.barbershops["t1"]!!.rewards)
    }

    @Test fun `lo mismo no escribe nada`() = runTest {
        assertEquals(AppResult.Success(Unit), change("t1", ShopRewards.DEFAULT))
        assertEquals(0, repo.rewardsWrites)
    }

    @Test fun `valores fuera de rango no se guardan`() = runTest {
        assertEquals(AppResult.Failure(BookingFailure.InvalidRewards), change("t1", ShopRewards(visits = 50)))
        assertEquals(0, repo.rewardsWrites)
    }

    @Test fun `canjear usa la meta de la barberia`() = runTest {
        repo.clients["cli"] = ClientRecord("cli", "Ana", 5, 0, 0, null)
        val redeem = RedeemRewardUseCase(repo, LoyaltyPolicy())
        assertEquals(AppResult.Success(Unit), redeem("t1", "cli", ShopRewards(visits = 5)))
        assertEquals(1, repo.clients["cli"]!!.rewardsUsed)
    }

    @Test fun `con el programa apagado no se canjea`() = runTest {
        repo.clients["cli"] = ClientRecord("cli", "Ana", 10, 0, 0, null)
        val redeem = RedeemRewardUseCase(repo, LoyaltyPolicy())
        assertEquals(AppResult.Failure(BookingFailure.NoRewardAvailable), redeem("t1", "cli", ShopRewards(enabled = false)))
    }
}
