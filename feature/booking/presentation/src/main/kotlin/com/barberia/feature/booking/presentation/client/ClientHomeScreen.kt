package com.barberia.feature.booking.presentation.client

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.designsystem.component.AppLockRow
import com.barberia.core.designsystem.component.BarberButton
import com.barberia.core.designsystem.component.BarberDangerButton
import com.barberia.core.designsystem.component.BarberDangerZone
import com.barberia.core.designsystem.component.BarberDateBadge
import com.barberia.core.designsystem.component.BarberDialogContext
import com.barberia.core.designsystem.component.BarberFailureDialog
import com.barberia.core.designsystem.component.BarberFormDialog
import com.barberia.core.designsystem.component.BarberHaircutBadge
import com.barberia.core.designsystem.component.BarberHomeHeader
import com.barberia.core.designsystem.component.BarberLoadingDialog
import com.barberia.core.designsystem.component.BarberNavBar
import com.barberia.core.designsystem.component.BarberNavItem
import com.barberia.core.designsystem.component.BarberNotice
import com.barberia.core.designsystem.component.BarberPill
import com.barberia.core.designsystem.component.BarberSettingsDivider
import com.barberia.core.designsystem.component.BarberSettingsGroup
import com.barberia.core.designsystem.component.BarberSettingsRow
import com.barberia.core.designsystem.component.BarberSheet
import com.barberia.core.designsystem.component.BarberTextField
import com.barberia.core.designsystem.component.HaircutIcons
import com.barberia.core.designsystem.component.Tone
import com.barberia.core.designsystem.component.durationLabel
import com.barberia.core.designsystem.tap.OutlinedButton
import com.barberia.core.designsystem.tap.TextButton
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.AppointmentStatus
import com.barberia.feature.booking.domain.model.CutSuggestion
import com.barberia.feature.booking.domain.model.LastVisit
import com.barberia.feature.booking.presentation.R
import com.barberia.feature.booking.presentation.common.ShopHoursSheet
import com.barberia.feature.booking.presentation.common.Until
import com.barberia.feature.booking.presentation.common.currentPosition
import com.barberia.feature.booking.presentation.common.cutIcon
import com.barberia.feature.booking.presentation.common.dayParts
import com.barberia.feature.booking.presentation.common.greeting
import com.barberia.feature.booking.presentation.common.hasLocationPermission
import com.barberia.feature.booking.presentation.common.headerStatus
import com.barberia.feature.booking.presentation.common.messageRes
import com.barberia.feature.booking.presentation.common.openDirections
import com.barberia.feature.booking.presentation.common.shortLabel
import com.barberia.feature.booking.presentation.common.weekdayLabel
import com.barberia.feature.booking.presentation.invite.RedeemInviteCard
import com.barberia.feature.booking.presentation.loyalty.LoyaltyCard
import com.barberia.feature.booking.presentation.loyalty.LoyaltyViewModel
import com.barberia.feature.booking.presentation.loyalty.RewardsTab
import com.barberia.feature.catalog.domain.model.Haircuts
import com.barberia.feature.catalog.domain.model.TimeRange
import com.barberia.feature.catalog.domain.model.WeeklySchedule
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@Composable
fun ClientHomeRoute(
    onBook: () -> Unit,
    onBookAgain: (LastVisit) -> Unit = {},
    onBookPopular: (com.barberia.feature.booking.domain.model.PopularStyle) -> Unit = {},
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit = {},
    /** MODE-1: dueño o barbero que entró como cliente: regresa a elegir modo. null si solo es cliente. */
    onSwitchMode: (() -> Unit)? = null,
    displayName: String = "",
    onReschedule: (Appointment) -> Unit = {},
    extraSettings: @Composable () -> Unit = {},
    /** NEWS-1: la campanita de noticias en el encabezado; la pone otro módulo (booking no la conoce). */
    headerAction: @Composable () -> Unit = {},
    /** GAME-1: abre el memorama (la tarjeta sale solo el día de su cita). */
    onPlay: (() -> Unit)? = null,
    viewModel: ClientHomeViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AskNotificationPermissionOnce()
    // Q-R: código que llegó por el enlace de unirse.html; se usa en cuanto hay sesión y todavía no hay barbería.
    val pending: PendingShareCode = koinInject()
    val pendingCode by pending.code.collectAsStateWithLifecycle()
    LaunchedEffect(pendingCode, state.uid, state.loading) {
        if (pendingCode != null && state.uid != null && !state.loading) {
            val code = pending.consume() ?: return@LaunchedEffect
            val referrer = pending.takeReferrer() // REF-1
            if (state.shop == null) viewModel.onIntent(ClientHomeIntent.Scanned(code, referrer))
        }
    }
    val context = LocalContext.current
    var scanUnavailable by remember { mutableStateOf(false) }
    val scan = {
        scanUnavailable = false
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        GmsBarcodeScanning.getClient(context, options).startScan()
            .addOnSuccessListener { b -> b.rawValue?.let { viewModel.onIntent(ClientHomeIntent.Scanned(it)) } }
            .addOnFailureListener { scanUnavailable = true }
        Unit
    }
    // R-1: la cuenta regresiva de la próxima cita se refresca cada minuto.
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            viewModel.onIntent(ClientHomeIntent.Tick)
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalReschedule provides onReschedule) {
        ClientHomeScreen(
            state,
            viewModel::onIntent,
            onBook,
            onSignOut,
            onDeleteAccount,
            onScan = scan,
            scanUnavailable = scanUnavailable,
            displayName = displayName,
            onBookAgain = onBookAgain,
            onBookPopular = onBookPopular,
            extraSettings = extraSettings,
            onSwitchMode = onSwitchMode,
            headerAction = headerAction,
            onPlay = onPlay
        )
    }
}

