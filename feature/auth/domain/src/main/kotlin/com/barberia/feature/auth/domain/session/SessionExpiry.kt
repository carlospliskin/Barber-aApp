package com.barberia.feature.auth.domain.session

import com.barberia.feature.auth.domain.usecase.SignOutUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** SES-1: lo que Auth dice de la sesión actual. UNKNOWN = no se pudo saber (sin red): no se toca nada. */
enum class SessionValidity { VALID, DEAD, UNKNOWN }

fun interface SessionValidityCheck {
    suspend fun check(): SessionValidity
}

/**
 * SES-1: si la sesión ya no sirve, se cierra (la navegación lleva a iniciar sesión) y [expired] queda en true
 * para que esa pantalla diga «Tu sesión expiró» en vez de «sin permisos».
 */
class SessionExpiry(private val validity: SessionValidityCheck, private val signOut: SignOutUseCase) {
    private val _expired = MutableStateFlow(false)
    val expired: StateFlow<Boolean> = _expired.asStateFlow()
    private val mutex = Mutex()

    suspend fun verify() = mutex.withLock {
        if (validity.check() == SessionValidity.DEAD) {
            signOut()
            _expired.value = true
        }
    }

    fun acknowledge() {
        _expired.value = false
    }
}
