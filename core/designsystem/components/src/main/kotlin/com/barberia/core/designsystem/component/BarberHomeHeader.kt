package com.barberia.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.barberia.core.designsystem.components.R
import com.barberia.core.designsystem.theme.BarberTheme

/** HOME-4: estado de la barbería en el encabezado. [open] pinta el punto verde (abierto) o rojo (cerrado). */
data class HeaderStatus(val text: String, val open: Boolean)

/**
 * HOME-4: encabezado del inicio (dueño, barbero y cliente). La barbería con su poste dorado y si está abierta,
 * luego el saludo según la hora y la fecha. Tocar el estado ([onStatusClick]) muestra el horario.
 */
@Composable
fun BarberHomeHeader(
    shopName: String?,
    greeting: String,
    date: String?,
    modifier: Modifier = Modifier,
    status: HeaderStatus? = null,
    onStatusClick: (() -> Unit)? = null,
    /** OWN-2: quién usa la app («Dueño», «Barbero», «Cliente»), arriba a la derecha. */
    role: String? = null,
    /** OWN-2: dirección del local bajo el nombre. Sin dirección, [addressHint] (tocable) invita a escribirla. */
    address: String? = null,
    addressHint: String? = null,
    /** MAP-1: texto del enlace junto a la dirección («Ver en el mapa»). */
    addressAction: String? = null,
    onAddressClick: (() -> Unit)? = null,
    action: @Composable () -> Unit = {}
) {
    Surface(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        // SMALL-1: en un teléfono angosto (o con letra grande) la campanita y el código bajan al renglón del estado, para
        // que el nombre y «Ver en el mapa» tengan todo el ancho.
        androidx.compose.foundation.layout.BoxWithConstraints {
            val narrow = headerIsNarrow(maxWidth, LocalDensity.current.fontScale)
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Image(
                        painterResource(R.drawable.brand_pole),
                        contentDescription = null,
                        modifier = Modifier.size(width = 19.dp, height = 40.dp)
                    )
                    Column(Modifier.weight(1f)) {
                        // HOME-5: el nombre completo, sin «…»: hasta dos renglones y, si no cabe, letra más chica.
                        val title = MaterialTheme.typography.titleLarge
                        Text(
                            shopName.orEmpty(),
                            style = title,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = title.fontSize, stepSize = 1.sp)
                        )
                        val place = address ?: addressHint
                        if (place != null) {
                            val clickable = if (onAddressClick != null) Modifier.clickable(onClick = onAddressClick) else Modifier
                            Row(clickable.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.Place,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    place,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (address !=
                                        null
                                    ) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                            if (address != null && addressAction != null && onAddressClick != null) {
                                Text(
                                    addressAction,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clickable(onClick = onAddressClick).padding(start = 18.dp, top = 2.dp)
                                )
                            }
                        }
                    }
                    if (!narrow) {
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            role?.let { RoleChip(it) }
                            action()
                        }
                    }
                }
                if (narrow) {
                    // Estado, quién usa la app y las acciones (campanita, código); bajan de renglón si no caben.
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        status?.let { StatusPill(it, onStatusClick) }
                        role?.let { RoleChip(it) }
                        action()
                    }
                } else {
                    status?.let { StatusPill(it, onStatusClick) }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Column {
                    Text(greeting, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    date?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}

/** SMALL-1: ancho (a letra normal) por debajo del cual la cabecera pasa las acciones abajo; crece con la letra. */
private val NARROW_HEADER = 340.dp

/** SMALL-1: ¿la cabecera de [width] con la letra del sistema a [fontScale] debe bajar la campanita y el código? */
internal fun headerIsNarrow(width: androidx.compose.ui.unit.Dp, fontScale: Float): Boolean = width < NARROW_HEADER * fontScale

/** OWN-2: etiqueta de quién está usando la app, para no confundirse entre teléfonos o cuentas. */
@Composable
private fun RoleChip(role: String) {
    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary) {
        Text(
            role.uppercase(),
            Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimary
        )
    }
}

@Composable
private fun StatusPill(status: HeaderStatus, onClick: (() -> Unit)?) {
    // DS-1 «Estado»: abierto en los colores de éxito del tema; cerrado, en los de peligro.
    val t = BarberTheme.tokens
    val dot = if (status.open) t.exito else t.peligro
    val fg = if (status.open) t.sobreExitoSuave else t.peligro
    val content: @Composable () -> Unit = {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(Modifier.size(8.dp).background(dot, CircleShape))
            Text(status.text, style = MaterialTheme.typography.labelLarge, color = fg)
        }
    }
    val shape = RoundedCornerShape(50)
    val color = if (status.open) t.exitoSuave else t.peligroSuave
    Box {
        if (onClick !=
            null
        ) {
            Surface(onClick = onClick, shape = shape, color = color) { content() }
        } else {
            Surface(shape = shape, color = color) { content() }
        }
    }
}