/** N4: "Cambiar hora" abre la reserva con la cita; se pasa así para no cruzar cinco pantallas. */
private val LocalReschedule = androidx.compose.runtime.staticCompositionLocalOf<(Appointment) -> Unit> { {} }

/**
 * NAV-5: la barra del cliente del lienzo. «Reservar» no es una pestaña: abre el flujo de reserva que ya existe
 * (servicio → barbero → hora → confirmar, con su propia flecha atrás) y la barra se queda donde estaba.
 */
internal enum class ClientTab(val opensBooking: Boolean = false) { HOME, BOOK(opensBooking = true), APPOINTMENTS, REWARDS, PROFILE }

/** NAV-5-b: si el dueño apagó los premios, no hay pestaña Premios (el aviso de faltas sigue en Inicio). */
internal fun clientTabs(rewardsEnabled: Boolean): List<ClientTab> =
    if (rewardsEnabled) ClientTab.entries else ClientTab.entries - ClientTab.REWARDS

internal fun clientTabLabel(tab: ClientTab): Int = when (tab) {
    ClientTab.HOME -> R.string.client_tab_home
    ClientTab.BOOK -> R.string.client_tab_book
    ClientTab.APPOINTMENTS -> R.string.client_tab_appointments
    ClientTab.REWARDS -> R.string.client_tab_rewards
    ClientTab.PROFILE -> R.string.client_tab_profile
}

private fun clientTabIcon(tab: ClientTab) = when (tab) {
    ClientTab.HOME -> Icons.Filled.Home
    ClientTab.BOOK -> Icons.Filled.Add
    ClientTab.APPOINTMENTS -> Icons.Filled.DateRange
    ClientTab.REWARDS -> Icons.Filled.Star
    ClientTab.PROFILE -> Icons.Filled.Person
}

/**
 * Inicio del cliente. Sin barbería: solo unirse. Con barbería (NAV-5): Inicio (próxima cita grande, reservar y
 * puntos) · Reservar · Mis citas · Premios · Perfil (cambiar de barbería, invitación, sesión y borrar cuenta).
 */
@Composable
fun ClientHomeScreen(
    state: ClientHomeState,
    onIntent: (ClientHomeIntent) -> Unit,
    onBook: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit = {},
    onScan: () -> Unit = {},
    scanUnavailable: Boolean = false,
    displayName: String = "",
    onBookAgain: (LastVisit) -> Unit = {},
    onBookPopular: (com.barberia.feature.booking.domain.model.PopularStyle) -> Unit = {},
    // VEN-1: lo que otro módulo agrega a Ajustes (la entrada al panel del proveedor); booking no lo conoce.
    extraSettings: @Composable () -> Unit = {},
    onSwitchMode: (() -> Unit)? = null,
    headerAction: @Composable () -> Unit = {},
    onPlay: (() -> Unit)? = null
) {
    val shop = state.shop
    if (shop == null) {
        // MODE-1: el dueño que entró como cliente regresa con la flecha (o atrás) a elegir modo.
        if (onSwitchMode != null) androidx.activity.compose.BackHandler(onBack = onSwitchMode)
        Column(
            Modifier.fillMaxSize().systemBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            onSwitchMode?.let { com.barberia.core.designsystem.component.BarberBackButton(it) }
            JoinContent(state, onIntent, onScan, scanUnavailable)
            Spacer(Modifier.height(24.dp))
            extraSettings()
            JoinAccountFooter(onSignOut, onDeleteAccount)
        }
        return
    }
    var tab by rememberSaveable { mutableStateOf(ClientTab.HOME) }
    state.confirmCancel?.let { ConfirmCancelDialog(it, onIntent) }
    BarberLoadingDialog(state.cancellingId != null, stringResource(R.string.client_cancelling)) // NET-2
    // U10: con penalización vigente tampoco se entra a reservar desde la barra.
    val loyalty: LoyaltyViewModel = koinViewModel()
    val loyaltyState by loyalty.state.collectAsStateWithLifecycle()
    // NAV-5-b: sin premios no hay pestaña Premios. Mientras carga la ficha se muestra (lo común): la barra no brinca.
    val tabs = clientTabs(rewardsEnabled = !loyaltyState.loaded || loyaltyState.rewardsEnabled)
    val shown = tab.takeIf { it in tabs } ?: ClientTab.HOME // se apagaron con Premios abierta (sin escribir al dibujar)
    val items = tabs.map { BarberNavItem(stringResource(clientTabLabel(it)), clientTabIcon(it)) }
    Scaffold(
        bottomBar = {
            BarberNavBar(items, tabs.indexOf(shown), { i ->
                val picked = tabs[i]
                if (picked.opensBooking) {
                    if (loyaltyState.canBook) onBook() else tab = ClientTab.HOME
                } else {
                    tab = picked
                }
            })
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).statusBarsPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            BarberFailureDialog(state.failure, { onIntent(ClientHomeIntent.DismissFailure) }) { stringResource(it.messageRes()) } // NET-2
            when (shown) {
                ClientTab.HOME, ClientTab.BOOK -> HomeTab(
                    state,
                    shop.name,
                    shop.zone,
                    displayName,
                    onIntent,
                    onBook,
                    onBookAgain,
                    onBookPopular,
                    headerAction,
                    onPlay
                ) {
                    tab = ClientTab.APPOINTMENTS
                }

                ClientTab.APPOINTMENTS -> AppointmentsTab(state, onIntent)

                ClientTab.REWARDS -> RewardsTab(loyalty)

                ClientTab.PROFILE -> ClientSettings(shop.name, onIntent, onSignOut, onDeleteAccount, extraSettings, onSwitchMode)
            }
        }
    }
}

