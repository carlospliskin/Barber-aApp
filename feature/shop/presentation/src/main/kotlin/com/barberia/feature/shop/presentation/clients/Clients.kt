package com.barberia.feature.shop.presentation.clients

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.common.AppResult
import com.barberia.core.designsystem.component.BarberAvatar
import com.barberia.core.designsystem.component.BarberBackButton
import com.barberia.core.designsystem.component.BarberFailureDialog
import com.barberia.core.designsystem.component.BarberNotice
import com.barberia.core.designsystem.component.BarberTextField
import com.barberia.core.designsystem.tap.TextButton
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.StaffRole
import com.barberia.feature.booking.domain.model.Appointment
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.BookingResult
import com.barberia.feature.booking.domain.model.ClientRecord
import com.barberia.feature.booking.domain.model.LoyaltyPolicy
import com.barberia.feature.booking.domain.model.ShopRewards
import com.barberia.feature.booking.domain.model.searchKey
import com.barberia.feature.booking.domain.model.trust
import com.barberia.feature.booking.domain.usecase.FindWalkInVisitsUseCase
import com.barberia.feature.booking.domain.usecase.ForgivePenaltyUseCase
import com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.LinkWalkInVisitsUseCase
import com.barberia.feature.booking.domain.usecase.ObserveClientsUseCase
import com.barberia.feature.booking.domain.usecase.RedeemRewardUseCase
import com.barberia.feature.booking.domain.usecase.SearchClientsUseCase
import com.barberia.feature.booking.presentation.R
import com.barberia.feature.booking.presentation.common.TrustTag
import com.barberia.feature.booking.presentation.common.asBookingFailure
import com.barberia.feature.booking.presentation.common.dayLabel
import com.barberia.feature.booking.presentation.common.messageRes
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import org.koin.androidx.compose.koinViewModel

data class ClientsState(
    val tenantId: String? = null,
    val clients: List<ClientRecord> = emptyList(),
    val busyUid: String? = null,
    val failure: BookingFailure? = null,
    val now: Instant = Instant.EPOCH,
    val loyalty: LoyaltyPolicy = LoyaltyPolicy(),
    /** RW-1: programa de lealtad de esta barbería. */
    val shopRewards: ShopRewards = ShopRewards.DEFAULT,
    /** F7-5: cuántos se piden (de 50 en 50) y lo que escribe en "Buscar". */
    val limit: Int = PAGE,
    val query: String = "",
    /** N1-c: ficha a la que se le unen visitas sin app, el teléfono escrito y lo que se encontró (null = sin buscar). */
    val linkingUid: String? = null,
    val linkPhone: String = "",
    val walkIns: List<Appointment>? = null,
    val searching: Boolean = false,
    /** N1-c: cuántas visitas se unieron en la última vez (aviso). */
    val linkedCount: Int? = null,
    /** F7-5: resultado de «Buscar en todos» y para qué texto (clave sin acentos). */
    val found: List<ClientRecord> = emptyList(),
    val foundFor: String? = null,
    val searchingAll: Boolean = false,
    /** REF-1: invitaciones de clientes a amigos (las 50 más recientes). */
    val referrals: List<com.barberia.feature.booking.domain.model.ClientReferral> = emptyList(),
    /** CLI-1: los que faltan por atender hoy (lo que cuenta el badge de «Mis clientes»), en orden. */
    val waitingToday: List<Appointment> = emptyList(),
    val zone: java.time.ZoneId? = null
) : UiState {
    /** REF-1: las que esperan el sello (sin darse todavía). */
    val pendingReferrals: List<com.barberia.feature.booking.domain.model.ClientReferral> get() = referrals.filterNot { it.rewarded }

    private fun find(uid: String) = clients.find { it.uid == uid } ?: found.find { it.uid == uid }

    /** REF-1: nombres del amigo y de quien lo invitó (null si su ficha no está cargada). */
    fun namesOf(r: com.barberia.feature.booking.domain.model.ClientReferral): Pair<String?, String?> =
        find(r.friendUid)?.name to find(r.by)?.name

    /** REF-1: el amigo ya vino (según su ficha cargada); el caso de uso lo vuelve a revisar. */
    fun isReady(r: com.barberia.feature.booking.domain.model.ClientReferral): Boolean = r.readyWith(find(r.friendUid))

    val hasMore: Boolean get() = clients.size >= limit && limit < MAX

    /** F7-5: búsqueda en lo cargado, sin acentos ni mayúsculas (no gasta lecturas) + lo de «Buscar en todos». */
    val visible: List<ClientRecord>
        get() {
            val q = query.searchKey()
            if (q.isEmpty()) return clients
            val local = clients.filter { it.name.searchKey().contains(q) }
            val remote = if (foundFor == q) found.filter { f -> local.none { it.uid == f.uid } } else emptyList()
            return local + remote
        }

    /** F7-5: hay fichas sin cargar y todavía no se buscó este texto en todas (2 letras o más). */
    val canSearchAll: Boolean get() = query.searchKey().let { it.length >= 2 && hasMore && foundFor != it }

    companion object {
        const val PAGE = 50
        const val MAX = 500
    }

    val rewardsEnabled: Boolean get() = shopRewards.enabled
    fun isPenalized(c: ClientRecord) = c.isPenalized(now)
    fun rewards(c: ClientRecord) = if (rewardsEnabled) c.availableRewards(loyalty.forShop(shopRewards)) else 0
}

