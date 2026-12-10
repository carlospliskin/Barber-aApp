package com.barberia.feature.catalog.domain.editor

import com.barberia.core.common.AppResult
import com.barberia.feature.catalog.domain.model.Barber
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.CatalogError
import com.barberia.feature.catalog.domain.model.CatalogFailure
import com.barberia.feature.catalog.domain.model.Extra
import com.barberia.feature.catalog.domain.model.ExtraDraft
import com.barberia.feature.catalog.domain.model.Service
import com.barberia.feature.catalog.domain.model.ServiceDraft
import com.barberia.feature.catalog.domain.model.TimeOff
import com.barberia.feature.catalog.domain.model.WeeklySchedule
import com.barberia.feature.catalog.domain.model.scheduleForNewBarber
import java.time.LocalDate

typealias CatalogResult<T> = AppResult<CatalogFailure, T>

/** Genera ids para servicios y barberos (UUID en la app, secuencial en tests). */
fun interface IdGenerator {
    fun next(): String
}

/**
 * Reglas puras para editar el catálogo: reciben un catálogo y devuelven el nuevo (o el error).
 * No guardan nada; el repositorio las aplica dentro de una transacción sobre la versión más reciente.
 */
class CatalogEditor(private val ids: IdGenerator) {

    fun addService(catalog: Catalog, draft: ServiceDraft): CatalogResult<Catalog> {
        if (catalog.services.size >= MAX_SERVICES) return invalid(CatalogError.TOO_MANY_ITEMS)
        val name = draft.name.cleanName()
        val errors = serviceErrors(draft, name) + duplicate(name, catalog.activeServiceNames(except = null))
        if (errors.isNotEmpty()) return AppResult.Failure(CatalogFailure.Validation(errors))
        val service = Service(ids.next(), name, draft.durationMinutes, draft.price, active = true, styles = draft.cleanStyles)
        return ok(catalog.copy(services = catalog.services + service))
    }

    fun updateService(catalog: Catalog, id: String, draft: ServiceDraft): CatalogResult<Catalog> {
        val current = catalog.services.find { it.id == id } ?: return AppResult.Failure(CatalogFailure.NotFound)
        val name = draft.name.cleanName()
        val dupes = if (current.active) duplicate(name, catalog.activeServiceNames(except = id)) else emptySet()
        val errors = serviceErrors(draft, name) + dupes
        if (errors.isNotEmpty()) return AppResult.Failure(CatalogFailure.Validation(errors))
        val updated = current.copy(name = name, durationMinutes = draft.durationMinutes, price = draft.price, styles = draft.cleanStyles)
        return ok(catalog.copy(services = catalog.services.replace(id) { updated }))
    }

    /** C3: nunca se borra; se desactiva para no romper citas que lo usan. */
    fun setServiceActive(catalog: Catalog, id: String, active: Boolean): CatalogResult<Catalog> {
        val current = catalog.services.find { it.id == id } ?: return AppResult.Failure(CatalogFailure.NotFound)
        if (active && !current.active) {
            val dupes = duplicate(current.name, catalog.activeServiceNames(except = id))
            if (dupes.isNotEmpty()) return AppResult.Failure(CatalogFailure.Validation(dupes))
        }
        return ok(catalog.copy(services = catalog.services.replace(id) { it.copy(active = active) }))
    }

    // ── Extras (PROD-1) ──────────────────────────────────────────────────────

    fun addExtra(catalog: Catalog, draft: ExtraDraft): CatalogResult<Catalog> {
        if (catalog.extras.size >= MAX_EXTRAS) return invalid(CatalogError.TOO_MANY_ITEMS)
        val name = draft.name.cleanName()
        val errors = extraErrors(draft, name) + duplicate(name, catalog.activeExtraNames(except = null))
        if (errors.isNotEmpty()) return AppResult.Failure(CatalogFailure.Validation(errors))
        return ok(catalog.copy(extras = catalog.extras + draft.toExtra(ids.next(), name)))
    }

    fun updateExtra(catalog: Catalog, id: String, draft: ExtraDraft): CatalogResult<Catalog> {
        val current = catalog.extras.find { it.id == id } ?: return AppResult.Failure(CatalogFailure.NotFound)
        val name = draft.name.cleanName()
        val dupes = if (current.active) duplicate(name, catalog.activeExtraNames(except = id)) else emptySet()
        val errors = extraErrors(draft, name) + dupes
        if (errors.isNotEmpty()) return AppResult.Failure(CatalogFailure.Validation(errors))
        return ok(catalog.copy(extras = catalog.extras.map { if (it.id == id) draft.toExtra(id, name).copy(active = it.active) else it }))
    }

