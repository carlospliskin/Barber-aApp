package com.barberia.feature.auth.domain.session

import com.barberia.core.session.SessionUser
import com.barberia.core.session.UserSession
import com.barberia.feature.auth.domain.model.AppMode
import com.barberia.feature.auth.domain.model.AuthUser
import com.barberia.feature.auth.domain.model.SessionState
import com.barberia.feature.auth.domain.repository.SessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** AR4: auth le cuenta a las demás features quién es el usuario, sin que conozcan su sesión completa. */
class AuthUserSession(private val repo: SessionRepository) : UserSession {
    override val user: Flow<SessionUser?> = repo.session.map { (it as? SessionState.SignedIn)?.user?.toSessionUser() }
    override fun refresh() = repo.refresh()

    // BR-2-b: el modo primero; al refrescar, el perfil ya trae el rol BARBER y la sesión va a su inicio.
    override suspend fun enterAsBarber() {
        repo.saveMode(AppMode.BARBER)
        repo.refresh()
    }
}

fun AuthUser.toSessionUser() = SessionUser(uid, email, displayName, emailVerified, phone, staffTenantId, staffRole, staffBarberId)
