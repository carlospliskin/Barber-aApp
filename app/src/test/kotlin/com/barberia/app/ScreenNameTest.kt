package com.barberia.app

import com.barberia.app.telemetry.screenName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** AN-1: la pantalla vista se registra con un nombre corto, sin argumentos (que podrían traer ids). */
class ScreenNameTest {
    @Test fun `quita paquete, argumentos y el sufijo Dest`() {
        assertEquals("Home", screenName("com.barberia.app.navigation.HomeDest/{mode}"))
        assertEquals("Booking", screenName("com.barberia.app.navigation.BookingDest?serviceId={serviceId}&style={style}"))
        assertEquals("Sales", screenName("com.barberia.app.navigation.SalesDest"))
        assertNull(screenName(null))
    }
}
