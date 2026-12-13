package com.barberia.feature.catalog.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.designsystem.component.BarberAvatar
import com.barberia.core.designsystem.component.BarberBackButton
import com.barberia.core.designsystem.component.BarberButton
import com.barberia.core.designsystem.component.BarberChip
import com.barberia.core.designsystem.component.BarberDateField
import com.barberia.core.designsystem.component.BarberErrorDialog
import com.barberia.core.designsystem.component.BarberFormDialog
import com.barberia.core.designsystem.component.BarberHaircutTile
import com.barberia.core.designsystem.component.BarberIcons
import com.barberia.core.designsystem.component.BarberNotice
import com.barberia.core.designsystem.component.BarberSheet
import com.barberia.core.designsystem.component.BarberShiftBar
import com.barberia.core.designsystem.component.BarberTextField
import com.barberia.core.designsystem.component.BarberTileGrid
import com.barberia.core.designsystem.component.BarberTimeField
import com.barberia.core.designsystem.component.HaircutIcons
import com.barberia.core.designsystem.component.Tone
import com.barberia.core.designsystem.component.color
import com.barberia.core.designsystem.component.durationLabel
import com.barberia.core.designsystem.tap.OutlinedButton
import com.barberia.core.designsystem.tap.TextButton
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.feature.catalog.domain.model.Barber
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.CatalogError
import com.barberia.feature.catalog.domain.model.Extra
import com.barberia.feature.catalog.domain.model.Haircuts
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.model.Service
import com.barberia.feature.catalog.domain.model.ServiceDraft
import com.barberia.feature.catalog.domain.model.TimeOff
import com.barberia.feature.catalog.presentation.CatalogDialog.BarberForm
import com.barberia.feature.catalog.presentation.CatalogDialog.Schedule
import com.barberia.feature.catalog.presentation.CatalogDialog.ServiceForm
import java.time.DayOfWeek
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