sealed interface ClientsIntent : UiIntent {
    data class Redeem(val uid: String) : ClientsIntent
    data class Forgive(val uid: String) : ClientsIntent
    data object DismissFailure : ClientsIntent
    data class QueryChanged(val text: String) : ClientsIntent

    /** F7-5: buscar lo escrito entre todas las fichas (no solo las cargadas). */
    data object SearchAll : ClientsIntent
    data object ShowMore : ClientsIntent

    /** N1-c: unir visitas sin app (por teléfono) a esta ficha. */
    data class StartLink(val uid: String) : ClientsIntent
    data class LinkPhoneChanged(val text: String) : ClientsIntent
    data object FindWalkIns : ClientsIntent
    data object ConfirmLink : ClientsIntent
    data object CancelLink : ClientsIntent

    /** REF-1-c: sello de bienvenida al amigo y un amigo más a quien lo invitó. */
    data class GiveReferralStamp(val friendUid: String) : ClientsIntent
}

sealed interface ClientsEffect : UiEffect

/** P4/P5: clientes del dueño, premios y quitar penalizaciones. */
@OptIn(ExperimentalCoroutinesApi::class)
class ClientsViewModel(
    observeUser: ObserveSessionUserUseCase,
    observeClients: ObserveClientsUseCase,
    private val getShop: GetBarbershopUseCase,
    private val redeem: RedeemRewardUseCase,
    private val forgive: ForgivePenaltyUseCase,
    private val findWalkIns: FindWalkInVisitsUseCase,
    private val linkWalkIns: LinkWalkInVisitsUseCase,
    private val searchClients: SearchClientsUseCase,
    loyalty: LoyaltyPolicy,
    private val clock: Clock,
    observeReferrals: com.barberia.feature.booking.domain.usecase.ObserveReferralsUseCase,
    private val giveStamp: com.barberia.feature.booking.domain.usecase.GiveReferralStampUseCase,
    observeAgenda: com.barberia.feature.booking.domain.usecase.ObserveAgendaUseCase
) : MviViewModel<ClientsState, ClientsIntent, ClientsEffect>(ClientsState(loyalty = loyalty)) {

    private val limit = MutableStateFlow(ClientsState.PAGE)

    init {
        launchInScope {
            observeUser()
                .map { u -> u?.staffTenantId.takeIf { u?.staffRole == StaffRole.OWNER } }
                .distinctUntilChanged()
                .combine(limit) { t, l -> t to l }
                .flatMapLatest { (t, l) ->
                    setState { copy(tenantId = t, limit = l) }
                    // RW-1: una lectura del documento de la barbería para saber su meta y su premio.
                    val shop = t?.let { (getShop(it) as? AppResult.Success)?.value }
                    setState { copy(shopRewards = shop?.rewards ?: ShopRewards.DEFAULT, zone = shop?.zone) }
                    // El catch va adentro: un error no corta las actualizaciones siguientes.
                    if (t == null) emptyFlow() else observeClients(t, l).catch { e -> setState { copy(failure = e.asBookingFailure()) } }
                }
                .collect { list -> setState { copy(clients = list, now = clock.instant()) } }
        }
        // CLI-1: las citas de hoy (misma consulta que «Hoy»: Firestore la comparte) para ver a quién falta atender.
        launchInScope {
            state.map { s -> s.tenantId?.let { t -> s.zone?.let { z -> t to java.time.LocalDate.now(clock.withZone(z)) } } }
                .distinctUntilChanged()
                .flatMapLatest { w ->
                    if (w == null) kotlinx.coroutines.flow.flowOf(emptyList()) else observeAgenda(w.first, w.second, null).catch { }
                }
                .collect { list ->
                    val waiting = com.barberia.feature.booking.domain.usecase.todayOverview(list, clock.instant()).upcoming
                    setState { copy(waitingToday = waiting) }
                }
        }
        // REF-1: las invitaciones, solo si el dueño las tiene encendidas (una lectura por invitación).
        launchInScope {
            state.map { s -> s.tenantId?.takeIf { s.shopRewards.enabled && s.shopRewards.referrals } }
                .distinctUntilChanged()
                .flatMapLatest { t -> if (t == null) kotlinx.coroutines.flow.flowOf(emptyList()) else observeReferrals(t).catch { } }
                .collect { list -> setState { copy(referrals = list) } }
        }
    }

    init {
        launchInScope {
            // F7-4: "Penalizado hasta" y los premios se recalculan al pasar la hora.
            while (true) {
                kotlinx.coroutines.delay(60_000)
                setState { copy(now = clock.instant()) }
            }
        }
    }

    override suspend fun handleIntent(intent: ClientsIntent) {
        when (intent) {
            is ClientsIntent.Redeem -> act(intent.uid) { t -> redeem(t, intent.uid, currentState.shopRewards) }

            is ClientsIntent.Forgive -> act(intent.uid) { t -> forgive(t, intent.uid) }

            ClientsIntent.DismissFailure -> setState { copy(failure = null) }

            is ClientsIntent.QueryChanged -> setState { copy(query = intent.text) }

            ClientsIntent.SearchAll -> {
                val tenantId = currentState.tenantId ?: return
                if (!currentState.canSearchAll || currentState.searchingAll) return
                val key = currentState.query.searchKey()
                setState { copy(searchingAll = true, failure = null) }
                when (val r = searchClients(tenantId, key)) {
                    is AppResult.Success -> setState { copy(searchingAll = false, found = r.value, foundFor = key) }
                    is AppResult.Failure -> setState { copy(searchingAll = false, failure = r.error) }
                }
            }

            ClientsIntent.ShowMore -> limit.value = (limit.value + ClientsState.PAGE).coerceAtMost(ClientsState.MAX)

            is ClientsIntent.StartLink -> setState {
                copy(linkingUid = intent.uid, linkPhone = "", walkIns = null, linkedCount = null, failure = null)
            }

            is ClientsIntent.LinkPhoneChanged -> setState { copy(linkPhone = intent.text.take(PHONE_MAX), walkIns = null) }

            ClientsIntent.FindWalkIns -> {
                val tenantId = currentState.tenantId ?: return
                setState { copy(searching = true, failure = null) }
                when (val r = findWalkIns(tenantId, currentState.linkPhone)) {
                    is AppResult.Success -> setState { copy(searching = false, walkIns = r.value) }
                    is AppResult.Failure -> setState { copy(searching = false, failure = r.error) }
                }
            }

            ClientsIntent.ConfirmLink -> {
                val uid = currentState.linkingUid ?: return
                val visits = currentState.walkIns.orEmpty().ifEmpty { return }
                act(uid) { t ->
                    when (val r = linkWalkIns(t, uid, visits)) {
                        is AppResult.Success -> {
                            setState { copy(linkingUid = null, walkIns = null, linkPhone = "", linkedCount = r.value) }
                            AppResult.Success(Unit)
                        }

                        is AppResult.Failure -> r
                    }
                }
            }

            ClientsIntent.CancelLink -> setState { copy(linkingUid = null, walkIns = null, linkPhone = "") }

            is ClientsIntent.GiveReferralStamp -> {
                val r = currentState.pendingReferrals.find { it.friendUid == intent.friendUid } ?: return
                act(r.friendUid) { t -> giveStamp(t, r, currentState.shopRewards) }
            }
        }
    }

    private suspend fun act(uid: String, action: suspend (String) -> BookingResult<Unit>) {
        val tenantId = currentState.tenantId ?: return
        setState { copy(busyUid = uid, failure = null) }
        val r = action(tenantId)
        setState { copy(busyUid = null, failure = (r as? AppResult.Failure)?.error) }
    }
}

