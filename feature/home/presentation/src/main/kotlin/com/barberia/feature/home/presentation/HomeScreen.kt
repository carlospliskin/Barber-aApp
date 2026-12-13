package com.barberia.feature.home.presentation

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.designsystem.component.AppLockRow
import com.barberia.core.designsystem.component.BarberDangerZone
import com.barberia.core.designsystem.component.BarberNavBar
import com.barberia.core.designsystem.component.BarberNavItem
import com.barberia.core.designsystem.component.BarberNotice
import com.barberia.core.designsystem.component.BarberPill
import com.barberia.core.designsystem.component.BarberSettingsGroup
import com.barberia.core.designsystem.component.BarberSettingsRow
import com.barberia.core.designsystem.component.BarberTile
import com.barberia.core.designsystem.component.BarberTileRow
import com.barberia.core.designsystem.component.Tone
import com.barberia.core.designsystem.tap.OutlinedButton
import com.barberia.core.designsystem.tap.TextButton
import com.barberia.feature.agenda.presentation.agenda.AgendaRoute
import com.barberia.feature.agenda.presentation.today.TodayPanel
import com.barberia.feature.auth.domain.model.AppMode
import com.barberia.feature.auth.presentation.account.StaffAccessCard
import com.barberia.feature.auth.presentation.common.labelRes
import com.barberia.feature.auth.presentation.verify.VerifyEmailCard
import com.barberia.feature.booking.presentation.client.ClientHomeRoute
import com.barberia.feature.catalog.presentation.CatalogRoute
import com.barberia.feature.catalog.presentation.FirstStepsCard
import com.barberia.feature.catalog.presentation.FirstStepsViewModel
import com.barberia.feature.game.presentation.MemoryEntryCard
import com.barberia.feature.home.presentation.R
import com.barberia.feature.news.domain.NewsAudience
import com.barberia.feature.news.presentation.NewsBell
import com.barberia.feature.shop.presentation.clients.ClientsRoute
import com.barberia.feature.shop.presentation.owner.ShareCodeButton
import com.barberia.feature.shop.presentation.owner.ShopLicenseCard
import com.barberia.feature.shop.presentation.owner.ShopSettingsSection
import com.barberia.feature.vendor.presentation.VendorEntryCard
import org.koin.androidx.compose.koinViewModel

/** NAV-3/NAV-4: la barra del lienzo. El dueño: Hoy · Agenda · Catálogo · Clientes · Más; el barbero: Hoy · Mi agenda · Perfil. */
internal enum class HomeTab { TODAY, AGENDA, SERVICES, CLIENTS, SETTINGS }

internal fun homeTabs(isOwner: Boolean): List<HomeTab> =
    if (isOwner) HomeTab.entries else listOf(HomeTab.TODAY, HomeTab.AGENDA, HomeTab.SETTINGS)

/** «Ajustes» del dueño es «Más» (ahí también están Ventas e Inventario); «Mis servicios» es «Catálogo». */
internal fun tabLabel(tab: HomeTab, isOwner: Boolean): Int = when (tab) {
    HomeTab.TODAY -> R.string.home_tab_today
    HomeTab.AGENDA -> if (isOwner) R.string.home_tab_agenda else R.string.home_tab_my_agenda
    HomeTab.SERVICES -> if (isOwner) R.string.home_tab_catalog else R.string.home_services
    HomeTab.CLIENTS -> R.string.home_tab_clients
    HomeTab.SETTINGS -> if (isOwner) R.string.home_tab_more else R.string.home_tab_profile
}

/**
 * Inicio del personal (bloque 12): pestañas **solo con texto** abajo.
 * - Hoy: siguiente cita y resumen del día; el dueño además agenda, edita el catálogo y comparte su código.
 * - Clientes (solo dueño): abre la lista.
 * - Ajustes: plan, zona, colores y la cuenta. Lo que se configura una vez ya no estorba en el día a día.
 * El cliente tiene su propio inicio.
 */
