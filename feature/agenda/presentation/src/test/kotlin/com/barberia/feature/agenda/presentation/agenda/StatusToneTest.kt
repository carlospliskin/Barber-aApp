package com.barberia.feature.agenda.presentation.agenda

import com.barberia.core.designsystem.component.StatusTone
import com.barberia.feature.booking.domain.model.AppointmentStatus
import org.junit.Assert.assertEquals
import org.junit.Test

/** DS-3: la pastilla de la tarjeta y la fila de la tableta usan el mismo color por estado. */
class StatusToneTest {
    @Test fun `cada estado tiene su color`() {
        assertEquals(StatusTone.OK, statusTone(AppointmentStatus.COMPLETED))
        assertEquals(StatusTone.ACCENT, statusTone(AppointmentStatus.PENDING))
        assertEquals(StatusTone.DANGER, statusTone(AppointmentStatus.NO_SHOW))
        assertEquals(StatusTone.NEUTRAL, statusTone(AppointmentStatus.BOOKED))
        assertEquals(StatusTone.NEUTRAL, statusTone(AppointmentStatus.CANCELLED))
    }
}
