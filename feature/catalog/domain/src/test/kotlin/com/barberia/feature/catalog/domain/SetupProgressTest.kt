package com.barberia.feature.catalog.domain

import com.barberia.feature.catalog.domain.model.Barber
import com.barberia.feature.catalog.domain.model.Catalog
import com.barberia.feature.catalog.domain.model.Money
import com.barberia.feature.catalog.domain.model.Service
import com.barberia.feature.catalog.domain.model.SetupStep
import com.barberia.feature.catalog.domain.model.TimeRange
import com.barberia.feature.catalog.domain.model.WeeklySchedule
import com.barberia.feature.catalog.domain.model.setupProgress
import java.time.DayOfWeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Primeros pasos del dueño: qué le falta para que sus clientes puedan reservar. */
class SetupProgressTest {
    private val week = WeeklySchedule(mapOf(DayOfWeek.MONDAY to listOf(TimeRange.of("09:00", "18:00"))))

    @Test fun `barberia nueva le faltan los tres pasos en orden`() {
        val p = Catalog.empty().setupProgress()
        assertEquals(listOf(SetupStep.SERVICES, SetupStep.BARBERS, SetupStep.SCHEDULES), p.pending)
        assertEquals(SetupStep.SERVICES, p.next)
    }

    @Test fun `servicios o barberos desactivados no cuentan`() {
        val c =
            Catalog(
                listOf(Service("s", "Corte", 30, Money(1), active = false)),
                listOf(Barber("b", "Luis", active = false, schedule = week)),
                1
            )
        assertEquals(listOf(SetupStep.SERVICES, SetupStep.BARBERS, SetupStep.SCHEDULES), c.setupProgress().pending)
    }

    @Test fun `con servicio y barbero sin horario falta el horario`() {
        val c = Catalog(listOf(Service("s", "Corte", 30, Money(1))), listOf(Barber("b", "Luis")), 1)
        assertEquals(listOf(SetupStep.SCHEDULES), c.setupProgress().pending)
    }

    @Test fun `listo cuando alguien se puede reservar`() {
        val c = Catalog(listOf(Service("s", "Corte", 30, Money(1))), listOf(Barber("b", "Luis", schedule = week)), 1)
        assertTrue(c.setupProgress().done)
    }
}
