package com.barberia.core.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * OEM-1: Xiaomi, Honor, Huawei, Oppo y parecidas cierran las apps en segundo plano y los avisos no llegan. El renglón
 * «¿No te llegan los avisos?» sale solo en esas marcas y mientras la app siga con restricción de batería.
 */
class BatteryHelpTest {
    @Test fun `sale en las marcas que cierran apps mientras haya restriccion`() {
        listOf("Xiaomi", "Redmi", "POCO", "HONOR", "HUAWEI", "OPPO", "realme", "vivo", "OnePlus").forEach {
            assertTrue(it, BatteryHelp.shouldShow(it, ignoringOptimizations = false))
        }
    }

    @Test fun `no sale si ya esta sin restricciones ni en otras marcas`() {
        assertFalse(BatteryHelp.shouldShow("Xiaomi", ignoringOptimizations = true))
        assertFalse(BatteryHelp.shouldShow("samsung", ignoringOptimizations = false))
        assertFalse(BatteryHelp.shouldShow("Google", ignoringOptimizations = false))
        assertFalse(BatteryHelp.shouldShow("", ignoringOptimizations = false))
    }

    @Test fun `el nombre de la marca para el texto`() {
        assertEquals("Xiaomi", BatteryHelp.brand("xiaomi"))
        assertEquals("Honor", BatteryHelp.brand("HONOR"))
        assertEquals("OnePlus", BatteryHelp.brand("OnePlus"))
    }
}
