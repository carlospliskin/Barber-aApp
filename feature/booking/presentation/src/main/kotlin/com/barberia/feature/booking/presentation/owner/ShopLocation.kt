package com.barberia.feature.booking.presentation.owner

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.barberia.core.common.AppResult
import com.barberia.core.designsystem.component.BarberButton
import com.barberia.core.designsystem.component.BarberTextField
import com.barberia.core.mvi.MviViewModel
import com.barberia.core.mvi.UiEffect
import com.barberia.core.mvi.UiIntent
import com.barberia.core.mvi.UiState
import com.barberia.feature.auth.domain.model.StaffRole
import com.barberia.feature.auth.domain.usecase.ObserveCurrentUserUseCase
import com.barberia.feature.booking.domain.model.BookingFailure
import com.barberia.feature.booking.domain.model.ShopLocation
import com.barberia.feature.booking.domain.usecase.ChangeShopLocationUseCase
import com.barberia.feature.booking.domain.usecase.GetBarbershopUseCase
import com.barberia.feature.booking.presentation.R
import com.barberia.feature.booking.presentation.common.messageRes
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.androidx.compose.koinViewModel

data class ShopLocationState(
    val tenantId: String? = null,
    /** El dueño ya cargó (si no es dueño, no se muestra nada). */
    val loaded: Boolean = false,
    val current: ShopLocation? = null,
    val address: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val failure: BookingFailure? = null
) : UiState {
    val draft: ShopLocation get() = ShopLocation(address.trim(), lat, lng)
    val dirty: Boolean get() = loaded && draft != current && !(current == null && address.isBlank() && lat == null)
}

sealed interface ShopLocationIntent : UiIntent {
    data class AddressChanged(val text: String) : ShopLocationIntent

    /** «Usar mi ubicación»: el punto del teléfono y, si Android la encontró, una dirección sugerida. */
    data class GotPosition(val lat: Double, val lng: Double, val suggestedAddress: String?) : ShopLocationIntent
    data object ClearPosition : ShopLocationIntent
    data object Save : ShopLocationIntent
}

sealed interface ShopLocationEffect : UiEffect

/** LOC-1: el dueño dice dónde está su barbería para que el cliente abra «Cómo llegar». */
class ShopLocationViewModel(
    observeUser: ObserveCurrentUserUseCase,
    private val getShop: GetBarbershopUseCase,
    private val change: ChangeShopLocationUseCase
) : MviViewModel<ShopLocationState, ShopLocationIntent, ShopLocationEffect>(ShopLocationState()) {

    init {
        launchInScope {
            observeUser()
                .map { u -> u?.staffTenantId.takeIf { u?.staffRole == StaffRole.OWNER } }
                .distinctUntilChanged()
                .collect { tenantId ->
                    if (tenantId == null) return@collect setState { ShopLocationState() }
                    when (val r = getShop(tenantId)) {
                        is AppResult.Success -> {
                            val l = r.value?.location
                            setState {
                                copy(
                                    tenantId = tenantId,
                                    loaded = true,
                                    current = l,
                                    address = l?.address ?: "",
                                    lat = l?.lat,
                                    lng = l?.lng
                                )
                            }
                        }

                        is AppResult.Failure -> setState { copy(tenantId = tenantId, failure = r.error) }
                    }
                }
        }
    }

    override suspend fun handleIntent(intent: ShopLocationIntent) {
        when (intent) {
            is ShopLocationIntent.AddressChanged -> edit { copy(address = intent.text.take(ShopLocation.MAX_ADDRESS)) }

            is ShopLocationIntent.GotPosition -> edit {
                copy(
                    lat = intent.lat,
                    lng = intent.lng,
                    // No pisa lo que el dueño ya escribió.
                    address = address.ifBlank { intent.suggestedAddress?.take(ShopLocation.MAX_ADDRESS) ?: "" }
                )
            }

            ShopLocationIntent.ClearPosition -> edit { copy(lat = null, lng = null) }

            ShopLocationIntent.Save -> save()
        }
    }

    private fun edit(f: ShopLocationState.() -> ShopLocationState) = setState { f().copy(saved = false, failure = null) }

    private suspend fun save() {
        val tenantId = currentState.tenantId ?: return
        val wanted = currentState.draft
        setState { copy(saving = true, failure = null) }
        when (val r = change(tenantId, wanted)) {
            is AppResult.Success -> setState { copy(current = wanted, address = wanted.address, saving = false, saved = true) }
            is AppResult.Failure -> setState { copy(saving = false, failure = r.error) }
        }
    }
}

