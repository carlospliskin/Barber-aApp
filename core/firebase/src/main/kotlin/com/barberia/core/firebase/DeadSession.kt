package com.barberia.core.firebase

import com.google.firebase.FirebaseNetworkException

/**
 * SES-1: cuando Firestore niega algo, puede ser una regla… o una sesión que ya no sirve (cuenta borrada o
 * deshabilitada, contraseña cambiada en otro teléfono; en pruebas, el emulador re-sembrado). `app` conecta
 * [onSuspect] para revisar la sesión con Auth y, si murió, mandar a iniciar sesión.
 */
object SessionCheck {
    @Volatile var onSuspect: () -> Unit = {}
}

/** Avisa a [SessionCheck] si el error puede venir de una sesión muerta. */
fun reportIfSuspect(error: GatewayError) {
    if (error is GatewayError.PermissionDenied) SessionCheck.onSuspect()
}

private val DEAD_CODES = listOf("INVALID_REFRESH_TOKEN", "USER_DISABLED", "USER_NOT_FOUND", "TOKEN_EXPIRED", "INVALID_ID_TOKEN")

/** Si el error (o su causa) dice que la sesión ya no sirve. Sin red nunca lo es: no se sabe. */
fun isDeadSession(error: Throwable): Boolean {
    var e: Throwable? = error
    while (e != null) {
        if (e is FirebaseNetworkException) return false
        val msg = e.message.orEmpty()
        if (DEAD_CODES.any { msg.contains(it) }) return true
        if ((e as? com.google.firebase.auth.FirebaseAuthException)?.errorCode in AUTH_DEAD_CODES) return true
        e = e.cause.takeIf { it !== e }
    }
    return false
}

private val AUTH_DEAD_CODES = setOf("ERROR_USER_DISABLED", "ERROR_USER_NOT_FOUND", "ERROR_USER_TOKEN_EXPIRED", "ERROR_INVALID_USER_TOKEN")