/**
 * JOIN-1: un solo camino a la vista. Lo común es escanear el QR del local (botón principal); si no, el código.
 * La invitación del barbero ya no es un segundo formulario siempre visible: es un enlace que abre una hoja.
 */
@Composable
private fun JoinContent(state: ClientHomeState, onIntent: (ClientHomeIntent) -> Unit, onScan: () -> Unit, scanUnavailable: Boolean) {
    var invite by rememberSaveable { mutableStateOf(false) }
    Spacer(Modifier.height(24.dp))
    Text(stringResource(R.string.booking_join_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    Text(stringResource(R.string.booking_join_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(8.dp))
    // Q-R: escáner de Google Play services (no pide permiso de cámara).
    BarberButton(stringResource(R.string.booking_scan_qr), onScan, enabled = !state.joining)
    if (scanUnavailable) Text(stringResource(R.string.booking_scan_unavailable), color = MaterialTheme.colorScheme.tertiary)
    Text(
        stringResource(R.string.booking_join_or_code),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
    )
    BarberTextField(
        state.code,
        { onIntent(ClientHomeIntent.CodeChanged(it)) },
        stringResource(R.string.booking_code),
        error = state.failure?.let { stringResource(it.messageRes()) }
    )
    OutlinedButton(
        onClick = { onIntent(ClientHomeIntent.Join) },
        enabled = state.code.isNotBlank() && !state.joining,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(54.dp)
    ) {
        if (state.joining) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Text(stringResource(R.string.booking_join), style = MaterialTheme.typography.titleMedium)
        }
    }
    TextButton(onClick = { invite = true }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(stringResource(R.string.booking_join_barber_link))
    }
    if (invite) BarberSheet(onDismiss = { invite = false }) { RedeemInviteCard() }
}

/** JOIN-1: sin barbería todavía, la cuenta va discreta al pie (en Ajustes sigue con botones grandes, R-9). */
@Composable
private fun JoinAccountFooter(onSignOut: () -> Unit, onDeleteAccount: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(onClick = onSignOut) {
            Text(stringResource(R.string.booking_sign_out), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = onDeleteAccount) {
            Text(stringResource(R.string.booking_delete_account), color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun HomeTab(
    state: ClientHomeState,
    shopName: String,
    zone: java.time.ZoneId,
    displayName: String,
    onIntent: (ClientHomeIntent) -> Unit,
    onBook: () -> Unit,
    onBookAgain: (LastVisit) -> Unit,
    onBookPopular: (com.barberia.feature.booking.domain.model.PopularStyle) -> Unit,
    headerAction: @Composable () -> Unit,
    onPlay: (() -> Unit)?,
    onOpenAppointments: () -> Unit
) {
    // HOME-4: la barbería, si está abierta (toca para ver el horario) y el saludo según la hora.
    val context = LocalContext.current
    val local = LocalDateTime.ofInstant(state.now, zone)
    var showHours by rememberSaveable { mutableStateOf(false) }
    BarberHomeHeader(
        shopName = shopName,
        greeting = greeting(local, displayName),
        date = local.format(DATE).replaceFirstChar { it.uppercase() },
        status = state.openStatus?.headerStatus(local.toLocalDate()),
        onStatusClick = { showHours = true },
        // HC-1: sin la pastilla «Cliente» (ya lo sabe); la dirección bajo el nombre abre «Cómo llegar».
        address = state.shop?.location?.address,
        // Con cita, «Cómo llegar» ya está en su tarjeta: aquí no se repite.
        addressAction = state.shop?.location?.takeIf { state.next == null }?.let { stringResource(R.string.location_directions) },
        onAddressClick = state.shop?.location?.let { loc -> { openDirections(context, loc) } },
        action = headerAction
    )
    if (showHours) ShopHoursSheet(state.hours ?: WeeklySchedule.EMPTY, local.toLocalDate(), { showHours = false })
    RateVisitCard(state, onIntent)
    NextAppointmentCard(state, onIntent, onBookAgain, onBookPopular, onOpenAppointments)
    val loyalty: LoyaltyViewModel = koinViewModel()
    val loyaltyState by loyalty.state.collectAsStateWithLifecycle()
    val last = state.lastVisit
    if (state.next == null) {
        BarberButton(stringResource(R.string.booking_book), onBook, enabled = loyaltyState.canBook) // U10
    } else {
        // HC-1: con cita, reservar pasa a segundo plano: otra cita o lo mismo de la última vez.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onBook, enabled = loyaltyState.canBook, modifier = Modifier.weight(1f)) {
                com.barberia.core.designsystem.component.BarberFitText(stringResource(R.string.client_book_another))
            }
            if (last != null) {
                OutlinedButton(onClick = { onBookAgain(last) }, enabled = loyaltyState.canBook, modifier = Modifier.weight(1f)) {
                    com.barberia.core.designsystem.component.BarberFitText(stringResource(R.string.client_book_same))
                }
            }
        }
    }
    LoyaltyCard(viewModel = loyalty)
    PlayWhileWaiting(state, onPlay) // GAME-1: debajo de la cita y de la calificación, nunca encima
}

/** RATE-1: «¿Cómo te fue con Luis?» con 5 estrellas de un toque; luego, «¡Gracias!». */
@Composable
internal fun RateVisitCard(state: ClientHomeState, onIntent: (ClientHomeIntent) -> Unit) {
    val cs = MaterialTheme.colorScheme
    state.rated?.let { stars ->
        androidx.compose.material3.Card(
            Modifier.fillMaxWidth(),
            colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = cs.surfaceVariant)
        ) {
            Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    pluralStringResource(R.plurals.rate_thanks, stars, stars),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium
                )
                TextButton(onClick = { onIntent(ClientHomeIntent.DismissRated) }) { Text(stringResource(R.string.rate_ok)) }
            }
        }
        return
    }
    val a = state.toRate ?: return
    androidx.compose.material3.Card(
        Modifier.fillMaxWidth().testTag("rate-card"),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = cs.surfaceVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.rate_title, a.barberName), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.rate_detail, a.serviceLabel, a.date.shortLabel()),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                (1..5).forEach { n ->
                    val cd = pluralStringResource(R.plurals.rate_star_cd, n, n)
                    androidx.compose.material3.IconButton(
                        onClick = com.barberia.core.designsystem.tap.rememberOneTap { onIntent(ClientHomeIntent.RateVisit(n)) },
                        enabled = !state.ratingSending,
                        modifier = Modifier.size(52.dp)
                    ) {
                        Icon(Icons.Filled.Star, cd, Modifier.size(36.dp), tint = cs.onSurfaceVariant.copy(alpha = 0.45f))
                    }
                }
            }
            TextButton(onClick = { onIntent(ClientHomeIntent.SkipRating) }, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(R.string.rate_skip), color = cs.onSurfaceVariant)
            }
        }
    }
}

