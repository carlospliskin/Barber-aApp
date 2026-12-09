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
