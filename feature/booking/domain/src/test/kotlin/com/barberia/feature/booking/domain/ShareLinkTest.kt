package com.barberia.feature.booking.domain

import com.barberia.feature.booking.domain.usecase.ShareCodes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Q-R: el QR de la barbería lleva un enlace con el código; al escanearlo se recupera el código. */
class ShareLinkTest {
    @Test fun `el enlace lleva el codigo`() =
        assertEquals("https://carlospliskin.github.io/medikapp-descargas/barberia/unirse.html?c=8JPS84", ShareCodes.link("8JPS84"))

    @Test fun `del enlace del QR sale el codigo`() = assertEquals("8JPS84", ShareCodes.fromScan(ShareCodes.link("8JPS84")))

    // PLAY-1: las páginas viven en el sitio de Ordo; la dirección vieja de Barber-aApp nunca se publicó.
    @Test fun `la direccion vieja de Barber-aApp ya no es un codigo`() =
        assertNull(ShareCodes.fromScan("https://carlospliskin.github.io/Barber-aApp/unirse.html?c=8JPS84"))

    @Test fun `tambien vale el enlace que abre la app desde la pagina`() =
        assertEquals("8JPS84", ShareCodes.fromScan("barberia://unirse?c=8jps84"))

    @Test fun `un codigo suelto (impreso o copiado) tambien vale`() = assertEquals("8JPS84", ShareCodes.fromScan(" 8jps-84 "))

    @Test fun `un QR de otra cosa no es un codigo`() {
        assertNull(ShareCodes.fromScan("https://example.com/?c=8JPS84"))
        assertNull(ShareCodes.fromScan("WIFI:S:casa;T:WPA;P:12345678;;"))
        assertNull(ShareCodes.fromScan("https://carlospliskin.github.io/medikapp-descargas/barberia/unirse.html?c=IIIIII"))
        assertNull(ShareCodes.fromScan(""))
    }

    // R-12: unirse.html manda a Play con referrer=c%3DCODIGO; Play lo entrega ya decodificado ("c=CODIGO").
    @Test fun `R-12 el referrer de Play trae el codigo`() {
        assertEquals("8JPS84", ShareCodes.fromReferrer("c=8jps84"))
        assertEquals("8JPS84", ShareCodes.fromReferrer("utm_source=x&c=8JPS84&utm_medium=y"))
        assertEquals("8JPS84", ShareCodes.fromReferrer("c%3D8JPS84")) // por si llega sin decodificar
    }

    @Test fun `R-12 una instalacion organica no trae codigo`() {
        assertNull(ShareCodes.fromReferrer("utm_source=google-play&utm_medium=organic"))
        assertNull(ShareCodes.fromReferrer(""))
        assertNull(ShareCodes.fromReferrer("c=IIIIII"))
    }
}
