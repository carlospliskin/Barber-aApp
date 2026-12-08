package com.barberia.feature.booking.presentation.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.barberia.feature.booking.domain.model.ClientTrust
import com.barberia.feature.booking.presentation.R

/** NS-1: qué tan cumplido es el cliente en esta barbería. Solo lo ve el personal. */
@Composable
fun TrustTag(trust: ClientTrust, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val (text, color) = when (trust) {
        ClientTrust.RELIABLE -> stringResource(R.string.trust_reliable) to cs.primary
        ClientTrust.NEW -> stringResource(R.string.trust_new) to cs.onSurfaceVariant
        ClientTrust.WITH_NO_SHOWS -> stringResource(R.string.trust_no_shows) to cs.error
    }
    Text(text, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = color, modifier = modifier)
}