/**
 * R-8: la cita grande del inicio. Fecha en bloque a la izquierda, hora grande y servicio a la derecha, cuánto
 * falta en una pastilla y el total; cancelar es un botón rojo de ancho completo (antes, texto chico).
 */
@Composable
internal fun NextAppointmentCard(
    state: ClientHomeState,
    onIntent: (ClientHomeIntent) -> Unit,
    onBookAgain: (LastVisit) -> Unit,
    onBookPopular: (com.barberia.feature.booking.domain.model.PopularStyle) -> Unit = {},
    onOpenAppointments: () -> Unit = {}
) {
    OutlinedCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val next = state.next
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.client_next_title).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 1.5.sp,
                    modifier = Modifier.weight(1f)
                )
                if (next != null) BarberPill(untilLabel(state.minutesToNext() ?: 0))
            }
            val suggestion = state.suggestion
            if (next == null && suggestion != null) {
                SuggestionContent(suggestion, onBookAgain)
                return@Column
            }
            val popular = state.popular
            if (next == null && popular != null) {
                PopularContent(popular, onBookPopular)
                return@Column
            }
            if (next == null) {
                Text(stringResource(R.string.client_next_none), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.client_next_none_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@Column
            }
            HomeAppointmentDetails(next, state, onIntent, onOpenAppointments)
            AlsoUpcoming(state, onOpenAppointments)
        }
    }
}

/** MC-2: «También tienes»: las demás citas, una por renglón; tocar una lleva a «Mis citas» (ahí se cambia o cancela). */
@Composable
private fun AlsoUpcoming(state: ClientHomeState, onOpenAppointments: () -> Unit) {
    val others = state.alsoUpcoming
    if (others.isEmpty()) return
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Text(
        stringResource(R.string.client_also_title),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    others.forEach { a ->
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenAppointments)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.client_also_when, a.date.shortLabel(), TimeRange.label(a.startMinute)),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    stringResource(R.string.client_also_what, a.serviceLabel, a.barberName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusLabel(a, state)
        }
    }
}

