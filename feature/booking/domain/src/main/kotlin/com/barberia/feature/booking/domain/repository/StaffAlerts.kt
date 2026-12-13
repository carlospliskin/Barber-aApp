package com.barberia.feature.booking.domain.repository

import java.time.Instant

/**
 * NT-1: revisión periódica (cada 15 min, la mínima de Android) de citas nuevas para el personal. En el plan Spark no hay
 * servidor que mande push, así que el teléfono pregunta. [barberId] null = el dueño (toda la barbería).
 */
interface StaffAlertScheduler {
    fun start(tenantId: String, barberId: String?)

    fun stop()
}

/** NT-1: desde cuándo se revisó y qué citas ya se avisaron (en el teléfono). */
interface StaffAlertStore {
    fun since(): Instant?

    fun seen(): Set<String>

    fun save(since: Instant, seen: Set<String>)
}

/** PROX-2: el resumen de las 10 p.m. con las citas de mañana para el dueño (uno por teléfono; se reprograma solo). */
interface OwnerNightSummaryScheduler {
    fun start(tenantId: String)

    fun stop()
}
