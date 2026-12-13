package com.barberia.feature.booking.presentation.book

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.designsystem.component.BarberAvatarOption
import com.barberia.core.designsystem.component.BarberButton
import com.barberia.core.designsystem.component.BarberChip
import com.barberia.core.designsystem.component.BarberDayTile
import com.barberia.core.designsystem.component.BarberFailureDialog
import com.barberia.core.designsystem.component.BarberHaircutTile
import com.barberia.core.designsystem.component.BarberNotice
import com.barberia.core.designsystem.component.BarberNoticeCard
import com.barberia.core.designsystem.component.BarberOptionCard
import com.barberia.core.designsystem.component.BarberSheet
import com.barberia.core.designsystem.component.BarberTileGrid
import com.barberia.core.designsystem.component.BarberTopBar
import com.barberia.core.designsystem.component.HairConfetti
import com.barberia.core.designsystem.component.HaircutIcons
import com.barberia.core.designsystem.tap.TextButton
import com.barberia.core.mvi.CollectEffects
import com.barberia.feature.booking.presentation.R
import com.barberia.feature.booking.presentation.common.StepHeader
import com.barberia.feature.booking.presentation.common.dayParts
import com.barberia.feature.booking.presentation.common.messageRes
import com.barberia.feature.booking.presentation.common.shortLabel
import com.barberia.feature.booking.presentation.common.weekdayLabel
import com.barberia.feature.catalog.domain.model.ComboStyle
import com.barberia.feature.catalog.domain.model.Haircuts
import com.barberia.feature.catalog.domain.model.TimeRange
import org.koin.androidx.compose.koinViewModel

@Composable
fun BookingRoute(onDone: () -> Unit, onBack: () -> Unit, prefill: BookingPrefill? = null, viewModel: BookingViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // SUG-1: "Reservar lo mismo" llega con servicio, estilo y barbero.
    LaunchedEffect(prefill) {
        prefill?.let { viewModel.onIntent(BookingIntent.Prefill(it.serviceId, it.style, it.barberId, it.rescheduleId, it.secondServiceId)) }
    }
    // CONF-1/2/3: al confirmar sale de una vez qué cita quedó, con la ráfaga de pelillos encima del diálogo
    // (antes primero el confeti y luego el diálogo). Se sale con «Listo».
    var celebrating by rememberSaveable { mutableStateOf(false) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    CollectEffects(viewModel.effects) {
        if (it == BookingEffect.Booked) {
            celebrating = true
            confirming = true
        }
    }
    Box(Modifier.fillMaxSize()) {
        BookingScreen(state, viewModel::onIntent, onBack)
    }
    if (confirming) {
        val booked = state.booked
        if (booked != null) {
            BookedDialog(
                booked,
                state.bookedWasReschedule,
                onDone,
                celebrating,
                { celebrating = false },
                state.shop?.name,
                state.shop?.location?.address
            )
        } else {
            LaunchedEffect(Unit) { onDone() }
        }
    }
}

private val WEEKDAY_SHORT = java.time.format.DateTimeFormatter.ofPattern("EEE", java.util.Locale.forLanguageTag("es-MX"))

/** CAL-1: lo que va al calendario del teléfono (sin coordenadas: solo la dirección que escribió el dueño). */
internal data class CalendarEvent(
    val title: String,
    val description: String,
    val beginMillis: Long,
    val endMillis: Long,
    val location: String?
)

internal fun calendarEvent(a: com.barberia.feature.booking.domain.model.Appointment, shopName: String?, address: String?) = CalendarEvent(
    title = listOfNotNull(a.serviceLabel, shopName).joinToString(" · "),
    description = "con ${a.barberName}",
    beginMillis = a.startsAt.toEpochMilli(),
    endMillis = a.endsAt.toEpochMilli(),
    location = address?.takeIf { it.isNotBlank() }
)

/** CAL-1: abre la app de calendario con el evento ya lleno; el cliente solo guarda. Sin permisos. */
private fun addToCalendar(context: android.content.Context, e: CalendarEvent) {
    val intent = android.content.Intent(android.content.Intent.ACTION_INSERT)
        .setData(android.provider.CalendarContract.Events.CONTENT_URI)
        .putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, e.beginMillis)
        .putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, e.endMillis)
        .putExtra(android.provider.CalendarContract.Events.TITLE, e.title)
        .putExtra(android.provider.CalendarContract.Events.DESCRIPTION, e.description)
    e.location?.let { intent.putExtra(android.provider.CalendarContract.Events.EVENT_LOCATION, it) }
    runCatching { context.startActivity(intent) } // sin app de calendario no pasa nada
}

