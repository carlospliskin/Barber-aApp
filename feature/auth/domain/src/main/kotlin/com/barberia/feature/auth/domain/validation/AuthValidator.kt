package com.barberia.feature.auth.domain.validation

import com.barberia.feature.auth.domain.model.FieldError

/** Reglas de formulario puras. Devuelven todos los errores juntos para marcarlos a la vez. */
object AuthValidator {
    const val MIN_PASSWORD = 8

    /**
     * EM-1: parte local con letras, números y . _ % + - (sin punto al inicio, al final ni dos seguidos); dominio con
     * etiquetas que no empiezan ni terminan en guion y terminación de 2 o más letras. Sin espacios ni acentos.
     */
    val EMAIL = Regex(
        "^[A-Za-z0-9_%+-]+(\\.[A-Za-z0-9_%+-]+)*@([A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?\\.)+[A-Za-z]{2,}$"
    )

    /** EM-2: correos de usar y tirar (cuentas falsas). Lista corta de los más usados en México y el mundo. */
    private val DISPOSABLE = setOf(
        "mailinator.com", "yopmail.com", "10minutemail.com", "guerrillamail.com", "guerrillamail.net", "sharklasers.com",
        "temp-mail.org", "tempmail.com", "tempmail.net", "tempmailo.com", "trashmail.com", "getnada.com", "dispostable.com",
        "maildrop.cc", "mintemail.com", "throwawaymail.com", "fakeinbox.com", "emailondeck.com", "mohmal.com", "mailnesia.com",
        "spamgourmet.com", "moakt.com", "tmail.ws", "tmpmail.org", "burnermail.io", "inboxkitten.com", "minuteinbox.com"
    )

    /** EM-3: dominios comunes para sugerir cuando se escribe mal ("gmial.com" → "gmail.com"). */
    private val COMMON =
        listOf("gmail.com", "hotmail.com", "outlook.com", "yahoo.com", "yahoo.com.mx", "icloud.com", "live.com.mx", "prodigy.net.mx")

    private val PHONE_ALLOWED = Regex("^\\+?[0-9 \\-]+$")

    fun email(value: String): Set<FieldError> {
        val v = value.trim()
        if (!EMAIL.matches(v)) return setOf(FieldError.EMAIL_INVALID)
        val domain = v.substringAfter('@').lowercase()
        return if (DISPOSABLE.any { domain == it || domain.endsWith(".$it") }) setOf(FieldError.EMAIL_DISPOSABLE) else emptySet()
    }

    /** EM-3: el correo con el dominio corregido si está a 1–2 letras de uno común; null si se ve bien. */
    fun suggestEmail(value: String): String? {
        val v = value.trim()
        val domain = v.substringAfter('@', "").lowercase()
        if (domain.isEmpty() || domain in COMMON) return null
        val best = COMMON.minByOrNull { distance(domain, it) } ?: return null
        return if (distance(domain, best) in 1..2) "${v.substringBefore('@')}@$best" else null
    }

    private fun distance(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) {
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            }
            prev = cur
        }
        return prev[b.length]
    }

    /** Al entrar solo se revisa el formato: una cuenta que ya existe no se bloquea. */
    fun signIn(email: String, password: String): Set<FieldError> =
        (if (EMAIL.matches(email.trim())) emptySet() else setOf(FieldError.EMAIL_INVALID)) +
            if (password.isEmpty()) setOf(FieldError.PASSWORD_EMPTY) else emptySet()

    fun newPassword(value: String): Set<FieldError> = if (value.length >= MIN_PASSWORD) emptySet() else setOf(FieldError.PASSWORD_TOO_SHORT)

    fun phone(value: String): Set<FieldError> {
        val digits = value.filter { it.isDigit() }
        val ok = PHONE_ALLOWED.matches(value.trim()) && digits.length in 10..15
        return if (ok) emptySet() else setOf(FieldError.PHONE_INVALID)
    }

    fun ownerRegistration(email: String, password: String, ownerName: String, businessName: String, phone: String?): Set<FieldError> =
        buildSet {
            addAll(email(email))
            addAll(newPassword(password))
            if (ownerName.isBlank()) add(FieldError.NAME_REQUIRED)
            if (businessName.isBlank()) add(FieldError.BUSINESS_NAME_REQUIRED)
            if (!phone.isNullOrBlank()) addAll(phone(phone))
        }

    fun clientRegistration(email: String, password: String, name: String, phone: String): Set<FieldError> = buildSet {
        addAll(email(email))
        addAll(newPassword(password))
        if (name.isBlank()) add(FieldError.NAME_REQUIRED)
        addAll(phone(phone))
    }

    /** N6: completar el perfil (sin correo ni contraseña: vienen de Google). */
    fun clientProfile(name: String, phone: String): Set<FieldError> = buildSet {
        if (name.isBlank()) add(FieldError.NAME_REQUIRED)
        addAll(phone(phone))
    }

    /** REF-1: código de 6 letras o números (sin espacios ni guiones); vacío = no lo recomendó nadie. */
    fun normalizeReferral(raw: String?): String? = raw?.uppercase()?.filter { it.isLetterOrDigit() }?.takeIf { it.isNotEmpty() }

    fun referral(raw: String?): Set<FieldError> {
        val code = normalizeReferral(raw) ?: return emptySet()
        return if (code.length == REFERRAL_LENGTH &&
            code.all { it in 'A'..'Z' || it in '0'..'9' }
        ) {
            emptySet()
        } else {
            setOf(FieldError.REFERRAL_CODE_INVALID)
        }
    }

    private const val REFERRAL_LENGTH = 6

    /** TERMS-1: el dueño acepta términos y aviso de privacidad antes de crear su barbería. */
    fun terms(accepted: Boolean): Set<FieldError> = if (accepted) emptySet() else setOf(FieldError.TERMS_NOT_ACCEPTED)

    fun ownerProfile(ownerName: String, businessName: String, phone: String?): Set<FieldError> = buildSet {
        if (ownerName.isBlank()) add(FieldError.NAME_REQUIRED)
        if (businessName.isBlank()) add(FieldError.BUSINESS_NAME_REQUIRED)
        if (!phone.isNullOrBlank()) addAll(phone(phone))
    }

    fun normalizePhone(value: String): String {
        val digits = value.filter { it.isDigit() }
        return if (value.trim().startsWith("+")) "+$digits" else digits
    }
}
