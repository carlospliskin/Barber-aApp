package com.barberia.feature.home.presentation

import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.feature.auth.domain.usecase.ObserveCurrentUserUseCase
import com.barberia.feature.auth.domain.usecase.SignOutUseCase

data class HomeState(
    val loaded: Boolean = false,
    val displayName: String = "",
    val email: String = "",
    val emailVerified: Boolean = false,
    /** MODE-1: tiene más de un modo (dueño y cliente): puede cambiar sin cerrar sesión. */
    val canSwitchMode: Boolean = false
) : UiState

sealed interface HomeIntent : UiIntent {
    data object SignOut : HomeIntent

    /** MODE-1: regresar a «¿Cómo quieres entrar?». */
    data object SwitchMode : HomeIntent
}

sealed interface HomeEffect : UiEffect

/** AR2: datos del encabezado del home. Cerrar sesión navega solo (por la sesión). */
class HomeViewModel(
    observeUser: ObserveCurrentUserUseCase,
    private val signOut: SignOutUseCase,
    private val changeMode: com.barberia.feature.auth.domain.usecase.ChangeModeUseCase
) : MviViewModel<HomeState, HomeIntent, HomeEffect>(HomeState()) {

    init {
        launchInScope {
            observeUser().collect { u ->
                if (u !=
                    null
                ) {
                    setState {
                        copy(
                            loaded = true,
                            displayName = u.displayName,
                            email = u.email,
                            emailVerified = u.emailVerified,
                            canSwitchMode = u.availableModes.size > 1
                        )
                    }
                }
            }
        }
    }

    override suspend fun handleIntent(intent: HomeIntent) = when (intent) {
        HomeIntent.SignOut -> signOut()
        HomeIntent.SwitchMode -> changeMode()
    }
}
