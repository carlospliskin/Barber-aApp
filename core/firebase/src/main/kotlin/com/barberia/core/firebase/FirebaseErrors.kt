package com.barberia.core.firebase

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

/**
 * Errores de Firebase ya clasificados. Los gateways los lanzan y cada repositorio los traduce a su
 * propio tipo de fallo de dominio. Así ningún repositorio conoce las excepciones del SDK.
 */
sealed class GatewayError(cause: Throwable? = null) : Exception(cause) {
    class InvalidCredentials(cause: Throwable? = null) : GatewayError(cause)
    class EmailInUse(cause: Throwable? = null) : GatewayError(cause)
    class WeakPassword(cause: Throwable? = null) : GatewayError(cause)
    class Network(cause: Throwable? = null) : GatewayError(cause)
    class TooManyRequests(cause: Throwable? = null) : GatewayError(cause)
    class PermissionDenied(cause: Throwable? = null) : GatewayError(cause)
    class Other(cause: Throwable? = null) : GatewayError(cause)
}

/** PROD-1-c: tope para una llamada; sin él, una transacción con la sesión vencida esperaba para siempre. */
const val FIREBASE_CALL_TIMEOUT_MS = 30_000L

/** NET-1: tope para lo que solo puede hacer el servidor (entrar, correos de Auth, transacciones). */
const val SERVER_CALL_TIMEOUT_MS = 12_000L

/**
 * NET-1: si el teléfono tiene red. `app` lo conecta al ConnectivityManager (solo en producción: contra el
 * emulador por `adb reverse` el teléfono puede no tener internet y aun así llegar a Firebase).
 */
object NetworkStatus {
    @Volatile var isOnline: () -> Boolean = { true }
}

/**
 * Ejecuta una llamada al SDK y traduce sus excepciones. El orden importa: WeakPassword hereda de InvalidCredentials.
 * Si no contesta en [timeoutMs] es un error de red (la pantalla avisa en vez de quedarse esperando).
 * NET-1: [requiresServer] = no sirve la caché (Auth, transacciones): sin red falla al instante y el tope es más corto.
 */
suspend fun <T> firebaseCall(timeoutMs: Long = FIREBASE_CALL_TIMEOUT_MS, requiresServer: Boolean = false, block: suspend () -> T): T = try {
    if (requiresServer && !NetworkStatus.isOnline()) throw GatewayError.Network()
    withTimeout(if (requiresServer) minOf(timeoutMs, SERVER_CALL_TIMEOUT_MS) else timeoutMs) { block() }
} catch (e: TimeoutCancellationException) {
    throw GatewayError.Network(e)
} catch (e: CancellationException) {
    throw e
} catch (e: GatewayError) {
    throw e
} catch (e: FirebaseAuthWeakPasswordException) {
    throw GatewayError.WeakPassword(e)
} catch (e: FirebaseAuthInvalidCredentialsException) {
    throw GatewayError.InvalidCredentials(e)
} catch (e: FirebaseAuthInvalidUserException) {
    throw GatewayError.InvalidCredentials(e)
} catch (e: FirebaseAuthUserCollisionException) {
    throw GatewayError.EmailInUse(e)
} catch (e: FirebaseNetworkException) {
    throw GatewayError.Network(e)
} catch (e: FirebaseTooManyRequestsException) {
    throw GatewayError.TooManyRequests(e)
} catch (e: FirebaseFirestoreException) {
    throw e.toGatewayError().also(::reportIfSuspect) // SES-1
} catch (e: Exception) {
    throw GatewayError.Other(e)
}

fun FirebaseFirestoreException.toGatewayError(): GatewayError = when (code) {
    FirebaseFirestoreException.Code.UNAVAILABLE, FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> GatewayError.Network(this)

    FirebaseFirestoreException.Code.PERMISSION_DENIED, FirebaseFirestoreException.Code.UNAUTHENTICATED ->
        GatewayError.PermissionDenied(this)

    FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED -> GatewayError.TooManyRequests(this)

    else -> GatewayError.Other(this)
}
