package com.barberia.feature.booking.presentation.owner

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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.feature.auth.domain.model.StaffRole
import com.barberia.feature.auth.domain.usecase.ObserveCurrentUserUseCase
import com.barberia.feature.booking.domain.usecase.GetShopLicenseUseCase
import com.barberia.feature.booking.domain.usecase.GetVendorContactUseCase
import com.barberia.feature.booking.presentation.R
import com.barberia.feature.license.domain.LicensePlan
import com.barberia.feature.license.domain.LicenseState
import com.barberia.feature.license.domain.PlanOffer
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
    /** LIC-3: WhatsApp del CEO; solo se pide cuando el aviso es urgente. */
    val contact: VendorContact? = null,
    /** PL-1: hoja "Planes y cómo pagar" abierta y el plan elegido para el mensaje de WhatsApp. */
    val showPlans: Boolean = false,
    val selected: PlanOffer? = null,
    /** PL-1: no se pudo leer (sin red); distinto de "el vendedor aún no publica nada". */
    val contactFailed: Boolean = false
) : UiState

sealed interface ShopLicenseIntent : UiIntent {
    data object OpenPlans : ShopLicenseIntent
    data object ClosePlans : ShopLicenseIntent
    data class Select(val offer: PlanOffer) : ShopLicenseIntent
}

sealed interface ShopLicenseEffect : UiEffect

/** Bloque 10: el dueño ve su plan, cuánto le queda y, si hace falta, el aviso para activarlo. */
class ShopLicenseViewModel(
    observeUser: ObserveCurrentUserUseCase,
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
            ShopLicenseIntent.OpenPlans -> {
                // 1 lectura, solo la primera vez que se abre (o si ya vino con el aviso).
                if (currentState.contact == null) {
                    when (val r = getContact()) {
                        is AppResult.Success -> setState { copy(contact = r.value, contactFailed = false) }
                        is AppResult.Failure -> setState { copy(contactFailed = true) }
                    }
                }
                setState {
                    copy(showPlans = true, selected = selected ?: PlanOffer.ALL.firstOrNull { it in contact?.prices.orEmpty() })
                }
            }

            ShopLicenseIntent.ClosePlans -> setState { copy(showPlans = false) }

            is ShopLicenseIntent.Select -> setState { copy(selected = intent.offer) }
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
    val status = state.status ?: return
    if (!always && urgentSlot != status.needsAttention) return
    val urgent = status.needsAttention
    // PL-1b: en Ajustes ([always]) ya estamos dentro de una hoja: los planes reemplazan la tarjeta ahí mismo.
    if (state.showPlans && always) {
        Column(modifier) {
            TextButton(onClick = { viewModel.onIntent(ShopLicenseIntent.ClosePlans) }) { Text(stringResource(R.string.plans_back)) }
            PlansContent(state, viewModel::onIntent)
        }
        return
    }
    if (state.showPlans) PlansSheet(state, viewModel::onIntent)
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
                state.contact?.let { contact -> ContactButton(contact) }
            }
            // PL-1: siempre a la mano: qué planes hay, cuánto cuestan y cómo pagarlos.
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { viewModel.onIntent(ShopLicenseIntent.OpenPlans) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text(stringResource(R.string.plans_open)) }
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

    LicenseState.Suspended -> stringResource(R.string.license_suspended)

    LicenseState.Missing -> stringResource(R.string.license_missing)
}

private fun LicensePlan?.nameRes(): Int = when (this) {
    LicensePlan.BASIC -> R.string.license_plan_basic
    LicensePlan.PRO -> R.string.license_plan_pro
    LicensePlan.TRIAL, null -> R.string.license_plan_trial
}

/** LIC-3: un toque abre WhatsApp con el CEO y un mensaje ya escrito. */
@Composable
private fun ContactButton(contact: VendorContact) {
    val context = LocalContext.current
    val message = stringResource(R.string.license_contact_message)
    Spacer(Modifier.height(12.dp))
    BarberButton(stringResource(R.string.license_contact_whatsapp, contact.name), {
        val open = Intent(Intent.ACTION_VIEW, contact.whatsappLink(message).toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(open) }
    })
}
