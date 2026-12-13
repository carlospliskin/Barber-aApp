package com.barberia.core.designsystem.component

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.barberia.core.designsystem.components.R

/**
 * OEM-1: Xiaomi (HyperOS/MIUI), Honor, Huawei, Oppo, realme, vivo y OnePlus cierran las apps en segundo plano; los
 * avisos (noticias, recordatorios) no llegan hasta abrir la app. Solo en esas marcas y mientras la app siga con
 * restricción de batería se ofrece ir a dejarla «Sin restricciones».
 */
object BatteryHelp {
    private val AGGRESSIVE = setOf("xiaomi", "redmi", "poco", "honor", "huawei", "oppo", "realme", "vivo", "oneplus")

    fun shouldShow(manufacturer: String, ignoringOptimizations: Boolean): Boolean =
        !ignoringOptimizations && manufacturer.trim().lowercase() in AGGRESSIVE

    /** La marca como la conoce la gente («xiaomi» → «Xiaomi», «HONOR» → «Honor»). */
    fun brand(manufacturer: String): String = when (val m = manufacturer.trim().lowercase()) {
        "oneplus" -> "OnePlus"
        "poco" -> "POCO"
        else -> m.replaceFirstChar { it.uppercase() }
    }

    internal fun ignoring(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) ?: true

    /**
     * La información de la app: ahí esas marcas tienen «Batería → Sin restricciones» e «Inicio automático». Si no abre,
     * la lista general de optimización de batería. No pide el permiso REQUEST_IGNORE_BATTERY_OPTIMIZATIONS (Play lo
     * limita a apps que lo necesitan de verdad).
     */
    internal fun open(context: Context) {
        val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        val list = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        val intent = if (details.resolveActivity(context.packageManager) != null) details else list
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

/** OEM-1: renglón de Ajustes (dueño, barbero y cliente). Se vuelve a revisar al regresar de los ajustes del teléfono. */
@Composable
fun BatteryHelpRow(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var ignoring by remember { mutableStateOf(BatteryHelp.ignoring(context)) }
    LifecycleResumeEffect(Unit) {
        ignoring = BatteryHelp.ignoring(context)
        onPauseOrDispose { }
    }
    if (!BatteryHelp.shouldShow(Build.MANUFACTURER, ignoring)) return
    val cs = MaterialTheme.colorScheme
    BarberSettingsGroup(title = null, modifier = modifier) {
        Row(
            Modifier.fillMaxWidth()
                .clickable(role = Role.Button) { BatteryHelp.open(context) }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(cs.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Notifications, null, tint = cs.primary, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                Text(stringResource(R.string.ds_battery_help), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.ds_battery_help_sub, BatteryHelp.brand(Build.MANUFACTURER)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant
                )
            }
        }
    }
}
