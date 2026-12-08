package com.barberia.app.alerts

import com.barberia.feature.auth.domain.model.StaffRole
import com.barberia.feature.auth.domain.testing.user
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** NT-1: a quién se le revisan citas nuevas. */
class StaffAlertTargetTest {
    @Test fun `NT-1 el duenio revisa toda la barberia`() =
        assertEquals(AlertTarget("t1", null), staffAlertTarget(user(StaffRole.OWNER).copy(staffTenantId = "t1", staffBarberId = "b1")))

    @Test fun `NT-1 el barbero solo lo suyo`() =
        assertEquals(AlertTarget("t1", "b1"), staffAlertTarget(user(StaffRole.BARBER).copy(staffTenantId = "t1", staffBarberId = "b1")))

    @Test fun `NT-1 un cliente o sin sesion no revisa nada`() {
        assertNull(staffAlertTarget(user()))
        assertNull(staffAlertTarget(null))
        assertNull(staffAlertTarget(user(StaffRole.BARBER).copy(staffTenantId = "t1", staffBarberId = null)))
    }
}
