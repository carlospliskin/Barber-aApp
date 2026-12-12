package com.barberia.core.designsystem.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barberia.core.designsystem.components.R

/**
 * BR-4: la marca The Room en negro y oro: poste dorado, "THE ROOM" espaciado en oro y "BARBERÍA" como firma.
 * Se usa en el splash y en el inicio de sesión.
 */
@Composable
fun BarberBrandMark(modifier: Modifier = Modifier, poleHeight: Dp = 96.dp) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Image(
            painterResource(R.drawable.brand_pole),
            contentDescription = null,
            modifier = Modifier.size(width = poleHeight * POLE_RATIO, height = poleHeight)
        )
        Spacer(Modifier.height(20.dp))
        Text(
            "THE ROOM",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            letterSpacing = 6.sp
        )
        Text(
            "BARBERÍA",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
            letterSpacing = 8.sp
        )
    }
}

private const val POLE_RATIO = 152f / 320f
