package com.barberia.feature.catalog.domain.testing

import com.barberia.core.common.AppResult
import com.barberia.feature.catalog.domain.editor.CatalogResult
import com.barberia.feature.catalog.domain.model.CatalogFailure
import com.barberia.feature.catalog.domain.model.TimeOff
import com.barberia.feature.catalog.domain.repository.NotifyContact
import com.barberia.feature.catalog.domain.repository.TimeOffAppointments
import com.barberia.feature.catalog.domain.repository.TimeOffCancelled

/** N2-b: citas que choca un día libre, en memoria. */
class FakeTimeOffAppointments(var affected: Int = 0, var failure: CatalogFailure? = null) : TimeOffAppointments {
    val cancelled = mutableListOf<Pair<String?, TimeOff>>()
    var toNotify: List<NotifyContact> = emptyList()

    override suspend fun affected(tenantId: String, barberId: String?, off: TimeOff): CatalogResult<Int> =
        failure?.let { AppResult.Failure(it) } ?: AppResult.Success(affected)

    override suspend fun cancel(tenantId: String, barberId: String?, off: TimeOff): CatalogResult<TimeOffCancelled> {
        failure?.let { return AppResult.Failure(it) }
        cancelled += barberId to off
        return AppResult.Success(TimeOffCancelled(affected, toNotify)).also { affected = 0 }
    }
}
