package com.barberia.feature.booking.domain

import com.barberia.feature.booking.domain.usecase.ShareCodes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Q-R: el QR de la barbería lleva un enlace con el código; al escanearlo se recupera el código. */
class ShareLinkTest {
    @Test fun `el enlace lleva el codigo`() =
        assertEquals("https://carlospliskin.github.io/Barber-aApp/unirse.html?c=8JPS84", ShareCodes.link("8JPS84"))

    @Test fun `del enlace del QR sale el codigo`() = assertEquals("8JPS84", ShareCodes.fromScan(ShareCodes.link("8JPS84")))

    @Test fun `tambien vale el enlace que abre la app desde la pagina`() =
        assertEquals("8JPS84", ShareCodes.fromScan("barberia://unirse?c=8jps84"))

    @Test fun `un codigo suelto (impreso o copiado) tambien vale`() = assertEquals("8JPS84", ShareCodes.fromScan(" 8jps-84 "))

    @Test fun `un QR de otra cosa no es un codigo`() {
        assertNull(ShareCodes.fromScan("https://example.com/?c=8JPS84"))
        assertNull(ShareCodes.fromScan("WIFI:S:casa;T:WPA;P:12345678;;"))
        assertNull(ShareCodes.fromScan("https://carlospliskin.github.io/Barber-aApp/unirse.html?c=IIIIII"))
        assertNull(ShareCodes.fromScan(""))
    }
}
