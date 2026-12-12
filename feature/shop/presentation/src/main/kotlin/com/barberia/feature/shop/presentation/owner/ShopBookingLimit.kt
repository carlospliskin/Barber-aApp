package com.barberia.feature.shop.presentation.owner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.common.AppResult
import com.barberia.core.designsystem.component.BarberNotice
import com.barberia.core.designsystem.tap.OutlinedButton
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.RepeatableIntent
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.StaffRole
import com.barberia.feature.booking.domain.model.ActiveLimit
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.BookingPolicy
import com.barberia.feature.booking.domain.usecase.ChangeMaxActiveUseCase
import com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase
import com.barberia.feature.booking.presentation.R
import com.barberia.feature.booking.presentation.common.messageRes
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.koin.androidx.compose.koinViewModel

data class ShopBookingLimitState(
    val tenantId: String? = null,
    /** null mientras carga o si no es el dueño (no se muestra). */
    val limit: Int? = null,
    val failure: BookingFailure? = null
) : UiState

sealed interface ShopBookingLimitIntent : UiIntent {
    /** +1 / −1: se repite seguido. */
    data class Change(val delta: Int) :
        ShopBookingLimitIntent,
        RepeatableIntent
}

sealed interface ShopBookingLimitEffect : UiEffect

/** MAX-1: el dueño decide cuántas citas activas puede tener cada cliente (1–5). Se guarda al tocar. */
class ShopBookingLimitViewModel(
    observeUser: ObserveSessionUserUseCase,
    private val getShop: GetBarbershopUseCase,
    private val change: ChangeMaxActiveUseCase
) : MviViewModel<ShopBookingLimitState, ShopBookingLimitIntent, ShopBookingLimitEffect>(ShopBookingLimitState()) {

    init {
        launchInScope {
            observeUser()
                .map { u -> u?.staffTenantId.takeIf { u?.staffRole == StaffRole.OWNER } }
                .distinctUntilChanged()
                .collect { tenantId ->
                    if (tenantId == null) return@collect setState { ShopBookingLimitState() }
                    when (val r = getShop(tenantId)) {
                        is AppResult.Success -> setState {
                            copy(tenantId = tenantId, limit = r.value?.maxActive ?: BookingPolicy().maxActivePerClient, failure = null)
                        }

                        is AppResult.Failure -> setState { copy(tenantId = tenantId, failure = r.error) }
                    }
                }
        }
    }

    override suspend fun handleIntent(intent: ShopBookingLimitIntent) = when (intent) {
        is ShopBookingLimitIntent.Change -> set(intent.delta)
    }

    private suspend fun set(delta: Int) {
        val tenantId = currentState.tenantId ?: return
        val before = currentState.limit ?: return
        val wanted = (before + delta).coerceIn(ActiveLimit.MIN, ActiveLimit.MAX)
        if (wanted == before) return
        setState { copy(limit = wanted, failure = null) }
        (change(tenantId, wanted) as? AppResult.Failure)?.let { f -> setState { copy(limit = before, failure = f.error) } }
    }
}

@Composable
fun ShopBookingLimitCard(modifier: Modifier = Modifier, viewModel: ShopBookingLimitViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val limit = state.limit ?: return
    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.limit_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.limit_hint), style = MaterialTheme.typography.bodySmall)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedButton(
                    onClick = { viewModel.onIntent(ShopBookingLimitIntent.Change(-1)) },
                    enabled = limit > ActiveLimit.MIN
                ) { Text("−") }
                Text(
                    pluralStringResource(R.plurals.limit_summary, limit, limit),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(
                    onClick = { viewModel.onIntent(ShopBookingLimitIntent.Change(+1)) },
                    enabled = limit < ActiveLimit.MAX
                ) { Text("+") }
            }
            state.failure?.let { BarberNotice(stringResource(it.messageRes())) }
        }
    }
}
