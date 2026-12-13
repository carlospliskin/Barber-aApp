package com.barberia.app

import android.app.Application
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.barberia.app.alerts.newsPushTarget
import com.barberia.app.alerts.ownerNightTarget
import com.barberia.app.alerts.staffAlertTarget
import com.barberia.app.di.appModule
import com.barberia.app.di.authDomainModule
import com.barberia.app.telemetry.Telemetry
import com.barberia.core.firebase.FirebaseConfig
import com.barberia.core.firebase.NetworkStatus
import com.barberia.core.firebase.SessionCheck
import com.barberia.core.firebase.firebaseModule
import com.barberia.core.mvi.MviErrors
import com.barberia.feature.agenda.presentation.agendaPresentationModule
import com.barberia.feature.auth.data.di.authDataModule
import com.barberia.feature.auth.domain.session.SessionExpiry
import com.barberia.feature.auth.domain.usecase.ObserveCurrentUserUseCase
import com.barberia.feature.auth.presentation.di.authPresentationModule
import com.barberia.feature.booking.data.di.bookingDataModule
import com.barberia.feature.booking.domain.repository.StaffAlertScheduler
import com.barberia.feature.booking.presentation.bookingPresentationModule
import com.barberia.feature.catalog.data.di.catalogDataModule
import com.barberia.feature.catalog.presentation.catalogPresentationModule
import com.barberia.feature.game.data.gameDataModule
import com.barberia.feature.game.presentation.gamePresentationModule
import com.barberia.feature.home.presentation.homePresentationModule
import com.barberia.feature.news.data.newsDataModule
import com.barberia.feature.news.presentation.newsPresentationModule
import com.barberia.feature.shop.presentation.shopPresentationModule
import com.barberia.feature.vendor.data.vendorDataModule
import com.barberia.feature.vendor.presentation.vendorPresentationModule
import com.google.firebase.crashlytics.FirebaseCrashlytics
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.dsl.module

/** GAME-1: semilla del memorama en debug/QA (e2e/flows/14_cliente_memorama.yaml sabe dónde está cada par). */
internal const val GAME_SEED = 7

class BarberiaApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val firebase = FirebaseConfig(
            projectId = BuildConfig.FIREBASE_PROJECT_ID,
            applicationId = BuildConfig.FIREBASE_APP_ID,
            apiKey = BuildConfig.FIREBASE_API_KEY,
            emulatorHost = BuildConfig.FIREBASE_EMULATOR_HOST.ifBlank { null },
            crashReports = BuildConfig.CRASH_REPORTS,
            appCheckInstaller = appCheckInstaller() // por build type: src/release, src/debug, src/qa
        )
        watchNetwork()
        installReadMeter() // ESC-1: debug y QA, solo si se pide (src/debug/ReadMeter.kt); release no
        // Errores inesperados de pantallas: no cierran la app; en release se reportan como no fatales.
        MviErrors.reporter = if (BuildConfig.CRASH_REPORTS) {
            { FirebaseCrashlytics.getInstance().recordException(it) }
        } else {
            // debug/QA: que se vea en logcat (antes se tragaba en silencio y un bug pasaba desapercibido)
            { Log.e("Barberia", "Error inesperado en una pantalla", it) }
        }
        // AN-1/CR-1: eventos y pantallas a Analytics, y el usuario (uid y rol) en Crashlytics; solo en release.
        val telemetry = Telemetry(this, enabled = BuildConfig.CRASH_REPORTS).also { it.install() }
        val koin = startKoin {
            androidContext(this@BarberiaApplication)
            modules(
                module { single { telemetry } },
                firebaseModule(firebase),
                appModule,
                authDomainModule,
                authDataModule,
                authPresentationModule,
                catalogDataModule,
                catalogPresentationModule,
                bookingDataModule,
                bookingPresentationModule,
                vendorDataModule,
                vendorPresentationModule,
                newsDataModule, // NEWS-1
                newsPresentationModule,
                gameDataModule, // GAME-1 (debug/QA: reparto fijo para Maestro)
                gamePresentationModule(fixedSeed = if (BuildConfig.FIREBASE_EMULATOR_HOST.isNotBlank()) GAME_SEED else null),
                homePresentationModule,
                agendaPresentationModule,
                shopPresentationModule
            )
        }.koin
        MainScope().launch {
            koin.get<ObserveCurrentUserUseCase>()().collect { telemetry.user(it) }
        }
        // SES-1: si la sesión ya no sirve (al abrir la app o cuando Firestore niega algo), a iniciar sesión.
        val expiry = koin.get<SessionExpiry>()
        SessionCheck.onSuspect = { MainScope().launch { expiry.verify() } }
        MainScope().launch { expiry.verify() }
        // NT-1: el personal revisa cada 15 min si un cliente reservó (sin servidor push en Spark).
        MainScope().launch {
            val alerts = koin.get<StaffAlertScheduler>()
            koin.get<ObserveCurrentUserUseCase>()().map(::staffAlertTarget).distinctUntilChanged().collect { t ->
                if (t == null) alerts.stop() else alerts.start(t.tenantId, t.barberId)
            }
        }
        // NEWS-2: el teléfono sigue el tema de avisos de su público (el CEO los manda desde la consola de Firebase).
        MainScope().launch {
            val push = koin.get<com.barberia.feature.news.domain.NewsPush>()
            koin.get<ObserveCurrentUserUseCase>()().map(::newsPushTarget).distinctUntilChanged().collect { push.follow(it) }
        }
        // NEWS-3: además el teléfono revisa las noticias cada 4 h y avisa solo (lo que se manda desde el panel).
        MainScope().launch {
            val alerts = koin.get<com.barberia.feature.news.domain.NewsAlertScheduler>()
            koin.get<ObserveCurrentUserUseCase>()().map { u ->
                newsPushTarget(u)?.let { u!!.uid to it }
            }.distinctUntilChanged().collect { t ->
                if (t == null) alerts.stop() else alerts.start(t.first, t.second)
            }
        }
        // PROX-2: al dueño, a las 10 p.m. el resumen de mañana (al cliente se le programa con sus citas).
        MainScope().launch {
            val night = koin.get<com.barberia.feature.booking.domain.repository.OwnerNightSummaryScheduler>()
            koin.get<ObserveCurrentUserUseCase>()().map(::ownerNightTarget).distinctUntilChanged().collect { t ->
                if (t == null) night.stop() else night.start(t)
            }
        }
    }

    /**
     * NET-1: sin red, entrar o reservar falla al instante con «Sin conexión» en vez de esperar. No aplica
     * contra el emulador por `adb reverse` (localhost): ahí el teléfono llega a Firebase aunque no tenga internet.
     */
    private fun watchNetwork() {
        if (BuildConfig.FIREBASE_EMULATOR_HOST == "localhost") return
        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        NetworkStatus.isOnline = {
            cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        }
    }
}
