package com.barberia.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.unit.sp
import com.barberia.core.designsystem.components.R
import com.barberia.core.designsystem.tap.rememberOneTap

/** Flecha de volver (antes era el texto "Volver"). */
@Composable
fun BarberBackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = rememberOneTap(onBack), modifier = modifier) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.ds_back))
    }
}

/** Barra superior de las pantallas secundarias: flecha, título y acciones a la derecha. Sin [onBack] (pestaña), sin flecha. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarberTopBar(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {}
) {
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = { onBack?.let { BarberBackButton(it) } },
        actions = actions,
        modifier = modifier,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
    )
}

/** Una pestaña de la barra inferior. */
data class BarberNavItem(val label: String, val icon: ImageVector)

/**
 * DS-1 «NavInferior»: barra inferior con todas las pestañas del mismo ancho, en una tarjeta con línea. La activa lleva
 * una cápsula del acento suave detrás del ícono y su nombre en negritas; las demás, ícono y nombre en texto 2.
 */
@Composable
fun BarberNavBar(items: List<BarberNavItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Box(modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = cs.surface,
            border = BorderStroke(1.dp, cs.outlineVariant),
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth().selectableGroup()
        ) {
            Row(Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                items.forEachIndexed { i, item -> NavTab(item, i == selected, Modifier.weight(1f)) { onSelect(i) } }
            }
        }
    }
}

/** NAV-1: cada pestaña con su ícono y su nombre siempre visibles; la elegida, con la cápsula del acento suave. */
@Composable
private fun NavTab(item: BarberNavItem, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val pill by animateColorAsState(if (active) cs.secondaryContainer else Color.Transparent, label = "navPill")
    val icon by animateColorAsState(if (active) cs.primary else cs.onSurfaceVariant, label = "navIcon")
    Column(
        modifier.clip(RoundedCornerShape(12.dp))
            .selectable(selected = active, onClick = onClick, role = Role.Tab)
            .heightIn(min = 52.dp)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
    ) {
        Box(
            Modifier.size(width = 52.dp, height = 28.dp).clip(RoundedCornerShape(14.dp)).background(pill),
            contentAlignment = Alignment.Center
        ) {
            Icon(item.icon, contentDescription = null, tint = icon, modifier = Modifier.size(20.dp))
        }
        // SMALL-1: con letra grande en 360 dp, «Catálogo» o «Mis citas» bajan de tamaño en vez de cortarse o pegarse.
        BarberFitText(
            item.label,
            Modifier.padding(horizontal = 2.dp),
            color = if (active) cs.onSurface else cs.onSurfaceVariant,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            minSize = 7.sp
        )
    }
}
