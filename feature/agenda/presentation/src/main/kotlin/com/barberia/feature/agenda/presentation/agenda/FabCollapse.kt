package com.barberia.feature.agenda.presentation.agenda

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import kotlin.math.abs

/**
 * SMALL-1-b: el botón flotante de la agenda muestra su texto mientras se sube la lista y se encoge (solo el +) al
 * bajarla, para no tapar renglones en un teléfono chico. Solo observa: no se come el desplazamiento.
 */
internal class FabCollapse : NestedScrollConnection {
    var expanded by mutableStateOf(true)
        private set

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (abs(available.y) >= THRESHOLD) expanded = available.y > 0
        return Offset.Zero
    }

    private companion object {
        /** Menos que esto es un temblor del dedo. */
        const val THRESHOLD = 4f
    }
}