@Composable
fun ClientsRoute(onBack: (() -> Unit)?, viewModel: ClientsViewModel = koinViewModel(), onOpenAgenda: () -> Unit = {}) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            // NAV-3: como pestaña del dueño no lleva flecha.
            onBack?.let { BarberBackButton(it) }
            Text(stringResource(R.string.clients_title), style = MaterialTheme.typography.titleLarge)
        }
        // NET-2
        BarberFailureDialog(state.failure, { viewModel.onIntent(ClientsIntent.DismissFailure) }) { stringResource(it.messageRes()) }
        state.linkedCount?.let { n ->
            Text(pluralStringResource(R.plurals.clients_linked, n, n), color = MaterialTheme.colorScheme.primary)
        }
        // CLI-1: los que faltan por atender hoy (el badge de «Mis clientes» los cuenta; antes no se veían aquí).
        WaitingToday(state.waitingToday, onOpenAgenda)
        if (state.clients.isEmpty()) {
            Text(stringResource(R.string.clients_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            BarberTextField(state.query, { viewModel.onIntent(ClientsIntent.QueryChanged(it)) }, stringResource(R.string.clients_search))
            if (state.canSearchAll) {
                // F7-5: hasta 20 lecturas, solo si lo pide.
                TextButton(onClick = { viewModel.onIntent(ClientsIntent.SearchAll) }, enabled = !state.searchingAll) {
                    Text(stringResource(R.string.clients_search_all, state.query.trim()))
                }
            } else if (state.visible.isEmpty()) {
                Text(
                    stringResource(if (state.hasMore) R.string.clients_search_empty_more else R.string.clients_search_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        // REF-1: invitaciones que esperan su sello
        if (state.pendingReferrals.isNotEmpty() && state.query.isBlank()) {
            Text(stringResource(R.string.clients_referrals_title), style = MaterialTheme.typography.titleSmall)
            state.pendingReferrals.forEach { r ->
                val (friend, by) = state.namesOf(r)
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            stringResource(
                                R.string.clients_referral_line,
                                friend ?: stringResource(R.string.clients_referral_new_friend),
                                by ?: stringResource(R.string.clients_referral_someone)
                            )
                        )
                        if (state.isReady(r)) {
                            TextButton(
                                onClick = { viewModel.onIntent(ClientsIntent.GiveReferralStamp(r.friendUid)) },
                                enabled = state.busyUid != r.friendUid
                            ) { Text(stringResource(R.string.clients_referral_give)) }
                        } else {
                            Text(stringResource(R.string.clients_referral_waiting), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        state.visible.forEach { c ->
            val busy = state.busyUid == c.uid
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(16.dp)) {
                    // DS-3: avatar con iniciales, como en el lienzo.
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        BarberAvatar(c.name)
                        Column(Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.titleSmall)
                            TrustTag(c.trust(state.now))
                        }
                    }
                    Text(
                        stringResource(R.string.clients_line, c.completed, c.noShows, state.rewards(c)),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (state.isPenalized(c)) {
                        Text(
                            stringResource(R.string.clients_penalized, c.penaltyUntil!!.dayLabel()),
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    Row {
                        if (state.rewards(c) > 0) {
                            TextButton(onClick = { viewModel.onIntent(ClientsIntent.Redeem(c.uid)) }, enabled = !busy) {
                                Text(stringResource(R.string.clients_redeem))
                            }
                        }
                        if (c.penaltyUntil != null || c.noShows > 0) {
                            TextButton(onClick = { viewModel.onIntent(ClientsIntent.Forgive(c.uid)) }, enabled = !busy) {
                                Text(stringResource(R.string.clients_forgive))
                            }
                        }
                        if (state.linkingUid != c.uid) {
                            TextButton(onClick = { viewModel.onIntent(ClientsIntent.StartLink(c.uid)) }, enabled = !busy) {
                                Text(stringResource(R.string.clients_link))
                            }
                        }
                    }
                    if (state.linkingUid == c.uid) LinkWalkIns(state, busy, viewModel::onIntent)
                }
            }
        }
        if (state.hasMore) {
            TextButton(onClick = { viewModel.onIntent(ClientsIntent.ShowMore) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.clients_show_more))
            }
        }
    }
}

/** N1-c: buscar por teléfono las visitas que tuvo sin app y unirlas a esta ficha. */
@Composable
private fun LinkWalkIns(state: ClientsState, busy: Boolean, onIntent: (ClientsIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.clients_link_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        BarberTextField(
            state.linkPhone,
            { onIntent(ClientsIntent.LinkPhoneChanged(it)) },
            stringResource(R.string.clients_link_phone),
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone
        )
        val found = state.walkIns
        when {
            found == null -> Unit

            found.isEmpty() -> Text(stringResource(R.string.clients_link_none), color = MaterialTheme.colorScheme.onSurfaceVariant)

            else -> {
                Text(
                    pluralStringResource(R.plurals.clients_link_found, found.size, found.size, found.first().clientName),
                    style = MaterialTheme.typography.bodyMedium
                )
                found.forEach { v ->
                    Text(
                        "· ${v.date.dayOfMonth}/${v.date.monthValue}/${v.date.year} · ${v.serviceName} · ${v.clientName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Row {
            if (!found.isNullOrEmpty()) {
                TextButton(onClick = { onIntent(ClientsIntent.ConfirmLink) }, enabled = !busy) {
                    Text(pluralStringResource(R.plurals.clients_link_confirm, found.size, found.size))
                }
            } else {
                TextButton(
                    onClick = { onIntent(ClientsIntent.FindWalkIns) },
                    enabled = !state.searching && state.linkPhone.count { it.isDigit() } >= 10
                ) {
                    Text(stringResource(R.string.clients_link_search))
                }
            }
            TextButton(onClick = { onIntent(ClientsIntent.CancelLink) }, enabled = !busy) {
                Text(stringResource(R.string.clients_link_cancel))
            }
        }
    }
}

private const val PHONE_MAX = 20

/** CLI-1: «Por atender hoy»: nombre, hora, servicio y barbero; tocar abre la agenda. */
@Composable
internal fun WaitingToday(list: List<Appointment>, onOpenAgenda: () -> Unit) {
    if (list.isEmpty()) return
    Text(stringResource(R.string.clients_waiting_today, list.size), style = MaterialTheme.typography.titleSmall)
    list.forEach { a ->
        Card(
            onClick = onOpenAgenda,
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    com.barberia.feature.catalog.domain.model.TimeRange.label(a.startMinute),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 16.dp)
                )
                Column(Modifier.weight(1f)) {
                    Text(a.clientName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${a.serviceLabel} · ${a.barberName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
