package com.barberia.feature.vendor.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.barberia.core.designsystem.component.BarberTextField
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.feature.license.domain.VendorContact
import com.barberia.feature.vendor.domain.GetVendorContactUseCase
import com.barberia.feature.vendor.domain.SaveVendorContactUseCase
import com.barberia.feature.vendor.domain.VendorFailure
import org.koin.androidx.compose.koinViewModel

data class VendorContactState(
    val name: String = "",
    val whatsapp: String = "",
    val dirty: Boolean = false,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val failure: VendorFailure? = null
) : UiState

sealed interface VendorContactIntent : UiIntent {
    data class NameChanged(val text: String) : VendorContactIntent
    data class WhatsappChanged(val text: String) : VendorContactIntent
    data object Save : VendorContactIntent
}

sealed interface VendorContactEffect : UiEffect

/** LIC-3: el CEO pone su nombre y WhatsApp; los dueños lo ven en el aviso de licencia. */
class VendorContactViewModel(private val get: GetVendorContactUseCase, private val save: SaveVendorContactUseCase) :
    MviViewModel<VendorContactState, VendorContactIntent, VendorContactEffect>(VendorContactState()) {

    init {
        launchInScope {
            (get() as? AppResult.Success)?.value?.let { c -> setState { show(c) } }
        }
    }

    override suspend fun handleIntent(intent: VendorContactIntent) {
        when (intent) {
            is VendorContactIntent.NameChanged -> setState { copy(name = intent.text, dirty = true, saved = false, failure = null) }

            is VendorContactIntent.WhatsappChanged ->
                setState { copy(whatsapp = intent.text, dirty = true, saved = false, failure = null) }

            VendorContactIntent.Save -> {
                val s = currentState
                val contact = VendorContact(s.name, s.whatsapp)
                setState { copy(saving = true) }
                when (val r = save(contact)) {
                    is AppResult.Success -> {
                        val clean = contact.normalized()
                        setState { show(clean).copy(saving = false, dirty = false, saved = true) }
                    }

                    is AppResult.Failure -> setState { copy(saving = false, failure = r.error) }
                }
            }
        }
    }
}

private fun VendorContactState.show(c: VendorContact) = copy(name = c.name, whatsapp = c.whatsapp)

@Composable
fun VendorContactCard(modifier: Modifier = Modifier, viewModel: VendorContactViewModel = koinViewModel()) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.vendor_contact_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.vendor_contact_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            BarberTextField(s.name, {
                viewModel.onIntent(VendorContactIntent.NameChanged(it))
            }, stringResource(R.string.vendor_contact_name))
            BarberTextField(
                s.whatsapp,
                { viewModel.onIntent(VendorContactIntent.WhatsappChanged(it)) },
                stringResource(R.string.vendor_contact_whatsapp),
                keyboardType = KeyboardType.Phone
            )
            BarberFailureDialog(s.failure) { stringResource(it.messageRes()) } // NET-2
            if (s.saved) Text(stringResource(R.string.vendor_contact_saved), color = MaterialTheme.colorScheme.primary)
            BarberButton(
                stringResource(R.string.vendor_contact_save),
                { viewModel.onIntent(VendorContactIntent.Save) },
                enabled = s.dirty,
                isLoading = s.saving
            )
        }
    }
}
