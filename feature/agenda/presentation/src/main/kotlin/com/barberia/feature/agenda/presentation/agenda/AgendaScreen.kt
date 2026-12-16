package com.barberia.feature.agenda.presentation.agenda

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.designsystem.component.BarberAppointmentRow
import com.barberia.core.designsystem.component.BarberChip
import com.barberia.core.designsystem.component.BarberDayTile
import com.barberia.core.designsystem.component.BarberFailureDialog
import com.barberia.core.designsystem.component.BarberFormDialog
import com.barberia.core.designsystem.component.BarberHaircutBadge
import com.barberia.core.designsystem.component.BarberMetricCard
import com.barberia.core.designsystem.component.BarberNotice
import com.barberia.core.designsystem.component.BarberReceipt
import com.barberia.core.designsystem.component.BarberStatus
import com.barberia.core.designsystem.component.BarberTopBar
import com.barberia.core.designsystem.component.HaircutIcons
import com.barberia.core.designsystem.component.ReceiptLine
import com.barberia.core.designsystem.component.StatusTone
import com.barberia.core.designsystem.tap.TextButton
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.ClientTrust
import com.barberia.feature.booking.domain.usecase.AddTipUseCase
import com.barberia.feature.booking.presentation.R
import com.barberia.feature.booking.presentation.common.TrustTag
import com.barberia.feature.booking.presentation.common.dayParts
import com.barberia.feature.booking.presentation.common.haircut
import com.barberia.feature.booking.presentation.common.messageRes
import com.barberia.feature.booking.presentation.common.shortLabel
import com.barberia.feature.booking.presentation.common.whatsAppLink
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.model.TimeRange
import java.time.LocalDate
import org.koin.androidx.compose.koinViewModel

