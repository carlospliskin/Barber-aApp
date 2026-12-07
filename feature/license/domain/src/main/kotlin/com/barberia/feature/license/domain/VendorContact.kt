package com.barberia.feature.license.domain

import java.net.URLEncoder

/**
 * LIC-3: a quién escribe el dueño para activar o renovar su plan. Vive en `config/vendor` (lo lee cualquier usuario
 * con sesión, solo el proveedor lo cambia). [whatsapp] son solo dígitos con lada de país (52 para México).
 */
data class VendorContact(val name: String, val whatsapp: String) {
    val isValid: Boolean
        get() = name.isNotBlank() && name.length <= MAX_NAME && whatsapp.length in MIN_DIGITS..MAX_DIGITS && whatsapp.all { it.isDigit() }

    fun normalized(): VendorContact {
        val digits = whatsapp.filter { it.isDigit() }
        return VendorContact(name.trim(), if (digits.length == LOCAL_DIGITS) "$MEXICO$digits" else digits)
    }

    fun whatsappLink(message: String): String = "https://wa.me/$whatsapp?text=${URLEncoder.encode(message, Charsets.UTF_8)}"

    companion object {
        const val MAX_NAME = 40
        const val MIN_DIGITS = 12
        const val MAX_DIGITS = 15
        private const val LOCAL_DIGITS = 10
        private const val MEXICO = "52"
    }
}
