package com.barberia.feature.booking.presentation.client

import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.presentation.common.cutIcon
import com.barberia.feature.catalog.domain.model.Haircuts
import com.barberia.feature.catalog.domain.model.Money
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** ICO-1: la tarjeta de la cita lleva dibujo aunque el cliente no haya elegido estilo (antes «Corte clásico» iba sin nada). */
class CutIconTest {
    private fun appt(service: String, style: String? = null) = Appointment(
        "a1", "t1", "cli", "Ana", "b1", "Luis", "s1", service, Money(15_000), LocalDate.of(2026, 12, 12), 600, 630,
        AppointmentStatus.BOOKED, Instant.EPOCH, style = style
    )

    @Test fun `con estilo elegido, el del estilo`() = assertEquals("low_fade", appt("Corte", "Low Fade").cutIcon()?.id)

    @Test fun `sin estilo, el de la familia que dice el servicio`() {
        assertEquals(Haircuts.cutsOf(Haircuts.categories.first { it.id == "clasicos" }).first().id, appt("Corte clásico").cutIcon()?.id)
        assertEquals("low_fade", appt("Corte fade").cutIcon()?.id)
    }

    @Test fun `sin familia en el nombre, el primero que ofrece el servicio`() {
        assertEquals(Haircuts.cutsOf(Haircuts.categoriesFor("Corte").first()).first().id, appt("Corte").cutIcon()?.id)
        assertEquals(Haircuts.cutsOf(Haircuts.categoriesFor("Barba").first()).first().id, appt("Barba").cutIcon()?.id)
    }

    @Test fun `lo que no es corte ni barba va sin dibujo`() = assertNull(appt("Mascarilla").cutIcon())
}