    /** Como los servicios: nunca se borra, se apaga (las citas guardan su nombre y precio). */
    fun setExtraActive(catalog: Catalog, id: String, active: Boolean): CatalogResult<Catalog> {
        val current = catalog.extras.find { it.id == id } ?: return AppResult.Failure(CatalogFailure.NotFound)
        if (active && !current.active) {
            val dupes = duplicate(current.name, catalog.activeExtraNames(except = id))
            if (dupes.isNotEmpty()) return AppResult.Failure(CatalogFailure.Validation(dupes))
        }
        return ok(catalog.copy(extras = catalog.extras.map { if (it.id == id) it.copy(active = active) else it }))
    }

    fun addBarber(catalog: Catalog, rawName: String): CatalogResult<Catalog> {
        if (catalog.barbers.size >= MAX_BARBERS) return invalid(CatalogError.TOO_MANY_ITEMS)
        val name = rawName.cleanName()
        val errors = nameErrors(name) + duplicate(name, catalog.activeBarberNames(except = null))
        if (errors.isNotEmpty()) return AppResult.Failure(CatalogFailure.Validation(errors))
        return ok(catalog.copy(barbers = catalog.barbers + Barber(ids.next(), name, schedule = catalog.scheduleForNewBarber))) // CFG-1
    }

    fun renameBarber(catalog: Catalog, id: String, rawName: String): CatalogResult<Catalog> {
        val current = catalog.barbers.find { it.id == id } ?: return AppResult.Failure(CatalogFailure.NotFound)
        val name = rawName.cleanName()
        val dupes = if (current.active) duplicate(name, catalog.activeBarberNames(except = id)) else emptySet()
        val errors = nameErrors(name) + dupes
        if (errors.isNotEmpty()) return AppResult.Failure(CatalogFailure.Validation(errors))
        return ok(catalog.copy(barbers = catalog.barbers.replace(id) { it.copy(name = name) }))
    }

    /**
     * OWN-1: el dueño también atiende. Prendido: su barbero (con [rawName]) queda activo y primero; si ya existía se reusa,
     * así sus citas siguen siendo suyas. Apagado: se desactiva (no se borra).
     */
    fun setOwnerWorks(catalog: Catalog, works: Boolean, rawName: String): CatalogResult<Catalog> {
        val mine = catalog.barbers.firstOrNull { it.owner }
        if (!works) {
            return mine?.let { ok(catalog.copy(barbers = catalog.barbers.replace(it.id) { b -> b.copy(active = false) })) }
                ?: ok(catalog)
        }
        val name = mine?.name ?: rawName.cleanName()
        val errors = nameErrors(name) + duplicate(name, catalog.activeBarberNames(except = mine?.id))
        if (errors.isNotEmpty()) return AppResult.Failure(CatalogFailure.Validation(errors))
        if (mine == null && catalog.barbers.size >= MAX_BARBERS) return invalid(CatalogError.TOO_MANY_ITEMS)
        val me = mine?.copy(active = true) ?: Barber(ids.next(), name, owner = true, schedule = catalog.scheduleForNewBarber) // CFG-1
        return ok(catalog.copy(barbers = listOf(me) + catalog.barbers.filter { it.id != me.id }))
    }

    /** C4: se desactiva, no se borra. */
    fun setBarberActive(catalog: Catalog, id: String, active: Boolean): CatalogResult<Catalog> {
        val current = catalog.barbers.find { it.id == id } ?: return AppResult.Failure(CatalogFailure.NotFound)
        if (active && !current.active) {
            val dupes = duplicate(current.name, catalog.activeBarberNames(except = id))
            if (dupes.isNotEmpty()) return AppResult.Failure(CatalogFailure.Validation(dupes))
        }
        return ok(catalog.copy(barbers = catalog.barbers.replace(id) { it.copy(active = active) }))
    }

    /** C5: rangos válidos, sin encimarse; se guardan ordenados. Días sin rangos se omiten. */
    fun setSchedule(catalog: Catalog, id: String, schedule: WeeklySchedule): CatalogResult<Catalog> {
        if (catalog.barbers.none { it.id == id }) return AppResult.Failure(CatalogFailure.NotFound)
        val errors = buildSet {
            schedule.days.values.forEach { ranges ->
                if (ranges.any { !it.isValid }) add(CatalogError.SCHEDULE_RANGE_INVALID)
                val sorted = ranges.sortedBy { it.startMinute }
                if (sorted.zipWithNext().any { (a, b) -> a.overlaps(b) }) add(CatalogError.SCHEDULE_OVERLAP)
            }
        }
        if (errors.isNotEmpty()) return AppResult.Failure(CatalogFailure.Validation(errors))
        val normalized = WeeklySchedule(
            schedule.days.filterValues { it.isNotEmpty() }.mapValues { (_, r) -> r.sortedBy { it.startMinute } }
        )
        return ok(catalog.copy(barbers = catalog.barbers.replace(id) { it.copy(schedule = normalized) }))
    }

