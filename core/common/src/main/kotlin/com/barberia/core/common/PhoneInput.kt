package com.barberia.core.common

/** WI-4: los teléfonos se escriben a 10 dígitos (México, sin lada internacional). */
object PhoneInput {
    const val MAX_DIGITS = 10

    fun clean(raw: String): String = raw.filter(Char::isDigit).take(MAX_DIGITS)
}
