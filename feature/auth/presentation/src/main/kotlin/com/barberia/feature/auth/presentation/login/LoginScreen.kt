package com.barberia.feature.auth.presentation.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.barberia.core.designsystem.component.BarberBrandMark
import com.barberia.core.designsystem.component.BarberButton
import com.barberia.core.designsystem.component.BarberErrorDialog
import com.barberia.core.designsystem.component.BarberTextField
import com.barberia.core.designsystem.tap.TextButton
import com.barberia.core.designsystem.theme.BarberTheme
import com.barberia.core.mvi.CollectEffects
import com.barberia.feature.auth.domain.model.FieldError
import com.barberia.feature.auth.presentation.R
import com.barberia.feature.auth.presentation.common.messageRes
import com.barberia.feature.auth.presentation.common.textFor
import com.barberia.feature.auth.presentation.google.GoogleSignInSection
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@Composable
fun LoginRoute(
    onOpenRegister: () -> Unit,
    buildLabel: String = "",
    viewModel: LoginViewModel = koinViewModel(),
    vault: PasswordVault = org.koin.compose.koinInject(),
    quickSignIn: QuickSignIn = org.koin.compose.koinInject(),
    google: com.barberia.feature.auth.presentation.google.GoogleSignInViewModel = koinViewModel(),
    googleSource: com.barberia.feature.auth.presentation.google.GoogleTokenSource = org.koin.compose.koinInject()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // BIO-2: la cuenta que puede entrar con huella (si la hay, no se abre además la hoja de Google).
    var quick by remember { androidx.compose.runtime.mutableStateOf(quickSignIn.account()) }
    var quickReset by remember { androidx.compose.runtime.mutableStateOf(false) }
    val onQuick: () -> Unit = {
        scope.launch {
            val q = quick ?: return@launch
            val secret = quickSignIn.unlock(context) ?: run {
                // Si se agregó otra huella al teléfono la llave ya no sirve: se quita el botón y se avisa.
                quick = quickSignIn.account()
                quickReset = quick == null
                return@launch
            }
            if (q.method == com.barberia.feature.auth.domain.model.SignInMethod.PASSWORD) {
                viewModel.onIntent(LoginIntent.CredentialPicked(q.email, secret))
            } else {
                google.onIntent(com.barberia.feature.auth.presentation.google.GoogleSignInIntent.Started)
                google.onIntent(
                    com.barberia.feature.auth.presentation.google.GoogleSignInIntent.Result(googleSource.requestSilent(context))
                )
            }
        }
    }
    // REM-2: al llegar, si hay una contraseña guardada en Google, Android la ofrece (con huella) y entra solo.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (state.password.isEmpty() && quick == null) {
            vault.pick(context)?.let { (email, password) ->
                viewModel.onIntent(LoginIntent.CredentialPicked(email, password))
            }
        }
    }
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            LoginEffect.OpenRegister -> onOpenRegister()

            LoginEffect.PasswordResetSent ->
                scope.launch { snackbar.showSnackbar(context.getString(R.string.auth_reset_sent)) }

            // La sesión ya cambió y esta pantalla se va: la hoja de Android va en la Activity, no aquí.
            is LoginEffect.OfferSavePassword -> {
                quickSignIn.rememberPassword(effect.email, effect.password) // BIO-2
                (context.findActivity() as? androidx.lifecycle.LifecycleOwner)
                    ?.lifecycleScope?.launch { vault.save(context, effect.email, effect.password) }
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        LoginScreen(state, viewModel::onIntent, { GoogleSignInSection(enabled = !state.isLoading) }, buildLabel, quick, onQuick, quickReset)
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).systemBarsPadding())
    }
}