    /**
     * N2: bloquea una fecha (o un rango de ella) para un barbero, o para todos si [barberId] es null
     * (día festivo). Borra los días libres que ya pasaron para que el documento no crezca.
     */
    fun addTimeOff(catalog: Catalog, barberId: String?, off: TimeOff, today: LocalDate): CatalogResult<Catalog> {
        if (barberId != null && catalog.barbers.none { it.id == barberId }) return AppResult.Failure(CatalogFailure.NotFound)
        if (off.range != null && !off.range.isValid) return invalid(CatalogError.SCHEDULE_RANGE_INVALID)
        if (off.date.isBefore(today)) return invalid(CatalogError.TIME_OFF_PAST)
        val targets = catalog.barbers.filter { barberId == null || it.id == barberId }
        val updated = targets.associate { b ->
            b.id to (b.timeOff.filter { !it.date.isBefore(today) } + off).distinct().sortedWith(TIME_OFF_ORDER)
        }
        if (updated.values.any { it.size > MAX_TIME_OFF }) return invalid(CatalogError.TOO_MANY_ITEMS)
        return ok(catalog.copy(barbers = catalog.barbers.map { b -> updated[b.id]?.let { b.copy(timeOff = it) } ?: b }))
    }

    fun removeTimeOff(catalog: Catalog, barberId: String, off: TimeOff): CatalogResult<Catalog> {
        if (catalog.barbers.none { it.id == barberId }) return AppResult.Failure(CatalogFailure.NotFound)
        return ok(catalog.copy(barbers = catalog.barbers.replace(barberId) { it.copy(timeOff = it.timeOff - off) }))
    }

    // ── Internos ──────────────────────────────────────────────────────────────

    private fun serviceErrors(draft: ServiceDraft, name: String) = buildSet {
        addAll(nameErrors(name))
        val d = draft.durationMinutes
        if (d < MIN_DURATION || d > MAX_DURATION || d % STEP != 0) add(CatalogError.DURATION_INVALID)
        if (draft.price.cents !in 0..MAX_PRICE_CENTS) add(CatalogError.PRICE_INVALID)
        val styles = draft.cleanStyles
        if (styles.size > ServiceDraft.MAX_STYLES || styles.any { it.length > ServiceDraft.MAX_STYLE_LENGTH }) {
            add(CatalogError.STYLES_INVALID)
        }
    }

    private fun extraErrors(draft: ExtraDraft, name: String) = buildSet {
        addAll(nameErrors(name))
        if (draft.minutes !in 0..MAX_EXTRA_MINUTES || draft.minutes % STEP != 0) add(CatalogError.DURATION_INVALID)
        if (draft.price.cents !in 0..MAX_PRICE_CENTS) add(CatalogError.PRICE_INVALID)
    }

    private fun ExtraDraft.toExtra(id: String, name: String) =
        Extra(id, name, price, minutes, occupiesBarber = occupiesBarber && minutes > 0)

    private fun Catalog.activeExtraNames(except: String?) =
        extras.filter { it.active && it.id != except }.map { it.name.lowercase() }.toSet()

    private fun nameErrors(name: String) = buildSet {
        if (name.isEmpty()) add(CatalogError.NAME_REQUIRED)
        if (name.length > MAX_NAME) add(CatalogError.NAME_TOO_LONG)
    }

    private fun duplicate(name: String, existing: Set<String>) =
        if (name.isNotEmpty() && name.lowercase() in existing) setOf(CatalogError.NAME_DUPLICATED) else emptySet()

    private fun Catalog.activeServiceNames(except: String?) =
        services.filter { it.active && it.id != except }.map { it.name.lowercase() }.toSet()

    private fun Catalog.activeBarberNames(except: String?) =
        barbers.filter { it.active && it.id != except }.map { it.name.lowercase() }.toSet()

    private fun String.cleanName() = trim().replace(Regex("\\s+"), " ")

    private fun <T : Any> List<T>.replace(id: String, change: (T) -> T): List<T> = map {
        val itemId = when (it) {
            is Service -> it.id
            is Barber -> it.id
            else -> null
        }
        if (itemId == id) change(it) else it
    }

    private fun ok(catalog: Catalog): CatalogResult<Catalog> = AppResult.Success(catalog)
    private fun invalid(error: CatalogError): CatalogResult<Catalog> = AppResult.Failure(CatalogFailure.Validation(setOf(error)))

    companion object {
        const val MAX_SERVICES = 50
        const val MAX_BARBERS = 20
        const val MAX_EXTRAS = 30
        const val MAX_EXTRA_MINUTES = 120
        const val MAX_NAME = 60
        const val MIN_DURATION = 5
        const val MAX_DURATION = 480
        const val STEP = 5
        const val MAX_PRICE_CENTS = 100_000L * 100
        const val MAX_TIME_OFF = 30
        private val TIME_OFF_ORDER = compareBy<TimeOff>({ it.date }, { it.range?.startMinute ?: -1 })
    }
}
