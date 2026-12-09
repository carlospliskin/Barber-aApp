package com.barberia.feature.booking.data.gateway

/** A7: acceso crudo a Firestore para eliminar cuenta. Cada lista está acotada por [limit]. */
internal interface AccountDataGateway {
    /** Consulta de grupo `appointments where clientUid == uid`: (tenantId, id, datos). */
    suspend fun appointmentsOfClient(uid: String, limit: Int): List<Triple<String, String, Map<String, Any?>>>

    /** Batch: `clientUid = null`, `clientName = ""` en esas citas de la barbería. */
    suspend fun anonymize(tenantId: String, ids: List<String>)

    suspend fun tenantAppointments(tenantId: String, limit: Int): List<Pair<String, Map<String, Any?>>>
    suspend fun clientIds(tenantId: String, limit: Int): List<String>
    suspend fun inviteCodes(tenantId: String): List<String>

    /** A16: uids en `tenants/{t}/revoked` (también se borran con la barbería). */
    suspend fun revokedIds(tenantId: String): List<String>

    /** Bloque 11: historial de pagos de la licencia (se borra con la barbería, A7). */
    suspend fun licenseHistoryIds(tenantId: String): List<String>

    /** REF-1: invitaciones de clientes (hasta [limit]). */
    suspend fun referralIds(tenantId: String, limit: Int): List<String>

    /** VT-1: resúmenes de ventas por mes. */
    suspend fun statsIds(tenantId: String): List<String>

    /** PRD-2: ids de ventas de mostrador (hasta [limit]). */
    suspend fun saleIds(tenantId: String, limit: Int): List<String>

    suspend fun shareCodeOf(tenantId: String): String?

    /** Batch de borrados (máx. 500 rutas). */
    suspend fun deleteAll(paths: List<String>)
}
