package com.barberia.feature.shop.presentation.owner

import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.common.AppResult
import com.barberia.core.designsystem.component.BarberButton
import com.barberia.core.designsystem.tap.OutlinedButton
import com.barberia.core.mvi.CollectEffects
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.StaffRole
import com.barberia.feature.booking.domain.usecase.GetShopLicenseUseCase
import com.barberia.feature.booking.domain.usecase.GetVendorContactUseCase
import com.barberia.feature.booking.presentation.R
import com.barberia.feature.license.domain.LicensePlan
import com.barberia.feature.license.domain.LicenseState
import com.barberia.feature.license.domain.ShopLicense
import com.barberia.feature.license.domain.VendorContact
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import org.koin.androidx.compose.koinViewModel

/** [status] null = no se muestra (no es el dueño o no se pudo leer: no se asusta a nadie sin red). */
data class ShopLicenseState(
    val license: ShopLicense? = null,
    val status: LicenseState? = null,
    /** LIC-3: WhatsApp del CEO; se pide con el aviso urgente o al tocar "Hablar con soporte". */
    val contact: VendorContact? = null,
    /** PLN-2: no se pudo leer (sin red) o el proveedor aún no publica su contacto. */
    val contactFailed: Boolean = false,
    /** SOP-1: el CEO todavía no publica su WhatsApp (`config/vendor`): no es la conexión. */
    val contactMissing: Boolean = false
) : UiState

sealed interface ShopLicenseIntent : UiIntent {
    data object ContactSupport : ShopLicenseIntent
}

sealed interface ShopLicenseEffect : UiEffect {
    data class OpenSupport(val contact: VendorContact) : ShopLicenseEffect
}

/**
 * Bloque 10: el dueño ve su plan, cuánto le queda y un botón para hablar con soporte.
 * PLN-2: sin precios, sin CLABE y sin "cómo pagar": la app no lleva a pagar por fuera (Google Play pediría su cobro).
 */
class ShopLicenseViewModel(
    observeUser: ObserveSessionUserUseCase,
    private val getLicense: GetShopLicenseUseCase,
    private val getContact: GetVendorContactUseCase
) : MviViewModel<ShopLicenseState, ShopLicenseIntent, ShopLicenseEffect>(ShopLicenseState()) {

    init {
        launchInScope {
            observeUser()
                .map { u -> u?.staffTenantId.takeIf { u?.staffRole == StaffRole.OWNER } }
                .distinctUntilChanged()
                .filterNotNull()
                .collect { tenantId ->
                    // 1 lectura al abrir el inicio del dueño
                    when (val r = getLicense(tenantId)) {
                        is AppResult.Success -> {
                            setState { copy(license = r.value.license, status = r.value.state) }
                            if (r.value.state.needsAttention) {
                                (getContact() as? AppResult.Success)?.value?.let { setState { copy(contact = it) } }
                            }
                        }

                        is AppResult.Failure -> setState { ShopLicenseState() }
                    }
                }
        }
    }

    override suspend fun handleIntent(intent: ShopLicenseIntent) {
        when (intent) {
            ShopLicenseIntent.ContactSupport -> {
                // 1 lectura, solo si no vino ya con el aviso urgente.
                // SOP-2: sin contacto publicado (o sin poder leerlo) va al WhatsApp de soporte de siempre.
                val contact = currentState.contact ?: when (val r = getContact()) {
                    is AppResult.Success -> r.value?.takeIf { it.isValid } ?: VendorContact.SUPPORT
                    is AppResult.Failure -> VendorContact.SUPPORT
                }
                setState { copy(contact = contact, contactFailed = false, contactMissing = false) }
                sendEffect(ShopLicenseEffect.OpenSupport(contact))
            }
        }
    }
}

private val DATE = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es-MX"))

/**
 * Bloque 10: tarjeta "Tu plan". Va en dos lugares y nunca se repite: [urgentSlot] = arriba del inicio, solo si la prueba
 * o el plan están por terminar o ya no reciben reservas; si no, en "Ajustes de la barbería" cuando todo está bien.
 */
@Composable
fun ShopLicenseCard(
    modifier: Modifier = Modifier,
    urgentSlot: Boolean = false,
    always: Boolean = false,
    viewModel: ShopLicenseViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val message = stringResource(R.string.license_contact_message)
    CollectEffects(viewModel.effects) { effect -> openSupport(context, effect, message) }
    val status = state.status ?: return
    if (!always && urgentSlot != status.needsAttention) return
    val urgent = status.needsAttention
    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (urgent) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (urgent) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                stringResource(R.string.license_title),
                style = MaterialTheme.typography.titleMedium,
                color = if (urgent) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(4.dp))
            Text(status.headline(state.license), style = MaterialTheme.typography.bodyLarge)
            state.license?.let {
                Text(stringResource(R.string.license_barbers, it.maxBarbers), style = MaterialTheme.typography.bodySmall)
            }
            if (urgent) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(if (status.allowsBooking) R.string.license_renew_soon else R.string.license_blocked),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            // PLN-2: un solo botón neutro. Nada de precios ni de cómo pagar dentro de la app.
            Spacer(Modifier.height(12.dp))
            val onSupport = { viewModel.onIntent(ShopLicenseIntent.ContactSupport) }
            if (urgent) {
                BarberButton(stringResource(R.string.license_support), onSupport, Modifier.fillMaxWidth())
            } else {
                OutlinedButton(onClick = onSupport, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                    Text(stringResource(R.string.license_support))
                }
            }
            if (state.contactFailed || state.contactMissing) {
                Text(
                    stringResource(if (state.contactMissing) R.string.license_support_missing else R.string.license_support_failed),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}

@Composable
internal fun LicenseState.headline(license: ShopLicense?): String = when (this) {
    is LicenseState.Trial -> pluralStringResource(R.plurals.license_trial_days, daysLeft, daysLeft)

    is LicenseState.Active -> {
        val plan = stringResource(license?.plan.nameRes())
        val expires = license?.expiresAt
        if (expires == null) {
            stringResource(R.string.license_lifetime, plan)
        } else {
            stringResource(R.string.license_until, plan, DATE.format(expires.atZone(ZoneId.systemDefault())))
        }
    }

    LicenseState.TrialEnded -> stringResource(R.string.license_trial_ended)

    LicenseState.Expired -> stringResource(R.string.license_expired)

    is LicenseState.Grace -> pluralStringResource(R.plurals.license_grace, daysLeft, daysLeft)

    // PLN-4

    LicenseState.Suspended -> stringResource(R.string.license_suspended)

    LicenseState.Missing -> stringResource(R.string.license_missing)
}

private fun LicensePlan?.nameRes(): Int = when (this) {
    LicensePlan.BASIC -> R.string.license_plan_basic
    LicensePlan.PRO -> R.string.license_plan_pro
    LicensePlan.TEAM -> R.string.license_plan_team
    LicensePlan.TRIAL, null -> R.string.license_plan_trial
}

/** LIC-3 / SOP-2: abre el chat de WhatsApp de soporte (la app de WhatsApp si está instalada). */
internal fun openSupport(context: android.content.Context, effect: ShopLicenseEffect, message: String) {
    when (effect) {
        is ShopLicenseEffect.OpenSupport -> {
            val open = Intent(Intent.ACTION_VIEW, effect.contact.whatsappLink(message).toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(open) }
        }
    }
}
