package com.barberia.feature.booking.presentation.common

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.barberia.feature.booking.domain.model.ShopLocation

/** LOC-1: abre Google Maps (o el navegador) con la ruta a la barbería. Sin llave de mapas. */
fun openDirections(context: Context, location: ShopLocation) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(location.directionsUrl())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
