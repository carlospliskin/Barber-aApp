package com.barberia.feature.booking.domain.model

import java.time.Instant

/** LATE-1: el cliente avisó que llega [minutes] min tarde ([at] la pone el servidor). Solo se puede subir. */
data class LateNotice(val at: Instant, val minutes: Int) {
    companion object {
        /** Lo que puede elegir (también en las reglas). */
        val OPTIONS: List<Int> = listOf(10, 20)
    }
}