@Composable
fun AgendaRoute(
    /** NAV-3: null cuando la agenda es una pestaña del dueño (sin flecha). */
    onBack: (() -> Unit)?,
    onAddWalkIn: () -> Unit,
    onAddInGap: (date: LocalDate, barberId: String, minute: Int) -> Unit = { _, _, _ -> },
    onMove: (Appointment) -> Unit = {},
    /** PEND-1: desde «Hoy» la agenda abre en el día de la cita sin marcar. */
    initialDate: LocalDate? = null,
    /** NAV-3: como pestaña, sin [initialDate] vuelve a hoy (su ViewModel recuerda el último día visto). */
    openToday: Boolean = false,
    title: String? = null,
    viewModel: AgendaViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var jumped by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val loaded = state.date != null
    androidx.compose.runtime.LaunchedEffect(loaded) {
        if (loaded && !jumped && (initialDate != null || openToday)) {
            jumped = true
            viewModel.onIntent(initialDate?.let { AgendaIntent.SelectDate(it) } ?: AgendaIntent.Today)
        }
    }
    AgendaScreen(state, viewModel::onIntent, onBack, onAddWalkIn, onAddInGap, onMove, title)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgendaScreen(
    state: AgendaState,
    onIntent: (AgendaIntent) -> Unit,
    /** NAV-3: null cuando la agenda es una pestaña del dueño (sin flecha). */
    onBack: (() -> Unit)?,
    onAddWalkIn: () -> Unit = {},
    onAddInGap: (date: LocalDate, barberId: String, minute: Int) -> Unit = { _, _, _ -> },
    onMove: (Appointment) -> Unit = {},
    /** NAV-4: el título sigue a la pestaña («Mi agenda» del barbero); sin él, «Agenda». */
    title: String? = null
) {
    val canAdd = !state.noAccess && state.tenantId != null // A16-d
    val fab = androidx.compose.runtime.remember { FabCollapse() } // SMALL-1-b
    Scaffold(
        modifier = Modifier.nestedScroll(fab),
        topBar = {
            BarberTopBar(title ?: stringResource(R.string.agenda_title), onBack) {
                if (state.date != state.today) {
                    TextButton(onClick = { onIntent(AgendaIntent.Today) }) { Text(stringResource(R.string.agenda_today)) }
                }
            }
        },
        // N1: quien llama o llega al local, siempre a la mano
        floatingActionButton = {
            if (canAdd) {
                // SMALL-1-b: al bajar la lista queda solo el + (no tapa renglones); el texto vuelve al subir.
                // El nombre va en el botón (TalkBack y Maestro lo encuentran igual encogido o con texto).
                val label = stringResource(R.string.agenda_add_walkin)
                ExtendedFloatingActionButton(
                    text = { Text(label) },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    onClick = onAddWalkIn,
                    expanded = fab.expanded,
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = label
                        role = Role.Button
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        val gapAction = if (canAdd) onAddInGap else null
        // R-2: con ancho «Expanded» de WindowSizeClass (≥ 840 dp) van dos paneles. Se mide el espacio de la pantalla
        // y no la ventana, así también responde a pantalla dividida.
        androidx.compose.runtime.CompositionLocalProvider(LocalOnMove provides onMove) {
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.padding(padding)) {
                if (maxWidth >= TWO_PANE_MIN_WIDTH) {
                    Row(Modifier.fillMaxSize()) {
                        AgendaContent(state, onIntent, Modifier.weight(LIST_WEIGHT).testTag("agenda-list"), gapAction, listOnly = true)
                        AgendaDetail(state, onIntent, Modifier.weight(1f - LIST_WEIGHT))
                    }
                } else {
                    AgendaContent(state, onIntent, Modifier, gapAction)
                }
            }
        }
    }
}

private val TWO_PANE_MIN_WIDTH = 840.dp

/** MOV-1: «Mover» abre agendar con la cita (llega hasta cada tarjeta sin pasar por todas las funciones). */
private val LocalOnMove = androidx.compose.runtime.staticCompositionLocalOf<(Appointment) -> Unit> { {} }
private const val LIST_WEIGHT = 0.45f

/** R-2: panel derecho de la tableta: la cita elegida con todas sus acciones. */
@Composable
private fun AgendaDetail(state: AgendaState, onIntent: (AgendaIntent) -> Unit, modifier: Modifier) {
    Column(
        modifier.fillMaxSize().testTag("agenda-detail").verticalScroll(rememberScrollState())
            .padding(start = 8.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val a = state.selected
        if (a == null) {
            Text(
                stringResource(R.string.agenda_detail_empty),
                Modifier.padding(top = 24.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            FullCard(a, state, highlight = a in state.sections.current, onIntent = onIntent)
        }
    }
}

@Composable
private fun FullCard(a: Appointment, state: AgendaState, highlight: Boolean, onIntent: (AgendaIntent) -> Unit) {
    val onMove = LocalOnMove.current
    AgendaCard(
        a,
        highlight = highlight,
        busy = state.busyId == a.id,
        canComplete = state.canComplete(a),
        canNoShow = state.canNoShow(a),
        canCancel = state.canCancel(a),
        canUndo = state.canUndo(a),
        canAddExtras = state.canAddExtras(a),
        canApprove = state.canApprove(a),
        whatsApp = state.whatsAppNumber(a),
        shopName = state.shopName,
        trust = state.trustOf(a),
        now = state.now,
        onIntent = onIntent,
        canMove = state.canMove(a),
        onMove = { onMove(a) },
        canDelay = state.canDelay(a)
    )
}

/** R-2: una línea por cita en la lista de la tableta; tocarla la muestra en el detalle. DS-3: es la «FilaCita». */
@Composable
private fun AgendaListRow(a: Appointment, selected: Boolean, highlight: Boolean, onSelect: () -> Unit) {
    BarberAppointmentRow(
        time = TimeRange.label(a.startMinute),
        title = if (a.isFromDeletedAccount) stringResource(R.string.agenda_deleted_account) else a.clientName,
        detail = "${a.serviceLabel} · ${a.barberName}",
        status = statusText(a),
        tone = statusTone(a.status),
        selected = selected,
        highlight = highlight,
        onClick = onSelect
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AgendaContent(
    state: AgendaState,
    onIntent: (AgendaIntent) -> Unit,
    modifier: Modifier,
    onAddInGap: ((LocalDate, String, Int) -> Unit)? = null,
    /** R-2: en tableta, una línea por cita (el detalle va a la derecha). */
    listOnly: Boolean = false
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        WeekStrip(state, onIntent)
        if (state.showFilter) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    BarberChip(stringResource(R.string.agenda_all), state.barberFilter == null, {
                        onIntent(AgendaIntent.FilterBarber(null))
                    })
                }
                items(state.barbers, key = { it.id }) { b ->
                    BarberChip(b.name, state.barberFilter == b.id, { onIntent(AgendaIntent.FilterBarber(b.id)) })
                }
            }
        }
        // MOV-2: barbero enfermo: sus citas del día pasan a otro en un paso.
        if (state.reassignTargets.isNotEmpty()) {
            com.barberia.core.designsystem.tap.OutlinedButton(onClick = { onIntent(AgendaIntent.OpenReassign) }) {
                Text(stringResource(R.string.agenda_reassign))
            }
        }
        state.reassignResult?.let { ReassignNotice(it, onIntent) }
        ReassignDialog(state, onIntent)
        state.shiftResult?.let { ShiftNotice(it, onIntent) }
        DelayDialog(state, onIntent)
        TipDialog(state, onIntent)
        val s = state.summary
        // AG-1: tres números del día de un vistazo.
        // DS-3: «TarjetaMetrica» del lienzo, en tamaño compacto para que quepan tres.
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val m = Modifier.weight(1f).fillMaxHeight()
            BarberMetricCard(stringResource(R.string.agenda_stat_appointments), s.total.toString(), m, compact = true)
            BarberMetricCard(stringResource(R.string.agenda_stat_earned), s.earned.label, m, compact = true)
            BarberMetricCard(stringResource(R.string.agenda_stat_to_collect), s.toCollect.label, m, compact = true)
        }
        if (s.completed + s.noShows > 0) {
            Text(
                stringResource(R.string.agenda_summary, s.completed, s.noShows),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
        BarberFailureDialog(state.failure, { onIntent(AgendaIntent.DismissFailure) }) { stringResource(it.messageRes()) } // NET-2
        // F7-9: sin red, el mismo botón vuelve a intentar lo que falló.
        if (state.retry != null) {
            com.barberia.core.designsystem.tap.OutlinedButton(onClick = { onIntent(AgendaIntent.Retry) }) {
                Text(stringResource(R.string.agenda_retry))
            }
        }
        state.penaltyNotice?.let { n ->
            Text(
                pluralStringResource(R.plurals.agenda_penalty_notice, n.cancelledFuture, n.cancelledFuture),
                color = MaterialTheme.colorScheme.tertiary
            )
            if (state.hasPendingCancellations) {
                Text(stringResource(R.string.agenda_penalty_pending, n.failedToCancel), color = MaterialTheme.colorScheme.tertiary)
            }
        }
        // F7-2-b: al deshacer el no-show vuelven las citas que la penalización canceló.
        state.restoreNotice?.let { r ->
            if (r.restored > 0) {
                Text(
                    pluralStringResource(R.plurals.agenda_restored_notice, r.restored, r.restored),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (r.slotTaken > 0) {
                Text(
                    pluralStringResource(R.plurals.agenda_restore_taken, r.slotTaken, r.slotTaken),
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
        if (state.appointments.isEmpty()) EmptyDay()
        // AG-6: lo libre va arriba, con cuántos cortes caben (antes salía entre las citas de «Después»).
        FreeCard(state, onAddInGap)
        AddExtrasDialog(state, onIntent)
        val sections = state.sections
        listOf(
            R.string.agenda_section_now to sections.current,
            R.string.agenda_section_next to sections.upcoming,
            R.string.agenda_section_done to sections.done
        ).forEach { (title, list) ->
            if (list.isNotEmpty()) {
                Text(stringResource(title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                // AG-4: lo ya hecho va en una lista corrida (una línea por cita), no en tarjetas grandes.
                if (list === sections.done) {
                    DoneList(list, state, onIntent)
                    return@forEach
                }
                list.forEach {
                    if (listOnly) {
                        AgendaListRow(it, state.selected?.id == it.id, list === sections.current) { onIntent(AgendaIntent.Select(it.id)) }
                    } else {
                        FullCard(it, state, highlight = list === sections.current, onIntent = onIntent)
                    }
                }
            }
        }
    }
}

/**
 * AG-6: «Libre hoy» arriba de las citas: cuántos cortes caben en lo que queda y, con un barbero a la vista, sus
 * huecos con «+ Agendar». Con varios barberos solo el total y la pista de elegir uno.
 */
@Composable
private fun FreeCard(state: AgendaState, onAddInGap: ((LocalDate, String, Int) -> Unit)?) {
    val free = state.freeTime ?: return
    val cs = MaterialTheme.colorScheme
    OutlinedCard(
        Modifier.fillMaxWidth().testTag("free-card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = cs.background)
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)) {
            Text(
                pluralStringResource(R.plurals.agenda_free_title, free.fits, free.fits),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                stringResource(R.string.agenda_free_detail, durationLabel(free.minutes), free.serviceMinutes),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
            val barber = state.gapBarber
            val date = state.date
            if (barber == null || date == null || onAddInGap == null) {
                if (state.showFilter && onAddInGap != null) {
                    Text(
                        stringResource(R.string.agenda_free_pick_barber),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                return@Column
            }
            state.gaps.forEach { g -> GapRow(g, state.fitsIn(g)) { onAddInGap(date, barber.id, g.startMinute) } }
        }
    }
}

@Composable
private fun durationLabel(minutes: Int) = if (minutes >= 60 && minutes % 60 == 0) {
    stringResource(R.string.agenda_gap_hours_exact, minutes / 60)
} else if (minutes >= 60) {
    stringResource(R.string.agenda_gap_hours, minutes / 60, minutes % 60)
} else {
    stringResource(R.string.agenda_gap_minutes, minutes)
}

/** AG-5: un hueco libre del barbero, con «+ Agendar» que abre agendar con el día, el barbero y la hora puestos. */
@Composable
private fun GapRow(gap: TimeRange, fits: Int, onAdd: () -> Unit) {
    run {
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.agenda_gap, TimeRange.label(gap.startMinute), TimeRange.label(gap.endMinute)),
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    pluralStringResource(R.plurals.agenda_gap_fits, fits, fits),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onAdd) { Text(stringResource(R.string.agenda_gap_add)) }
        }
    }
}

/** PROD-2: elegir los productos que se agregan a la cita; el total nuevo se ve antes de confirmar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddExtrasDialog(state: AgendaState, onIntent: (AgendaIntent) -> Unit) {
    val a = state.addingExtrasTo ?: return
    val chosen = state.extras.filter { it.id in state.draftExtraIds }
    val total = Money(a.price.cents + chosen.sumOf { it.price.cents })
    BarberFormDialog(
        title = stringResource(R.string.agenda_add_extra_title, a.clientName),
        onDismiss = { onIntent(AgendaIntent.DismissAddExtras) },
        confirmText = stringResource(R.string.agenda_add_extra_confirm, total.label),
        onConfirm = { onIntent(AgendaIntent.ConfirmAddExtras) },
        dismissText = stringResource(R.string.agenda_add_extra_cancel),
        confirmEnabled = chosen.isNotEmpty(),
        subtitle = stringResource(R.string.agenda_add_extra_with, TimeRange.label(a.startMinute), a.barberName),
        icon = Icons.Filled.ShoppingCart
    ) {
        // UI-3: desglose en vivo: servicio, lo que ya traía y lo que se agrega; el total en grande.
        val service = Money(a.price.cents - a.extras.sumOf { it.price.cents })
        BarberReceipt(
            lines = listOf(ReceiptLine(a.serviceLabel, service.label)) +
                a.extras.map { ReceiptLine(it.name, it.price.label) } +
                chosen.map { ReceiptLine("+ ${it.name}", it.price.label) },
            totalLabel = stringResource(R.string.agenda_add_extra_total),
            total = total.label
        )
        // PROD-2-b: lo que ya traía se puede quitar si se agregó por error (uno a la vez).
        if (a.extras.isNotEmpty()) {
            Text(
                stringResource(R.string.agenda_remove_extra_title).uppercase(),
                Modifier.padding(top = 16.dp, bottom = 8.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                a.extras.forEachIndexed { i, e ->
                    val cd = stringResource(R.string.agenda_remove_extra_cd, e.name)
                    InputChip(
                        selected = false,
                        onClick = { onIntent(AgendaIntent.RemoveExtra(i)) },
                        label = { Text(stringResource(R.string.agenda_extra_option, e.name, e.price.label)) },
                        trailingIcon = { Icon(Icons.Filled.Close, cd, Modifier.size(16.dp)) }
                    )
                }
            }
        }
        Text(
            stringResource(R.string.agenda_add_extra_pick).uppercase(),
            Modifier.padding(top = 16.dp, bottom = 8.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.extras.forEach { e ->
                val label = stringResource(R.string.agenda_extra_option, e.name, e.price.label)
                BarberChip(
                    // AG-7: de una vez cuántas piezas quedan (si el dueño las controla).
                    state.stockLeft(e)?.let { stringResource(R.string.sales_counter_left, label, it) } ?: label,
                    e.id in state.draftExtraIds,
                    { onIntent(AgendaIntent.ToggleDraftExtra(e.id)) }
                )
            }
        }
    }
}

/** AG-2: mes con flechas para cambiar de semana y los 7 días tocables, con "hoy" marcado. */
@Composable
private fun WeekStrip(state: AgendaState, onIntent: (AgendaIntent) -> Unit) {
    val date = state.date ?: return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            date.format(MONTH).replaceFirstChar(Char::uppercase),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = { onIntent(AgendaIntent.SelectDate(date.minusWeeks(1))) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.agenda_prev_week))
        }
        IconButton(onClick = { onIntent(AgendaIntent.SelectDate(date.plusWeeks(1))) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.agenda_next_week))
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        state.week.forEach { d ->
            val parts = d.dayParts(state.today ?: d)
            BarberDayTile(
                weekday = parts.weekday,
                day = parts.day,
                month = if (d == state.today) stringResource(R.string.agenda_today_short) else parts.month,
                selected = d == date,
                onClick = { onIntent(AgendaIntent.SelectDate(d)) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun EmptyDay() {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.DateRange, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.agenda_empty), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(R.string.agenda_empty_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

private val MONTH = java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.forLanguageTag("es-MX"))

/**
 * AG-3: tarjeta de cita compacta. Hora grande a la izquierda (con una barra del color del estado), quién y qué
 * en medio, precio y estado a la derecha. Las acciones solo aparecen mientras la cita sigue reservada; lo ya
 * hecho se atenúa para que resalte lo que falta.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AgendaCard(
    a: Appointment,
    highlight: Boolean,
    busy: Boolean,
    canComplete: Boolean,
    canNoShow: Boolean,
    canCancel: Boolean,
    canUndo: Boolean,
    canAddExtras: Boolean,
    canApprove: Boolean,
    whatsApp: String?,
    shopName: String?,
    trust: ClientTrust?,
    now: java.time.Instant,
    onIntent: (AgendaIntent) -> Unit,
    canMove: Boolean = false,
    onMove: () -> Unit = {},
    canDelay: Boolean = false
) {
    val cs = MaterialTheme.colorScheme
    val booked = a.isActive // NS-3: una cita pedida también lleva acciones (aprobar / rechazar)
    val statusColor = when (a.status) {
        AppointmentStatus.BOOKED -> if (highlight) cs.primary else cs.onSurfaceVariant
        AppointmentStatus.COMPLETED -> cs.primary
        AppointmentStatus.NO_SHOW -> cs.error
        AppointmentStatus.CANCELLED -> cs.outlineVariant
        AppointmentStatus.PENDING -> cs.tertiary
    }
    Card(
        Modifier.fillMaxWidth().alpha(if (booked) 1f else 0.72f),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceVariant, contentColor = cs.onSurface),
        border = if (highlight) BorderStroke(1.5.dp, cs.primary) else null
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(4.dp).fillMaxHeight().background(statusColor))
            Column(Modifier.padding(start = 12.dp, top = 10.dp, end = 14.dp, bottom = if (booked) 0.dp else 10.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.width(58.dp)) {
                        Text(
                            TimeRange.label(a.startMinute),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface
                        )
                        Text(TimeRange.label(a.endMinute), style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                    Column(Modifier.weight(1f)) {
                        val who = if (a.isFromDeletedAccount) stringResource(R.string.agenda_deleted_account) else a.clientName
                        Text(
                            who,
                            style = MaterialTheme.typography.titleSmall,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${a.serviceLabel} · ${a.barberName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (a.isWalkIn) {
                            Text(
                                listOfNotNull(stringResource(R.string.agenda_walkin_tag), a.clientPhone).joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.tertiary
                            )
                        }
                        if (booked) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                trust?.let { TrustTag(it) }
                                // NS-2: si el cliente confirmó que viene (o aún no, en las 3 h previas).
                                when {
                                    a.confirmedAt != null -> Text(
                                        stringResource(R.string.agenda_confirmed),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = cs.primary
                                    )

                                    a.awaitsConfirmation(now) -> Text(
                                        stringResource(R.string.agenda_unconfirmed),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                            }
                            // NOTE-1: la nota que dejó al reservar.
                            a.note?.let { n ->
                                Text(
                                    stringResource(R.string.agenda_note, n),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                            // LATE-1: el cliente avisó que llega tarde.
                            a.late?.let { l ->
                                Text(
                                    stringResource(R.string.agenda_late, l.minutes),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.error
                                )
                            }
                            // NS-4: el cliente avisó que va en camino (solo minutos: no se sabe dónde está).
                            a.onTheWay?.let { ot ->
                                val left = ot.minutesLeft(now)
                                Text(
                                    if (left >
                                        0
                                    ) {
                                        stringResource(R.string.agenda_on_the_way, left)
                                    } else {
                                        stringResource(R.string.agenda_on_the_way_arriving)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.tertiary
                                )
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            a.price.label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface
                        )
                        StatusPill(a.status)
                    }
                    // R-17-c: el barbero ve de un vistazo el corte que pidió.
                    a.haircut()?.let { cut ->
                        HaircutIcons.small(cut.id)?.let { BarberHaircutBadge(it, cut.name, Modifier.padding(start = 8.dp)) }
                    }
                }
                // PROD-1-b: qué extras lleva (el barbero sabe qué vender o preparar).
                if (a.extras.isNotEmpty()) {
                    FlowRow(Modifier.padding(start = 58.dp, top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        a.extras.forEach { e ->
                            Surface(shape = MaterialTheme.shapes.small, color = cs.surface) {
                                Text(
                                    stringResource(R.string.agenda_extra, e.name),
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
                if (booked) {
                    FlowRow(Modifier.padding(start = 46.dp)) {
                        // NS-3: cita pedida por un cliente con faltas: se aprueba o se rechaza (libera el horario).
                        if (canApprove) {
                            TextButton(onClick = { onIntent(AgendaIntent.Approve(a.id)) }, enabled = !busy) {
                                Text(stringResource(R.string.agenda_approve))
                            }
                        }
                        // U7: solo se ofrece cuando ya se puede (antes daba error).
                        if (canComplete) {
                            TextButton(onClick = { onIntent(AgendaIntent.Complete(a.id)) }, enabled = !busy) {
                                Text(stringResource(R.string.agenda_complete))
                            }
                        }
                        if (canNoShow) {
                            TextButton(onClick = { onIntent(AgendaIntent.NoShow(a.id)) }, enabled = !busy) {
                                Text(stringResource(R.string.agenda_no_show))
                            }
                        }
                        // PROD-2: productos que se venden al cobrar
                        if (canAddExtras) {
                            TextButton(onClick = { onIntent(AgendaIntent.OpenAddExtras(a.id)) }, enabled = !busy) {
                                Text(stringResource(R.string.agenda_add_extra))
                            }
                        }
                        if (whatsApp != null) WhatsAppButton(a, whatsApp, shopName)
                        // MOV-1: cambiar hora, barbero, día o servicio (el cliente sigue siendo el mismo).
                        if (canMove) {
                            TextButton(onClick = onMove, enabled = !busy) { Text(stringResource(R.string.agenda_move)) }
                        }
                        // TARDE-1: va tarde (esta o el cliente): se recorre lo que se encima.
                        if (canDelay) {
                            TextButton(onClick = { onIntent(AgendaIntent.OpenDelay(a.id)) }, enabled = !busy) {
                                Text(stringResource(R.string.agenda_delay))
                            }
                        }
                        if (canCancel) {
                            TextButton(onClick = { onIntent(AgendaIntent.Cancel(a.id)) }, enabled = !busy) {
                                Text(stringResource(if (a.isPending) R.string.agenda_reject else R.string.booking_cancel), color = cs.error)
                            }
                        }
                    }
                } else if (canUndo) {
                    // F7-2: corregir un toque por error (solo el dueño, 15 min)
                    TextButton(onClick = {
                        onIntent(AgendaIntent.Undo(a.id))
                    }, enabled = !busy, modifier = Modifier.padding(start = 46.dp)) {
                        Text(stringResource(R.string.agenda_undo))
                    }
                }
            }
        }
    }
}

/** TARDE-1: ¿cuánto se atrasa? Muestra antes de confirmar qué citas se recorren y a qué hora. */
@Composable
private fun DelayDialog(state: AgendaState, onIntent: (AgendaIntent) -> Unit) {
    val a = state.delaying ?: return
    var minutes by androidx.compose.runtime.saveable.rememberSaveable(a.id) {
        androidx.compose.runtime.mutableIntStateOf(DELAY_OPTIONS.first())
    }
    val plan = state.delayPreview(minutes)
    BarberFormDialog(
        title = stringResource(R.string.agenda_delay_title, a.clientName),
        onDismiss = { onIntent(AgendaIntent.DismissDelay) },
        confirmText = pluralStringResource(R.plurals.agenda_delay_confirm, plan.size, plan.size),
        onConfirm = { onIntent(AgendaIntent.DelayBy(minutes)) },
        dismissText = stringResource(R.string.agenda_add_extra_cancel),
        confirmEnabled = plan.isNotEmpty() && !state.shifting,
        saving = state.shifting,
        subtitle = stringResource(R.string.agenda_delay_hint)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DELAY_OPTIONS.forEach { m ->
                    BarberChip(stringResource(R.string.agenda_delay_minutes, m), m == minutes, { minutes = m })
                }
            }
            if (plan.isEmpty()) {
                Text(stringResource(R.string.agenda_delay_nothing), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            plan.forEach { (appt, start) ->
                Text(
                    stringResource(
                        R.string.agenda_delay_line,
                        TimeRange.label(appt.startMinute),
                        TimeRange.label(start),
                        appt.clientName
                    )
                )
            }
            if (state.shifting) Text(stringResource(R.string.agenda_delay_busy), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** PROP-1: cantidades rápidas (pesos). */
private val TIP_OPTIONS = listOf(20, 50, 100)

/** PROP-1: propina de una cita atendida: una cantidad rápida u otra escrita. */
@Composable
private fun TipDialog(state: AgendaState, onIntent: (AgendaIntent) -> Unit) {
    val a = state.tipping ?: return
    var text by androidx.compose.runtime.saveable.rememberSaveable(a.id) { mutableStateOf(TIP_OPTIONS[1].toString()) }
    val pesos = text.toIntOrNull()
    val valid = pesos != null && pesos * 100L in AddTipUseCase.MIN_CENTS..AddTipUseCase.MAX_CENTS
    BarberFormDialog(
        title = stringResource(R.string.agenda_tip_title, a.clientName),
        onDismiss = { onIntent(AgendaIntent.DismissTip) },
        confirmText = stringResource(R.string.agenda_tip_confirm),
        onConfirm = { pesos?.let { onIntent(AgendaIntent.TipPesos(it)) } },
        dismissText = stringResource(R.string.agenda_add_extra_cancel),
        confirmEnabled = valid,
        subtitle = stringResource(R.string.agenda_tip_hint, a.barberName)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TIP_OPTIONS.forEach { p ->
                    BarberChip(stringResource(R.string.agenda_tip_option, p), pesos == p, { text = p.toString() })
                }
            }
            com.barberia.core.designsystem.component.BarberTextField(
                value = text,
                onValueChange = { v -> text = v.filter(Char::isDigit).take(4) },
                label = stringResource(R.string.agenda_tip_other),
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                error = if (text.isNotEmpty() && !valid) stringResource(R.string.agenda_tip_range) else null
            )
        }
    }
}

/** TARDE-1: cuántas se recorrieron y cuáles se quedaron. */
@Composable
private fun ShiftNotice(r: ShiftResult, onIntent: (AgendaIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (r.moved > 0) {
            Text(pluralStringResource(R.plurals.agenda_delay_moved, r.moved, r.moved), color = MaterialTheme.colorScheme.primary)
        }
        if (r.notMoved.isNotEmpty()) {
            val list = r.notMoved.sortedBy { it.startMinute }.joinToString { "${TimeRange.label(it.startMinute)} ${it.clientName}" }
            Text(stringResource(R.string.agenda_delay_left, list), color = MaterialTheme.colorScheme.tertiary)
        }
        TextButton(onClick = { onIntent(AgendaIntent.DismissFailure) }) { Text(stringResource(R.string.agenda_reassign_ok)) }
    }
}

/** MOV-2: ¿a quién le pasas las citas? Solo los que trabajan ese día. */
@Composable
private fun ReassignDialog(state: AgendaState, onIntent: (AgendaIntent) -> Unit) {
    if (!state.reassignOpen) return
    val from = state.barbers.find { it.id == state.barberFilter }?.name.orEmpty()
    BarberFormDialog(
        title = stringResource(R.string.agenda_reassign_title, from),
        onDismiss = { onIntent(AgendaIntent.DismissReassign) },
        confirmText = null,
        onConfirm = {},
        dismissText = stringResource(R.string.agenda_add_extra_cancel),
        subtitle = stringResource(R.string.agenda_reassign_hint)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.reassigning) {
                Text(stringResource(R.string.agenda_reassign_busy), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            state.reassignTargets.forEach { b ->
                com.barberia.core.designsystem.tap.OutlinedButton(
                    onClick = { onIntent(AgendaIntent.ReassignTo(b.id)) },
                    enabled = !state.reassigning,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(b.name) }
            }
        }
    }
}

/** MOV-2: cuántas se pasaron y cuáles se quedaron (siguen en la lista con «Mover» para hacerlo a mano). */
@Composable
private fun ReassignNotice(r: ReassignResult, onIntent: (AgendaIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (r.moved > 0) {
            Text(
                pluralStringResource(R.plurals.agenda_reassign_moved, r.moved, r.moved, r.toName),
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (r.notMoved.isNotEmpty()) {
            val list = r.notMoved.joinToString { "${TimeRange.label(it.startMinute)} ${it.clientName}" }
            Text(
                pluralStringResource(R.plurals.agenda_reassign_left, r.notMoved.size, r.toName, list),
                color = MaterialTheme.colorScheme.tertiary
            )
        }
        TextButton(onClick = { onIntent(AgendaIntent.DismissFailure) }) { Text(stringResource(R.string.agenda_reassign_ok)) }
    }
}

/** AG-4: citas ya hechas en una sola tarjeta: hora, quién y qué, precio y estado en una fila de ~52 dp. */
@Composable
private fun DoneList(list: List<Appointment>, state: AgendaState, onIntent: (AgendaIntent) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = cs.surfaceVariant, contentColor = cs.onSurface)) {
        list.forEachIndexed { i, a ->
            if (i > 0) HorizontalDivider(Modifier.padding(start = 70.dp), color = cs.outlineVariant.copy(alpha = 0.4f))
            val color = when (a.status) {
                AppointmentStatus.COMPLETED -> BarberTheme.tokens.exito
                AppointmentStatus.NO_SHOW -> cs.error
                else -> cs.onSurfaceVariant
            }
            // AG-6: atendida en verde muy suave, no vino en rojo muy suave.
            val tint = when (a.status) {
                AppointmentStatus.COMPLETED -> BarberTheme.tokens.exitoSuave.copy(alpha = 0.55f)
                AppointmentStatus.NO_SHOW -> BarberTheme.tokens.peligroSuave.copy(alpha = 0.8f)
                else -> androidx.compose.ui.graphics.Color.Transparent
            }
            Row(
                Modifier.fillMaxWidth().background(tint).padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    TimeRange.label(a.startMinute),
                    Modifier.width(56.dp),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurfaceVariant
                )
                Column(Modifier.weight(1f)) {
                    val who = if (a.isFromDeletedAccount) stringResource(R.string.agenda_deleted_account) else a.clientName
                    Text(
                        who,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${a.serviceLabel} · ${a.barberName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (state.canUndo(a)) {
                    TextButton(onClick = { onIntent(AgendaIntent.Undo(a.id)) }, enabled = state.busyId != a.id) {
                        Text(stringResource(R.string.agenda_undo), style = MaterialTheme.typography.labelMedium)
                    }
                }
                // AG-6: la propina, discreta: un «+$» pequeño y apagado (antes un botón «Propina»).
                if (state.canTip(a)) {
                    val tipCd = stringResource(R.string.agenda_tip)
                    TextButton(
                        onClick = { onIntent(AgendaIntent.OpenTip(a.id)) },
                        enabled = state.busyId != a.id,
                        modifier = Modifier.semantics { contentDescription = tipCd }.alpha(0.55f)
                    ) {
                        Text(
                            stringResource(R.string.agenda_tip_short),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        a.price.label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (a.status == AppointmentStatus.COMPLETED) cs.onSurface else cs.onSurfaceVariant,
                        textDecoration = if (a.status == AppointmentStatus.COMPLETED) null else TextDecoration.LineThrough
                    )
                    Text(statusText(a), style = MaterialTheme.typography.labelSmall, color = color)
                    // RATE-1: lo que calificó el cliente.
                    a.rating?.let { stars ->
                        Text(
                            stringResource(R.string.agenda_rating, stars),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.primary,
                            modifier = Modifier.semantics { contentDescription = "$stars ★" }
                        )
                    }
                    a.tip?.let { tip ->
                        Text(
                            stringResource(R.string.agenda_tip_given, tip.label),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun statusText(a: Appointment) = when {
    // MOV-2: la vieja de una cita movida no se canceló de verdad.
    a.status == AppointmentStatus.CANCELLED && a.movedTo != null -> stringResource(R.string.agenda_status_moved)

    a.status == AppointmentStatus.BOOKED -> stringResource(R.string.agenda_status_booked)

    a.status == AppointmentStatus.COMPLETED -> stringResource(R.string.agenda_status_completed)

    a.status == AppointmentStatus.NO_SHOW -> stringResource(R.string.agenda_status_no_show)

    a.status == AppointmentStatus.CANCELLED -> stringResource(R.string.booking_cancelled)

    else -> stringResource(R.string.agenda_status_pending)
}

/** DS-1 «Estado»: la pastilla del lienzo con el color de cada estado. */
@Composable
private fun StatusPill(status: AppointmentStatus) {
    val text = when (status) {
        AppointmentStatus.BOOKED -> stringResource(R.string.agenda_status_booked)
        AppointmentStatus.COMPLETED -> stringResource(R.string.agenda_status_completed)
        AppointmentStatus.NO_SHOW -> stringResource(R.string.agenda_status_no_show)
        AppointmentStatus.CANCELLED -> stringResource(R.string.booking_cancelled)
        AppointmentStatus.PENDING -> stringResource(R.string.agenda_status_pending)
    }
    BarberStatus(text, statusTone(status), Modifier.padding(top = 4.dp))
}

/** DS-1: el color de cada estado (verde atendida, acento por aprobar, rojo no vino; lo demás neutro). */
internal fun statusTone(status: AppointmentStatus) = when (status) {
    AppointmentStatus.COMPLETED -> StatusTone.OK
    AppointmentStatus.PENDING -> StatusTone.ACCENT
    AppointmentStatus.NO_SHOW -> StatusTone.DANGER
    AppointmentStatus.BOOKED, AppointmentStatus.CANCELLED -> StatusTone.NEUTRAL
}

/** N1-b: abre WhatsApp con el recordatorio escrito; lo envía el personal (gratis, sin servidor). */
@Composable
private fun WhatsAppButton(a: Appointment, number: String, shopName: String?) {
    val uri = LocalUriHandler.current
    val message = if (shopName.isNullOrBlank()) {
        stringResource(
            R.string.agenda_whatsapp_message,
            a.clientName,
            a.serviceLabel,
            a.date.shortLabel(),
            TimeRange.label(a.startMinute),
            a.barberName
        )
    } else {
        stringResource(
            R.string.agenda_whatsapp_message_shop,
            a.clientName,
            shopName,
            a.serviceLabel,
            a.date.shortLabel(),
            TimeRange.label(a.startMinute),
            a.barberName
        )
    }
    TextButton(onClick = { runCatching { uri.openUri(whatsAppLink(number, message)) } }) {
        Text(stringResource(R.string.agenda_whatsapp))
    }
}
