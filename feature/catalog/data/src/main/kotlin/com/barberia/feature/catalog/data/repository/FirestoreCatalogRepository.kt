package com.barberia.feature.catalog.data.repository

import com.barberia.core.common.AppResult
import com.barberia.core.firebase.GatewayError
import com.barberia.feature.catalog.data.gateway.CatalogGateway
import com.barberia.feature.catalog.data.mapper.CatalogMapper
import com.barberia.feature.catalog.domain.editor.CatalogResult
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.CatalogException
import com.barberia.feature.catalog.domain.model.CatalogFailure
import com.barberia.feature.catalog.domain.repository.CatalogRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn

internal class FirestoreCatalogRepository(
    private val gateway: CatalogGateway,
    private val scope: kotlinx.coroutines.CoroutineScope =
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default)
) : CatalogRepository {

    /**
     * ESC-2: un solo listener por barbería para todas las pantallas (antes cada una abría el suyo y releía el documento).
     * Sigue vivo 5 s después de la última pantalla (girar o volver no lo reabre). El error viaja como valor: si se
     * lanzara dentro de `shareIn` tumbaría el scope en vez de llegar a la pantalla.
     */
    private val shared = java.util.concurrent.ConcurrentHashMap<String, kotlinx.coroutines.flow.SharedFlow<Result<Catalog>>>()

    override fun observe(tenantId: String): Flow<Catalog> = shared.getOrPut(tenantId) {
        gateway.observe(tenantId)
            .map { Result.success(CatalogMapper.fromMap(it) ?: Catalog.empty()) }
            .catch { emit(Result.failure(it)) }
            .shareIn(scope, SharingStarted.WhileSubscribed(KEEP_ALIVE_MS, replayExpirationMillis = 0), replay = 1)
    }
        .map { it.getOrThrow() }
        .catch { e -> throw if (e is GatewayError) CatalogException(e.toFailure()) else e } // G2

    override suspend fun edit(tenantId: String, change: (Catalog) -> CatalogResult<Catalog>): CatalogResult<Catalog> {
        // La transacción puede reintentarse: el último intento es el que cuenta.
        var outcome: CatalogResult<Catalog> = AppResult.Failure(CatalogFailure.Unknown())
        return try {
            gateway.transact(tenantId) { raw ->
                val current = CatalogMapper.fromMap(raw) ?: Catalog.empty()
                outcome = when (val r = change(current)) {
                    is AppResult.Success -> AppResult.Success(r.value.copy(version = current.version + 1))
                    is AppResult.Failure -> r
                }
                (outcome as? AppResult.Success)?.let { CatalogMapper.toMap(it.value) }
            }
            outcome
        } catch (e: CancellationException) {
            throw e
        } catch (e: GatewayError) {
            AppResult.Failure(e.toFailure())
        }
    }
}

private const val KEEP_ALIVE_MS = 5_000L

internal fun GatewayError.toFailure(): CatalogFailure = when (this) {
    is GatewayError.Network -> CatalogFailure.NoConnection
    is GatewayError.PermissionDenied -> CatalogFailure.NotOwner
    else -> CatalogFailure.Unknown(cause?.message)
}
