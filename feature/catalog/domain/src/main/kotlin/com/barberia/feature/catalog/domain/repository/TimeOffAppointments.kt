package com.barberia.feature.catalog.domain.repository

import com.barberia.feature.catalog.domain.editor.CatalogResult
import com.barberia.feature.catalog.domain.model.TimeOff

/**
 * N2-b: citas reservadas que choca un día libre. Las citas son de booking; `:app` conecta las dos features.
 * [barberId] null = toda la barbería (día festivo).
 */
interface TimeOffAppointments {
    /** Cuántas citas activas caen en [off] (1 lectura por cita del día). */
    suspend fun affected(tenantId: String, barberId: String?, off: TimeOff): CatalogResult<Int>

    /** Las cancela y libera sus horarios; devuelve cuántas se cancelaron (las que ya empezaron se quedan). */
    suspend fun cancel(tenantId: String, barberId: String?, off: TimeOff): CatalogResult<TimeOffCancelled>
}

/** N2-b / N2-d: cuántas se cancelaron y a quién avisar por WhatsApp (clientes sin app; los de la app lo ven ahí). */
data class TimeOffCancelled(val count: Int, val toNotify: List<NotifyContact> = emptyList())

/** N2-d: cliente sin app con teléfono: [whatsApp] es el número para `wa.me`; [startMinute], la hora de su cita. */
data class NotifyContact(val name: String, val whatsApp: String, val startMinute: Int)
