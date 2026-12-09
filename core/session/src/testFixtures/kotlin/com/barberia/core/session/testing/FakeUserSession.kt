package com.barberia.core.session.testing

import com.barberia.core.session.SessionUser
import com.barberia.core.session.StaffRole
import com.barberia.core.session.UserSession
import kotlinx.coroutines.flow.MutableStateFlow

/** Usuario de prueba: cliente si [role] es null; si es personal, dueño de la barbería "uid-1". */
fun user(role: StaffRole? = null, name: String = "Ana Pérez") = SessionUser(
    uid = "uid-1",
    email = "ana@mail.com",
    displayName = name,
    staffTenantId = role?.let { "uid-1" },
    staffRole = role
)

class FakeUserSession(initial: SessionUser? = null) : UserSession {
    val userFlow = MutableStateFlow(initial)
    val calls = mutableListOf<String>()
    override val user = userFlow
    override fun refresh() {
        calls += "refresh"
    }

    override suspend fun enterAsBarber() {
        calls += "enterAsBarber"
    }
}