/** CONF-2: la cita que quedó (o la solicitud enviada): día, hora, corte, barbero y total. */
@Composable
internal fun BookedDialog(
    a: com.barberia.feature.booking.domain.model.Appointment,
    rescheduled: Boolean,
    onDone: () -> Unit,
    celebrate: Boolean = false,
    onCelebrated: () -> Unit = {},
    shopName: String? = null,
    address: String? = null
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val (title, body) = when {
        a.isPending -> R.string.booking_done_pending_title to R.string.booking_done_pending_body
        rescheduled -> R.string.booking_done_moved_title to R.string.booking_done_moved_body
        else -> R.string.booking_done_title to R.string.booking_done_body
    }
    com.barberia.core.designsystem.component.BarberFormDialog(
        title = stringResource(title),
        onDismiss = onDone,
        confirmText = stringResource(R.string.booking_done_ok),
        onConfirm = onDone,
        icon = Icons.Filled.Check,
        overlay = if (celebrate) {
            { HairConfetti(onFinished = onCelebrated) }
        } else {
            null
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            com.barberia.core.designsystem.component.BarberDialogContext(
                badgeTop = a.date.format(WEEKDAY_SHORT).trimEnd('.'),
                badgeMain = a.date.dayOfMonth.toString(),
                title = "${TimeRange.label(a.startMinute)} · ${a.serviceLabel}",
                subtitle = stringResource(R.string.booking_done_with, a.barberName, a.price.label)
            )
            Text(stringResource(body), color = MaterialTheme.colorScheme.onSurfaceVariant)
            // CAL-1: una solicitud todavía no es cita: hasta que la aprueben.
            if (!a.isPending) {
                com.barberia.core.designsystem.tap.TextButton(onClick = { addToCalendar(context, calendarEvent(a, shopName, address)) }) {
                    Text(stringResource(R.string.booking_add_calendar))
                }
            }
        }
    }
}

@Composable
fun BookingScreen(state: BookingState, onIntent: (BookingIntent) -> Unit, onBack: () -> Unit) {
    Scaffold(
        topBar = { BarberTopBar(state.shop?.name ?: stringResource(R.string.booking_title), onBack) },
        bottomBar = { Summary(state, onIntent) }
    ) { padding ->
        BookingSteps(state, onIntent, Modifier.padding(padding))
    }
}