/** NAV-2: [onBack] null = es la pestaña «Mis servicios» del inicio (sin flecha; la barra de abajo se queda). */
@Composable
fun CatalogRoute(onBack: (() -> Unit)?, viewModel: CatalogViewModel = koinViewModel(), initialTab: CatalogTab? = null) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // HR-1: "Cambiar horarios" y los primeros pasos abren directo en Barberos.
    LaunchedEffect(Unit) { initialTab?.let { viewModel.onIntent(CatalogIntent.TabSelected(it)) } }
    CatalogScreen(state, viewModel::onIntent, onBack)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(state: CatalogState, onIntent: (CatalogIntent) -> Unit, onBack: (() -> Unit)?) {
    // LOAD-1: el error va en un modal encima de todo (el aviso de abajo quedaba tapado por el formulario).
    state.failure?.let {
        BarberErrorDialog(stringResource(it.messageRes(), *it.messageArgs()), { onIntent(CatalogIntent.DismissFailure) })
    }
    // SWP-1: deslizar una fila la apaga y la manda a «Apagados»; el aviso de abajo deja deshacerlo.
    val snack = remember { androidx.compose.material3.SnackbarHostState() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val hide: Hide = { name, now, undo, turnedOn ->
        onIntent(now)
        scope.launch {
            snack.currentSnackbarData?.dismiss()
            val r = snack.showSnackbar(
                context.getString(if (turnedOn) R.string.catalog_swipe_shown else R.string.catalog_swipe_hidden, name),
                context.getString(R.string.catalog_swipe_undo),
                duration = androidx.compose.material3.SnackbarDuration.Short
            )
            if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) onIntent(undo)
        }
    }
    Scaffold(
        snackbarHost = { androidx.compose.material3.SnackbarHost(snack) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.catalog_title)) },
                navigationIcon = { onBack?.let { BarberBackButton(it) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        floatingActionButton = {
            if (state.canEdit) {
                val label = stringResource(
                    when (state.tab) {
                        CatalogTab.SERVICES -> R.string.catalog_add_service
                        CatalogTab.EXTRAS -> R.string.catalog_add_extra
                        CatalogTab.BARBERS -> R.string.catalog_add_barber
                    }
                )
                val open = when (state.tab) {
                    CatalogTab.SERVICES -> CatalogIntent.OpenNewService
                    CatalogTab.EXTRAS -> CatalogIntent.OpenNewExtra
                    CatalogTab.BARBERS -> CatalogIntent.OpenNewBarber
                }
                ExtendedFloatingActionButton(
                    onClick = { onIntent(open) },
                    text = { Text(label) },
                    icon = { Text("+", Modifier.clearAndSetSemantics { }) },
                    // C13: TalkBack anunciaba solo "+".
                    modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = label }
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            TabRow(selectedTabIndex = state.tab.ordinal, containerColor = MaterialTheme.colorScheme.background) {
                CatalogTab.entries.forEach { tab ->
                    Tab(
                        selected = state.tab == tab,
                        onClick = { onIntent(CatalogIntent.TabSelected(tab)) },
                        text = {
                            // SMALL-1: con letra grande «Productos» se partía («Producto / s»): un renglón que se encoge.
                            com.barberia.core.designsystem.component.BarberFitText(
                                stringResource(
                                    when (tab) {
                                        CatalogTab.SERVICES -> R.string.catalog_tab_services
                                        CatalogTab.EXTRAS -> R.string.catalog_tab_extras
                                        CatalogTab.BARBERS -> R.string.catalog_tab_barbers
                                    }
                                )
                            )
                        }
                    )
                }
            }
            if (!state.canEdit && state.tenantId != null) {
                Text(
                    stringResource(R.string.catalog_read_only),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
            when (state.tab) {
                CatalogTab.SERVICES -> ServicesList(state.catalog.services, state.canEdit, onIntent, hide)
                CatalogTab.EXTRAS -> ExtrasList(state.catalog.extras, state.canEdit, onIntent, hide)
                CatalogTab.BARBERS -> BarbersList(state.catalog.barbers, state.canEdit, onIntent, state.ownerWorks, hide)
            }
        }
    }
    when (val d = state.dialog) {
        is ServiceForm -> ServiceDialog(d, state.isSaving, onIntent)

        is CatalogDialog.ExtraForm -> ExtraDialog(d, state.isSaving, onIntent)

        is CatalogDialog.Suggestions -> SuggestionsDialog(d, state.isSaving, onIntent)

        is BarberForm -> BarberDialog(d, state.isSaving, onIntent)

        is Schedule -> ScheduleDialog(d, state.isSaving, onIntent)

        is CatalogDialog.TimeOffForm -> TimeOffDialog(d, state.isSaving, onIntent)

        // W3: ya tiene cuenta; otra invitación ligaría una segunda cuenta a él.
        is CatalogDialog.SecondInvite -> BarberFormDialog(
            title = stringResource(R.string.catalog_second_invite_title, d.barberName),
            onDismiss = { onIntent(CatalogIntent.DismissDialog) },
            confirmText = stringResource(R.string.catalog_second_invite_confirm),
            onConfirm = { onIntent(CatalogIntent.SaveDialog) },
            dismissText = stringResource(R.string.catalog_cancel),
            confirmEnabled = !state.isSaving,
            saving = state.isSaving,
            confirmTone = Tone.INFO,
            icon = Icons.Filled.Lock
        ) {
            Text(stringResource(R.string.catalog_second_invite_hint, d.barberName))
        }

        // A16: quitar el acceso no se deshace (vuelve solo con invitación nueva): botón en rojo.
        is CatalogDialog.RevokeAccess -> BarberFormDialog(
            title = stringResource(R.string.catalog_revoke_title, d.barberName),
            onDismiss = { onIntent(CatalogIntent.DismissDialog) },
            confirmText = stringResource(if (d.revoked == null) R.string.catalog_revoke_confirm else R.string.catalog_done),
            onConfirm = { onIntent(CatalogIntent.SaveDialog) },
            dismissText = if (d.revoked == null) stringResource(R.string.catalog_cancel) else null,
            confirmEnabled = !state.isSaving,
            saving = state.isSaving,
            confirmTone = if (d.revoked == null) Tone.DANGER else Tone.INFO,
            icon = if (d.revoked == null) Icons.Filled.Lock else Icons.Filled.Check
        ) {
            Text(
                when (d.revoked) {
                    null -> stringResource(R.string.catalog_revoke_hint)
                    0 -> stringResource(R.string.catalog_revoke_none)
                    else -> pluralStringResource(R.plurals.catalog_revoke_done, d.revoked, d.revoked)
                }
            )
        }

        // N2-b: el día libre ya quedó; ¿qué pasa con las citas de ese día?
        is CatalogDialog.TimeOffConflicts -> BarberFormDialog(
            title = if (d.cancelled == null) {
                pluralStringResource(R.plurals.catalog_timeoff_conflicts_title, d.affected, d.affected)
            } else {
                stringResource(R.string.catalog_timeoff_saved)
            },
            onDismiss = { onIntent(CatalogIntent.DismissDialog) },
            confirmText = if (d.cancelled == null) {
                pluralStringResource(R.plurals.catalog_timeoff_conflicts_cancel, d.affected, d.affected)
            } else {
                stringResource(R.string.catalog_done)
            },
            onConfirm = { onIntent(CatalogIntent.SaveDialog) },
            dismissText = if (d.cancelled == null) stringResource(R.string.catalog_timeoff_conflicts_keep) else null,
            confirmEnabled = !state.isSaving,
            saving = state.isSaving,
            // Cancelar citas no se deshace: rojo.
            confirmTone = if (d.cancelled == null) Tone.DANGER else Tone.INFO,
            icon = if (d.cancelled == null) Icons.Filled.Warning else Icons.Filled.Check
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    when (d.cancelled) {
                        null -> stringResource(R.string.catalog_timeoff_conflicts_hint)
                        else -> pluralStringResource(R.plurals.catalog_timeoff_conflicts_done, d.cancelled, d.cancelled)
                    }
                )
                if (d.cancelled != null && d.toNotify.isNotEmpty()) NotifyWalkIns(d)
            }
        }

        is CatalogDialog.Invite -> BarberFormDialog(
            title = stringResource(R.string.catalog_invite_title, d.barberName),
            onDismiss = { onIntent(CatalogIntent.DismissDialog) },
            confirmText = stringResource(R.string.catalog_done),
            onConfirm = { onIntent(CatalogIntent.DismissDialog) },
            icon = Icons.Filled.Share
        ) { InviteCode(d.code) }

        null -> Unit
    }
}

/** N2-d: un botón de WhatsApp por cada cliente sin app; el mensaje ya va escrito, el dueño solo envía. */
@Composable
private fun NotifyWalkIns(d: CatalogDialog.TimeOffConflicts) {
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    val date = "${d.off.date.dayOfMonth}/${d.off.date.monthValue}"
    Text(stringResource(R.string.catalog_timeoff_notify_hint), style = MaterialTheme.typography.bodySmall)
    d.toNotify.forEach { c ->
        val time = "%d:%02d".format(c.startMinute / 60, c.startMinute % 60)
        val message = stringResource(R.string.catalog_timeoff_notify_message, c.name, date, time)
        // Dorado y con borde visible: dentro del diálogo el botón por defecto se veía gris, como apagado.
        com.barberia.core.designsystem.tap.OutlinedButton(
            onClick = { runCatching { uri.openUri(whatsAppLink(c.whatsApp, message)) } },
            modifier = Modifier.fillMaxWidth(),
            colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
        ) {
            Text(stringResource(R.string.catalog_timeoff_notify, c.name, time))
        }
    }
}

internal fun whatsAppLink(number: String, message: String): String =
    "https://wa.me/$number?text=" + java.net.URLEncoder.encode(message, Charsets.UTF_8).replace("+", "%20")

@Composable
private fun ServicesList(services: List<Service>, canEdit: Boolean, onIntent: (CatalogIntent) -> Unit, hide: Hide = NO_HIDE) {
    var showOff by rememberSaveable { mutableStateOf(false) }
    LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
        if (services.isEmpty()) item(key = "empty") { EmptyText(R.string.catalog_empty_services) }
        // Primeros pasos: elegir de la lista lo que ofrece, sin escribir cada servicio.
        if (canEdit) {
            item(key = "pick") {
                OutlinedButton(
                    onClick = { onIntent(CatalogIntent.OpenSuggestions) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                ) { Text(stringResource(R.string.catalog_pick_suggestions), color = MaterialTheme.colorScheme.primary) }
            }
        }
        swipeRows(
            services,
            key = { it.id },
            name = { it.name },
            active = { it.active },
            setActive = { s, on -> CatalogIntent.SetServiceActive(s.id, on) },
            canEdit = canEdit,
            showOff = showOff,
            onToggleOff = { showOff = !showOff },
            hide = hide
        ) { s ->
            ListItem(
                headlineContent = { Text(s.name) },
                supportingContent = {
                    Text(stringResource(R.string.catalog_service_line, durationLabel(s.durationMinutes), s.price.label))
                },
                trailingContent = {
                    Switch(s.active, { onIntent(CatalogIntent.SetServiceActive(s.id, it)) }, enabled = canEdit)
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
                modifier = Modifier.clickable(enabled = canEdit) { onIntent(CatalogIntent.OpenEditService(s.id)) }
            )
            HorizontalDivider()
        }
    }
}

/** SWP-1: (nombre, intent que se aplica, intent de «Deshacer», si se encendió). */
internal typealias Hide = (String, CatalogIntent, CatalogIntent, Boolean) -> Unit

private val NO_HIDE: Hide = { _, _, _, _ -> }

/**
 * SWP-1: filas que se deslizan a la izquierda para apagarlas. Las apagadas bajan a «Apagados (N)», plegado; ahí
 * deslizar las enciende. Nada se borra: la cita guarda el nombre y el precio, y encenderla la regresa igual.
 */
private fun <T> androidx.compose.foundation.lazy.LazyListScope.swipeRows(
    list: List<T>,
    key: (T) -> String,
    name: (T) -> String,
    active: (T) -> Boolean,
    setActive: (T, Boolean) -> CatalogIntent,
    canEdit: Boolean,
    showOff: Boolean,
    onToggleOff: () -> Unit,
    hide: Hide,
    swipeable: (T) -> Boolean = { true },
    row: @Composable (T) -> Unit
) {
    val (on, off) = list.partition(active)
    items(on, key = key) { x ->
        com.barberia.core.designsystem.component.BarberSwipeToHide(
            stringResource(R.string.catalog_swipe_hide),
            onHide = { hide(name(x), setActive(x, false), setActive(x, true), false) },
            enabled = canEdit && swipeable(x)
        ) { row(x) }
    }
    if (off.isEmpty()) return
    item(key = "off-header") {
        TextButton(onClick = onToggleOff, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            Text(stringResource(if (showOff) R.string.catalog_off_hide else R.string.catalog_off_show, off.size))
        }
    }
    if (showOff) {
        items(off, key = key) { x ->
            com.barberia.core.designsystem.component.BarberSwipeToHide(
                stringResource(R.string.catalog_swipe_show),
                onHide = { hide(name(x), setActive(x, true), setActive(x, false), true) },
                enabled = canEdit && swipeable(x)
            ) { row(x) }
        }
    }
}

/** PROD-1: extras del dueño. El cliente los agrega al reservar. */
@Composable
private fun ExtrasList(extras: List<Extra>, canEdit: Boolean, onIntent: (CatalogIntent) -> Unit, hide: Hide = NO_HIDE) {
    var showOff by rememberSaveable { mutableStateOf(false) }
    LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
        item(key = "hint") {
            Text(
                stringResource(R.string.catalog_extras_hint),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
        }
        if (extras.isEmpty()) item(key = "empty") { EmptyText(R.string.catalog_empty_extras) }
        // PRD-1: lo que se vende (cera, gel, perfume) separado de los servicios extra (masaje).
        val (products, services) = extras.partition { it.isProduct }
        listOf(
            R.string.catalog_section_products to products,
            R.string.catalog_section_extra_services to services
        ).forEach { (title, list) ->
            if (list.isEmpty()) return@forEach
            item(key = "h-$title") {
                Text(
                    stringResource(title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp)
                )
            }
            swipeRows(
                list,
                key = { it.id },
                name = { it.name },
                active = { it.active },
                setActive = { x, on -> CatalogIntent.SetExtraActive(x.id, on) },
                canEdit = canEdit,
                showOff = showOff,
                onToggleOff = { showOff = !showOff },
                hide = hide
            ) { x ->
                ListItem(
                    headlineContent = { Text(x.name) },
                    supportingContent = { Text(x.summary()) },
                    trailingContent = { Switch(x.active, { onIntent(CatalogIntent.SetExtraActive(x.id, it)) }, enabled = canEdit) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
                    modifier = Modifier.clickable(enabled = canEdit) { onIntent(CatalogIntent.OpenEditExtra(x.id)) }
                )
                HorizontalDivider()
            }
        }
    }
}

/** "$180 · sin tiempo", "$80 · 15 min · ocupa al barbero" o "$80 · 15 min · el barbero puede atender a otro". */
@Composable
private fun Extra.summary(): String = when {
    minutes == 0 -> stringResource(R.string.catalog_extra_line_product, price.label)
    occupiesBarber -> stringResource(R.string.catalog_extra_line_busy, price.label, minutes)
    else -> stringResource(R.string.catalog_extra_line_free, price.label, minutes)
}

/**
 * PROD-1 / PRD-1: primero qué es (producto o servicio extra); un producto solo pide nombre y precio, un servicio
 * extra además minutos y si ocupa al barbero. Las sugerencias solo llenan el nombre.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExtraDialog(form: CatalogDialog.ExtraForm, isSaving: Boolean, onIntent: (CatalogIntent) -> Unit) {
    val title = stringResource(if (form.product) R.string.catalog_product else R.string.catalog_extra_service)
    FormDialog(title, isSaving, onIntent, if (form.product) Icons.Filled.ShoppingCart else Icons.Filled.Add) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BarberChip(stringResource(R.string.catalog_kind_product), form.product, { onIntent(CatalogIntent.ExtraKindChanged(true)) })
                BarberChip(
                    stringResource(R.string.catalog_kind_extra_service),
                    !form.product,
                    { onIntent(CatalogIntent.ExtraKindChanged(false)) }
                )
            }
            Text(
                stringResource(if (form.product) R.string.catalog_kind_product_hint else R.string.catalog_kind_extra_service_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (form.editingId == null && form.name.isBlank()) {
                val suggestions = if (form.product) R.array.catalog_product_suggestions else R.array.catalog_extra_suggestions
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    stringArrayResource(suggestions).forEach { name ->
                        BarberChip(name, false, { onIntent(CatalogIntent.ExtraNameChanged(name)) })
                    }
                }
            }
            BarberTextField(
                form.name,
                { onIntent(CatalogIntent.ExtraNameChanged(it)) },
                stringResource(if (form.product) R.string.catalog_product_name else R.string.catalog_extra_name),
                error = form.errors.textFor(
                    CatalogError.NAME_REQUIRED,
                    CatalogError.NAME_TOO_LONG,
                    CatalogError.NAME_DUPLICATED,
                    CatalogError.TOO_MANY_ITEMS
                )
            )
            BarberTextField(
                form.price,
                { onIntent(CatalogIntent.ExtraPriceChanged(it)) },
                stringResource(R.string.catalog_price),
                keyboardType = KeyboardType.Decimal,
                error = form.errors.textFor(CatalogError.PRICE_INVALID)
            )
            if (!form.product) {
                BarberTextField(
                    form.minutes,
                    { onIntent(CatalogIntent.ExtraMinutesChanged(it)) },
                    stringResource(R.string.catalog_extra_minutes),
                    keyboardType = KeyboardType.Number,
                    error = form.errors.textFor(CatalogError.DURATION_INVALID)
                )
                val hasTime = (form.minutes.trim().toIntOrNull() ?: 0) > 0
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.catalog_extra_occupies), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(
                                if (form.occupiesBarber &&
                                    hasTime
                                ) {
                                    R.string.catalog_extra_occupies_on
                                } else {
                                    R.string.catalog_extra_occupies_off
                                }
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(form.occupiesBarber && hasTime, { onIntent(CatalogIntent.ExtraOccupiesChanged(it)) }, enabled = hasTime)
                }
            }
        }
    }
}

@Composable
private fun BarbersList(
    barbers: List<Barber>,
    canEdit: Boolean,
    onIntent: (CatalogIntent) -> Unit,
    ownerWorks: Boolean = false,
    hide: Hide = NO_HIDE
) {
    var showOff by rememberSaveable { mutableStateOf(false) }
    LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
        if (canEdit) {
            item(key = "owner-works") { OwnerWorksCard(ownerWorks, onIntent) } // OWN-1
        }
        if (barbers.isEmpty()) {
            item(key = "empty") { EmptyText(R.string.catalog_empty_barbers) }
            return@LazyColumn
        }
        if (canEdit) {
            item(key = "close-shop") {
                TextButton(onClick = { onIntent(CatalogIntent.OpenTimeOff(null)) }, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text(stringResource(R.string.catalog_close_shop))
                }
            }
        }
        swipeRows(
            barbers,
            key = { it.id },
            name = { it.name },
            active = { it.active },
            setActive = { b, on -> CatalogIntent.SetBarberActive(b.id, on) },
            canEdit = canEdit,
            showOff = showOff,
            onToggleOff = { showOff = !showOff },
            hide = hide,
            swipeable = { !it.owner } // OWN-1: el lugar del dueño se prende y apaga con «Yo también corto»
        ) { b ->
            BarberCard(b, canEdit, onIntent, Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        }
    }
}

/** OWN-1: el dueño también corta. Su lugar va primero y no cuenta en los barberos del plan. */
@Composable
private fun OwnerWorksCard(works: Boolean, onIntent: (CatalogIntent) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cs.primary.copy(alpha = 0.10f))
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.catalog_owner_works), style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                Text(
                    stringResource(R.string.catalog_owner_works_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
            val label = stringResource(R.string.catalog_owner_works)
            Switch(works, { onIntent(CatalogIntent.SetOwnerWorks(it)) }, modifier = Modifier.semantics { contentDescription = label })
        }
    }
}

/**
 * CAT-1: un barbero por tarjeta. Arriba: inicial, nombre, cómo está su horario y si está activo. Abajo, a todo el ancho:
 * sus días libres (se quitan con la ✕) y las acciones. Antes era un ListItem con tres controles a la derecha que dejaban
 * el texto en una columna angosta.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BarberCard(b: Barber, canEdit: Boolean, onIntent: (CatalogIntent) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceVariant.copy(alpha = if (b.active) 1f else 0.55f)),
        onClick = { onIntent(CatalogIntent.OpenEditBarber(b.id)) },
        enabled = canEdit
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BarberAvatar(b.name, size = 44.dp) // DS-3
                Column(Modifier.weight(1f)) {
                    Text(
                        if (b.owner) stringResource(R.string.catalog_owner_name, b.name) else b.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val days = b.schedule.days.count { it.value.isNotEmpty() }
                    Text(
                        when {
                            !b.active -> stringResource(R.string.catalog_barber_inactive)
                            days == 0 -> stringResource(R.string.catalog_no_schedule)
                            else -> pluralStringResource(R.plurals.catalog_days_working, days, days)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (b.active && days == 0) Tone.WARNING.color() else cs.onSurfaceVariant
                    )
                }
                // TXT-1: el interruptor dice qué es («Activo»: aparece al reservar).
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val activeLabel = stringResource(R.string.catalog_barber_active_cd, b.name)
                    Switch(
                        b.active,
                        { onIntent(CatalogIntent.SetBarberActive(b.id, it)) },
                        enabled = canEdit,
                        modifier = Modifier.semantics { contentDescription = activeLabel }
                    )
                    Text(
                        stringResource(if (b.active) R.string.catalog_barber_active else R.string.catalog_barber_off),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }
            // N2: días libres próximos, como fichas que se quitan con la ✕.
            if (b.timeOff.isNotEmpty()) {
                Text(
                    stringResource(R.string.catalog_time_off_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    b.timeOff.forEach { off ->
                        val label = off.shortLabel()
                        val removeLabel = stringResource(R.string.catalog_time_off_remove_cd, label)
                        InputChip(
                            selected = false,
                            onClick = { if (canEdit) onIntent(CatalogIntent.RemoveTimeOff(b.id, off)) },
                            label = { Text(stringResource(R.string.catalog_time_off_chip, label)) },
                            leadingIcon = { Icon(Icons.Filled.DateRange, null, Modifier.size(16.dp)) },
                            trailingIcon = if (canEdit) {
                                { Icon(Icons.Filled.Close, removeLabel, Modifier.size(16.dp)) }
                            } else {
                                null
                            },
                            enabled = canEdit
                        )
                    }
                }
            }
            if (canEdit) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CardAction(onClick = { onIntent(CatalogIntent.OpenSchedule(b.id)) }) {
                        Text(stringResource(R.string.catalog_schedule))
                    }
                    if (b.active) {
                        CardAction(onClick = { onIntent(CatalogIntent.OpenTimeOff(b.id)) }) {
                            Text("+ " + stringResource(R.string.catalog_time_off))
                        }
                        if (!b.owner) { // OWN-1: el dueño ya tiene la app
                            CardAction(onClick = { onIntent(CatalogIntent.InviteBarber(b.id)) }) {
                                Text(stringResource(R.string.catalog_invite))
                            }
                        }
                    }
                }
                if (b.owner) return@Column
                if (b.active) {
                    // TXT-1: para qué sirve «Darle la app» (si no la usa, no hace falta).
                    Text(
                        stringResource(R.string.catalog_invite_why, b.name),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
                // A16: también para un barbero desactivado (renunció o lo despidieron). Discreto: no es lo del día a día.
                TextButton(onClick = {
                    onIntent(CatalogIntent.OpenRevokeAccess(b.id))
                }, contentPadding = PaddingValues(horizontal = 0.dp)) {
                    Text(stringResource(R.string.catalog_revoke), color = cs.error, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/** CAT-1: acción de la tarjeta: compacta (caben tres en un teléfono) y en dorado (en gris parecía apagada). */
@Composable
private fun CardAction(onClick: () -> Unit, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    OutlinedButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = cs.primary),
        border = androidx.compose.foundation.BorderStroke(1.dp, cs.primary.copy(alpha = 0.6f)),
        content = content
    )
}

