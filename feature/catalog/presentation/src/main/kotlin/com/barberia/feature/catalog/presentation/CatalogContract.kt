package com.barberia.feature.catalog.presentation

import com.barberia.core.mvi.RepeatableIntent
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.CatalogError
import com.barberia.feature.catalog.domain.model.CatalogFailure
import com.barberia.feature.catalog.domain.model.TimeOff
import com.barberia.feature.catalog.domain.model.TimeRange
import java.time.DayOfWeek

enum class CatalogTab { SERVICES, EXTRAS, BARBERS }

/**
 * Un día del formulario: se edita el primer turno. [extra] guarda los demás turnos del día (turno
 * partido) para no perderlos al guardar (G1).
 */
data class DayDraft(
    val enabled: Boolean = false,
    val start: String = "10:00",
    val end: String = "19:00",
    val extra: List<TimeRange> = emptyList()
)

/** Formularios abiertos. Guardan texto tal cual se escribe; se convierte al guardar (C12). */
sealed interface CatalogDialog {
    val errors: Set<CatalogError>

    data class ServiceForm(
        val editingId: String? = null,
        val name: String = "",
        val duration: String = "30",
        val price: String = "",
        /** R-14: tipos del servicio (Mid fade, Taper…) que el cliente elige al reservar. */
        val styles: List<String> = emptyList(),
        val styleInput: String = "",
        override val errors: Set<CatalogError> = emptySet(),
        /** SVC-2: recién agregado de la lista: (este, de cuántos). null si se abrió tocando la lista. */
        val progress: Pair<Int, Int>? = null,
        /** SVC-2: el precio es el sugerido de la lista; se avisa que puede cambiarlo. */
        val suggestedPrice: Boolean = false,
        /** CB-2: combo con cortes ya elegidos en otros servicios: aquí solo se eligen las barbas. */
        val cutsFromOtherServices: Boolean = false
    ) : CatalogDialog

    /** PROD-1: extra del dueño (cera, masaje…). [minutes] "0" = no lleva tiempo. */
    data class ExtraForm(
        val editingId: String? = null,
        val name: String = "",
        val price: String = "",
        val minutes: String = "0",
        val occupiesBarber: Boolean = false,
        override val errors: Set<CatalogError> = emptySet(),
        /** PRD-1: producto (sin tiempo) o servicio extra (con minutos). */
        val product: Boolean = true
    ) : CatalogDialog

    /** Primeros pasos: elegir de una lista lo que ofrece la barbería. [selected] son índices de [options]. */
    data class Suggestions(
        val options: List<com.barberia.feature.catalog.domain.model.ServiceDraft>,
        val selected: Set<Int> = emptySet(),
        override val errors: Set<CatalogError> = emptySet()
    ) : CatalogDialog

    data class BarberForm(val editingId: String? = null, val name: String = "", override val errors: Set<CatalogError> = emptySet()) :
        CatalogDialog

    /** A1: código para mandarle al barbero. */
    data class Invite(
        val barberName: String,
        val code: String,
        val expiresAt: java.time.Instant,
        override val errors: Set<CatalogError> = emptySet()
    ) : CatalogDialog

    /** W3: el barbero ya tiene cuenta; confirmar crea otra invitación de todos modos. */
    data class SecondInvite(val barberId: String, val barberName: String, override val errors: Set<CatalogError> = emptySet()) :
        CatalogDialog

    /**
     * A16: quitar el acceso de la app a las cuentas de un barbero. [revoked] null = pidiendo confirmación;
     * con número = ya se hizo (cuántas cuentas).
     */
    data class RevokeAccess(
        val barberId: String,
        val barberName: String,
        val revoked: Int? = null,
        override val errors: Set<CatalogError> = emptySet()
    ) : CatalogDialog

    /** N2: día libre de un barbero, o de todos si [barberId] es null (día festivo). Fecha "dd/MM/aaaa". */
    data class TimeOffForm(
        val barberId: String?,
        val barberName: String?,
        val date: String,
        val wholeDay: Boolean = true,
        val start: String = "14:00",
        val end: String = "20:00",
        /** "Hoy" de la barbería: el calendario no deja elegir antes. */
        val minDate: java.time.LocalDate? = null,
        override val errors: Set<CatalogError> = emptySet()
    ) : CatalogDialog

    /**
     * N2-b: el día libre ya se guardó y choca con [affected] citas. [cancelled] null = preguntando;
     * con número = ya se cancelaron.
     */
    data class TimeOffConflicts(
        val barberId: String?,
        val barberName: String?,
        val off: com.barberia.feature.catalog.domain.model.TimeOff,
        val affected: Int,
        val cancelled: Int? = null,
        /** N2-d: clientes sin app de las citas canceladas, para avisarles por WhatsApp. */
        val toNotify: List<com.barberia.feature.catalog.domain.repository.NotifyContact> = emptyList(),
        override val errors: Set<CatalogError> = emptySet()
    ) : CatalogDialog

    data class Schedule(
        val barberId: String,
        val barberName: String,
        val days: Map<DayOfWeek, DayDraft>,
        override val errors: Set<CatalogError> = emptySet(),
        /** COM-1: hora de comida para todos los días que trabaja (parte cada turno en dos). */
        val lunch: Boolean = false,
        val lunchStart: String = "14:00",
        val lunchEnd: String = "15:00"
    ) : CatalogDialog
}

