package com.barberia.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.barberia.app.lock.AppLock
import com.barberia.app.lock.Biometrics
import com.barberia.app.lock.LockOfferDialog
import com.barberia.app.lock.LockScreen
import com.barberia.app.navigation.BarberiaNavHost
import com.barberia.app.theme.AppThemeViewModel
import com.barberia.core.designsystem.component.AppLockToggle
import com.barberia.core.designsystem.component.LocalAppLock
import com.barberia.core.designsystem.component.hideKeyboardOnTapOutside
import com.barberia.core.designsystem.theme.BarberPalette
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.feature.auth.domain.model.SessionState
import com.barberia.feature.auth.domain.repository.SessionRepository
import com.barberia.feature.booking.presentation.client.PendingShareCode
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.compose.koinViewModel

class MainActivity : FragmentActivity() {
    private val pendingShareCode: PendingShareCode by inject()
    private val appLock: AppLock by inject()
    private val sessions: SessionRepository by inject()
    private val quickSignIn: com.barberia.feature.auth.presentation.login.QuickSignIn by inject()
    private val starts = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleLink(intent)
        InstallReferrer.readOnce(this) { pendingShareCode.offer(it) } // R-12
        watchSessionForLock()
        setContent {
            // T1: colores de la barbería de quien entra (el último usado mientras se lee).
            val palette by koinViewModel<AppThemeViewModel>().palette.collectAsStateWithLifecycle()
            LaunchedEffect(palette) { systemBars(palette) }
            BarberTheme(palette) {
                // Surface raíz: fija el color de texto por defecto (onBackground) para todas las pantallas.
                Surface(modifier = Modifier.fillMaxSize().hideKeyboardOnTapOutside(), color = MaterialTheme.colorScheme.background) {
                    LockedApp { BarberiaNavHost() }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        appLock.onForeground()
        starts.intValue++ // si sigue bloqueada, vuelve a pedir la huella
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) appLock.onBackground()
    }

    /** BIO-1: el bloqueo sabe quién tiene sesión (cada perfil decide si se bloquea). */
    private fun watchSessionForLock() {
        lifecycleScope.launch {
            sessions.session
                .mapNotNull { s ->
                    when (s) {
                        is SessionState.SignedIn -> s.user.uid
                        SessionState.SignedOut -> ""
                        else -> null
                    }
                }
                .distinctUntilChanged()
                .collect { appLock.onUser(it.ifEmpty { null }) }
        }
        // BIO-2: con qué entró cada cuenta, para «Entrar con huella» después de cerrar sesión.
        lifecycleScope.launch {
            sessions.session.collect { s -> if (s is SessionState.SignedIn) quickSignIn.onUser(s.user) }
        }
    }

    /** BIO-1: la app debajo sigue viva (no pierde la pantalla); encima, el candado mientras esté bloqueada. */
    @Composable
    private fun LockedApp(content: @Composable () -> Unit) {
        val locked by appLock.locked.collectAsStateWithLifecycle()
        val enabled by appLock.enabled.collectAsStateWithLifecycle()
        val offer by appLock.offer.collectAsStateWithLifecycle()
        val available = Biometrics.available(this)
        val toggle = if (available) {
            AppLockToggle(enabled) { on ->
                if (on) {
                    Biometrics.authenticate(this, getString(R.string.lock_prompt_enable)) {
                        appLock.setEnabled(true)
                    }
                } else {
                    appLock.setEnabled(false)
                }
            }
        } else {
            null
        }
        val unlock = { Biometrics.authenticate(this, getString(R.string.lock_prompt_title)) { appLock.unlock() } }
        Box {
            // Bloqueada, lo de abajo tampoco se lee con TalkBack.
            Box(if (locked) Modifier.clearAndSetSemantics {} else Modifier) {
                CompositionLocalProvider(LocalAppLock provides toggle) { content() }
            }
            if (offer && available && !locked) {
                LockOfferDialog(
                    onAccept = {
                        Biometrics.authenticate(this@MainActivity, getString(R.string.lock_prompt_enable)) { appLock.setEnabled(true) }
                    },
                    onLater = appLock::declineOffer
                )
            }
            if (locked) {
                LaunchedEffect(starts.intValue) { if (available) unlock() else appLock.deviceCannotAuthenticate() }
                BackHandler { moveTaskToBack(true) } // atrás no mueve la app que está debajo del candado
                LockScreen(onUnlock = unlock)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLink(intent)
    }

    /** Q-R: `barberia://unirse?c=CODIGO` (desde unirse.html): el home del cliente se une a esa barbería. */
    private fun handleLink(intent: Intent?) {
        intent?.dataString?.let { pendingShareCode.offer(it) }
    }

    /** Iconos claros en temas oscuros y oscuros en el tema claro (Poste clásico). */
    private fun systemBars(palette: BarberPalette) {
        val style = if (palette.isDark) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}