/** CAT-1: «jue 10 dic» o «vie 11 dic · 14:00–20:00» (corto, para la ficha). */
@Composable
private fun TimeOff.shortLabel(): String {
    val day = date.format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale.forLanguageTag("es-MX")))
        .replace(".", "")
        .lowercase()
    val r = range ?: return day
    return "$day · ${r.startLabel}–${r.endLabel}"
}

@Composable
private fun EmptyText(res: Int) {
    Text(
        stringResource(res),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(24.dp)
    )
}

@Composable
private fun Set<CatalogError>.textFor(vararg errors: CatalogError): String? =
    errors.firstOrNull { it in this }?.let { stringResource(it.messageRes()) }

/** Formularios del catálogo: se recorren sobre el teclado (BarberFormDialog). */
@Composable
private fun FormDialog(
    title: String,
    isSaving: Boolean,
    onIntent: (CatalogIntent) -> Unit,
    icon: ImageVector? = null,
    content: @Composable () -> Unit
) {
    BarberFormDialog(
        title = title,
        icon = icon,
        onDismiss = { onIntent(CatalogIntent.DismissDialog) },
        confirmText = stringResource(R.string.catalog_save),
        onConfirm = { onIntent(CatalogIntent.SaveDialog) },
        dismissText = stringResource(R.string.catalog_cancel),
        confirmEnabled = !isSaving,
        saving = isSaving,
        content = content
    )
}

