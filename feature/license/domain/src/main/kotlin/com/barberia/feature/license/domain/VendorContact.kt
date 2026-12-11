package com.barberia.feature.license.domain

import java.net.URLEncoder

/**
 * LIC-3: a quién escribe el dueño cuando necesita ayuda ("Hablar con soporte"). Vive en `config/vendor` (lo lee
 * cualquier usuario con sesión, solo el proveedor lo cambia). [whatsapp] son solo dígitos con lada de país (52 para México).
 *
 * PLN-2: aquí no van precios, banco ni CLABE. Si la app muestra cómo pagar por fuera, Google Play exige su propio cobro
 * (y su comisión). Los datos para pagar se dan por WhatsApp y en el sitio web.
 */
data class VendorContact(val name: String, val whatsapp: String) {
    val isValid: Boolean
        get() = name.isNotBlank() && name.length <= MAX_NAME && whatsapp.length in MIN_DIGITS..MAX_DIGITS && whatsapp.all { it.isDigit() }

    fun normalized(): VendorContact {
        val digits = whatsapp.filter { it.isDigit() }
        return copy(name = name.trim(), whatsapp = if (digits.length == LOCAL_DIGITS) "$MEXICO$digits" else digits)
    }

    fun whatsappLink(message: String): String = "https://wa.me/$whatsapp?text=${URLEncoder.encode(message, Charsets.UTF_8)}"

    /** El documento `config/vendor` (sin `updatedAt`, que pone quien guarda). */
    fun toMap(): Map<String, Any> = mapOf("name" to name, "whatsapp" to whatsapp)

    companion object {
        /**
         * SOP-2: soporte de la app cuando `config/vendor` todavía no tiene WhatsApp (o no se pudo leer). Solo un
         * chat de WhatsApp (`wa.me`): sin precios ni datos de pago, así Google Play no exige su cobro (PLN-2).
         */
        val SUPPORT = VendorContact("Soporte", "525654538199")

        const val MAX_NAME = 40
        const val MIN_DIGITS = 12
        const val MAX_DIGITS = 15
        private const val LOCAL_DIGITS = 10
        private const val MEXICO = "52"

        /** Un documento viejo (PL-1) puede traer banco, CLABE o precios: se ignoran. */
        fun fromMap(m: Map<String, Any?>): VendorContact = VendorContact(
            name = m["name"] as? String ?: "",
            whatsapp = m["whatsapp"] as? String ?: ""
        )
    }
}