/** [google]: la sección "Continuar con Google" (N6); vacía en previews. [quick]: «Entrar con huella» (BIO-2). */
@Composable
fun LoginScreen(
    state: LoginState,
    onIntent: (LoginIntent) -> Unit,
    google: @Composable () -> Unit = {},
    buildLabel: String = "",
    quick: QuickAccount? = null,
    onQuick: () -> Unit = {},
    /** BIO-2: la huella del teléfono cambió y ya no se puede entrar con ella. */
    quickReset: Boolean = false
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(24.dp))
        BarberBrandMark(poleHeight = 80.dp) // BR-4
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.auth_tagline),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(40.dp))
        if (quickReset) {
            com.barberia.core.designsystem.component.BarberNotice(
                stringResource(R.string.auth_quick_reset),
                Modifier.fillMaxWidth().padding(bottom = 20.dp)
            )
        }
        // BIO-2: con huella, de un toque (la cuenta de la última vez).
        quick?.let { q ->
            BarberButton(text = stringResource(R.string.auth_quick_sign_in), onClick = onQuick, isLoading = state.isLoading)
            Text(
                stringResource(R.string.auth_quick_account, q.email),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 20.dp)
            )
        }
        state.failure?.let {
            BarberErrorDialog(stringResource(it.messageRes()), { onIntent(LoginIntent.DismissFailure) })
        }
        // SES-1
        if (state.sessionExpired) {
            BarberErrorDialog(
                stringResource(R.string.auth_session_expired_body),
                { onIntent(LoginIntent.DismissSessionExpired) },
                title = stringResource(R.string.auth_session_expired_title)
            )
        }
        // BIO-2: con huella, solo el botón; correo, contraseña y Google quedan detrás de «Entrar con otra cuenta».
        var otherAccount by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
        if (quick == null || otherAccount) {
            BarberTextField(
                value = state.email,
                onValueChange = { onIntent(LoginIntent.EmailChanged(it)) },
                label = stringResource(R.string.auth_email),
                keyboardType = KeyboardType.Email,
                enabled = !state.isLoading,
                error = state.fieldErrors.textFor(FieldError.EMAIL_INVALID)
            )
            Spacer(Modifier.height(12.dp))
            BarberTextField(
                value = state.password,
                onValueChange = { onIntent(LoginIntent.PasswordChanged(it)) },
                label = stringResource(R.string.auth_password),
                isPassword = true,
                enabled = !state.isLoading,
                error = state.fieldErrors.textFor(FieldError.PASSWORD_EMPTY)
            )
            TextButton(
                onClick = { onIntent(LoginIntent.ForgotPassword) },
                enabled = !state.isSendingReset && !state.isLoading,
                modifier = Modifier.align(Alignment.End)
            ) {
                // NET-1: mientras se envía el correo se ve que está trabajando.
                if (state.isSendingReset) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                }
                Text(stringResource(if (state.isSendingReset) R.string.auth_reset_sending else R.string.auth_forgot_password))
            }
            // NET-1: el error sale en un modal en cuanto llega (antes era un aviso chico que pasaba desapercibido).
            Spacer(Modifier.height(12.dp))
            BarberButton(
                text = stringResource(R.string.auth_sign_in),
                onClick = { onIntent(LoginIntent.Submit) },
                isLoading = state.isLoading
            )
            google()
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { onIntent(LoginIntent.GoToRegister) }) {
                Text(stringResource(R.string.auth_no_account))
            }
        } else {
            TextButton(onClick = {
                otherAccount = true
                onIntent(LoginIntent.EmailChanged("")) // otra cuenta: sin el correo de la huella
            }, enabled = !state.isLoading) {
                Text(stringResource(R.string.auth_other_account))
            }
        }
        // R-13: versión y a qué Firebase apunta (emulador o producción).
        if (buildLabel.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            Text(
                buildLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Preview
@Composable
private fun LoginPreview() = BarberTheme {
    LoginScreen(LoginState(email = "ana@", fieldErrors = setOf(FieldError.EMAIL_INVALID)), onIntent = {})
}

private tailrec fun android.content.Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}
