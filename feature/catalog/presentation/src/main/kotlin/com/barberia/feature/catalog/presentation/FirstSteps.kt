package com.barberia.feature.catalog.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.designsystem.component.BarberButton
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.feature.auth.domain.model.StaffRole
import com.barberia.feature.auth.domain.usecase.ObserveCurrentUserUseCase
import com.barberia.feature.catalog.domain.model.SetupProgress
import com.barberia.feature.catalog.domain.model.SetupStep
import com.barberia.feature.catalog.domain.model.setupProgress
import com.barberia.feature.catalog.domain.usecase.ObserveCatalogUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.koin.androidx.compose.koinViewModel

/** [progress] null = no es dueño (o aún no se sabe): no se muestra nada. */
data class FirstStepsState(val progress: SetupProgress? = null) : UiState

sealed interface FirstStepsIntent : UiIntent
sealed interface FirstStepsEffect : UiEffect

/** Primeros pasos del dueño en el inicio: lo que falta para recibir reservas, en vivo con el catálogo. */
@OptIn(ExperimentalCoroutinesApi::class)
class FirstStepsViewModel(observeUser: ObserveCurrentUserUseCase, observeCatalog: ObserveCatalogUseCase) :
    MviViewModel<FirstStepsState, FirstStepsIntent, FirstStepsEffect>(FirstStepsState()) {

    init {
        launchInScope {
            observeUser()
                .map { u -> u?.staffTenantId?.takeIf { u.staffRole == StaffRole.OWNER } }
                .distinctUntilChanged()
                .flatMapLatest { tenantId ->
                    if (tenantId == null) {
                        flowOf(null)
                    } else {
                        // Sin catálogo (error de red) no se molesta con pasos: se oculta.
                        observeCatalog(tenantId).map { it.setupProgress() }.catch { emit(SetupProgress(emptyList())) }
                    }
                }
                .collect { p -> setState { copy(progress = p) } }
        }
    }

    override suspend fun handleIntent(intent: FirstStepsIntent) = Unit
}

private fun SetupStep.labelRes() = when (this) {
    SetupStep.SERVICES -> R.string.first_steps_services
    SetupStep.BARBERS -> R.string.first_steps_barbers
    SetupStep.SCHEDULES -> R.string.first_steps_schedules
}

/** Tarjeta "Primeros pasos": desaparece sola cuando ya se puede reservar. */
@Composable
fun FirstStepsCard(
    onOpenCatalog: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FirstStepsViewModel = koinViewModel(),
    /** HR-1: barberos y horario de atención se arreglan en la pestaña Barberos. */
    onOpenBarbers: () -> Unit = onOpenCatalog
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val progress = state.progress ?: return
    if (progress.done) return
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.first_steps_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(stringResource(R.string.first_steps_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
            SetupStep.entries.forEachIndexed { i, step ->
                val done = step !in progress.pending
                Row {
                    Text(
                        if (done) "✓" else "${i + 1}",
                        color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(24.dp)
                    )
                    Text(
                        stringResource(step.labelRes()),
                        color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            BarberButton(
                text = stringResource(R.string.first_steps_go),
                onClick = if (progress.next == SetupStep.SERVICES) onOpenCatalog else onOpenBarbers
            )
        }
    }
}
