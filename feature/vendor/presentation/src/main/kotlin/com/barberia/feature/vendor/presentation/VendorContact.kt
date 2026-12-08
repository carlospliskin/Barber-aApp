package com.barberia.feature.vendor.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import com.barberia.core.designsystem.component.BarberTextField
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.feature.license.domain.LicensePlan
import com.barberia.feature.license.domain.LicenseTerm
import com.barberia.feature.license.domain.PlanOffer
import com.barberia.feature.license.domain.VendorContact
import com.barberia.feature.vendor.domain.GetVendorContactUseCase
import com.barberia.feature.vendor.domain.SaveVendorContactUseCase
import com.barberia.feature.vendor.domain.VendorFailure
import org.koin.androidx.compose.koinViewModel

data class VendorContactState(
    val name: String = "",
    val whatsapp: String = "",
    /** PL-1: datos para que el dueño transfiera y precios (texto tal cual se escribe; vacío = sin precio). */
    val bank: String = "",
    val holder: String = "",
    val clabe: String = "",
    val prices: Map<PlanOffer, String> = emptyMap(),
    val dirty: Boolean = false,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val failure: VendorFailure? = null
) : UiState

sealed interface VendorContactIntent : UiIntent {
    data class NameChanged(val text: String) : VendorContactIntent
    data class WhatsappChanged(val text: String) : VendorContactIntent
    data class BankChanged(val text: String) : VendorContactIntent
    data class HolderChanged(val text: String) : VendorContactIntent
    data class ClabeChanged(val text: String) : VendorContactIntent
    data class PriceChanged(val offer: PlanOffer, val text: String) : VendorContactIntent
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

            is VendorContactIntent.BankChanged -> setState { copy(bank = intent.text, dirty = true, saved = false, failure = null) }

            is VendorContactIntent.HolderChanged -> setState { copy(holder = intent.text, dirty = true, saved = false, failure = null) }

            is VendorContactIntent.ClabeChanged -> setState { copy(clabe = intent.text, dirty = true, saved = false, failure = null) }

            is VendorContactIntent.PriceChanged ->
                setState { copy(prices = prices + (intent.offer to intent.text), dirty = true, saved = false, failure = null) }

            VendorContactIntent.Save -> {
                val s = currentState
                val prices = s.prices.mapNotNull { (k, v) ->
                    val digits = v.filter { it.isDigit() }
                    if (digits.isEmpty()) null else k to (digits.toIntOrNull() ?: -1)
                }.toMap()
                val contact = VendorContact(s.name, s.whatsapp, s.bank, s.holder, s.clabe, prices)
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

private fun VendorContactState.show(c: VendorContact) = copy(
    name = c.name,
    whatsapp = c.whatsapp,
    bank = c.bank,
    holder = c.holder,
    clabe = c.clabe,
    prices = c.prices.mapValues { it.value.toString() }
)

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
            // PL-1: a dónde transfieren y cuánto cuesta cada plan (lo ve el dueño en "Tu plan").
            Text(
                stringResource(R.string.vendor_pay_title),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 8.dp)
            )
            BarberTextField(s.bank, { viewModel.onIntent(VendorContactIntent.BankChanged(it)) }, stringResource(R.string.vendor_pay_bank))
            BarberTextField(s.holder, {
                viewModel.onIntent(VendorContactIntent.HolderChanged(it))
            }, stringResource(R.string.vendor_pay_holder))
            BarberTextField(
                s.clabe,
                { viewModel.onIntent(VendorContactIntent.ClabeChanged(it)) },
                stringResource(R.string.vendor_pay_clabe),
                keyboardType = KeyboardType.Number
            )
            Text(
                stringResource(R.string.vendor_prices_title),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 8.dp)
            )
            PlanOffer.ALL.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { offer ->
                        BarberTextField(
                            s.prices[offer].orEmpty(),
                            { viewModel.onIntent(VendorContactIntent.PriceChanged(offer, it)) },
                            stringResource(offer.labelRes()),
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            s.failure?.let { Text(stringResource(it.messageRes()), color = MaterialTheme.colorScheme.tertiary) }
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

private fun PlanOffer.labelRes() = when (plan to term) {
    LicensePlan.BASIC to LicenseTerm.YEAR -> R.string.vendor_price_basic_year
    LicensePlan.BASIC to LicenseTerm.LIFETIME -> R.string.vendor_price_basic_life
    LicensePlan.PRO to LicenseTerm.YEAR -> R.string.vendor_price_pro_year
    else -> R.string.vendor_price_pro_life
}
