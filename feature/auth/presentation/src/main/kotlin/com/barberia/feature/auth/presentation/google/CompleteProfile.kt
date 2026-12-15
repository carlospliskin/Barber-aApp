package com.barberia.feature.auth.presentation.google

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.common.AppResult
import com.barberia.core.designsystem.component.BarberButton
import com.barberia.core.designsystem.component.BarberFailureDialog
import com.barberia.core.designsystem.component.BarberNotice
import com.barberia.core.designsystem.component.BarberSegmented
import com.barberia.core.designsystem.component.BarberTextField
import com.barberia.core.designsystem.tap.TextButton
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.feature.auth.domain.model.AuthFailure
import com.barberia.feature.auth.domain.model.FieldError
import com.barberia.feature.auth.domain.repository.ProfileCompletion
import com.barberia.feature.auth.domain.usecase.CompleteProfileUseCase
import com.barberia.feature.auth.domain.usecase.ObservePendingProfileUseCase
import com.barberia.feature.auth.domain.usecase.SignOutUseCase
import com.barberia.feature.auth.presentation.R
import com.barberia.feature.auth.presentation.common.messageRes
import com.barberia.feature.auth.presentation.common.splitValidation
import com.barberia.feature.auth.presentation.common.textFor
import org.koin.androidx.compose.koinViewModel

data class CompleteProfileState(
    val email: String = "",
    val isOwner: Boolean = false,
    val name: String = "",
    val businessName: String = "",
    val phone: String = "",
    val referralCode: String = "",
    /** TERMS-1 */
    val acceptedTerms: Boolean = false,
    val saving: Boolean = false,
    val fieldErrors: Set<FieldError> = emptySet(),
    val failure: AuthFailure? = null
) : UiState

sealed interface CompleteProfileIntent : UiIntent {
    data class OwnerSelected(val owner: Boolean) : CompleteProfileIntent
    data class NameChanged(val value: String) : CompleteProfileIntent
    data class BusinessNameChanged(val value: String) : CompleteProfileIntent
    data class PhoneChanged(val value: String) : CompleteProfileIntent

    /** REF-1 */
    data class ReferralCodeChanged(val value: String) : CompleteProfileIntent

    /** TERMS-1: el dueño acepta términos y aviso de privacidad. */
    data class TermsChanged(val accepted: Boolean) : CompleteProfileIntent
    data object Submit : CompleteProfileIntent
    data object Cancel : CompleteProfileIntent
}

sealed interface CompleteProfileEffect : UiEffect

/** N6: primera vez con Google: elige cliente o barbería (el correo ya viene verificado). */
class CompleteProfileViewModel(
    pending: ObservePendingProfileUseCase,
    private val complete: CompleteProfileUseCase,
    private val signOut: SignOutUseCase
) : MviViewModel<CompleteProfileState, CompleteProfileIntent, CompleteProfileEffect>(CompleteProfileState()) {

    init {
        launchInScope {
            pending().collect { p ->
                if (p != null) setState { copy(email = p.email, name = name.ifBlank { p.suggestedName }) }
            }
        }
    }

    override suspend fun handleIntent(intent: CompleteProfileIntent) {
        when (intent) {
            is CompleteProfileIntent.OwnerSelected -> setState { copy(isOwner = intent.owner, fieldErrors = emptySet(), failure = null) }

            is CompleteProfileIntent.NameChanged -> setState {
                copy(
                    name = intent.value,
                    fieldErrors =
                        fieldErrors - FieldError.NAME_REQUIRED
                )
            }

            is CompleteProfileIntent.BusinessNameChanged ->
                setState { copy(businessName = intent.value, fieldErrors = fieldErrors - FieldError.BUSINESS_NAME_REQUIRED) }

            is CompleteProfileIntent.PhoneChanged -> setState {
                copy(
                    phone = com.barberia.core.common.PhoneInput.clean(intent.value),
                    fieldErrors =
                        fieldErrors - FieldError.PHONE_INVALID
                )
            }

            is CompleteProfileIntent.ReferralCodeChanged ->
                setState { copy(referralCode = intent.value, fieldErrors = fieldErrors - FieldError.REFERRAL_CODE_INVALID, failure = null) }

            is CompleteProfileIntent.TermsChanged ->
                setState {
                    copy(acceptedTerms = intent.accepted, fieldErrors = fieldErrors - FieldError.TERMS_NOT_ACCEPTED, failure = null)
                }

            CompleteProfileIntent.Submit -> submit()

            CompleteProfileIntent.Cancel -> signOut()
        }
    }

    private suspend fun submit() {
        val s = currentState
        if (s.saving) return
        setState { copy(saving = true, fieldErrors = emptySet(), failure = null) }
        val completion = if (s.isOwner) {
            ProfileCompletion.Owner(s.name, s.businessName, s.phone.ifBlank { null }, s.referralCode, acceptedTerms = s.acceptedTerms)
        } else {
            ProfileCompletion.Client(s.name, s.phone)
        }
        val r = complete(completion)
        setState {
            when (r) {
                // La sesión cambia sola a SignedIn y la navegación lleva al inicio.
                is AppResult.Success -> copy(saving = false)

                is AppResult.Failure -> {
                    val (fields, general) = r.error.splitValidation()
                    copy(saving = false, fieldErrors = fields, failure = general)
                }
            }
        }
    }
}

