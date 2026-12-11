package com.barberia.feature.booking.presentation.common

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlin.coroutines.resume
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

// LOC-1 / NS-4: ubicación del teléfono (dueño: fijar la barbería; cliente: «voy en camino»).

fun hasLocationPermission(context: Context): Boolean =
    listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

/**
 * Un punto actual del teléfono; null si no hay señal en 15 s o el usuario lo tiene apagado.
 * LOC-2: antes esperaba solo al GPS (en interiores tardaba hasta 15 s y parecía que no hacía nada). Ahora:
 * un punto de hace menos de 2 min sirve al instante; si no, pregunta a la vez a «fused», red y GPS y gana el primero.
 */
@SuppressLint("MissingPermission")
suspend fun currentPosition(context: Context): Pair<Double, Double>? {
    if (!hasLocationPermission(context)) return null
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
        add(LocationManager.GPS_PROVIDER)
    }.filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
    if (providers.isEmpty()) return null
    val known = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
    known.filter { SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos < RECENT_NANOS }
        .minByOrNull { it.accuracy }
        ?.let { return it.latitude to it.longitude }
    val fix = withTimeoutOrNull(15_000) {
        channelFlow {
            providers.forEach { provider ->
                launch {
                    val location = suspendCancellableCoroutine { cont ->
                        val signal = androidx.core.os.CancellationSignal()
                        cont.invokeOnCancellation { signal.cancel() }
                        LocationManagerCompat.getCurrentLocation(lm, provider, signal, ContextCompat.getMainExecutor(context)) {
                            if (cont.isActive) cont.resume(it)
                        }
                    }
                    if (location != null) send(location)
                }
            }
        }.firstOrNull()
    } ?: known.maxByOrNull { it.elapsedRealtimeNanos }
    return fix?.let { it.latitude to it.longitude }
}

private const val RECENT_NANOS = 2L * 60 * 1_000_000_000
