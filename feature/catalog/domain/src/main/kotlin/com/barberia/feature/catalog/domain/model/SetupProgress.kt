package com.barberia.feature.catalog.domain.model

/** Primeros pasos del dueño, en el orden en que se hacen. */
enum class SetupStep { SERVICES, BARBERS, SCHEDULES }

/** Qué le falta a la barbería para que un cliente pueda reservar. Sale del catálogo: no cuesta lecturas extra. */
data class SetupProgress(val pending: List<SetupStep>) {
    val done: Boolean get() = pending.isEmpty()
    val next: SetupStep? get() = pending.firstOrNull()
}

fun Catalog.setupProgress(): SetupProgress = SetupProgress(
    buildList {
        if (bookableServices.isEmpty()) add(SetupStep.SERVICES)
        if (barbers.none { it.active }) add(SetupStep.BARBERS)
        if (bookableBarbers.isEmpty()) add(SetupStep.SCHEDULES)
    }
)