/**
 * HC-1: la próxima cita en el inicio, compacta: día, hora, servicio y precio en una línea; lo urgente (confirmar o
 * «voy en camino») es el botón principal; «Cómo llegar» y «Cambiar o cancelar» (lleva a «Mis citas») van abajo.
 */
@Composable
private fun HomeAppointmentDetails(
    a: Appointment,
    state: ClientHomeState,
    onIntent: (ClientHomeIntent) -> Unit,
    onOpenAppointments: () -> Unit
) {
    val context = LocalContext.current
    val today = state.shop?.let { LocalDate.ofInstant(state.now, it.zone) } ?: a.date
    val parts = a.date.dayParts(today)
    Row(verticalAlignment = Alignment.CenterVertically) {
        BarberDateBadge(parts.weekdayLabel(), parts.day, parts.month)
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            BigClock(a.startMinute)
            Text(a.serviceLabel, style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.client_next_with_price, a.barberName, durationLabel(a.endMinute - a.startMinute), a.price.label),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (a.extras.isNotEmpty()) {
                Text(
                    stringResource(R.string.booking_extras_line, a.extras.joinToString { it.name }),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        a.cutIcon()?.let { cut -> HaircutIcons.small(cut.id)?.let { BarberHaircutBadge(it, cut.name, size = 64.dp) } } // ICO-1
    }
    if (a.movedFrom != null) MovedNote()
    AttendanceConfirmation(a, state, onIntent)
    OnTheWayButton(a, state, onIntent)
    LateButtons(a, state, onIntent)
    CutPhotoSection(a, state, onIntent) // CUT-2
    val location = state.shop?.location
    val canChange = state.canCancel(a)
    if (location != null || canChange) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val pad = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 8.dp)
            if (location != null) {
                OutlinedButton(onClick = { openDirections(context, location) }, contentPadding = pad, modifier = Modifier.weight(1f)) {
                    com.barberia.core.designsystem.component.BarberFitText(stringResource(R.string.location_directions))
                }
            }
            if (canChange && a.isConfirmed) {
                // CONF-2: ya confirmó: no se le ofrece cambiar; si de verdad no puede, que cancele (libera el horario).
                OutlinedButton(onClick = {
                    onIntent(ClientHomeIntent.AskCancel(a.id))
                }, contentPadding = pad, modifier = Modifier.weight(1f)) {
                    com.barberia.core.designsystem.component.BarberFitText(stringResource(R.string.client_cant_go))
                }
            } else if (canChange) {
                OutlinedButton(onClick = onOpenAppointments, contentPadding = pad, modifier = Modifier.weight(1f)) {
                    com.barberia.core.designsystem.component.BarberFitText(
                        stringResource(if (a.isPending) R.string.client_pending_withdraw else R.string.client_change_or_cancel)
                    )
                }
            }
        }
    }
    if (!canChange && a.status == AppointmentStatus.BOOKED) {
        Text(
            stringResource(if (state.hasStarted(a)) R.string.booking_appt_started else R.string.booking_cancel_closed),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * HORA-12: «10:00» grande y «a.m.» chico al lado, siempre en un renglón. SMALL-1: en un teléfono chico o con la letra
 * grande del sistema baja de tamaño en vez de cortarse («3:05 p.r») o partirse en dos (Inicio y Mis citas).
 */
@Composable
internal fun BigClock(minute: Int) {
    val clock = TimeRange.label(minute)
    val cut = clock.lastIndexOf(' ')
    val big = MaterialTheme.typography.displaySmall.fontSize
    Text(
        androidx.compose.ui.text.buildAnnotatedString {
            append(clock.take(cut))
            // en em (no en sp) para que «a.m.» se encoja junto con la hora
            pushStyle(androidx.compose.ui.text.SpanStyle(fontSize = (MaterialTheme.typography.titleLarge.fontSize.value / big.value).em))
            append(clock.drop(cut))
            pop()
        },
        style = MaterialTheme.typography.displaySmall,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        softWrap = false,
        autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = big, stepSize = 1.sp)
    )
}

/** MC-1: lo de una cita (día, hora, servicio, barbero, total, confirmar, en camino, cambiar/cancelar). Inicio y «Mis citas». */
@Composable
private fun AppointmentDetails(a: Appointment, state: ClientHomeState, onIntent: (ClientHomeIntent) -> Unit) {
    val today = state.shop?.let { LocalDate.ofInstant(state.now, it.zone) } ?: a.date
    val parts = a.date.dayParts(today)
    Row(verticalAlignment = Alignment.CenterVertically) {
        BarberDateBadge(parts.weekdayLabel(), parts.day, parts.month)
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            BigClock(a.startMinute)
            Text(a.serviceLabel, style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.client_next_with, a.barberName, a.endMinute - a.startMinute),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            // PROD-1-b: los extras que pidió.
            if (a.extras.isNotEmpty()) {
                Text(
                    stringResource(R.string.booking_extras_line, a.extras.joinToString { it.name }),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        a.cutIcon()?.let { cut -> HaircutIcons.small(cut.id)?.let { BarberHaircutBadge(it, cut.name, size = 64.dp) } } // ICO-1
    }
    if (a.movedFrom != null) MovedNote()
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.booking_total),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            a.price.label,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
    AttendanceConfirmation(a, state, onIntent)
    OnTheWayButton(a, state, onIntent)
    LateButtons(a, state, onIntent)
    CutPhotoSection(a, state, onIntent) // CUT-2
    CancelOrNote(a, state.cancellingId == a.id, state.canCancel(a), state.hasStarted(a), onIntent)
}

/**
 * NS-4: «Voy en camino» (90 min antes a 15 min después). Pide solo la ubicación aproximada, una vez, y la usa
 * para calcular cuánto falta; a la barbería solo le llegan los minutos y la distancia.
 */
@Composable
private fun OnTheWayButton(a: Appointment, state: ClientHomeState, onIntent: (ClientHomeIntent) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun locate() {
        onIntent(ClientHomeIntent.StartAnnounce(a.id))
        scope.launch {
            val fix = currentPosition(context)
            onIntent(if (fix == null) ClientHomeIntent.NoLocation else ClientHomeIntent.AnnounceOnTheWay(a.id, fix.first, fix.second))
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) locate() else onIntent(ClientHomeIntent.NoLocation)
    }
    val sent = a.onTheWay
    when {
        sent != null && a.status == AppointmentStatus.BOOKED -> Text(
            stringResource(R.string.client_on_the_way_sent, sent.minutesLeft(state.now)),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )

        // ETA-1: «¿En cuánto llegas?» con un toque (sin GPS); con mapa de la barbería, también calcularlo.
        state.canSayEta(a) -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val busy = state.announcingId == a.id
            Text(stringResource(R.string.client_eta_ask), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                com.barberia.feature.booking.domain.model.OnTheWay.MANUAL_OPTIONS.forEach { m ->
                    OutlinedButton(
                        onClick = { onIntent(ClientHomeIntent.AnnounceEta(a.id, m)) },
                        enabled = !busy,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.client_eta_option, m), maxLines = 1) }
                }
            }
            if (state.canAnnounce(a)) {
                OutlinedButton(
                    onClick = {
                        if (hasLocationPermission(context)) locate() else permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(if (busy) R.string.client_on_the_way_locating else R.string.client_eta_gps))
                }
            }
            Text(
                stringResource(if (state.noLocation) R.string.client_on_the_way_no_fix else R.string.client_on_the_way_hint),
                style = MaterialTheme.typography.bodySmall,
                color = if (state.noLocation) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** LATE-1: «Llego 10 / 20 min tarde» (de 90 min antes a 15 después); el barbero lo ve en su agenda. */
@Composable
private fun LateButtons(a: Appointment, state: ClientHomeState, onIntent: (ClientHomeIntent) -> Unit) {
    a.late?.let { l ->
        Text(
            stringResource(R.string.client_late_sent, l.minutes),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
    }
    val options = state.lateOptions(a)
    if (options.isEmpty()) return
    // CITA-1-b: con su «Voy en camino» se sabe si va tarde: se resalta lo que conviene avisar.
    val suggested = a.suggestedLate(state.now)
    if (suggested != null) {
        Text(
            stringResource(R.string.client_late_suggest, suggested),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.client_late_ask),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1.4f)
        )
        options.forEach { m ->
            if (m == suggested) {
                BarberButton(
                    stringResource(R.string.client_late, m),
                    { onIntent(ClientHomeIntent.AnnounceLate(a.id, m)) },
                    modifier = Modifier.weight(1f),
                    isLoading = state.lateSendingId == a.id
                )
            } else {
                OutlinedButton(
                    onClick = { onIntent(ClientHomeIntent.AnnounceLate(a.id, m)) },
                    enabled = state.lateSendingId != a.id,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.client_late, m), maxLines = 1)
                }
            }
        }
    }
}

