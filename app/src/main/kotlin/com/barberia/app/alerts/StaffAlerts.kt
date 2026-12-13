package com.barberia.app.alerts

import com.barberia.core.session.StaffRole
import com.barberia.feature.auth.domain.model.AuthUser

/** NT-1: barbería y barbero (null = dueño, toda la barbería) cuyas citas nuevas se avisan en este teléfono. */
data class AlertTarget(val tenantId: String, val barberId: String?)

fun staffAlertTarget(user: AuthUser?): AlertTarget? {
    val tenant = user?.staffTenantId ?: return null
    return when (user.staffRole) {
        StaffRole.OWNER -> AlertTarget(tenant, null)
        StaffRole.BARBER -> user.staffBarberId?.let { AlertTarget(tenant, it) }
        null -> null
    }
}

/** PROX-2: el resumen de la noche es solo para el dueño (barbería entera). */
fun ownerNightTarget(user: AuthUser?): String? = staffAlertTarget(user)?.takeIf { it.barberId == null }?.tenantId

/** NEWS-2: qué tema de avisos sigue el teléfono: el dueño, el de dueños; cliente y barbero, el de clientes. */
fun newsPushTarget(user: AuthUser?): com.barberia.feature.news.domain.NewsAudience? = when {
    user == null -> null
    user.staffRole == StaffRole.OWNER -> com.barberia.feature.news.domain.NewsAudience.OWNERS
    else -> com.barberia.feature.news.domain.NewsAudience.CLIENTS
}
