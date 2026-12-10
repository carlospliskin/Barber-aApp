package com.barberia.feature.shop.presentation.owner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.common.AppResult
import com.barberia.core.designsystem.component.BarberButton
import com.barberia.core.designsystem.component.BarberTextField
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.RepeatableIntent
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.StaffRole
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.ShopRewards
import com.barberia.feature.booking.domain.usecase.ChangeShopRewardsUseCase
import com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase
import com.barberia.feature.booking.presentation.R
import com.barberia.feature.booking.presentation.common.messageRes
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.koin.androidx.compose.koinViewModel

data class ShopRewardsState(
    val tenantId: String? = null,
    /** Lo guardado; null mientras carga o si no es el dueño (no se muestra la tarjeta). */
    val current: ShopRewards? = null,
    val draft: ShopRewards = ShopRewards.DEFAULT,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val failure: BookingFailure? = null
) : UiState {
    val dirty: Boolean get() = current != null && draft.normalized() != current

    /** RW-2: con otra meta, los premios ya ganados se recalculan (nunca negativos): se avisa antes de guardar. */
    val goalChanged: Boolean get() = current != null && current.enabled && draft.enabled && draft.visits != current.visits
}

sealed interface ShopRewardsIntent : UiIntent {
    data class EnabledChanged(val enabled: Boolean) : ShopRewardsIntent
    data class VisitsChanged(val delta: Int) :
        ShopRewardsIntent,
        RepeatableIntent
    data class RewardChanged(val text: String) : ShopRewardsIntent

    /** REM-1-b: días para el aviso «¿Ya te toca?» (una de [ShopRewards.REVISIT_OPTIONS]). */
    data class RevisitDaysChanged(val days: Int) : ShopRewardsIntent

    /** REF-1: los clientes pueden invitar a un amigo (sello extra a los dos). */
    data class ReferralsChanged(val on: Boolean) : ShopRewardsIntent
    data object Save : ShopRewardsIntent
}

sealed interface ShopRewardsEffect : UiEffect

/** RW-1: el dueño define su programa de lealtad: cada cuántas visitas y qué premio (o lo apaga). */
class ShopRewardsViewModel(
    observeUser: ObserveSessionUserUseCase,
    private val getShop: GetBarbershopUseCase,
    private val change: ChangeShopRewardsUseCase
) : MviViewModel<ShopRewardsState, ShopRewardsIntent, ShopRewardsEffect>(ShopRewardsState()) {

    init {
        launchInScope {
            observeUser()
                .map { u -> u?.staffTenantId.takeIf { u?.staffRole == StaffRole.OWNER } }
                .distinctUntilChanged()
                .collect { tenantId ->
                    if (tenantId == null) return@collect setState { ShopRewardsState() }
                    when (val r = getShop(tenantId)) {
                        is AppResult.Success -> {
                            val rewards = r.value?.rewards
                            setState { copy(tenantId = tenantId, current = rewards, draft = rewards ?: ShopRewards.DEFAULT) }
                        }

                        is AppResult.Failure -> setState { copy(tenantId = tenantId, failure = r.error) }
                    }
                }
        }
    }

    override suspend fun handleIntent(intent: ShopRewardsIntent) {
        when (intent) {
            is ShopRewardsIntent.EnabledChanged -> edit { copy(enabled = intent.enabled) }

            is ShopRewardsIntent.VisitsChanged -> edit {
                copy(visits = (visits + intent.delta).coerceIn(ShopRewards.MIN_VISITS, ShopRewards.MAX_VISITS))
            }

            is ShopRewardsIntent.RewardChanged -> edit { copy(reward = intent.text) }

            is ShopRewardsIntent.ReferralsChanged -> edit { copy(referrals = intent.on) }

            is ShopRewardsIntent.RevisitDaysChanged -> if (intent.days in
                ShopRewards.REVISIT_OPTIONS
            ) {
                edit { copy(revisitDays = intent.days) }
            }

            ShopRewardsIntent.Save -> save()
        }
    }

    private fun edit(f: ShopRewards.() -> ShopRewards) = setState { copy(draft = draft.f(), saved = false, failure = null) }

    private suspend fun save() {
        val tenantId = currentState.tenantId ?: return
        val wanted = currentState.draft.normalized()
        setState { copy(saving = true, failure = null) }
        when (val r = change(tenantId, wanted)) {
            is AppResult.Success -> setState { copy(current = wanted, draft = wanted, saving = false, saved = true) }
            is AppResult.Failure -> setState { copy(saving = false, failure = r.error) }
        }
    }
}

@Composable
fun ShopRewardsCard(modifier: Modifier = Modifier, viewModel: ShopRewardsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.current == null) return
    val d = state.draft
    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.rewards_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(if (d.enabled) R.string.rewards_on else R.string.rewards_off),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = d.enabled, onCheckedChange = { viewModel.onIntent(ShopRewardsIntent.EnabledChanged(it)) })
            }
            if (d.enabled) {
                Text(stringResource(R.string.rewards_visits_label), style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    FilledTonalIconButton(
                        onClick = { viewModel.onIntent(ShopRewardsIntent.VisitsChanged(-1)) },
                        enabled = d.visits > ShopRewards.MIN_VISITS
                    ) { Text("−", style = MaterialTheme.typography.titleLarge) }
                    Text(d.visits.toString(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    FilledTonalIconButton(
                        onClick = { viewModel.onIntent(ShopRewardsIntent.VisitsChanged(+1)) },
                        enabled = d.visits < ShopRewards.MAX_VISITS
                    ) { Text("+", style = MaterialTheme.typography.titleLarge) }
                    Text(stringResource(R.string.rewards_visits_suffix), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                BarberTextField(
                    d.reward,
                    { viewModel.onIntent(ShopRewardsIntent.RewardChanged(it)) },
                    stringResource(R.string.rewards_reward_label),
                    error = state.failure?.let { stringResource(it.messageRes()) }
                )
                // REF-1
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.rewards_referrals), style = MaterialTheme.typography.labelLarge)
                        Text(stringResource(R.string.rewards_referrals_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = d.referrals, onCheckedChange = { viewModel.onIntent(ShopRewardsIntent.ReferralsChanged(it)) })
                }
                Text(
                    stringResource(
                        R.string.rewards_preview,
                        d.visits,
                        d.reward.trim().ifEmpty {
                            stringResource(R.string.loyalty_default_reward)
                        }
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            // REM-1-b: aparte de los premios (también sirve con el programa apagado)
            Text(stringResource(R.string.rewards_revisit_label), style = MaterialTheme.typography.labelLarge)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShopRewards.REVISIT_OPTIONS.forEach { days ->
                    com.barberia.core.designsystem.component.BarberChip(
                        stringResource(R.string.rewards_revisit_weeks, days / 7),
                        d.revisitDays == days,
                        { viewModel.onIntent(ShopRewardsIntent.RevisitDaysChanged(days)) }
                    )
                }
            }
            Text(stringResource(R.string.rewards_revisit_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (state.goalChanged) {
                Text(
                    stringResource(R.string.rewards_goal_changed, state.current!!.visits, d.visits),
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
            if (state.dirty) {
                BarberButton(stringResource(R.string.rewards_save), {
                    viewModel.onIntent(ShopRewardsIntent.Save)
                }, isLoading = state.saving)
            } else if (state.saved) {
                Text(stringResource(R.string.rewards_saved), color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
