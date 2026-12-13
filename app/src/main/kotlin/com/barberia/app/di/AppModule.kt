package com.barberia.app.di

import com.barberia.app.BuildConfig
import com.barberia.app.lock.AppLock
import com.barberia.app.lock.AppLockStore
import com.barberia.app.lock.PrefsAppLockStore
import com.barberia.app.theme.AppThemeViewModel
import com.barberia.app.theme.PrefsThemeCache
import com.barberia.app.theme.ThemeCache
import com.barberia.core.session.EnterAsBarberUseCase
import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.RefreshSessionUseCase
import com.barberia.core.session.UserSession
import com.barberia.feature.auth.data.di.ApplicationScope
import com.barberia.feature.auth.domain.repository.UserDataEraser
import com.barberia.feature.auth.domain.session.AuthUserSession
import com.barberia.feature.auth.domain.session.SessionExpiry
import com.barberia.feature.auth.domain.usecase.ChangeModeUseCase
import com.barberia.feature.auth.domain.usecase.CheckEmailVerifiedUseCase
import com.barberia.feature.auth.domain.usecase.CheckStaffAccessUseCase
import com.barberia.feature.auth.domain.usecase.CompleteProfileUseCase
import com.barberia.feature.auth.domain.usecase.DeleteAccountUseCase
import com.barberia.feature.auth.domain.usecase.LeaveStaffUseCase
import com.barberia.feature.auth.domain.usecase.ObserveCurrentUserUseCase
import com.barberia.feature.auth.domain.usecase.ObservePendingProfileUseCase
import com.barberia.feature.auth.domain.usecase.ObserveSessionDestinationUseCase
import com.barberia.feature.auth.domain.usecase.RegisterClientUseCase
import com.barberia.feature.auth.domain.usecase.RegisterOwnerUseCase
import com.barberia.feature.auth.domain.usecase.ResendVerificationEmailUseCase
import com.barberia.feature.auth.domain.usecase.RetrySessionUseCase
import com.barberia.feature.auth.domain.usecase.SelectModeUseCase
import com.barberia.feature.auth.domain.usecase.SendPasswordResetUseCase
import com.barberia.feature.auth.domain.usecase.SignInUseCase
import com.barberia.feature.auth.domain.usecase.SignInWithGoogleUseCase
import com.barberia.feature.auth.domain.usecase.SignOutUseCase
import com.barberia.feature.auth.presentation.google.CredentialManagerTokenSource
import com.barberia.feature.auth.presentation.google.EmulatorGoogleTokenSource
import com.barberia.feature.auth.presentation.google.GoogleTokenSource
import com.barberia.feature.booking.domain.usecase.EraseUserDataUseCase
import com.barberia.feature.catalog.domain.repository.TimeOffAppointments
import com.barberia.feature.catalog.domain.usecase.ShopCalendar
import com.barberia.feature.catalog.domain.usecase.ShopLicenses
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/** Composition root: lo que vive toda la app. */
val appModule = module {
    single<CoroutineScope>(ApplicationScope) { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    single<ThemeCache> { PrefsThemeCache(androidContext()) } // T1
    viewModelOf(::AppThemeViewModel)
    single<AppLockStore> { PrefsAppLockStore(androidContext()) } // BIO-1
    single { AppLock(get()) }
    single<com.barberia.feature.auth.presentation.login.QuickSignIn> {
        com.barberia.app.lock.KeystoreQuickSignIn(androidContext(), get(), get())
    } // BIO-2
    factory<ShopCalendar> { barbershopCalendar(get(), get()) } // N2-c
    factory<ShopLicenses> { bookingLicenses(get()) } // Bloque 10
    factory<TimeOffAppointments> { BookingTimeOffAppointments(get(), get()) } // N2-b
    // N6: contra el emulador de Firebase no hay Google real: un token de prueba que el emulador acepta.
    single<GoogleTokenSource> {
        if (BuildConfig.FIREBASE_EMULATOR_HOST.isNotBlank()) {
            EmulatorGoogleTokenSource()
        } else {
            CredentialManagerTokenSource(BuildConfig.GOOGLE_WEB_CLIENT_ID)
        }
    }
}

/** Casos de uso de auth: el dominio es Kotlin puro y no depende de Koin, por eso se registran aquí. */
val authDomainModule = module {
    factoryOf(::SignInUseCase)
    factoryOf(::RegisterOwnerUseCase)
    factoryOf(::RegisterClientUseCase)
    factoryOf(::SendPasswordResetUseCase)
    factoryOf(::SelectModeUseCase)
    factoryOf(::SignOutUseCase)
    factoryOf(::ChangeModeUseCase) // MODE-1
    single { SessionExpiry(get(), get()) } // SES-1
    factoryOf(::ObserveSessionDestinationUseCase)
    factoryOf(::ObserveCurrentUserUseCase)
    factoryOf(::RetrySessionUseCase)
    // AR4: las demás features ven al usuario por core:session; auth lo traduce.
    single<UserSession> { AuthUserSession(get()) }
    factoryOf(::ObserveSessionUserUseCase)
    factoryOf(::RefreshSessionUseCase)
    factoryOf(::EnterAsBarberUseCase) // BR-2-b
    factoryOf(::ResendVerificationEmailUseCase)
    factoryOf(::CheckEmailVerifiedUseCase)
    // A7: eliminar cuenta (el borrado de datos lo hace booking)
    factory { DeleteAccountUseCase(get(), get(), get(), get()) } // REM-2: también olvida el correo
    // A7-b/A16: acceso del barbero
    factoryOf(::CheckStaffAccessUseCase)
    factoryOf(::LeaveStaffUseCase)
    factoryOf(::EraseUserDataUseCase)
    // N6: Google
    factoryOf(::SignInWithGoogleUseCase)
    factoryOf(::CompleteProfileUseCase)
    factoryOf(::ObservePendingProfileUseCase)
    factory<UserDataEraser> { BookingUserDataEraser(get()) }
}
