package com.barberia.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.app.navigation.BarberiaNavHost
import com.barberia.app.theme.AppThemeViewModel
import com.barberia.core.designsystem.theme.BarberPalette
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.feature.booking.presentation.client.PendingShareCode
import org.koin.android.ext.android.inject
import org.koin.androidx.compose.koinViewModel

class MainActivity : ComponentActivity() {
    private val pendingShareCode: PendingShareCode by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleLink(intent)
        InstallReferrer.readOnce(this) { pendingShareCode.offer(it) } // R-12
        setContent {
            // T1: colores de la barbería de quien entra (el último usado mientras se lee).
            val palette by koinViewModel<AppThemeViewModel>().palette.collectAsStateWithLifecycle()
            LaunchedEffect(palette) { systemBars(palette) }
            BarberTheme(palette) {
                // Surface raíz: fija el color de texto por defecto (onBackground) para todas las pantallas.
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    BarberiaNavHost()
                }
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
