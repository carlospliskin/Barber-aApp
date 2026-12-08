package com.barberia.feature.shop.presentation.clients

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.common.AppResult
import com.barberia.core.designsystem.component.BarberBackButton
import com.barberia.core.designsystem.component.BarberTextField
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.feature.auth.domain.model.StaffRole
import com.barberia.feature.auth.domain.usecase.ObserveCurrentUserUseCase
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.BookingResult
import com.barberia.feature.booking.domain.model.ClientRecord
import com.barberia.feature.booking.domain.model.LoyaltyPolicy
import com.barberia.feature.booking.domain.model.ShopRewards
import com.barberia.feature.booking.domain.model.trust
import com.barberia.feature.booking.domain.usecase.ForgivePenaltyUseCase
import com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.ObserveClientsUseCase
import com.barberia.feature.booking.domain.usecase.RedeemRewardUseCase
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
    val query: String = ""
) : UiState {
    val hasMore: Boolean get() = clients.size >= limit && limit < MAX

    /** F7-5: búsqueda en lo cargado, sin acentos ni mayúsculas (no gasta lecturas). */
    val visible: List<ClientRecord>
        get() {
            val q = query.fold()
            return if (q.isEmpty()) clients else clients.filter { it.name.fold().contains(q) }
        }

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
    data object ShowMore : ClientsIntent
}

sealed interface ClientsEffect : UiEffect

/** P4/P5: clientes del dueño, premios y quitar penalizaciones. */
@OptIn(ExperimentalCoroutinesApi::class)
class ClientsViewModel(
    observeUser: ObserveCurrentUserUseCase,
    observeClients: ObserveClientsUseCase,
    private val getShop: GetBarbershopUseCase,
    private val redeem: RedeemRewardUseCase,
    private val forgive: ForgivePenaltyUseCase,
    loyalty: LoyaltyPolicy,
    private val clock: Clock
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
                    val rewards = t?.let { (getShop(it) as? AppResult.Success)?.value?.rewards } ?: ShopRewards.DEFAULT
                    setState { copy(shopRewards = rewards) }
                    // El catch va adentro: un error no corta las actualizaciones siguientes.
                    if (t == null) emptyFlow() else observeClients(t, l).catch { e -> setState { copy(failure = e.asBookingFailure()) } }
                }
                .collect { list -> setState { copy(clients = list, now = clock.instant()) } }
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
            ClientsIntent.ShowMore -> limit.value = (limit.value + ClientsState.PAGE).coerceAtMost(ClientsState.MAX)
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
fun ClientsRoute(onBack: () -> Unit, viewModel: ClientsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BarberBackButton(onBack)
            Text(stringResource(R.string.clients_title), style = MaterialTheme.typography.titleLarge)
        }
        state.failure?.let { Text(stringResource(it.messageRes()), color = MaterialTheme.colorScheme.tertiary) }
        if (state.clients.isEmpty()) {
            Text(stringResource(R.string.clients_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            BarberTextField(state.query, { viewModel.onIntent(ClientsIntent.QueryChanged(it)) }, stringResource(R.string.clients_search))
            if (state.visible.isEmpty()) {
                Text(
                    stringResource(if (state.hasMore) R.string.clients_search_empty_more else R.string.clients_search_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        state.visible.forEach { c ->
            val busy = state.busyUid == c.uid
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(16.dp)) {
                    Text(c.name, style = MaterialTheme.typography.titleSmall)
                    TrustTag(c.trust(state.now))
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
                    }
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

/** F7-5: minúsculas y sin acentos para buscar ("José" = "jose"). */
private fun String.fold(): String = java.text.Normalizer.normalize(trim().lowercase(), java.text.Normalizer.Form.NFD)
    .replace(Regex("\\p{Mn}+"), "")
