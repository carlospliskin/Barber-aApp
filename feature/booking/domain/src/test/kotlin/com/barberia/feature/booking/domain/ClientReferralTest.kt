package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.ClientRecord
import com.barberia.feature.booking.domain.model.ClientReferral
import com.barberia.feature.booking.domain.model.LoyaltyPolicy
import com.barberia.feature.booking.domain.model.ShopRewards
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.testing.FakeJoinedStore
import com.barberia.feature.booking.domain.usecase.GiveReferralStampUseCase
import com.barberia.feature.booking.domain.usecase.JoinBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.ShareCodes
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** REF-1: cliente→cliente. El amigo nuevo anota quién lo invitó; el dueño da un sello a cada uno tras su primera cita. */
class ClientReferralTest {
    private val repo = FakeBookingRepository().apply {
        barbershops["t1"] = Barbershop("t1", "Gold", ZoneId.of("America/Mexico_City"), null)
        shareCodes["ABC234"] = "t1"
    }

    private fun client(uid: String, completed: Int, bonus: Int = 0) = ClientRecord(uid, uid, completed, 0, 0, null, bonus = bonus)

    @Test fun `el sello extra cuenta para el premio`() {
        val p = LoyaltyPolicy(visitsPerReward = 10)
        assertEquals(1, client("a", 9, bonus = 1).availableRewards(p))
        assertEquals(0, client("a", 9).availableRewards(p))
        assertEquals(1, client("a", 0, bonus = 1).visitsTowardNext(p))
    }

    @Test fun `REF-1-c cada 3 amigos que vinieron, un premio mas (aparte de los sellos)`() {
        val p = LoyaltyPolicy(visitsPerReward = 10)
        assertEquals(0, ClientRecord("a", "a", 4, 0, 0, null, referred = 2).availableRewards(p))
        assertEquals(1, ClientRecord("a", "a", 4, 0, 0, null, referred = 3).availableRewards(p))
        assertEquals(2, ClientRecord("a", "a", 10, 0, 0, null, referred = 5).availableRewards(p))
        assertEquals(1, ClientRecord("a", "a", 10, 0, 1, null, referred = 5).availableRewards(p))
        assertEquals(4, ClientRecord("a", "a", 4, 0, 0, null, referred = 3).visitsTowardNext(p)) // los amigos no son sellos
        assertEquals(2, ClientRecord("a", "a", 0, 0, 0, null, referred = 5).friendsTowardNext)
        assertEquals(3, ClientReferral.FRIENDS_PER_REWARD)
    }

    @Test fun `el enlace de invitacion lleva el codigo y quien invita`() {
        val link = ShareCodes.inviteLink("ABC234", "cli")
        assertEquals("ABC234", ShareCodes.fromScan(link))
        assertEquals("cli", ShareCodes.referrerFrom(link))
        assertNull(ShareCodes.referrerFrom(ShareCodes.link("ABC234")))
        assertEquals("cli", ShareCodes.referrerFrom("barberia://unirse?c=ABC234&r=cli"))
    }

    @Test fun `al unirse con invitacion se anota, pero no si se invita a si mismo`() = runBlocking {
        val join = JoinBarbershopUseCase(repo, FakeJoinedStore())
        join("ABC234", "eva", referredBy = "cli")
        assertEquals(listOf(Triple("t1", "eva", "cli")), repo.referralsRecorded)
        join("ABC234", "eva", referredBy = "eva")
        join("ABC234", "ana")
        assertEquals(1, repo.referralsRecorded.size)
    }

    @Test fun `el duenio da un sello a cada uno solo cuando el amigo ya fue`() = runBlocking {
        val give = GiveReferralStampUseCase(repo)
        repo.clients["cli"] = client("cli", 4)
        repo.clients["eva"] = client("eva", 0)
        val r = ClientReferral("eva", by = "cli")
        assertEquals(AppResult.Failure(BookingFailure.NotYetVisited), give("t1", r, ShopRewards.DEFAULT))
        repo.clients["eva"] = client("eva", 1)
        assertEquals(AppResult.Success(Unit), give("t1", r, ShopRewards.DEFAULT))
        assertEquals(1, repo.clients.getValue("eva").bonus)
        assertEquals(1, repo.clients.getValue("cli").bonus)
        assertEquals(AppResult.Failure(BookingFailure.NoRewardAvailable), give("t1", r, ShopRewards.DEFAULT.copy(enabled = false)))
    }

    @Test fun `pendiente es la invitacion sin sello todavia y se sabe si el amigo ya fue`() {
        val r = ClientReferral("eva", "cli")
        assertEquals(false, r.readyWith(client("eva", 0)))
        assertEquals(true, r.readyWith(client("eva", 1)))
        assertEquals(false, r.copy(rewarded = true).readyWith(client("eva", 1)))
        assertEquals(false, r.readyWith(null))
    }
}