@Composable
private fun SuggestionsDialog(form: CatalogDialog.Suggestions, isSaving: Boolean, onIntent: (CatalogIntent) -> Unit) {
    BarberFormDialog(
        title = stringResource(R.string.catalog_suggestions_title),
        onDismiss = { onIntent(CatalogIntent.DismissDialog) },
        confirmText = pluralStringResource(R.plurals.catalog_suggestions_add, form.selected.size, form.selected.size),
        onConfirm = { onIntent(CatalogIntent.SaveDialog) },
        dismissText = stringResource(R.string.catalog_cancel),
        confirmEnabled = !isSaving && form.selected.isNotEmpty(),
        saving = isSaving,
        icon = Icons.Filled.Add
    ) {
        Text(stringResource(R.string.catalog_suggestions_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        if (form.options.isEmpty()) BarberNotice(stringResource(R.string.catalog_suggestions_none), tone = Tone.INFO, focus = false)
        form.options.forEachIndexed { i, o ->
            Row(
                Modifier.fillMaxWidth().clickable { onIntent(CatalogIntent.SuggestionToggled(i)) }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = i in form.selected, onCheckedChange = { onIntent(CatalogIntent.SuggestionToggled(i)) })
                Column(Modifier.weight(1f)) {
                    Text(o.name)
                    Text(
                        stringResource(R.string.catalog_suggestion_line, durationLabel(o.durationMinutes), o.price.label),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        form.errors.textFor(CatalogError.TOO_MANY_ITEMS)?.let { BarberNotice(it) }
    }
}

/** CFG-1/DUR-1: duraciones comunes a un toque, también en horas (y se puede escribir otra en minutos). */
private val QUICK_MINUTES = listOf(15, 30, 45, 60, 90, 120)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ServiceDialog(form: ServiceForm, isSaving: Boolean, onIntent: (CatalogIntent) -> Unit) {
    val title = form.progress?.let { (i, n) -> stringResource(R.string.catalog_service_progress, i, n) }
        ?: stringResource(R.string.catalog_service)
    FormDialog(title, isSaving, onIntent, BarberIcons.Scissors) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BarberTextField(
                form.name,
                { onIntent(CatalogIntent.ServiceNameChanged(it)) },
                stringResource(R.string.catalog_service_name),
                error = form.errors.textFor(
                    CatalogError.NAME_REQUIRED,
                    CatalogError.NAME_TOO_LONG,
                    CatalogError.NAME_DUPLICATED,
                    CatalogError.TOO_MANY_ITEMS
                )
            )
            // DUR-1: duración y precio en una fila (campos cortos); abajo la duración a un toque, también en horas.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BarberTextField(
                    form.duration,
                    { onIntent(CatalogIntent.ServiceDurationChanged(it)) },
                    stringResource(R.string.catalog_duration),
                    modifier = Modifier.weight(1f),
                    keyboardType = KeyboardType.Number,
                    error = form.errors.textFor(CatalogError.DURATION_INVALID)
                )
                BarberTextField(
                    form.price,
                    { onIntent(CatalogIntent.ServicePriceChanged(it)) },
                    stringResource(R.string.catalog_price),
                    modifier = Modifier.weight(1f),
                    keyboardType = KeyboardType.Decimal,
                    error = form.errors.textFor(CatalogError.PRICE_INVALID)
                )
            }
            if (form.suggestedPrice) {
                Text(
                    stringResource(R.string.catalog_price_suggested),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                stringResource(R.string.catalog_duration_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                QUICK_MINUTES.forEach { m ->
                    BarberChip(
                        durationLabel(m),
                        form.duration.trim() == m.toString(),
                        { onIntent(CatalogIntent.ServiceDurationChanged(m.toString())) }
                    )
                }
            }
            // STY-1: mascarilla, tinte, cejas… no llevan cortes.
            if (Haircuts.offersStyles(form.name)) ServiceStyles(form, onIntent)
        }
    }
}

/**
 * R-14/R-17/ST-1: estilos del servicio. Arriba los elegidos (tocar uno lo quita), luego los más pedidos a un
 * toque, "Ver todos los cortes" abre la galería por categoría y "Otro estilo" para los que no estén.
 * El orden en que el dueño los elige es el orden en que el cliente los ve: sus mejores van primero.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ServiceStyles(form: ServiceForm, onIntent: (CatalogIntent) -> Unit) {
    Text(
        stringResource(R.string.catalog_styles_title, form.styles.size, ServiceDraft.MAX_STYLES),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(top = 8.dp)
    )
    Text(
        stringResource(R.string.catalog_styles_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    if (form.styles.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            form.styles.forEach { style ->
                BarberChip(style, true, { onIntent(CatalogIntent.ToggleServiceStyle(style)) })
            }
        }
    }
    form.errors.textFor(CatalogError.STYLES_INVALID)?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
    // ST-2: las categorías del servicio (Fade, Taper, Clásicos… o las de barba) en fichas y abajo TODOS sus cortes
    // con dibujo. Antes «Más pedidos» + una galería aparte: el resto de los cortes no se encontraba.
    // CB-2: el combo con cortes ya elegidos en otros servicios solo muestra las barbas.
    val categories = remember(form.name, form.cutsFromOtherServices) {
        Haircuts.categoriesFor(form.name).filter { !form.cutsFromOtherServices || it.id in Haircuts.beardCategoryIds }
    }
    if (form.cutsFromOtherServices) {
        Text(
            stringResource(R.string.catalog_combo_cuts_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary
        )
    }
    var category by rememberSaveable(form.name) { mutableIntStateOf(0) }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        categories.forEachIndexed { i, cat ->
            val picked = Haircuts.cutsOf(cat).count { cut -> form.styles.any { it.equals(cut.name, ignoreCase = true) } }
            BarberChip(
                if (picked > 0) stringResource(R.string.catalog_category_picked, cat.name, picked) else cat.name,
                i == category,
                { category = i }
            )
        }
    }
    categories.getOrNull(category)?.let { cat ->
        // MARK-1: marcar todos los cortes de la categoría de un toque (o quitarlos si ya están todos).
        val all = Haircuts.cutsOf(cat).all { cut -> form.styles.any { it.equals(cut.name, ignoreCase = true) } }
        TextButton({ onIntent(CatalogIntent.ToggleCategoryStyles(cat.id)) }) {
            Text(stringResource(if (all) R.string.catalog_unmark_all else R.string.catalog_mark_all, cat.name))
        }
        BarberTileGrid(Haircuts.cutsOf(cat)) { cut, modifier ->
            BarberHaircutTile(
                cut.name,
                HaircutIcons.small(cut.id),
                form.styles.any { it.equals(cut.name, ignoreCase = true) },
                { onIntent(CatalogIntent.ToggleServiceStyle(cut.name)) },
                modifier
            )
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        BarberTextField(
            form.styleInput,
            { onIntent(CatalogIntent.ServiceStyleInputChanged(it)) },
            stringResource(R.string.catalog_style_other),
            modifier = Modifier.weight(1f)
        )
        TextButton({ onIntent(CatalogIntent.AddServiceStyle) }, enabled = form.styleInput.isNotBlank()) {
            Text(stringResource(R.string.catalog_style_add))
        }
    }
}

@Composable
private fun BarberDialog(form: BarberForm, isSaving: Boolean, onIntent: (CatalogIntent) -> Unit) {
    FormDialog(stringResource(R.string.catalog_barber), isSaving, onIntent, Icons.Filled.Person) {
        BarberTextField(
            form.name,
            { onIntent(CatalogIntent.BarberNameChanged(it)) },
            stringResource(R.string.catalog_barber_name),
            error = form.errors.textFor(
                CatalogError.NAME_REQUIRED,
                CatalogError.NAME_TOO_LONG,
                CatalogError.NAME_DUPLICATED,
                CatalogError.TOO_MANY_ITEMS
            )
        )
    }
}

/**
 * HOR-1: primero los días (fichas Lun…Dom) y luego **un solo** «De / A» para todos. Antes cada día prendido sumaba
 * dos campos y un botón, y con 6 días el diálogo se volvía una lista larguísima. «Horario distinto por día» muestra
 * una línea por día (día, De, A).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleDialog(form: Schedule, isSaving: Boolean, onIntent: (CatalogIntent) -> Unit) {
    FormDialog(stringResource(R.string.catalog_schedule_of, form.barberName), isSaving, onIntent, Icons.Filled.DateRange) {
        val cs = MaterialTheme.colorScheme
        form.errors.textFor(CatalogError.SCHEDULE_RANGE_INVALID, CatalogError.SCHEDULE_OVERLAP)?.let {
            BarberNotice(it)
            Spacer(Modifier.height(8.dp))
        }
        Text(stringResource(R.string.catalog_schedule_days), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DayOfWeek.entries.forEach { day ->
                val on = form.days.getValue(day).enabled
                BarberChip(day.shortLabel(), on, { onIntent(CatalogIntent.DayToggled(day, !on)) })
            }
        }
        val enabled = form.days.toSortedMap().filterValues { it.enabled }
        if (enabled.isEmpty()) {
            Text(stringResource(R.string.catalog_schedule_none), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            return@FormDialog
        }
        val uniform = enabled.values.distinct().size == 1
        var perDay by rememberSaveable { mutableStateOf(!uniform) }
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.catalog_schedule_hours), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(4.dp))
        if (!perDay) {
            val first = enabled.values.first()
            first.extra.forEach { r ->
                Text(stringResource(R.string.catalog_extra_shift, r.startLabel, r.endLabel), color = cs.onSurfaceVariant)
            }
            // DS-2 «BarraTurno»: arrastrar los extremos cambia la hora de entrada y salida (cada 15 min).
            ShiftBarFor(
                first.start,
                first.end,
                form,
                { onIntent(CatalogIntent.AllDaysStartChanged(it)) },
                { onIntent(CatalogIntent.AllDaysEndChanged(it)) }
            )
            Row(Modifier.fillMaxWidth()) {
                BarberTimeField(
                    stringResource(R.string.catalog_from),
                    first.start,
                    { onIntent(CatalogIntent.AllDaysStartChanged(it)) },
                    modifier = Modifier.weight(1f),
                    shortcuts = listOf("09:00", "10:00")
                )
                Spacer(Modifier.width(8.dp))
                BarberTimeField(
                    stringResource(R.string.catalog_to),
                    first.end,
                    { onIntent(CatalogIntent.AllDaysEndChanged(it)) },
                    modifier = Modifier.weight(1f),
                    shortcuts = listOf("19:00", "20:00")
                )
            }
            TextButton(onClick = { perDay = true }) { Text(stringResource(R.string.catalog_schedule_per_day)) }
        } else {
            enabled.forEach { (day, draft) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(day.shortLabel(), Modifier.width(44.dp), style = MaterialTheme.typography.titleSmall)
                    BarberTimeField(
                        stringResource(R.string.catalog_from),
                        draft.start,
                        { onIntent(CatalogIntent.DayStartChanged(day, it)) },
                        modifier = Modifier.weight(1f),
                        shortcuts = listOf("09:00", "10:00")
                    )
                    Spacer(Modifier.width(8.dp))
                    BarberTimeField(
                        stringResource(R.string.catalog_to),
                        draft.end,
                        { onIntent(CatalogIntent.DayEndChanged(day, it)) },
                        modifier = Modifier.weight(1f),
                        shortcuts = listOf("19:00", "20:00")
                    )
                }
                // DS-3-b: la misma barra, un día por renglón.
                ShiftBarFor(
                    draft.start,
                    draft.end,
                    form,
                    { onIntent(CatalogIntent.DayStartChanged(day, it)) },
                    { onIntent(CatalogIntent.DayEndChanged(day, it)) },
                    Modifier.padding(start = 44.dp)
                )
                draft.extra.forEach { r ->
                    Text(
                        stringResource(R.string.catalog_extra_shift, r.startLabel, r.endLabel),
                        Modifier.padding(start = 44.dp),
                        color = cs.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            TextButton(onClick = {
                enabled.values.first().let { f ->
                    onIntent(CatalogIntent.AllDaysStartChanged(f.start))
                    onIntent(CatalogIntent.AllDaysEndChanged(f.end))
                }
                perDay = false
            }) { Text(stringResource(R.string.catalog_schedule_same)) }
        }
        LunchRow(form, onIntent)
    }
}

/** COM-1: «Hora de comida»: un interruptor y su rango; en ese hueco no se ofrecen citas (todos los días que trabaja). */
@Composable
private fun LunchRow(form: Schedule, onIntent: (CatalogIntent) -> Unit) {
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.catalog_lunch), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(R.string.catalog_lunch_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(form.lunch, { onIntent(CatalogIntent.LunchToggled(it)) })
    }
    if (form.lunch) {
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth()) {
            BarberTimeField(
                stringResource(R.string.catalog_lunch_from),
                form.lunchStart,
                { onIntent(CatalogIntent.LunchStartChanged(it)) },
                modifier = Modifier.weight(1f),
                shortcuts = listOf("14:00", "15:00")
            )
            Spacer(Modifier.width(8.dp))
            BarberTimeField(
                stringResource(R.string.catalog_lunch_to),
                form.lunchEnd,
                { onIntent(CatalogIntent.LunchEndChanged(it)) },
                modifier = Modifier.weight(1f),
                shortcuts = listOf("15:00", "16:00")
            )
        }
    }
}

/** «Lun», «Mar»… para las fichas del horario. */
private fun DayOfWeek.shortLabel(): String =
    getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.forLanguageTag("es-MX")).replace(".", "")
        .replaceFirstChar { it.uppercase() }

