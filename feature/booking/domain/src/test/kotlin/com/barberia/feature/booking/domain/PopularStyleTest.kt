package com.barberia.feature.booking.domain

import com.barberia.core.common.AppResult
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.LastVisit
import com.barberia.feature.booking.domain.model.MonthSales
import com.barberia.feature.booking.domain.model.MonthSales.Companion.plus
import com.barberia.feature.booking.domain.model.PopularStyle
import com.barberia.feature.booking.domain.model.Revisit
import com.barberia.feature.booking.domain.model.salesDelta
import com.barberia.feature.booking.domain.testing.FakeBookingRepository
import com.barberia.feature.booking.domain.usecase.PublishPopularStyleUseCase
import com.barberia.feature.catalog.domain.model.Money
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** SUG-1-b: el estilo más pedido de la barbería, para quien nunca ha ido. */
class PopularStyleTest {
    private val day = LocalDate.of(2026, 12, 9)
    private val zone = ZoneId.of("America/Mexico_City")

    private fun appt(style: String?, service: String = "s1", status: AppointmentStatus = AppointmentStatus.BOOKED) = Appointment(
        "a1", "t1", "cli", "Ana", "b1", "Luis", service, "Corte", Money(15_000), day, 600, 630, status,
        Instant.parse("2026-12-09T16:00:00Z"), style = style
    )

    @Test fun `al atender se cuenta el estilo por servicio y al deshacer se resta`() {
        assertEquals("Mid fade", salesDelta(appt("Mid fade"), AppointmentStatus.COMPLETED)?.style)
        var m = MonthSales.EMPTY
        repeat(2) { m = m.plus(salesDelta(appt("Mid fade"), AppointmentStatus.COMPLETED)!!) }
        m = m.plus(salesDelta(appt("Buzz cut", "s2"), AppointmentStatus.COMPLETED)!!)
        m = m.plus(salesDelta(appt(null), AppointmentStatus.COMPLETED)!!)
        assertEquals(mapOf("s1" to mapOf("Mid fade" to 2), "s2" to mapOf("Buzz cut" to 1)), m.styles)
        assertEquals(PopularStyle("s1", "Mid fade"), m.topStyle)
        m = m.plus(salesDelta(appt("Mid fade", status = AppointmentStatus.COMPLETED), AppointmentStatus.BOOKED)!!)
        assertEquals(mapOf("Mid fade" to 1), m.styles["s1"])
    }

    @Test fun `sin estilos atendidos no hay mas pedido y el empate es estable`() {
        assertNull(MonthSales.EMPTY.topStyle)
        val tie = MonthSales.EMPTY.copy(styles = mapOf("s1" to mapOf("Mid fade" to 1, "Buzz cut" to 1)))
        assertEquals(PopularStyle("s1", "Buzz cut"), tie.topStyle)
    }

    @Test fun `el duenio lo publica solo si cambio`() = runBlocking {
        val bookings = FakeBookingRepository()
        val shop = Barbershop("t1", "Gold", zone, null)
        bookings.barbershops["t1"] = shop
        val publish = PublishPopularStyleUseCase(bookings)
        val sales = MonthSales.EMPTY.copy(styles = mapOf("s1" to mapOf("Mid fade" to 3)))
        assertEquals(AppResult.Success(Unit), publish(shop, MonthSales.EMPTY))
        assertEquals(0, bookings.popularWrites)
        assertEquals(AppResult.Success(Unit), publish(shop, sales))
        assertEquals(PopularStyle("s1", "Mid fade"), bookings.barbershops.getValue("t1").popular)
        publish(bookings.barbershops.getValue("t1"), sales)
        assertEquals(1, bookings.popularWrites)
    }

    @Test fun `se sugiere solo a quien nunca ha ido y no tiene cita`() {
        val popular = PopularStyle("s1", "Mid fade")
        val last = LastVisit("a0", "s1", "Corte", null, "b1", "Luis", day.minusDays(30))
        assertEquals(popular, Revisit.popular(popular, null, visitKnown = true, emptyList()))
        assertNull(Revisit.popular(popular, null, visitKnown = false, emptyList())) // aún no se sabe
        assertNull(Revisit.popular(popular, last, visitKnown = true, emptyList())) // ya fue: SUG-1
        assertNull(Revisit.popular(popular, null, visitKnown = true, listOf(appt(null)))) // ya tiene cita
        assertNull(Revisit.popular(null, null, visitKnown = true, emptyList()))
    }
}
