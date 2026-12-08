package com.barberia.feature.booking.presentation

import com.barberia.feature.booking.domain.model.BookingPolicy
import com.barberia.feature.booking.domain.model.LoyaltyPolicy
import com.barberia.feature.booking.domain.usecase.AddExtrasUseCase
import com.barberia.feature.booking.domain.usecase.BookAppointmentUseCase
import com.barberia.feature.booking.domain.usecase.BookWalkInUseCase
import com.barberia.feature.booking.domain.usecase.CancelAppointmentUseCase
import com.barberia.feature.booking.domain.usecase.CancelByStaffUseCase
import com.barberia.feature.booking.domain.usecase.CancelReminderUseCase
import com.barberia.feature.booking.domain.usecase.ChangeShopLocationUseCase
import com.barberia.feature.booking.domain.usecase.ChangeShopRewardsUseCase
import com.barberia.feature.booking.domain.usecase.ChangeShopThemeUseCase
import com.barberia.feature.booking.domain.usecase.ChangeShopZoneUseCase
import com.barberia.feature.booking.domain.usecase.CheckNewBookingsUseCase
import com.barberia.feature.booking.domain.usecase.EnsureShareCodeUseCase
import com.barberia.feature.booking.domain.usecase.ForgivePenaltyUseCase
import com.barberia.feature.booking.domain.usecase.GetAvailableSlotsUseCase
import com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.GetShopLicenseUseCase
import com.barberia.feature.booking.domain.usecase.GetVendorContactUseCase
import com.barberia.feature.booking.domain.usecase.JoinBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.LeaveBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.MarkCompletedUseCase
import com.barberia.feature.booking.domain.usecase.MarkNoShowUseCase
import com.barberia.feature.booking.domain.usecase.ObserveAgendaUseCase
import com.barberia.feature.booking.domain.usecase.ObserveClientsUseCase
import com.barberia.feature.booking.domain.usecase.ObserveJoinedBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.ObserveLastVisitUseCase
import com.barberia.feature.booking.domain.usecase.ObserveMonthSalesUseCase
import com.barberia.feature.booking.domain.usecase.ObserveMyAppointmentsUseCase
import com.barberia.feature.booking.domain.usecase.ObserveMyLoyaltyUseCase
import com.barberia.feature.booking.domain.usecase.ObserveShopThemeUseCase
import com.barberia.feature.booking.domain.usecase.RedeemRewardUseCase
import com.barberia.feature.booking.domain.usecase.RememberLastVisitUseCase
import com.barberia.feature.booking.domain.usecase.RescheduleAppointmentUseCase
import com.barberia.feature.booking.domain.usecase.SyncRemindersUseCase
import com.barberia.feature.booking.domain.usecase.SyncRevisitReminderUseCase
import com.barberia.feature.booking.domain.usecase.UndoMarkUseCase
import com.barberia.feature.booking.presentation.agenda.AgendaViewModel
import com.barberia.feature.booking.presentation.book.BookingViewModel
import com.barberia.feature.booking.presentation.client.ClientHomeViewModel
import com.barberia.feature.booking.presentation.client.PendingShareCode
import com.barberia.feature.booking.presentation.clients.ClientsViewModel
import com.barberia.feature.booking.presentation.invite.RedeemInviteViewModel
import com.barberia.feature.booking.presentation.loyalty.LoyaltyViewModel
import com.barberia.feature.booking.presentation.owner.ShareCodeViewModel
import com.barberia.feature.booking.presentation.owner.ShopLicenseViewModel
import com.barberia.feature.booking.presentation.owner.ShopLocationViewModel
import com.barberia.feature.booking.presentation.owner.ShopRewardsViewModel
import com.barberia.feature.booking.presentation.owner.ShopThemeViewModel
import com.barberia.feature.booking.presentation.owner.ShopZoneViewModel
import com.barberia.feature.booking.presentation.sales.SalesViewModel
import com.barberia.feature.booking.presentation.today.TodayViewModel
import com.barberia.feature.booking.presentation.walkin.WalkInViewModel
import com.barberia.feature.catalog.domain.usecase.RedeemBarberInviteUseCase
import java.security.SecureRandom
import java.time.Clock
import java.util.Random
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val bookingPresentationModule = module {
    single<Clock> { Clock.systemUTC() }
    single { BookingPolicy() }
    single<Random> { SecureRandom() }
    factoryOf(::GetAvailableSlotsUseCase)
    factoryOf(::BookAppointmentUseCase)
    factoryOf(::RescheduleAppointmentUseCase) // N4
    factoryOf(::CancelAppointmentUseCase)
    factoryOf(::ObserveMyAppointmentsUseCase)
    factoryOf(::JoinBarbershopUseCase)
    factoryOf(::ObserveJoinedBarbershopUseCase)
    factoryOf(::LeaveBarbershopUseCase)
    factoryOf(::EnsureShareCodeUseCase)
    viewModelOf(::ClientHomeViewModel)
    viewModelOf(::BookingViewModel)
    viewModelOf(::ShareCodeViewModel)
    factoryOf(::ChangeShopZoneUseCase) // N5
    factoryOf(::ChangeShopThemeUseCase) // T1
    factoryOf(::ObserveShopThemeUseCase)
    viewModelOf(::ShopZoneViewModel)
    factoryOf(::ChangeShopRewardsUseCase) // RW-1
    factoryOf(::ChangeShopLocationUseCase) // LOC-1
    viewModelOf(::ShopLocationViewModel)
    viewModelOf(::ShopRewardsViewModel)
    viewModelOf(::ShopThemeViewModel) // T1
    factoryOf(::GetShopLicenseUseCase) // Bloque 10
    factoryOf(::GetVendorContactUseCase) // LIC-3
    viewModelOf(::ShopLicenseViewModel)
    viewModelOf(::TodayViewModel)
    single { PendingShareCode() } // Q-R

    // Fase 6: agenda e invitaciones
    factoryOf(::GetBarbershopUseCase)
    factoryOf(::ObserveAgendaUseCase)
    factoryOf(::MarkCompletedUseCase)
    factory { MarkNoShowUseCase(get(), get(), get()) }
    factoryOf(::CancelByStaffUseCase)
    factoryOf(::UndoMarkUseCase) // F7-2
    factoryOf(::RedeemBarberInviteUseCase)
    viewModelOf(::AgendaViewModel)
    viewModelOf(::RedeemInviteViewModel)

    // Fase 7: clientes, lealtad y penalizaciones
    single { LoyaltyPolicy() }
    factoryOf(::RedeemRewardUseCase)
    factoryOf(::ForgivePenaltyUseCase)
    factoryOf(::ObserveClientsUseCase)
    factoryOf(::ObserveMyLoyaltyUseCase)
    viewModelOf(::ClientsViewModel)
    factoryOf(::ObserveMonthSalesUseCase) // VT-1
    viewModelOf(::SalesViewModel)

    // Fase 8: recordatorios
    factoryOf(::SyncRemindersUseCase)
    factoryOf(::CheckNewBookingsUseCase) // NT-1
    factoryOf(::AddExtrasUseCase)
    factoryOf(::RememberLastVisitUseCase)
    factoryOf(::ObserveLastVisitUseCase)
    factoryOf(::SyncRevisitReminderUseCase)
    factoryOf(::CancelReminderUseCase)
    viewModelOf(::LoyaltyViewModel)

    // N1: agendar sin cuenta
    factoryOf(::BookWalkInUseCase)
    viewModelOf(::WalkInViewModel)
}
