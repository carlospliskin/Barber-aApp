package com.barberia.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.barberia.core.designsystem.R
import com.barberia.core.designsystem.tap.rememberOneTap

/** Flecha de volver (antes era el texto "Volver"). */
@Composable
fun BarberBackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = rememberOneTap(onBack), modifier = modifier) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.ds_back))
    }
}

/** Barra superior de las pantallas secundarias: flecha, título y acciones a la derecha. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarberTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {}
) {
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = { BarberBackButton(onBack) },
        actions = actions,
        modifier = modifier,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
    )
}

/** Una pestaña de la barra inferior. */
data class BarberNavItem(val label: String, val icon: ImageVector)

/**
 * Barra inferior flotante (píldora, estilo Material 3 Expressive): la pestaña activa se abre en una cápsula del color
 * de la barbería con ícono y texto; las demás solo muestran el ícono y su nombre abajo pequeño.
 */
@Composable
fun BarberNavBar(items: List<BarberNavItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = cs.surfaceContainerHigh,
            shadowElevation = 8.dp,
            tonalElevation = 3.dp,
            modifier = Modifier.selectableGroup()
        ) {
            Row(
                Modifier.padding(6.dp).animateContentSize(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { i, item -> NavPill(item, i == selected) { onSelect(i) } }
            }
        }
    }
}

/** NAV-1: cada pestaña con su ícono y su nombre siempre visibles; la elegida resaltada en el color de acento. */
@Composable
private fun NavPill(item: BarberNavItem, active: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val bg by animateColorAsState(if (active) cs.primary else Color.Transparent, label = "navBg")
    val fg by animateColorAsState(if (active) cs.onPrimary else cs.onSurfaceVariant, label = "navFg")
    Column(
        Modifier.clip(RoundedCornerShape(26.dp)).background(bg)
            .selectable(selected = active, onClick = onClick, role = Role.Tab)
            .heightIn(min = 56.dp)
            .widthIn(min = 76.dp)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(item.icon, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
        Text(
            item.label,
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}
