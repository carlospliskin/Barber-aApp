package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.ClientReferral
import com.barberia.feature.booking.domain.model.StampEntry
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.GetMyStampsUseCase
import com.barberia.feature.catalog.domain.model.Money
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** NAV-5-b: «Tus sellos» y «amigos que ya vinieron» en Premios: dos consultas acotadas, una vez. */
class StampHistoryTest {
    private val zone = ZoneId.of("America/Mexico_City")
    private val repo = FakeBookingRepository()
    private val get = GetMyStampsUseCase(repo)

    private fun visit(id: String, day: LocalDate, client: String = "ana", status: AppointmentStatus = AppointmentStatus.COMPLETED) =
        Appointment(
            id, "t1", client, "Ana", "b1", "Luis", "s1", "Fade", Money(15_000), day, 600, 630, status,
            day.atStartOfDay(zone).plusHours(10).toInstant()
        )

    @Test fun `junta visitas atendidas y amigos que ya vinieron, lo mas nuevo arriba`() = runTest {
        repo.seed(visit("a1", LocalDate.of(2026, 11, 28)), visit("a2", LocalDate.of(2026, 12, 12)))
        repo.referrals.value = listOf(
            ClientReferral(
                "diego",
                "ana",
                rewarded = true,
                rewardedAt = LocalDate.of(2026, 11, 20).atStartOfDay(zone).plusHours(12).toInstant()
            ),
            ClientReferral("eva", "ana") // invitada que todavía no va: no es sello
        )
        val h = (get("t1", "ana", zone) as AppResult.Success).value
        assertEquals(
            listOf(
                StampEntry.Visit(LocalDate.of(2026, 12, 12), "Fade"),
                StampEntry.Visit(LocalDate.of(2026, 11, 28), "Fade"),
                StampEntry.Referral(LocalDate.of(2026, 11, 20))
            ),
            h.entries
        )
        assertEquals(1, h.friendsCame)
        assertEquals(2, h.friendsInvited)
    }

    @Test fun `solo las atendidas de este cliente`() = runTest {
        repo.seed(
            visit("a1", LocalDate.of(2026, 12, 1)),
            visit("a2", LocalDate.of(2026, 12, 2), status = AppointmentStatus.NO_SHOW),
            visit("a3", LocalDate.of(2026, 12, 3), status = AppointmentStatus.BOOKED),
            visit("a4", LocalDate.of(2026, 12, 4), client = "otro")
        )
        val h = (get("t1", "ana", zone) as AppResult.Success).value
        assertEquals(listOf(StampEntry.Visit(LocalDate.of(2026, 12, 1), "Fade")), h.entries)
    }

    @Test fun `a lo mas diez renglones`() = runTest {
        repo.seed(*(1..15).map { visit("a$it", LocalDate.of(2026, 11, it)) }.toTypedArray())
        val h = (get("t1", "ana", zone) as AppResult.Success).value
        assertEquals(GetMyStampsUseCase.MAX_ROWS, h.entries.size)
        assertEquals(StampEntry.Visit(LocalDate.of(2026, 11, 15), "Fade"), h.entries.first())
    }

    @Test fun `si fallan los amigos igual se ven las visitas`() = runTest {
        repo.seed(visit("a1", LocalDate.of(2026, 12, 1)))
        repo.referralsFailure = BookingFailure.Unknown()
        val h = (get("t1", "ana", zone) as AppResult.Success).value
        assertEquals(1, h.entries.size)
        assertEquals(0, h.friendsCame)
    }

    @Test fun `si fallan las visitas es falla`() = runTest {
        repo.failure = BookingFailure.Unknown()
        assertTrue(get("t1", "ana", zone) is AppResult.Failure)
    }
}
