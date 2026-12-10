package com.barberia.feature.catalog.domain.usecase

import com.barberia.core.common.AppResult
import com.barberia.feature.catalog.domain.editor.CatalogEditor
import com.barberia.feature.catalog.domain.editor.CatalogResult
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.CatalogFailure
import com.barberia.feature.catalog.domain.model.ExtraDraft
import com.barberia.feature.catalog.domain.model.ServiceDraft
import com.barberia.feature.catalog.domain.model.TimeOff
import com.barberia.feature.catalog.domain.model.WeeklySchedule
import com.barberia.feature.catalog.domain.model.countedBarbers
import com.barberia.feature.catalog.domain.repository.CatalogRepository
import com.barberia.feature.license.domain.LicensePlan
import com.barberia.feature.license.domain.LicensePolicy
import com.barberia.feature.license.domain.ShopLicense
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

// Cada caso de uso aplica una regla del editor dentro de la transacción del repositorio.

class ObserveCatalogUseCase(private val repo: CatalogRepository) {
    operator fun invoke(tenantId: String): Flow<Catalog> = repo.observe(tenantId)
}

class AddServiceUseCase(private val repo: CatalogRepository, private val editor: CatalogEditor) {
    suspend operator fun invoke(tenantId: String, draft: ServiceDraft): CatalogResult<Catalog> =
        repo.edit(tenantId) { editor.addService(it, draft) }
}

/**
 * Primeros pasos: agrega de una vez los servicios que el dueño eligió de [ServiceSuggestions]. Los que ya
 * ofrece (mismo nombre, activo) se saltan. Todo o nada: si no caben, no se guarda ninguno.
 */
class AddServicesUseCase(private val repo: CatalogRepository, private val editor: CatalogEditor) {
    suspend operator fun invoke(tenantId: String, drafts: List<ServiceDraft>): CatalogResult<Catalog> = repo.edit(tenantId) { catalog ->
        val existing = catalog.services.filter { it.active }.map { it.name.lowercase() }.toSet()
        drafts.filterNot { it.name.trim().lowercase() in existing }
            .fold<ServiceDraft, CatalogResult<Catalog>>(AppResult.Success(catalog)) { acc, draft ->
                when (acc) {
                    is AppResult.Success -> editor.addService(acc.value, draft)
                    is AppResult.Failure -> acc
                }
            }
    }
}

class UpdateServiceUseCase(private val repo: CatalogRepository, private val editor: CatalogEditor) {
    suspend operator fun invoke(tenantId: String, serviceId: String, draft: ServiceDraft): CatalogResult<Catalog> =
        repo.edit(tenantId) { editor.updateService(it, serviceId, draft) }
}

class SetServiceActiveUseCase(private val repo: CatalogRepository, private val editor: CatalogEditor) {
    suspend operator fun invoke(tenantId: String, serviceId: String, active: Boolean): CatalogResult<Catalog> =
        repo.edit(tenantId) { editor.setServiceActive(it, serviceId, active) }
}

/**
 * Bloque 10: la licencia de la barbería (el catálogo no conoce la barbería; la app la toma de booking).
 * null = sin licencia o no se pudo leer: vale el límite de la prueba.
 */
fun interface ShopLicenses {
    suspend fun current(tenantId: String): ShopLicense?
}

/** Bloque 10: el plan fija cuántos barberos activos caben (Básico 3, Pro 5). Se revisa sobre el catálogo más reciente. */
private suspend fun CatalogRepository.editWithinPlan(
    tenantId: String,
    licenses: ShopLicenses,
    change: (Catalog) -> CatalogResult<Catalog>
): CatalogResult<Catalog> {
    val license = licenses.current(tenantId)
    return edit(tenantId) { catalog ->
        when (val r = change(catalog)) {
            is AppResult.Failure -> r

            is AppResult.Success -> {
                val before = catalog.countedBarbers // OWN-1: el dueño que atiende no cuenta
                val after = r.value.countedBarbers
                if (after > before && !LicensePolicy.canAddBarber(license, before)) {
                    AppResult.Failure(CatalogFailure.BarberLimit(license?.maxBarbers ?: LicensePlan.TRIAL.maxBarbers))
                } else {
                    r
                }
            }
        }
    }
}

