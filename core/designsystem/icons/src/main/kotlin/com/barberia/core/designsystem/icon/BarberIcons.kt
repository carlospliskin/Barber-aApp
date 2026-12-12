package com.barberia.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Íconos que no vienen en material-icons-core (no se agrega el paquete extendido: pesa mucho). */
object BarberIcons {
    /** Trazo del ícono "qr_code" de Material (Apache 2.0). */
    val QrCode: ImageVector by lazy { icon("QrCode", QR_PATH) }

    /** «more_horiz» de Material (Apache 2.0): la pestaña «Más» del dueño (NAV-3). */
    val MoreHoriz: ImageVector by lazy { icon("MoreHoriz", MORE_PATH) }

    /** «group» de Material (Apache 2.0): la pestaña «Clientes» del dueño (NAV-3). */
    val Group: ImageVector by lazy { icon("Group", GROUP_PATH) }

    private const val MORE_PATH =
        "M6,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2zM18,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 " +
            "-0.9,-2 -2,-2zM12,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2z"

    private const val GROUP_PATH =
        "M16,11c1.66,0 2.99,-1.34 2.99,-3S17.66,5 16,5c-1.66,0 -3,1.34 -3,3s1.34,3 3,3zM8,11c1.66,0 2.99,-1.34 " +
            "2.99,-3S9.66,5 8,5C6.34,5 5,6.34 5,8s1.34,3 3,3zM8,13c-2.33,0 -7,1.17 -7,3.5L1,19h14v-2.5c0,-2.33 " +
            "-4.67,-3.5 -7,-3.5zM16,13c-0.29,0 -0.62,0.02 -0.97,0.05 1.16,0.84 1.97,1.97 1.97,3.45L17,19h6v-2.5c0," +
            "-2.33 -4.67,-3.5 -7,-3.5z"

    private const val QR_PATH =
        "M3,11h8V3H3V11zM5,5h4v4H5V5zM3,21h8v-8H3V21zM5,15h4v4H5V15zM13,3v8h8V3H13zM19,9h-4V5h4V9z" +
            "M19,19h2v2h-2V19zM13,13h2v2h-2V13zM15,15h2v2h-2V15zM13,17h2v2h-2V17zM15,19h2v2h-2V19z" +
            "M17,17h2v2h-2V17zM17,13h2v2h-2V13zM19,15h2v2h-2V15z"

    private fun icon(name: String, path: String): ImageVector = ImageVector.Builder(
        name = "Barber.$name",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).addPath(pathData = addPathNodes(path), fill = SolidColor(Color.Black)).build()
}
