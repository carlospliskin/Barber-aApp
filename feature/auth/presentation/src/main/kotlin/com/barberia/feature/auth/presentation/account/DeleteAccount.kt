package com.barberia.feature.auth.presentation.account

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.common.AppResult
import com.barberia.core.designsystem.component.BarberFailureDialog
import com.barberia.core.designsystem.component.BarberNotice
import com.barberia.core.designsystem.component.BarberNoticeCard
import com.barberia.core.designsystem.component.BarberTextField
import com.barberia.core.designsystem.component.BarberTopBar
import com.barberia.core.designsystem.component.Tone
import com.barberia.core.designsystem.tap.Button
import com.barberia.core.designsystem.tap.OutlinedButton
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.core.session.StaffRole
import com.barberia.feature.auth.domain.model.AuthFailure
import com.barberia.feature.auth.domain.model.FieldError
import com.barberia.feature.auth.domain.model.SignInMethod
import com.barberia.feature.auth.domain.usecase.DeleteAccountUseCase
import com.barberia.feature.auth.domain.usecase.ObserveCurrentUserUseCase
import com.barberia.feature.auth.domain.usecase.ReauthProof
import com.barberia.feature.auth.presentation.R
import com.barberia.feature.auth.presentation.common.messageRes
import com.barberia.feature.auth.presentation.common.splitValidation
import com.barberia.feature.auth.presentation.google.GoogleToken
import com.barberia.feature.auth.presentation.google.GoogleTokenSource
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

data class DeleteAccountState(
    val email: String = "",
    val isOwner: Boolean = false,
    /** N6: entró con Google: confirma con Google en vez de contraseña. */
    val usesGoogle: Boolean = false,
    val password: String = "",
    val understood: Boolean = false,
    val deleting: Boolean = false,
    val fieldErrors: Set<FieldError> = emptySet(),
    val failure: AuthFailure? = null
) : UiState {
    val canConfirm: Boolean get() = understood && !deleting
}

sealed interface DeleteAccountIntent : UiIntent {
    data class PasswordChanged(val value: String) : DeleteAccountIntent
    data object UnderstoodToggled : DeleteAccountIntent
    data object Confirm : DeleteAccountIntent

    /** N6: respuesta de Google al confirmar (la pide la pantalla). */
    data class GoogleConfirmed(val token: GoogleToken) : DeleteAccountIntent
}

sealed interface DeleteAccountEffect : UiEffect

/** A7: al terminar, la sesión se cierra sola y la navegación vuelve al login. */
class DeleteAccountViewModel(observeUser: ObserveCurrentUserUseCase, private val deleteAccount: DeleteAccountUseCase) :
    MviViewModel<DeleteAccountState, DeleteAccountIntent, DeleteAccountEffect>(DeleteAccountState()) {

    init {
        launchInScope {
            observeUser().collect { u ->
                if (u != null) {
                    setState {
                        copy(email = u.email, isOwner = u.staffRole == StaffRole.OWNER, usesGoogle = u.signInMethod == SignInMethod.GOOGLE)
                    }
                }
            }
        }
    }

    override suspend fun handleIntent(intent: DeleteAccountIntent) {
        when (intent) {
            is DeleteAccountIntent.PasswordChanged ->
                setState { copy(password = intent.value, fieldErrors = emptySet(), failure = null) }

            DeleteAccountIntent.UnderstoodToggled -> setState { copy(understood = !understood) }

            DeleteAccountIntent.Confirm -> confirm(ReauthProof.Password(currentState.password))

            is DeleteAccountIntent.GoogleConfirmed -> when (val t = intent.token) {
                is GoogleToken.Ok -> confirm(ReauthProof.Google(t.idToken))
                GoogleToken.Cancelled -> Unit
                GoogleToken.Unavailable -> setState { copy(failure = AuthFailure.GoogleUnavailable) }
            }
        }
    }

    private suspend fun confirm(proof: ReauthProof) {
        if (!currentState.canConfirm) return
        setState { copy(deleting = true, fieldErrors = emptySet(), failure = null) }
        val r = deleteAccount(proof)
        setState {
            when (r) {
                is AppResult.Success -> copy(deleting = false, password = "")

                is AppResult.Failure -> {
                    val (fields, general) = r.error.splitValidation()
                    copy(deleting = false, fieldErrors = fields, failure = general)
                }
            }
        }
    }
}

