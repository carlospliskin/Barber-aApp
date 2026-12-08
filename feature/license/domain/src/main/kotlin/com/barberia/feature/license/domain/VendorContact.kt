package com.barberia.feature.license.domain

import java.net.URLEncoder

/** PL-1: un plan a la venta: Básico o Pro, anual o de por vida. */
data class PlanOffer(val plan: LicensePlan, val term: LicenseTerm) {
    val key: String get() = "${plan.name}_${term.name}"

    companion object {
        /** Lo que se vende, en el orden en que se muestra. */
        val ALL: List<PlanOffer> = listOf(LicensePlan.BASIC, LicensePlan.PRO).flatMap { p -> LicenseTerm.entries.map { PlanOffer(p, it) } }

        fun of(key: String): PlanOffer? = ALL.firstOrNull { it.key == key }
    }
}

/**
 * LIC-3: a quién escribe el dueño para activar o renovar su plan. Vive en `config/vendor` (lo lee cualquier usuario
 * con sesión, solo el proveedor lo cambia). [whatsapp] son solo dígitos con lada de país (52 para México).
 * PL-1: datos para transferir ([bank], [holder], [clabe] de 18 dígitos; opcionales) y precios en pesos por plan.
 */
data class VendorContact(
    val name: String,
    val whatsapp: String,
    val bank: String = "",
    val holder: String = "",
    val clabe: String = "",
    val prices: Map<PlanOffer, Int> = emptyMap()
) {
    val isValid: Boolean
        get() = name.isNotBlank() && name.length <= MAX_NAME && whatsapp.length in MIN_DIGITS..MAX_DIGITS && whatsapp.all {
            it.isDigit()
        } &&
            bank.length <= MAX_NAME && holder.length <= MAX_HOLDER &&
            (clabe.isEmpty() || (clabe.length == CLABE_DIGITS && clabe.all { it.isDigit() })) &&
            prices.keys.all { it in PlanOffer.ALL } && prices.values.all { it in 0..MAX_PRICE }

    /** PL-1: hay a dónde transferir. */
    val canReceiveTransfer: Boolean get() = clabe.length == CLABE_DIGITS && bank.isNotBlank() && holder.isNotBlank()

    fun normalized(): VendorContact {
        val digits = whatsapp.filter { it.isDigit() }
        return copy(
            name = name.trim(),
            whatsapp = if (digits.length == LOCAL_DIGITS) "$MEXICO$digits" else digits,
            bank = bank.trim(),
            holder = holder.trim(),
            clabe = clabe.filter { it.isDigit() }
        )
    }

    fun whatsappLink(message: String): String = "https://wa.me/$whatsapp?text=${URLEncoder.encode(message, Charsets.UTF_8)}"

    /** PL-1: el documento `config/vendor` (sin `updatedAt`, que pone quien guarda). */
    fun toMap(): Map<String, Any> = buildMap {
        put("name", name)
        put("whatsapp", whatsapp)
        if (bank.isNotEmpty()) put("bank", bank)
        if (holder.isNotEmpty()) put("holder", holder)
        if (clabe.isNotEmpty()) put("clabe", clabe)
        if (prices.isNotEmpty()) put("prices", prices.entries.associate { (k, v) -> k.key to v.toLong() })
    }

    companion object {
        const val MAX_NAME = 40
        const val MAX_HOLDER = 60
        const val MIN_DIGITS = 12
        const val MAX_DIGITS = 15
        const val CLABE_DIGITS = 18
        const val MAX_PRICE = 1_000_000
        private const val LOCAL_DIGITS = 10
        private const val MEXICO = "52"

        fun fromMap(m: Map<String, Any?>): VendorContact = VendorContact(
            name = m["name"] as? String ?: "",
            whatsapp = m["whatsapp"] as? String ?: "",
            bank = m["bank"] as? String ?: "",
            holder = m["holder"] as? String ?: "",
            clabe = m["clabe"] as? String ?: "",
            prices = (m["prices"] as? Map<*, *>).orEmpty().mapNotNull { (k, v) ->
                val offer = (k as? String)?.let(PlanOffer::of)
                val pesos = (v as? Number)?.toInt()
                if (offer != null && pesos != null) offer to pesos else null
            }.toMap()
        )
    }
}
