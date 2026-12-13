package com.barberia.feature.booking.presentation.loyalty

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.designsystem.component.BarberButton
import com.barberia.core.designsystem.component.BarberMetricCard
import com.barberia.core.designsystem.component.BarberNotice
import com.barberia.core.designsystem.component.BarberProgress
import com.barberia.core.designsystem.component.Tone
import com.barberia.feature.booking.domain.model.StampEntry
import com.barberia.feature.booking.presentation.R
import com.barberia.feature.booking.presentation.common.dayLabel
import com.barberia.feature.booking.presentation.common.shareWhatsApp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.koin.androidx.compose.koinViewModel

/**
 * NAV-5 «Premios» del cliente (lienzo `ClientePremios`): el premio y sus sellos, cuánto falta, lo hecho (visitas,
 * premios canjeados, por pedir) y la invitación a un amigo. Usa la misma ficha que la tarjeta de Inicio: sin lecturas
 * nuevas, salvo «Tus sellos» y los amigos (NAV-5-b): dos consultas acotadas, una vez, al abrir la pestaña.
 */
@Composable
fun RewardsTab(viewModel: LoyaltyViewModel = koinViewModel()) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.client_tab_rewards), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        if (s.shopName.isNotBlank()) Text(s.shopName, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (!s.loaded) return
    // NAV-5-b: el historial se pide al abrir la pestaña, una vez (el ViewModel no repite).
    LaunchedEffect(Unit) { viewModel.onIntent(LoyaltyIntent.LoadHistory) }
    s.penalizedUntil?.let { BarberNotice(stringResource(R.string.loyalty_penalized, it.dayLabel()), tone = Tone.WARNING, focus = false) }
    if (!s.rewardsEnabled) {
        Text(stringResource(R.string.rewards_disabled), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    RewardProgressCard(s)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BarberMetricCard(stringResource(R.string.rewards_visits), s.totalVisits.toString(), Modifier.weight(1f), compact = true)
        BarberMetricCard(stringResource(R.string.rewards_used), s.rewardsUsed.toString(), Modifier.weight(1f), compact = true)
        BarberMetricCard(stringResource(R.string.rewards_available), s.rewardsAvailable.toString(), Modifier.weight(1f), compact = true)
    }
    if (s.bonusStamps > 0) {
        Text(
            pluralStringResource(R.plurals.rewards_bonus, s.bonusStamps, s.bonusStamps),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    s.inviteLink?.let { InviteCard(it, s.friendsReferred, s.friendsLeft) }
    s.history?.takeIf { it.isNotEmpty() }?.let { StampHistoryList(it) }
}

/** NAV-5-b «Tus sellos»: visita (servicio) o amigo que ya vino, con su día; lo más nuevo arriba. */
@Composable
private fun StampHistoryList(entries: List<StampEntry>) {
    val cs = MaterialTheme.colorScheme
    val today = LocalDate.now()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.rewards_history), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
        OutlinedCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            entries.forEachIndexed { i, e ->
                if (i > 0) HorizontalDivider(color = cs.outlineVariant)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Filled.Check, null, Modifier.size(16.dp), tint = cs.primary)
                    Text(
                        when (e) {
                            is StampEntry.Visit -> stringResource(R.string.rewards_history_visit, e.service)
                            is StampEntry.Referral -> stringResource(R.string.rewards_history_friend)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        if (e.date == today) stringResource(R.string.rewards_history_today) else e.date.format(SHORT_DAY),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private val SHORT_DAY = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("es-MX"))

@Composable
private fun RewardProgressCard(s: LoyaltyState) {
    val cs = MaterialTheme.colorScheme
    OutlinedCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, cs.primary)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    s.rewardLabel().replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.primary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    stringResource(R.string.rewards_of, s.visitsTowardNext, s.visitsPerReward),
                    style = MaterialTheme.typography.titleSmall,
                    color = cs.primary
                )
            }
            RewardStamps(s.visitsTowardNext, s.visitsPerReward)
            val line = if (s.rewardsAvailable > 0) {
                stringResource(R.string.loyalty_reward, s.rewardsAvailable, s.rewardLabel())
            } else {
                pluralStringResource(R.plurals.rewards_left, s.visitsLeft, s.visitsLeft)
            }
            Text(line, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/**
 * Lienzo: los sellos en un renglón de círculos del mismo ancho (palomita = visita; borde = falta). Con metas de más
 * de [MAX_ROW_STAMPS] ya no caben: barra del sistema de diseño (con fondo visible dentro de la tarjeta).
 */
@Composable
private fun RewardStamps(done: Int, total: Int) {
    if (total > MAX_ROW_STAMPS) {
        BarberProgress(done / total.toFloat(), Modifier.padding(vertical = 10.dp))
        return
    }
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(total) { i ->
            val filled = i < done
            Box(
                Modifier.weight(1f).aspectRatio(1f).clip(CircleShape)
                    .then(if (filled) Modifier.background(cs.primary) else Modifier.border(2.dp, cs.outline, CircleShape)),
                contentAlignment = Alignment.Center
            ) {
                if (filled) Icon(Icons.Filled.Check, null, Modifier.fillMaxSize(0.6f), tint = cs.onPrimary)
            }
        }
    }
}

private const val MAX_ROW_STAMPS = 12

/**
 * REF-1 en el lienzo: «Invita amigos y gana un corte» (REF-1-c: cada 3 amigos que vienen, un corte gratis). El enlace ya
 * lleva el código de la barbería y quién invita.
 */
@Composable
private fun InviteCard(link: String, friendsCame: Int, friendsLeft: Int) {
    val context = LocalContext.current
    val message = stringResource(R.string.loyalty_invite_message, link)
    OutlinedCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.rewards_invite_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.rewards_invite_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (friendsCame > 0) {
                Text(
                    pluralStringResource(R.plurals.rewards_friends_came, friendsCame, friendsCame),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                pluralStringResource(R.plurals.rewards_friends_left, friendsLeft, friendsLeft),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            BarberButton(stringResource(R.string.rewards_invite_share), { shareWhatsApp(context, message) })
        }
    }
}
