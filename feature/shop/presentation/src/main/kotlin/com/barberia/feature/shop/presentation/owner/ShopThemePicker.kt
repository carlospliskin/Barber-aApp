package com.barberia.feature.shop.presentation.owner

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.common.AppResult
import com.barberia.core.designsystem.component.BarberFailureDialog
import com.barberia.core.designsystem.component.BarberNotice
import com.barberia.core.designsystem.theme.BarberPalette
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.StaffRole
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.ShopTheme
import com.barberia.feature.booking.domain.usecase.ChangeShopThemeUseCase
import com.barberia.feature.booking.domain.usecase.ObserveShopThemeUseCase
import com.barberia.feature.booking.presentation.R
import com.barberia.feature.booking.presentation.common.messageRes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.koin.androidx.compose.koinViewModel

/** T1: el tema de la barbería (dominio) y su paleta (design system) tienen el mismo nombre. */
fun ShopTheme.palette(): BarberPalette = BarberPalette.valueOf(name)

/** DS-1: los temas en el orden del lienzo (el de `ShopTheme` sigue la lista de las reglas de Firestore). */
internal val themesInPickerOrder: List<ShopTheme> = BarberPalette.entries.map { ShopTheme.valueOf(it.name) }

data class ShopThemeState(
    val tenantId: String? = null,
    /** null si no es el dueño verificado (no se muestra la tarjeta). */
    val theme: ShopTheme? = null,
    val saving: Boolean = false,
    val failure: BookingFailure? = null
) : UiState

sealed interface ShopThemeIntent : UiIntent {
    data class Select(val theme: ShopTheme) : ShopThemeIntent
}

sealed interface ShopThemeEffect : UiEffect

/** T1: el dueño elige los colores de su barbería; su equipo y sus clientes la ven así. */
@OptIn(ExperimentalCoroutinesApi::class)
class ShopThemeViewModel(
    observeUser: ObserveSessionUserUseCase,
    observeTheme: ObserveShopThemeUseCase,
    private val change: ChangeShopThemeUseCase
) : MviViewModel<ShopThemeState, ShopThemeIntent, ShopThemeEffect>(ShopThemeState()) {

    init {
        launchInScope {
            observeUser()
                .map { u -> u?.staffTenantId.takeIf { u?.staffRole == StaffRole.OWNER && u.emailVerified } }
                .distinctUntilChanged()
                .flatMapLatest { id -> if (id == null) flowOf(null) else observeTheme(id).map { id to it } }
                .collect { pair ->
                    setState { if (pair == null) ShopThemeState() else copy(tenantId = pair.first, theme = pair.second) }
                }
        }
    }

    override suspend fun handleIntent(intent: ShopThemeIntent) = when (intent) {
        is ShopThemeIntent.Select -> select(intent.theme)
    }

    private suspend fun select(theme: ShopTheme) {
        val tenantId = state.value.tenantId ?: return
        setState { copy(saving = true, failure = null) }
        when (val r = change(tenantId, theme)) {
            // El tema nuevo llega por observeTheme; aquí solo se quita el "guardando".
            is AppResult.Success -> setState { copy(theme = theme, saving = false) }

            is AppResult.Failure -> setState { copy(saving = false, failure = r.error) }
        }
    }
}

@StringRes
internal fun ShopTheme.nameRes(): Int = when (this) {
    ShopTheme.OBSIDIAN -> R.string.shop_theme_obsidian
    ShopTheme.POLE_CLASSIC -> R.string.shop_theme_pole_classic
    ShopTheme.POLE_NIGHT -> R.string.shop_theme_pole_night
    ShopTheme.WHISKY -> R.string.shop_theme_whisky
    ShopTheme.BRITISH_GREEN -> R.string.shop_theme_british_green
    ShopTheme.WINE -> R.string.shop_theme_wine
}

@Composable
fun ShopThemeCard(modifier: Modifier = Modifier, viewModel: ShopThemeViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state.theme ?: return
    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.shop_theme_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.shop_theme_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            themesInPickerOrder.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { theme ->
                        ThemeSwatch(
                            theme = theme,
                            selected = theme == current,
                            enabled = !state.saving,
                            onClick = { viewModel.onIntent(ShopThemeIntent.Select(theme)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            BarberFailureDialog(state.failure) { stringResource(it.messageRes()) } // NET-2
        }
    }
}

/** Muestra del tema con sus propios colores: fondo, tarjeta y acento. */
@Composable
private fun ThemeSwatch(theme: ShopTheme, selected: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = theme.palette().colorScheme
    val border = if (selected) {
        BorderStroke(
            3.dp,
            MaterialTheme.colorScheme.primary
        )
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    }
    Surface(
        modifier = modifier.selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = scheme.background,
        border = border
    ) {
        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(scheme.surfaceVariant, scheme.primary, scheme.onBackground).forEach { c ->
                    Box(Modifier.size(16.dp).background(c, CircleShape).border(1.dp, scheme.outline, CircleShape))
                }
            }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.width(48.dp).height(8.dp).background(scheme.primary, RoundedCornerShape(4.dp)))
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(theme.nameRes()),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onBackground,
                textAlign = TextAlign.Center,
                minLines = 2
            )
        }
    }
}
