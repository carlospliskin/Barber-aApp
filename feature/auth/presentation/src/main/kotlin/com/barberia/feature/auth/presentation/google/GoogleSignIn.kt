package com.barberia.feature.auth.presentation.google

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.common.AppResult
import com.barberia.core.designsystem.component.BarberFailureDialog
import com.barberia.core.designsystem.component.BarberNotice
import com.barberia.core.designsystem.tap.OutlinedButton
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.feature.auth.domain.model.AuthFailure
import com.barberia.feature.auth.domain.usecase.SignInWithGoogleUseCase
import com.barberia.feature.auth.presentation.R
import com.barberia.feature.auth.presentation.common.messageRes
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

data class GoogleSignInState(val loading: Boolean = false, val failure: AuthFailure? = null) : UiState

sealed interface GoogleSignInIntent : UiIntent {
    data object Started : GoogleSignInIntent
    data class Result(val token: GoogleToken) : GoogleSignInIntent
}

sealed interface GoogleSignInEffect : UiEffect

/** N6: entrar o registrarse con Google. Si es la primera vez, la sesión lleva a "Completa tu registro". */
class GoogleSignInViewModel(private val signIn: SignInWithGoogleUseCase) :
    MviViewModel<GoogleSignInState, GoogleSignInIntent, GoogleSignInEffect>(GoogleSignInState()) {

    override suspend fun handleIntent(intent: GoogleSignInIntent) = when (intent) {
        GoogleSignInIntent.Started -> setState { copy(loading = true, failure = null) }
        is GoogleSignInIntent.Result -> onResult(intent.token)
    }

    private suspend fun onResult(token: GoogleToken) {
        when (token) {
            GoogleToken.Cancelled -> setState { copy(loading = false, failure = null) }

            GoogleToken.Unavailable -> setState { copy(loading = false, failure = AuthFailure.GoogleUnavailable) }

            is GoogleToken.Ok -> {
                setState { copy(loading = true, failure = null) }
                val r = signIn(token.idToken)
                setState { copy(loading = false, failure = (r as? AppResult.Failure)?.error) }
            }
        }
    }
}

/** "o" entre el correo y Google, y el botón con su error debajo. */
@Composable
fun GoogleSignInSection(modifier: Modifier = Modifier, enabled: Boolean = true, viewModel: GoogleSignInViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val source: GoogleTokenSource = koinInject()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Column(modifier.fillMaxWidth().padding(top = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HorizontalDivider(Modifier.weight(1f))
            Text(
                stringResource(R.string.auth_or),
                Modifier.padding(horizontal = 12.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider(Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        GoogleButton(
            loading = state.loading,
            enabled = enabled,
            onClick = {
                viewModel.onIntent(GoogleSignInIntent.Started)
                scope.launch { viewModel.onIntent(GoogleSignInIntent.Result(source.request(context))) }
            }
        )
        BarberFailureDialog(state.failure) { stringResource(it.messageRes()) } // NET-2
    }
}

/**
 * Botón según los lineamientos de marca de Google (Sign in with Google, Android): "G" de 4 colores sin cambios,
 * Roboto Medium 14 sp, relleno blanco con borde #747775 en temas claros y #131314 con borde #8E918F en oscuros.
 */
@Composable
fun GoogleButton(onClick: () -> Unit, modifier: Modifier = Modifier, loading: Boolean = false, enabled: Boolean = true) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val container = if (dark) Color(0xFF131314) else Color.White
    val content = if (dark) Color(0xFFE3E3E3) else Color(0xFF1F1F1F)
    val stroke = if (dark) Color(0xFF8E918F) else Color(0xFF747775)
    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.fillMaxWidth().height(52.dp),
        border = BorderStroke(1.dp, stroke),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = container,
            contentColor = content,
            disabledContainerColor = container,
            disabledContentColor = content.copy(alpha = 0.38f)
        ),
        contentPadding = PaddingValues(horizontal = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = content)
            } else {
                Image(painterResource(R.drawable.ic_google_g), contentDescription = null, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(
                stringResource(R.string.auth_continue_google),
                style = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp)
            )
        }
    }
}