/** PROD-1: extras del dueño (cera, masaje…): agregar, editar y apagar. */
class ManageExtrasUseCase(private val repo: CatalogRepository, private val editor: CatalogEditor) {
    suspend fun add(tenantId: String, draft: ExtraDraft): CatalogResult<Catalog> = repo.edit(tenantId) { editor.addExtra(it, draft) }

    suspend fun update(tenantId: String, extraId: String, draft: ExtraDraft): CatalogResult<Catalog> =
        repo.edit(tenantId) { editor.updateExtra(it, extraId, draft) }

    suspend fun setActive(tenantId: String, extraId: String, active: Boolean): CatalogResult<Catalog> =
        repo.edit(tenantId) { editor.setExtraActive(it, extraId, active) }
}

class AddBarberUseCase(private val repo: CatalogRepository, private val editor: CatalogEditor, private val licenses: ShopLicenses) {
    suspend operator fun invoke(tenantId: String, name: String): CatalogResult<Catalog> =
        repo.editWithinPlan(tenantId, licenses) { editor.addBarber(it, name) }
}

class RenameBarberUseCase(private val repo: CatalogRepository, private val editor: CatalogEditor) {
    suspend operator fun invoke(tenantId: String, barberId: String, name: String): CatalogResult<Catalog> =
        repo.edit(tenantId) { editor.renameBarber(it, barberId, name) }
}

class SetBarberActiveUseCase(private val repo: CatalogRepository, private val editor: CatalogEditor, private val licenses: ShopLicenses) {
    suspend operator fun invoke(tenantId: String, barberId: String, active: Boolean): CatalogResult<Catalog> =
        repo.editWithinPlan(tenantId, licenses) { editor.setBarberActive(it, barberId, active) }
}

/** OWN-1: «Yo también atiendo». El dueño no cuenta para el plan; aun así pasa por el límite (nunca crece). */
class SetOwnerWorksUseCase(private val repo: CatalogRepository, private val editor: CatalogEditor, private val licenses: ShopLicenses) {
    suspend operator fun invoke(tenantId: String, works: Boolean, ownerName: String): CatalogResult<Catalog> =
        repo.editWithinPlan(tenantId, licenses) { editor.setOwnerWorks(it, works, ownerName) }
}

class SetBarberScheduleUseCase(private val repo: CatalogRepository, private val editor: CatalogEditor) {
    suspend operator fun invoke(tenantId: String, barberId: String, schedule: WeeklySchedule): CatalogResult<Catalog> =
        repo.edit(tenantId) { editor.setSchedule(it, barberId, schedule) }
}

/**
 * N2-c: "hoy" en la zona horaria de la barbería. El reloj de la app va en UTC: desde las 18 h de la
 * Ciudad de México ya sería mañana y no se podría bloquear el día en curso.
 */
fun interface ShopCalendar {
    suspend fun today(tenantId: String): LocalDate

    companion object {
        fun of(clock: Clock, zoneOf: suspend (tenantId: String) -> java.time.ZoneId) =
            ShopCalendar { tenantId -> LocalDate.now(clock.withZone(zoneOf(tenantId))) }
    }
}

/** N2: la fecha de "hoy" sale del calendario de la barbería (no de la pantalla) para no aceptar días pasados. */
class AddTimeOffUseCase(private val repo: CatalogRepository, private val editor: CatalogEditor, private val calendar: ShopCalendar) {
    suspend operator fun invoke(tenantId: String, barberId: String?, off: TimeOff): CatalogResult<Catalog> {
        val today = calendar.today(tenantId)
        return repo.edit(tenantId) { editor.addTimeOff(it, barberId, off, today) }
    }
}

class RemoveTimeOffUseCase(private val repo: CatalogRepository, private val editor: CatalogEditor) {
    suspend operator fun invoke(tenantId: String, barberId: String, off: TimeOff): CatalogResult<Catalog> =
        repo.edit(tenantId) { editor.removeTimeOff(it, barberId, off) }
}