/** MOV-1-b: la barbería movió la cita (hora, día, barbero o servicio): lo que se ve ya es lo nuevo. */
@Composable
private fun MovedNote() {
    Text(
        stringResource(R.string.client_moved),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.tertiary
    )
}

/** NS-3: aviso de cita pedida, pendiente de que la barbería la apruebe. */
@Composable
private fun PendingNote() {
    Text(
        stringResource(R.string.client_pending),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.tertiary
    )
}

/** NS-2: «Confirmo que voy» en las 3 h previas (CONF-1). «Ya no puedo» es el mismo cancelar de abajo (libera el horario). */
@Composable
private fun AttendanceConfirmation(a: Appointment, state: ClientHomeState, onIntent: (ClientHomeIntent) -> Unit) {
    when {
        // NS-3: la pidió y la barbería todavía no la aprueba (el horario ya está apartado).
        a.isPending -> PendingNote()

        state.canConfirm(a) -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BarberButton(
                stringResource(R.string.client_confirm_attendance),
                { onIntent(ClientHomeIntent.ConfirmAttendance(a.id)) },
                modifier = Modifier.fillMaxWidth(),
                isLoading = state.confirmingId == a.id
            )
            Text(
                stringResource(R.string.client_confirm_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // MC-1: antes de las 3 h se dice desde cuándo podrá confirmar (para que no se le pase).
        state.confirmOpensAt(a) != null -> {
            val zone = state.shop?.zone ?: java.time.ZoneId.systemDefault()
            val at = java.time.LocalDateTime.ofInstant(state.confirmOpensAt(a), zone)
            Text(
                stringResource(R.string.client_confirm_from, at.toLocalDate().shortLabel(), TimeRange.label(at.hour * 60 + at.minute)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        a.confirmedAt != null && a.status == AppointmentStatus.BOOKED -> Text(
            stringResource(R.string.client_confirmed),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun untilLabel(mins: Long): String = when (val u = Until.of(mins)) {
    Until.Now -> stringResource(R.string.client_next_now)

    is Until.Minutes -> stringResource(R.string.client_next_in_min, u.n)

    is Until.HoursMinutes ->
        if (u.m == 0) stringResource(R.string.client_next_in_hours, u.h) else stringResource(R.string.client_next_in_hours_min, u.h, u.m)

    is Until.Hours -> stringResource(R.string.client_next_in_hours, u.n)

    is Until.Days -> pluralStringResource(R.plurals.client_next_in_days, u.n, u.n)
}

/**
 * MC-1: «Mis citas». Cada cita que viene es una tarjeta como la del inicio (estado, cuánto falta, confirmar, cambiar
 * o cancelar); las que ya pasaron y la barbería no ha marcado van abajo, en gris. Antes era una lista plana donde
 * las pasadas se mezclaban con las próximas.
 */
@Composable
private fun AppointmentsTab(state: ClientHomeState, onIntent: (ClientHomeIntent) -> Unit) {
    Text(stringResource(R.string.booking_my_appointments), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    val upcoming = state.upcoming
    val past = state.past
    if (upcoming.isEmpty()) {
        Text(stringResource(R.string.booking_no_appointments), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    upcoming.forEach { a ->
        OutlinedCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusLabel(a, state, Modifier.weight(1f))
                    BarberPill(untilLabel(state.minutesTo(a)))
                }
                AppointmentDetails(a, state, onIntent)
            }
        }
    }
    if (past.isNotEmpty()) {
        Text(
            stringResource(R.string.client_past_title).uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 1.5.sp,
            modifier = Modifier.padding(top = 8.dp)
        )
        past.forEach { PastRow(it) }
    }
}

/** MC-1: en qué va la cita: por aprobar, confirmada, «confirma que vas» (ya se puede) o reservada. */
@Composable
private fun StatusLabel(a: Appointment, state: ClientHomeState, modifier: Modifier = Modifier) {
    val (text, color) = when {
        a.isPending -> R.string.client_status_pending to MaterialTheme.colorScheme.tertiary
        a.confirmedAt != null -> R.string.client_status_confirmed to MaterialTheme.colorScheme.primary
        state.canConfirm(a) -> R.string.client_status_to_confirm to MaterialTheme.colorScheme.tertiary
        else -> R.string.client_status_booked to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(
        stringResource(text).uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = color,
        letterSpacing = 1.5.sp,
        modifier = modifier
    )
}

/** MC-1: una cita que ya pasó y la barbería aún no marca: en gris, sin botones. */
@Composable
private fun PastRow(a: Appointment) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(
            stringResource(R.string.booking_appt_line, a.serviceLabel, a.date.shortLabel(), TimeRange.label(a.startMinute)),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            stringResource(R.string.client_past_note, a.barberName, a.price.label),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** Cancelar es lo único en rojo (no se deshace); si ya no se puede, se explica en gris. */
@Composable
private fun CancelOrNote(a: Appointment, cancelling: Boolean, canCancel: Boolean, started: Boolean, onIntent: (ClientHomeIntent) -> Unit) {
    when {
        canCancel && a.isPending -> BarberDangerButton(
            stringResource(R.string.client_pending_withdraw),
            { onIntent(ClientHomeIntent.AskCancel(a.id)) },
            enabled = !cancelling
        )

        // CONF-2: confirmada: sin «Cambiar hora»; cancelar se dice «Ya no puedo ir».
        canCancel && a.isConfirmed -> BarberDangerButton(
            stringResource(R.string.client_cant_go),
            { onIntent(ClientHomeIntent.AskCancel(a.id)) },
            enabled = !cancelling
        )

        canCancel -> {
            val reschedule = LocalReschedule.current
            OutlinedButton(onClick = { reschedule(a) }, enabled = !cancelling, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.booking_reschedule))
            }
            BarberDangerButton(
                stringResource(R.string.booking_cancel),
                { onIntent(ClientHomeIntent.AskCancel(a.id)) },
                enabled = !cancelling
            )
        }

        a.status == AppointmentStatus.BOOKED -> Text(
            stringResource(if (started) R.string.booking_appt_started else R.string.booking_cancel_closed),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        else -> Text(stringResource(R.string.booking_cancelled), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AccountActions(onSignOut: () -> Unit, onDeleteAccount: () -> Unit) {
    com.barberia.core.designsystem.component.BarberOutlinedButton(stringResource(R.string.booking_sign_out), onSignOut)
    // DEL-1: borrar la cuenta va al fondo, aparte de «Cerrar sesión» (antes se confundían).
    BarberDangerZone(
        stringResource(R.string.booking_section_danger),
        stringResource(R.string.booking_delete_account_hint),
        stringResource(R.string.booking_delete_account),
        onDeleteAccount
    )
}

private val WEEKDAY_SHORT = DateTimeFormatter.ofPattern("EEE", Locale.forLanguageTag("es-MX"))

private val DATE = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale.forLanguageTag("es-MX"))

/** R-5: cancelar no se deshace; se confirma con el botón en rojo y "Conservar" no cambia nada. */
@Composable
private fun ConfirmCancelDialog(a: Appointment, onIntent: (ClientHomeIntent) -> Unit) {
    BarberFormDialog(
        title = stringResource(R.string.client_cancel_title),
        onDismiss = { onIntent(ClientHomeIntent.DismissCancel) },
        confirmText = stringResource(R.string.booking_cancel),
        onConfirm = { onIntent(ClientHomeIntent.Cancel(a.id)) },
        dismissText = stringResource(R.string.client_cancel_keep),
        confirmTone = Tone.DANGER,
        icon = Icons.Filled.Close
    ) {
        // UI-3: la cita que se cancela, con su fecha en el bloque dorado.
        BarberDialogContext(
            badgeTop = a.date.format(WEEKDAY_SHORT).trimEnd('.'),
            badgeMain = a.date.dayOfMonth.toString(),
            title = "${TimeRange.label(a.startMinute)} · ${a.serviceLabel}",
            subtitle = stringResource(R.string.client_cancel_with, a.barberName, a.price.label)
        )
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.client_cancel_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** R-9: Ajustes del cliente como lista: su barbería (cambiar) y "¿Eres barbero?" en una hoja; abajo, la cuenta. */
@Composable
private fun ClientSettings(
    shopName: String,
    onIntent: (ClientHomeIntent) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    extraSettings: @Composable () -> Unit,
    onSwitchMode: (() -> Unit)? = null
) {
    var invite by rememberSaveable { mutableStateOf(false) }
    BarberSettingsGroup(stringResource(R.string.client_shop)) {
        BarberSettingsRow(
            Icons.Filled.Home,
            shopName,
            { onIntent(ClientHomeIntent.Leave) },
            stringResource(R.string.booking_change_shop)
        )
        BarberSettingsDivider()
        BarberSettingsRow(Icons.Filled.Person, stringResource(R.string.client_settings_barber), {
            invite = true
        }, stringResource(R.string.client_settings_barber_sub))
    }
    extraSettings()
    AppLockRow() // BIO-1
    com.barberia.core.designsystem.component.BatteryHelpRow() // OEM-1
    Spacer(Modifier.height(8.dp))
    // MODE-1: dueño o barbero que también reserva: vuelve a su modo sin cerrar sesión.
    onSwitchMode?.let {
        com.barberia.core.designsystem.component.BarberOutlinedButton(stringResource(R.string.booking_switch_mode), it)
    }
    AccountActions(onSignOut, onDeleteAccount)
    if (invite) BarberSheet(onDismiss = { invite = false }) { RedeemInviteCard() }
}

/** SUG-1: sin cita, "¿Ya te toca?" con su último corte y un botón que llega a reservar con todo elegido. */
@Composable
private fun SuggestionContent(suggestion: CutSuggestion, onBookAgain: (LastVisit) -> Unit) {
    val last = suggestion.last
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.client_suggest_title), style = MaterialTheme.typography.titleLarge)
            Text(
                pluralStringResource(
                    R.plurals.client_suggest_text,
                    suggestion.daysSince.toInt(),
                    last.label,
                    last.barberName,
                    suggestion.daysSince.toInt()
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        last.style?.let(Haircuts::byName)?.let { cut ->
            HaircutIcons.small(cut.id)?.let { BarberHaircutBadge(it, cut.name, Modifier.padding(start = 12.dp), size = 64.dp) }
        }
    }
    OutlinedButton(onClick = { onBookAgain(last) }, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.client_suggest_book))
    }
}

/** SUG-1-b: a quien nunca ha ido, el estilo más pedido de la barbería y un botón que llega a reservar con él. */
@Composable
private fun PopularContent(popular: PopularCut, onBook: (com.barberia.feature.booking.domain.model.PopularStyle) -> Unit) {
    val style = popular.style.style
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.client_popular_title), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.client_popular_text, popular.serviceName, style),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Haircuts.byName(style)?.let { cut ->
            HaircutIcons.small(cut.id)?.let { BarberHaircutBadge(it, cut.name, Modifier.padding(start = 12.dp), size = 64.dp) }
        }
    }
    OutlinedButton(onClick = { onBook(popular.style) }, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.client_popular_book))
    }
}

/** GAME-1: el día de su cita, una tarjeta discreta para jugar mientras espera. */
@Composable
internal fun PlayWhileWaiting(state: ClientHomeState, onPlay: (() -> Unit)?) {
    val zone = state.shop?.zone ?: return
    val next = state.next ?: return
    if (onPlay == null || next.date != LocalDateTime.ofInstant(state.now, zone).toLocalDate()) return
    TextButton(onClick = onPlay, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.client_play_waiting), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}
