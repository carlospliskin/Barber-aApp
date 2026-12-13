package com.barberia.app.alerts

import com.barberia.core.session.StaffRole
import com.barberia.feature.auth.domain.testing.user
import com.barberia.feature.news.domain.NewsAudience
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

    @Test fun `PROX-2 el resumen de la noche solo le llega al dueño`() {
        assertEquals("t1", ownerNightTarget(user(StaffRole.OWNER).copy(staffTenantId = "t1", staffBarberId = "b1")))
        assertEquals(null, ownerNightTarget(user(StaffRole.BARBER).copy(staffTenantId = "t1", staffBarberId = "b1")))
        assertEquals(null, ownerNightTarget(null))
    }

    @Test fun `NEWS-2 el duenio sigue el tema de duenios, cliente y barbero el de clientes, sin sesion ninguno`() {
        assertEquals(NewsAudience.OWNERS, newsPushTarget(user(StaffRole.OWNER).copy(staffTenantId = "t1")))
        assertEquals(NewsAudience.CLIENTS, newsPushTarget(user(StaffRole.BARBER).copy(staffTenantId = "t1", staffBarberId = "b1")))
        assertEquals(NewsAudience.CLIENTS, newsPushTarget(user()))
        assertNull(newsPushTarget(null))
    }
}