data class CatalogState(
    /** HOY-1: barbero cuyo horario se abre en cuanto cargue el catálogo; [directHours]: se abrió desde «Hoy». */
    val pendingHours: String? = null,
    val directHours: Boolean = false,
    val tenantId: String? = null,
    /** C11: solo el dueño edita; el resto lo ve en solo lectura. */
    val canEdit: Boolean = false,
    val catalog: Catalog = Catalog.empty(),
    val tab: CatalogTab = CatalogTab.SERVICES,
    val dialog: CatalogDialog? = null,
    val isSaving: Boolean = false,
    val failure: CatalogFailure? = null,
    /** OWN-1: nombre del dueño para su lugar en la lista si también atiende. */
    val ownerName: String = "",
    /** SVC-2: servicios recién agregados de la lista que faltan por abrir, y cuántos eran. */
    val serviceQueue: List<String> = emptyList(),
    val queueTotal: Int = 0
) : UiState {
    /** OWN-1: el dueño también atiende (su barbero está activo). */
    val ownerWorks: Boolean get() = catalog.barbers.firstOrNull { it.owner }?.active == true
}

sealed interface CatalogIntent : UiIntent {
    data class TabSelected(val tab: CatalogTab) : CatalogIntent

    data object OpenNewService : CatalogIntent
    data class OpenEditService(val id: String) : CatalogIntent
    data class ServiceNameChanged(val value: String) : CatalogIntent
    data class ServiceDurationChanged(val value: String) : CatalogIntent
    data class ServicePriceChanged(val value: String) : CatalogIntent
    data class ServiceStyleInputChanged(val value: String) : CatalogIntent
    data object AddServiceStyle : CatalogIntent, RepeatableIntent

    /** Sugerencia o chip: lo agrega si no está y lo quita si ya está. */
    data class ToggleServiceStyle(val style: String) : CatalogIntent

    /** MARK-1: «Marcar todos» los cortes de una categoría; si ya estaban todos, los quita. */
    data class ToggleCategoryStyles(val categoryId: String) : CatalogIntent
    data class SetServiceActive(val id: String, val active: Boolean) : CatalogIntent

    data object OpenNewExtra : CatalogIntent
    data class OpenEditExtra(val id: String) : CatalogIntent
    data class ExtraNameChanged(val value: String) : CatalogIntent
    data class ExtraPriceChanged(val value: String) : CatalogIntent
    data class ExtraMinutesChanged(val value: String) : CatalogIntent
    data class ExtraOccupiesChanged(val value: Boolean) : CatalogIntent
    data class ExtraKindChanged(val product: Boolean) : CatalogIntent
    data class SetExtraActive(val id: String, val active: Boolean) : CatalogIntent

    data object OpenSuggestions : CatalogIntent
    data class SuggestionToggled(val index: Int) : CatalogIntent

    data object OpenNewBarber : CatalogIntent
    data class OpenEditBarber(val id: String) : CatalogIntent
    data class BarberNameChanged(val value: String) : CatalogIntent
    data class SetBarberActive(val id: String, val active: Boolean) : CatalogIntent

    /** OWN-1: «Yo también atiendo». */
    data class SetOwnerWorks(val works: Boolean) : CatalogIntent

    data class OpenSchedule(val barberId: String) : CatalogIntent
    data class InviteBarber(val barberId: String) : CatalogIntent
    data class OpenRevokeAccess(val barberId: String) : CatalogIntent

    /** HOY-1: desde «Hoy», abrir directo el horario de un barbero (en cuanto cargue el catálogo). */
    data class EditHoursOf(val barberId: String) : CatalogIntent

    data class DayToggled(val day: DayOfWeek, val enabled: Boolean) : CatalogIntent
    data class DayStartChanged(val day: DayOfWeek, val value: String) : CatalogIntent
    data class DayEndChanged(val day: DayOfWeek, val value: String) : CatalogIntent

    /** Copia el horario de [day] a los demás días que trabaja. */
    data class CopyDayToAll(val day: DayOfWeek) : CatalogIntent

    /** HOR-1: un solo horario para todos los días que trabaja. */
    data class LunchToggled(val on: Boolean) : CatalogIntent
    data class LunchStartChanged(val value: String) : CatalogIntent
    data class LunchEndChanged(val value: String) : CatalogIntent
    data class AllDaysStartChanged(val value: String) : CatalogIntent

    data class AllDaysEndChanged(val value: String) : CatalogIntent

    data class OpenTimeOff(val barberId: String?) : CatalogIntent
    data class TimeOffDateChanged(val value: String) : CatalogIntent
    data class TimeOffWholeDayToggled(val wholeDay: Boolean) : CatalogIntent
    data class TimeOffStartChanged(val value: String) : CatalogIntent
    data class TimeOffEndChanged(val value: String) : CatalogIntent
    data class RemoveTimeOff(val barberId: String, val off: TimeOff) : CatalogIntent

    data object SaveDialog : CatalogIntent
    data object DismissDialog : CatalogIntent
    data object DismissFailure : CatalogIntent
}

sealed interface CatalogEffect : UiEffect {
    /** HOY-1: se cerró (o se guardó) el horario abierto desde «Hoy»: regresar a «Hoy». */
    data object HoursDone : CatalogEffect
}
