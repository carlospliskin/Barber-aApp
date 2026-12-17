package com.barberia.feature.booking.data.di

import com.barberia.feature.booking.data.firebase.FirestoreAccountDataGateway
import com.barberia.feature.booking.data.firebase.FirestoreBookingGateway
import com.barberia.feature.booking.data.gateway.AccountDataGateway
import com.barberia.feature.booking.data.gateway.BookingGateway
import com.barberia.feature.booking.data.local.DataStoreJoinedStore
import com.barberia.feature.booking.data.local.DataStoreLastVisitStore
import com.barberia.feature.booking.data.reminder.WorkManagerReminderScheduler
import com.barberia.feature.booking.data.reminder.WorkManagerRevisitScheduler
import com.barberia.feature.booking.data.repository.FirestoreAccountDataRepository
import com.barberia.feature.booking.data.repository.FirestoreBookingRepository
import com.barberia.feature.booking.domain.repository.AccountDataRepository
import com.barberia.feature.booking.domain.repository.BookingRepository
import com.barberia.feature.booking.domain.repository.JoinedBarbershopStore
import com.barberia.feature.booking.domain.repository.LastVisitStore
import com.barberia.feature.booking.domain.repository.ReminderScheduler
import com.barberia.feature.booking.domain.repository.RevisitReminderScheduler
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val bookingDataModule = module {
    single<BookingGateway> { FirestoreBookingGateway(get()) }
    single<BookingRepository> { FirestoreBookingRepository(get()) }
    single<AccountDataGateway> { FirestoreAccountDataGateway(get()) }
    single<AccountDataRepository> { FirestoreAccountDataRepository(get()) }
    single<JoinedBarbershopStore> { DataStoreJoinedStore(androidContext()) }
    single<ReminderScheduler> { WorkManagerReminderScheduler(androidContext()) }
    single<LastVisitStore> { DataStoreLastVisitStore(androidContext()) }
    single<com.barberia.feature.booking.domain.repository.CutPhotoStore> {
        com.barberia.feature.booking.data.local.AndroidCutPhotoStore(androidContext()) // CUT-2
    }
    single<RevisitReminderScheduler> { WorkManagerRevisitScheduler(androidContext()) }
    single<com.barberia.feature.booking.domain.repository.StaffAlertScheduler> {
        com.barberia.feature.booking.data.reminder.WorkManagerStaffAlertScheduler(androidContext())
    }
    single<com.barberia.feature.booking.domain.repository.OwnerNightSummaryScheduler> {
        com.barberia.feature.booking.data.reminder.WorkManagerOwnerNightSummary(androidContext()) // PROX-2
    }
    single<com.barberia.feature.booking.domain.repository.StaffAlertStore> {
        com.barberia.feature.booking.data.reminder.PrefsStaffAlertStore(androidContext())
    }
}
