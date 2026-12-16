package com.barberia.feature.auth.domain.model

/** Campos de formulario que pueden fallar; la UI marca cada uno. */
enum class FieldError {
    EMAIL_INVALID,
    EMAIL_DISPOSABLE,
    PASSWORD_EMPTY,
    PASSWORD_TOO_SHORT,
    NAME_REQUIRED,
    BUSINESS_NAME_REQUIRED,
    PHONE_INVALID,

    /** REF-1: el código de quien lo recomendó no tiene 6 letras o números. */
    REFERRAL_CODE_INVALID,

    /** TERMS-1: el dueño no marcó que acepta términos y aviso de privacidad. */
    TERMS_NOT_ACCEPTED
}

sealed interface AuthFailure {
    data class Validation(val errors: Set<FieldError>) : AuthFailure
    data object InvalidCredentials : AuthFailure
    data object EmailAlreadyInUse : AuthFailure
    data object WeakPassword : AuthFailure
    data object NoConnection : AuthFailure
    data object TooManyRequests : AuthFailure

    /** A7-d: el plan gratuito llegó a su límite del día; se reintenta mañana y sigue donde quedó. */
    data class DailyLimit(val erased: Int = 0) : AuthFailure
    data object NotSignedIn : AuthFailure

    /** REF-1: ninguna barbería tiene ese código de recomendación. */
    data object ReferralNotFound : AuthFailure

    /** N6: Google no dio una cuenta (sin Play services, sin cuentas o sin red). */
    data object GoogleUnavailable : AuthFailure

    /** N6: se pidió confirmar con un método que no es el de la cuenta (contraseña vs. Google). */
    data object WrongReauth : AuthFailure
    data object ModeNotAllowed : AuthFailure
    data class Unknown(val detail: String? = null) : AuthFailure
}
