package com.barberia.feature.license.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** LIC-3: el contacto del proveedor (CEO) que ven los dueños en los avisos de licencia. */
class VendorContactTest {
    @Test fun `normaliza el WhatsApp a solo digitos y agrega 52 a un numero de 10`() {
        val c = VendorContact(" Carlos ", "55 1234-5678").normalized()
        assertEquals("Carlos", c.name)
        assertEquals("525512345678", c.whatsapp)
    }

    @Test fun `es valido con nombre corto y de 12 a 15 digitos`() {
        assertTrue(VendorContact("Carlos", "525512345678").isValid)
        assertFalse(VendorContact("", "525512345678").isValid)
        assertFalse(VendorContact("Carlos", "12345").isValid)
        assertFalse(VendorContact("x".repeat(41), "525512345678").isValid)
    }

    @Test fun `arma el enlace de WhatsApp con el mensaje`() {
        assertEquals(
            "https://wa.me/525512345678?text=Hola%2C+quiero+activar",
            VendorContact("Carlos", "525512345678").whatsappLink("Hola, quiero activar")
        )
    }

    @Test fun `PLN-2 el documento lleva solo nombre y WhatsApp, sin datos de pago`() {
        val c = VendorContact("Carlos", "525512345678")
        assertEquals(setOf("name", "whatsapp"), c.toMap().keys)
        // Un documento viejo con banco, CLABE o precios se lee igual y esos datos se descartan.
        val old = mapOf(
            "name" to "Carlos",
            "whatsapp" to "525512345678",
            "clabe" to "012180001234567890",
            "prices" to mapOf("BASIC_YEAR" to 1200L)
        )
        assertEquals(c, VendorContact.fromMap(old))
    }
}
