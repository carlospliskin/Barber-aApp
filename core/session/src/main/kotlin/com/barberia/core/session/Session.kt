package com.barberia.core.session

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged

/** Rol del personal en una barbería. */
enum class StaffRole { OWNER, BARBER }

/**
 * AR4: lo que las pantallas necesitan saber del usuario con sesión. Así catálogo, agenda, tienda, citas y
 * proveedor no dependen de `feature:auth:domain` (registro, Google, borrar cuenta…), solo de este módulo.
 */
data class SessionUser(
    val uid: String,
    val email: String,
    val displayName: String,
    val emailVerified: Boolean = false,
    val phone: String? = null,
    val staffTenantId: String? = null,
    val staffRole: StaffRole? = null,
    /** Barbero del catálogo al que está ligada la cuenta (solo rol BARBER). */
    val staffBarberId: String? = null
)

/** La sesión vista desde fuera de auth. Auth la implementa; `app` la conecta en Koin. */
interface UserSession {
    /** `null` = sin sesión (o todavía sin perfil). */
    val user: Flow<SessionUser?>

    /** Vuelve a leer el perfil (después de canjear una invitación o tras un error de red). */
    fun refresh()

    /** BR-2-b: acaba de aceptar su invitación: deja elegido el modo Barbero y vuelve a leer el perfil. */
    suspend fun enterAsBarber()
}

class ObserveSessionUserUseCase(private val session: UserSession) {
    operator fun invoke(): Flow<SessionUser?> = session.user.distinctUntilChanged()
}

class RefreshSessionUseCase(private val session: UserSession) {
    operator fun invoke() = session.refresh()
}

/** BR-2-b: el cliente que acepta su invitación entra directo como barbero (sin la pregunta Barbero / Cliente). */
class EnterAsBarberUseCase(private val session: UserSession) {
    suspend operator fun invoke() = session.enterAsBarber()
}