@Composable
fun HomeRoute(
    mode: AppMode,
    onOpenCatalog: () -> Unit,
    onBook: () -> Unit,
    onOpenBarbers: () -> Unit = onOpenCatalog,
    onBookAgain: (com.barberia.feature.booking.domain.model.LastVisit) -> Unit,
    onBookPopular: (com.barberia.feature.booking.domain.model.PopularStyle) -> Unit = {},
    onReschedule: (com.barberia.feature.booking.domain.model.Appointment) -> Unit = {},
    onOpenClients: () -> Unit,
    onOpenInventory: () -> Unit = {},
    onOpenSales: () -> Unit = {},
    onOpenVendor: () -> Unit = {},
    onAddWalkIn: () -> Unit,
    onDeleteAccount: () -> Unit,
    /** NAV-3: la agenda como pestaña agenda en un hueco o mueve una cita (las mismas rutas que la pantalla suelta). */
    onAddInGap: (date: java.time.LocalDate, barberId: String, minute: Int) -> Unit = { _, _, _ -> onAddWalkIn() },
    onMove: (com.barberia.feature.booking.domain.model.Appointment) -> Unit = {},
    /** NEWS-1: la campanita abre las noticias del CEO (clientes o dueños). */
    onOpenNews: (NewsAudience) -> Unit = {},
    /** GAME-1: el memorama (solo el cliente). */
    onOpenGame: () -> Unit = {},
    viewModel: HomeViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (mode == AppMode.CLIENT && state.loaded && !state.emailVerified) {
        // EM-4: el cliente reserva solo con el correo verificado (las reglas también lo exigen).
        Column(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ProfileHeader(mode, state)
            VerifyEmailCard()
            AccountActions(mode, viewModel, onDeleteAccount)
        }
        return
    }
    if (mode == AppMode.CLIENT) {
        ClientHomeRoute(
            onBook = onBook,
            onBookAgain = onBookAgain,
            onBookPopular = onBookPopular,
            onReschedule = onReschedule,
            onSignOut = { viewModel.onIntent(HomeIntent.SignOut) },
            onDeleteAccount = onDeleteAccount,
            onSwitchMode = if (state.canSwitchMode) ({ viewModel.onIntent(HomeIntent.SwitchMode) }) else null,
            displayName = state.displayName,
            extraSettings = {
                MemoryEntryCard(onOpen = onOpenGame) // GAME-1: Perfil → «Jugar memorama», siempre
                VendorEntryCard(onOpen = onOpenVendor) // VEN-1: proveedor que solo es cliente
            },
            headerAction = { NewsBell(NewsAudience.CLIENTS, { onOpenNews(NewsAudience.CLIENTS) }) }, // NEWS-1
            onPlay = onOpenGame
        )
        return
    }
    if (!state.loaded) return // X1: no se decide nada (ni se crean códigos) hasta conocer al usuario
    val isOwner = mode == AppMode.OWNER
    // A14: el dueño opera solo con el correo verificado (las reglas también lo exigen).
    val ownerLocked = isOwner && !state.emailVerified
    val tabs = homeTabs(isOwner)
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tab = tabIndex.takeIf { it in tabs.indices } ?: 0 // cambió de dueño a barbero con otra pestaña abierta
    // NAV-3: «Revisar» en Hoy abre la pestaña Agenda en el día de la cita; cualquier otro camino, en hoy.
    var agendaAt by rememberSaveable { mutableStateOf<String?>(null) }
    val openTab: (HomeTab) -> Unit = { t ->
        if (t == HomeTab.AGENDA) agendaAt = null
        tabs.indexOf(t).takeIf { it >= 0 }?.let { tabIndex = it }
    }
    // NAV-2: «atrás» en otra pestaña regresa a Hoy en vez de salir de la app.
    // BACK-1: con el gesto de deslizar la pestaña se va hacia atrás siguiendo el dedo (predictive back).
    var backProgress by remember { mutableFloatStateOf(0f) }
    PredictiveBackHandler(enabled = tab != 0) { events ->
        try {
            events.collect { backProgress = it.progress }
            tabIndex = 0
        } finally {
            backProgress = 0f
        }
    }
    val backDrag = Modifier.graphicsLayer {
        val p = backProgress
        translationX = size.width * BACK_SHIFT * p
        scaleX = 1f - BACK_SHRINK * p
        scaleY = 1f - BACK_SHRINK * p
        alpha = 1f - BACK_FADE * p
    }
    val labels = tabs.map { stringResource(tabLabel(it, isOwner)) }
    Scaffold(
        bottomBar = {
            if (!ownerLocked) {
                BarberNavBar(
                    items = tabs.mapIndexed { i, t ->
                        BarberNavItem(
                            labels[i],
                            when (t) {
                                HomeTab.TODAY -> Icons.Filled.Home

                                HomeTab.AGENDA -> Icons.Filled.DateRange

                                HomeTab.SERVICES -> com.barberia.core.designsystem.component.BarberIcons.Scissors

                                HomeTab.CLIENTS -> com.barberia.core.designsystem.icon.BarberIcons.Group

                                HomeTab.SETTINGS ->
                                    if (isOwner) com.barberia.core.designsystem.icon.BarberIcons.MoreHoriz else Icons.Filled.Person
                            }
                        )
                    },
                    selected = tab,
                    // NAV-2: «Mis servicios» se abre aquí mismo, con la barra visible.
                    onSelect = { i -> openTab(tabs[i]) }
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        val tabBox = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).then(backDrag)
        if (!ownerLocked) {
            when (tabs[tab]) {
                // NAV-2: el catálogo como pestaña; su propia barra de arriba, sin flecha.
                HomeTab.SERVICES -> {
                    Box(tabBox) { CatalogRoute(onBack = null) }
                    return@Scaffold
                }

                // NAV-3: agenda y clientes también, sin flecha (siguen existiendo sueltas para los avisos).
                HomeTab.AGENDA -> {
                    Box(tabBox) {
                        key(agendaAt) {
                            AgendaRoute(
                                onBack = null,
                                onAddWalkIn = onAddWalkIn,
                                onAddInGap = onAddInGap,
                                onMove = onMove,
                                initialDate = agendaAt?.let(java.time.LocalDate::parse),
                                openToday = true,
                                title = labels[tab]
                            )
                        }
                    }
                    return@Scaffold
                }

                HomeTab.CLIENTS -> {
                    Box(tabBox) { ClientsRoute(onBack = null, onOpenAgenda = { openTab(HomeTab.AGENDA) }) }
                    return@Scaffold
                }

                else -> Unit
            }
        }
        Column(
            Modifier.fillMaxSize().padding(padding).then(backDrag).statusBarsPadding().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when {
                ownerLocked -> {
                    ProfileHeader(mode, state)
                    VerifyEmailCard()
                    AccountActions(mode, viewModel, onDeleteAccount)
                }

                tabs[tab] == HomeTab.SETTINGS -> Settings(
                    mode,
                    state,
                    viewModel,
                    onDeleteAccount,
                    onOpenVendor,
                    onOpenSales,
                    onOpenInventory
                )

                else -> Today(
                    isOwner,
                    state.displayName,
                    // NAV-3/NAV-4: la agenda ya está abajo (dueño y barbero): el mosaico cambia de pestaña.
                    { openTab(HomeTab.AGENDA) },
                    onAddWalkIn,
                    onOpenCatalog,
                    onOpenSales,
                    if (isOwner) ({ openTab(HomeTab.CLIENTS) }) else onOpenClients,
                    onOpenBarbers,
                    onAddAddress = { openTab(HomeTab.SETTINGS) }, // OWN-2: la dirección se escribe en Ajustes
                    onOpenAgendaAt = { d ->
                        openTab(HomeTab.AGENDA)
                        agendaAt = d.toString()
                    },
                    onOpenInventory = onOpenInventory,
                    onOpenNews = onOpenNews
                )
            }
        }
    }
}

@Composable
private fun Today(
    isOwner: Boolean,
    displayName: String,
    onOpenAgenda: () -> Unit,
    onAddWalkIn: () -> Unit,
    onOpenCatalog: () -> Unit,
    onOpenSales: () -> Unit,
    onOpenClients: () -> Unit,
    onOpenBarbers: () -> Unit,
    onAddAddress: () -> Unit,
    onOpenAgendaAt: (java.time.LocalDate) -> Unit,
    onOpenInventory: () -> Unit,
    onOpenNews: (NewsAudience) -> Unit
) {
    // HOY-1: el horario de un barbero se cambia en una hoja encima de «Hoy», sin ir al catálogo.
    var hoursOf by rememberSaveable { mutableStateOf<String?>(null) }
    hoursOf?.let { id -> com.barberia.feature.catalog.presentation.BarberHoursSheet(id, { hoursOf = null }) }
    // NT-1: el personal también recibe avisos (citas nuevas); se pide el permiso una vez.
    com.barberia.feature.booking.presentation.client.AskNotificationPermissionOnce()
    // OB-1: mientras falte el catálogo, lo primero es armarlo; "Agendar cliente" lleva allá.
    val steps: FirstStepsViewModel = koinViewModel()
    val progress by steps.state.collectAsStateWithLifecycle()
    val needsSetup = isOwner && progress.progress?.done == false
    if (isOwner) ShopLicenseCard(urgentSlot = true) else StaffAccessCard() // solo aparecen si hace falta
    TodayPanel(
        displayName = displayName,
        onOpenAgenda = onOpenAgenda,
        headerAction = {
            // NEWS-1: el dueño ve las noticias de dueños; el barbero, las de clientes. QR-1: el código siempre a la mano.
            val audience = if (isOwner) NewsAudience.OWNERS else NewsAudience.CLIENTS
            NewsBell(audience, { onOpenNews(audience) })
            if (isOwner) ShareCodeButton()
        },
        afterHeader = {
            if (needsSetup) FirstStepsCard(onOpenCatalog = onOpenCatalog, viewModel = steps, onOpenBarbers = onOpenBarbers)
        },
        onOpenSales = onOpenSales,
        onEditHours = if (isOwner) onOpenBarbers else null,
        onAddAddress = if (isOwner) onAddAddress else null,
        onOpenAgendaAt = onOpenAgendaAt,
        onOpenInventory = if (isOwner) onOpenInventory else null,
        onEditBarberHours = if (isOwner) ({ id -> hoursOf = id }) else null
    ) { today ->
        // HOME-1: acciones en cuadrícula de 2 columnas, todas del mismo alto en cualquier pantalla.
        BarberTileRow {
            BarberTile(
                title = stringResource(R.string.home_walkin),
                subtitle = stringResource(if (needsSetup) R.string.home_walkin_locked else R.string.home_walkin_sub),
                onClick = if (needsSetup) onOpenCatalog else onAddWalkIn,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            if (isOwner) {
                // NAV-1: «Mis clientes» con badge de los que faltan por atender hoy («Mis servicios» va en la barra).
                val waiting = today.overview?.waiting ?: 0
                BarberTile(
                    title = stringResource(R.string.home_my_clients),
                    subtitle = if (waiting > 0) {
                        pluralStringResource(R.plurals.home_clients_waiting, waiting, waiting)
                    } else {
                        stringResource(R.string.home_clients_sub)
                    },
                    onClick = onOpenClients,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    badge = waiting
                )
            } else {
                // PRD-2-b: el barbero vende en mostrador (Ventas en modo «solo vender»).
                BarberTile(
                    title = stringResource(R.string.home_counter_sale),
                    subtitle = stringResource(R.string.home_counter_sale_sub),
                    onClick = onOpenSales,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }
        if (isOwner) {
            BarberTileRow {
                // OWN-2: «Mis barberos»: cuántos ocupan lugar del plan; el dueño que atiende va aparte.
                BarberTile(
                    title = stringResource(R.string.home_barbers),
                    value = today.maxBarbers?.let { stringResource(R.string.home_barbers_value, today.countedBarbers, it) }
                        ?: today.countedBarbers.toString(),
                    subtitle = stringResource(if (today.ownerWorks) R.string.home_barbers_sub_owner else R.string.home_barbers_sub),
                    onClick = onOpenBarbers,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                if (needsSetup) {
                    androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                } else {
                    // VT-1: cuánto se cobró en el mes y a qué horas llega más gente.
                    BarberTile(
                        title = stringResource(R.string.home_sales),
                        subtitle = stringResource(R.string.home_sales_sub),
                        onClick = onOpenSales,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
            }
        }
    }
}

/**
 * R-9: Ajustes por secciones. Arriba quién eres; luego lo de la barbería (plan, premios, colores), lo general
 * (zona) y al final la cuenta, con botones de ancho completo (eliminar en rojo, grande).
 */
@Composable
private fun Settings(
    mode: AppMode,
    state: HomeState,
    viewModel: HomeViewModel,
    onDeleteAccount: () -> Unit,
    onOpenVendor: () -> Unit,
    onOpenSales: () -> Unit,
    onOpenInventory: () -> Unit
) {
    ProfileHeader(mode, state)
    VendorEntryCard(onOpen = onOpenVendor) // bloque 11: solo el proveedor la ve
    if (mode == AppMode.OWNER) {
        // NAV-3: «Más» del lienzo empieza con el negocio (antes solo desde los mosaicos de Hoy).
        BarberSettingsGroup(stringResource(R.string.home_section_business)) {
            BarberSettingsRow(
                Icons.AutoMirrored.Filled.List,
                stringResource(R.string.home_more_sales),
                onOpenSales,
                stringResource(R.string.home_more_sales_sub)
            )
            BarberSettingsRow(
                Icons.Filled.ShoppingCart,
                stringResource(R.string.home_more_inventory),
                onOpenInventory,
                stringResource(R.string.home_more_inventory_sub)
            )
        }
    }
    if (mode == AppMode.OWNER) ShopSettingsSection(stringResource(R.string.home_section_shop)) // plan, premios, colores, zona
    SectionTitle(stringResource(R.string.home_section_account))
    AppLockRow() // BIO-1
    com.barberia.core.designsystem.component.BatteryHelpRow() // OEM-1
    AccountActions(mode, viewModel, onDeleteAccount)
}

@Composable
private fun AccountActions(mode: AppMode, viewModel: HomeViewModel, onDeleteAccount: () -> Unit) {
    // MODE-1: dueño (o barbero) que también es cliente: cambia sin cerrar sesión.
    if (viewModel.state.collectAsStateWithLifecycle().value.canSwitchMode) {
        OutlinedButton(
            onClick = { viewModel.onIntent(HomeIntent.SwitchMode) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            // El barbero cambia entre barbero y cliente, no dueño.
            Text(
                stringResource(if (mode == AppMode.BARBER) R.string.home_switch_mode_staff else R.string.home_switch_mode),
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
    OutlinedButton(
        onClick = { viewModel.onIntent(HomeIntent.SignOut) },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(50.dp)
    ) {
        Text(stringResource(R.string.home_sign_out), style = MaterialTheme.typography.titleMedium)
    }
    // DEL-1: borrar la cuenta no se deshace: al fondo, aparte de «Cerrar sesión».
    BarberDangerZone(
        stringResource(R.string.home_section_danger),
        stringResource(R.string.home_delete_account_hint),
        stringResource(R.string.home_delete_account),
        onDeleteAccount
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        letterSpacing = 1.5.sp,
        modifier = Modifier.padding(top = 12.dp)
    )
}

@Composable
private fun ProfileHeader(mode: AppMode, state: HomeState) {
    val cs = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(56.dp).clip(CircleShape).background(cs.primary), contentAlignment = Alignment.Center) {
            Text(
                state.displayName.trim().take(1).uppercase(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = cs.onPrimary
            )
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(state.displayName, style = MaterialTheme.typography.titleLarge)
            Text(state.email, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        }
        // U8: etiqueta en español (antes mostraba el nombre interno: "barber").
        BarberPill(stringResource(mode.labelRes()))
    }
    if (!state.emailVerified &&
        mode == AppMode.BARBER
    ) {
        BarberNotice(stringResource(R.string.home_check_email), tone = Tone.WARNING, focus = false)
    }
}

// BACK-1: cuánto se corre, se encoge y se apaga la pestaña al deslizar para regresar.
private const val BACK_SHIFT = 0.12f
private const val BACK_SHRINK = 0.06f
private const val BACK_FADE = 0.3f
