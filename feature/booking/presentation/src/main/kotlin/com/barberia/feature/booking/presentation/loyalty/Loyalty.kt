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
import com.barberia.feature.booking.domain.model.Barbershop
import com.barberia.feature.booking.domain.model.ClientRecord
import com.barberia.feature.booking.domain.model.ClientReferral
import com.barberia.feature.booking.domain.model.LoyaltyPolicy
import com.barberia.feature.booking.domain.model.ShopRewards
import com.barberia.feature.booking.domain.model.StampEntry
import com.barberia.feature.booking.domain.usecase.GetMyStampsUseCase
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
    val inviteLink: String? = null,
    /** NAV-5 «Premios»: nombre de la barbería, visitas hechas, premios ya canjeados y sellos extra (REF-1). */
    val shopName: String = "",
    val totalVisits: Int = 0,
    val rewardsUsed: Int = 0,
    val bonusStamps: Int = 0,
    /** NAV-5-b: «Tus sellos» (null = todavía no se pide; se pide al abrir Premios) y amigos que ya vinieron. */
    val history: List<StampEntry>? = null,
    val friendsCame: Int = 0,
    /** REF-1-c: amigos que invitó y ya vinieron (de la ficha) y cuántos faltan para el siguiente corte gratis. */
    val friendsReferred: Int = 0,
    val friendsLeft: Int = ClientReferral.FRIENDS_PER_REWARD
) : UiState {
    /** Visitas que faltan para el siguiente premio. */
    val visitsLeft: Int get() = visitsPerReward - visitsTowardNext
    val penalizedUntil: Instant? get() = penaltyUntil?.takeIf { it.isAfter(now) }
    val visible: Boolean get() = loaded && (rewardsEnabled || penalizedUntil != null)

    /** U10: con penalización vigente no se entra al flujo de reserva. */
    val canBook: Boolean get() = penalizedUntil == null
}

sealed interface LoyaltyIntent : UiIntent {
    /** NAV-5-b: se abrió Premios: trae el historial una vez. */
    data object LoadHistory : LoyaltyIntent
}
sealed interface LoyaltyEffect : UiEffect

/** P6: progreso de lealtad y penalización del cliente en su barbería. */
@OptIn(ExperimentalCoroutinesApi::class)
class LoyaltyViewModel(
    observeUser: ObserveSessionUserUseCase,
    observeJoined: ObserveJoinedBarbershopUseCase,
    observeMine: ObserveMyLoyaltyUseCase,
    private val loyalty: LoyaltyPolicy,
    private val clock: Clock,
    private val getStamps: GetMyStampsUseCase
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
                    val shop = triple?.second
                    if (shop?.id != current?.second?.id) setState { copy(history = null, friendsCame = 0) } // otra barbería
                    current = triple?.third?.let { uid -> shop?.let { uid to it } }
                    setState { reduce(triple?.first, shop, triple?.third, loyalty, clock.instant()) }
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

    /** uid y barbería con los que se pide el historial. */
    private var current: Pair<String, Barbershop>? = null
    private var loadingHistory = false

    override suspend fun handleIntent(intent: LoyaltyIntent) {
        when (intent) {
            LoyaltyIntent.LoadHistory -> loadHistory()
        }
    }

    /** Spark: dos consultas acotadas por sesión de la pantalla; sin premios no se gasta nada. */
    private suspend fun loadHistory() {
        val (uid, shop) = current ?: return
        if (loadingHistory || state.value.history != null || !shop.rewards.enabled) return
        loadingHistory = true
        val r = getStamps(shop.id, uid, shop.zone)
        loadingHistory = false
        if (r is AppResult.Success) setState { copy(history = r.value.entries, friendsCame = r.value.friendsCame) }
    }

    private companion object {
        const val TICK_MS = 60_000L
    }
}

/**
 * NAV-5: la ficha del cliente en su barbería → lo que ven la tarjeta de Inicio y la pestaña «Premios».
 * Puro para probarlo sin Firestore; sin ficha (aún no va) todo queda en cero.
 */
internal fun LoyaltyState.reduce(
    record: ClientRecord?,
    shop: Barbershop?,
    uid: String?,
    loyalty: LoyaltyPolicy,
    now: Instant
): LoyaltyState {
    val rewards = shop?.rewards ?: ShopRewards.DEFAULT
    // REF-1: las reglas piden que quien invita ya tenga ficha en la barbería
    val invite = uid?.let { u ->
        shop?.shareCode?.takeIf { record != null && rewards.enabled && rewards.referrals }
            ?.let { com.barberia.feature.booking.domain.usecase.ShareCodes.inviteLink(it, u) }
    }
    val p = loyalty.forShop(rewards)
    return copy(
        loaded = true,
        now = now,
        visitsPerReward = p.visitsPerReward,
        visitsTowardNext = record?.visitsTowardNext(p) ?: 0,
        rewardsAvailable = if (rewards.enabled) record?.availableRewards(p) ?: 0 else 0,
        penaltyUntil = record?.penaltyUntil,
        reward = rewards.reward,
        rewardsEnabled = rewards.enabled,
        inviteLink = invite,
        shopName = shop?.name.orEmpty(),
        totalVisits = record?.completed ?: 0,
        rewardsUsed = record?.rewardsUsed ?: 0,
        bonusStamps = record?.bonus ?: 0,
        friendsReferred = record?.referred ?: 0,
        friendsLeft = ClientReferral.FRIENDS_PER_REWARD - (record?.friendsTowardNext ?: 0)
    )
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
internal fun LoyaltyState.rewardLabel(): String = reward.ifBlank { stringResource(R.string.loyalty_default_reward) }

/** R-8: una tarjeta de sellos (un círculo por visita); con metas largas, barra. RW-3: también en la vista previa del dueño. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoyaltyStamps(done: Int, total: Int) {
    val cs = MaterialTheme.colorScheme
    if (total > MAX_STAMPS) {
        // NAV-5-b: la barra del sistema de diseño (fondo superficie 2): en 0 también se ve, en Inicio y en la vista previa.
        com.barberia.core.designsystem.component.BarberProgress(done / total.toFloat(), Modifier.padding(vertical = 10.dp))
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