@Composable
fun DeleteAccountRoute(onBack: () -> Unit, viewModel: DeleteAccountViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val google: GoogleTokenSource = koinInject()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    DeleteAccountScreen(state, viewModel::onIntent, onBack, onConfirmWithGoogle = {
        scope.launch { viewModel.onIntent(DeleteAccountIntent.GoogleConfirmed(google.request(context))) }
    })
}

@Composable
fun DeleteAccountScreen(
    state: DeleteAccountState,
    onIntent: (DeleteAccountIntent) -> Unit,
    onBack: () -> Unit,
    onConfirmWithGoogle: () -> Unit = {}
) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        BarberTopBar(stringResource(R.string.delete_account_title), onBack = { if (!state.deleting) onBack() })
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Encabezado: ícono rojo, pregunta y correo
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(64.dp).clip(CircleShape).background(cs.errorContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, tint = cs.onErrorContainer, modifier = Modifier.size(32.dp))
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.delete_account_headline),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(state.email, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
                Text(
                    stringResource(R.string.delete_account_permanent),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.error,
                    textAlign = TextAlign.Center
                )
            }

            // Qué se borra
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        stringResource(R.string.delete_account_section),
                        style = MaterialTheme.typography.titleSmall,
                        color = cs.onSurfaceVariant
                    )
                    DeleteItem(Icons.Filled.Person, stringResource(R.string.delete_account_item_profile))
                    DeleteItem(Icons.Filled.Star, stringResource(R.string.delete_account_item_records))
                    DeleteItem(Icons.Filled.DateRange, stringResource(R.string.delete_account_appointments))
                }
            }

            if (state.isOwner) {
                BarberNoticeCard(tone = Tone.DANGER) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Filled.Warning, contentDescription = null, tint = cs.onErrorContainer)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stringResource(R.string.delete_account_owner_title), style = MaterialTheme.typography.titleSmall)
                            Text(stringResource(R.string.delete_account_owner_body), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            // Toda la caja se toca (no solo la casilla): más fácil y accesible.
            val border = if (state.understood) cs.error else cs.outlineVariant
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, border, RoundedCornerShape(14.dp))
                    .toggleable(
                        value = state.understood,
                        enabled = !state.deleting,
                        role = Role.Checkbox,
                        onValueChange = { onIntent(DeleteAccountIntent.UnderstoodToggled) }
                    )
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Checkbox(
                    checked = state.understood,
                    onCheckedChange = null,
                    colors = CheckboxDefaults.colors(checkedColor = cs.error, checkmarkColor = cs.onError)
                )
                Text(
                    stringResource(R.string.delete_account_understood),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
            }

            if (!state.usesGoogle) {
                BarberTextField(
                    state.password,
                    { onIntent(DeleteAccountIntent.PasswordChanged(it)) },
                    stringResource(R.string.delete_account_password),
                    isPassword = true,
                    enabled = !state.deleting,
                    error = state.fieldErrors.firstOrNull()?.let { stringResource(it.messageRes()) }
                )
            }
            BarberFailureDialog(state.failure) { f ->
                // NET-2
                // A7-d-b: si se llegó al límite del día, cuánto se alcanzó a borrar
                val erased = (f as? AuthFailure.DailyLimit)?.erased ?: 0
                if (erased > 0) {
                    androidx.compose.ui.res.pluralStringResource(R.plurals.auth_error_daily_limit_erased, erased, erased)
                } else {
                    stringResource(f.messageRes())
                }
            }

            Spacer(Modifier.height(4.dp))
            // Botón final en rojo lleno: es la única acción que no se puede deshacer.
            Button(
                onClick = { if (state.usesGoogle) onConfirmWithGoogle() else onIntent(DeleteAccountIntent.Confirm) },
                enabled = state.canConfirm,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = cs.onError),
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) {
                if (state.deleting) {
                    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = cs.onError)
                } else {
                    Text(
                        stringResource(if (state.usesGoogle) R.string.delete_account_confirm_google else R.string.delete_account_confirm),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
            if (state.deleting) {
                Text(
                    stringResource(R.string.delete_account_wait),
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }
            OutlinedButton(
                onClick = onBack,
                enabled = !state.deleting,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text(stringResource(R.string.delete_account_cancel), style = MaterialTheme.typography.titleMedium) }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun DeleteItem(icon: ImageVector, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}