@Composable
private fun TimeOff.label(): String {
    val date = date.toInput()
    val r = range
    return if (r == null) {
        stringResource(R.string.catalog_time_off_line_day, date)
    } else {
        stringResource(R.string.catalog_time_off_line_range, date, r.startLabel, r.endLabel)
    }
}

@Composable
private fun TimeOffDialog(form: CatalogDialog.TimeOffForm, isSaving: Boolean, onIntent: (CatalogIntent) -> Unit) {
    val title = form.barberName?.let { stringResource(R.string.catalog_time_off_of, it) } ?: stringResource(R.string.catalog_close_shop)
    FormDialog(title, isSaving, onIntent, Icons.Filled.DateRange) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (form.barberId ==
                null
            ) {
                Text(stringResource(R.string.catalog_close_shop_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val dateError = form.errors.textFor(CatalogError.DATE_INVALID, CatalogError.TIME_OFF_PAST, CatalogError.TOO_MANY_ITEMS)
            BarberDateField(
                stringResource(R.string.catalog_time_off_date),
                form.date,
                { onIntent(CatalogIntent.TimeOffDateChanged(it)) },
                parse = ::parseDate,
                format = { it.toInput() },
                minDate = form.minDate,
                isError = dateError != null
            )
            dateError?.let { BarberNotice(it) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.catalog_time_off_whole_day), Modifier.weight(1f))
                Switch(form.wholeDay, { onIntent(CatalogIntent.TimeOffWholeDayToggled(it)) })
            }
            if (!form.wholeDay) {
                form.errors.textFor(CatalogError.SCHEDULE_RANGE_INVALID)?.let { BarberNotice(it) }
                Row(Modifier.fillMaxWidth()) {
                    BarberTimeField(
                        stringResource(R.string.catalog_from),
                        form.start,
                        { onIntent(CatalogIntent.TimeOffStartChanged(it)) },
                        modifier = Modifier.weight(1f),
                        shortcuts = listOf("09:00", "10:00")
                    )
                    Spacer(Modifier.width(8.dp))
                    BarberTimeField(
                        stringResource(R.string.catalog_to),
                        form.end,
                        { onIntent(CatalogIntent.TimeOffEndChanged(it)) },
                        modifier = Modifier.weight(1f),
                        shortcuts = listOf("19:00", "20:00")
                    )
                }
            }
            Text(stringResource(R.string.catalog_time_off_existing), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Preview
@Composable
private fun CatalogPreview() = BarberTheme {
    CatalogScreen(
        CatalogState(
            tenantId = "t",
            canEdit = true,
            catalog = Catalog(
                listOf(Service("1", "Corte clásico", 30, Money(15_000)), Service("2", "Barba", 20, Money(9_950), active = false)),
                emptyList(),
                2
            )
        ),
        {},
        {}
    )
}

/** UI-3: el código grande en un recuadro punteado dorado; tocarlo lo copia. */
@Composable
private fun InviteCode(code: String) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Surface(
            onClick = {
                clipboard.setText(AnnotatedString(code))
                copied = true
            },
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    code,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 6.sp
                )
                Text(
                    stringResource(if (copied) R.string.catalog_invite_copied else R.string.catalog_invite_tap_copy),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            stringResource(R.string.catalog_invite_hint),
            Modifier.padding(top = 12.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * HOY-1: solo la hoja del horario de un barbero, encima de la pantalla que la abre («Hoy»). Antes se
 * navegaba al catálogo y de regreso: dos animaciones y el catálogo cruzándose con «Hoy» (se sentía lento).
 */
@Composable
fun BarberHoursSheet(barberId: String, onDone: () -> Unit, viewModel: CatalogViewModel = koinViewModel(key = "barber-hours")) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(barberId) { viewModel.onIntent(CatalogIntent.EditHoursOf(barberId)) }
    com.barberia.core.mvi.CollectEffects(viewModel.effects) { if (it == CatalogEffect.HoursDone) onDone() }
    state.failure?.let {
        BarberErrorDialog(stringResource(it.messageRes(), *it.messageArgs()), { viewModel.onIntent(CatalogIntent.DismissFailure) })
    }
    (state.dialog as? Schedule)?.let { ScheduleDialog(it, state.isSaving, viewModel::onIntent) }
}

/** La «BarraTurno» de un horario «HH:mm»–«HH:mm» (con la comida rayada); no se pinta si las horas no se entienden. */
@Composable
private fun ShiftBarFor(
    start: String,
    end: String,
    form: Schedule,
    onStart: (String) -> Unit,
    onEnd: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val from = start.toMinutesOrNull() ?: return
    val to = end.toMinutesOrNull() ?: return
    if (from >= to) return
    // Empieza a las 6:00 y solo baja (si entra antes): si cambiara a media arrastrada, la barra perdería el dedo.
    val low = remember { intArrayOf(SHIFT_BAR_START) }
    low[0] = shiftBarStart(low[0], from)
    val dayStart = low[0]
    BarberShiftBar(
        startMinute = from,
        endMinute = to,
        onChange = { s, e ->
            if (s != from) onStart(s.hhmm())
            if (e != to) onEnd(e.hhmm())
        },
        startLabel = stringResource(R.string.catalog_from),
        endLabel = stringResource(R.string.catalog_to),
        modifier = modifier,
        dayStart = dayStart,
        step = SHIFT_BAR_STEP,
        // COM-1: la hora de comida, rayada sobre la barra.
        breakStart = form.lunchStart.toMinutesOrNull()?.takeIf { form.lunch },
        breakEnd = form.lunchEnd.toMinutesOrNull()?.takeIf { form.lunch },
        showTimes = false
    )
}

private const val SHIFT_BAR_START = 6 * 60

/** El inicio de la barra: el actual, o la hora en punto anterior a [from] si entra más temprano. Nunca sube. */
internal fun shiftBarStart(current: Int, from: Int): Int = minOf(current, from - from % 60)
private const val SHIFT_BAR_STEP = 15

/** «HH:mm» → minutos del día (null si no se entiende). */
internal fun String.toMinutesOrNull(): Int? {
    val parts = split(':')
    val h = parts.getOrNull(0)?.trim()?.toIntOrNull() ?: return null
    val m = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: return null
    return (h * 60 + m).takeIf { h >= 0 && m in 0..59 && it <= 24 * 60 }
}

internal fun Int.hhmm(): String = "%02d:%02d".format(this / 60, this % 60)
