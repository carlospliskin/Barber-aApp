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

    private val full = VendorContact(
        "Carlos",
        "525512345678",
        bank = "BBVA",
        holder = "Carlos P.",
        clabe = "012 180 0012 3456 7890",
        prices = mapOf(PlanOffer(LicensePlan.BASIC, LicenseTerm.YEAR) to 1200, PlanOffer(LicensePlan.PRO, LicenseTerm.LIFETIME) to 6000)
    )

    @Test fun `PL-1 la CLABE se guarda en 18 digitos y es opcional`() {
        assertEquals("012180001234567890", full.normalized().clabe)
        assertTrue(full.normalized().isValid)
        assertTrue(VendorContact("Carlos", "525512345678").isValid)
        assertFalse(full.copy(clabe = "123").normalized().isValid)
        assertTrue(full.normalized().canReceiveTransfer)
        assertFalse(VendorContact("Carlos", "525512345678").canReceiveTransfer)
    }

    @Test fun `PL-1 precios de 0 a un millon de pesos`() {
        assertFalse(full.copy(prices = mapOf(PlanOffer(LicensePlan.BASIC, LicenseTerm.YEAR) to -1)).isValid)
        assertFalse(full.copy(prices = mapOf(PlanOffer(LicensePlan.TRIAL, LicenseTerm.YEAR) to 10)).normalized().isValid)
    }

    @Test fun `PL-1 ida y vuelta al documento sin perder nada`() {
        val n = full.normalized()
        assertEquals(n, VendorContact.fromMap(n.toMap()))
        assertEquals(mapOf("BASIC_YEAR" to 1200L, "PRO_LIFETIME" to 6000L), n.toMap()["prices"])
        assertEquals(
            VendorContact("Carlos", "525512345678"),
            VendorContact.fromMap(mapOf("name" to "Carlos", "whatsapp" to "525512345678"))
        )
    }
}
