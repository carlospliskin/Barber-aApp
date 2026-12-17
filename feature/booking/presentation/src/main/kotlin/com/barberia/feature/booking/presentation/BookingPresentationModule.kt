package com.barberia.feature.booking.presentation

import com.barberia.feature.booking.domain.model.BookingPolicy
import com.barberia.feature.booking.domain.model.LoyaltyPolicy
import com.barberia.feature.booking.domain.usecase.AddExtrasUseCase
import com.barberia.feature.booking.domain.usecase.AddTipUseCase
import com.barberia.feature.booking.domain.usecase.AnnounceEtaUseCase
import com.barberia.feature.booking.domain.usecase.AnnounceLateUseCase
import com.barberia.feature.booking.domain.usecase.AnnounceOnTheWayUseCase
import com.barberia.feature.booking.domain.usecase.ApproveRequestUseCase
import com.barberia.feature.booking.domain.usecase.AttachCutPhotoUseCase
import com.barberia.feature.booking.domain.usecase.BookAppointmentUseCase
import com.barberia.feature.booking.domain.usecase.BookWalkInUseCase
import com.barberia.feature.booking.domain.usecase.CancelAppointmentUseCase
import com.barberia.feature.booking.domain.usecase.CancelByStaffUseCase
import com.barberia.feature.booking.domain.usecase.CancelReminderUseCase
import com.barberia.feature.booking.domain.usecase.ChangeMaxActiveUseCase
import com.barberia.feature.booking.domain.usecase.ChangeShopLocationUseCase
import com.barberia.feature.booking.domain.usecase.ChangeShopRewardsUseCase
import com.barberia.feature.booking.domain.usecase.ChangeShopThemeUseCase
import com.barberia.feature.booking.domain.usecase.CheckNewBookingsUseCase
import com.barberia.feature.booking.domain.usecase.ClientsTrustUseCase
import com.barberia.feature.booking.domain.usecase.ConfirmAttendanceUseCase
import com.barberia.feature.booking.domain.usecase.CutPhotosUseCase
import com.barberia.feature.booking.domain.usecase.EnsureShareCodeUseCase
import com.barberia.feature.booking.domain.usecase.FindWalkInVisitsUseCase
import com.barberia.feature.booking.domain.usecase.ForgivePenaltyUseCase
import com.barberia.feature.booking.domain.usecase.GetAvailableSlotsUseCase
import com.barberia.feature.booking.domain.usecase.GetBarberRatingsUseCase
import com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.GetMyStampsUseCase
import com.barberia.feature.booking.domain.usecase.GetShopLicenseUseCase
import com.barberia.feature.booking.domain.usecase.GetVendorContactUseCase
import com.barberia.feature.booking.domain.usecase.GiveReferralStampUseCase
import com.barberia.feature.booking.domain.usecase.JoinBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.LeaveBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.LinkWalkInVisitsUseCase
import com.barberia.feature.booking.domain.usecase.MarkCompletedUseCase
import com.barberia.feature.booking.domain.usecase.MarkNoShowUseCase
import com.barberia.feature.booking.domain.usecase.MoveAppointmentUseCase
import com.barberia.feature.booking.domain.usecase.ObserveAgendaUseCase
import com.barberia.feature.booking.domain.usecase.ObserveClientsUseCase
import com.barberia.feature.booking.domain.usecase.ObserveComingUseCase
import com.barberia.feature.booking.domain.usecase.ObserveDayCounterSalesUseCase
import com.barberia.feature.booking.domain.usecase.ObserveInventoryUseCase
import com.barberia.feature.booking.domain.usecase.ObserveJoinedBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.ObserveLastVisitUseCase
import com.barberia.feature.booking.domain.usecase.ObserveMonthSalesUseCase
import com.barberia.feature.booking.domain.usecase.ObserveMyAppointmentsUseCase
import com.barberia.feature.booking.domain.usecase.ObserveMyLoyaltyUseCase
import com.barberia.feature.booking.domain.usecase.ObserveReferralsUseCase
import com.barberia.feature.booking.domain.usecase.ObserveShopThemeUseCase
import com.barberia.feature.booking.domain.usecase.ObserveUnmarkedUseCase
import com.barberia.feature.booking.domain.usecase.PendingRatingUseCase
import com.barberia.feature.booking.domain.usecase.PublishPopularStyleUseCase
import com.barberia.feature.booking.domain.usecase.RateVisitUseCase
import com.barberia.feature.booking.domain.usecase.ReassignDayUseCase
import com.barberia.feature.booking.domain.usecase.RedeemRewardUseCase
import com.barberia.feature.booking.domain.usecase.RememberLastVisitUseCase
import com.barberia.feature.booking.domain.usecase.RemoveCutPhotoUseCase
import com.barberia.feature.booking.domain.usecase.RemoveExtraUseCase
import com.barberia.feature.booking.domain.usecase.RescheduleAppointmentUseCase
import com.barberia.feature.booking.domain.usecase.RestoreLastVisitUseCase
import com.barberia.feature.booking.domain.usecase.RestorePenaltyCancellationsUseCase
import com.barberia.feature.booking.domain.usecase.SearchClientsUseCase
import com.barberia.feature.booking.domain.usecase.SellAtCounterUseCase
import com.barberia.feature.booking.domain.usecase.SetStockUseCase
import com.barberia.feature.booking.domain.usecase.ShiftFollowingUseCase
import com.barberia.feature.booking.domain.usecase.SkipRatingUseCase
import com.barberia.feature.booking.domain.usecase.SyncRemindersUseCase
import com.barberia.feature.booking.domain.usecase.SyncRevisitReminderUseCase
import com.barberia.feature.booking.domain.usecase.TomorrowSummaryUseCase
import com.barberia.feature.booking.domain.usecase.UndoCounterSaleUseCase
import com.barberia.feature.booking.domain.usecase.UndoMarkUseCase
import com.barberia.feature.booking.presentation.book.BookingViewModel
import com.barberia.feature.booking.presentation.client.ClientHomeViewModel
import com.barberia.feature.booking.presentation.client.PendingShareCode
import com.barberia.feature.booking.presentation.invite.RedeemInviteViewModel
import com.barberia.feature.booking.presentation.loyalty.LoyaltyViewModel
import com.barberia.feature.catalog.domain.usecase.RedeemBarberInviteUseCase
import java.security.SecureRandom
import java.time.Clock
import java.util.Random
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val bookingPresentationModule = module {
    single<Clock> { Clock.systemUTC() }
    single { BookingPolicy() }
    single<Random> { SecureRandom() }
    factoryOf(::GetAvailableSlotsUseCase)
    factoryOf(::BookAppointmentUseCase)
    factoryOf(::SellAtCounterUseCase) // PRD-2
    factoryOf(::UndoCounterSaleUseCase) // PRD-2-c
    factoryOf(::ObserveDayCounterSalesUseCase) // PRD-2-d
    factoryOf(::SearchClientsUseCase) // F7-5
    factoryOf(::RescheduleAppointmentUseCase) // N4
    factoryOf(::CancelAppointmentUseCase)
    factoryOf(::ConfirmAttendanceUseCase)
    factoryOf(::ApproveRequestUseCase)
    factoryOf(::AnnounceOnTheWayUseCase)
    factoryOf(::AnnounceLateUseCase)
    factoryOf(::AnnounceEtaUseCase)
    factoryOf(::PendingRatingUseCase)
    factoryOf(::RateVisitUseCase)
    factoryOf(::GetBarberRatingsUseCase) // RATE-2
    factoryOf(::SkipRatingUseCase)
    factoryOf(::ChangeMaxActiveUseCase) // MAX-1
    factoryOf(::ObserveMyAppointmentsUseCase)
    factoryOf(::JoinBarbershopUseCase)
    factoryOf(::ObserveJoinedBarbershopUseCase)
    factoryOf(::LeaveBarbershopUseCase)
    factoryOf(::EnsureShareCodeUseCase)
    // CUT-2: 25 dependencias; viewModelOf llega hasta 22.
    viewModel {
        ClientHomeViewModel(
            get(), get(), get(), get(), get(),
            get(), get(), get(), get(), get(),
            get(), get(), get(), get(), get(),
            get(), get(), get(), get(), get(),
            get(), get(), get(), get(), get()
        )
    }
    viewModelOf(::BookingViewModel)
    factoryOf(::ChangeShopThemeUseCase) // T1
    factoryOf(::ObserveShopThemeUseCase)
    factoryOf(::ChangeShopRewardsUseCase) // RW-1
    factoryOf(::ChangeShopLocationUseCase) // LOC-1
    factoryOf(::GetShopLicenseUseCase) // Bloque 10
    factoryOf(::GetVendorContactUseCase) // LIC-3
    single { PendingShareCode() } // Q-R

    // Fase 6: agenda e invitaciones
    factoryOf(::GetBarbershopUseCase)
    factoryOf(::ObserveAgendaUseCase)
    factoryOf(::ObserveUnmarkedUseCase) // PEND-1
    factoryOf(::ObserveComingUseCase) // PROX-1
    factory { MarkCompletedUseCase(get(), get(), get()) } // INV-1: con el catálogo, descuenta los productos
    factory { MarkNoShowUseCase(get(), get(), get()) }
    factoryOf(::CancelByStaffUseCase)
    factory { UndoMarkUseCase(get(), get(), get(), get()) } // F7-2, INV-1
    factoryOf(::ObserveInventoryUseCase) // INV-1
    factoryOf(::SetStockUseCase) // INV-1
    factoryOf(::RestorePenaltyCancellationsUseCase) // F7-2-b
    factoryOf(::FindWalkInVisitsUseCase) // N1-c
    factoryOf(::LinkWalkInVisitsUseCase)
    factoryOf(::RedeemBarberInviteUseCase)
    viewModelOf(::RedeemInviteViewModel)

    // Fase 7: clientes, lealtad y penalizaciones
    single { LoyaltyPolicy() }
    factoryOf(::RedeemRewardUseCase)
    factoryOf(::ForgivePenaltyUseCase)
    factoryOf(::ObserveClientsUseCase)
    factoryOf(::ObserveReferralsUseCase) // REF-1
    factoryOf(::GiveReferralStampUseCase)
    factoryOf(::ClientsTrustUseCase)
    factoryOf(::ObserveMyLoyaltyUseCase)
    factoryOf(::ObserveMonthSalesUseCase) // VT-1

    // Fase 8: recordatorios
    factoryOf(::SyncRemindersUseCase)
    factoryOf(::CheckNewBookingsUseCase) // NT-1
    factoryOf(::TomorrowSummaryUseCase) // PROX-2
    factoryOf(::AddExtrasUseCase)
    factoryOf(::RemoveExtraUseCase) // PROD-2-b
    factoryOf(::RememberLastVisitUseCase)
    factoryOf(::CutPhotosUseCase) // CUT-2
    factoryOf(::AttachCutPhotoUseCase)
    factoryOf(::RemoveCutPhotoUseCase)
    factoryOf(::ObserveLastVisitUseCase)
    factoryOf(::RestoreLastVisitUseCase)
    factoryOf(::SyncRevisitReminderUseCase)
    factoryOf(::CancelReminderUseCase)
    viewModelOf(::LoyaltyViewModel)
    factoryOf(::GetMyStampsUseCase)

    // N1: agendar sin cuenta
    factoryOf(::BookWalkInUseCase)
    factoryOf(::MoveAppointmentUseCase) // MOV-1
    factoryOf(::ReassignDayUseCase) // MOV-2
    factoryOf(::ShiftFollowingUseCase) // TARDE-1
    factoryOf(::AddTipUseCase) // PROP-1
    factoryOf(::PublishPopularStyleUseCase) // SUG-1-b
}
