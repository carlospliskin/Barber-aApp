package com.barberia.feature.catalog.presentation

import com.barberia.core.common.AppResult
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.StaffRole
import com.barberia.feature.catalog.domain.editor.CatalogResult
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.CatalogError
import com.barberia.feature.catalog.domain.model.CatalogException
import com.barberia.feature.catalog.domain.model.CatalogFailure
import com.barberia.feature.catalog.domain.model.ComboStyle
import com.barberia.feature.catalog.domain.model.ExtraDraft
import com.barberia.feature.catalog.domain.model.Haircuts
import com.barberia.feature.catalog.domain.model.LunchBreak
import com.barberia.feature.catalog.domain.model.ServiceDraft
import com.barberia.feature.catalog.domain.model.ServiceSuggestions
import com.barberia.feature.catalog.domain.model.TimeOff
import com.barberia.feature.catalog.domain.model.TimeRange
import com.barberia.feature.catalog.domain.model.WeeklySchedule
import com.barberia.feature.catalog.domain.repository.TimeOffAppointments
import com.barberia.feature.catalog.domain.usecase.AddBarberUseCase
import com.barberia.feature.catalog.domain.usecase.AddServiceUseCase
import com.barberia.feature.catalog.domain.usecase.AddServicesUseCase
import com.barberia.feature.catalog.domain.usecase.AddTimeOffUseCase
import com.barberia.feature.catalog.domain.usecase.CreateBarberInviteUseCase
import com.barberia.feature.catalog.domain.usecase.ManageExtrasUseCase
import com.barberia.feature.catalog.domain.usecase.ObserveCatalogUseCase
import com.barberia.feature.catalog.domain.usecase.RemoveTimeOffUseCase
import com.barberia.feature.catalog.domain.usecase.RenameBarberUseCase
import com.barberia.feature.catalog.domain.usecase.RevokeBarberAccessUseCase
import com.barberia.feature.catalog.domain.usecase.SetBarberActiveUseCase
import com.barberia.feature.catalog.domain.usecase.SetBarberScheduleUseCase
import com.barberia.feature.catalog.domain.usecase.SetServiceActiveUseCase
import com.barberia.feature.catalog.domain.usecase.ShopCalendar
import com.barberia.feature.catalog.domain.usecase.UpdateServiceUseCase
import com.barberia.feature.catalog.presentation.CatalogDialog.BarberForm
import com.barberia.feature.catalog.presentation.CatalogDialog.Schedule
import com.barberia.feature.catalog.presentation.CatalogDialog.ServiceForm
import com.barberia.feature.catalog.presentation.CatalogDialog.TimeOffForm
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

