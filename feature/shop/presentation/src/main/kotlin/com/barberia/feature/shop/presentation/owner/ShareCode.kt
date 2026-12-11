package com.barberia.feature.shop.presentation.owner

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.common.AppResult
import com.barberia.core.designsystem.component.BarberButton
import com.barberia.core.designsystem.component.BarberFailureDialog
import com.barberia.core.designsystem.component.BarberNotice
import com.barberia.core.designsystem.tap.OutlinedButton
import com.barberia.core.designsystem.tap.TextButton
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.core.session.ObserveSessionUserUseCase
import com.barberia.core.session.StaffRole
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.usecase.EnsureShareCodeUseCase
import com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase
import com.barberia.feature.booking.domain.usecase.ShareCodes
import com.barberia.feature.booking.presentation.R
import com.barberia.feature.booking.presentation.common.copyLink
import com.barberia.feature.booking.presentation.common.messageRes
import com.barberia.feature.booking.presentation.common.posterBitmap
import com.barberia.feature.booking.presentation.common.qrBitmap
import com.barberia.feature.booking.presentation.common.shareQr
import com.barberia.feature.booking.presentation.common.shareWhatsApp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.koin.androidx.compose.koinViewModel

data class ShareCodeState(
    val code: String? = null,
    /** R-11: va en el cartel que el dueño imprime o sube a sus estados. */
    val shopName: String? = null,
    val failure: BookingFailure? = null
) : UiState

sealed interface ShareCodeIntent : UiIntent
sealed interface ShareCodeEffect : UiEffect

/** R7: el dueño ve (y si no existe, se crea) el código de su barbería. */
class ShareCodeViewModel(
    observeUser: ObserveSessionUserUseCase,
    private val ensure: EnsureShareCodeUseCase,
    private val getBarbershop: GetBarbershopUseCase
) : MviViewModel<ShareCodeState, ShareCodeIntent, ShareCodeEffect>(ShareCodeState()) {

    init {
        launchInScope {
            observeUser()
                // X1: solo con el correo verificado (las reglas lo exigen); reacciona cuando se verifica.
                .map { u -> u?.staffTenantId.takeIf { u?.staffRole == StaffRole.OWNER && u.emailVerified } }
                .distinctUntilChanged()
                .collect { tenantId ->
                    if (tenantId == null) return@collect
                    (getBarbershop(tenantId) as? AppResult.Success)?.value?.let { setState { copy(shopName = it.name) } }
                    when (val r = ensure(tenantId)) {
                        is AppResult.Success -> setState { copy(code = r.value, failure = null) }
                        is AppResult.Failure -> setState { copy(failure = r.error) }
                    }
                }
        }
    }

    override suspend fun handleIntent(intent: ShareCodeIntent) = Unit
}

@Composable
fun ShareCodeCard(modifier: Modifier = Modifier, compact: Boolean = false, viewModel: ShareCodeViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val code = state.code
    var expanded by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(!compact) }
    // Inicio nuevo: una línea con el código; el QR se abre al tocar.
    if (!expanded) {
        androidx.compose.material3.OutlinedCard(
            onClick = { expanded = true },
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.booking_share_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        code ?: "······",
                        style = MaterialTheme.typography.titleLarge,
                        letterSpacing = 5.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(stringResource(R.string.booking_share_open), color = MaterialTheme.colorScheme.primary)
            }
        }
        return
    }
    val qr = remember(code) { code?.let { qrBitmap(ShareCodes.link(it)) } }
    ShareOptions(state, qr, modifier)
}

/**
 * QR-1: el código siempre a la mano, arriba a la derecha del inicio. Al tocarlo se abre el QR grande con
 * las opciones para compartir (WhatsApp, cartel, copiar enlace).
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ShareCodeButton(modifier: Modifier = Modifier, viewModel: ShareCodeViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var open by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.material3.Surface(
        onClick = { open = true },
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Icon(
                com.barberia.core.designsystem.icon.BarberIcons.QrCode,
                contentDescription = stringResource(R.string.booking_share_qr_cd),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Text(
                state.code ?: "······",
                style = MaterialTheme.typography.titleSmall,
                letterSpacing = 2.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 6.dp)
            )
        }
    }
    if (open) {
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = { open = false },
            sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            val qr = remember(state.code) { state.code?.let { qrBitmap(ShareCodes.link(it)) } }
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) { ShareOptions(state, qr, Modifier) }
        }
    }
}

/**
 * R-11: lo que más funciona para que lleguen clientes: el QR grande (lo escanean con la cámara en el local),
 * mandarlo directo por WhatsApp y un cartel listo para imprimir o subir a estados.
 */
@Composable
private fun ShareOptions(state: ShareCodeState, qr: android.graphics.Bitmap?, modifier: Modifier) {
    val context = LocalContext.current
    val code = state.code
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(stringResource(R.string.booking_share_title), style = MaterialTheme.typography.titleMedium)
            qr?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = stringResource(R.string.booking_share_qr_cd),
                    modifier = Modifier.size(200.dp).clip(RoundedCornerShape(16.dp))
                )
            }
            Text(
                code ?: "······",
                style = MaterialTheme.typography.headlineLarge,
                letterSpacing = 6.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                stringResource(R.string.booking_share_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (code != null && qr != null) {
                val link = ShareCodes.link(code)
                val message = stringResource(R.string.booking_share_qr_text, code, link)
                val posterTitle = stringResource(R.string.booking_poster_title)
                val posterHint = stringResource(R.string.booking_poster_hint)
                BarberButton(stringResource(R.string.booking_share_whatsapp), { shareWhatsApp(context, message) })
                OutlinedButton(
                    onClick = {
                        val poster = posterBitmap(qr, state.shopName.orEmpty(), code, posterTitle, posterHint)
                        shareQr(context, poster, message)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) { Text(stringResource(R.string.booking_share_poster), style = MaterialTheme.typography.titleMedium) }
                TextButton(onClick = { copyLink(context, link) }) { Text(stringResource(R.string.booking_share_copy)) }
            }
            BarberFailureDialog(state.failure) { stringResource(it.messageRes()) } // NET-2
        }
    }
}
