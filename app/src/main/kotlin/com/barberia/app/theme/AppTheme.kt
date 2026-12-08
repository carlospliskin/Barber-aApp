package com.barberia.app.theme

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.barberia.core.designsystem.theme.BarberPalette
import com.barberia.feature.auth.domain.model.AppMode
import com.barberia.feature.auth.domain.model.SessionState
import com.barberia.feature.auth.domain.repository.SessionRepository
import com.barberia.feature.booking.domain.repository.JoinedBarbershopStore
import com.barberia.feature.booking.domain.usecase.ObserveShopThemeUseCase
import com.barberia.feature.booking.presentation.owner.palette
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach

/** Último tema usado: la app arranca con él y no parpadea mientras se lee el de la barbería. */
interface ThemeCache {
    fun last(): BarberPalette
    fun save(palette: BarberPalette)
}

class PrefsThemeCache(context: Context) : ThemeCache {
    private val prefs = context.getSharedPreferences("theme", Context.MODE_PRIVATE)
    override fun last() = BarberPalette.entries.firstOrNull { it.name == prefs.getString(KEY, null) } ?: BarberPalette.DEFAULT
    override fun save(palette: BarberPalette) = prefs.edit().putString(KEY, palette.name).apply()

    private companion object {
        const val KEY = "palette"
    }
}

/**
 * T1: colores con los que se pinta la app.
 * - Personal (dueño o barbero): los de su barbería; en modo cliente (T1-b), los de la barbería donde reserva.
 * - Cliente: los de la barbería que eligió; sin elegir, los de por defecto.
 * - Sin sesión: los de por defecto. Mientras se sabe (Loading/Unavailable) se queda el último.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AppThemeViewModel(
    session: SessionRepository,
    joined: JoinedBarbershopStore,
    observeTheme: ObserveShopThemeUseCase,
    private val cache: ThemeCache
) : ViewModel() {
    private val _palette = MutableStateFlow(cache.last())
    val palette: StateFlow<BarberPalette> = _palette.asStateFlow()

    init {
        session.session
            .mapNotNull { s ->
                when (s) {
                    is SessionState.SignedIn -> s.user
                    SessionState.SignedOut -> NO_USER
                    else -> null
                }
            }
            .combine(session.selectedMode) { u, mode -> u to mode }
            .flatMapLatest { (u, mode) ->
                when {
                    u === NO_USER -> flowOf(null)
                    u.staffTenantId != null && mode != AppMode.CLIENT -> flowOf(u.staffTenantId)
                    else -> joined.tenantId(u.uid)
                }
            }
            .distinctUntilChanged()
            .flatMapLatest { observeTheme(it) }
            .map { it.palette() }
            .onEach {
                _palette.value = it
                cache.save(it)
            }
            .launchIn(viewModelScope)
    }

    private companion object {
        val NO_USER = com.barberia.feature.auth.domain.model.AuthUser("", "", "")
    }
}