@Composable
fun ShopLocationCard(modifier: Modifier = Modifier, viewModel: ShopLocationViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (!state.loaded) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var locating by remember { mutableStateOf(false) }
    var noFix by remember { mutableStateOf(false) }

    fun locate() {
        locating = true
        noFix = false
        scope.launch {
            val fix = currentPosition(context)
            locating = false
            if (fix == null) {
                noFix = true
            } else {
                viewModel.onIntent(ShopLocationIntent.GotPosition(fix.first, fix.second, addressOf(context, fix.first, fix.second)))
            }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) locate() else noFix = true
    }

    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.location_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.location_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
            BarberTextField(
                state.address,
                { viewModel.onIntent(ShopLocationIntent.AddressChanged(it)) },
                stringResource(R.string.location_address_label),
                error = state.failure?.let { stringResource(it.messageRes()) }
            )
            OutlinedButton(
                onClick = {
                    if (hasLocationPermission(context)) {
                        locate()
                    } else {
                        permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    }
                },
                enabled = !locating,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.LocationOn, contentDescription = null)
                Text(
                    stringResource(if (locating) R.string.location_locating else R.string.location_use_mine),
                    Modifier.padding(start = 8.dp)
                )
            }
            if (noFix) Text(stringResource(R.string.location_no_fix), color = MaterialTheme.colorScheme.error)
            if (state.lat != null && state.lng != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.location_pinned),
                        Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = { openDirections(context, state.draft) }) { Text(stringResource(R.string.location_preview)) }
                    TextButton(onClick = { viewModel.onIntent(ShopLocationIntent.ClearPosition) }) {
                        Text(stringResource(R.string.location_clear_pin))
                    }
                }
            }
            if (state.dirty) {
                BarberButton(stringResource(R.string.location_save), {
                    viewModel.onIntent(ShopLocationIntent.Save)
                }, isLoading = state.saving)
            } else if (state.saved) {
                Text(stringResource(R.string.location_saved), color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/** LOC-1: abre Google Maps (o el navegador) con la ruta a la barbería. Sin llave de mapas. */
fun openDirections(context: Context, location: ShopLocation) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(location.directionsUrl())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

private fun hasLocationPermission(context: Context): Boolean =
    listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

/** Un punto actual del teléfono (GPS o red); null si no hay señal en 15 s o el usuario lo tiene apagado. */
@SuppressLint("MissingPermission")
private suspend fun currentPosition(context: Context): Pair<Double, Double>? {
    if (!hasLocationPermission(context)) return null
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val provider = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        .firstOrNull { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) } ?: return null
    val fix = withTimeoutOrNull(15_000) {
        suspendCancellableCoroutine { cont ->
            val signal = androidx.core.os.CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            LocationManagerCompat.getCurrentLocation(lm, provider, signal, ContextCompat.getMainExecutor(context)) { cont.resume(it) }
        }
    } ?: runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
    return fix?.let { it.latitude to it.longitude }
}

/** Dirección sugerida con el Geocoder de Android (gratis, sin llave); null si no la encuentra. */
private suspend fun addressOf(context: Context, lat: Double, lng: Double): String? {
    if (!Geocoder.isPresent()) return null
    val geocoder = Geocoder(context, Locale.getDefault())
    return withTimeoutOrNull(8_000) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                geocoder.getFromLocation(
                    lat,
                    lng,
                    1,
                    object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<android.location.Address>) {
                            if (cont.isActive) cont.resume(addresses.firstOrNull()?.getAddressLine(0))
                        }

                        override fun onError(errorMessage: String?) {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                )
            }
        } else {
            withContext(Dispatchers.IO) {
                @Suppress("DEPRECATION")
                runCatching { geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()?.getAddressLine(0) }.getOrNull()
            }
        }
    }
}
