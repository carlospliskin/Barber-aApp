package com.barberia.feature.agenda.presentation

import com.barberia.feature.agenda.presentation.agenda.AgendaViewModel
import com.barberia.feature.agenda.presentation.today.TodayViewModel
import com.barberia.feature.agenda.presentation.walkin.WalkInViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** AR3: pantallas del personal. Los casos de uso que usan los registra `bookingPresentationModule`. */
val agendaPresentationModule = module {
    viewModelOf(::AgendaViewModel)
    viewModelOf(::TodayViewModel)
    viewModelOf(::WalkInViewModel)
}
