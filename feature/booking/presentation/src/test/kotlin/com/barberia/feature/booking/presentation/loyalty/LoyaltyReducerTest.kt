package com.barberia.feature.booking.presentation.loyalty

import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.ClientRecord
import com.barberia.feature.booking.domain.model.LoyaltyPolicy
import com.barberia.feature.booking.domain.model.ShopRewards
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** NAV-5: lo que muestra «Premios» sale de la misma ficha que ya se lee (sin lecturas nuevas). */
class LoyaltyReducerTest {
    private val now = Instant.parse("2026-12-12T18:00:00Z")
    private val policy = LoyaltyPolicy()
    private fun shop(rewards: ShopRewards = ShopRewards.DEFAULT) =
        Barbershop("t1", "Barbería Centro", ZoneId.of("America/Mexico_City"), "ABC123", rewards = rewards)

    private fun record(completed: Int, used: Int = 0, bonus: Int = 0) = ClientRecord("u1", "Ana", completed, 0, used, null, bonus = bonus)

    @Test fun `sin ficha todo en cero pero cargado y con el nombre de la barberia`() {
        val s = LoyaltyState().reduce(null, shop(), "u1", policy, now)
        assertTrue(s.loaded)
        assertEquals("Barbería Centro", s.shopName)
        assertEquals(0, s.visitsTowardNext)
        assertEquals(0, s.totalVisits)
        assertEquals(0, s.rewardsUsed)
        assertEquals(10, s.visitsLeft)
        assertNull(s.inviteLink) // REF-1: quien invita ya debe tener ficha
    }

    @Test fun `siete de diez le faltan tres`() {
        val s = LoyaltyState().reduce(record(7), shop(), "u1", policy, now)
        assertEquals(7, s.visitsTowardNext)
        assertEquals(3, s.visitsLeft)
        assertEquals(0, s.rewardsAvailable)
        assertEquals(7, s.totalVisits)
    }

    @Test fun `cuenta visitas, sellos extra y premios canjeados`() {
        val s = LoyaltyState().reduce(record(completed = 23, used = 1, bonus = 2), shop(), "u1", policy, now)
        assertEquals(5, s.visitsTowardNext) // 25 sellos
        assertEquals(1, s.rewardsAvailable) // 2 ganados, 1 canjeado
        assertEquals(1, s.rewardsUsed)
        assertEquals(23, s.totalVisits)
        assertEquals(2, s.bonusStamps)
        assertNotNull(s.inviteLink)
    }

    @Test fun `REF-1-c amigos que vinieron y cuantos faltan para el corte gratis`() {
        val r = ClientRecord("u1", "Ana", 4, 0, 0, null, referred = 4)
        val s = LoyaltyState().reduce(r, shop(), "u1", policy, now)
        assertEquals(4, s.friendsReferred)
        assertEquals(2, s.friendsLeft) // 4 vinieron: 1 corte ganado, faltan 2 para el siguiente
        assertEquals(1, s.rewardsAvailable)
        assertEquals(3, LoyaltyState().reduce(record(4), shop(), "u1", policy, now).friendsLeft)
    }

    @Test fun `la meta es la de la barberia`() {
        val s = LoyaltyState().reduce(record(4), shop(ShopRewards(visits = 5, reward = "Barba gratis")), "u1", policy, now)
        assertEquals(5, s.visitsPerReward)
        assertEquals(1, s.visitsLeft)
        assertEquals("Barba gratis", s.reward)
    }

    @Test fun `con premios apagados no hay premios por pedir ni invitacion`() {
        val s = LoyaltyState().reduce(record(20), shop(ShopRewards(enabled = false)), "u1", policy, now)
        assertFalse(s.rewardsEnabled)
        assertEquals(0, s.rewardsAvailable)
        assertNull(s.inviteLink)
    }

    @Test fun `sin barberia queda cargado y vacio`() {
        val s = LoyaltyState(totalVisits = 9).reduce(null, null, null, policy, now)
        assertTrue(s.loaded)
        assertEquals(0, s.totalVisits)
        assertEquals("", s.shopName)
    }
}
