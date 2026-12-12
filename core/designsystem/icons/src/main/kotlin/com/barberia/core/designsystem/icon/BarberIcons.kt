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