@Composable
fun CompleteProfileRoute(viewModel: CompleteProfileViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CompleteProfileScreen(state, viewModel::onIntent)
}

@Composable
fun CompleteProfileScreen(state: CompleteProfileState, onIntent: (CompleteProfileIntent) -> Unit) {
    val enabled = !state.saving
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp)) {
        Text(stringResource(R.string.auth_complete_title), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.auth_complete_hint, state.email), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        // DS-2 «Segmento»
        BarberSegmented(
            options = listOf(false, true),
            selected = state.isOwner,
            onSelect = { onIntent(CompleteProfileIntent.OwnerSelected(it)) },
            label = { owner -> stringResource(if (owner) R.string.auth_type_owner else R.string.auth_type_client) },
            enabled = enabled
        )
        Spacer(Modifier.height(20.dp))
        BarberTextField(
            state.name,
            { onIntent(CompleteProfileIntent.NameChanged(it)) },
            stringResource(R.string.auth_name),
            enabled = enabled,
            error = state.fieldErrors.textFor(FieldError.NAME_REQUIRED)
        )
        if (state.isOwner) {
            Spacer(Modifier.height(12.dp))
            BarberTextField(
                state.businessName,
                { onIntent(CompleteProfileIntent.BusinessNameChanged(it)) },
                stringResource(R.string.auth_business_name),
                enabled = enabled,
                error = state.fieldErrors.textFor(FieldError.BUSINESS_NAME_REQUIRED)
            )
            Spacer(Modifier.height(12.dp))
            BarberTextField(
                state.referralCode,
                { onIntent(CompleteProfileIntent.ReferralCodeChanged(it)) },
                stringResource(R.string.auth_referral_code),
                enabled = enabled,
                error = state.fieldErrors.textFor(FieldError.REFERRAL_CODE_INVALID)
            )
        }
        Spacer(Modifier.height(12.dp))
        BarberTextField(
            state.phone,
            { onIntent(CompleteProfileIntent.PhoneChanged(it)) },
            stringResource(if (state.isOwner) R.string.auth_phone_optional else R.string.auth_phone),
            keyboardType = KeyboardType.Phone,
            enabled = enabled,
            error = state.fieldErrors.textFor(FieldError.PHONE_INVALID)
        )
        if (state.isOwner) {
            Spacer(Modifier.height(12.dp))
            com.barberia.feature.auth.presentation.common.TermsCheckbox(
                state.acceptedTerms,
                { onIntent(CompleteProfileIntent.TermsChanged(it)) },
                state.fieldErrors.textFor(FieldError.TERMS_NOT_ACCEPTED),
                enabled
            )
        }
        BarberFailureDialog(state.failure) { stringResource(it.messageRes()) } // NET-2
        Spacer(Modifier.height(24.dp))
        BarberButton(stringResource(R.string.auth_complete_submit), { onIntent(CompleteProfileIntent.Submit) }, isLoading = state.saving)
        TextButton(onClick = { onIntent(CompleteProfileIntent.Cancel) }, enabled = enabled) {
            Text(stringResource(R.string.auth_complete_cancel))
        }
    }
}
