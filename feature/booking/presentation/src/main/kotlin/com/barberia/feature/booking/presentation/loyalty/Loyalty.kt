package com.barberia.feature.booking.presentation.loyalty

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.common.AppResult
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.feature.booking.domain.model.LoyaltyPolicy
import com.barberia.feature.booking.domain.model.ShopRewards
import com.barberia.feature.booking.domain.usecase.ObserveJoinedBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.ObserveMyLoyaltyUseCase
import com.barberia.feature.booking.presentation.R
import com.barberia.feature.booking.presentation.common.dayLabel
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.koin.androidx.compose.koinViewModel

data class LoyaltyState(
    val loaded: Boolean = false,
    val visitsTowardNext: Int = 0,
    val visitsPerReward: Int = 10,
    val rewardsAvailable: Int = 0,
    /** Hasta cuándo dice la ficha; [penalizedUntil] la compara con [now] (F7-4: avanza cada minuto). */
    val penaltyUntil: Instant? = null,
    val now: Instant = Instant.EPOCH,
    /** RW-1: lo define el dueño; vacío = "corte gratis". */
    val reward: String = "",
    val rewardsEnabled: Boolean = true,
    /** REF-1: enlace para invitar a un amigo (null si el dueño lo apagó o todavía no tiene ficha aquí). */
    val inviteLink: String? = null
) : UiState {
    val penalizedUntil: Instant? get() = penaltyUntil?.takeIf { it.isAfter(now) }
    val visible: Boolean get() = loaded && (rewardsEnabled || penalizedUntil != null)

    /** U10: con penalización vigente no se entra al flujo de reserva. */
    val canBook: Boolean get() = penalizedUntil == null
}

sealed interface LoyaltyIntent : UiIntent
sealed interface LoyaltyEffect : UiEffect

/** P6: progreso de lealtad y penalización del cliente en su barbería. */
@OptIn(ExperimentalCoroutinesApi::class)
class LoyaltyViewModel(
    observeUser: ObserveSessionUserUseCase,
    observeJoined: ObserveJoinedBarbershopUseCase,
    observeMine: ObserveMyLoyaltyUseCase,
    private val loyalty: LoyaltyPolicy,
    private val clock: Clock
) : MviViewModel<LoyaltyState, LoyaltyIntent, LoyaltyEffect>(LoyaltyState(visitsPerReward = loyalty.visitsPerReward)) {

    init {
        launchInScope {
            observeUser().map { it?.uid }.distinctUntilChanged()
                .flatMapLatest { uid -> if (uid == null) emptyFlow() else observeJoined(uid).map { uid to it } }
                .flatMapLatest { (uid, joined) ->
                    val shop = (joined as? AppResult.Success)?.value
                    if (shop == null) {
                        flowOf(null)
                    } else {
                        observeMine(shop.id, uid).catch { }.map { Triple(it, shop, uid) } // sin tarjeta, sin cortar
                    }
                }
                .collect { triple ->
                    val c = triple?.first
                    val shop = triple?.second
                    val rewards = shop?.rewards ?: ShopRewards.DEFAULT
                    // REF-1: las reglas piden que quien invita ya tenga ficha en la barbería
                    val invite = shop?.shareCode?.takeIf { c != null && rewards.enabled && rewards.referrals }
                        ?.let { com.barberia.feature.booking.domain.usecase.ShareCodes.inviteLink(it, triple.third) }
                    val p = loyalty.forShop(rewards)
                    setState {
                        copy(
                            loaded = true,
                            now = clock.instant(),
                            visitsPerReward = p.visitsPerReward,
                            visitsTowardNext = c?.visitsTowardNext(p) ?: 0,
                            rewardsAvailable = if (rewards.enabled) c?.availableRewards(p) ?: 0 else 0,
                            penaltyUntil = c?.penaltyUntil,
                            reward = rewards.reward,
                            rewardsEnabled = rewards.enabled,
                            inviteLink = invite
                        )
                    }
                }
        }
    }

    init {
        launchInScope {
            // F7-4: la penalización vence sola con la pantalla abierta.
            while (true) {
                delay(TICK_MS)
                setState { copy(now = clock.instant()) }
            }
        }
    }

    override suspend fun handleIntent(intent: LoyaltyIntent) = Unit

    private companion object {
        const val TICK_MS = 60_000L
    }
}

@Composable
fun LoyaltyCard(modifier: Modifier = Modifier, viewModel: LoyaltyViewModel = koinViewModel()) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    if (!s.visible) return
    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp)) {
            s.penalizedUntil?.let {
                Text(stringResource(R.string.loyalty_penalized, it.dayLabel()), color = MaterialTheme.colorScheme.tertiary)
            }
            if (!s.rewardsEnabled) return@Column
            Text(
                stringResource(R.string.loyalty_progress, s.visitsTowardNext, s.visitsPerReward, s.rewardLabel()),
                style = MaterialTheme.typography.titleSmall
            )
            LoyaltyStamps(s.visitsTowardNext, s.visitsPerReward)
            if (s.rewardsAvailable > 0) {
                Text(
                    stringResource(R.string.loyalty_reward, s.rewardsAvailable, s.rewardLabel()),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            // REF-1
            s.inviteLink?.let { link ->
                val context = androidx.compose.ui.platform.LocalContext.current
                val message = stringResource(R.string.loyalty_invite_message, link)
                com.barberia.core.designsystem.tap.TextButton(onClick = {
                    com.barberia.feature.booking.presentation.common.shareWhatsApp(context, message)
                }) { Text(stringResource(R.string.loyalty_invite)) }
            }
        }
    }
}

@Composable
private fun LoyaltyState.rewardLabel(): String = reward.ifBlank { stringResource(R.string.loyalty_default_reward) }

/** R-8: una tarjeta de sellos (un círculo por visita); con metas largas, barra. RW-3: también en la vista previa del dueño. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoyaltyStamps(done: Int, total: Int) {
    val cs = MaterialTheme.colorScheme
    if (total > MAX_STAMPS) {
        LinearProgressIndicator(
            progress = { done / total.toFloat() },
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp).height(8.dp),
            trackColor = cs.surface, // HC-1: en 0 la barra también se ve
            gapSize = 0.dp,
            drawStopIndicator = {}
        )
        return
    }
    FlowRow(
        Modifier.padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        repeat(total) { i ->
            val filled = i < done
            Box(
                Modifier.size(28.dp).clip(CircleShape)
                    .then(if (filled) Modifier.background(cs.primary) else Modifier.border(2.dp, cs.outline, CircleShape)),
                contentAlignment = Alignment.Center
            ) {
                if (filled) Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = cs.onPrimary)
            }
        }
    }
}

private const val MAX_STAMPS = 8 // HC-1: más que eso ya no cabe en un renglón: barra
