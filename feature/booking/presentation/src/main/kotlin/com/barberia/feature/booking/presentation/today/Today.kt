package com.barberia.feature.booking.presentation.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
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
import com.barberia.core.designsystem.component.BarberTile
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.feature.auth.domain.model.StaffRole
import com.barberia.feature.auth.domain.usecase.ObserveCurrentUserUseCase
import com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.ObserveAgendaUseCase
import com.barberia.feature.booking.domain.usecase.TodayOverview
import com.barberia.feature.booking.domain.usecase.todayOverview
import com.barberia.feature.booking.presentation.R
import com.barberia.feature.booking.presentation.common.Until
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import org.koin.androidx.compose.koinViewModel

data class TodayState(
    val shopName: String? = null,
    val date: LocalDate? = null,
    val isOwner: Boolean = false,
    /** null = todavía no carga. Se guardan las citas y el resumen se calcula con la hora actual (avanza solo). */
    val appointments: List<com.barberia.feature.booking.domain.model.Appointment>? = null,
    val now: Instant = Instant.EPOCH
) : UiState {
    val overview: TodayOverview? get() = appointments?.let { todayOverview(it, now) }

    /** Minutos que faltan para la siguiente (redondeado hacia arriba); 0 si ya empezó. */
    val minutesToNext: Long?
        get() = overview?.next?.let { maxOf(0L, (Duration.between(now, it.startsAt).seconds + 59) / 60) }
}

sealed interface TodayIntent : UiIntent
sealed interface TodayEffect : UiEffect

private data class Who(val tenantId: String, val barberId: String?)

/** Inicio "Hoy": resumen y siguiente cita del día (de toda la barbería para el dueño; del barbero, lo suyo). */
@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModel(
    observeUser: ObserveCurrentUserUseCase,
    private val getBarbershop: GetBarbershopUseCase,
    observeAgenda: ObserveAgendaUseCase,
    private val clock: Clock
) : MviViewModel<TodayState, TodayIntent, TodayEffect>(TodayState(now = clock.instant())) {

    private val who = MutableStateFlow<Pair<Who, LocalDate>?>(null)

    init {
        launchInScope {
            observeUser()
                .map { u -> Triple(u?.staffTenantId, u?.staffRole, u?.staffBarberId) }
                .distinctUntilChanged()
                .collect { (tenantId, role, barberId) ->
                    if (tenantId == null || role == null) return@collect
                    val shop = (getBarbershop(tenantId) as? AppResult.Success)?.value
                    val zone = shop?.zone ?: ZoneId.of("America/Mexico_City")
                    val today = LocalDate.now(clock.withZone(zone))
                    val isOwner = role == StaffRole.OWNER
                    setState { copy(shopName = shop?.name, date = today, isOwner = isOwner) }
                    who.value = Who(tenantId, if (isOwner) null else barberId) to today
                }
        }
        launchInScope {
            while (true) {
                delay(TICK_MS)
                setState { copy(now = clock.instant()) }
            }
        }
        launchInScope {
            who.flatMapLatest { w ->
                if (w == null) emptyFlow() else observeAgenda(w.first.tenantId, w.second, w.first.barberId).catch { emit(emptyList()) }
            }.collect { list -> setState { copy(appointments = list, now = clock.instant()) } }
        }
    }

    override suspend fun handleIntent(intent: TodayIntent) = Unit

    private companion object {
        const val TICK_MS = 60_000L
    }
}

private val DATE = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale.forLanguageTag("es-MX"))

/** Encabezado y tarjetas del día. Las acciones del dueño (agendar, catálogo) las pone quien lo usa en [extraTiles]. */
@Composable
fun TodayPanel(
    displayName: String,
    onOpenAgenda: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TodayViewModel = koinViewModel(),
    /** Arriba a la derecha del saludo (el dueño pone ahí su QR). */
    headerAction: @Composable () -> Unit = {},
    /** Justo debajo del saludo (el dueño pone ahí sus primeros pasos mientras falten). */
    afterHeader: @Composable () -> Unit = {},
    extraTiles: @Composable () -> Unit = {}
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                s.shopName?.let {
                    Text(it.uppercase(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                Text(
                    stringResource(R.string.today_hello, displayName.substringBefore(' ').ifBlank { displayName }),
                    style = MaterialTheme.typography.headlineMedium
                )
                s.date?.let {
                    Text(it.format(DATE).replaceFirstChar(Char::uppercase), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            headerAction()
        }
        afterHeader()
        NextCard(s)
        val summary = s.overview?.summary
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BarberTile(
                title = stringResource(R.string.today_agenda),
                value = (summary?.total ?: 0).toString(),
                subtitle = stringResource(R.string.today_agenda_sub, summary?.pending ?: 0),
                accent = true,
                onClick = onOpenAgenda,
                modifier = Modifier.weight(1f)
            )
            if (s.isOwner) {
                BarberTile(
                    title = stringResource(R.string.today_expected),
                    value = summary?.expected?.label ?: "$0",
                    subtitle = stringResource(R.string.today_earned, summary?.earned?.label ?: "$0"),
                    accent = true,
                    onClick = onOpenAgenda,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        extraTiles()
    }
}

@Composable
private fun NextCard(s: TodayState) {
    OutlinedCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(16.dp)) {
            val next = s.overview?.next
            if (next == null) {
                Text(stringResource(R.string.today_next_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@Column
            }
            val mins = s.minutesToNext ?: 0
            Text(
                when (val u = Until.of(mins)) {
                    Until.Now -> stringResource(R.string.today_next_now)
                    is Until.Minutes -> stringResource(R.string.today_next_in, u.n)
                    is Until.Hours -> stringResource(R.string.today_next_in_hours, u.n)
                    is Until.Days -> stringResource(R.string.today_next_in_days, u.n)
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "%02d:%02d".format(next.startMinute / 60, next.startMinute % 60),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold
            )
            Text("${next.clientName} · ${next.serviceLabel}", style = MaterialTheme.typography.bodyLarge)
            if (s.isOwner) {
                Text(stringResource(R.string.today_with, next.barberName), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