/** Lo que eligió el cliente, con el total siempre a la vista, y el botón de confirmar. */
@Composable
private fun Summary(state: BookingState, onIntent: (BookingIntent) -> Unit) {
    val service = state.selectedService ?: return
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // NET-2: el error va en un modal (antes, un aviso junto al botón).
            BarberFailureDialog(state.failure, { onIntent(BookingIntent.DismissFailure) }) { stringResource(it.messageRes()) }
            state.rescheduling?.let { old ->
                Text(
                    stringResource(R.string.booking_rescheduling, "${old.date.shortLabel()} ${TimeRange.label(old.startMinute)}"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    val name = listOfNotNull(service.name, state.selectedStyle).joinToString(" · ")
                    val minutes = service.durationMinutes + state.selectedExtras.sumOf { it.blockingMinutes }
                    Text(
                        "$name · ${com.barberia.core.designsystem.component.durationLabel(minutes)}",
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (state.selectedExtras.isNotEmpty()) {
                        Text(
                            stringResource(R.string.booking_extras_line, state.selectedExtras.joinToString(", ") { it.name }),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    val barber = state.barbers.find { it.id == state.selectedBarberId }?.name
                    val date = state.selectedDate
                    val slot = state.selectedSlot
                    val detail = listOfNotNull(
                        barber?.let { stringResource(R.string.booking_summary_with, it) },
                        date?.shortLabel(),
                        slot?.let { TimeRange.label(it) }
                    ).joinToString(" · ")
                    if (detail.isNotEmpty()) Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        stringResource(R.string.booking_total),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        (state.total ?: service.price).label,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            val slot = state.selectedSlot
            val date = state.selectedDate
            // NOTE-1 / CITA-1-b: la nota va aquí, siempre a la vista (abajo de muchas horas no se veía).
            if (slot != null && state.rescheduling == null) NoteRow(state.note) { onIntent(BookingIntent.NoteChanged(it)) }
            BarberButton(
                if (slot != null && date != null) {
                    stringResource(
                        if (state.rescheduling != null) R.string.booking_reschedule_confirm else R.string.booking_confirm,
                        date.shortLabel(),
                        TimeRange.label(slot)
                    )
                } else {
                    stringResource(R.string.booking_pick_time)
                },
                { onIntent(BookingIntent.Confirm) },
                enabled = slot != null && date != null,
                isLoading = state.isBooking
            )
        }
    }
}

/** R-8: cada paso como pregunta, con opciones grandes; la hora se queda como estaba (le gustó a Carlos). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BookingSteps(state: BookingState, onIntent: (BookingIntent) -> Unit, modifier: Modifier) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (state.shop != null && (state.services.isEmpty() || state.barbers.isEmpty())) {
            Text(stringResource(R.string.booking_no_catalog), color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Column
        }
        if (state.shop != null && !state.takesBookings) {
            // LIC-2: avisar antes de que elija servicio y horario, no hasta confirmar.
            BarberNoticeCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.booking_error_not_taking), Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge)
            }
        }
        StepHeader(1, stringResource(R.string.booking_ask_service), done = state.selectedServiceId != null)
        // SRV-1: con un servicio elegido se ocultan los demás (la lista larga confundía); «Cambiar» los vuelve a mostrar.
        var showAll by rememberSaveable { mutableStateOf(false) }
        val collapsed = state.selectedServiceId != null && !showAll
        state.services.filter { !collapsed || it.id == state.selectedServiceId }.forEach { s ->
            val selected = s.id == state.selectedServiceId
            BarberOptionCard(
                title = s.name,
                subtitle = listOfNotNull(
                    com.barberia.core.designsystem.component.durationLabel(s.durationMinutes),
                    s.styles.takeIf { it.isNotEmpty() && !selected }?.joinToString(", ")
                ).joinToString(" · "),
                trailing = s.price.label,
                selected = selected,
                onClick = {
                    showAll = false
                    onIntent(BookingIntent.SelectService(s.id))
                }
            )
            if (selected && s.styles.isNotEmpty() &&
                com.barberia.feature.catalog.domain.model.Haircuts.offersStyles(s.name)
            ) {
                ServiceStylePicker(s.styles, state.selectedStyle, onIntent)
            }
        }
        if (collapsed && state.services.size > 1) {
            com.barberia.core.designsystem.tap.TextButton(onClick = { showAll = true }) {
                Text(stringResource(R.string.booking_change_service, state.services.size - 1))
            }
        }
        if (state.secondOptions.isNotEmpty()) SecondServicePicker(state, onIntent)
        if (state.selectedServiceId != null && state.extras.isNotEmpty()) ExtrasPicker(state, onIntent)
        StepHeader(2, stringResource(R.string.booking_ask_barber), done = state.selectedBarberId != null)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.barbers, key = { it.id }) { b ->
                BarberAvatarOption(b.name, b.id == state.selectedBarberId, { onIntent(BookingIntent.SelectBarber(b.id)) })
            }
        }
        StepHeader(3, stringResource(R.string.booking_ask_day), done = state.selectedDate != null)
        val today = state.dates.firstOrNull()
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.dates) { d ->
                val parts = d.dayParts(today ?: d)
                BarberDayTile(
                    weekday = parts.weekdayLabel(),
                    day = parts.day,
                    month = parts.month,
                    selected = d == state.selectedDate,
                    onClick = { onIntent(BookingIntent.SelectDate(d)) },
                    enabled = state.isSelectable(d) // U2
                )
            }
        }
        if (state.selectedDate != null && state.selectedServiceId != null && state.selectedBarberId != null) {
            StepHeader(4, stringResource(R.string.booking_ask_time), done = state.selectedSlot != null)
            when {
                state.slotsLoading -> CircularProgressIndicator()

                state.slots.isEmpty() ->
                    Text(stringResource(R.string.booking_no_slots), color = MaterialTheme.colorScheme.onSurfaceVariant)

                else -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.slots.forEach { m ->
                        BarberChip(
                            text = TimeRange.label(m),
                            selected = m == state.selectedSlot,
                            onClick = { onIntent(BookingIntent.SelectSlot(m)) }
                        )
                    }
                }
            }
        }
        // Sin servicio elegido no hay barra de abajo: el aviso (p. ej. el catálogo no cargó) se queda aquí.
        if (state.selectedService == null) {
        }
    }
}

/**
 * NOTE-1: nota opcional para el barbero, rápida: un toque en un chip la escribe (otro toque la quita) y se
 * puede escribir algo corto. No es un paso: reservar sigue siendo igual de rápido.
 */
@Composable
private fun NoteRow(note: String, onChange: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    com.barberia.core.designsystem.tap.TextButton(onClick = { open = true }) {
        Text(
            if (note.isBlank()) stringResource(R.string.booking_note_add) else stringResource(R.string.booking_note_line, note),
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
    }
    if (open) {
        com.barberia.core.designsystem.component.BarberFormDialog(
            title = stringResource(R.string.booking_note_title),
            onDismiss = { open = false },
            confirmText = stringResource(R.string.booking_done_ok),
            onConfirm = { open = false }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { NoteForBarber(note, onChange) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteForBarber(note: String, onChange: (String) -> Unit) {
    val quick = listOf(R.string.booking_note_hurry, R.string.booking_note_photo, R.string.booking_note_first).map { stringResource(it) }
    val parts = note.split(", ").filter { it.isNotBlank() }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        quick.forEach { q ->
            val on = q in parts
            BarberChip(q, on, { onChange((if (on) parts - q else parts + q).joinToString(", ")) })
        }
    }
    com.barberia.core.designsystem.component.BarberTextField(
        note,
        onChange,
        stringResource(R.string.booking_note_hint),
        Modifier.fillMaxWidth()
    )
}

/** CB-1: en un combo (cortes y barbas) primero el corte y, ya elegido, la barba; si no, un solo selector. */
@Composable
private fun ServiceStylePicker(styles: List<String>, selected: String?, onIntent: (BookingIntent) -> Unit) {
    val (hair, beard) = remember(styles) { ComboStyle.split(styles) }
    if (hair.isEmpty() || beard.isEmpty()) {
        StylePicker(styles, selected, R.string.booking_ask_style) { onIntent(BookingIntent.SelectStyle(it)) }
        return
    }
    val (hairPick, beardPick) = ComboStyle.parts(selected, styles)
    StylePicker(hair, hairPick, R.string.booking_ask_cut) { onIntent(BookingIntent.SelectStyle(ComboStyle.join(it, beardPick))) }
    if (hairPick != null) {
        StylePicker(beard, beardPick, R.string.booking_ask_beard) { onIntent(BookingIntent.SelectStyle(ComboStyle.join(hairPick, it))) }
    }
}

/**
 * R-14/R-17: estilos con su dibujo. Se ven dos filas de cuatro; si hay más, "Ver los N estilos" abre una hoja por
 * categoría (sin scroll infinito). "Lo platico con el barbero" = sin preferencia.
 */
@Composable
private fun StylePicker(styles: List<String>, selected: String?, label: Int, onPick: (String?) -> Unit) {
    var all by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        StyleGrid(StyleBrowse.preview(styles, selected), selected) { onPick(it) }
        selected?.let(Haircuts::byName)?.let {
            Text(it.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            BarberChip(stringResource(R.string.booking_style_any), selected == null, { onPick(null) })
            if (styles.size > StyleBrowse.PREVIEW) {
                TextButton({ all = true }) { Text(stringResource(R.string.booking_style_all, styles.size)) }
            }
        }
    }
    if (all) {
        AllStylesSheet(styles, selected, onClose = { all = false }) {
            onPick(it)
            all = false
        }
    }
}

@Composable
private fun StyleGrid(styles: List<String>, selected: String?, onPick: (String) -> Unit) {
    BarberTileGrid(styles) { style, modifier ->
        BarberHaircutTile(
            style,
            Haircuts.byName(style)?.let { HaircutIcons.small(it.id) },
            selected == style,
            { onPick(style) },
            modifier
        )
    }
}

/** Todos los estilos del servicio, una categoría a la vez. Elegir uno cierra la hoja. */
@Composable
private fun AllStylesSheet(styles: List<String>, selected: String?, onClose: () -> Unit, onPick: (String) -> Unit) {
    val groups = remember(styles) { StyleBrowse.groups(styles) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val current = groups.getOrNull(tab) ?: return
    BarberSheet(onClose) {
        Text(stringResource(R.string.booking_ask_style), style = MaterialTheme.typography.titleLarge)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            groups.forEachIndexed { i, g ->
                BarberChip(
                    "${g.category?.name ?: stringResource(R.string.booking_style_others)} · ${g.styles.size}",
                    i == tab,
                    { tab = i }
                )
            }
        }
        StyleGrid(current.styles, selected, onPick)
    }
}

/** SRV-2: sumar un segundo servicio a la cita (uno a la vez; tocarlo otra vez lo quita). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SecondServicePicker(state: BookingState, onIntent: (BookingIntent) -> Unit) {
    Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.booking_ask_second),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.secondOptions.forEach { s ->
                BarberChip(
                    stringResource(R.string.booking_second, s.name, s.price.label),
                    s.id == state.secondServiceId,
                    { onIntent(BookingIntent.ToggleSecondService(s.id)) }
                )
            }
        }
    }
}

/** PROD-1: "¿Algo más?" Cada extra se agrega o quita con un toque; los que ocupan al barbero dicen sus minutos. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExtrasPicker(state: BookingState, onIntent: (BookingIntent) -> Unit) {
    Column(Modifier.padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.booking_ask_extras),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.extras.forEach { x ->
                val label = if (x.blockingMinutes > 0) {
                    stringResource(R.string.booking_extra_timed, x.name, x.price.label, x.blockingMinutes)
                } else {
                    stringResource(R.string.booking_extra, x.name, x.price.label)
                }
                BarberChip(label, x.id in state.selectedExtraIds, { onIntent(BookingIntent.ToggleExtra(x.id)) })
            }
        }
    }
}