@OptIn(ExperimentalCoroutinesApi::class)
class CatalogViewModel(
    observeUser: ObserveSessionUserUseCase,
    observeCatalog: ObserveCatalogUseCase,
    private val addService: AddServiceUseCase,
    private val addServices: AddServicesUseCase,
    private val updateService: UpdateServiceUseCase,
    private val setServiceActive: SetServiceActiveUseCase,
    private val addBarber: AddBarberUseCase,
    private val renameBarber: RenameBarberUseCase,
    private val setBarberActive: SetBarberActiveUseCase,
    private val setSchedule: SetBarberScheduleUseCase,
    private val createInvite: CreateBarberInviteUseCase,
    private val addTimeOff: AddTimeOffUseCase,
    private val removeTimeOff: RemoveTimeOffUseCase,
    private val revokeAccess: RevokeBarberAccessUseCase,
    private val calendar: ShopCalendar,
    private val conflicts: TimeOffAppointments,
    private val extras: ManageExtrasUseCase,
    private val setOwnerWorks: com.barberia.feature.catalog.domain.usecase.SetOwnerWorksUseCase
) : MviViewModel<CatalogState, CatalogIntent, CatalogEffect>(CatalogState()) {

    init {
        launchInScope {
            observeUser()
                .onEach { u -> setState { copy(ownerName = u?.displayName.orEmpty()) } }
                .map { u -> u?.staffTenantId to (u?.staffRole == StaffRole.OWNER) }
                .distinctUntilChanged()
                .flatMapLatest { (tenantId, isOwner) ->
                    setState { copy(tenantId = tenantId, canEdit = isOwner && tenantId != null) }
                    // El catch va adentro: un error no corta las actualizaciones siguientes.
                    if (tenantId == null) {
                        emptyFlow()
                    } else {
                        observeCatalog(tenantId).catch { e ->
                            setState { copy(failure = (e as? CatalogException)?.failure ?: CatalogFailure.Unknown(e.message)) }
                        }
                    }
                }
                .collect { c ->
                    setState { copy(catalog = c) }
                    openPendingHours()
                }
        }
    }

    /** HOY-1: abre el horario pedido desde «Hoy» cuando ya está el barbero y el dueño puede editar. */
    private suspend fun openPendingHours() {
        val id = currentState.pendingHours ?: return
        if (!currentState.canEdit || currentState.catalog.barbers.none { it.id == id }) return
        setState { copy(pendingHours = null, directHours = true, tab = CatalogTab.BARBERS) }
        handleIntent(CatalogIntent.OpenSchedule(id))
    }

    /** HOY-1: el horario abierto desde «Hoy» se cerró: avisa para regresar. */
    private suspend fun finishDirectHours() {
        if (!currentState.directHours || currentState.dialog != null) return
        setState { copy(directHours = false) }
        sendEffect(CatalogEffect.HoursDone)
    }

    override suspend fun handleIntent(intent: CatalogIntent) {
        when (intent) {
            is CatalogIntent.TabSelected -> setState { copy(tab = intent.tab) }

            // SVC-2: cerrar uno de los recién agregados pasa al siguiente (se queda con el precio sugerido).
            CatalogIntent.DismissDialog -> {
                if (!openNextQueued()) setState { copy(dialog = null) }
                finishDirectHours()
            }

            is CatalogIntent.EditHoursOf -> {
                setState { copy(pendingHours = intent.barberId) }
                openPendingHours()
            }

            CatalogIntent.DismissFailure -> setState { copy(failure = null) }

            CatalogIntent.OpenNewService -> openIfEditable(ServiceForm())

            is CatalogIntent.OpenEditService -> {
                setState { copy(serviceQueue = emptyList(), queueTotal = 0) }
                serviceForm(intent.id)?.let(::openIfEditable)
            }

            is CatalogIntent.ServiceNameChanged -> editService { copy(name = intent.value, errors = errors - NAME_ERRORS) }

            is CatalogIntent.ServiceDurationChanged ->
                editService { copy(duration = intent.value, errors = errors - CatalogError.DURATION_INVALID) }

            is CatalogIntent.ServicePriceChanged ->
                editService { copy(price = intent.value, errors = errors - CatalogError.PRICE_INVALID) }

            is CatalogIntent.ServiceStyleInputChanged ->
                editService { copy(styleInput = intent.value, errors = errors - CatalogError.STYLES_INVALID) }

            CatalogIntent.AddServiceStyle -> editService {
                val style = styleInput.trim().replace(Regex("\\s+"), " ")
                if (style.isEmpty() || styles.any { it.equals(style, ignoreCase = true) }) {
                    copy(styleInput = "")
                } else if (styles.size >= ServiceDraft.MAX_STYLES) {
                    copy(errors = errors + CatalogError.STYLES_INVALID)
                } else {
                    copy(styles = styles + style, styleInput = "", errors = errors - CatalogError.STYLES_INVALID)
                }
            }

            is CatalogIntent.ToggleServiceStyle -> editService {
                val present = styles.any { it.equals(intent.style, ignoreCase = true) }
                when {
                    present -> copy(
                        styles = styles.filterNot { it.equals(intent.style, ignoreCase = true) },
                        errors = errors - CatalogError.STYLES_INVALID
                    )

                    styles.size >= ServiceDraft.MAX_STYLES -> copy(errors = errors + CatalogError.STYLES_INVALID)

                    else -> copy(styles = styles + intent.style)
                }
            }

            is CatalogIntent.ToggleCategoryStyles -> editService {
                val cuts = Haircuts.categories.find { it.id == intent.categoryId }?.let(Haircuts::cutsOf).orEmpty().map { it.name }
                fun has(name: String) = styles.any { it.equals(name, ignoreCase = true) }
                if (cuts.isNotEmpty() && cuts.all(::has)) {
                    copy(
                        styles = styles.filterNot { s -> cuts.any { it.equals(s, ignoreCase = true) } },
                        errors =
                            errors - CatalogError.STYLES_INVALID
                    )
                } else {
                    val added = styles + cuts.filterNot(::has)
                    val full = added.size > ServiceDraft.MAX_STYLES
                    copy(
                        styles = added.take(ServiceDraft.MAX_STYLES),
                        errors = if (full) errors + CatalogError.STYLES_INVALID else errors - CatalogError.STYLES_INVALID
                    )
                }
            }

            CatalogIntent.OpenNewExtra -> openIfEditable(CatalogDialog.ExtraForm())

            is CatalogIntent.OpenEditExtra -> currentState.catalog.extras.find { it.id == intent.id }?.let {
                openIfEditable(
                    CatalogDialog.ExtraForm(
                        it.id,
                        it.name,
                        it.price.toInput(),
                        it.minutes.toString(),
                        it.occupiesBarber,
                        product = it.isProduct
                    )
                )
            }

            is CatalogIntent.ExtraNameChanged -> editExtra { copy(name = intent.value, errors = errors - NAME_ERRORS) }

            is CatalogIntent.ExtraPriceChanged -> editExtra { copy(price = intent.value, errors = errors - CatalogError.PRICE_INVALID) }

            is CatalogIntent.ExtraMinutesChanged ->
                editExtra { copy(minutes = intent.value, errors = errors - CatalogError.DURATION_INVALID) }

            is CatalogIntent.ExtraOccupiesChanged -> editExtra { copy(occupiesBarber = intent.value) }

            is CatalogIntent.ExtraKindChanged -> editExtra {
                copy(product = intent.product, errors = errors - CatalogError.DURATION_INVALID)
            }

            is CatalogIntent.SetExtraActive -> save { t -> extras.setActive(t, intent.id, intent.active) }

            is CatalogIntent.SetServiceActive ->
                save { t -> setServiceActive(t, intent.id, intent.active) }

            CatalogIntent.OpenSuggestions -> {
                val offered = currentState.catalog.services.filter { it.active }.map { it.name.lowercase() }.toSet()
                openIfEditable(CatalogDialog.Suggestions(ServiceSuggestions.ALL.filterNot { it.name.lowercase() in offered }))
            }

            is CatalogIntent.SuggestionToggled -> setState {
                (dialog as? CatalogDialog.Suggestions)?.let {
                    val selected = if (intent.index in it.selected) it.selected - intent.index else it.selected + intent.index
                    copy(dialog = it.copy(selected = selected, errors = emptySet()))
                } ?: this
            }

            CatalogIntent.OpenNewBarber -> openIfEditable(BarberForm())

            is CatalogIntent.OpenEditBarber -> currentState.catalog.barbers.find { it.id == intent.id }?.let {
                openIfEditable(BarberForm(it.id, it.name))
            }

            is CatalogIntent.BarberNameChanged -> editBarber { copy(name = intent.value, errors = errors - NAME_ERRORS) }

            is CatalogIntent.SetBarberActive -> save { t -> setBarberActive(t, intent.id, intent.active) }

            is CatalogIntent.SetOwnerWorks -> save { t -> setOwnerWorks(t, intent.works, currentState.ownerName) }

            is CatalogIntent.OpenSchedule -> currentState.catalog.barbers.find { it.id == intent.barberId }?.let { b ->
                // COM-1: si todos los días tienen el mismo hueco, es la hora de comida: se edita como un solo turno.
                val lunch = LunchBreak.detect(b.schedule)
                val days = DayOfWeek.entries.associateWith { day ->
                    val ranges = b.schedule.days[day].orEmpty()
                    when {
                        ranges.isEmpty() -> DayDraft()

                        lunch != null -> DayDraft(true, TimeRange.hhmm(ranges.first().startMinute), TimeRange.hhmm(ranges.last().endMinute))

                        else -> DayDraft(
                            true,
                            TimeRange.hhmm(ranges.first().startMinute),
                            TimeRange.hhmm(ranges.first().endMinute),
                            extra = ranges.drop(1)
                        )
                    }
                }
                val form = Schedule(b.id, b.name, days)
                openIfEditable(
                    lunch?.let {
                        form.copy(lunch = true, lunchStart = TimeRange.hhmm(it.startMinute), lunchEnd = TimeRange.hhmm(it.endMinute))
                    }
                        ?: form
                )
            }

            is CatalogIntent.LunchToggled -> editSchedule { copy(lunch = intent.on) }

            is CatalogIntent.LunchStartChanged -> editSchedule { copy(lunchStart = intent.value) }

            is CatalogIntent.LunchEndChanged -> editSchedule { copy(lunchEnd = intent.value) }

            // HOR-1: un día que se prende toma el horario que ya usan los demás.
            is CatalogIntent.DayToggled -> {
                val template = (state.value.dialog as? Schedule)?.days?.toSortedMap()?.values
                    ?.firstOrNull { it.enabled }
                    ?.takeIf { intent.enabled }
                editDay(intent.day) { template?.copy(enabled = true) ?: copy(enabled = intent.enabled) }
            }

            is CatalogIntent.AllDaysStartChanged -> editEnabledDays { copy(start = intent.value) }

            is CatalogIntent.AllDaysEndChanged -> editEnabledDays { copy(end = intent.value) }

            is CatalogIntent.DayStartChanged -> editDay(intent.day) { copy(start = intent.value) }

            is CatalogIntent.DayEndChanged -> editDay(intent.day) { copy(end = intent.value) }

            is CatalogIntent.CopyDayToAll -> setState {
                (dialog as? Schedule)?.let { form ->
                    val source = form.days.getValue(intent.day)
                    val days = form.days.mapValues { (day, d) ->
                        if (day != intent.day && d.enabled) d.copy(start = source.start, end = source.end, extra = source.extra) else d
                    }
                    copy(dialog = form.copy(days = days, errors = emptySet()))
                } ?: this
            }

            is CatalogIntent.OpenTimeOff -> {
                val barber = intent.barberId?.let { id -> currentState.catalog.barbers.find { it.id == id } ?: return }
                val tenantId = currentState.tenantId ?: return
                val today = calendar.today(tenantId)
                openIfEditable(TimeOffForm(barber?.id, barber?.name, date = today.toInput(), minDate = today))
            }

            is CatalogIntent.TimeOffDateChanged -> editTimeOff { copy(date = intent.value) }

            is CatalogIntent.TimeOffWholeDayToggled -> editTimeOff { copy(wholeDay = intent.wholeDay) }

            is CatalogIntent.TimeOffStartChanged -> editTimeOff { copy(start = intent.value) }

            is CatalogIntent.TimeOffEndChanged -> editTimeOff { copy(end = intent.value) }

            is CatalogIntent.RemoveTimeOff -> save { t -> removeTimeOff(t, intent.barberId, intent.off) }

            CatalogIntent.SaveDialog -> saveDialog()

            is CatalogIntent.InviteBarber -> invite(intent.barberId)

            is CatalogIntent.OpenRevokeAccess -> currentState.catalog.barbers.find { it.id == intent.barberId }?.let {
                openIfEditable(CatalogDialog.RevokeAccess(it.id, it.name))
            }
        }
    }

    private suspend fun invite(barberId: String, allowSecond: Boolean = false) {
        val tenantId = currentState.tenantId
        if (!currentState.canEdit || tenantId == null) return
        setState { copy(isSaving = true, failure = null) }
        when (val r = createInvite(tenantId, barberId, allowSecond)) {
            is AppResult.Success -> setState {
                copy(isSaving = false, dialog = CatalogDialog.Invite(r.value.barberName, r.value.code, r.value.expiresAt))
            }

            is AppResult.Failure -> setState {
                val name = catalog.barbers.find { it.id == barberId }?.name.orEmpty()
                if (r.error == CatalogFailure.BarberHasAccount) {
                    copy(isSaving = false, dialog = CatalogDialog.SecondInvite(barberId, name))
                } else {
                    copy(isSaving = false, failure = r.error)
                }
            }
        }
    }

    /** N2-b: el día libre ya se guardó; si choca con citas, se pregunta si cancelarlas. */
    private suspend fun checkConflicts(form: TimeOffForm, off: TimeOff) {
        val tenantId = currentState.tenantId ?: return
        when (val r = conflicts.affected(tenantId, form.barberId, off)) {
            is AppResult.Success -> if (r.value > 0) {
                setState { copy(dialog = CatalogDialog.TimeOffConflicts(form.barberId, form.barberName, off, r.value)) }
            }

            is AppResult.Failure -> setState { copy(failure = r.error) }
        }
    }

    private suspend fun cancelConflicts(d: CatalogDialog.TimeOffConflicts) {
        val tenantId = currentState.tenantId
        if (!currentState.canEdit || tenantId == null || currentState.isSaving) return
        setState { copy(isSaving = true, failure = null) }
        when (val r = conflicts.cancel(tenantId, d.barberId, d.off)) {
            is AppResult.Success -> setState {
                copy(isSaving = false, dialog = d.copy(cancelled = r.value.count, toNotify = r.value.toNotify))
            }

            is AppResult.Failure -> setState { copy(isSaving = false, dialog = null, failure = r.error) }
        }
    }

    private suspend fun revoke(d: CatalogDialog.RevokeAccess) {
        val tenantId = currentState.tenantId
        if (!currentState.canEdit || tenantId == null || currentState.isSaving) return
        setState { copy(isSaving = true, failure = null) }
        when (val r = revokeAccess(tenantId, d.barberId)) {
            is AppResult.Success -> setState { copy(isSaving = false, dialog = d.copy(revoked = r.value)) }
            is AppResult.Failure -> setState { copy(isSaving = false, dialog = null, failure = r.error) }
        }
    }

    // ── Guardar ───────────────────────────────────────────────────────────────

    private suspend fun saveDialog() {
        when (val d = currentState.dialog) {
            is ServiceForm -> {
                val minutes = parseMinutes(d.duration)
                val price = parsePrice(d.price)
                val formErrors = buildSet {
                    if (minutes == null) add(CatalogError.DURATION_INVALID)
                    if (price == null) add(CatalogError.PRICE_INVALID)
                }
                if (formErrors.isNotEmpty()) return setState { copy(dialog = d.copy(errors = formErrors)) }
                // STY-1: una mascarilla o un tinte no llevan cortes (aunque se los hubieran puesto antes).
                val styles = if (Haircuts.offersStyles(d.name)) d.styles else emptyList()
                val draft = ServiceDraft(d.name, minutes!!, price!!, styles)
                save { t -> d.editingId?.let { updateService(t, it, draft) } ?: addService(t, draft) }
                if (currentState.dialog == null && currentState.failure == null) openNextQueued()
            }

            is CatalogDialog.ExtraForm -> {
                val price = parsePrice(d.price)
                val minutes = if (d.product) 0 else d.minutes.trim().ifEmpty { "0" }.toIntOrNull()?.takeIf { it >= 0 }
                val formErrors = buildSet {
                    if (price == null) add(CatalogError.PRICE_INVALID)
                    if (minutes == null) add(CatalogError.DURATION_INVALID)
                }
                if (formErrors.isNotEmpty()) return setState { copy(dialog = d.copy(errors = formErrors)) }
                val draft = ExtraDraft(d.name, price!!, minutes!!, d.occupiesBarber && minutes > 0)
                save { t -> d.editingId?.let { extras.update(t, it, draft) } ?: extras.add(t, draft) }
            }

            is CatalogDialog.Suggestions -> {
                val picked = d.selected.sorted().mapNotNull { d.options.getOrNull(it) }
                if (picked.isEmpty()) return
                save { t -> addServices(t, picked) }
                // SVC-2: en seguida se abre cada uno para poner su precio, duración y cortes.
                if (currentState.dialog == null && currentState.failure == null) {
                    val ids = picked.mapNotNull { p ->
                        currentState.catalog.services.find { it.name.equals(p.name, ignoreCase = true) }?.id
                    }
                    setState { copy(serviceQueue = ids, queueTotal = ids.size) }
                    openNextQueued()
                }
            }

            is BarberForm -> save { t -> d.editingId?.let { renameBarber(t, it, d.name) } ?: addBarber(t, d.name) }

            is Schedule -> {
                val schedule = d.toSchedule()
                    ?: return setState { copy(dialog = d.copy(errors = setOf(CatalogError.SCHEDULE_RANGE_INVALID))) }
                save { t -> setSchedule(t, d.barberId, schedule) }
                if (currentState.failure == null) finishDirectHours()
            }

            is TimeOffForm -> {
                val date = parseDate(d.date)
                    ?: return setState { copy(dialog = d.copy(errors = setOf(CatalogError.DATE_INVALID))) }
                val range = if (d.wholeDay) {
                    null
                } else {
                    val start = parseHour(d.start)
                    val end = parseHour(d.end)
                    if (start == null || end == null) {
                        return setState { copy(dialog = d.copy(errors = setOf(CatalogError.SCHEDULE_RANGE_INVALID))) }
                    }
                    TimeRange(start, end)
                }
                val off = TimeOff(date, range)
                save { t -> addTimeOff(t, d.barberId, off) }
                if (currentState.dialog == null && currentState.failure == null) checkConflicts(d, off)
            }

            is CatalogDialog.TimeOffConflicts -> if (d.cancelled != null) setState { copy(dialog = null) } else cancelConflicts(d)

            is CatalogDialog.RevokeAccess -> if (d.revoked != null) setState { copy(dialog = null) } else revoke(d)

            is CatalogDialog.SecondInvite -> invite(d.barberId, allowSecond = true)

            is CatalogDialog.Invite, null -> setState { copy(dialog = null) }
        }
    }

    /** Ejecuta un guardado. Éxito: cierra el diálogo. Validación: errores en el diálogo. Otro: aviso general. */
    private suspend fun save(action: suspend (tenantId: String) -> CatalogResult<Catalog>) {
        val tenantId = currentState.tenantId
        if (!currentState.canEdit || tenantId == null || currentState.isSaving) return
        setState { copy(isSaving = true, failure = null) }
        val result = action(tenantId)
        setState {
            when (result) {
                is AppResult.Success -> copy(isSaving = false, dialog = null, catalog = result.value)

                is AppResult.Failure -> when (val f = result.error) {
                    is CatalogFailure.Validation -> copy(isSaving = false, dialog = dialog?.withErrors(f.errors))
                    else -> copy(isSaving = false, failure = f)
                }
            }
        }
    }

    // ── Edición de formularios ────────────────────────────────────────────────

    /** SVC-2: abre el siguiente recién agregado; false si ya no queda ninguno. */
    private fun openNextQueued(): Boolean {
        val queue = currentState.serviceQueue
        val next = queue.firstOrNull() ?: return false
        val total = currentState.queueTotal
        setState { copy(serviceQueue = queue.drop(1)) }
        val form = serviceForm(next)?.copy(progress = (total - queue.size + 1) to total, suggestedPrice = true)
            ?: return openNextQueued()
        openIfEditable(form)
        return true
    }

    /** El formulario de un servicio. CB-2: un combo sin cortes trae los que ya ofrece y solo pide las barbas. */
    private fun serviceForm(id: String): ServiceForm? {
        val s = currentState.catalog.services.find { it.id == id } ?: return null
        val combo = ComboStyle.isComboService(s.name)
        val cuts = if (combo) ComboStyle.cutsOffered(currentState.catalog.services) else emptyList()
        val styles = if (cuts.isNotEmpty() && s.styles.none { !ComboStyle.isBeard(it) }) cuts + s.styles else s.styles
        return ServiceForm(
            s.id,
            s.name,
            s.durationMinutes.toString(),
            s.price.toInput(),
            styles,
            cutsFromOtherServices = cuts.isNotEmpty()
        )
    }

    private fun openIfEditable(dialog: CatalogDialog) {
        if (currentState.canEdit) setState { copy(dialog = dialog, failure = null) }
    }

    private fun editExtra(change: CatalogDialog.ExtraForm.() -> CatalogDialog.ExtraForm) =
        setState { (dialog as? CatalogDialog.ExtraForm)?.let { copy(dialog = it.change()) } ?: this }

    private fun editService(change: ServiceForm.() -> ServiceForm) =
        setState { (dialog as? ServiceForm)?.let { copy(dialog = it.change()) } ?: this }

    private fun editBarber(change: BarberForm.() -> BarberForm) =
        setState { (dialog as? BarberForm)?.let { copy(dialog = it.change()) } ?: this }

    private fun editTimeOff(change: TimeOffForm.() -> TimeOffForm) =
        setState { (dialog as? TimeOffForm)?.let { copy(dialog = it.change().copy(errors = emptySet())) } ?: this }

    private fun editEnabledDays(change: DayDraft.() -> DayDraft) = setState {
        (dialog as? Schedule)?.let {
            copy(dialog = it.copy(days = it.days.mapValues { (_, d) -> if (d.enabled) d.change() else d }, errors = emptySet()))
        } ?: this
    }

    private fun editDay(day: DayOfWeek, change: DayDraft.() -> DayDraft) = setState {
        (dialog as? Schedule)?.let {
            copy(dialog = it.copy(days = it.days + (day to it.days.getValue(day).change()), errors = emptySet()))
        } ?: this
    }

    private fun editSchedule(change: Schedule.() -> Schedule) = setState {
        (dialog as? Schedule)?.let { copy(dialog = it.change().copy(errors = emptySet())) } ?: this
    }

    private fun Schedule.toSchedule(): WeeklySchedule? {
        // COM-1: la comida debe ir de menos a más; parte el turno de cada día que trabaja.
        val lunchRange = if (lunch) {
            val s = parseHour(lunchStart) ?: return null
            val e = parseHour(lunchEnd) ?: return null
            TimeRange(s, e).takeIf { it.isValid } ?: return null
        } else {
            null
        }
        val ranges = days.filterValues { it.enabled }.mapValues { (_, d) ->
            val start = parseHour(d.start) ?: return null
            val end = parseHour(d.end) ?: return null
            val day = TimeRange(start, end)
            (lunchRange?.let { LunchBreak.apply(day, it) } ?: listOf(day)) + d.extra
        }
        return WeeklySchedule(ranges)
    }

    private fun CatalogDialog.withErrors(errors: Set<CatalogError>): CatalogDialog = when (this) {
        is ServiceForm -> copy(errors = errors)
        is CatalogDialog.ExtraForm -> copy(errors = errors)
        is BarberForm -> copy(errors = errors)
        is CatalogDialog.Suggestions -> copy(errors = errors)
        is Schedule -> copy(errors = errors)
        is CatalogDialog.Invite -> copy(errors = errors)
        is CatalogDialog.RevokeAccess -> copy(errors = errors)
        is CatalogDialog.SecondInvite -> copy(errors = errors)
        is CatalogDialog.TimeOffConflicts -> copy(errors = errors)
        is TimeOffForm -> copy(errors = errors)
    }

    private companion object {
        val NAME_ERRORS = setOf(CatalogError.NAME_REQUIRED, CatalogError.NAME_TOO_LONG, CatalogError.NAME_DUPLICATED)
    }
}
